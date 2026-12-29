import {
  generateFriendCode,
  getAdminClient,
  handleMethod,
  jsonResponse,
  requireUser,
} from "../_shared/common.ts";

Deno.serve(async (req) => {
  const methodErr = handleMethod(req);
  if (methodErr) return methodErr;

  try {
    const admin = getAdminClient();
    const { user, error } = await requireUser(req, admin);
    if (error || !user) return error!;

    for (let attempt = 0; attempt < 5; attempt++) {
      const nextCode = generateFriendCode();
      const { data, error: updErr } = await admin
        .from("profiles")
        .update({ friend_code: nextCode })
        .eq("id", user.id)
        .select("friend_code")
        .single();
      if (!updErr && data) {
        return jsonResponse({ friend_code: data.friend_code }, 200, req);
      }
      if (updErr && updErr.code !== "23505") {
        console.error("friend-rotate-code error:", updErr.message);
        return jsonResponse({ error: "Could not rotate friend code. Try again." }, 500, req);
      }
    }
    return jsonResponse({ error: "Could not rotate friend code. Try again." }, 500, req);
  } catch (err) {
    console.error("friend-rotate-code unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ error: "Request failed." }, 500, req);
  }
});
