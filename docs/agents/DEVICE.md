# Checking on a device

Headless previews (`docs/agents/PREVIEWS.md`) are the default visual check. Go to a device only for what a single frame cannot show: navigation, motion, real blur, IME/keyboard, insets and system bars, back gestures, overlays over other apps, real data flows. Always say which surface produced your evidence.

There is no scripted end-to-end suite. A flow is checked dynamically: an agent drives the app on an emulator and judges what it sees, or the owner tests the build in [Jean-Calcul Preview](DEV-PREVIEW.md).

## 1. Agent-driven emulator (default device)

Use a dedicated AVD with no Google account and only synthetic data. Build the x86_64 variant: `-Pjeancalcul.emulator=true` also turns off the in-app update check. Run on the Factory host with KVM. Inside `nix develop`:

```sh
./gradlew -Pjeancalcul.emulator=true :app:assembleDebug
android emulator list | create | start <name> | stop <name>
android install --apks=app/build/outputs/apk/debug/app-debug.apk --device=<serial>
android screen capture --output=build/device/<step>.png [--annotate]   # --annotate numbers UI elements
android layout --pretty --output=build/device/layout.json              # UI tree with bounds
android input tap|swipe|scroll|text|key …                              # see `android help input`
```

- Walk the flow the change touches as a user would, including back, rotation, large font or dark mode when relevant. Probe the edges instead of the happy path only.
- Capture each meaningful step, open every PNG yourself and record one concrete observation per image. Keep captures in `build/device/`, which is Git-ignored.
- Report what you exercised, what you saw and what stays NOT_RUN. Captures show end states only: never claim fluidity or haptics from them.
- Stop the emulator when you are done; it holds about 4 GB of RAM.

## 2. The owner's phone (only when asked)

The owner sometimes asks for checks on their own phone (Samsung, Android 17) over wireless ADB through Tailscale. Rules, all mandatory:

- Never install, `pm clear`, or run anything on it without an explicit request in this conversation. `pm clear` wipes their real Jean-Calcul data: ask before each run (AskUserQuestion with a "Oui" option).
- The address/port changes when wireless debugging restarts; ask for it, ping first.
- Before any dump/tap/capture: `adb shell dumpsys activity activities | grep topResumedActivity`. If another app is on top, do not capture — their screen is private. Delete any capture that shows another app.
- Never reverse-scroll inside sheets or at the top of the Brief (it closes them).

## 3. Preview APKs

For the owner to test work in progress, push to **Jean-Calcul Preview** (`DEV-PREVIEW.md`): a separate app, a local build, no CI wait. That is the owner's own acceptance test, not your evidence.

Pushes to the foundation branch build a signed ARM64 preview that the owner installs through the in-app updater (`docs/features/PREVIEW-UPDATES.md`).
