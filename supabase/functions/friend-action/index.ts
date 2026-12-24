import { canonicalPair, getAdminClient, handleOptions, jsonResponse, requireUser } from "../_shared/common.ts";

Deno.serve(async (req) => {
  const opt = handleOptions(req);
  if (opt) return opt;

  try {
    const admin = getAdminClient();
    const { user, error } = await requireUser(req, admin);
    if (error || !user) return error!;

    const body = await req.json();
    const targetId = String(body.target_user_id ?? "").trim();
    const action = String(body.action ?? "").trim().toLowerCase();

    if (!targetId || targetId === user.id) {
      return jsonResponse({ error: "Invalid friend user." }, 400);
    }

    const [userA, userB] = canonicalPair(user.id, targetId);

    if (action === "accept") {
      const { data: row } = await admin
        .from("friendships")
        .select("*")
        .eq("user_a", userA)
        .eq("user_b", userB)
        .maybeSingle();

      if (!row || row.status !== "pending" || row.requester_id === user.id) {
        return jsonResponse({ error: "No incoming request to accept." }, 404);
      }
      await admin
        .from("friendships")
        .update({ status: "accepted" })
        .eq("user_a", userA)
        .eq("user_b", userB);
      return jsonResponse({ status: "accepted" });
    }

    if (action === "decline" || action === "remove") {
      await admin
        .from("friendships")
        .delete()
        .eq("user_a", userA)
        .eq("user_b", userB);
      return jsonResponse({ status: "removed" });
    }

    if (action === "block") {
      await admin.from("friendships").upsert({
        user_a: userA,
        user_b: userB,
        requester_id: user.id,
        status: "blocked",
        blocked_by: user.id,
      });
      return jsonResponse({ status: "blocked" });
    }

    return jsonResponse({ error: "Unknown action." }, 400);
  } catch {
    return jsonResponse({ error: "Invalid request payload." }, 400);
  }
});
