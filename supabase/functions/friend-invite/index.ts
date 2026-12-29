import {
  canonicalPair,
  getAdminClient,
  handleMethod,
  jsonResponse,
  normalizeFriendCode,
  parseJsonObject,
  readStringField,
  requireUser,
} from "../_shared/common.ts";

Deno.serve(async (req) => {
  const methodErr = handleMethod(req);
  if (methodErr) return methodErr;

  try {
    const admin = getAdminClient();
    const { user, error } = await requireUser(req, admin);
    if (error || !user) return error!;

    const body = await parseJsonObject(req);
    if (!body) {
      return jsonResponse({ error: "Invalid request payload." }, 400, req);
    }

    const code = normalizeFriendCode(readStringField(body, "friend_code"));
    if (code.length !== 8) {
      return jsonResponse({ error: "Enter a valid 8-character friend code." }, 400, req);
    }

    const { data: target, error: findErr } = await admin
      .from("profiles")
      .select("id, username, display_name, auto_accept_friends")
      .eq("friend_code", code)
      .maybeSingle();

    if (findErr) {
      console.error("friend-invite target lookup error:", findErr.message);
      return jsonResponse({ error: "Could not look up friend code." }, 500, req);
    }
    if (!target) {
      return jsonResponse({ error: "No user found with that friend code." }, 404, req);
    }
    if (target.id === user.id) {
      return jsonResponse({ error: "That is your own friend code!" }, 400, req);
    }

    const [userA, userB] = canonicalPair(user.id, target.id);
    const { data: existing, error: existingErr } = await admin
      .from("friendships")
      .select("user_a, user_b, requester_id, status")
      .eq("user_a", userA)
      .eq("user_b", userB)
      .maybeSingle();

    if (existingErr) {
      console.error("friend-invite existing lookup error:", existingErr.message);
      return jsonResponse({ error: "Could not check friend status." }, 500, req);
    }

    if (existing) {
      if (existing.status === "blocked") {
        return jsonResponse({ error: "Unable to connect with this user." }, 403, req);
      }
      if (existing.status === "accepted") {
        return jsonResponse(
          { status: "accepted", username: target.username, message: "Already friends!" },
          200,
          req,
        );
      }
      if (existing.requester_id === target.id) {
        // Mutual request — auto-accept immediately, guarded against concurrent block/delete.
        const { data: accepted, error: acceptErr } = await admin
          .from("friendships")
          .update({ status: "accepted" })
          .eq("user_a", userA)
          .eq("user_b", userB)
          .eq("status", "pending")
          .eq("requester_id", target.id)
          .select("status")
          .maybeSingle();

        if (acceptErr) {
          console.error("friend-invite mutual accept error:", acceptErr.message);
          return jsonResponse({ error: "Could not accept friend request." }, 500, req);
        }
        if (!accepted) {
          return jsonResponse({ error: "Friend request state changed. Please retry." }, 409, req);
        }
        return jsonResponse(
          {
            status: "accepted",
            username: target.username,
            message: `You and @${target.username} are now friends!`,
          },
          200,
          req,
        );
      }
      return jsonResponse(
        {
          status: "pending",
          username: target.username,
          message: "Friend request already sent.",
        },
        200,
        req,
      );
    }

    const newStatus = target.auto_accept_friends ? "accepted" : "pending";
    const { error: insertErr } = await admin.from("friendships").insert({
      user_a: userA,
      user_b: userB,
      requester_id: user.id,
      status: newStatus,
    });
    if (insertErr) {
      if (insertErr.code === "23505") {
        return jsonResponse({ error: "Friend request state changed. Please retry." }, 409, req);
      }
      console.error("friend-invite insert error:", insertErr.message);
      return jsonResponse({ error: "Could not send friend request." }, 500, req);
    }

    return jsonResponse(
      {
        status: newStatus,
        username: target.username,
        message:
          newStatus === "accepted"
            ? `Connected with @${target.username}!`
            : `Request sent to @${target.username}`,
      },
      200,
      req,
    );
  } catch (err) {
    console.error("friend-invite unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ error: "Could not send friend request." }, 500, req);
  }
});
