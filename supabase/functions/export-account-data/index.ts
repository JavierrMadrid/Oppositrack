/**
 * Supabase Edge Function: export-account-data
 *
 * Devuelve un JSON con los datos personales del usuario autenticado.
 * Usa service_role para leer todas las tablas sin depender de la paginación
 * de PostgREST en el cliente.
 *
 * Despliegue:
 *   supabase functions deploy export-account-data --use-api
 */

import { createClient } from "jsr:@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SUPABASE_ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY")!;
const SUPABASE_SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

interface AuthUser {
  id: string;
  email?: string;
  phone?: string;
  created_at?: string;
  email_confirmed_at?: string;
  last_sign_in_at?: string;
  user_metadata?: Record<string, unknown>;
  app_metadata?: Record<string, unknown>;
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

  const userId = user.id;

  const select = async (promise: PromiseLike<{ data: unknown; error: { message: string } | null }>) => {
    const { data, error } = await promise;
    if (error) throw new Error(error.message);
    return data;
  };

  try {
    const profile = await select(
      admin.from("profiles").select("*").eq("id", userId).maybeSingle(),
    ) as Record<string, unknown> | null;

    const oppositionId = profile?.opposition_id as string | null | undefined;

    const trainings = await select(
      admin
        .from("trainings")
        .select("*")
        .or(`client_id.eq.${userId},trainer_id.eq.${userId}`)
        .order("scheduled_date", { ascending: true }),
    ) as Array<Record<string, unknown>>;

    const trainingIds = trainings.map((row) => row.id as string);

    const trainingExercises = trainingIds.length
      ? await select(
        admin.from("training_exercises").select("*").in("training_id", trainingIds),
      ) as Array<Record<string, unknown>>
      : [];

    const testResults = await select(
      admin.from("test_results").select("*").eq("client_id", userId),
    ) as Array<Record<string, unknown>>;

    const testGoals = await select(
      admin.from("test_goals").select("*").eq("client_id", userId),
    ) as Array<Record<string, unknown>>;

    const groupMemberships = await select(
      admin.from("group_memberships").select("*").eq("client_id", userId),
    ) as Array<Record<string, unknown>>;

    const memberGroupIds = groupMemberships.map((row) => row.group_id as string);

    const ownedGroups = await select(
      admin.from("trainer_groups").select("*").eq("trainer_id", userId),
    ) as Array<Record<string, unknown>>;

    const memberGroups = memberGroupIds.length
      ? await select(
        admin.from("trainer_groups").select("*").in("id", memberGroupIds),
      ) as Array<Record<string, unknown>>
      : [];

    const groupsById = new Map<string, Record<string, unknown>>();
    [...ownedGroups, ...memberGroups].forEach((group) => {
      groupsById.set(group.id as string, group);
    });

    const messages = await select(
      admin
        .from("messages")
        .select("*")
        .or(`trainer_id.eq.${userId},client_id.eq.${userId}`)
        .order("created_at", { ascending: true }),
    ) as Array<Record<string, unknown>>;

    const notifications = await select(
      admin.from("notifications").select("*").eq("user_id", userId),
    ) as Array<Record<string, unknown>>;

    const invitationsByParticipant = await select(
      admin
        .from("trainer_invitations")
        .select("*")
        .or(`trainer_id.eq.${userId},client_id.eq.${userId}`),
    ) as Array<Record<string, unknown>>;

    const invitationsByEmail = user.email
      ? await select(
        admin.from("trainer_invitations").select("*").ilike("client_email", user.email),
      ) as Array<Record<string, unknown>>
      : [];

    const invitationsById = new Map<string, Record<string, unknown>>();
    [...invitationsByParticipant, ...invitationsByEmail].forEach((invitation) => {
      invitationsById.set(invitation.id as string, invitation);
    });
    const invitations = [...invitationsById.values()];

    const templates = await select(
      admin.from("training_templates").select("*").eq("trainer_id", userId),
    ) as Array<Record<string, unknown>>;

    const templateIds = templates.map((row) => row.id as string);

    const templateExercises = templateIds.length
      ? await select(
        admin.from("template_exercises").select("*").in("template_id", templateIds),
      ) as Array<Record<string, unknown>>
      : [];

    const comments = await select(
      admin.from("comments").select("*").eq("author_id", userId),
    ) as Array<Record<string, unknown>>;

    const attachments = await select(
      admin.from("attachments").select("*").eq("uploaded_by", userId),
    ) as Array<Record<string, unknown>>;

    const pushTokens = await select(
      admin.from("push_tokens").select("*").eq("user_id", userId),
    ) as Array<Record<string, unknown>>;

    const oppositionCalls = await select(
      admin.from("opposition_calls").select("*").eq("created_by", userId),
    ) as Array<Record<string, unknown>>;

    const oppositionType = oppositionId
      ? await select(
        admin.from("opposition_types").select("*").eq("id", oppositionId).maybeSingle(),
      ) as Record<string, unknown> | null
      : null;

    const physicalTests = oppositionId
      ? await select(
        admin.from("physical_tests").select("*").eq("opposition_type_id", oppositionId),
      ) as Array<Record<string, unknown>>
      : [];

    const authUser: AuthUser = {
      id: user.id,
      email: user.email,
      phone: user.phone,
      created_at: user.created_at,
      email_confirmed_at: user.email_confirmed_at,
      last_sign_in_at: user.last_sign_in_at,
      user_metadata: user.user_metadata,
      app_metadata: user.app_metadata,
    };

    const exportData = {
      format_version: "1.0",
      exported_at: new Date().toISOString(),
      account: authUser,
      profile,
      opposition_type: oppositionType,
      physical_tests: physicalTests,
      trainings,
      training_exercises: trainingExercises,
      test_results: testResults,
      test_goals: testGoals,
      groups: [...groupsById.values()],
      group_memberships: groupMemberships,
      messages,
      notifications,
      trainer_invitations: invitations,
      training_templates: templates,
      template_exercises: templateExercises,
      comments,
      attachments,
      push_tokens: pushTokens,
      opposition_calls_created: oppositionCalls,
    };

    return new Response(JSON.stringify(exportData, null, 2), {
      status: 200,
      headers: {
        "Content-Type": "application/json; charset=utf-8",
        "Content-Disposition": 'attachment; filename="oppositrack-data.json"',
      },
    });
  } catch (error) {
    console.error("Error exportando datos:", error);
    return json({ error: "No se pudieron exportar los datos" }, 500);
  }
});
