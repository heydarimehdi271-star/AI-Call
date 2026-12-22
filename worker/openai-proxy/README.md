# AI Call OpenAI proxy

This Worker keeps the OpenAI API key on the server. The Android app must call the Worker URL; never add the API key to the APK or Git repository.

## One-time setup (account owner / parent or guardian)

1. Create a Cloudflare Worker named `ai-call-openai-proxy` and deploy the contents of `src/index.js`.
2. In Worker Settings, add a **Rate Limiting** binding named `RATE_LIMITER`. Configure it to allow **10 requests per 60 seconds per key**. The Worker uses the caller IP address as the key. The binding is required: the Worker intentionally returns HTTP 503 until rate limiting is configured.
3. In Worker Settings > Variables and Secrets, add a secret named `OPENAI_API_KEY`. Paste the OpenAI API key into the secret field only. Do not put it in chat, source code, or GitHub.
4. Optionally add a plain-text variable `OPENAI_MODEL` with value `gpt-5-mini`.
5. Deploy the Worker and copy its HTTPS URL. Keep usage limits and billing alerts enabled on the API project.
6. The app endpoint must use the Worker's URL with the `/chat` path. Replace `YOUR-WORKER-NAME` in `OnlineAiController.kt` with that URL, then commit. GitHub Actions will build a new APK.

## Important

- OpenAI API usage is billed separately from ChatGPT and is not guaranteed to be free.
- The account owner should review age requirements, billing, spending limits, and service terms. A parent or guardian must handle account and payment setup for a minor.
- The Worker accepts chat text only. Android speech recognition and device text-to-speech provide the microphone and spoken reply.
- The Worker applies a per-IP rate limit and rejects oversized requests. This reduces abuse but is not user authentication; do not publish the endpoint widely. For broader distribution, add a stronger user-authentication design and monitoring.
