-- AM-DARK-CHAT Functions, Zero-Trust RLS Policies, Realtime & Storage (002_functions_rls_storage.sql)

-- Helper Functions (SECURITY DEFINER with pinned search_path)
CREATE OR REPLACE FUNCTION public.is_conversation_member(p_conv_id UUID, p_uid UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conv_id AND cm.user_id = p_uid
    );
$$;

CREATE OR REPLACE FUNCTION public.is_conversation_admin(p_conv_id UUID, p_uid UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conv_id
          AND cm.user_id = p_uid
          AND cm.role IN ('owner', 'admin')
    );
$$;

CREATE OR REPLACE FUNCTION public.is_blocked(p_u1 UUID, p_u2 UUID)
RETURNS BOOLEAN
LANGUAGE SQL
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.blocked_users b
        WHERE (b.blocker_id = p_u1 AND b.blocked_id = p_u2)
           OR (b.blocker_id = p_u2 AND b.blocked_id = p_u1)
    );
$$;

-- Auto-create profile and settings when auth.users row is created
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_username TEXT;
    v_full_name TEXT;
    v_phone TEXT;
BEGIN
    v_username := COALESCE(
        NULLIF(LOWER(TRIM(NEW.raw_user_meta_data ->> 'username')), ''),
        'user_' || SUBSTRING(REPLACE(NEW.id::text, '-', ''), 1, 10)
    );
    v_full_name := COALESCE(
        NULLIF(TRIM(NEW.raw_user_meta_data ->> 'full_name'), ''),
        v_username
    );
    v_phone := NULLIF(TRIM(NEW.raw_user_meta_data ->> 'phone_e164'), '');

    INSERT INTO public.profiles (id, username, full_name, phone_e164)
    VALUES (NEW.id, v_username, v_full_name, v_phone)
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO public.privacy_settings (user_id)
    VALUES (NEW.id)
    ON CONFLICT (user_id) DO NOTHING;

    INSERT INTO public.user_preferences (user_id)
    VALUES (NEW.id)
    ON CONFLICT (user_id) DO NOTHING;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- Find or create 1:1 direct conversation atomically
CREATE OR REPLACE FUNCTION public.create_or_get_direct_conversation(p_other_user_id UUID)
RETURNS UUID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_me UUID := auth.uid();
    v_key TEXT;
    v_conv_id UUID;
BEGIN
    IF v_me IS NULL THEN
        RAISE EXCEPTION 'Not authenticated';
    END IF;
    IF p_other_user_id = v_me THEN
        RAISE EXCEPTION 'Cannot start direct chat with yourself';
    END IF;
    IF public.is_blocked(v_me, p_other_user_id) THEN
        RAISE EXCEPTION 'User is blocked';
    END IF;

    IF v_me::text < p_other_user_id::text THEN
        v_key := v_me::text || ':' || p_other_user_id::text;
    ELSE
        v_key := p_other_user_id::text || ':' || v_me::text;
    END IF;

    SELECT id INTO v_conv_id FROM public.conversations WHERE direct_key = v_key LIMIT 1;

    IF v_conv_id IS NULL THEN
        INSERT INTO public.conversations (type, created_by, direct_key)
        VALUES ('direct', v_me, v_key)
        ON CONFLICT (direct_key) DO UPDATE SET updated_at = NOW()
        RETURNING id INTO v_conv_id;

        INSERT INTO public.conversation_members (conversation_id, user_id, role)
        VALUES (v_conv_id, v_me, 'member'), (v_conv_id, p_other_user_id, 'member')
        ON CONFLICT DO NOTHING;
    END IF;

    RETURN v_conv_id;
END;
$$;

-- Trigger: update conversation last_message and unread_count on new message
CREATE OR REPLACE FUNCTION public.handle_message_insert()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_preview TEXT;
BEGIN
    v_preview := CASE
        WHEN NEW.message_type = 'text' THEN LEFT(COALESCE(NEW.body, ''), 120)
        WHEN NEW.message_type = 'image' THEN '📷 صورة'
        WHEN NEW.message_type = 'video' THEN '🎥 فيديو'
        WHEN NEW.message_type = 'voice_note' THEN '🎤 رسالة صوتية'
        WHEN NEW.message_type = 'file' THEN '📎 ملف'
        WHEN NEW.message_type = 'location' THEN '📍 موقع'
        WHEN NEW.message_type = 'poll' THEN '📊 استطلاع'
        WHEN NEW.message_type = 'event' THEN '📅 حدث'
        ELSE 'رسالة جديدة'
    END;

    UPDATE public.conversations
    SET last_message_id = NEW.id,
        last_message_preview = v_preview,
        last_message_at = NEW.created_at,
        updated_at = NOW()
    WHERE id = NEW.conversation_id;

    UPDATE public.conversation_members
    SET unread_count = unread_count + 1
    WHERE conversation_id = NEW.conversation_id
      AND user_id <> NEW.sender_id;

    INSERT INTO public.message_receipts (message_id, user_id, status)
    VALUES (NEW.id, NEW.sender_id, 'sent')
    ON CONFLICT DO NOTHING;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_message_inserted ON public.messages;
