# AI Call backend

This is a security scaffold for a future backend. It is intentionally in **free-only disabled mode**.

## Cost-safety guarantee in this version

- There is no OpenAI SDK, API key, model setting, or outbound AI-provider request in the Worker.
- `POST /v1/chat` validates the request and then returns HTTP 503 with a clear message.
- The Worker cannot silently fall back to a paid provider because no provider integration exists in this code.
- Do not add a paid provider or billing credentials without an explicit project decision and parent/guardian review.

This prevents this Worker version from generating paid AI usage. It does not guarantee that unrelated hosting, domain, network, or other third-party services are free. Review the hosting provider's current plan and usage limits before deployment.

## API

- `GET /health`: reports that the service is in free-only disabled mode.
- `POST /v1/chat`: currently disabled. It never forwards messages to an AI provider.

## Security design

- Requests require a short-lived HS256 JWT with issuer, audience `ai-call`, subject, and expiry claims.
- The Worker fails closed if its rate-limit binding is not configured.
- Request size, message count, and message length are bounded.
- Provider credentials are not present or needed.
- The Android APK must never contain a JWT signing secret or a permanent shared bearer token.

## Not ready to deploy

A trusted authentication/token issuer and rate-limit binding would still be needed for a deployed service. No deployment is required for the current Android build. Do not publish this endpoint as a working AI chat service: chat is intentionally disabled.

## Free AI path

A future provider may be enabled only after verifying in writing that it has a usable no-billing mode with no automatic paid overage, or after implementing an on-device model that makes no network AI calls. Any free quota can change, so the app must fail closed when the free allowance is unavailable. It must never switch to a paid provider automatically.

## Android integration status

The Android app is not connected to this Worker. Its current speech recognition and text-to-speech functions are device features and may depend on Android's installed speech services. They are not a ChatGPT-equivalent AI conversation.
