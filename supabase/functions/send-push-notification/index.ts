/**
 * Supabase Edge Function: send-push-notification
 *
 * Se ejecuta desde un Database Webhook en el INSERT de `notifications`.
 * Busca todos los tokens del destinatario en `public.push_tokens` y envía
 * una notificación por la API HTTP v1 de Firebase Cloud Messaging.
 *
 * Secretos necesarios (Supabase → Edge Functions → Secrets):
 *   FCM_PROJECT_ID            - ID del proyecto Firebase.
 *   FCM_SERVICE_ACCOUNT_JSON  - JSON completo de la service account.
 *   WEBHOOK_SECRET            - Secreto compartido con el Database Webhook.
 *   SUPABASE_URL              - Lo inyecta Supabase en hosted.
 *   SUPABASE_SERVICE_ROLE_KEY - Lo inyecta Supabase en hosted.
 *
 * Despliegue:
 *   supabase functions deploy send-push-notification --no-verify-jwt
 *
 * Database Webhook:
 *   Tabla: notifications, evento INSERT.
 *   POST https://<project-ref>.supabase.co/functions/v1/send-push-notification
 *   Header: x-webhook-secret: <WEBHOOK_SECRET>
 */

import { createClient } from "jsr:@supabase/supabase-js@2";
import { GoogleAuth } from "npm:google-auth-library@9";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const FCM_PROJECT_ID = Deno.env.get("FCM_PROJECT_ID")!;
const FCM_SERVICE_ACCOUNT_JSON = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON")!;
const WEBHOOK_SECRET = Deno.env.get("WEBHOOK_SECRET")!;

interface NotificationRecord {
  id: string;
  user_id: string;
  title: string;
  message: string;
  type: string;
  related_entity_id: string | null;
  read: boolean;
  created_at: string;
}

interface WebhookPayload {
  type: "INSERT" | "UPDATE" | "DELETE";
  table: string;
  record: NotificationRecord;
  schema: string;
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") {
    return json({ error: "Method not allowed" }, 405);
  }

  if (!WEBHOOK_SECRET || req.headers.get("x-webhook-secret") !== WEBHOOK_SECRET) {
    return json({ error: "Unauthorized" }, 401);
  }

  let payload: WebhookPayload;
  try {
    payload = await req.json();
  } catch {
    return json({ error: "Invalid JSON" }, 400);
  }

  if (payload.type !== "INSERT" || payload.table !== "notifications") {
    return json({ ignored: true });
  }

  const notification = payload.record;
  if (!notification?.user_id) {
    return json({ error: "Missing user_id" }, 400);
  }

  // Cliente admin: la función necesita leer y borrar tokens de cualquier usuario.
  const supabase = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY);

  const { data: tokens, error } = await supabase
    .from("push_tokens")
    .select("token")
    .eq("user_id", notification.user_id);

  if (error) {
    console.error("Failed to load push tokens:", error.message);
    return json({ error: "Failed to load tokens" }, 500);
  }

  if (!tokens || tokens.length === 0) {
    console.log(`No push tokens for user ${notification.user_id} — skipping.`);
    return json({ sent: 0, reason: "No tokens" });
  }

  let accessToken: string | null | undefined;
  try {
    const serviceAccount = JSON.parse(FCM_SERVICE_ACCOUNT_JSON);
    const auth = new GoogleAuth({
      credentials: serviceAccount,
      scopes: ["https://www.googleapis.com/auth/firebase.messaging"],
    });
    accessToken = await auth.getAccessToken();
  } catch (err) {
    console.error("Failed to authenticate with FCM:", err);
    return json({ error: "FCM authentication failed" }, 500);
  }

  if (!accessToken) {
    return json({ error: "Empty FCM access token" }, 500);
  }

  const fcmUrl = `https://fcm.googleapis.com/v1/projects/${FCM_PROJECT_ID}/messages:send`;
  let sent = 0;
  let failed = 0;

  for (const { token } of tokens) {
    const response = await fetch(fcmUrl, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${accessToken}`,
      },
      body: JSON.stringify({
        message: {
          token,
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
            },
          },
          apns: {
            payload: {
              aps: { sound: "default" },
            },
          },
        },
      }),
    });

    if (response.ok) {
      sent++;
      continue;
    }

    failed++;
    const errorBody = await response.text();
    console.error(`FCM error ${response.status} for ${token.slice(0, 12)}...: ${errorBody}`);

    // Token caducado o de otro proyecto: se elimina para no reintentar.
    if (/UNREGISTERED|SENDER_ID_MISMATCH/.test(errorBody)) {
      await supabase.from("push_tokens").delete().eq("token", token);
    }
  }

  return json({ sent, failed });
});
