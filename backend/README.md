# AI Call backend plan

The Android app must never contain an OpenAI API key. The key belongs only in a trusted server-side environment variable (for example, `OPENAI_API_KEY`) and must never be committed to this repository.

## Planned request flow

1. Android uses the existing speech recognizer to turn Persian speech into text.
2. Android sends the recognized text to a backend endpoint over HTTPS.
3. The backend validates the request, enforces authentication, per-user rate limits, and usage limits, then calls the OpenAI Responses API.
4. The backend returns only the assistant's text response.
5. Android reads the response with the device's Persian text-to-speech engine.

This first version is turn-based voice chat, not a full-duplex low-latency phone call. A later phase can evaluate a realtime audio connection.

## API contract (planned)

- `POST /v1/chat`
- Request JSON: `{"message":"سلام","session_id":"random-session-id"}`
- Response JSON: `{"reply":"سلام! حالت چطوره؟"}`

The backend must reject empty or oversized messages and validate session ownership. Do not trust a session ID by itself as authentication.

## Deployment and safety checklist

Do not deploy a public endpoint until all of these are in place:

- HTTPS only.
- Server-side API key stored as a hosting-provider secret, never in Android resources, source code, GitHub Actions logs, or the APK.
- Real authentication or short-lived, server-issued credentials. A permanent shared secret embedded in the APK is not secure.
- Per-account and per-IP rate limits, request-size limits, and abuse monitoring.
- A hard spending/budget limit and a way to disable the endpoint quickly.
- No logging of raw voice recordings; avoid retaining message contents unless genuinely needed.

OpenAI's current text integration uses the Responses API. API usage is billed separately from a ChatGPT subscription and may incur charges. Do not create or fund an API account or deploy a paid service without a parent/guardian's review and approval.

## Current status

This repository contains the Android speech-input and local text-to-speech prototype. No backend has been deployed, no API key has been created, and online AI replies are not active yet.
