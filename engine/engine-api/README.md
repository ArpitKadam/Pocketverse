# engine-api

`EngineRuntime`, `EngineLaunchRequest`, `EngineResult`, `EngineCapabilities`: the only way features talk to engines.

- **Type:** pure Kotlin/JVM library.
- **Package:** `com.pocketverse.engine.api`. The module's public API lives in `com.pocketverse.engine.api.api`; everything else is `internal`.
- **May depend on:** core-model, core-common. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P3-1: `EngineRuntime`, `EngineProvider`, `EngineCapabilities`, `EngineLaunchRequest`, `GamePaths`, `EngineResult`, `PadButton`, `PadState` (P5-6, moved from feature-player: sends only changes) and `EngineLifecycle` (the legal state order, unit tested). `StateContainer` and `StateHeader` (P3-5, the save-state file layout: a header naming engine, engine build and game, then the engine payload; unit tested). `readyListener` and `failureListener` report late events. Design and reasons: `docs/architecture/ENGINE_API.md`.
