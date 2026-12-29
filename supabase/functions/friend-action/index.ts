import {
  canonicalPair,
  getAdminClient,
  handleMethod,
  isValidUuid,
  jsonResponse,
  parseJsonObject,
  readStringField,
  requireUser,
} from "../_shared/common.ts";

const ALLOWED_ACTIONS = new Set(["accept", "decline", "remove", "block"]);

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

    const targetId = readStringField(body, "target_user_id").trim().toLowerCase();
    const action = readStringField(body, "action").trim().toLowerCase();

    if (!ALLOWED_ACTIONS.has(action)) {
      return jsonResponse({ error: "Unknown action." }, 400, req);
    }
    if (!isValidUuid(targetId) || targetId === user.id) {
      return jsonResponse({ error: "Invalid friend user." }, 400, req);
    }

    const [userA, userB] = canonicalPair(user.id, targetId);

    const { data: existing, error: fetchErr } = await admin
      .from("friendships")
      .select("user_a, user_b, requester_id, status, blocked_by")
      .eq("user_a", userA)
      .eq("user_b", userB)
      .maybeSingle();

    if (fetchErr) {
      console.error("friend-action lookup error:", fetchErr.message);
      return jsonResponse({ error: "Could not load friendship status." }, 500, req);
    }

    // A blocked user must never inspect, delete, accept, or hijack the blocker's record.
    if (existing?.status === "blocked" && existing.blocked_by !== user.id) {
      return jsonResponse({ error: "Unable to modify this relationship." }, 403, req);
    }

    if (action === "accept") {
      if (!existing || existing.status !== "pending" || existing.requester_id === user.id) {
        return jsonResponse({ error: "No incoming request to accept." }, 404, req);
      }
      const { data: updated, error: updErr } = await admin
        .from("friendships")
        .update({ status: "accepted" })
        .eq("user_a", userA)
        .eq("user_b", userB)
        .eq("status", "pending")
        .neq("requester_id", user.id)
        .select("status")
        .maybeSingle();

      if (updErr) {
        console.error("friend-action accept error:", updErr.message);
        return jsonResponse({ error: "Could not accept friend request." }, 500, req);
      }
      if (!updated) {
        return jsonResponse({ error: "No incoming request to accept." }, 404, req);
      }
      return jsonResponse({ status: "accepted" }, 200, req);
    }

    if (action === "decline" || action === "remove") {
      if (!existing) {
        return jsonResponse({ status: "removed" }, 200, req);
      }
      const { data: deleted, error: delErr } = await admin
        .from("friendships")
        .delete()
        .eq("user_a", userA)
        .eq("user_b", userB)
        .or(`status.neq.blocked,blocked_by.eq.${user.id}`)
        .select("status");

      if (delErr) {
        console.error("friend-action remove error:", delErr.message);
        return jsonResponse({ error: "Could not update friendship." }, 500, req);
      }
      if (!deleted || deleted.length === 0) {
        const { data: current, error: recheckErr } = await admin
          .from("friendships")
          .select("status, blocked_by")
          .eq("user_a", userA)
          .eq("user_b", userB)
          .maybeSingle();
        if (recheckErr) {
          console.error("friend-action recheck error:", recheckErr.message);
          return jsonResponse({ error: "Could not update friendship." }, 500, req);
        }
        if (current?.status === "blocked" && current.blocked_by !== user.id) {
          return jsonResponse({ error: "Unable to modify this relationship." }, 403, req);
        }
      }
      return jsonResponse({ status: "removed" }, 200, req);
    }

    // action === "block"
    if (!existing) {
      const { error: insertErr } = await admin.from("friendships").insert({
        user_a: userA,
        user_b: userB,
        requester_id: user.id,
        status: "blocked",
        blocked_by: user.id,
      });
      if (insertErr) {
        if (insertErr.code === "23505") {
          return jsonResponse({ error: "Unable to modify this relationship." }, 403, req);
        }
        if (insertErr.code === "23503") {
          return jsonResponse({ error: "User not found." }, 404, req);
        }
        console.error("friend-action block insert error:", insertErr.message);
        return jsonResponse({ error: "Could not block user." }, 500, req);
      }
      return jsonResponse({ status: "blocked" }, 200, req);
    }

    const { data: blocked, error: blockErr } = await admin
      .from("friendships")
      .update({
        requester_id: user.id,
        status: "blocked",
        blocked_by: user.id,
      })
      .eq("user_a", userA)
      .eq("user_b", userB)
      .or(`status.neq.blocked,blocked_by.eq.${user.id}`)
      .select("status")
      .maybeSingle();

    if (blockErr) {
      console.error("friend-action block update error:", blockErr.message);
      return jsonResponse({ error: "Could not block user." }, 500, req);
    }
    if (!blocked) {
      return jsonResponse({ error: "Unable to modify this relationship." }, 403, req);
    }
    return jsonResponse({ status: "blocked" }, 200, req);
  } catch (err) {
    console.error("friend-action unexpected error:", err instanceof Error ? err.message : "unknown");
    return jsonResponse({ error: "Could not process friend action." }, 500, req);
  }
});
