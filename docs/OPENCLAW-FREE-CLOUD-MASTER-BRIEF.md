# OPENCLAW-FREE-CLOUD-MASTER-BRIEF.md — Free & Free-Tier Cloud APIs to Fully Power OpenClaw on Android

**Status:** Plan-of-record companion to `docs/per-app/openclaw-android.md` and `docs/FORENSIC-AUDIT.md`.
**Scope:** every free / free-tier cloud API that the vendored **OpenClaw for Android** app (`com.ow.app` / `com.ow.dev`, gateway `openclaw@2026.12.1`, Node v24.22.3 LTS, Control UI on `127.0.0.1:18789`) can consume to deliver **full functionality at maximum speed with zero mandatory spend**, engineered for the Xiaomi Redmi 15C (4 GB RAM class) under the APEX offload policy (`docs/OFFLOAD-PLAYBOOK.md`).
**Method:** every limit below was verified against the provider's own documentation or the cited source during this audit (December 2026). Free tiers rotate — each table states the verification date; re-verify before relying on a number. Nothing here is invented; where a provider does not publish a hard number, that is stated.

---

## 1. How OpenClaw consumes cloud APIs (the integration surface)

OpenClaw is an **authentic multi-channel AI gateway**: it runs the real `openclaw gateway run --port 18789 --bind loopback --auth token` natively on the phone (direct `execve()`, no PRoot/Termux/Docker/root). Its cloud-facing surfaces are:

| Surface | Where it is configured | What you point it at |
|---|---|---|
| **Model providers** (chat/agentic reasoning) | `~/.openclaw/openclaw.json` → model provider entries; Control UI → Settings | Any **OpenAI-compatible endpoint** (the entire §2 catalog), incl. OpenRouter's single key over hundreds of models |
| **Channels** (WhatsApp/Telegram/Discord/Slack…) | Onboarding + Settings → Channels; credentials sealed in Android Keystore (`SecretStore`, AES-256-GCM) | §5 channel APIs |
| **MCP servers** (tools) | `mcp.servers` in `openclaw.json` + `~/.agents/mcp.json`; 1-Tap ARM64 plugin catalog | §6 tool/model APIs (search, fetch, browser, reverse engineering, GitHub) |
| **Skills** (`~/.openclaw/skills/`) | bundled 8-skill kit + synced `SKILL.md` bundles | deterministic; no cloud needed |
| **Gateway remote access** (optional) | loopback-only by default; tunnel options in §7 | Cloudflare Tunnel / Tailscale |

**Design rule for the Redmi 15C:** the phone never runs model inference locally. Everything in §2 is cloud-side; the device only orchestrates, renders the Control UI and talks to channels. Heavy agentic batches stay on GitHub-hosted runners per `docs/OFFLOAD-PLAYBOOK.md`.

---

## 2. Model providers with free tiers (the engine room)

**Recommended architecture — three-layer rotation.** Configure OpenClaw with **one primary fast model, one fallback, and one long-context model**, all free, all OpenAI-compatible so they are drop-in provider entries:

| Layer | Role | First choice (free) | Fallback (free) |
|---|---|---|---|
| Primary agent brain | tool-calling, coding, channel replies | **Cerebras free tier** (fastest tokens/s) or **Groq** | OpenRouter `:free` catalog |
| Heavy reasoning / long docs | large-context analysis | **Gemini free tier** (largest free context + grounding) | Cloudflare Workers AI Llama 3.3 70B / GPT-OSS |
| Utility (classify/route/summarize) | cheap high-volume calls | Cloudflare Workers AI small Llama | GitHub Models small models |

### 2.1 Provider-by-provider free tiers (verified Dec 2026)

