# Checking on a device

Headless previews (`docs/agents/PREVIEWS.md`) are the default visual check. Go to a device only for what a single frame cannot show: navigation, motion, real blur, IME/keyboard, insets and system bars, back gestures, overlays over other apps, real data flows. Always say which surface produced your evidence.

There is no scripted end-to-end suite. A flow is checked dynamically: an agent drives the app on an emulator and judges what it sees, or the owner tests the build in [Jean-Calcul Preview](DEV-PREVIEW.md).

## 1. Agent-driven emulator (default device)

Use the dedicated AVD `jc-factory` (API 35, no Google account, synthetic data only), managed by four scripts. Run on the Factory host with KVM:

```sh
scripts/device/up                      # take the host-wide lease, boot from the clean snapshot
scripts/device/install                 # build -Pjeancalcul.emulator=true (also turns off the update check) and install
# drive the app; `up` prints JC_DEVICE_SERIAL=emulator-5554
android screen capture --device=emulator-5554 --output=build/device/<step>.png [--annotate]   # --annotate numbers UI elements
android layout --device=emulator-5554 --pretty --output=build/device/layout.json              # UI tree with bounds
android input tap|swipe|scroll|text|key …                                                     # see `android help input`
scripts/device/down                    # always, even after a failure
```

- `up` waits for the host-wide device lock (one emulator or Gradle job at a time, across cards), starts a fresh copy of the `clean` snapshot and leaves nothing behind at `down`. The lease expires after 45 minutes. Exit 3 (no KVM) and 4 (under 5 GB of free RAM) are NOT_RUN: write the reason in the hand-off and leave the flow to the owner's Preview test. Exit 75 means another card held the lock for an hour. Do not retry in a loop.
- The first `up` on a host creates the AVD and the snapshot, about 5 minutes. After that it takes seconds.
- Anything that starts Gradle goes through `scripts/device/with-lock --`. `install` and the holder of the lease are covered already.
- Walk the flow the change touches as a user would, including back, rotation, large font or dark mode when relevant. Probe the edges instead of the happy path only.
- Capture each meaningful step, open every PNG yourself and record one concrete observation per image. Keep captures in `build/device/`, which is Git-ignored.
- Report what you exercised, what you saw and what stays NOT_RUN. Captures show end states only: never claim fluidity or haptics from them.
- Stop the emulator with `scripts/device/down` when you are done; it holds about 3 GB of RAM and blocks every other card.

## 2. The owner's phone (only when asked)

The owner sometimes asks for checks on their own phone (Samsung, Android 17) over wireless ADB through Tailscale. Rules, all mandatory:

- Never install, `pm clear`, or run anything on it without an explicit request in this conversation. `pm clear` wipes their real Jean-Calcul data: ask before each run (AskUserQuestion with a "Oui" option).
- The address/port changes when wireless debugging restarts; ask for it, ping first.
- Before any dump/tap/capture: `adb shell dumpsys activity activities | grep topResumedActivity`. If another app is on top, do not capture — their screen is private. Delete any capture that shows another app.
- Never reverse-scroll inside sheets or at the top of the Brief (it closes them).

## 3. Preview APKs

For the owner to test work in progress, push to **Jean-Calcul Preview** (`DEV-PREVIEW.md`): a separate app, a local build, no CI wait. That is the owner's own acceptance test, not your evidence.

Pushes to the foundation branch build a signed ARM64 preview that the owner installs through the in-app updater (`docs/features/PREVIEW-UPDATES.md`).
