# OFFLOAD-PLAYBOOK.md — Redmi 15C heavy-workload offload strategy

**Policy source:** APEX Product Brief §14.2 (mobile performance policy). **Principle:** the phone orchestrates; the cloud executes. No local LLM, no root, no Termux, no Docker required on the device.

## 1. The two tiers

| Tier | Engine | Runs |
|---|---|---|
| **Device tier** (Redmi 15C) | the 5 apps' native ARM64 runtimes | chat, control UI, approvals, light MCP tools, skills (docx/pptx/xlsx/pdf), small code edits, workspace browsing |
| **Cloud tier** (GitHub-hosted runners, free for public repos) | GitHub Actions on `ubuntu-latest` (7 GB RAM class) | APK builds of all five apps, batch agentic runs, Ghidra 12.1.4 headless analysis, Chromium/Blender workloads, OpenJDK 21 / clang / rust toolchains, release packaging + SBOM |

## 2. Workload placement rules

1. **< 1 GB RAM, < 5 min** → device. (Chat, doc skills, file edits, code questions.)
2. **1–4 GB RAM or 5–30 min** → device if plugged in and cool; otherwise cloud. (Multi-file refactors, large repo scans.)
3. **> 4 GB RAM, > 30 min, or GUI/browser-based** (Ghidra, Chromium, Blender, local GGUF models) → **cloud always.** These exceed the upstream-documented 4 GB minimum by design.
4. **Never on device:** installing toolchains (OpenJDK 21, clang, rust), running multiple agent cores simultaneously, model inference beyond tiny drafts.

## 3. How to offload (concrete paths)

- **Cloud builds of the apps themselves:** this repository's `android-build.yml` does it automatically on every change to `agents/**` — artifacts and Releases carry the APKs; the phone only downloads.
- **Cloud agent runs:** open an issue or push a task to the APEX-AI-OS repository; its workflows execute on GitHub runners and commit results back; the device apps then pull the workspace via git (the apps' GitHub OAuth bridges — schemes `openclaw`, `kilo-desktop`, `opencode`, `zcode`, `antigravity` — connect the on-device agents to the owner's repositories).
- **Reverse engineering (Antigravity):** run Ghidra headless in a cloud workspace; move only the analysis reports to the device app.

## 4. Device-side discipline (§14.2 checklist compliance)

- Keep at most **two** agent apps installed for daily use (each documents a 4 GB RAM floor).
- Load skill descriptions first; full skill content only on activation (upstream behavior).
- Cache only bounded, versioned, non-sensitive resources.
- Expect Android to kill backgrounded agents; do not rely on background completion — use the cloud tier for anything long.
- Downloads (APKs, workspaces) must be resumable and SHA-256 verified (`docs/RELEASES.md`).
- Keep ≥ 6 GB free storage on a 128 GB device: two apps (~4 GB) + workspaces + Android headroom.

## 5. Measurement gates (before any performance claim)

Per §14.3: fill the Phase-0 discovery gate in `DEVICE-PROFILE.md` from the physical device, then record peak PSS/RSS per app, cold-start times, process kills, thermal throttling and battery drain for your chosen workload mix. A release gate uses **measured** thresholds from the real device — never invented numbers.
