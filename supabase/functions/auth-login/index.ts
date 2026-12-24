import { getAdminClient, getAnonClient, handleOptions, jsonResponse, normalizeUsername } from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

  try {
    const body = await req.json();
    const usernameLower = normalizeUsername(String(body.username ?? ""));
    const password = String(body.password ?? "");

    if (!usernameLower || !password) {
      return jsonResponse({ error: "Enter both username and password." }, 400);
    }

    const admin = getAdminClient();
    const { data: rows, error: lookupErr } = await admin.rpc("monk_lookup_creds", {
      p_username_lower: usernameLower,
    });
    if (lookupErr) return jsonResponse({ error: "Sign-in service unavailable." }, 500);

    const cred = Array.isArray(rows) ? rows[0] : rows;
    if (!cred) {
      return jsonResponse({ error: "Invalid username or password." }, 401);
    }

    if (cred.login_locked_until && new Date(cred.login_locked_until).getTime() > Date.now()) {
      return jsonResponse({ error: "Too many attempts. Try again in 15 minutes." }, 429);
    }

    const anon = getAnonClient();
    const { data: signInData, error: signInErr } = await anon.auth.signInWithPassword({
      email: cred.synthetic_email,
      password,
    });

    if (signInErr || !signInData.session) {
      await admin.rpc("monk_record_login_result", { p_user_id: cred.user_id, p_success: false });
      return jsonResponse({ error: "Invalid username or password." }, 401);
    }

    await admin.rpc("monk_record_login_result", { p_user_id: cred.user_id, p_success: true });

    const { data: profile } = await admin
      .from("profiles")
      .select("*")
      .eq("id", cred.user_id)
      .single();

    return jsonResponse({
      access_token: signInData.session.access_token,
      refresh_token: signInData.session.refresh_token,
      expires_at: signInData.session.expires_at ?? 0,
      user_id: cred.user_id,
      profile,
    });
  } catch {
    return jsonResponse({ error: "Invalid request payload." }, 400);
  }
});