CREATE TRIGGER on_message_inserted
    AFTER INSERT ON public.messages
    FOR EACH ROW EXECUTE FUNCTION public.handle_message_insert();

-- Mark conversation read atomically
CREATE OR REPLACE FUNCTION public.mark_conversation_read(p_conv_id UUID, p_last_msg_id UUID)
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_me UUID := auth.uid();
    v_receipts_enabled BOOLEAN := TRUE;
BEGIN
    IF v_me IS NULL OR NOT public.is_conversation_member(p_conv_id, v_me) THEN
        RAISE EXCEPTION 'Unauthorized';
    END IF;

    UPDATE public.conversation_members
    SET unread_count = 0,
        last_read_message_id = p_last_msg_id,
        last_read_at = NOW()
    WHERE conversation_id = p_conv_id AND user_id = v_me;

    SELECT COALESCE(read_receipts_enabled, TRUE) INTO v_receipts_enabled
    FROM public.privacy_settings WHERE user_id = v_me;

    IF v_receipts_enabled THEN
        INSERT INTO public.message_receipts (message_id, user_id, status, delivered_at, read_at)
        SELECT m.id, v_me, 'read', NOW(), NOW()
        FROM public.messages m
        WHERE m.conversation_id = p_conv_id AND m.sender_id <> v_me
        ON CONFLICT (message_id, user_id)
        DO UPDATE SET status = 'read', read_at = COALESCE(message_receipts.read_at, NOW());
    END IF;
END;
$$;

-- Enable Row Level Security on all tables
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.privacy_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_preferences ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.contacts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.blocked_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.conversation_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.group_join_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.group_audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.communities ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.community_groups ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.channels ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.channel_followers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.message_receipts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.message_reactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.starred_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.message_hidden_for ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.polls ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.poll_options ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.poll_votes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.events ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.event_rsvps ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.stories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.story_views ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.calls ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.call_participants ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.push_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.encrypted_device_keys ENABLE ROW LEVEL SECURITY;

-- Profiles RLS (authenticated users can search public profile fields; only owner updates)
CREATE POLICY "profiles_select_auth" ON public.profiles
    FOR SELECT TO authenticated USING (TRUE);
CREATE POLICY "profiles_update_own" ON public.profiles
    FOR UPDATE TO authenticated USING (auth.uid() = id) WITH CHECK (auth.uid() = id);

-- Privacy, Preferences, Devices, Push Tokens, Contacts, Blocks (strictly own user)
CREATE POLICY "privacy_own_all" ON public.privacy_settings
    FOR ALL TO authenticated USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "prefs_own_all" ON public.user_preferences
    FOR ALL TO authenticated USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "devices_own_all" ON public.user_devices
    FOR ALL TO authenticated USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "push_tokens_own_all" ON public.push_tokens
    FOR ALL TO authenticated USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "contacts_own_all" ON public.contacts
    FOR ALL TO authenticated USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "blocked_own_all" ON public.blocked_users
    FOR ALL TO authenticated USING (auth.uid() = blocker_id) WITH CHECK (auth.uid() = blocker_id);
CREATE POLICY "reports_insert_own" ON public.user_reports
    FOR INSERT TO authenticated WITH CHECK (auth.uid() = reporter_id);

-- Conversations & Members RLS
CREATE POLICY "conversations_select_member_or_public" ON public.conversations
    FOR SELECT TO authenticated
    USING (is_public = TRUE OR public.is_conversation_member(id, auth.uid()));
CREATE POLICY "conversations_insert_auth" ON public.conversations
    FOR INSERT TO authenticated WITH CHECK (created_by = auth.uid());
CREATE POLICY "conversations_update_admin" ON public.conversations
    FOR UPDATE TO authenticated
    USING (public.is_conversation_admin(id, auth.uid()))
    WITH CHECK (public.is_conversation_admin(id, auth.uid()));

