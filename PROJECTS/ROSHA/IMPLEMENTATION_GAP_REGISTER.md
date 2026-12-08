# ROSHA — Implementation Gap Register

**Branch:** `project/rosha-aether-study`  
**Reviewed baseline:** `452f31f538280424ef20b2c225166117afcf39b7` plus subsequent tool-policy hardening commits  
**Scope:** Android application source review; no physical-device validation is implied.

This register distinguishes working foundations from features that are only designed, partially implemented, or not connected to the application flow.

## Verified foundations

| Area | Evidence | Assessment |
|---|---|---|
| Android build | GitHub Actions run 318, commit `452f31f...` | Unit tests and debug APK build passed; artifact uploaded |
| Encrypted chat archive | `ChatStore.kt` | AES-GCM archive, Android Keystore key, atomic writes, migration and recovery handling |
| Encrypted long-term memory | `YaraMemoryStore.kt` | AES-256-GCM; content and project labels encrypted at rest |
| Provider credentials | `SecureSecretStore.kt`, `YaraPreferences.kt` | Android Keystore-backed encrypted values |
| Provider privacy gate | `YaraProviderPrivacy.kt`, tests | Private-LM-to-cloud fallback is blocked unless separately opted in |
| Persian TTS | `YaraVoice.kt` | Offline Sherpa/Piper voice path is present; first-run model download is required |
| Tool authorization core | `core/agent/AgentExecutionPolicy.kt` | Fail-closed policy with exact-argument digest, expiry and single-use constraints |
| Tool contract and registry | `core/agent/AgentTool.kt` | Immutable name registry and duplicate rejection |
| Tool dispatcher | `core/agent/AgentToolDispatcher.kt` | Central dispatch path; single-use consumption fails closed by default |

## Gaps and risks

### P0 — Do not expose real device tools until the approval boundary is complete

1. **Approval provenance is not yet enforced.** `ExactToolApproval` is a public data value supplied to the dispatcher. The dispatcher can validate its fields, but it cannot prove that the value was issued by a trusted approval UI after a user action.
2. **No production approval store is connected.** The dispatcher's single-use callback defaults to `false`, which is safe. A host implementation must provide atomic consumption and must not accept approvals fabricated by model output or arbitrary app code.
3. **Tool argument schemas are not centralized.** Each concrete tool must validate and canonicalize its own arguments. A hash is only meaningful if the canonicalization contract is deterministic and validated before approval.
4. **No real tools are registered in the current app flow.** The policy/registry/dispatcher are a foundation, not evidence that agent tool execution is live.

**Required before enabling write-capable or model-selected tools:** trusted approval issuance, atomic single-use consumption, schema validation, bounded execution time, cancellation handling, audit events, and tests for concurrency/replay. The current read-only tools do not request user approval because they do not mutate data.

### P1 — Voice privacy and reliability

- Speech input now prefers Android's on-device recognizer on API 31+ when available. Remote recognition is disabled by default and requires an explicit setting; the UI warns that audio may be sent to an external service. If neither permitted mode is available, recognition is blocked rather than silently switching to remote processing.
- The Sherpa/Piper Persian TTS path is local after its model is downloaded. The first-run archive is fetched over HTTPS; download size is now capped at 256 MiB and total extracted data at 512 MiB. A pinned release checksum is still not verified.
- TTS Stop now invalidates an in-progress synthesis job as well as active playback; a newer speech request supersedes stale queued work. This behavior still needs device-level verification.
- No Galaxy A52/Android 14 audio latency, pronunciation, interruption, or offline-recognition test is recorded.

**Required:** make the STT processing mode explicit (on-device only or user-approved remote fallback), disclose the mode in the UI, verify the model archive, and run device tests before changing the current voice path.

### P1 — Avatar is not yet the requested 3D VRM character

- `app/src/main/assets/yara_avatar.html` currently renders a hand-authored static SVG portrait. The hosting WebView is now restricted to local appassets resources, with network loads and external navigation blocked.
- The page itself says the dedicated 3D model is not ready.
- There is no verified VRM asset, Three.js/three-vrm runtime, rig, blink controller, viseme/lip-sync, or expression-state integration in this branch.

**Required:** audit candidate VRM/WebView projects and licenses, select a compatible runtime, then integrate a user-approved Yara VRM while preserving the approved character identity. Do not treat the SVG as completion of the 3D-avatar requirement.

### P1 — Agent orchestration and tool lifecycle

