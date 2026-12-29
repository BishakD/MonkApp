import { createClient, type SupabaseClient, type User } from "npm:@supabase/supabase-js@2.120.1";

const BASE_CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "X-Content-Type-Options": "nosniff",
};

const ALLOWED_ORIGINS: string[] = (Deno.env.get("ALLOWED_ORIGIN") ?? "")
  .split(",")
  .map((origin) => origin.trim())
  .filter(Boolean);

export function getCorsHeaders(req?: Request): Record<string, string> {
  const headers: Record<string, string> = { ...BASE_CORS_HEADERS };
  if (ALLOWED_ORIGINS.length > 0) {
    headers["Vary"] = "Origin";
  }
  const origin = req?.headers.get("Origin")?.trim();
  if (!origin) {
    // Native mobile clients (OkHttp) omit Origin; do not emit wildcard ACAO.
    return headers;
  }
  if (ALLOWED_ORIGINS.length > 0 && ALLOWED_ORIGINS.includes(origin)) {
    headers["Access-Control-Allow-Origin"] = origin;
  }
  return headers;
}

export function jsonResponse(
  body: unknown,
  status = 200,
  req?: Request,
  extraHeaders?: Record<string, string>,
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...getCorsHeaders(req),
      "Cache-Control": "no-store",
      "Content-Type": "application/json",
      ...extraHeaders,
    },
  });
}

