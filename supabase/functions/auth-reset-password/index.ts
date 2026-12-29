import {
  generateRecoveryKey,
  getAdminClient,
  handleMethod,
  jsonResponse,
  normalizeRecoveryKey,
  normalizeUsername,
  parseJsonObject,
  readStringField,
  validatePassword,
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
    const recoveryKey = normalizeRecoveryKey(readStringField(body, "recovery_key"));
    const newPassword = readStringField(body, "new_password");

    if (!usernameLower || !recoveryKey) {
      return jsonResponse({ error: "Enter username and recovery key." }, 400, req);
    }

    const passErr = validatePassword(newPassword, usernameLower);
    if (passErr) return jsonResponse({ error: passErr }, 400, req);

    const admin = getAdminClient();
    const { data: rows, error: lookupErr } = await admin.rpc("monk_lookup_creds", {
      p_username_lower: usernameLower,
    });
    if (lookupErr) {
      console.error("auth-reset-password lookup error:", lookupErr.message);
      return jsonResponse({ error: "Reset service unavailable." }, 500, req);
    }

    const cred = Array.isArray(rows) ? rows[0] : rows;
    if (!cred) {
      const { error: dummyErr } = await admin.rpc("monk_dummy_password_check", {
        p_input: recoveryKey.slice(0, 72),
      });
      if (dummyErr) {
        console.error("monk_dummy_password_check error:", dummyErr.message);
      }
      return jsonResponse({ error: "Invalid username or recovery key." }, 401, req);
    }

    if (cred.reset_locked_until && new Date(cred.reset_locked_until).getTime() > Date.now()) {
      return jsonResponse({ error: "Too many failed resets. Try again in 30 minutes." }, 429, req);
    }

    // Phase 1: verify recovery key WITHOUT rotating recovery_key_hash.
    const { data: verified, error: verifyErr } = await admin.rpc("monk_verify_recovery_only", {
      p_user_id: cred.user_id,
      p_recovery_key: recoveryKey,
    });
    if (verifyErr) {
      console.error("monk_verify_recovery_only error:", verifyErr.message);
      return jsonResponse({ error: "Reset service unavailable." }, 500, req);
    }
    if (verified !== true) {
      return jsonResponse({ error: "Invalid username or recovery key." }, 401, req);
    }

    // Phase 2: update Auth password first; if this fails, the old recovery key stays intact.
    const { error: updateErr } = await admin.auth.admin.updateUserById(cred.user_id, {
      password: newPassword,
    });
    if (updateErr) {
      console.error("updateUserById error:", updateErr.message);
      return jsonResponse(
        { error: "Could not update password. Your recovery key was not changed." },
        500,
        req,
      );
    }

    // Phase 3: rotate recovery key only after password update succeeded (compare-and-swap).
    const newRecoveryKey = generateRecoveryKey();
    const { data: rotated, error: rotateErr } = await admin.rpc("monk_commit_recovery_rotation", {
      p_user_id: cred.user_id,
      p_expected_recovery_key: recoveryKey,
      p_new_recovery_key: newRecoveryKey,
    });
    if (rotateErr || rotated !== true) {
      console.error("monk_commit_recovery_rotation error:", rotateErr?.message ?? "cas_mismatch");
      return jsonResponse(
        {
          error:
            "Password updated, but we could not rotate your recovery key. Please sign in or retry reset to generate a new key.",
        },
        500,
        req,
      );
    }

    return jsonResponse(
      {
        success: true,
        recovery_key: newRecoveryKey, // Fresh replacement key shown once!
        message: "Password updated. Save your new recovery key!",
      },
      200,
      req,
    );
  } catch (err) {
    console.error("auth-reset-password unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ error: "Reset service unavailable." }, 500, req);
  }
});
