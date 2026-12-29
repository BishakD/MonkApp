// NekoNap — Deno automated tests for Edge Functions:
//   (a) Blocked user cannot remove, decline, accept, or hijack a block in friend-action
//       (including concurrent race where status flips to 'blocked' mid-request).
//   (b) Failed auth password update in auth-reset-password preserves the existing
//       recovery key and never invokes monk_commit_recovery_rotation.
//
// Run with:
//   deno test --allow-env --allow-net --allow-read supabase/tests/edge_functions_test.ts

import { assertEquals, assertMatch } from "jsr:@std/assert@1";

const SUPABASE_URL = "http://127.0.0.1:54321";
const SERVICE_KEY = "test-service-role-key";
const ALICE_ID = "00000000-0000-0000-0000-000000000001";
const BOB_ID = "00000000-0000-0000-0000-000000000002";

type Handler = (req: Request) => Response | Promise<Response>;

interface FriendshipRecord {
  user_a: string;
  user_b: string;
  requester_id: string;
  status: "pending" | "accepted" | "blocked";
  blocked_by: string | null;
}

interface MockState {
  friendship: FriendshipRecord | null;
  onBeforeFriendshipDelete: (() => void) | null;
  onBeforeFriendshipUpdate: (() => void) | null;
  recoveryKey: string;
  password: string;
  failUpdateUserById: boolean;
  commitRotationCalls: number;
  verifyOnlyCalls: number;
}

const state: MockState = {
  friendship: null,
  onBeforeFriendshipDelete: null,
  onBeforeFriendshipUpdate: null,
  recoveryKey: "MONK-AAAA-BBBB-CCCC",
  password: "old-secure-password-123",
  failUpdateUserById: false,
  commitRotationCalls: 0,
  verifyOnlyCalls: 0,
};

function resetState() {
  state.friendship = null;
  state.onBeforeFriendshipDelete = null;
  state.onBeforeFriendshipUpdate = null;
  state.recoveryKey = "MONK-AAAA-BBBB-CCCC";
  state.password = "old-secure-password-123";
  state.failUpdateUserById = false;
  state.commitRotationCalls = 0;
  state.verifyOnlyCalls = 0;
}

function base64UrlEncode(bytes: Uint8Array): string {
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function jsonB64Url(obj: unknown): string {
  return base64UrlEncode(new TextEncoder().encode(JSON.stringify(obj)));
}

// Real ES256 keypair so requireUser() -> admin.auth.getClaims() runs genuine JWT verification.
const keyPair = await crypto.subtle.generateKey(
  { name: "ECDSA", namedCurve: "P-256" },
  true,
  ["sign", "verify"],
);
const publicJwk = {
  ...(await crypto.subtle.exportKey("jwk", keyPair.publicKey)),
  kid: "test-es256-kid",
  alg: "ES256",
  use: "sig",
};

async function mintJwt(sub: string): Promise<string> {
  const header = jsonB64Url({ alg: "ES256", typ: "JWT", kid: "test-es256-kid" });
  const payload = jsonB64Url({
    sub,
    role: "authenticated",
    aud: "authenticated",
    exp: Math.floor(Date.now() / 1000) + 3600,
    iat: Math.floor(Date.now() / 1000),
    iss: `${SUPABASE_URL}/auth/v1`,
  });
  const signingInput = new TextEncoder().encode(`${header}.${payload}`);
  const sig = new Uint8Array(
    await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, keyPair.privateKey, signingInput),
  );
  return `${header}.${payload}.${base64UrlEncode(sig)}`;
}

