# ROSHA — Validation Log

## Build 427

- Workflow: [Build Android APK #427](https://github.com/iman-shirin/yara-android/actions/runs/47977569706)
- Commit built: `86a238a6dd8ee923737ca999118b9d8f74e7e523`
- Result: **success**
- Gradle configuration, unit tests (including the new tool-output limiter tests), test report verification, debug APK assembly, SHA-256 verification and artifact upload: passed
- Artifact: `Yara-Android-debug-427` (Artifact ID `16130722855`)
- Extracted APK size: 43,641,086 bytes
- APK SHA-256: `dd8f5a5fa41773ea697b53aa639f1f1dc32d2c2e8b331abebba97d68c435f8e9`
- The extracted APK hash was independently recomputed and matches the checksum file in the artifact.
- Candidate package configuration remains `com.yara.assistant.candidate`, versionName `0.4.5-candidate`, versionCode `18`, minSdk 26, ARM64.
- No physical-device install or runtime test has been performed yet.

Build 427 includes the SQLite-generated task/reminder IDs, safer deletion ordering, cancellable Persian TTS, and the shared 12,000-character output limiter for read-only tools. It is the latest code-complete candidate built and verified in CI; subsequent commits are documentation/CI workflow maintenance only.

## Build 420

- Workflow: [Build Android APK #420](https://github.com/iman-shirin/yara-android/actions/runs/47977421944)
- Commit built: `8eff1ef8e2dac732e9267b601b237522d06b12a1`
- Result: **success**
- Gradle configuration, unit tests, test report verification, debug APK assembly, checksum generation and artifact upload: passed
- Artifact: `Yara-Android-debug-420` (Artifact ID `16129898932`)
- Extracted APK size: 43,624,702 bytes
- APK SHA-256: `e58bf37d5fdc8992be0a168ba519e3ce202292876dfd4e816a97701afade66b3`
- The extracted APK hash was independently recomputed and matches the checksum file in the artifact.

Build 420 includes SQLite-generated task/reminder IDs, safer deletion ordering, and cancellable Persian TTS. It predates the shared read-only tool-output limiter and its focused tests.

## Build 401

- Workflow: [Build Android APK #401](https://github.com/iman-shirin/yara-android/actions/runs/47916672798)
- Commit built: `eada8280b507a08acdcbe103a1868a5c22a0275e`
- Result: **success**
- Gradle configuration, unit tests, test report verification, debug APK assembly, SHA-256 verification and artifact upload: passed
- Artifact: `Yara-Android-debug-401` (Artifact ID `16103571330`)
- Extracted APK size: 43,624,702 bytes
- APK SHA-256: `e8032e663e961012ca13f566181c26bd428705c8b5474112f1a506c44ed4967b`
- The extracted APK hash was independently recomputed and matches the checksum file in the artifact.
- Candidate package configuration: `com.yara.assistant.candidate`, versionName `0.4.5-candidate`, versionCode `18`, minSdk 26, ARM64.
- No physical-device install or runtime test has been performed yet.

Build 401 is the last verified artifact before the subsequent SQLite-generated task/reminder ID and cancellable Persian TTS changes. Those later changes are not yet represented by this APK; their CI runs are in progress. The ZIP artifact itself is available for download from this conversation; it is a debug candidate, not a production release.

## Build 399

- Workflow: [Build Android APK #399](https://github.com/iman-shirin/yara-android/actions/runs/47916393437)
- Commit built: `79cd8ac613a6feecaf0348f5e5b3da031c342c4f`
- Result: **success**
- Gradle configuration, unit tests (including Private LM IPv4/IPv6/Tailscale and unsafe-URL tests), test report verification, debug APK assembly and artifact upload: passed
- Artifact: `Yara-Android-debug-399` (Artifact ID `16103830640`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `454f80a5327856f7963d00919349e15e52e184e9b092f0134db85252f64a32cf`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 399 is the current verified debug candidate. It includes local-only avatar WebView restrictions, Private LM HTTP restrictions and the read-only tool host. No physical-device install test has yet been performed.

## Build 391

- Workflow: [Build Android APK #391](https://github.com/iman-shirin/yara-android/actions/runs/47916006026)
- Commit built: `be8062d230211f75ab79c1329f2872235f1695bf`
- Result: **success**
- Gradle configuration, unit tests (including Private LM endpoint policy tests), test report verification, debug APK assembly and artifact upload: passed
- Artifact: `Yara-Android-debug-391` (Artifact ID `16101294018`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `57c4e2c3b7c63bfbfcaaa6a576fffd3cce42757a0687967abcbbcb0998fe9832`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 391 predates the subsequent Tailscale shared-address allowance, stricter URL component validation, and speech-status cleanup; those changes are being validated in Build 399.

## Build 379

- Workflow: [Build Android APK #379](https://github.com/iman-shirin/yara-android/actions/runs/47915276282)
- Commit built: `77a610c6cf7221b5ab9603a6efe75d5b811a45e3`
- Result: **success**
- Gradle configuration, unit tests, test report verification, debug APK assembly and artifact upload: passed
- Artifact: `Yara-Android-debug-379` (Artifact ID `16100724501`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `0c0660d9c6bb50fd8b36bd5b93ee0cb21deb3cbc917e0ed4c08e5294d11b9bf3`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 379 includes local-only avatar WebView restrictions and a restrictive Content Security Policy. It predates the subsequent Private LM HTTP endpoint restrictions and their tests.

## Build 371

- Workflow: [Build Android APK #371](https://github.com/iman-shirin/yara-android/actions/runs/47914812828)
- Commit built: `8dc247b77a8702711a675f6129ac76a743e6b8ab`
- Result: **success**
- Gradle configuration, unit tests (including dispatcher failure/cancellation tests), test report verification, debug APK assembly and artifact upload: passed
- Artifact: `Yara-Android-debug-371` (Artifact ID `16101274498`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `4fe80b3bf7664931a2fc18818c0b26018f52e0b7f012790622b8afccefcc98f6`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 371 predates the subsequent local-only avatar WebView restrictions and Content Security Policy, which are being validated in Build 379.

## Build 359

- Workflow: [Build Android APK #359](https://github.com/iman-shirin/yara-android/actions/runs/47914210808)
- Commit built: `721a6e347d5bbb6238d6018bd8b13b7f67a650d4`
- Result: **success**
- Gradle configuration, unit tests, test report verification, debug APK assembly and artifact upload: passed
- Artifact: `Yara-Android-debug-359` (Artifact ID `16102167255`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `77e63a37f0528a7ecba126b0401c21e6d1996d64ff39fe3b495f8ba277ec4763`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 359 includes the read-only tool metadata, Persian memory-search command and expanded memory deduplication scan. It predates the subsequent MainActivity IO and tool-failure containment changes.

## Build 342

- Workflow: [Build Android APK #342](https://github.com/iman-shirin/yara-android/actions/runs/47913343841)
- Commit built: `c680aea56eaaf4ad6994b03c7d573757ec0377f6`
- Result: **success**
- Gradle configuration, unit tests, test report verification, debug APK assembly and artifact upload: passed
- Artifact: `Yara-Android-debug-342` (Artifact ID `16100743625`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `8fbe9c7bba46c93d3f64660a1dee97c826f7faf28b23debf6113db71e9e33dbb`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 342 includes the first `YaraToolHost` integration for read-only memory, reminders and task operations. It predates the subsequent IO-dispatch and explicit memory-search command changes.

## Build 333

- Workflow: [Build Android APK #333](https://github.com/iman-shirin/yara-android/actions/runs/47912869054)
- Commit built: `02965c591d15d13c76373c3c29959d987291d833`
- Result: **success**
- Gradle configuration, unit tests, test report verification, debug APK assembly and artifact upload: passed
- Artifact: `Yara-Android-debug-333` (Artifact ID `16101423877`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `1abf4e03f4cd7eaa807d1841530ca0148626e1301b24d51ca4926ecc5544333a`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 333 includes the strict approval and speech-privacy changes plus bounded TTS archive download/extraction. It predates the subsequent `YaraToolHost` read-only integration.

## Build 329

- Workflow: [Build Android APK #329](https://github.com/iman-shirin/yara-android/actions/runs/47912068613)
- Commit built: `bcd79ba5a1e6b566b37c3ce120c18ab9e6e82e69`
- Branch: `project/rosha-aether-study`
- Result: **success**
- Gradle configuration: passed
- Unit tests: passed; report verification passed
- Debug APK assembly: passed
- APK existence and SHA-256 verification: passed
- Artifact: `Yara-Android-debug-329` (Artifact ID `16100779293`)
- Extracted APK size: 43,624,586 bytes
- APK SHA-256: `815e2ea164abbff3dd248247c0d3b616ac120367b7f06ee0a87953307a5ba3a4`
- The extracted APK hash was independently recomputed and matched the workflow checksum file.

Build 329 includes:
- strict approval expiry boundary;
- single-use-only approvals for sensitive/destructive tools;
- malformed SHA-256 approval digest rejection;
- concurrent single-use approval replay test;
- on-device-first speech recognition and explicit remote recognition opt-in.

## Build 325

- Workflow: [Build Android APK #325](https://github.com/iman-shirin/yara-android/actions/runs/47911824968)
- Commit built: `946861e6ebc6d9ac56e47e99322e4ae959222b10`
- Result: **success**
- Unit tests and report verification: passed
- Debug APK assembly and artifact upload: passed

## Build 318

- Workflow: [Build Android APK #318](https://github.com/iman-shirin/yara-android/actions/runs/47909416485)
- Commit built: `452f31f538280424ef20b2c225166117afcf39b7`
- Result: **success**
- Unit tests and report verification: passed
- Debug APK assembly and artifact upload: passed

## Important boundary

Build 329 predates the subsequent TTS archive/extraction size-limit change in `YaraVoice.kt`. That latest source change, and the documentation commits after Build 329, still require a fresh CI run before the branch's current HEAD can be called fully verified.

The APKs above are debug candidates, not signed production releases. No on-device installation or Galaxy A52 runtime test has been performed by this workflow.
