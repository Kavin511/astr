# Firebase AI Logic (Gemini) — setup

The app's AI chat uses **Firebase AI Logic** to call **Gemini** directly from the
device (no server). The code is wired and compiled (`app/…/data/GeminiChatClient.kt`);
it just needs a Firebase project. Until these steps are done, sending a chat
message shows "AI isn't configured yet" instead of a reply — by design.

Only you can do these (they need your Google account / Firebase console).

## 1. Create the Firebase project + register the app — ✅ DONE
1. https://console.firebase.google.com → **Add project**.
2. In the project → **Add app → Android**.
   - **Package name:** `com.astroveda.app` (must match exactly).
3. Download **`google-services.json`** and place it in **`app/`** (i.e. `app/google-services.json`).

Status: `app/google-services.json` is in place for project **`astroveda-a9403`**,
package `com.astroveda.app`. The build confirms it — `processDebugGoogleServices`
runs and generates the Firebase resources.

## 2. Gradle — already wired, nothing to do — ✅ DONE
The Google Services plugin is declared and **auto-applies as soon as
`app/google-services.json` exists** (see the `if (file(...).exists())` guard in
`app/build.gradle.kts`). The `firebase-bom`, `firebase-ai`, and App Check
dependencies are already added.

## 3. Enable Firebase AI Logic (Gemini Developer API)
- Console → **Build → AI Logic** (a.k.a. "Build with Gemini").
- Choose the **Gemini Developer API** provider (free tier, no credit card).
- This provisions the Gemini API for the app. Model in use: `gemini-2.5-flash`
  (change via `GeminiChatClient.DEFAULT_MODEL`).

## 4. App Check (code already wired — just register in console)
The app installs an App Check provider automatically in `AstrApp` (Debug provider
on debuggable builds, Play Integrity on release). You only need the console side:
- Console → **Build → App Check** → register the app.
  - **Release:** Play Integrity provider.
  - **Debug/testing:** run the debug app once, copy the **debug token** printed in
    Logcat, and register it under App Check → Debug tokens.
- Enable **enforcement** for the AI Logic / Gemini API when you're ready.

## 5. Run
Build + install. The chat now streams real Gemini replies grounded in each
persona's system instruction.

---

## Notes
- **Personas:** system instructions are built client-side from each `Persona`
  (honest AI framing, no fabricated credentials) in `GeminiChatClient`.
- **Chart grounding (enhancement):** the client currently sends the persona +
  conversation only. To personalize, pass the user's saved kundli into the prompt
  (a shared profile/store) — TODO.
- **Scale path:** when you outgrow the client-direct model (rate limits, custom
  logic, Claude), switch `ChatViewModel` back to the OkHttp `ChatClient` pointed at
  the deployed `backend/` (FastAPI + Claude). Both clients emit the same
  `ChatEvent`s, so it's a one-line swap.
- **Models:** Firebase AI Logic serves Gemini, not Claude. The `backend/` remains
  the Claude option for later.