export function handleMethod(req: Request): Response | null {
  if (req.method === "OPTIONS") {
    const corsHeaders = getCorsHeaders(req);
    const origin = req.headers.get("Origin")?.trim();
    if (origin && !corsHeaders["Access-Control-Allow-Origin"]) {
      return new Response(null, { status: 403, headers: corsHeaders });
    }
    return new Response(null, { status: 204, headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return jsonResponse(
      { error: "Method not allowed." },
      405,
      req,
      { Allow: "POST, OPTIONS" },
    );
  }
  return null;
}

export async function parseJsonObject(
  req: Request,
): Promise<Record<string, unknown> | null> {
  try {
    const body: unknown = await req.json();
    if (!body || typeof body !== "object" || Array.isArray(body)) {
      return null;
    }
    return body as Record<string, unknown>;
  } catch {
    return null;
  }
}

export function readStringField(
  body: Record<string, unknown>,
  key: string,
): string {
  const value = body[key];
  return typeof value === "string" ? value : "";
}

let cachedAdminClient: SupabaseClient | null = null;
let cachedAnonClient: SupabaseClient | null = null;

export function getAdminClient(): SupabaseClient {
  if (cachedAdminClient) return cachedAdminClient;
  const url = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  if (!url || !serviceKey) {
    throw new Error("Missing SUPABASE_URL or SUPABASE_SERVICE_ROLE_KEY env vars");
  }
  cachedAdminClient = createClient(url, serviceKey, {
    auth: {
      persistSession: false,
      autoRefreshToken: false,
      detectSessionInUrl: false,
    },
  });
  return cachedAdminClient;
}

/**
 * Module-cached anon client for stateless auth operations (`signInWithPassword`,
 * `getClaims`). Do not execute RLS-scoped `.from()` queries on this shared instance.
 */
export function getAnonClient(): SupabaseClient {
  if (cachedAnonClient) return cachedAnonClient;
  const url = Deno.env.get("SUPABASE_URL") ?? "";
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
  if (!url || !anonKey) {
    throw new Error("Missing SUPABASE_URL or SUPABASE_ANON_KEY env vars");
  }
  cachedAnonClient = createClient(url, anonKey, {
    auth: {
      persistSession: false,
      autoRefreshToken: false,
      detectSessionInUrl: false,
    },
  });
  return cachedAnonClient;
}

export interface AuthenticatedUser {
  id: string;
  role?: string;
  email?: string;
}

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function isValidUuid(value: string): boolean {
  return UUID_REGEX.test(value);
}

function extractBearerToken(req: Request): string {
  const authHeader = req.headers.get("Authorization") ?? "";
  const match = authHeader.match(/^Bearer\s+(.+)$/i);
  return match?.[1]?.trim() ?? "";
}

/**
 * Verifies the caller's Bearer JWT via `auth.getClaims()` (local JWKS verification
 * for asymmetric keys; server fallback only for legacy HS256 projects).
 */
export async function requireUser(
  req: Request,
  admin: SupabaseClient = getAdminClient(),
): Promise<{ user: AuthenticatedUser | null; error: Response | null }> {
  const token = extractBearerToken(req);
  if (!token) {
    return { user: null, error: jsonResponse({ error: "Sign in required." }, 401, req) };
  }
  const { data, error } = await admin.auth.getClaims(token);
  const claims = data?.claims;
  const sub = typeof claims?.sub === "string" ? claims.sub : "";
  if (error || !sub || !isValidUuid(sub)) {
    return { user: null, error: jsonResponse({ error: "Session expired. Please sign in again." }, 401, req) };
  }
  if (typeof claims?.exp === "number" && claims.exp <= Math.floor(Date.now() / 1000)) {
    return { user: null, error: jsonResponse({ error: "Session expired. Please sign in again." }, 401, req) };
  }
  if (claims?.role !== "authenticated") {
    return { user: null, error: jsonResponse({ error: "Session expired. Please sign in again." }, 401, req) };
  }
  return {
    user: {
      id: sub.toLowerCase(),
      role: claims.role,
      email: typeof claims.email === "string" ? claims.email : undefined,
    },
    error: null,
  };
}

/**
 * Server-verified user check via `admin.auth.getUser()` — kept strictly for
 * irreversible operations such as account deletion (`auth-delete/index.ts`).
 */
export async function requireVerifiedUser(
  req: Request,
  admin: SupabaseClient = getAdminClient(),
): Promise<{ user: User | null; error: Response | null }> {
  const token = extractBearerToken(req);
  if (!token) {
    return { user: null, error: jsonResponse({ error: "Sign in required." }, 401, req) };
  }
  const { data, error } = await admin.auth.getUser(token);
  if (error || !data.user) {
    return { user: null, error: jsonResponse({ error: "Session expired. Please sign in again." }, 401, req) };
  }
  return { user: data.user, error: null };
}

export function getClientIp(req: Request): string {
  const cfIp = req.headers.get("cf-connecting-ip")?.trim();
  if (cfIp) return cfIp.slice(0, 64);

  const realIp = req.headers.get("x-real-ip")?.trim();
  if (realIp) return realIp.slice(0, 64);

  const forwarded = req.headers.get("x-forwarded-for");
  if (forwarded) {
    const first = forwarded.split(",")[0]?.trim();
    if (first) return first.slice(0, 64);
  }

  return "unknown";
}

export async function enforceRateLimit(
  req: Request,
  admin: SupabaseClient,
  bucket: string,
  maxRequests: number,
  windowSeconds: number,
): Promise<Response | null> {
  const clientIp = getClientIp(req);
  const { data, error } = await admin.rpc("monk_check_rate_limit", {
    p_bucket: bucket,
    p_client_key: clientIp,
    p_max_requests: maxRequests,
    p_window_seconds: windowSeconds,
  });
  if (error) {
    console.error(`rate limit rpc error (${bucket}):`, error.message);
    return jsonResponse({ error: "Service temporarily unavailable." }, 503, req);
  }
  const row = Array.isArray(data) ? data[0] : data;
  if (!row || row.allowed !== true) {
    const retryAfter = Math.max(1, Number(row?.retry_after_seconds ?? windowSeconds));
    return jsonResponse(
      { error: "Too many requests. Please try again later." },
      429,
      req,
      { "Retry-After": String(retryAfter) },
    );
  }
  return null;
}

// Ambiguity-free alphabet (excludes 0, O, 1, I)
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function randomChars(length: number): string {
  const bytes = new Uint8Array(length);
  crypto.getRandomValues(bytes);
  let out = "";
  for (let i = 0; i < length; i++) {
    out += CODE_ALPHABET[bytes[i] % CODE_ALPHABET.length];
  }
  return out;
}

export function generateFriendCode(): string {
  return randomChars(8); // Stored unhyphenated (e.g. MNK48Q2X), displayed as MNK4-8Q2X
}

export function generateRecoveryKey(): string {
  return `MONK-${randomChars(4)}-${randomChars(4)}-${randomChars(4)}`;
}

export function normalizeUsername(raw: string): string {
  return raw.trim().toLowerCase();
}

export function normalizeFriendCode(raw: string): string {
  return raw.trim().toUpperCase().replace(/[^A-Z0-9]/g, "");
}

export function normalizeRecoveryKey(raw: string): string {
  const cleaned = raw.trim().toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (cleaned.startsWith("MONK") && cleaned.length === 16) {
    return `MONK-${cleaned.slice(4, 8)}-${cleaned.slice(8, 12)}-${cleaned.slice(12, 16)}`;
  }
  return raw.trim().toUpperCase();
}

const USERNAME_REGEX = /^[a-z0-9_]{3,20}$/;

export function validateUsername(username: string): string | null {
  if (!USERNAME_REGEX.test(username)) {
    return "Username must be 3–20 characters using lowercase letters, numbers, or _";
  }
  return null;
}

export function validatePassword(password: string, usernameLower: string): string | null {
  if (password.length < 10) {
    return "Password must be at least 10 characters long";
  }
  if (password.toLowerCase() === usernameLower) {
    return "Password must be distinct from your username";
  }
  if (password.toLowerCase().includes(usernameLower) && usernameLower.length >= 4) {
    return "Avoid including your username inside your password";
  }
  return null;
}

export function canonicalPair(id1: string, id2: string): [string, string] {
  const a = id1.toLowerCase();
  const b = id2.toLowerCase();
  return a < b ? [a, b] : [b, a];
}
