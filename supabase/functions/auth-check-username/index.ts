import { getAdminClient, handleOptions, jsonResponse, normalizeUsername, validateUsername } from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

  try {
    const body = await req.json();
    const usernameLower = normalizeUsername(String(body.username ?? ""));
    const validationErr = validateUsername(usernameLower);
    if (validationErr) {
      return jsonResponse({ available: false, error: validationErr }, 200);
    }

    const admin = getAdminClient();
    const { data, error } = await admin.rpc("monk_username_exists", {
      p_username_lower: usernameLower,
    });
    if (error) {
      return jsonResponse({ available: false, error: "Could not verify username." }, 500);
    }
    return jsonResponse({ available: data !== true, username: usernameLower });
  } catch {
    return jsonResponse({ error: "Invalid request payload." }, 400);
  }
});
