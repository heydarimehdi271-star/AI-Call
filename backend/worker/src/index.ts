export interface Env {
  AUTH_JWT_SECRET: string;
  AUTH_ISSUER: string;
  RATE_LIMITER?: {
    limit(options: { key: string }): Promise<{ success: boolean }>;
  };
}

type JwtClaims = {
  sub?: string;
  iss?: string;
  aud?: string | string[];
  exp?: number;
  nbf?: number;
};

type ChatMessage = { role: "user" | "assistant"; content: string };

const encoder = new TextEncoder();
const MAX_BODY_BYTES = 8_192;
const MAX_MESSAGES = 8;
const MAX_MESSAGE_CHARS = 1_000;

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
    },
  });
}

function decodeBase64Url(value: string): Uint8Array {
  const base64 = value.replace(/-/g, "+").replace(/_/g, "/");
  const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
  const binary = atob(padded);
  return Uint8Array.from(binary, (char) => char.charCodeAt(0));
}

async function verifyAccessToken(token: string, env: Env): Promise<JwtClaims | null> {
  const parts = token.split(".");
  if (parts.length !== 3 || !env.AUTH_JWT_SECRET || !env.AUTH_ISSUER) return null;

  try {
    const header = JSON.parse(new TextDecoder().decode(decodeBase64Url(parts[0])));
    if (header.alg !== "HS256" || header.typ !== "JWT") return null;

    const key = await crypto.subtle.importKey(
      "raw",
      encoder.encode(env.AUTH_JWT_SECRET),
      { name: "HMAC", hash: "SHA-256" },
      false,
      ["verify"],
    );
    const valid = await crypto.subtle.verify(
      "HMAC",
      key,
      new Uint8Array(decodeBase64Url(parts[2])).buffer as ArrayBuffer,
      encoder.encode(parts[0] + "." + parts[1]),
    );
    if (!valid) return null;

    const claims = JSON.parse(new TextDecoder().decode(decodeBase64Url(parts[1]))) as JwtClaims;
    const now = Math.floor(Date.now() / 1000);
    const audienceOk = Array.isArray(claims.aud)
      ? claims.aud.includes("ai-call")
      : claims.aud === "ai-call";

    if (
      claims.iss !== env.AUTH_ISSUER ||
      !audienceOk ||
      typeof claims.sub !== "string" ||
      claims.sub.length < 1 ||
      claims.sub.length > 128 ||
      typeof claims.exp !== "number" ||
      claims.exp <= now ||
      (typeof claims.nbf === "number" && claims.nbf > now)
    ) return null;

    return claims;
  } catch {
    return null;
  }
}

function validateMessages(value: unknown): ChatMessage[] | null {
  if (!Array.isArray(value) || value.length < 1 || value.length > MAX_MESSAGES) return null;

  const messages: ChatMessage[] = [];
  for (const item of value) {
    if (
      !item ||
      (item.role !== "user" && item.role !== "assistant") ||
      typeof item.content !== "string" ||
      item.content.trim().length === 0 ||
      item.content.length > MAX_MESSAGE_CHARS
    ) return null;

    messages.push({ role: item.role, content: item.content.trim() });
  }

  return messages[messages.length - 1]?.role === "user" ? messages : null;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, service: "ai-call-backend", mode: "free-only-disabled" });
    }

    if (request.method !== "POST" || url.pathname !== "/v1/chat") {
      return json({ error: "Not found" }, 404);
    }

    // Cost safety: this build deliberately has no paid AI provider integration.
    // Keep chat disabled until a genuinely no-billing provider is reviewed and added.
    if (!env.AUTH_JWT_SECRET || !env.AUTH_ISSUER) {
      return json({ error: "Service is not configured" }, 503);
    }
    if (!env.RATE_LIMITER) {
      return json({ error: "Rate limiting is not configured" }, 503);
    }

    const authorization = request.headers.get("authorization") ?? "";
    if (!authorization.startsWith("Bearer ") || authorization.length > 4_096) {
      return json({ error: "Unauthorized" }, 401);
    }

    const claims = await verifyAccessToken(authorization.slice(7), env);
    if (!claims?.sub) return json({ error: "Unauthorized" }, 401);

    try {
      const rate = await env.RATE_LIMITER.limit({ key: claims.sub });
      if (!rate.success) return json({ error: "Too many requests" }, 429);
    } catch {
      return json({ error: "Rate limiter unavailable" }, 503);
    }

    const contentLength = Number(request.headers.get("content-length") ?? "0");
    if (contentLength > MAX_BODY_BYTES) return json({ error: "Request too large" }, 413);

    let body: any;
    try {
      const raw = await request.text();
      if (encoder.encode(raw).byteLength > MAX_BODY_BYTES) {
        return json({ error: "Request too large" }, 413);
      }
      body = JSON.parse(raw);
    } catch {
      return json({ error: "Invalid JSON" }, 400);
    }

    if (!validateMessages(body?.messages)) return json({ error: "Invalid messages" }, 400);

    return json({
      error: "Free-only mode: no AI provider is enabled. No paid AI request was sent.",
    }, 503);
  },
};
