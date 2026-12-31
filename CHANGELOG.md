# Changelog

## Unreleased

### Fixed
- Mali gamescope payload `20261227.2-mali` (gamescope A63) for the vc33 black picture on Gamescope + Mali Venus: a shm Wayland commit on a gamenative-drm session is signaled ready instead of waiting on a memory fence that has no fd (the vc33 EBADF waitable error), the commit done path requests a focus reroll when its window is not focused, and `gamenative A63:` lines on stderr log the commit/focus chain for the next `wine_debug.log`.
- Mali gamescope payload `20261227.1-mali` (gamescope A62) for the black picture on Gamescope + Mali Venus: the pool-backed scan-out image now takes the storage-shadow path on a gamenative-drm session (only TRANSFER_DST, not STORAGE), and rate-limited `gamenative A62:` lines on stderr log every present/composite/commit decision for the next `wine_debug.log`.
- Mali Venus switch: the unset state (Auto) now survives a save. The `maliVenus` container extra is written only for an explicit On or Off, so an Auto container stays Auto and a G2-Ultra still keeps Venus off. Explicit On and explicit Off behave as before.
- The Mali Venus switch in the Graphics tab is now a three-way choice: Auto, On, Off. Auto is the default.
- The default container config dialog now saves the Mali Venus switch, so new containers and container resets use the chosen state and the spoken launch status matches the route that runs.
- `mali-venus-pins.yml` now declares `permissions: contents: read`.
- Gamescope-mode physical keyboard shortcuts now keep their modifiers in the game. The gndrm input injector (`libgamenative_drm_mali.so`, rebuilt from `tools/gndrm` with patch `0002-virtual-keyboard-modifiers.patch`) now sends `zwp_virtual_keyboard_v1.modifiers` after each Shift, Caps Lock, Ctrl, Alt, Num Lock or Super key event. Gamescope's wlroots virtual keyboard does not derive modifiers from key codes, and Xwayland 24.1.5+ takes modifier state only from `wl_keyboard.modifiers`, so Ctrl+Tab and other Ctrl/Shift/Alt combos used to arrive as the bare key. Numpad Enter, Print Screen and Scroll Lock now map to X keys 104, 107 and 78 in `Keyboard.java` (with their keysyms), so those keys reach the game too.
