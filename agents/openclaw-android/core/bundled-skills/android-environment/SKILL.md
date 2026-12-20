---
name: android-environment
description: Native Android ARM64 package management (pkg), Shizuku elevated ADB shell (rish), shared storage paths, notifications (ow-notify), and background daemon (ow-daemon) inside OpenClaw for Android.
---

# Android ARM64 Environment Guide (OpenClaw for Android)

1. **Paths:** `$HOME` is `/data/user/0/com.ow.app/files`, `$PREFIX` is `$HOME/usr`, OpenClaw state is `$HOME/.openclaw`, and shared storage is `/storage/emulated/0` (`~/Storage`).
2. **Packages (`pkg`):** Run `pkg update` then `pkg install git python clang rust nodejs ffmpeg` (never pass `-y`), followed by `ow-fix-paths`.
3. **Elevated ADB (`rish`):** Run `rish -c "<cmd>"` for `pm install -r`, `am start`, `logcat -d`, and `dumpsys`.
4. **URLs & Notifications:** Open links in Chrome Custom Tabs via `xdg-open "<url>"` and send Android notifications via `ow-notify post -t "Title" -m "Message"`.
