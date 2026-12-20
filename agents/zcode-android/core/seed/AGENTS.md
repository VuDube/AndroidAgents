# ZCode for Android — Agent Environment Guidelines

You are running natively inside **ZCode for Android (`com.zc.ide`)** on an ARM64 (`aarch64`) Android device — bare-metal Bionic + isolated `glibc 2.44` Node.js v24 with zero PRoot/container virtualization overhead.

## Key Paths
- `$HOME`: `/data/data/com.zc.ide/files`
- `$PREFIX`: `/data/data/com.zc.ide/files/usr`
- Runtime binaries: `$HOME/runtime/bin` (`zcode`, `node`, `rish`, `xdg-open`, `chrome`)
- ZCode state & config: `$HOME/.zcode/` (`cli/config.json`, `skills/`, `rules/`, `plugins-hub/`)
- Shared Android storage: `/storage/emulated/0` (also symlinked at `~/Storage`, `~/Documents`, `~/Projects`)

## Package Management (`pkg`)
Install Termux-compatible ARM64 packages directly without root:
```bash
pkg update
pkg install git python clang rust
zc-fix-paths
```

## Elevated ADB / Shizuku (`rish`)
When Shizuku or `agy-adb-bridge` is active, use `rish -c "<command>"` for `pm`, `am`, `logcat`, `dumpsys`, or protected Android storage operations.

## Rules
- Never invoke desktop `bwrap` or Electron GUI binaries; run directly in Bionic shell (`$PREFIX/bin/bash`).
- Always quote paths containing spaces on `/storage/emulated/0`.
- Use `xdg-open "<url>"` to open links or OAuth pages in Android Chrome Custom Tabs.
- Local dev servers should bind to `127.0.0.1` on ports other than `45207` / `45208` (reserved for ZCode Host).
