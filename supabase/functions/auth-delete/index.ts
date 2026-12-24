import { getAdminClient, handleOptions, jsonResponse, requireUser } from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

  try {
    const admin = getAdminClient();
    const { user, error } = await requireUser(req, admin);
    if (error || !user) return error!;

    // Deletes auth.users row; ON DELETE CASCADE removes private creds, profile, friendships, and synced stats
    const { error: delErr } = await admin.auth.admin.deleteUser(user.id);
    if (delErr) {
      return jsonResponse({ error: "Could not delete account." }, 500);
    }

    return jsonResponse({ deleted: true });
  } catch {
    return jsonResponse({ error: "Account deletion failed." }, 500);
  }
});
