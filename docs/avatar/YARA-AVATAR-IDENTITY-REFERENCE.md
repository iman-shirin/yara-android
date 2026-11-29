# YARA — Canonical Avatar Identity

**Authority:** The four user-supplied reference images in the project conversation on 2026-11-29 are the canonical visual source. This document records their identity constraints for implementation.

## Reference roles
1. Primary portrait: overall face, hair silhouette, skin tone, glasses, and approved light-grey hoodie.
2. Close-up portrait: eye shape and spacing, nose, lips, face proportions, and clear-frame glasses.
3. Character sheet: front/side/three-quarter/back hair silhouette, texture, and neutral/soft-smile/thoughtful/happy expression targets. Treat incidental character-sheet text as artwork, not verified biography.
4. Expression sheet: neutral, happy, laugh, surprised, angry, and cry states.

## Identity lock
- Semi-realistic, softly rendered young-adult feminine character.
- Long, layered, naturally wavy near-black hair with full wispy bangs.
- Warm brown eyes; preserve eye shape, eyelid geometry, and spacing.
- Light warm-neutral skin, delicate nose, softly defined jaw and chin, natural muted-rose lips.
- Thin transparent/clear-frame eyeglasses; preserve lens shape, bridge, and placement.
- Baseline demeanor: calm, thoughtful, kind, approachable.
- Approved clothing references include a light-grey hoodie and a black top.
- Do not change apparent age, ethnicity, face shape, eye shape, nose, lips, jawline, skin tone, or defining facial proportions.
- Do not replace this identity with a stock/anime VRM or another generic face.

## Runtime behavior
- One identity across idle, listening, thinking, speaking, happy, surprised, angry, sad, and error states.
- Natural blinking, subtle head motion, and speech-synchronized mouth/viseme animation.
- Expressions must not distort the identity.
- A 2D image fallback is acceptable only as a fallback and must not be described as a completed 3D avatar.
- The user retains final approval of the model.

## Implementation status and hard limitation
The AVATAR-006 WebView/Three.js/three-vrm code is a rendering runtime, not a character model. The current workflow fetches a generic third-party anime VRM (yara_anime_girl.vrm); that model is not the canonical Yara identity and must not be represented as such. A custom VRM matching the four references is still required before claiming that the 3D avatar is complete.

Until a matching custom model is integrated, use only an approved portrait-based 2D fallback. Do not silently show the generic VRM as Yara.