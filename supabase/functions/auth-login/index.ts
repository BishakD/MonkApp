import {
  getAdminClient,
  getAnonClient,
  handleMethod,
  jsonResponse,
  normalizeUsername,
  parseJsonObject,
  readStringField,
} from "../_shared/common.ts";

Deno.serve(async (req) => {
  const methodErr = handleMethod(req);
  if (methodErr) return methodErr;

  try {
    const body = await parseJsonObject(req);
    if (!body) {
      return jsonResponse({ error: "Invalid request payload." }, 400, req);
    }

    const usernameLower = normalizeUsername(readStringField(body, "username"));
    const password = readStringField(body, "password");

    if (!usernameLower || !password) {
      return jsonResponse({ error: "Enter both username and password." }, 400, req);
    }

    const admin = getAdminClient();
    const { data: rows, error: lookupErr } = await admin.rpc("monk_lookup_creds", {
      p_username_lower: usernameLower,
    });
    if (lookupErr) {
      console.error("auth-login lookup error:", lookupErr.message);
      return jsonResponse({ error: "Sign-in service unavailable." }, 500, req);
    }

    const cred = Array.isArray(rows) ? rows[0] : rows;
    if (!cred) {
      // Equalize latency against existing accounts to avoid username enumeration via timing.
      const { error: dummyErr } = await admin.rpc("monk_dummy_password_check", {
        p_input: password.slice(0, 72),
      });
      if (dummyErr) {
        console.error("monk_dummy_password_check error:", dummyErr.message);
      }
      return jsonResponse({ error: "Invalid username or password." }, 401, req);
    }

    if (cred.login_locked_until && new Date(cred.login_locked_until).getTime() > Date.now()) {
      return jsonResponse({ error: "Too many attempts. Try again in 15 minutes." }, 429, req);
    }

    const anon = getAnonClient();
    const { data: signInData, error: signInErr } = await anon.auth.signInWithPassword({
      email: cred.synthetic_email,
      password,
    });

    if (signInErr || !signInData.session) {
      const { error: failRecErr } = await admin.rpc("monk_record_login_result", {
        p_user_id: cred.user_id,
        p_success: false,
      });
      if (failRecErr) {
        console.error("monk_record_login_result (fail) error:", failRecErr.message);
      }
      return jsonResponse({ error: "Invalid username or password." }, 401, req);
    }

    const { error: okRecErr } = await admin.rpc("monk_record_login_result", {
      p_user_id: cred.user_id,
      p_success: true,
    });
    if (okRecErr) {
      console.error("monk_record_login_result (ok) error:", okRecErr.message);
    }

    const { data: profile, error: profileErr } = await admin
      .from("profiles")
      .select("*")
      .eq("id", cred.user_id)
      .single();
    if (profileErr || !profile) {
      console.error("auth-login profile error:", profileErr?.message ?? "missing_profile");
      return jsonResponse({ error: "Could not load user profile." }, 500, req);
    }

    return jsonResponse(
      {
        access_token: signInData.session.access_token,
        refresh_token: signInData.session.refresh_token,
        expires_at: signInData.session.expires_at ?? 0,
        user_id: cred.user_id,
        profile,
      },
      200,
      req,
    );
  } catch (err) {
    console.error("auth-login unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ error: "Sign-in service unavailable." }, 500, req);
  }
});
