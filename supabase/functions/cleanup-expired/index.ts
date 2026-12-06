// Supabase Edge Function: cleanup-expired
// Deletes expired 24h stories and disappearing messages from DB & Storage.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

Deno.serve(async (req) => {
  const authHeader = req.headers.get("Authorization");
  if (!authHeader) {
    return new Response(JSON.stringify({ error: "Unauthorized" }), { status: 401 });
  }
  const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const admin = createClient(supabaseUrl, serviceKey);

  const nowIso = new Date().toISOString();
  const { data: expiredStories } = await admin
    .from("stories")
    .select("id, media_path")
    .lte("expires_at", nowIso);

  if (expiredStories && expiredStories.length > 0) {
    const paths = expiredStories.map((s) => s.media_path).filter(Boolean);
    if (paths.length > 0) {
      await admin.storage.from("stories-media").remove(paths);
    }
    await admin.from("stories").delete().lte("expires_at", nowIso);
  }

  const { data: expiredMsgs } = await admin
    .from("messages")
    .select("id, media_path")
    .lte("expires_at", nowIso);

  if (expiredMsgs && expiredMsgs.length > 0) {
    const paths = expiredMsgs.map((m) => m.media_path).filter(Boolean);
    if (paths.length > 0) {
      await admin.storage.from("chat-media").remove(paths);
    }
    await admin.from("messages").delete().lte("expires_at", nowIso);
  }

  return new Response(
    JSON.stringify({
      cleanedStories: expiredStories?.length ?? 0,
      cleanedMessages: expiredMsgs?.length ?? 0,
    }),
    { headers: { "Content-Type": "application/json" } },
  );
});
