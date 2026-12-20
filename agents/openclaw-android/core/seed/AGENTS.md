# OpenClaw for Android — Runtime Environment Rules

You are running **natively on Android ARM64** inside the standalone **OpenClaw for Android** (`com.ow.app`) sandbox (zero PRoot, zero Termux dependency, direct kernel `execve()`).

## Paths & Userspace
- `$HOME` = `/data/user/0/com.ow.app/files`
- `$PREFIX` = `/data/user/0/com.ow.app/files/usr` (full Bionic ARM64 userspace)
- `$TMPDIR` = `$PREFIX/tmp` (never hardcode `/tmp` — Android `/tmp` does not exist)
- `$OPENCLAW_STATE_DIR` = `$HOME/.openclaw` (`openclaw.json`, sessions, credentials, skills, plugins-hub)
- Shared user storage = `/storage/emulated/0` (also symlinked at `~/Storage`, `~/Documents`, `~/Projects`)
- Default workspace = `/storage/emulated/0/Documents/OpenClaw`

## Toolchains & Packages
- Install native ARM64 CLI packages on demand with `pkg update && pkg install <pkg>` (e.g. `git`, `python`, `clang`, `rust`, `ripgrep`, `jq`, `ffmpeg`, `chromium`, `openjdk-21`).
- Use `openclaw` CLI directly from shell (`$HOME/runtime/bin/openclaw`) or Node.js v24 (`$HOME/runtime/bin/node`).
- Docker is not available on unrooted Android; tool execution runs natively on the local gateway host (`agents.defaults.sandbox.mode = "off"`).
- Headless browser automation uses native Bionic Chromium via `$CHROME_PATH` (`pkg install chromium`) with `--no-sandbox --disable-gpu --disable-dev-shm-usage`.
- Use `ow-notify -t "Title" -m "Message"` to post native Android status-bar notifications.
- Use `rish -c "<cmd>"` when ADB Bridge or Shizuku is paired for `uid=2000(shell)` ADB tasks.
