Yara Android 0.3.7 — Third-party asset and model notices

The generic third-party anime VRM previously included in debug builds was removed because it did not represent Yara's identity. The app currently uses its local 2D fallback; no 3D model or Three.js viewer is bundled.

1) Persian speech synthesis
- Runtime: sherpa-onnx v2.0.1 Android AAR, Apache License 2.0
- Voice: vits-piper-fa_IR-amir-medium, converted Piper model
- Model archive: https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-fa_IR-amir-medium.tar.bz2
- Model card and samples: https://k2-fsa.github.io/sherpa/onnx/tts/all/Persian/vits-piper-fa_IR-amir-medium.html
- Voice: fa_IR-amir-medium from rhasspy/piper-voices; its model card identifies the source speech dataset as CC0. The sherpa-onnx converted archive is used for Android inference.
- The model is downloaded to app-private storage on first use; generated speech is processed locally.

2) Web search HTML parser
- Jsoup 1.18.3: MIT License — https://jsoup.org/license
- Used to parse DuckDuckGo HTML result titles, snippets, and source links.
