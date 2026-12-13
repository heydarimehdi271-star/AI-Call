# AI Call backend

This directory contains the first server-side integration scaffold for AI Call.

## What is included

- `worker/src/index.ts`: Cloudflare Worker endpoint using the OpenAI Responses API.
- `worker/wrangler.toml.example`: non-secret deployment configuration template.

## API

- `GET /health`: basic health check; does not reveal configuration.
- `POST /v1/chat`: accepts a short conversation history and returns one text reply.

Example request body:

```json
{
  "messages": [
    { "role": "user", "content": "سلام، حالت چطوره؟" }
  ]
}
```

Example response:

```json
{ "reply": "سلام! خوبم، تو چطوری؟" }
```

## Security design

- The OpenAI API key is read only from the server environment.
- Requests require a short-lived HS256 JWT with issuer, audience `ai-call`, subject, and expiry claims.
- The Worker fails closed if its rate-limit binding is not configured.
- Request size, message count, and message length are bounded.
- Provider error bodies and raw user messages are not logged or returned.
- Responses API requests set `store: false`; this is not a guarantee about every other system or legal retention requirement.
- The Android APK must never contain the API key, JWT signing secret, or a permanent shared bearer token.

## Not ready to deploy yet

A trusted authentication/token issuer must be selected and configured to issue short-lived tokens. The Worker and token issuer must share a strong random signing secret stored only in their server-side secret stores. Configure a Cloudflare rate-limit binding for the Worker before deployment. Add a strict usage budget and monitoring at the provider account.

Do not make this endpoint public until authentication, rate limiting, budget controls, and abuse monitoring have been independently checked. A JWT signing secret must never be embedded in the Android app.

## Required server-side settings

Set these as provider secrets or environment variables, never in Git:

- `OPENAI_API_KEY`
- `AUTH_JWT_SECRET`
- `AUTH_ISSUER`
- `OPENAI_MODEL`

The exact model is intentionally configurable. API access and billing are separate from a ChatGPT subscription. Obtain parent/guardian approval before creating or funding any API account or deploying a paid integration.

## Android integration status

The Android app has not yet been pointed at a deployed backend. The client integration should only be added after a trusted token issuer and HTTPS Worker URL exist. Do not replace the auth check with a hard-coded key in the APK.