CREATE POLICY "members_select_member" ON public.conversation_members
    FOR SELECT TO authenticated
    USING (public.is_conversation_member(conversation_id, auth.uid()));
CREATE POLICY "members_insert_admin_or_creator" ON public.conversation_members
    FOR INSERT TO authenticated
    WITH CHECK (
        public.is_conversation_admin(conversation_id, auth.uid())
        OR (user_id = auth.uid() AND EXISTS (SELECT 1 FROM public.conversations c WHERE c.id = conversation_id AND c.created_by = auth.uid()))
    );
CREATE POLICY "members_update_self_prefs_or_admin" ON public.conversation_members
    FOR UPDATE TO authenticated
    USING (user_id = auth.uid() OR public.is_conversation_admin(conversation_id, auth.uid()))
    WITH CHECK (user_id = auth.uid() OR public.is_conversation_admin(conversation_id, auth.uid()));
CREATE POLICY "members_delete_self_or_admin" ON public.conversation_members
    FOR DELETE TO authenticated
    USING (user_id = auth.uid() OR public.is_conversation_admin(conversation_id, auth.uid()));

-- Messages RLS
CREATE POLICY "messages_select_member" ON public.messages
    FOR SELECT TO authenticated
    USING (
        public.is_conversation_member(conversation_id, auth.uid())
        OR EXISTS (SELECT 1 FROM public.conversations c WHERE c.id = conversation_id AND c.is_public = TRUE)
    );

CREATE POLICY "messages_insert_member" ON public.messages
    FOR INSERT TO authenticated
    WITH CHECK (
        sender_id = auth.uid()
        AND public.is_conversation_member(conversation_id, auth.uid())
        AND (
            NOT EXISTS (SELECT 1 FROM public.conversations c WHERE c.id = conversation_id AND c.only_admins_send = TRUE)
            OR public.is_conversation_admin(conversation_id, auth.uid())
        )
    );

CREATE POLICY "messages_update_sender_or_admin" ON public.messages
    FOR UPDATE TO authenticated
    USING (sender_id = auth.uid() OR public.is_conversation_admin(conversation_id, auth.uid()))
    WITH CHECK (sender_id = auth.uid() OR public.is_conversation_admin(conversation_id, auth.uid()));

CREATE POLICY "receipts_select_member" ON public.message_receipts
    FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM public.messages m WHERE m.id = message_id AND public.is_conversation_member(m.conversation_id, auth.uid())));
CREATE POLICY "receipts_upsert_self" ON public.message_receipts
    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());

CREATE POLICY "reactions_select_member" ON public.message_reactions
    FOR SELECT TO authenticated
    USING (EXISTS (SELECT 1 FROM public.messages m WHERE m.id = message_id AND public.is_conversation_member(m.conversation_id, auth.uid())));
CREATE POLICY "reactions_own_all" ON public.message_reactions
    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());

CREATE POLICY "starred_own_all" ON public.starred_messages
    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "hidden_own_all" ON public.message_hidden_for
    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());

-- Polls, Events, Channels, Communities, Stories, Calls RLS
CREATE POLICY "polls_member_select" ON public.polls
    FOR SELECT TO authenticated USING (public.is_conversation_member(conversation_id, auth.uid()));
CREATE POLICY "polls_member_insert" ON public.polls
    FOR INSERT TO authenticated WITH CHECK (created_by = auth.uid() AND public.is_conversation_member(conversation_id, auth.uid()));
CREATE POLICY "poll_options_select" ON public.poll_options
    FOR SELECT TO authenticated USING (EXISTS (SELECT 1 FROM public.polls p WHERE p.id = poll_id AND public.is_conversation_member(p.conversation_id, auth.uid())));
CREATE POLICY "poll_votes_member" ON public.poll_votes
    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());

CREATE POLICY "events_member_select" ON public.events
    FOR SELECT TO authenticated USING (public.is_conversation_member(conversation_id, auth.uid()));
CREATE POLICY "events_member_insert" ON public.events
    FOR INSERT TO authenticated WITH CHECK (created_by = auth.uid() AND public.is_conversation_member(conversation_id, auth.uid()));
CREATE POLICY "event_rsvps_own" ON public.event_rsvps
    FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());

