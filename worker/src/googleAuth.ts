export class ApiError extends Error {
  constructor(
    public readonly code:
      | "unavailable"
      | "unauthenticated"
      | "permission-denied"
      | "invalid-argument"
      | "failed-precondition"
      | "not-found"
      | "already-exists"
      | "deadline-exceeded"
      | "resource-exhausted"
      | "internal",
    message: string,
    public readonly status: number = codeToStatus(code)
  ) {
    super(message);
  }
}

export function codeToStatus(code: ApiError["code"]): number {
  switch (code) {
    case "invalid-argument":
      return 400;
    case "unavailable":
      return 503;
    case "unauthenticated":
      return 401;
    case "permission-denied":
      return 403;
    case "not-found":
      return 404;
    case "already-exists":
      return 409;
    case "failed-precondition":
      return 412;
    case "resource-exhausted":
      return 429;
    case "deadline-exceeded":
      return 504;
    default:
      return 500;
  }
}

export interface ServiceAccountCredentials {
  client_email: string;
  private_key: string;
  project_id?: string;
}

export interface VerifiedUser {
  uid: string;
  authTime: number;
  emailVerified: boolean;
  email?: string;
  provider?: string;
}

interface JwkCache {
  keysByKid: Map<string, JsonWebKey>;
  expiresAtMs: number;
}

let nextKeyRefreshMs = 0;
let jwkCache: JwkCache | null = null;
const tokenCache = new Map<string, { accessToken: string; expiresAtMs: number }>();

function base64UrlEncode(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function base64UrlDecode(input: string): Uint8Array {
  const padded = input.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((input.length + 3) % 4);
  const binary = atob(padded);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    out[i] = binary.charCodeAt(i);
  }
  return out;
}

