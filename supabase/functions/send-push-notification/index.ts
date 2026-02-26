/**
 * Supabase Edge Function: send-push-notification
 *
 * Triggered by a Database Webhook on the `notifications` table INSERT event.
 * Looks up the recipient's FCM token and sends a push notification via
 * Firebase Cloud Messaging (FCM) HTTP v1 API.
 *
 * Required environment variables (set in Supabase Dashboard → Edge Functions → Secrets):
 *   SUPABASE_URL          - Your project URL (set automatically in hosted env)
 *   SUPABASE_SERVICE_ROLE_KEY - Service role key to bypass RLS
 *   FCM_PROJECT_ID        - Firebase project ID (from google-services.json)
 *   FCM_SERVICE_ACCOUNT_JSON - Full JSON string of the Firebase service account key
 *
 * Database Webhook setup:
 *   Table: notifications
 *   Event: INSERT
 *   HTTP POST → https://<project-ref>.supabase.co/functions/v1/send-push-notification
 *   HTTP Headers: { "Authorization": "Bearer <anon-key>" }
 */

import { createClient } from "jsr:@supabase/supabase-js@2";
import { GoogleAuth } from "npm:google-auth-library@9";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const FCM_PROJECT_ID = Deno.env.get("FCM_PROJECT_ID")!;
const FCM_SERVICE_ACCOUNT_JSON = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON")!;

interface NotificationRecord {
  id: string;
  user_id: string;
  title: string;
  message: string;
  type: string;
  related_entity_id: string | null;
  is_read: boolean;
  created_at: string;
}

interface WebhookPayload {
  type: "INSERT" | "UPDATE" | "DELETE";
  table: string;
  record: NotificationRecord;
  schema: string;
}

Deno.serve(async (req: Request) => {
  try {
    const payload: WebhookPayload = await req.json();

    // Only process INSERT events
    if (payload.type !== "INSERT" || payload.table !== "notifications") {
      return new Response("Ignored", { status: 200 });
    }

    const notification = payload.record;

    // Create admin Supabase client (bypasses RLS)
    const supabase = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY);

    // Fetch the recipient's FCM token
    const { data: profile, error } = await supabase
      .from("profiles")
      .select("fcm_token")
      .eq("id", notification.user_id)
      .single();

    if (error || !profile?.fcm_token) {
      console.log(`No FCM token for user ${notification.user_id} — skipping push.`);
      return new Response("No token", { status: 200 });
    }

    const fcmToken: string = profile.fcm_token;

    // Get an OAuth2 access token for FCM v1 API
    const serviceAccount = JSON.parse(FCM_SERVICE_ACCOUNT_JSON);
    const auth = new GoogleAuth({
      credentials: serviceAccount,
      scopes: ["https://www.googleapis.com/auth/firebase.messaging"],
    });
    const accessToken = await auth.getAccessToken();

    // Send FCM message via HTTP v1 API
    const fcmUrl = `https://fcm.googleapis.com/v1/projects/${FCM_PROJECT_ID}/messages:send`;

    const fcmResponse = await fetch(fcmUrl, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${accessToken}`,
      },
      body: JSON.stringify({
        message: {
          token: fcmToken,
          notification: {
            title: notification.title,
            body: notification.message,
          },
          data: {
            notification_id: notification.id,
            type: notification.type,
            related_entity_id: notification.related_entity_id ?? "",
          },
          android: {
            priority: "high",
            notification: {
              channel_id: "oppositrack_notifications",
              click_action: "FLUTTER_NOTIFICATION_CLICK",
            },
          },
        },
      }),
    });

    if (!fcmResponse.ok) {
      const errorBody = await fcmResponse.text();
      console.error(`FCM error ${fcmResponse.status}: ${errorBody}`);
      return new Response(`FCM error: ${errorBody}`, { status: 500 });
    }

    const result = await fcmResponse.json();
    console.log(`Push sent successfully: ${result.name}`);
    return new Response(JSON.stringify({ success: true, messageId: result.name }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    console.error("Edge function error:", err);
    return new Response(`Internal error: ${err}`, { status: 500 });
  }
});
