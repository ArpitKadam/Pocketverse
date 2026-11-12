# feature-player

In-game screen host, controls overlay, pause menu, state slots UI.

- **Type:** Android library.
- **Package:** `com.pocketverse.feature.player`. The module's public API lives in `com.pocketverse.feature.player.api`; everything else is `internal`.
- **May depend on:** core-*, engine-api, ui-theme-api. Enforced by `./gradlew checkModuleBoundaries`.
- **Status:** P3-4: GBA play screen. `PlayerController` runs one session on an `EngineProvider` (start, pause menu, host pause and resume, finish) and exposes `PlayerUiState`. `PlayerScreen` shows the engine's view, the on-screen pad and the pause menu (Resume, Reset, Exit; Back opens it). `PadLayouts.gba` places the controls from the installed MelonDS "My Layout" (portrait percentages and landscape offsets in `docs/design/UI_SPEC_NDS.md`); `PadLayout.buttonsAt` turns a finger position into buttons; `PadState` sends only changes.
- **Deviations from the reference:** the first of the four utility tiles is a menu button (≡), because the GBA has no use for screen swap, touch toggle, microphone or fast forward and the menu needs a touch entry. A finger on a button never also presses the cross under its corner. Pad opacity is fixed at 50 % (the MelonDS default); no layout editor yet.
- **States (P3-5):** the pause menu has Save state and Load state, each opening a slot list (Quick slot and slots 1 to 8, with thumbnail, date and time, delete). `StateSlots` maps slots to `state/quick.state`, `state/slotN.state` and `autostate/auto.state`. The automatic state is written on Exit, when the app goes to the background, and every minute while playing; it is loaded once when the engine reports the game is running, so the next launch resumes where the last one ended. A state the engine refuses at resume is skipped quietly.
- **Not here yet:** NDS (two screens, touch) in P3-6; a way to start a game fresh without resetting; themes in Phase 6.
- **Tests:** layout geometry, hit testing, pad state, controller (with a fake engine) and the screen's menu and failure dialog (Robolectric). Verified on the owner's phone with a real game on 2026-11-12.