CREATE POLICY "channels_select_auth" ON public.channels FOR SELECT TO authenticated USING (TRUE);
CREATE POLICY "channel_followers_own" ON public.channel_followers FOR ALL TO authenticated USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "communities_select_auth" ON public.communities FOR SELECT TO authenticated USING (TRUE);
CREATE POLICY "communities_insert_own" ON public.communities FOR INSERT TO authenticated WITH CHECK (created_by = auth.uid());
CREATE POLICY "community_groups_select" ON public.community_groups FOR SELECT TO authenticated USING (TRUE);

CREATE POLICY "stories_select_active" ON public.stories
    FOR SELECT TO authenticated
    USING (expires_at > NOW() AND NOT public.is_blocked(user_id, auth.uid()));
CREATE POLICY "stories_insert_own" ON public.stories
    FOR INSERT TO authenticated WITH CHECK (user_id = auth.uid());
CREATE POLICY "stories_delete_own" ON public.stories
    FOR DELETE TO authenticated USING (user_id = auth.uid());
CREATE POLICY "story_views_select_owner_or_self" ON public.story_views
    FOR SELECT TO authenticated
    USING (viewer_id = auth.uid() OR EXISTS (SELECT 1 FROM public.stories s WHERE s.id = story_id AND s.user_id = auth.uid()));
CREATE POLICY "story_views_insert_self" ON public.story_views
    FOR INSERT TO authenticated WITH CHECK (viewer_id = auth.uid());

CREATE POLICY "calls_select_participant" ON public.calls
    FOR SELECT TO authenticated
    USING (caller_id = auth.uid() OR EXISTS (SELECT 1 FROM public.call_participants cp WHERE cp.call_id = id AND cp.user_id = auth.uid()));
CREATE POLICY "calls_insert_caller" ON public.calls
    FOR INSERT TO authenticated WITH CHECK (caller_id = auth.uid());
CREATE POLICY "calls_update_participant" ON public.calls
    FOR UPDATE TO authenticated
    USING (caller_id = auth.uid() OR EXISTS (SELECT 1 FROM public.call_participants cp WHERE cp.call_id = id AND cp.user_id = auth.uid()));
CREATE POLICY "call_participants_all" ON public.call_participants
    FOR ALL TO authenticated
    USING (user_id = auth.uid() OR EXISTS (SELECT 1 FROM public.calls c WHERE c.id = call_id AND c.caller_id = auth.uid()));

-- Private Storage Buckets (signed URLs only; never public by default)
INSERT INTO storage.buckets (id, name, public) VALUES ('avatars', 'avatars', false) ON CONFLICT (id) DO NOTHING;
INSERT INTO storage.buckets (id, name, public) VALUES ('chat-media', 'chat-media', false) ON CONFLICT (id) DO NOTHING;
INSERT INTO storage.buckets (id, name, public) VALUES ('stories-media', 'stories-media', false) ON CONFLICT (id) DO NOTHING;
INSERT INTO storage.buckets (id, name, public) VALUES ('channel-media', 'channel-media', false) ON CONFLICT (id) DO NOTHING;

CREATE POLICY "storage_avatars_auth_read" ON storage.objects
    FOR SELECT TO authenticated USING (bucket_id = 'avatars');
CREATE POLICY "storage_avatars_own_write" ON storage.objects
    FOR INSERT TO authenticated WITH CHECK (bucket_id = 'avatars' AND (storage.foldername(name))[1] = auth.uid()::text);
CREATE POLICY "storage_chat_media_member" ON storage.objects
    FOR ALL TO authenticated
    USING (bucket_id = 'chat-media' AND public.is_conversation_member(((storage.foldername(name))[1])::uuid, auth.uid()))
    WITH CHECK (bucket_id = 'chat-media' AND public.is_conversation_member(((storage.foldername(name))[1])::uuid, auth.uid()));
CREATE POLICY "storage_stories_media_auth" ON storage.objects
    FOR SELECT TO authenticated USING (bucket_id = 'stories-media');
CREATE POLICY "storage_stories_media_own_write" ON storage.objects
    FOR INSERT TO authenticated WITH CHECK (bucket_id = 'stories-media' AND (storage.foldername(name))[1] = auth.uid()::text);

-- Realtime Publication
ALTER PUBLICATION supabase_realtime ADD TABLE public.messages;
ALTER PUBLICATION supabase_realtime ADD TABLE public.conversations;
ALTER PUBLICATION supabase_realtime ADD TABLE public.message_receipts;
ALTER PUBLICATION supabase_realtime ADD TABLE public.message_reactions;
ALTER PUBLICATION supabase_realtime ADD TABLE public.calls;
ALTER PUBLICATION supabase_realtime ADD TABLE public.stories;