| Provider | What is free (verified limits) | Endpoint style | Sources / notes |
|---|---|---|---|
| **Cerebras Inference** | **1,000,000 tokens/day**, no credit card; roughly single-digit RPM cap and ~30 K tokens/min; wafer-scale speed (thousands of tokens/s — the fastest free tier available); Llama 4 Scout / Qwen class models; ~64 K context | OpenAI-compatible | cloud.cerebras.ai; itsfree.ai provider page; getaiperks 2026 guide |
| **Groq** | Free tier on every model, org-level bucket; main chat models ≈ **30 req/min, 1,000 req/day**; also free **Whisper STT** (§4.1); blazing low latency | OpenAI-compatible | console.groq.com/docs/rate-limits (official) |
| **Google AI Studio / Gemini API** | Standing free tier, **per-model** limits (e.g. Flash-class entries listed at 5–200 req/min and 20–10,000 req/day depending on model and current rotation; **Grounding with Google Search 1,500 req/day** free; embedding entries ~100 req/min / 1,000 req/day). Largest free context windows in the market. **Caveat:** free-tier prompts may be used by Google to improve products — do not route private repos through it (data-usage terms). | OpenAI-compatible + Google SDKs | aistudio.google.com/docs/rate-limits (official) |
| **OpenRouter** | `:free` model IDs: **20 req/min, 50 req/day**; **1,000 req/day** once lifetime top-ups reach $10 (one-time, then forever); one key → hundreds of free models incl. DeepSeek/Glama/Qwen families; `openrouter/free` auto-router | OpenAI-compatible | openrouter.ai/pricing + /collections/free-models (official) |
| **Cloudflare Workers AI** | **10,000 Neurons/day free**, resets 00:00 UTC, no card; ~80 models incl. Llama 3.3 70B, GPT-OSS 120B, Qwen, **plus embeddings, Whisper STT/Aura TTS, image models** (§3/§4); per-model neuron pricing published | REST + Workers binding; OpenAI-compatible shim | developers.cloudflare.com/workers-ai/platform/pricing (official, updated 2026-12-23) |
| **GitHub Models** | Free inference within per-model rate limits (small models: e.g. 8 K in / 4 K out tokens per request caps), no card, keys from your existing GitHub account — zero new signups | OpenAI-compatible catalog endpoint | docs.github.com rate limits; github.com/community discussions #149698 |
| **Mistral La Plateforme** | Free experiment tier (default "Free mode" for prototyping), global ~**1 req/s** per key; published org limits visible in console | OpenAI-compatible | docs.mistral.ai/admin/billing-usage/usage-limits (official) |
| **NVIDIA NIM / build.nvidia.com** | **1,000 free inference credits** at signup, no card; ~40 req/min free tier; huge open-model catalog (Llama, Nemotron, DeepSeek, Qwen) | OpenAI-compatible | NVIDIA developer forums (2026 credit threads) |
| **Hugging Face Inference Providers** | Free accounts: small monthly inference credit (historically $0.10/mo; **removed for new free accounts in late 2026** — treat as trial-only); PRO ($9/mo) includes $2 credits/mo + 8× ZeroGPU — **not** a mandatory spend | OpenAI-compatible router over thousands of models | huggingface.co/docs/inference-providers/pricing (official); klymentiev 2026 analysis |
| **OpenCode Zen / Console** | Rotating **free model IDs** included with pay-as-you-go gateway (e.g. `DeepSeek V4.1 Flash Free`, `MiMo-V2.6 Free`, `Nemotron 3 Ultra Free`); OpenAI/Anthropic-compatible endpoints | OpenAI-compatible | opencode.ai/zen (official; snapshot Nov 2026) |
| **Together AI / Fireworks class** | Occasional rotating free model endpoints — treat as opportunistic, not plan-of-record | varies | see the community tracker below |

**Community tracker of record:** `github.com/cheahjs/free-llm-api-resources` (24 k+ stars) — the continuously updated index of permanent-free vs trial-credit providers. Re-check it when any table above rotates.

### 2.2 Guaranteed-full-functionality routing policy

1. **Never hard-depend on one provider.** OpenClaw's provider list supports multiple entries; configure Cerebras (speed) + Gemini (context) + OpenRouter (breadth) + Cloudflare (utility) simultaneously. Any single 429/balance issue fails over instead of degrading the gateway.
2. **Model-to-task mapping defaults:** channel chat → fast small model (Cerebras/Groq); repo analysis & long files → Gemini long-context or Cloudflare 70B; embeddings/memory (§3) → Gemini embedding or Cloudflare embedding models; classification → Cloudflare 1–3 B Llama.
3. **Cost ceiling: $0.** The only optional money in this whole brief is OpenRouter's one-time $10 top-up, which multiplies free daily capacity 50→1,000 requests — flag it as *optional*, not required.

---

## 3. Memory / embeddings / vector search (free)

