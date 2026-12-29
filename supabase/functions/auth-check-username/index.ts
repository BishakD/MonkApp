import {
  enforceRateLimit,
  getAdminClient,
  handleMethod,
  jsonResponse,
  normalizeUsername,
  parseJsonObject,
  readStringField,
  validateUsername,
} from "../_shared/common.ts";

const CHECK_USERNAME_RATE_LIMIT_MAX = 30;
const CHECK_USERNAME_RATE_LIMIT_WINDOW_SECONDS = 60; // 1 minute

Deno.serve(async (req) => {
  const methodErr = handleMethod(req);
  if (methodErr) return methodErr;

  try {
    const admin = getAdminClient();
    const rateErr = await enforceRateLimit(
      req,
      admin,
      "auth-check-username",
      CHECK_USERNAME_RATE_LIMIT_MAX,
      CHECK_USERNAME_RATE_LIMIT_WINDOW_SECONDS,
    );
    if (rateErr) return rateErr;

    const body = await parseJsonObject(req);
    if (!body) {
      return jsonResponse({ error: "Invalid request payload." }, 400, req);
    }

    const usernameLower = normalizeUsername(readStringField(body, "username"));
    const validationErr = validateUsername(usernameLower);
    if (validationErr) {
      return jsonResponse({ available: false, error: validationErr }, 200, req);
    }

    const { data, error } = await admin.rpc("monk_username_exists", {
      p_username_lower: usernameLower,
    });
    if (error) {
      console.error("auth-check-username error:", error.message);
      return jsonResponse({ available: false, error: "Could not verify username." }, 500, req);
    }
    return jsonResponse({ available: data !== true, username: usernameLower }, 200, req);
  } catch (err) {
    console.error("auth-check-username unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ available: false, error: "Could not verify username." }, 500, req);
  }
});
