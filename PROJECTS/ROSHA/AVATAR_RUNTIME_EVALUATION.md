# ROSHA — 3D Avatar Runtime Evaluation

**Review date:** 2026-12-08  
**Target:** Android app, Kotlin + Jetpack Compose + WebView, Samsung Galaxy A52 / Android 14  
**Decision:** Use `three@0.186.0` + `@pixiv/three-vrm@3.6.1` as the initial renderer pair, bundled locally; use companion projects as references, not whole-app replacements.

## Current branch finding

The current `app/src/main/assets/yara_avatar.html` draws a static SVG portrait. It is not a VRM renderer and has no skeletal rig, 3D scene, VRM expression controller, animation mixer, or model asset. The page itself says the dedicated 3D model is not ready.

The current Android WebView uses `WebViewAssetLoader`, disables JavaScript, file/content access and file-origin access, blocks network loads, rejects external navigation, serves only the local appassets origin, and the HTML now applies a restrictive local-only Content Security Policy. This is a hardened baseline. A 3D renderer will require JavaScript, but it must remain bundled locally and must not weaken the local-origin restrictions.

## Candidate comparison

| Candidate | Verified strengths | Limitations for ROSHA | Decision |
|---|---|---|---|
| [pixiv/three-vrm](https://github.com/pixiv/three-vrm) | Dedicated VRM loader for Three.js; MIT; version 3.6.1 reviewed; HTML usage documented with Three.js and GLTFLoader | Rendering library only; does not provide Yara's model, app UI, provider routing, or voice pipeline | **Adopt as the renderer dependency after bundling and Android WebView validation** |
| [trisanap/open-vrm-companion](https://github.com/trisanap/open-vrm-companion) | MIT; Three.js + three-vrm v3; emotion expressions, BVH animations, blink, gaze and mouth movement; README states mobile use with HTTPS/Tailscale | GitHub marks repository archived; Python Flask backend and Groq/Tavily-oriented architecture; sample VRM and animation assets have separate licensing; agent file operations must not be copied as-is | **Use as a static reference for animation/state behavior only** |
| [moeru-ai/airi](https://github.com/moeru-ai/airi) | MIT root license; broad companion architecture; browser/mobile stages, VRM, Live2D, audio pipelines, plugin system, multi-provider support | Large Vue/TypeScript monorepo with a broad dependency graph; mobile Stage Pocket is not a drop-in Android renderer; subproject and asset licenses still need review | **Use for architecture and interaction ideas, not wholesale porting** |
| [abdulyasir100/vrm-companion](https://github.com/abdulyasir100/vrm-companion) | Unity Android sample; UniVRM-based runtime loading, emotion blending, blink, idle motion and amplitude lip-sync; README targets Unity 2022.3.62f1 | Separate Unity application, not a Kotlin/WebView component; `Packages/manifest.json` includes Coplay/Unity-MCP and NativeWebSocket dependencies; README says MIT but no root LICENSE was found in the repository review, so application-source reuse rights remain unverified | **Architecture reference only; do not copy source until license is clarified** |
| [jaymanh/open-companion](https://github.com/jaymanh/open-companion) | Godot 4.7 Android + VRM companion with chat, memory, voice and runtime model import | App source is PolyForm Noncommercial 1.0.0; bundled VRM models have separate personal/non-profit restrictions; not suitable for incorporation into a distributable/commercial YARA codebase | **Do not reuse code or bundled models; reference only if needed** |
| [moeru-ai/chat](https://github.com/moeru-ai/chat) | MIT; focused VRM/WebXR experience | Primarily VR/MR/WebXR; target devices are VR headsets, not Android phone integration | **Reference only** |

## Licensing notes

- `@pixiv/three-vrm` is MIT. The reviewed package manifest reports version `3.6.1`, peer dependency `three >=0.137`, and its development dependency on Three.js `^0.186.0`. Pin the selected pair (`three@0.186.0` + `@pixiv/three-vrm@3.6.1`) in the Android asset build rather than tracking floating CDN versions. Preserve both MIT notices when distributing.
- The current `pixiv/three-vrm` README documents local HTML usage with Three.js, GLTFLoader and VRMLoaderPlugin; this fits the existing WebView architecture, subject to on-device WebGL validation.
- Open VRM Companion is MIT and is archived in GitHub repository metadata. Its README identifies the sample VRM as a VRoid Studio asset and says to bring a model whose license permits the intended use. Treat it as a static reference, not an actively maintained dependency.
- Open VRM Companion's BVH files are derived from Mixamo and subject to Adobe's Mixamo terms; do not copy those animation files into ROSHA without a separate license review.
- AIRI's root repository is MIT, but third-party resources and subprojects still require individual license checks.
- `abdulyasir100/vrm-companion` README claims MIT, but no root-level application license file was located during this review; only vendored package-level licenses were found. No application source is approved for reuse until the author clarifies the app license.
- `jaymanh/open-companion` uses PolyForm Noncommercial 1.0.0 for app source and separately restricts its bundled avatar files; exclude it from any code or asset reuse plan.
- No avatar model, BVH animation, or source code from these projects has been copied into ROSHA.

## Recommended Android implementation

### 1. Runtime

- Pin `three@0.186.0` and `@pixiv/three-vrm@3.6.1` for the first prototype; do not use unpinned CDN imports. Re-evaluate the pair only through a deliberate dependency update and a fresh Android WebView test.
- Bundle the runtime locally into Android assets (for example with Vite/esbuild) so avatar rendering works offline and does not fetch executable code from a CDN.
- Start with `WebGLRenderer`, not WebGPU, for the Galaxy A52 compatibility baseline.
- Load the approved Yara `.vrm` from the local asset path exposed by `WebViewAssetLoader`.
- Use VRM 1.0 where the approved model supports it; verify VRM 0.x compatibility only if the supplied model requires it.

### 2. WebView security

- Keep `allowFileAccess=false` and `allowContentAccess=false`.
- Keep all JS, model, textures, and animation assets local.
- Keep the explicit navigation allowlist for the appassets origin; block all other navigations and external scripts.
- Do not expose a generic JavaScript-to-Kotlin bridge. Expose only narrow, typed avatar-state methods.
- Enable JavaScript only after the local runtime and navigation restrictions are in place.
- Handle WebGL context loss, renderer disposal, Activity lifecycle, and repeated WebView creation.

### 3. Avatar state contract

The Kotlin UI should send only a small state payload to the local renderer:

- `idle`
- `listening`
- `thinking`
- `speaking`
- `error`

The renderer should own:
- VRM load and disposal;
- idle breathing and subtle head movement;
- blink timing and eye look-at;
- expression selection/fading;
- mouth/viseme animation;
- optional VRMA/BVH action playback.

The existing `YaraVoice.onMouthLevel` callback can provide a first amplitude signal for mouth movement. It is not phoneme-level lip sync; viseme-level synchronization requires phoneme timing or a dedicated viseme stream.

### 4. Performance targets

- Begin with one character, one scene, one key light, and no expensive post-processing.
- Use bounded texture dimensions and compressed textures where the model pipeline permits.
- Target stable 30 FPS on the Galaxy A52 before adding effects.
- Pause the render loop when the app is backgrounded or the avatar view is not visible.
- Keep a clear load/error state if the VRM cannot be parsed; do not silently substitute the static SVG as if 3D were complete.

## Work that can proceed now

1. Build a minimal local Three.js + three-vrm WebGL test page with no external network dependencies.
2. Add a strict WebView navigation policy and a narrow state bridge.
3. Add a renderer contract test and lifecycle handling.
4. Keep the approved Yara VRM asset as a separate gated dependency.

## Work blocked on a user-owned asset

The renderer can be implemented without deciding Yara's appearance, but a genuine Yara avatar cannot be completed without an approved Yara VRM model. The sample VRM from another repository must not be presented as Yara. Model creation or paid generation must remain separate from this code task and must not start without the required reference asset and cost approval.
