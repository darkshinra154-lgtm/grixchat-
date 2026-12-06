// Supabase Edge Function: send-push
// Verifies caller JWT, looks up recipient push tokens, and dispatches FCM notifications using server-side secret.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

Deno.serve(async (req) => {
  const jwt = req.headers.get("Authorization")?.replace("Bearer ", "");
  if (!jwt) return new Response(JSON.stringify({ error: "Missing JWT" }), { status: 401 });

  const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

  const userClient = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: `Bearer ${jwt}` } },
  });
  const { data: authData } = await userClient.auth.getUser();
  if (!authData?.user) return new Response(JSON.stringify({ error: "Invalid token" }), { status: 401 });

  const body = await req.json();
  const { recipient_ids, title, preview, conversation_id, type } = body;
  const admin = createClient(supabaseUrl, serviceKey);

  const { data: tokens } = await admin
    .from("push_tokens")
    .select("fcm_token, user_id")
    .in("user_id", recipient_ids ?? []);

  // Configure FCM_SERVER_ACCESS_TOKEN or Service Account in Supabase Secrets (never inside APK)
  const fcmProjectId = Deno.env.get("FCM_PROJECT_ID");
  const fcmToken = Deno.env.get("FCM_OAUTH_ACCESS_TOKEN");
  let sent = 0;

  if (fcmProjectId && fcmToken && tokens) {
    for (const row of tokens) {
      const resp = await fetch(
        `https://fcm.googleapis.com/v1/projects/${fcmProjectId}/messages:send`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${fcmToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: {
              token: row.fcm_token,
              notification: { title, body: preview },
              data: { conversation_id: conversation_id ?? "", type: type ?? "message" },
            },
          }),
        },
      );
      if (resp.ok) sent++;
    }
  }

  return new Response(JSON.stringify({ tokensFound: tokens?.length ?? 0, sent }), {
    headers: { "Content-Type": "application/json" },
  });
});
