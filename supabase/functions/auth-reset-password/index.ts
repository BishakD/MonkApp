import {
  generateRecoveryKey,
  getAdminClient,
  handleOptions,
  jsonResponse,
  normalizeRecoveryKey,
  normalizeUsername,
  validatePassword,
} from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

  try {
    const body = await req.json();
    const usernameLower = normalizeUsername(String(body.username ?? ""));
    const recoveryKey = normalizeRecoveryKey(String(body.recovery_key ?? ""));
    const newPassword = String(body.new_password ?? "");

    if (!usernameLower || !recoveryKey) {
      return jsonResponse({ error: "Enter username and recovery key." }, 400);
    }

    const passErr = validatePassword(newPassword, usernameLower);
    if (passErr) return jsonResponse({ error: passErr }, 400);

    const admin = getAdminClient();
    const { data: rows, error: lookupErr } = await admin.rpc("monk_lookup_creds", {
      p_username_lower: usernameLower,
    });
    if (lookupErr) return jsonResponse({ error: "Reset service unavailable." }, 500);

    const cred = Array.isArray(rows) ? rows[0] : rows;
    if (!cred) {
      return jsonResponse({ error: "Invalid username or recovery key." }, 401);
    }

    if (cred.reset_locked_until && new Date(cred.reset_locked_until).getTime() > Date.now()) {
      return jsonResponse({ error: "Too many failed resets. Try again in 30 minutes." }, 429);
    }

    const newRecoveryKey = generateRecoveryKey();
    const { data: ok, error: verifyErr } = await admin.rpc("monk_verify_and_rotate_recovery", {
      p_user_id: cred.user_id,
      p_recovery_key: recoveryKey,
      p_new_recovery_key: newRecoveryKey,
    });
    if (verifyErr || ok !== true) {
      return jsonResponse({ error: "Invalid username or recovery key." }, 401);
    }

    const { error: updateErr } = await admin.auth.admin.updateUserById(cred.user_id, {
      password: newPassword,
    });
    if (updateErr) {
      return jsonResponse({ error: "Could not update password." }, 500);
    }

    return jsonResponse({
      success: true,
      recovery_key: newRecoveryKey, // Fresh replacement key shown once!
      message: "Password updated. Save your new recovery key!",
    });
  } catch {
    return jsonResponse({ error: "Invalid request payload." }, 400);
  }
});
