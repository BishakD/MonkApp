import { generateFriendCode, getAdminClient, handleOptions, jsonResponse, requireUser } from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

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
        return jsonResponse({ friend_code: data.friend_code });
      }
    }
    return jsonResponse({ error: "Could not rotate friend code. Try again." }, 500);
  } catch {
    return jsonResponse({ error: "Request failed." }, 500);
  }
});