function pemToArrayBuffer(pem: string): ArrayBuffer {
  const body = pem
    .replace(/-----BEGIN [A-Z0-9 ]+-----/g, "")
    .replace(/-----END [A-Z0-9 ]+-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(body);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

export function parseServiceAccount(rawJson: string): ServiceAccountCredentials {
  if (!rawJson || !rawJson.trim()) {
    throw new ApiError("internal", "Missing GOOGLE_SERVICE_ACCOUNT_JSON secret.");
  }
  const parsed = JSON.parse(rawJson) as Partial<ServiceAccountCredentials>;
  if (!parsed.client_email || !parsed.private_key) {
    throw new ApiError("internal", "Invalid service account credentials.");
  }
  return {
    client_email: parsed.client_email,
    private_key: parsed.private_key,
    project_id: parsed.project_id,
  };
}

export async function getGoogleAccessToken(
  sa: ServiceAccountCredentials,
  scopes: string[]
): Promise<string> {
  const scopeKey = `${sa.client_email}:${scopes.slice().sort().join(" ")}`;
  const cached = tokenCache.get(scopeKey);
  if (cached && cached.expiresAtMs > Date.now() + 60_000) {
    return cached.accessToken;
  }

  const nowSec = Math.floor(Date.now() / 1000);
  const enc = new TextEncoder();
  const headerB64 = base64UrlEncode(enc.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const claimB64 = base64UrlEncode(
    enc.encode(
      JSON.stringify({
        iss: sa.client_email,
        scope: scopes.join(" "),
        aud: "https://oauth2.googleapis.com/token",
        iat: nowSec,
        exp: nowSec + 3600,
      })
    )
  );
  const signingInput = `${headerB64}.${claimB64}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = new Uint8Array(
    await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, enc.encode(signingInput))
  );
  const assertion = `${signingInput}.${base64UrlEncode(sig)}`;

  const res = await fetch("https://oauth2.googleapis.com/token", {
    redirect: "manual",
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!res.ok) {
    throw new ApiError("internal", `Google OAuth token exchange failed (${res.status}).`);
  }
  const tokenJson = (await res.json()) as { access_token?: string; expires_in?: number };
  if (!tokenJson.access_token) {
    throw new ApiError("internal", "Google OAuth response did not include access_token.");
  }
  const expiresInMs = Math.max(60, Number(tokenJson.expires_in ?? 3600)) * 1000;
  tokenCache.set(scopeKey, {
    accessToken: tokenJson.access_token,
    expiresAtMs: Date.now() + expiresInMs,
  });
  return tokenJson.access_token;
}

async function fetchFirebaseJwks(forceRefresh = false): Promise<Map<string, JsonWebKey>> {
  if (jwkCache && jwkCache.expiresAtMs > Date.now() && (!forceRefresh || Date.now() < nextKeyRefreshMs)) {
    return jwkCache.keysByKid;
  }
  // Bound forced refreshes on unknown key IDs, while honoring normal key expiry.
  const unavailable = () => new ApiError("unavailable", "Signing keys temporarily unavailable.", 503);
  const res = await fetch(
    "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com", { redirect: "manual" }
  ).catch(() => { throw unavailable(); });
  if (!res.ok) throw unavailable();
  const cacheControl = res.headers.get("cache-control") ?? "";
  const maxAgeMatch = /max-age=(\d+)/i.exec(cacheControl);
  const maxAgeMs = maxAgeMatch ? Math.max(60, Number(maxAgeMatch[1])) * 1000 : 3600_000;
  const body = await res.json<{ keys?: Array<JsonWebKey & { kid?: string }> }>().catch(() => null);
  if (!Array.isArray(body?.keys)) throw unavailable();
  const keysByKid = new Map<string, JsonWebKey>();
  for (const k of body.keys ?? []) {
    if (k?.kid) keysByKid.set(k.kid, k);
  }
  if (!keysByKid.size) throw unavailable();
  nextKeyRefreshMs = Date.now() + 60_000;
  jwkCache = { keysByKid, expiresAtMs: Date.now() + maxAgeMs };
  return keysByKid;
}

export async function verifyFirebaseIdToken(
  authHeader: string | null,
  projectId: string
): Promise<VerifiedUser> {
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw new ApiError("unauthenticated", "Sign in required.");
  }
  const token = authHeader.slice("Bearer ".length).trim();
  const parts = token.split(".");
  if (token.length > 16384 || parts.length !== 3 || parts.some(part => !/^[A-Za-z0-9_-]+$/.test(part))) {
    throw new ApiError("unauthenticated", "Malformed authentication token.");
  }

  let signature: Uint8Array;
  let header: { alg?: string; kid?: string };
  let payload: {
    aud?: string;
    iss?: string;
    sub?: string;
    exp?: number;
    iat?: number;
    auth_time?: number;
    email_verified?: boolean;
    email?: string;
    firebase?: { sign_in_provider?: string };
  };
  try {
    signature = base64UrlDecode(parts[2]);
    const dec = new TextDecoder("utf-8", { fatal: true, ignoreBOM: false });
    header = JSON.parse(dec.decode(base64UrlDecode(parts[0])));
    payload = JSON.parse(dec.decode(base64UrlDecode(parts[1])));
  } catch {
    throw new ApiError("unauthenticated", "Invalid authentication token encoding.");
  }

  if (header?.alg !== "RS256" || typeof header.kid !== "string" || !header.kid || header.kid.length > 128) {
    throw new ApiError("unauthenticated", "Unsupported token algorithm.");
  }

  // Reject malformed claims before network I/O. Identity is only returned after signature verification.
  const nowSec = Math.floor(Date.now() / 1000);
  if (
    !projectId || payload?.aud !== projectId ||
    payload.iss !== `https://securetoken.google.com/${projectId}` ||
    typeof payload.sub !== "string" || !/^[A-Za-z0-9_-]{1,128}$/.test(payload.sub) ||
    typeof payload.exp !== "number" || !Number.isSafeInteger(payload.exp) || payload.exp <= nowSec ||
    typeof payload.iat !== "number" || !Number.isSafeInteger(payload.iat) || payload.iat > nowSec + 60 ||
    typeof payload.auth_time !== "number" || !Number.isSafeInteger(payload.auth_time) ||
    payload.auth_time <= 0 || payload.auth_time > payload.iat + 60 || payload.auth_time > nowSec + 60
  ) {
    throw new ApiError("unauthenticated", "Authentication token expired or invalid.");
  }

  let keys = await fetchFirebaseJwks(false);
  let jwk = keys.get(header.kid);
  if (!jwk) {
    keys = await fetchFirebaseJwks(true);
    jwk = keys.get(header.kid);
  }
  if (!jwk) {
    throw new ApiError("unauthenticated", "Unknown token signing key.");
  }

  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  ).catch(() => { throw new ApiError("internal", "Signing key unavailable."); });
  const enc = new TextEncoder();
  const validSig = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    signature,
    enc.encode(`${parts[0]}.${parts[1]}`)
  ).catch(() => false);
  if (!validSig) {
    throw new ApiError("unauthenticated", "Invalid authentication signature.");
  }

  return {
    uid: payload.sub,
    authTime: payload.auth_time,
    emailVerified: payload.email_verified === true,
    email: payload.email,
    provider: payload.firebase?.sign_in_provider,
  };
}