- The current chat path in `MainActivity.kt` parses memory, reminder and task commands; the four read-only list/search operations now pass through `YaraToolHost` and the dispatcher on `Dispatchers.IO`.
- A new `YaraToolHost` now routes four read-only operations through the registry and dispatcher: `memory.list`, `memory.search`, `reminders.list`, and `tasks.list`. The Persian command `جستجو در حافظه: ...` exposes the memory-search tool directly to the user.
- Tool descriptors now carry human-readable descriptions and JSON input-schema metadata. Each implementation still validates its own arguments; metadata is not treated as a security boundary by itself.
- The dispatcher now contains ordinary tool exceptions as a generic failed result and propagates coroutine cancellation rather than swallowing it.
- Read-only tool results are capped at 12,000 characters, with an explicit truncation notice, to prevent large memory/task/reminder lists from overwhelming the conversation context.
- The output cap is implemented as a shared pure Kotlin helper and has focused unit tests for normal output, truncation boundaries and invalid limits.
- This is not yet a model-driven agent loop: the model cannot issue structured tool calls, and no write-capable tool is registered.
- There is no unified planner/executor loop, structured tool-call parser, execution timeout policy, per-tool permission manifest, or durable audit trail.

**Required:** extract command handling from the activity, adapt existing safe operations into explicit tools, and route all future device-affecting actions through the dispatcher.

### P2 — Provider registry and capability routing

- Current providers are hard-coded to Groq, Gemini, OpenAI and a configurable OpenAI-compatible Private LM.
- Private LM cleartext URLs are now limited to localhost, private IPv4/IPv6 ranges, Tailscale's shared-address range or `.local` hosts in debug builds; release builds require HTTPS. The request path revalidates stored legacy settings before sending credentials; base URLs containing userinfo, query strings, fragments or invalid ports are rejected.
- `YaraProviderRouter.suggestForTask` uses static task labels; it is not capability discovery and does not verify model support.
- The provider request path assumes an OpenAI-compatible `/chat/completions` contract. Provider-specific adapters are needed before adding providers with materially different APIs.
- The existing fallback/privacy gate is valuable and must remain in force. Cloud fallback from Private LM must never become implicit.

**Required:** typed provider adapters, model metadata with source/freshness, capability declarations, health checks, and contract tests. Add other providers only after API, privacy, pricing and license review.

### P2 — Memory retrieval and scopes

- Memory records are encrypted at rest, which must be preserved.
- Retrieval is currently lexical token overlap over at most 500 decrypted records; it is not semantic retrieval.
- Project scoping exists in the record schema but is not yet surfaced as a first-class user-controlled memory scope in the current chat flow.
- Deduplication now scans up to 500 records (rather than the default 100); duplicates older than that bound may still be missed in very large archives.

**Required:** explicit CHAT/PROJECT/SHARED scopes, access filters before context assembly, explainable retrieval, bounded indexing in memory only, and regression tests that prove plaintext is not persisted.

### P2 — UI and maintainability

- `MainActivity.kt` still owns conversation state, voice lifecycle, command parsing, provider calls and settings presentation. Chat archive, memory, reminder and task storage operations have been moved to `Dispatchers.IO` where they are invoked from coroutine paths.
- Reminder and task IDs are now generated by SQLite inside each insert transaction, avoiding collisions when two records are created within the same millisecond.
- Task/reminder deletion now removes the SQLite row before clearing its encrypted title, so a failed database delete cannot leave a live row whose title has already been erased.
- This increases regression risk and makes feature-level tests difficult.

**Required:** move orchestration into a ViewModel/use-case layer and keep Compose screens focused on rendering and user interaction.

## Current release boundary

- The successful Build 318 artifact was produced from commit `452f31f...` before the latest approval-policy and speech-privacy changes.
- Subsequent hardening adds strict expiry-at-boundary handling, rejects reusable approvals for sensitive/destructive tools, and rejects malformed SHA-256 approval digests.
- Speech input now has an on-device-first policy and explicit remote-recognition opt-in. The latest full CI run must complete before calling these changes verified.
- Persian TTS model download and extraction now enforce archive/extraction size limits; checksum pinning remains open.
- The debug build uses an `.candidate` application ID suffix, so it can be installed alongside the existing app. It is a test candidate, not a signed production release.
- No merge to `main`, production release, paid service activation, or device permission expansion is authorized by this work.

## Execution order

1. Finish CI for the latest storage-ID and speech-cancellation changes; inspect the resulting artifact before installation.
2. Add focused tests for approval replay, malformed digests, expiry boundaries, and dispatcher concurrency.
3. Extract the current command handling from `MainActivity` without changing behavior.
4. Add a trusted approval UI/store and only then register write-capable or model-selected tools.
5. Audit STT processing mode and TTS model integrity.
6. Compare VRM candidates and implement the real 3D avatar.
7. Add provider adapters/capabilities and scoped memory retrieval.
8. Run device validation on Galaxy A52 / Android 14 before promoting a candidate.
