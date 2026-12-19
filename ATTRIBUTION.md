# Attribution & License Compliance

This repository vendors, at pinned commits, five original works created and engineered by **Yhoanes**. Their license terms (Apache-2.0 base with a mandatory **BY-NC overlay**) are honored in full.

## Upstream works and mandatory credits

| Vendored app | Original creator | Official repository (mandatory link) | License |
|---|---|---|---|
| OpenClaw for Android | **Yhoanes** | https://github.com/Yhoanes/openclaw-android | Apache-2.0 + BY-NC overlay (`agents/openclaw-android/LICENSE`) |
| Kilo for Android | **Yhoanes** | https://github.com/Yhoanes/kilo-android | Apache-2.0 + BY-NC overlay (`agents/kilo-android/LICENSE`) |
| OpenCode for Android | **Yhoanes** | https://github.com/Yhoanes/opencode-android | Apache-2.0 + BY-NC overlay (`agents/opencode-android/LICENSE`) |
| ZCode for Android | **Yhoanes** | https://github.com/Yhoanes/zcode-android | Apache-2.0 + BY-NC overlay (`agents/zcode-android/LICENSE`) |
| Antigravity for Android | **Yhoanes** | https://github.com/Yhoanes/antigravity-android | Apache-2.0 + BY-NC overlay (`agents/antigravity-android/LICENSE`) |

Under each upstream license, any redistribution **must** retain the original `LICENSE` and `NOTICE` files intact, credit Yhoanes prominently, and link the official repository. This file, the root README credits section, and the unmodified `LICENSE`/`NOTICE` files inside each vendored tree satisfy those conditions.

## Underlying AI platforms (provenance)

The vendored Android apps embed independent open-source or proprietary agent platforms; the Android ports and their native ARM64 runtimes are Yhoanes' original engineering:

- **OpenClaw** — open-source autonomous AI assistant (OpenClaw Foundation / Peter Steinberger). https://github.com/openclaw/openclaw
- **Kilo (Kilo Code)** — open-source AI coding agent platform. https://kilo.ai
- **OpenCode** — open-source terminal AI coding agent. https://github.com/anomalyco/opencode
- **ZCode** — agent IDE distribution documented in the upstream repository README (MCP execution, skills, subagents, GLM-5.4 Max analysis features).
- **Google Antigravity** — Google's agentic development platform. https://antigravity.google — the Android port is an independent engineering effort by Yhoanes; Google trademarks and the pristine Antigravity web/core payloads remain the property of Google LLC.

## Compliance posture of this repository

1. **Non-commercial.** No selling, paywalling, bundling or monetization of the works or their APKs (license §3).
2. **Attribution preserved.** Every vendored tree keeps its original `LICENSE` and `NOTICE`; nothing removed, obscured or replaced (license §2).
3. **No rebranding.** Application identities (`com.ow.app`, `com.kl.ide`, `com.oc.ide`, `com.zc.ide`, `com.agy`), names, versions and ports are unchanged; unified-layer files are new, clearly separate content.
4. **Pinned provenance.** Every vendored file is traceable to the exact upstream commit recorded in `manifests/upstream-pins.json`.
5. Commercial use of any vendored app requires prior written authorization from Yhoanes per the upstream license terms.
