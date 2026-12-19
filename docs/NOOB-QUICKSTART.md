# NOOB-QUICKSTART.md — From zero to master, in safe sequential steps

No programming knowledge required for steps 1–8. Everything is verified against the pinned trees in this repository — nothing here is guesswork.

## Part A — Install your first app (15 minutes)

1. **Open the [Releases page](https://github.com/VuDube/AndroidAgents/releases/latest).** You will see `.apk` files (one per app) and a `SHA256SUMS.txt`.
2. **Pick one app to start.** Recommendation for first-timers: **ZCode** (smallest APK, ~84 MB) or **OpenClaw** (gateway-style assistant).
3. **Download the APK to your phone** (or to a computer and copy it over USB).
4. **Verify the file (recommended).** On the phone with Termux-style tooling this is one command; with a computer: `sha256sum downloaded.apk` and compare with the matching line in `SHA256SUMS.txt`. If they differ, **do not install** — re-download.
5. **Allow installation.** Android will warn because the app is not from the Play Store: Settings → Apps → Special access → Install unknown apps → allow your file manager (or browser) temporarily.
6. **Install and open.** First launch extracts the agent runtime (~1–2 minutes; keep ≥1.2 GB free storage). This is normal and one-time.
7. **Connect a brain.** Each app needs an AI provider key (the app's Settings → Provider/Model screen explains its own options: cloud API key, or provider OAuth where supported). No local model is ever required.
8. **Say hello.** Type a task ("write me a grocery list app", "summarize this PDF"). The agent plans, runs tools, and shows its work. You approve each sensitive step.

## Part B — Know your five apps (what each is FOR)

| App | Best for | Superpower | On-device port | Local port |
|---|---|---|---|---|
| OpenClaw | A personal assistant that reaches you where you already are (messaging channels) | Multi-channel gateway + agents + skills + templates + code mode | Node 24 + glibc userspace | 18789 |
| Kilo | Writing and fixing code with 500+ models, parallel agents | Frontier cloud routing + private on-device model option + 17-plugin marketplace | Kilo core 7.8.40 | 45257 |
| OpenCode | Terminal-style coding agent in your pocket | Pure-Bionic core (leanest), multi-provider AI hub, extensions/plugins | OpenCode core 2.6.4 | 45167 |
| ZCode | Autonomous MCP execution with approval gates, skills and subagents | Native MCP servers + plugin marketplace with live GitHub sync + GLM-5.4 Max analysis | ZCode core 4.2.0 | 45207 |
| Antigravity | Serious agentic engineering (multi-agent workspaces, reverse engineering, voice) | Craft Anything + Ghidra 12.1.4 ARM64 analysis, parallel subagents | language_server 2.42.0 | 45157 |

All five: no root, no Termux, no Docker required. Side-by-side **Dev** editions (`--dev` builds) exist for every app so they can run next to the production build without conflicts.

## Part C — Everyday skills (the bundled kits)

Every app ships the same core skill kits inside its agent core (found in `core/bundled-skills/` of each vendored tree):

- `docx`, `pptx`, `xlsx`, `pdf`, `pdf-reading` — produce and read real Office/PDF documents from chat.
- `frontend-design`, `draft-design-system` — design-quality web UI generation.
- `android-environment` — the agent understands it is running on Android and adapts.

Usage: just ask in natural language ("make a 3-slide deck about X", "extract tables from this PDF"). The skill activates automatically.

## Part D — Keep it working (maintenance)

1. **Updates:** install a newer APK from Releases **over** the old one (same signature required — after the one-time signing bootstrap, in-place updates work; before that, releases are labelled *evaluation* and require uninstall/reinstall).
2. **Storage:** each installed app keeps ~1–2 GB extracted; clear an app's data in Android settings to reset it completely.
3. **Battery:** heavy agent runs drain battery; prefer Wi-Fi and keep the screen off during long runs where Android allows.
4. **Two apps max resident** on a 4 GB device — see `docs/OFFLOAD-PLAYBOOK.md`.

## Part E — Level up (when you're ready)

- **Build it yourself:** see the README "Build any app yourself" block — one script restores everything, one command builds.
- **Cloud offload:** pair the apps with the APEX-AI-OS repository's GitHub Actions workflows to run heavy jobs on GitHub's servers instead of your phone.
- **Per-app deep dives:** `docs/per-app/<app>.md` for each app's architecture, prompts, skills, plugins, ports and safe settings.
- **Release hygiene:** `docs/RELEASES.md` for checksums, fingerprints and the Redmi 15C acceptance procedure.
