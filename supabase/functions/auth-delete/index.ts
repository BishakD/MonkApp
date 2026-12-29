import {
  getAdminClient,
  handleMethod,
  jsonResponse,
  requireVerifiedUser,
} from "../_shared/common.ts";

Deno.serve(async (req) => {
  const methodErr = handleMethod(req);
  if (methodErr) return methodErr;

  try {
    const admin = getAdminClient();
    const { user, error } = await requireVerifiedUser(req, admin);
    if (error || !user) return error!;

    // Deletes auth.users row; ON DELETE CASCADE removes private creds, profile, friendships, and synced stats
    const { error: delErr } = await admin.auth.admin.deleteUser(user.id);
    if (delErr) {
      console.error("auth-delete error:", delErr.message);
      return jsonResponse({ error: "Could not delete account." }, 500, req);
    }

    return jsonResponse({ deleted: true }, 200, req);
  } catch (err) {
    console.error("auth-delete unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ error: "Account deletion failed." }, 500, req);
  }
});
