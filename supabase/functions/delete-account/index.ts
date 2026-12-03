/**
 * Supabase Edge Function: delete-account
 *
 * Elimina la cuenta del usuario autenticado y sus datos asociados.
 * - Valida el JWT del usuario con la anon key.
 * - Borra el avatar de profile-images (best effort).
 * - Borra auth.users con service_role; las FKs en cascada limpian el resto.
 *
 * Despliegue:
 *   supabase functions deploy delete-account --use-api
 */

import { createClient } from "jsr:@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SUPABASE_ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY")!;
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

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

  const authHeader = req.headers.get("Authorization") ?? "";
  if (!authHeader.startsWith("Bearer ")) {
    return json({ error: "Unauthorized" }, 401);
  }

  const jwt = authHeader.slice("Bearer ".length);
  const userClient = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  const { data: { user }, error: authError } = await userClient.auth.getUser(jwt);
  if (authError || !user) {
    return json({ error: "Unauthorized" }, 401);
  }

  const admin = createClient(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  // El avatar no bloquea el borrado de la cuenta.
  try {
    await admin.storage.from("profile-images").remove([`${user.id}.jpg`]);
  } catch (error) {
    console.error("No se pudo borrar el avatar:", error);
  }

  // Las invitaciones pendientes pueden tener el email del cliente sin client_id.
  const { error: invitationByIdError } = await admin
    .from("trainer_invitations")
    .delete()
    .eq("client_id", user.id);
  if (invitationByIdError) {
    console.error("No se pudieron borrar las invitaciones por client_id:", invitationByIdError.message);
    return json({ error: "No se pudo eliminar la cuenta" }, 500);
  }

  if (user.email) {
    const { error: invitationByEmailError } = await admin
      .from("trainer_invitations")
      .delete()
      .ilike("client_email", user.email);
    if (invitationByEmailError) {
      console.error("No se pudieron borrar las invitaciones por email:", invitationByEmailError.message);
      return json({ error: "No se pudo eliminar la cuenta" }, 500);
    }
  }

  const { error: deleteError } = await admin.auth.admin.deleteUser(user.id);
  if (deleteError) {
    console.error("No se pudo borrar auth.users:", deleteError.message);
    return json({ error: "No se pudo eliminar la cuenta" }, 500);
  }

  console.log(`Cuenta eliminada: ${user.id}`);
  return json({ success: true });
});
