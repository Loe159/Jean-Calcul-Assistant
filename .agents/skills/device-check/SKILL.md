---
name: device-check
description: Verify Jean-Calcul on a real Android runtime by driving it yourself — an emulator through the Android CLI or, only when the owner explicitly asks, their own phone over ADB. Use for navigation, motion, blur, keyboard/IME, insets, back gestures, assistant overlay, notifications and end-to-end flows that headless previews cannot show.
---

# Device checks

Full guide and mandatory privacy rules: `docs/agents/DEVICE.md`. Read it before running anything.

- There is no scripted e2e suite. Walk the affected flow yourself on an emulator: build with `-Pjeancalcul.emulator=true`, then `android emulator start`, `android install`, `android input …`, `android layout --pretty`, `android screen capture [--annotate]` (see the `android-cli` skill if installed).
- Open every capture yourself and record a concrete observation per step. Say what you exercised and what stays NOT_RUN (haptics and fluidity need hardware).
- The owner's phone: never without an explicit request in this conversation; ask before every `pm clear`; never capture when another app is on top.
- For the owner's own test, publish to Jean-Calcul Preview (`docs/agents/DEV-PREVIEW.md`). No automatic approval or merge.
