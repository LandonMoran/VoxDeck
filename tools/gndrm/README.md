# gndrm daemon (`libgamenative_drm_mali.so`)

VoxDeck ships the gndrm daemon in the app under two names: `libgamenative_drm.so` (non-Mali
GPUs) and `libgamenative_drm_mali.so` (Mali GPUs). `GameNativeDrm` loads the one that matches
the GPU. The Mali daemon is rebuilt here so the Gamescope input injector announces keyboard
modifiers; the non-Mali daemon stays on the GameNative binary that matches the standard
payload.

## Source and patch

- **Repository:** https://github.com/GameNative/gamenative-drm.git
- **Commit:** `99d7ec0093e15d21538b92fe5424be100384b773` (`injector: type committed text
  through gamescope's input method (#92)`)
- **Crate:** `modules/gndrm-android` (cdylib `gamenative_drm`), workspace modules
  `modules/gndrm-uapi`, `modules/gndrm-daemon`, `modules/gndrm-android`
- **Patch:** `tools/gndrm/patches/0002-virtual-keyboard-modifiers.patch` — the virtual
  keyboard injector sends `zwp_virtual_keyboard_v1.modifiers` after each modifier key event
  (Shift, Caps Lock, Control, Alt/Mod1, Num Lock, Super/Mod4) and never sent that request
  before. wlroots marks virtual-keyboard key events `update_state = false`, so Gamescope
  derives no modifiers from the key codes, and Xwayland 24.1.5+ takes modifier state from
  `wl_keyboard.modifiers` alone. Without the request Ctrl/Shift/Alt never reach the game
  (plain keys arrive, Ctrl+Tab and other combos arrive as the bare key).
- **Pinned build workspace:** `tools/gndrm/Cargo.toml` and `tools/gndrm/Cargo.lock` are the
  standalone three-crate workspace manifest and lockfile used by the Mali daemon rebuild.

## Build command

Prerequisites: Rust 1.101.0 with the `aarch64-linux-android` target, Android NDK r27d
(`27.3.13750724`), `git`, `readelf`, `sha256sum`. Set `ANDROID_NDK_HOME` to the NDK directory.

```sh
export ANDROID_NDK_HOME=/path/to/android-ndk-r27d
tools/gndrm/rebuild-gndrm.sh --stage
```

The script clones the repository at the commit above, applies the patches in
`tools/gndrm/patches`, installs the pinned manifest and lockfile, and runs this build:

```sh
CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android29-clang \
RUSTFLAGS='-C link-arg=-Wl,-z,max-page-size=16384 -C link-arg=-Wl,-z,common-page-size=16384' \
cargo build --release --locked --target aarch64-linux-android -p gndrm-android
```

Options: `--verify-only` checks the checked-in library without a build; `--work DIR` keeps
the build tree in a fresh directory; `--output FILE` copies the rebuilt library to FILE;
`--allow-diff` reports a hash mismatch without failing.

## Output hash

| File | Bytes | SHA-256 |
|---|---:|---|
| `app/src/main/jniLibs/arm64-v8a/libgamenative_drm_mali.so` | 825,920 | `75912026608be60b78782a9667686cb80c7d5bd253dff8a38cf065ca43b4fe14` |

- All ELF `LOAD` segments are aligned to `0x4000` (16 KB page size).
- The dynamic symbol table has 21 GameNativeDrm JNI exports, including
  `Java_app_gamenative_display_GameNativeDrm_nativeKey` and
  `Java_app_gamenative_display_GameNativeDrm_nativeText`.