| Capability | Free option | Verified limits (Dec 2026) | Integration |
|---|---|---|---|
| Embeddings | **Gemini embedding** free tier (~100 req/min / 1,000 req/day class), **Cloudflare Workers AI embeddings** (within 10 K Neurons/day), **Mistral embeddings** (free tier) | per §2 | OpenClaw memory/config providers |
| Vector store — device | **sqlite-vec** is already bundled in the core (`sqlite-vec-linux-arm64` prebuilt addon) | local, unlimited, zero cost | default; no cloud needed |
| Vector store — cloud (optional sync) | Cloudflare **Vectorize** (Workers free plan allocation), Upstash Vector free tier | check console at setup | only if cross-device memory is required |

The bundled sqlite-vec path means **memory works fully offline**; cloud embeddings only improve retrieval quality and are themselves free.

---

## 4. Voice: speech-to-text and text-to-speech (free)

OpenClaw's channels receive **voice notes** (WhatsApp/Telegram) and can answer with audio. Free paths:

| Direction | Service | Free allocation (verified Dec 2026) | Notes |
|---|---|---|---|
| **STT (voice-note → text)** | **Groq Whisper** (`whisper-large-v3`) | within Groq free tier (~30 req/min class; audio minutes generous) — fastest free STT available | OpenAI-compatible audio endpoint; primary recommendation |
| STT | **Cloudflare Workers AI Whisper/Aura** | within 10 K Neurons/day | secondary; same account as utility models |
| STT — on-device fallback | bundled **sherpa-onnx ASR** (ships with the PeakCut plugin ecosystem) | local, free | useful offline; not the primary path on 4 GB RAM |
| **TTS (text → voice reply)** | **edge-tts** (`rany2/edge-tts`, active in 2026) — Microsoft Edge read-aloud service | free, no key | **reverse-engineered endpoint — gray-zone ToS; quality is excellent (neural voices); flag as unofficial, use for personal non-commercial use** (engagement license is BY-NC anyway) |
| TTS — open-source | Kokoro, Chatterbox, F5-TTS, XTTS v2 | free, but need GPU-class compute → run on **GitHub Actions/cloud**, not the phone | for batch audio generation only |
| TTS — channel-native | Telegram/Discord render text fine; voice replies optional | — | default to text first |

---

## 5. Channel APIs — the free distribution layer (OpenClaw's superpower)

| Channel | Cost | Verified limits (Dec 2026) | ToS status |
|---|---|---|---|
| **Telegram Bot API** | 100% free | ~1 msg/s per chat, 20 msg/min per group, ~30 msg/s global outgoing; incoming updates free; respect `retry_after` on 429 | fully official |
| **Discord Bot API** | 100% free | ≤50 req/s global per bot; per-route buckets via `X-RateLimit-*` headers | fully official |
| **Slack API** | free plan | tiered per-method (Tier 1 ≈1/min → Tier 4 ≈100+/min); 2025 tightening for non-Marketplace apps: 1 req/min, 15 objects/request on some methods | fully official |
| **WhatsApp via Baileys** (bundled upstream default) | free | none published | **UNOFFICIAL — violates WhatsApp ToS; real ban risk on the linked number** (ban reports documented across 2026). Use a dedicated number, low-and-slow behavior, and treat the number as expendable |
| **WhatsApp Cloud API** (official alternative) | **1,000 free service messages per number per month** (since Oct 1, 2026; service messages free since Nov 2024); incoming messages always free; template messages paid per category | official Meta rate card | fully official — the compliant path once a channel matters |
| **Web Control UI** | local | unlimited | the phone itself is a channel |

**Policy:** start with Telegram + Discord (zero risk, zero cost); add WhatsApp-Baileys only with a spare number; migrate to WhatsApp Cloud API if the WhatsApp channel becomes production-critical.

---

## 6. Tool/API surface for the agent (free, wired through MCP)

Already bundled/native (zero setup): **GitHub MCP** (91 ARM64 tools), **Chrome DevTools MCP** (headless Chromium), **Craft Anything + Ghidra 12.1.4** (335 tools), ADB Bridge/Shizuku, CLI-Anything hub (103+ CLIs). Free cloud tools worth adding as MCP servers:

| Tool need | Free API (verified Dec 2026) | Limits |
|---|---|---|
| Web search | **Tavily** — 1,000 credits/month free, no card; **Firecrawl** — 1,000 credits/month free; **Exa** — $20 signup + $10/month free credits; **Serper** — 2,500 one-time free queries; **Brave Search API** — free plan **discontinued Feb 2026**, now $5 free credits/month (≈1,000 queries) | pick Tavily + Brave-credits combo for ~2,000 free searches/month |
| Page reader/fetch | Jina Reader (`r.jina.ai`) free tier; Firecrawl scrape within free credits | rate-limited but generous |
| GitHub data | GitHub REST/GraphQL with a PAT — **5,000 req/h** authenticated | already wired via GitHub MCP |
| Code search | GitHub code search + grep.app | free |
| Cloud execution | **GitHub Actions on this public repo — unlimited free minutes** (public repos); APEX offload playbook | the "unlimited free cloud computer" of this fleet |