function jsonRes(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function matchesOrNotBlocked(row: FriendshipRecord, orFilter: string | null): boolean {
  if (!orFilter) return true;
  // Matches the exact guard emitted by friend-action: (status.neq.blocked,blocked_by.eq.<uid>)
  const match = orFilter.match(/status\.neq\.blocked,blocked_by\.eq\.([0-9a-f-]+)/i);
  if (!match) return true;
  const callerId = match[1].toLowerCase();
  return row.status !== "blocked" || row.blocked_by === callerId;
}

// Install env + fetch mock BEFORE importing the real Edge Functions.
Deno.env.set("SUPABASE_URL", SUPABASE_URL);
Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", SERVICE_KEY);

const originalFetch = globalThis.fetch;
globalThis.fetch = async (input: string | URL | Request, init?: RequestInit): Promise<Response> => {
  const req = input instanceof Request ? input : new Request(input, init);
  const url = new URL(req.url);
  const method = (init?.method ?? req.method).toUpperCase();

  if (url.pathname === "/auth/v1/.well-known/jwks.json") {
    return jsonRes({ keys: [publicJwk] });
  }

  // Admin auth.admin.updateUserById
  if (url.pathname.startsWith("/auth/v1/admin/users/") && method === "PUT") {
    if (state.failUpdateUserById) {
      return jsonRes({ msg: "Simulated Auth outage", error: "server_error" }, 500);
    }
    const body = await req.json() as { password?: string };
    if (typeof body.password === "string") {
      state.password = body.password;
    }
    const id = url.pathname.split("/").pop() ?? ALICE_ID;
    return jsonRes({ id, email: "alice@accounts.monkapp.invalid" });
  }

  // RPC endpoints used by auth-reset-password
  if (url.pathname === "/rest/v1/rpc/monk_lookup_creds" && method === "POST") {
    const body = await req.json() as { p_username_lower?: string };
    if (body.p_username_lower !== "alice") return jsonRes([]);
    return jsonRes([
      {
        user_id: ALICE_ID,
        synthetic_email: "alice@accounts.monkapp.invalid",
        failed_logins: 0,
        login_locked_until: null,
        failed_resets: 0,
        reset_locked_until: null,
      },
    ]);
  }

  if (url.pathname === "/rest/v1/rpc/monk_verify_recovery_only" && method === "POST") {
    state.verifyOnlyCalls += 1;
    const body = await req.json() as { p_user_id?: string; p_recovery_key?: string };
    return jsonRes(body.p_user_id === ALICE_ID && body.p_recovery_key === state.recoveryKey);
  }

  if (url.pathname === "/rest/v1/rpc/monk_commit_recovery_rotation" && method === "POST") {
    state.commitRotationCalls += 1;
    const body = await req.json() as {
      p_user_id?: string;
      p_expected_recovery_key?: string;
      p_new_recovery_key?: string;
    };
    if (
      body.p_user_id === ALICE_ID &&
      body.p_expected_recovery_key === state.recoveryKey &&
      typeof body.p_new_recovery_key === "string"
    ) {
      state.recoveryKey = body.p_new_recovery_key;
      return jsonRes(true);
    }
    return jsonRes(false);
  }

  if (url.pathname === "/rest/v1/rpc/monk_dummy_password_check" && method === "POST") {
    return jsonRes(null);
  }

  // PostgREST /rest/v1/friendships used by friend-action
  if (url.pathname === "/rest/v1/friendships") {
    const orFilter = url.searchParams.get("or");
    const statusFilter = url.searchParams.get("status");
    const isMaybeSingle = (req.headers.get("Accept") ?? "").includes("vnd.pgrst.object+json");

    if (method === "GET") {
      const row = state.friendship;
      if (!row) return isMaybeSingle ? jsonRes(null, 200) : jsonRes([], 200);
      return isMaybeSingle ? jsonRes(row, 200) : jsonRes([row], 200);
    }

    if (method === "DELETE") {
      if (state.onBeforeFriendshipDelete) {
        const hook = state.onBeforeFriendshipDelete;
        state.onBeforeFriendshipDelete = null;
        hook();
      }
      const row = state.friendship;
      if (!row || !matchesOrNotBlocked(row, orFilter)) {
        return jsonRes([], 200);
      }
      state.friendship = null;
      return jsonRes([{ status: row.status }], 200);
    }

    if (method === "PATCH") {
      if (state.onBeforeFriendshipUpdate) {
        const hook = state.onBeforeFriendshipUpdate;
        state.onBeforeFriendshipUpdate = null;
        hook();
      }
      const row = state.friendship;
      const patch = await req.json() as Partial<FriendshipRecord>;
      if (!row || !matchesOrNotBlocked(row, orFilter)) {
        return isMaybeSingle ? jsonRes(null, 200) : jsonRes([], 200);
      }
      if (statusFilter === "eq.pending" && row.status !== "pending") {
        return isMaybeSingle ? jsonRes(null, 200) : jsonRes([], 200);
      }
      state.friendship = { ...row, ...patch };
      return isMaybeSingle
        ? jsonRes({ status: state.friendship.status }, 200)
        : jsonRes([{ status: state.friendship.status }], 200);
    }

    if (method === "POST") {
      if (state.friendship) {
        return jsonRes({ code: "23505", message: "duplicate key" }, 409);
      }
      const body = await req.json() as FriendshipRecord;
      state.friendship = body;
      return jsonRes([body], 201);
    }
  }

  return originalFetch(input, init);
};

// Capture Deno.serve handlers without opening real listening sockets.
const originalServe = Deno.serve;
let capturedHandler: Handler | null = null;
// @ts-expect-error test stub for Deno.serve
Deno.serve = (arg1: unknown, arg2?: unknown) => {
  capturedHandler = (typeof arg1 === "function" ? arg1 : arg2) as Handler;
  return { finished: Promise.resolve(), shutdown: () => Promise.resolve() };
};

async function loadHandler(relativePath: string): Promise<Handler> {
  capturedHandler = null;
  await import(relativePath);
  if (!capturedHandler) throw new Error(`No Deno.serve handler captured from ${relativePath}`);
  return capturedHandler;
}

const friendActionHandler = await loadHandler("../functions/friend-action/index.ts");
const resetPasswordHandler = await loadHandler("../functions/auth-reset-password/index.ts");
Deno.serve = originalServe;

// ============================================================================
// (a) friend-action block authorization tests
// ============================================================================

Deno.test("friend-action: blocked user cannot remove, decline, accept, or hijack block", async () => {
  const bobToken = await mintJwt(BOB_ID);

  for (const action of ["remove", "decline", "accept", "block"]) {
    resetState();
    state.friendship = {
      user_a: ALICE_ID,
      user_b: BOB_ID,
      requester_id: ALICE_ID,
      status: "blocked",
      blocked_by: ALICE_ID,
    };

    const res = await friendActionHandler(
      new Request("https://local.test/friend-action", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${bobToken}`,
        },
        body: JSON.stringify({ target_user_id: ALICE_ID, action }),
      }),
    );

    assertEquals(res.status, 403, `expected 403 for blocked user action=${action}`);
    assertEquals(state.friendship?.status, "blocked");
    assertEquals(state.friendship?.blocked_by, ALICE_ID);
  }
});

Deno.test("friend-action: race where blocker blocks mid-request still prevents remove/hijack", async () => {
  const bobToken = await mintJwt(BOB_ID);

  // Case 1: remove races against Alice blocking Bob
  resetState();
  state.friendship = {
    user_a: ALICE_ID,
    user_b: BOB_ID,
    requester_id: ALICE_ID,
    status: "accepted",
    blocked_by: null,
  };
  state.onBeforeFriendshipDelete = () => {
    state.friendship = {
      user_a: ALICE_ID,
      user_b: BOB_ID,
      requester_id: ALICE_ID,
      status: "blocked",
      blocked_by: ALICE_ID,
    };
  };

  const removeRes = await friendActionHandler(
    new Request("https://local.test/friend-action", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${bobToken}`,
      },
      body: JSON.stringify({ target_user_id: ALICE_ID, action: "remove" }),
    }),
  );
  assertEquals(removeRes.status, 403);
  assertEquals(state.friendship?.blocked_by, ALICE_ID);

  // Case 2: block (hijack) races against Alice blocking Bob
  resetState();
  state.friendship = {
    user_a: ALICE_ID,
    user_b: BOB_ID,
    requester_id: ALICE_ID,
    status: "pending",
    blocked_by: null,
  };
  state.onBeforeFriendshipUpdate = () => {
    state.friendship = {
      user_a: ALICE_ID,
      user_b: BOB_ID,
      requester_id: ALICE_ID,
      status: "blocked",
      blocked_by: ALICE_ID,
    };
  };

  const blockRes = await friendActionHandler(
    new Request("https://local.test/friend-action", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${bobToken}`,
      },
      body: JSON.stringify({ target_user_id: ALICE_ID, action: "block" }),
    }),
  );
  assertEquals(blockRes.status, 403);
  assertEquals(state.friendship?.blocked_by, ALICE_ID);
});

Deno.test("friend-action: blocker can remove (unblock) their own block", async () => {
  resetState();
  const aliceToken = await mintJwt(ALICE_ID);
  state.friendship = {
    user_a: ALICE_ID,
    user_b: BOB_ID,
    requester_id: ALICE_ID,
    status: "blocked",
    blocked_by: ALICE_ID,
  };

  const res = await friendActionHandler(
    new Request("https://local.test/friend-action", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${aliceToken}`,
      },
      body: JSON.stringify({ target_user_id: BOB_ID, action: "remove" }),
    }),
  );
  assertEquals(res.status, 200);
  assertEquals(state.friendship, null);
});

