# AI Call OpenAI proxy

This Worker keeps the OpenAI API key on the server. The Android app must call the Worker URL; never add the API key to the APK or Git repository.

## One-time setup (account owner / parent or guardian)

1. Create a Cloudflare Worker named `ai-call-openai-proxy` and deploy the contents of `src/index.js`.
2. In Worker Settings > Variables and Secrets, add a secret named `OPENAI_API_KEY`. Paste the OpenAI API key into the secret field only. Do not put it in chat, source code, or GitHub.
3. Optionally add a plain-text variable `OPENAI_MODEL` with value `gpt-5-mini`.
4. Deploy the Worker and copy its HTTPS URL. Keep usage limits and billing alerts enabled on the API project.
5. Replace `YOUR-WORKER-NAME` in `OnlineAiController.kt` with the deployed Worker hostname, then commit. GitHub Actions will build a new APK.

## Important

- OpenAI API usage is billed separately from ChatGPT and is not guaranteed to be free.
- The account owner should review age requirements, billing, spending limits, and service terms. A parent or guardian must handle account and payment setup for a minor.
- The Worker currently accepts chat text only. Android speech recognition and device text-to-speech provide the microphone and spoken reply.
- This simple proxy has no user authentication. Do not publish the Worker URL widely; before wider distribution, add per-user authentication and rate limiting.
