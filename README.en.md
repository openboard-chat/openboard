<div align="center">

# OpenBoard

**A self-hosted instant messenger you actually own.**

Runs on Cloudflare's free tier with a single `wrangler deploy`, or fully locally with FastAPI + SQLite.<br>
Five native clients, two interchangeable backends, MIT licensed.

[![Live demo](https://img.shields.io/badge/live_demo-liuyan.luojunqi.xyz-2ea44f?style=flat-square)](https://liuyan.luojunqi.xyz)
[![Release](https://img.shields.io/github/v/release/openboard-chat/openboard?style=flat-square&color=3b82f6)](https://github.com/openboard-chat/openboard/releases)
[![Stars](https://img.shields.io/github/stars/openboard-chat/openboard?style=flat-square&color=eab308)](https://github.com/openboard-chat/openboard/stargazers)
[![License](https://img.shields.io/badge/license-MIT-blue?style=flat-square)](LICENSE)

<a href="https://liuyan.luojunqi.xyz"><img src="docs/assets/demo.gif" width="860" alt="OpenBoard desktop"></a>

<sub>Real screenshot · <a href="https://liuyan.luojunqi.xyz">try it without deploying anything</a> · <a href="README.md">简体中文</a></sub>

</div>

---

## Why another chat app

I wanted a chat for a small group of friends where the messages live in my own database.
Every option I tried forced a trade-off: pay for a VPS just to keep a WebSocket alive, or hand the data to someone else.

So the backend moved to Cloudflare Workers. Durable Objects replace the always-on process, D1 stores messages, R2 stores files.
The whole thing fits in the free tier for a few dozen daily users, and there's a plain FastAPI + SQLite implementation in the same repo with an identical API if you don't want to depend on Cloudflare at all.

| | **OpenBoard** | Self-host on a VPS | SaaS |
|---|---|---|---|
| Server cost | **$0** (Workers free tier) | $5–15 / month | per seat |
| Where data lives | your D1 / SQLite | your box | theirs |
| Time to deploy | one `npm run deploy` | Nginx, TLS, backups, upgrades | instant |
| Native HarmonyOS client | **yes** | basically none | no |
| Windows client size | ~**800 KB** | Electron, 100 MB+ | — |

It is not trying to be a Slack replacement. It's for three to thirty people who want their own room.

## What it does

Realtime text / images / files · quoting · edit & unsend within 2 min · forwarding · full-text and type search · favourites · read receipts (optional) · offline retry and backfill · cursor pagination for history · group announcements, join approval, roles, mute, audit log · login history and device management · optional TOTP · rate-limited auth · 54 KB first load (gzipped).

## Quick start

### Cloudflare Workers

```bash
git clone https://github.com/openboard-chat/openboard.git
cd openboard/openboard-cf
npm install
npm run setup      # creates D1 / R2 / KV and writes the ids back into wrangler.toml
npm run preflight  # 38 local link checks, touches nothing in the cloud
npm run deploy     # static assets + API + Durable Object, one Worker, one deploy
npx wrangler secret put JWT_SECRET
```

### Local, no cloud at all

```bash
pip install -r requirements.txt
./run.sh
```

Both backends expose the same API — point a client's `BASE_URL` at either one and it works.

## Clients

| Platform | Artifact | Notes |
|---|---|---|
| Android | `OpenBoard-Client-*.apk` | Kotlin + MVVM |
| Android admin | `OpenBoard-Admin-*.apk` | user management, moderation, dashboard |
| HarmonyOS | `*-harmonyos-unsigned.hap` | native ArkTS, **needs your own signing** |
| iOS | `*-Unsigned.ipa` | unsigned, self-sign required |
| Windows | `OpenBoard-Windows-*.zip` | C++ + WebView2, ~800 KB |
| Linux | `OpenBoard-Linux-*.tar.gz` | — |
| Web | — | just open your deployment URL |

All builds ship with `SHA256SUMS.txt` on the [Releases](https://github.com/openboard-chat/openboard/releases) page.

## How it works

```
┌────────────────────────────────────────────────────┐
│  WebSocket ──▶ ChatHub Durable Object (broadcast)  │
│  /api/*    ──▶ Hono routes (D1 + R2 + KV)          │
│  other     ──▶ Assets (index.html / admin.html)    │
└────────────────────────────────────────────────────┘
```

Two things worth knowing if you're evaluating the design:

**1. Durable Objects are the interesting part.** The original FastAPI version kept `ConnectionManager` in process memory — fine on one box, useless at the edge. DO gives a single-threaded, globally addressable object per room, which is exactly the shape a chat fan-out needs.

**2. It must be a Worker, not Pages.** Cloudflare's own compatibility matrix says `Durable Objects: Only available on Workers`. An early Pages Functions + separate DO Worker setup (`script_name` cross-reference) worked for plain HTTP but every WebSocket upgrade returned 500 (`error code 1101`) — a 101 response carrying `webSocket` cannot cross the Pages → DO service binding boundary, and the failure happens below the runtime, so `try/catch` never sees it. As a single Worker, DO is a native binding and WebSockets pass straight through.

Known differences from the Python backend are documented in the [Chinese README](README.md) (the PBKDF2 iteration cap on the free plan is the one that bites).

## FAQ

**Is the free tier really enough?** Workers gives 100k requests/day, D1 5M row reads/day, R2 10 GB. For a small group that's plenty. DO is billed on active duration, not idle.

**Can I use it commercially?** Yes, MIT. It has no SSO, audit compliance or clustering — it's a small-group tool by design.

**Where's the roadmap?** In issues. Response time is usually same-day.

## Contributing

PRs and issues welcome — see [CONTRIBUTING.md](CONTRIBUTING.md). Usage questions go to [Discussions](https://github.com/openboard-chat/openboard/discussions).

## License

[MIT](LICENSE)
