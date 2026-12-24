import {
  canonicalPair,
  getAdminClient,
  handleOptions,
  jsonResponse,
  normalizeFriendCode,
  requireUser,
} from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

  try {
    const admin = getAdminClient();
    const { user, error } = await requireUser(req, admin);
    if (error || !user) return error!;

    const body = await req.json();
    const code = normalizeFriendCode(String(body.friend_code ?? ""));
    if (code.length !== 8) {
      return jsonResponse({ error: "Enter a valid 8-character friend code." }, 400);
    }

    const { data: target, error: findErr } = await admin
      .from("profiles")
      .select("id, username, display_name, auto_accept_friends")
      .eq("friend_code", code)
      .maybeSingle();

    if (findErr || !target) {
      return jsonResponse({ error: "No monk found with that friend code." }, 404);
    }
    if (target.id === user.id) {
      return jsonResponse({ error: "That is your own friend code!" }, 400);
    }

    const [userA, userB] = canonicalPair(user.id, target.id);
    const { data: existing } = await admin
      .from("friendships")
      .select("*")
      .eq("user_a", userA)
      .eq("user_b", userB)
      .maybeSingle();

    if (existing) {
      if (existing.status === "blocked") {
        return jsonResponse({ error: "Unable to connect with this user." }, 403);
      }
      if (existing.status === "accepted") {
        return jsonResponse({ status: "accepted", username: target.username, message: "Already friends!" });
      }
      if (existing.requester_id === target.id) {
        // Mutual request — auto-accept immediately!
        await admin
          .from("friendships")
          .update({ status: "accepted" })
          .eq("user_a", userA)
          .eq("user_b", userB);
        return jsonResponse({
          status: "accepted",
          username: target.username,
          message: `You and @${target.username} are now friends!`,
        });
      }
      return jsonResponse({
        status: "pending",
        username: target.username,
        message: "Friend request already sent.",
      });
    }

    const newStatus = target.auto_accept_friends ? "accepted" : "pending";
    const { error: insertErr } = await admin.from("friendships").insert({
      user_a: userA,
      user_b: userB,
      requester_id: user.id,
      status: newStatus,
    });
    if (insertErr) {
      return jsonResponse({ error: "Could not send friend request." }, 500);
    }

    return jsonResponse({
      status: newStatus,
      username: target.username,
      message:
        newStatus === "accepted"
          ? `Connected with @${target.username}!`
          : `Request sent to @${target.username}`,
    });
  } catch {
    return jsonResponse({ error: "Invalid request payload." }, 400);
  }
});