// ============================================================================
// (b) auth-reset-password two-phase recovery key preservation tests
// ============================================================================

Deno.test("auth-reset-password: failed password update preserves recovery key for retry", async () => {
  resetState();
  state.failUpdateUserById = true;
  const originalKey = state.recoveryKey;

  const failedRes = await resetPasswordHandler(
    new Request("https://local.test/auth-reset-password", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        username: "alice",
        recovery_key: originalKey,
        new_password: "new-strong-password-999",
      }),
    }),
  );
  assertEquals(failedRes.status, 500);
  assertEquals(state.verifyOnlyCalls, 1);
  assertEquals(state.commitRotationCalls, 0);
  assertEquals(state.recoveryKey, originalKey);
  assertEquals(state.password, "old-secure-password-123");

  // Retry succeeds with the preserved recovery key and rotates it once.
  state.failUpdateUserById = false;
  const retryRes = await resetPasswordHandler(
    new Request("https://local.test/auth-reset-password", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        username: "alice",
        recovery_key: originalKey,
        new_password: "new-strong-password-999",
      }),
    }),
  );
  assertEquals(retryRes.status, 200);
  const body = await retryRes.json() as { success: boolean; recovery_key: string };
  assertEquals(body.success, true);
  assertMatch(body.recovery_key, /^MONK-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/);
  assertEquals(state.commitRotationCalls, 1);
  assertEquals(state.password, "new-strong-password-999");
  assertEquals(state.recoveryKey, body.recovery_key);
});
