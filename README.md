# ROSHA

ROSHA is an independent Android AI assistant project. The active Android application is the `:rosha` Gradle module, with application ID `com.rosha.assistant`.

## Current state
- Independent Android application scaffold created.
- New agent runtime boundary and initial fail-closed tests added.
- Build and test workflow targets only `:rosha`.
- No prior application source is included in the active Gradle build.
- The current UI is a bootstrap screen, not a feature-complete assistant.

## Architecture
See [the independent engine design](PROJECTS/ROSHA/NEW_ENGINE_ARCHITECTURE.md) and [architecture decisions](PROJECTS/ROSHA/ARCHITECTURE_DECISIONS.md).

## Safety
Unknown tools are rejected. Mutating and sensitive tools require a single-use approval bound to the exact tool call. Model adapters cannot execute tools directly.

## Build
```bash
gradle :rosha:testDebugUnitTest
gradle :rosha:assembleDebug
```

Device testing, voice, persistent memory, provider adapters, plugins, avatar runtime and production signing remain pending.
