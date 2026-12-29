import {
  enforceRateLimit,
  generateFriendCode,
  generateRecoveryKey,
  getAdminClient,
  getAnonClient,
  handleMethod,
  jsonResponse,
  normalizeUsername,
  parseJsonObject,
  readStringField,
  validatePassword,
  validateUsername,
} from "../_shared/common.ts";

const REGISTER_RATE_LIMIT_MAX = 10;
const REGISTER_RATE_LIMIT_WINDOW_SECONDS = 900; // 15 minutes

Deno.serve(async (req) => {
  const methodErr = handleMethod(req);
  if (methodErr) return methodErr;

  try {
    const admin = getAdminClient();
    const rateErr = await enforceRateLimit(
      req,
      admin,
      "auth-register",
      REGISTER_RATE_LIMIT_MAX,
      REGISTER_RATE_LIMIT_WINDOW_SECONDS,
    );
    if (rateErr) return rateErr;

    const body = await parseJsonObject(req);
    if (!body) {
      return jsonResponse({ error: "Invalid request payload." }, 400, req);
    }

    const rawUsername = readStringField(body, "username");
    const usernameLower = normalizeUsername(rawUsername);
    const rawDisplayName = readStringField(body, "display_name");
    const displayName = (rawDisplayName || rawUsername).trim().slice(0, 28) || usernameLower;
    const password = readStringField(body, "password");

    const userErr = validateUsername(usernameLower);
    if (userErr) return jsonResponse({ error: userErr }, 400, req);

    const passErr = validatePassword(password, usernameLower);
    if (passErr) return jsonResponse({ error: passErr }, 400, req);

    const { data: exists, error: existsErr } = await admin.rpc("monk_username_exists", {
      p_username_lower: usernameLower,
    });
    if (existsErr) {
      console.error("monk_username_exists error:", existsErr.message);
      return jsonResponse({ error: "Database error checking username." }, 500, req);
    }
    if (exists === true) {
      return jsonResponse({ error: "That username is already taken. Try another one." }, 409, req);
    }

    const syntheticEmail = `${crypto.randomUUID()}@accounts.monkapp.invalid`;
    const recoveryKey = generateRecoveryKey();

    // 1. Create Supabase Auth user with pre-confirmed synthetic email (zero real emails sent)
    const { data: created, error: createErr } = await admin.auth.admin.createUser({
      email: syntheticEmail,
      password,
      email_confirm: true,
      user_metadata: { username: usernameLower },
    });
    if (createErr || !created.user) {
      console.error("auth-register createUser error:", createErr?.message ?? "missing_user");
      return jsonResponse({ error: "Could not create account." }, 400, req);
    }

    const userId = created.user.id;

    // 2. Store private credential mapping + bcrypt recovery key hash
    const { error: credErr } = await admin.rpc("monk_create_account_creds", {
      p_user_id: userId,
      p_username_lower: usernameLower,
      p_synthetic_email: syntheticEmail,
      p_recovery_key: recoveryKey,
    });
    if (credErr) {
      console.error("monk_create_account_creds error:", credErr.message);
      const { error: cleanupErr } = await admin.auth.admin.deleteUser(userId);
      if (cleanupErr) {
        console.error("auth-register cleanup deleteUser error:", cleanupErr.message);
      }
      return jsonResponse({ error: "That username is already taken." }, 409, req);
    }

    // 3. Generate unique friend code and create profile
    let profile: Record<string, unknown> | null = null;
    for (let attempt = 0; attempt < 5; attempt++) {
      const friendCode = generateFriendCode();
      const { data: profData, error: profErr } = await admin
        .from("profiles")
        .insert({
          id: userId,
          username: usernameLower,
          display_name: displayName,
          friend_code: friendCode,
        })
        .select("*")
        .single();
      if (!profErr && profData) {
        profile = profData;
        break;
      }
      console.error("auth-register profile insert error:", profErr?.message ?? "profile_insert_failed");
      if (profErr && profErr.code !== "23505") {
        break;
      }
    }

    if (!profile) {
      const { error: cleanupErr } = await admin.auth.admin.deleteUser(userId);
      if (cleanupErr) {
        console.error("auth-register cleanup deleteUser error:", cleanupErr.message);
      }
      return jsonResponse({ error: "Could not initialize profile." }, 500, req);
    }

    // 4. Issue real Supabase Auth JWT session
    const anon = getAnonClient();
    const { data: signInData, error: signInErr } = await anon.auth.signInWithPassword({
      email: syntheticEmail,
      password,
    });
    if (signInErr || !signInData.session) {
      console.error("auth-register signIn error:", signInErr?.message ?? "missing_session");
      return jsonResponse({ error: "Account created, please sign in manually." }, 201, req);
    }

    return jsonResponse(
      {
        access_token: signInData.session.access_token,
        refresh_token: signInData.session.refresh_token,
        expires_at: signInData.session.expires_at ?? 0,
        user_id: userId,
        profile,
        recovery_key: recoveryKey, // Returned ONCE only!
      },
      200,
      req,
    );
  } catch (err) {
    console.error("auth-register unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ error: "Registration service unavailable." }, 500, req);
  }
});
