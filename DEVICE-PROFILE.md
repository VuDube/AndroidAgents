# DEVICE PROFILE — Xiaomi Redmi 15C

Target device for the on-device tier of the AndroidAgents fleet. **Rule (Product Brief §14.1):** public specifications are recorded here as verified *published facts*; the discovery checklist below must be completed from the physical device before any measured performance claim is made.

## Published specification (verified via public sources)

| Attribute | Value (published) |
|---|---|
| Model family | Xiaomi Redmi 15C (4G) |
| SoC | MediaTek Helio G81-Ultra (octa-core, ARMv8-A; Cortex-A75/A55 class) |
| ABI | `arm64-v8a` (64-bit primary) |
| OS | Android 15 with HyperOS 2 (shipping configuration) |
| Memory configurations | 4 GB / 6 GB / 8 GB / 12 GB variants; manufacturer memory extension claims up to 16 GB effective (storage-backed, verify on device) |
| Storage configurations | 128 GB / 256 GB / 512 GB variants |
| Battery | 6000 mAh (Gadgets360 / GSMArena published specs) |
| Display | Large-format HD+ class panel (6.9" published for 15C 4G) |
| Page size | 4 KB kernel page size on this SoC class (16 KB page-size requirement applies to *new* flagship-class devices; verify via `getconf PAGE_SIZE` on device) |

Sources: GSMArena Redmi 15C 4G specification page; Xiaomi Global product page (mi.com/global/product/redmi-15c); Gadgets360 launch report. These are the manufacturer/publisher claims — not device measurements.

## Capability floor vs the five apps

| Requirement (apps) | Redmi 15C | Verdict |
|---|---|---|
| arm64-v8a CPU | Helio G81-Ultra (arm64) | Meets |
| Android 9+ (API 28); Antigravity Android 7+ (API 24) | Android 15 / HyperOS 2 | Meets |
| 4 GB RAM minimum (all five apps) | 4 GB+ variant (higher variants exceed) | Meets minimum; offload heavy workloads |
| 0.8–2.0 GB free storage per app | 128 GB+ storage | Meets |
| Root / Termux / Docker | Not required by any app | N/A |

## Phase-0 device discovery gate (fill from the physical device)

- [ ] Model number and marketing variant: `________________`
- [ ] SoC + ABI list (`getprop ro.board.platform; getprop ro.product.cpu.abilist`): `________________`
- [ ] Android version + security patch (`getprop ro.build.version.release ro.build.version.security_patch`): `________________`
- [ ] HyperOS version/build: `________________`
- [ ] Available RAM + storage (Settings → About): `________________`
- [ ] Page size (`getconf PAGE_SIZE`): `________________`
- [ ] Battery/thermal behaviour during a 15-minute agent session: `________________`
- [ ] Installed versions of the five APKs from this repo's Releases: `________________`

## Operating policy on this device (Product Brief §14.2)

1. Keep at most two agent apps resident for daily use; each app documents a 4 GB RAM minimum.
2. Never require a local LLM; cloud models via the apps' provider settings.
3. Offload to GitHub-hosted runners: Ghidra headless analysis, Chromium/Blender workloads, toolchain installs (OpenJDK 21, clang, rust), batch agentic runs — see `docs/OFFLOAD-PLAYBOOK.md`.
4. Downloads must be resumable and SHA-256-verified before install (`docs/RELEASES.md`).
5. Expect process death / background restrictions; do not promise background execution the OS forbids.
6. Storage budget: keep ≥6 GB free (runtime extraction + workspaces).
