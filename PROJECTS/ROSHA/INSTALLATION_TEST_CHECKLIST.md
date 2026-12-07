# ROSHA — Android Candidate Test Checklist

**Target device:** Samsung Galaxy A52 / Android 14  
**Candidate type:** Debug build; install alongside the current YARA app.

## Before installation

- Keep the existing YARA installation. Do not uninstall it or clear its data.
- The candidate uses a separate application ID suffix, so its settings and encrypted secrets are separate. Provider API keys must be entered again in the candidate.
- Grant microphone permission only if testing voice input.
- Grant notification permission only if testing reminders.
- First Persian TTS use may download the voice runtime. Prefer Wi-Fi.

## Test sequence

1. **Launch and UI**
   - Open the candidate.
   - Confirm the home screen and avatar panel load without a blank WebView.
   - Note that the current portrait is still 2D SVG; this test does not validate the future VRM renderer.

2. **Provider and chat**
   - Configure one provider using its own API key.
   - Send a short Persian message and confirm a response.
   - Do not paste API keys or private endpoints into bug reports.

3. **Encrypted memory**
   - Send: `به خاطر بسپار: روشا آزمون حافظه`
   - Send: `فهرست حافظه`
   - Send: `جستجو در حافظه: آزمون حافظه`
   - Confirm the saved item appears and the search returns it.
   - These explicit memory commands are handled locally; they should not require a model request.

4. **Tasks and reminders**
   - Send: `کار جدید: آزمون روشا`
   - Send `کارها` to list pending tasks and `کارهای انجام‌شده` to list completed tasks.
   - Send `یادآوری‌ها` to list reminders.
   - Create a reminder with `یادآوری فردا ساعت 09:30 | متن یادآوری` or `یادآوری YYYY-MM-DD HH:MM | متن یادآوری`, using a future time. Grant notification permission if requested and confirm it is scheduled.
   - Do not test deletion of real reminders or tasks during this pass.

5. **Speech privacy**
   - Leave remote speech recognition disabled.
   - Try Persian voice input.
   - If on-device Persian recognition is unavailable, record the exact message; do not enable remote recognition unless you explicitly choose to share audio with an external recognition service.
   - Test Persian TTS after the voice runtime has downloaded.

6. **Private LM**
   - If using HTTP in this debug candidate, use only localhost, a private LAN address, or a trusted Tailscale address.
   - Public Private-LM endpoints must use HTTPS.
   - Release builds reject HTTP Private LM endpoints.

## Report back

For each failure, provide:
- the test number;
- what you expected;
- what happened and the exact error text;
- whether the app was online or offline.

Do not send passwords, API keys, access tokens, or private conversation contents. A screenshot may be useful if it contains no secrets.