---

## 7. Remote access to the phone gateway without any desktop (free)

The gateway binds loopback by default (correct security posture). When remote access is actually wanted — **no desktop, no pairing involved**:

| Option | Free allocation | How |
|---|---|---|
| **Tailscale** (Android app + `tailscale` ARM64 binary in userspace) | free plan: 3 users / 100 devices | phone joins the tailnet; reach `100.x.y.z:18789` from anywhere; WireGuard-grade privacy |
| **Cloudflare Tunnel** (`cloudflared` ARM64 in the Bionic userspace, `execve`-safe) | free, unlimited tunnels | public hostname → phone gateway with Cloudflare Access policies in front |
| **Tailscale Funnel** | free tier | public HTTPS endpoint for the gateway, still origin-hosted on the phone |

---

## 8. Redmi 15C operating policy (binding, per DEVICE-PROFILE.md / OFFLOAD-PLAYBOOK.md)

1. Models are **always cloud** (§2); no local GGUF on the 4 GB class.
2. Voice notes → Groq Whisper; long replies stay text-first (battery).
3. Keep the gateway + at most one other agent app resident; expect Android to kill backgrounded processes — the ForegroundService + WakeLock design already mitigates this; do not promise unattended overnight runs.
4. Heavy batch agentic work (multi-hour sessions, big repo scans, Ghidra/Blender) → GitHub Actions cloud tier; results sync back via git/OAuth bridges.
5. Storage: keep ≥6 GB free (gateway runtime + workspaces).

## 9. Setup playbook (sequential, ~30 minutes, $0)

1. **Install** the fixed APK: Release `unified-12` or later (Kilo-style launch defect does not affect OpenClaw, but always ship from the latest verified release; verify SHA-256 per `docs/RELEASES.md`).
2. **Model keys (10 min):** create free accounts → Cerebras, Google AI Studio, Groq, OpenRouter, Cloudflare, GitHub (PAT) → paste into Control UI → Settings → model providers (all OpenAI-compatible).
3. **Configure routing:** primary = Cerebras model; fallback = OpenRouter `:free`; long-context = Gemini; utility = Cloudflare small Llama.
4. **Channels (10 min):** Telegram via @BotFather token; Discord via developer-portal bot; WhatsApp via Baileys on a spare number (ToS risk accepted) or Cloud API for the compliant path.
5. **Tools (5 min):** enable GitHub MCP + Chrome DevTools MCP from the 1-Tap catalog; add Tavily key for web search.
6. **Verify (gate):** from Telegram, send a coding question + a web-search request; confirm both answer paths; check `/healthz`; confirm Keystore token persisted across app restart.

## 10. References (all opened during this audit, Dec 2026)

- console.groq.com/docs/rate-limits · aistudio.google.com/docs/rate-limits · openrouter.ai/pricing · openrouter.ai/collections/free-models
- developers.cloudflare.com/workers-ai/platform/pricing · docs.mistral.ai/admin/billing-usage/usage-limits · docs.github.com/rest/overview/rate-limits-for-the-rest-api
- inference-docs.cerebras.ai/support/rate-limits · huggingface.co/docs/inference-providers/pricing · opencode.ai/zen
- github.com/cheahjs/free-llm-api-resources (community tracker)
- brave.com/search/api · firecrawl.dev/blog/brave-search-api-alternatives · keirolabs.cloud free-search-API survey (Tavily/Firecrawl/Exa/Serper limits)
- developers.facebook.com WhatsApp Business pricing · help.twilio.com WhatsApp Oct-2026 pricing notice · leadnotifi.com / pipes.bot Baileys ban-risk analyses
- github.com/rany2/edge-tts · pypi.org/project/edge-tts
- tailscale.com/blog/android · developers.cloudflare.com (tunnel/funnel)

*Free tiers are provider-controlled and rotate; the numbers above are the verified snapshot of December 2026. The architecture (multi-provider rotation + OpenRouter breadth + bundled local vector memory + official channel APIs) remains valid even when individual limits change.*
