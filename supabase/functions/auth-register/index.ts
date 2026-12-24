import {
  generateFriendCode,
  generateRecoveryKey,
  getAdminClient,
  getAnonClient,
  handleOptions,
  jsonResponse,
  normalizeUsername,
  validatePassword,
  validateUsername,
} from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

  try {
    const body = await req.json();
    const rawUsername = String(body.username ?? "");
    const usernameLower = normalizeUsername(rawUsername);
    const displayName = String(body.display_name ?? rawUsername).trim().slice(0, 28) || usernameLower;
    const password = String(body.password ?? "");

    const userErr = validateUsername(usernameLower);
    if (userErr) return jsonResponse({ error: userErr }, 400);

    const passErr = validatePassword(password, usernameLower);
    if (passErr) return jsonResponse({ error: passErr }, 400);

    const admin = getAdminClient();
    const { data: exists, error: existsErr } = await admin.rpc("monk_username_exists", {
      p_username_lower: usernameLower,
    });
    if (existsErr) return jsonResponse({ error: "Database error checking username." }, 500);
    if (exists === true) {
      return jsonResponse({ error: "That username is already taken. Try another one." }, 409);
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
      return jsonResponse({ error: createErr?.message ?? "Could not create account." }, 400);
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
      await admin.auth.admin.deleteUser(userId);
      return jsonResponse({ error: "That username is already taken." }, 409);
    }

    // 3. Generate unique friend code and create profile
    let profile: Record<string, unknown> | null = null;
    let lastInsertErr: string | null = null;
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
      lastInsertErr = profErr?.message ?? "profile_insert_failed";
    }

    if (!profile) {
      await admin.auth.admin.deleteUser(userId);
      return jsonResponse({ error: lastInsertErr ?? "Could not initialize profile." }, 500);
    }

    // 4. Issue real Supabase Auth JWT session
    const anon = getAnonClient();
    const { data: signInData, error: signInErr } = await anon.auth.signInWithPassword({
      email: syntheticEmail,
      password,
    });
    if (signInErr || !signInData.session) {
      return jsonResponse({ error: "Account created, please sign in manually." }, 201);
    }

    return jsonResponse({
      access_token: signInData.session.access_token,
      refresh_token: signInData.session.refresh_token,
      expires_at: signInData.session.expires_at ?? 0,
      user_id: userId,
      profile,
      recovery_key: recoveryKey, // Returned ONCE only!
    });
  } catch {
    return jsonResponse({ error: "Invalid request payload." }, 400);
  }
});
