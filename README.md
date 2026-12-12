<div align="center">

# 信语 · OpenBoard

**自己部署、自己掌控的即时通信系统。**

一条命令跑在 Cloudflare 免费额度上，也可以完全本地自托管。<br>
五个原生客户端，两套可互换后端，MIT 协议。

[![在线体验](https://img.shields.io/badge/在线体验-liuyan.luojunqi.xyz-2ea44f?style=flat-square)](https://liuyan.luojunqi.xyz)
[![Release](https://img.shields.io/github/v/release/openboard-chat/openboard?style=flat-square&color=3b82f6)](https://github.com/openboard-chat/openboard/releases)
[![Stars](https://img.shields.io/github/stars/openboard-chat/openboard?style=flat-square&color=eab308)](https://github.com/openboard-chat/openboard/stargazers)
[![License](https://img.shields.io/badge/license-MIT-blue?style=flat-square)](LICENSE)

<a href="https://liuyan.luojunqi.xyz"><img src="docs/assets/demo.gif" width="860" alt="信语 OpenBoard 桌面端"></a>

<sub>真实界面截图 · <a href="https://liuyan.luojunqi.xyz">点这里直接进站体验，不用部署</a></sub>

</div>

---

> 如果你想要一个**数据在自己手里、又不想为它养一台服务器**的聊天工具，这个项目就是为此写的。
> 觉得有用的话给个 **Star** ⭐，那是我继续维护的主要动力。

## 为什么又一个 IM

市面上的选择无非三类，各有各的代价：

| | **信语 OpenBoard** | 部署到 VPS（Rocket.Chat 等） | 纯 SaaS（微信/飞书） |
|---|---|---|---|
| 服务器成本 | **¥0**（Workers 免费额度） | ¥30–100 / 月起 | 按人头收费 |
| 数据在哪 | 自己的 D1 / SQLite，随时导出 | 自己的服务器 | 厂商 |
| 部署耗时 | 一条 `npm run deploy` | 配 Nginx、证书、备份、升级 | 注册即用 |
| 鸿蒙原生客户端 | **有** | 基本没有 | 无 |
| 客户端体积 | Windows 端约 **800 KB** | 打包 Electron，动辄 100 MB+ | — |
| 二次开发 | MIT，五个客户端源码全在 | 视协议而定 | 不可能 |

它不打算做 Slack 的替代品。它解决的是「三五个人的小群，想要一个自己的地方说话」这件事。

## 它长什么样

<div align="center">
<img src="docs/assets/demo-mobile.png" width="270" alt="移动端">
</div>

<div align="center"><sub>手机端与桌面端共用同一套 WebSocket 协议，消息实时互通</sub></div>

## 能做什么

**消息**
实时文字 / 图片 / 文件 · 引用回复 · 两分钟内编辑与撤回 · 转发 · 全文与按类型搜索 · 收藏 · 已读回执（可关）· 失败重试与断线补拉

**群聊**
群公告 · 成员可见性 · 入群审核 · 邀请处理 · 管理员与禁言 · 移除成员 · 操作审计 · 群内显示「昵称（@用户名）」

**安全**
JWT + 会话撤销 · 登录历史与新设备提醒 · 已登录设备管理 · 退出全部设备 · 可选 TOTP 两步验证 · 登录失败限流（15 分钟 5 次）

**体验**
首屏传输 54 KB（gzip 后）· 弱网幂等发送 · 历史消息游标分页（默认 50 条）· 上传前压缩 + 缩略图懒加载 · 手机端侧边抽屉 · 全局拖拽上传 · 跨设备同步置顶/免打扰

**客户端特性**
Windows 端托盘常驻、开机自启、系统通知、任务栏闪烁；Android 端长按气泡菜单、图片预览保存、好友名片；五端共用一套 API

## 5 分钟跑起来

### 方式一：Cloudflare Workers（推荐，零服务器成本）

```bash
git clone https://github.com/openboard-chat/openboard.git
cd openboard/openboard-cf
npm install
npm run setup      # 自动创建 D1 / R2 / KV 并把 id 写回 wrangler.toml
npm run preflight  # 本地 38 项链路自检，不碰云端资源
npm run deploy     # 一次部署，静态资源 + API + Durable Object 全在一个 Worker 里
npx wrangler secret put JWT_SECRET   # 必做，否则任何人都能伪造 token
```

<details>
<summary>没有 Cloudflare 账号 / 想先看看效果？</summary>

直接打开 <https://liuyan.luojunqi.xyz>，注册即用。线上跑的就是 `openboard-cf/`，同一份代码。

</details>

### 方式二：本地自托管（Python，不需要任何云服务）

```bash
pip install -r requirements.txt
./run.sh          # Windows 双击 run.bat
```

默认 <http://127.0.0.1:5000>。生产环境记得设置 `JWT_SECRET`。

两种后端的 **API 完全兼容**，客户端改一个 `BASE_URL` 就能切换，详见下方「架构」一节。

## 客户端下载

| 端 | 文件 | 说明 |
|---|---|---|
| Android | `OpenBoard-Client-vX.Y.Z.apk` | 原生 Kotlin + MVVM |
| Android 管理端 | `OpenBoard-Admin-vX.Y.Z.apk` | 用户、审核、数据看板、站点禁言 |
| HarmonyOS | `...-harmonyos-unsigned.hap` | ArkTS 原生，**需自行签名安装** |
| iOS | `OpenBoard-iOS-vX.Y.Z-Unsigned.ipa` | 未签名，需自签工具 |
| Windows | `OpenBoard-Windows-vX.Y.Z.zip` | C++ + WebView2，约 800 KB |
| Linux | `OpenBoard-Linux-vX.Y.Z.tar.gz` | — |
| Web | — | 打开服务端地址即用，无需安装 |

全部产物在 [Releases](https://github.com/openboard-chat/openboard/releases)，每版附 `SHA256SUMS.txt`。

> 🚀 **国内下载慢？** 把 Release 链接原样拼在 `https://gh-proxy.com/` 后面即可。
> 实测直连约 14 KB/s、经代理约 204 KB/s，下载后请用 `SHA256SUMS.txt` 校验。
> 该代理是 [WJQSERVER-STUDIO/ghproxy](https://github.com/WJQSERVER-STUDIO/ghproxy) 的公共免费部署，**非本项目基础设施**，可能限速或失效。
> 安卓客户端的「检查更新」已内置同样的兜底逻辑：直连失败自动切加速通道。

---

## 架构：两套后端，一套 API

```
┌────────────────────────────────────────────────────┐
│  WebSocket ──▶ ChatHub Durable Object（全局广播）   │
│  /api/*    ──▶ Hono 路由（D1 + R2 + KV）            │
│  其它路径   ──▶ Assets（index.html / admin.html）    │
└────────────────────────────────────────────────────┘
```

| 原项目（FastAPI） | Cloudflare 版 | 为什么必须换 |
|---|---|---|
| FastAPI (Python) | **Hono** on Workers | Python Workers 无法运行 FastAPI（pydantic-core 为 Rust 扩展） |
| SQLite `board.db` | **D1** | SQLite 方言，表结构原样迁移 |
| 内存 `ConnectionManager` | **Durable Object** | 原实现连接存于进程内存，边缘多节点下必然失效 |
| 本地 `uploads/` | **R2** | Workers 无法做服务端图片处理 |
| PyJWT | Web Crypto HMAC-SHA256 | JWT 结构不变，旧 Token 可直接平移 |
| werkzeug 密码哈希 | PBKDF2-SHA256 | 保持同格式，旧库 `pbkdf2:` 哈希可直接用 |
| bleach | 内置 HTML 清洗 | 等价于 `bleach.clean(text, tags=[], strip=True)` |
| Jinja2 模板 | Workers Assets 静态托管 | `index.html` 本就不含模板变量，零改动搬运 |

> ⚠️ **为什么不是 Pages**：Cloudflare 官方兼容性矩阵明确写着 `Durable Objects: Only available on Workers`。
> 早期按 Pages Functions + 独立 DO Worker（`script_name` 跨引用）实现时，普通 HTTP 请求正常，
> 但 **WebSocket 升级一律 500（`error code 1101`）** —— 带 `webSocket` 属性的 101 响应无法穿过 Pages → DO 的服务绑定边界，
> 且异常发生在运行时层，连 `try/catch` 都拦不住。
> 改为单 Worker 后 DO 成为同脚本原生绑定，WebSocket 直通，且只需一次部署。
> 静态资源请求在此形态下与 Pages 一样**不额外计费**。

**已知差异**：

1. 密码哈希用 PBKDF2-SHA256，默认 **10000 次迭代**。Workers **免费套餐**单请求 CPU 上限 10ms，`210000` 次必然超限，表现为登录/注册一律 500。升级到付费套餐后可通过 `PASSWORD_ITERATIONS` 环境变量调回 `210000`；哈希自带迭代次数，调整不会让已有密码失效（登录时会自动重算升级）。
2. 服务端不再生成图片缩略图（原版用 Pillow），改由前端上传前压缩；如需服务端处理可接入 Cloudflare Images。
3. 登录限流优先走 **KV**，KV 未绑定时降级为查 `login_history` 表（15 分钟内失败 5 次锁定 15 分钟），不再依赖进程内存。
4. `/api/check_update` 直接返回服务端版本号，不再读取 GitHub Release。
5. 静态资源缓存响应头由 Cloudflare 静态资源层统一写入，Worker 代码无法覆盖（实测），一律 `max-age=0, must-revalidate` + ETag 校验。

**验证状态**：本地 60 项自检（38 链路 + 22 安卓兼容）与生产环境 10 项端到端测试全部通过。

---

## 部署详解

### 方案 A：Cloudflare（手工分步）

#### A-1 准备

```bash
cd openboard-cf
npm install
export CLOUDFLARE_API_TOKEN=你的token   # 或交互式执行 npx wrangler login
```

Token 需要的权限：`Workers Scripts:Edit` + `D1:Edit` + `Workers R2 Storage:Edit` + `Workers KV Storage:Edit`。

#### A-2 创建 D1 / R2 / KV

```bash
npx wrangler d1 create openboard-db            # 把返回的 database_id 填进 wrangler.toml
npx wrangler r2 bucket create openboard-uploads
npx wrangler kv namespace create openboard-kv  # 把返回的 id 填进 [[kv_namespaces]]
npx wrangler d1 execute openboard-db --remote --file=./schema.sql
```

> ⚠️ **KV 不能省**。缺了它登录限流整体失效，账号可被无限次暴力破解。

#### A-3 部署（单次完成）

```bash
npx wrangler deploy
```

静态资源、API 路由、Durable Object 全在同一个 Worker 里，**不存在分步顺序问题**，也不需要单独部署 DO。

#### A-4 设置密钥

```bash
npx wrangler secret put JWT_SECRET   # 建议：openssl rand -base64 48
```

写入后无需重新部署，下次请求即生效。

> ⚠️ 不能在 `wrangler.toml` 的 `[vars]` 里也声明同名变量，
> 否则会报 `Binding name 'JWT_SECRET' already in use [code: 10053]`。

#### A-5 设置管理员

```bash
npx wrangler d1 execute openboard-db \
  --command "UPDATE users SET role=1 WHERE username='你的账号'"
```

#### A-6 迁移旧数据（可选）

```bash
python3 migrations/export_from_sqlite.py /path/to/board.db
npx wrangler d1 execute openboard-db --file=./migrations/d1_import.sql
# 数据量大时分片：python3 migrations/export_from_sqlite.py board.db --chunk 500
```

> ⚠️ werkzeug 3.x 默认使用 scrypt 哈希，而 Workers 的 Web Crypto 不提供 scrypt。
> 迁移脚本会自动列出受影响账号，这些账号迁移后需由管理员重置密码（旧库若为 `pbkdf2:sha256:` 格式则可直接登录）。

#### A-7 本地调试

```bash
npx wrangler d1 execute openboard-db --local --file=./schema.sql
npm run dev            # 完整 Worker（assets + API + DO）
```

### 方案 B：自托管 Python 服务端

```bash
python3 -m pip install -r requirements.txt
chmod +x run.sh
./run.sh          # Windows 直接双击 run.bat
```

> **注**：`run.sh` 默认直接启动服务，以避免每次重启都重复检查和安装依赖。首次部署或更新依赖后请先执行安装命令。

生产环境建议设置：

```bash
export JWT_SECRET="替换为足够长的随机字符串"
```

未设置 `JWT_SECRET` 时，程序会在项目目录生成权限为 `0600` 的 `.openboard_jwt_secret`。该文件和 `board.db` 都不应提交到仓库。

> **注**：v8.0.0 起已彻底移除华为推送（HMS）依赖，无需再配置 `HMS_APP_ID` 与 `HMS_CLIENT_SECRET`。

### 客户端编译

<details>
<summary><b>Android</b></summary>

1. 在 Android Studio 中导入 `OpenBoardAndroid` 目录。
2. 在 `app/src/main/java/com/openboard/nativeapp/data/api/RetrofitClient.kt` 中修改 `BASE_URL`：
   * 方案 A 填 Worker 域名（如 `https://openboard.你的子域.workers.dev`）
   * 方案 B 填自托管服务器地址（如 `http://192.168.1.100:5000`）
3. 连接测试设备编译运行，或 `./gradlew assembleRelease` 生成签名包。

</details>

<details>
<summary><b>Windows 桌面端（C++ / MinGW）</b></summary>

```bash
windres resource.rc -O coff -o resource.o
g++ main.cpp resource.o -o OpenBoard.exe -Iwebview2_sdk/build/native/include \
  -luser32 -lshell32 -lgdi32 -lole32 -lshlwapi -lversion -mwindows -std=c++17
```

</details>

### 发版：一条命令上传全部安装包

每个版本的所有产物统一放在 `releases/<tag>/`，文件名必须带版本号：

```bash
export GH_TOKEN=...                                  # 或预置在 /root/.openboard_gh_token（600 权限）
bash scripts/publish_release.sh v10.4.0 --dry-run    # 先看清单，不写任何东西
bash scripts/publish_release.sh v10.4.0              # 发布 / 补齐缺口
```

脚本行为：

- 扫描 `releases/<tag>/` 下全部 `*.apk / *.hap / *.ipa / *.exe / *.zip`，没有 `SHA256SUMS.txt` 就自动生成并一起上传
- Release 不存在时自动创建，正文取该目录的 `RELEASE_NOTES.md`
- **幂等**：同名附件已存在就跳过，所以「补传漏掉的包」和「首次发布」是同一条命令
- 上传后逐个比对服务端文件大小，不一致直接报错退出，不会留下半个包
- 覆盖同名附件加 `--replace`；`releases/<tag>/.releaseignore` 可排除冗余压缩包

每次发版必须齐的清单：

| 端 | 文件 | 构建方式 |
|---|---|---|
| Android 客户端 | `OpenBoard-Client-vX.Y.Z.apk` | 本机 Gradle 或 CI（ubuntu，约 4 分钟） |
| Android 管理端 | `OpenBoard-Admin-vX.Y.Z.apk` | 同上 |
| HarmonyOS | `OpenBoard-vX.Y.Z-harmonyos-unsigned.hap` | 本机 `scripts/build_hap.sh`（约 25 秒） |
| iOS | `OpenBoard-iOS-vX.Y.Z-Unsigned.ipa` | 仅 macOS + Xcode，或 CI |
| Windows | `OpenBoard-Windows-vX.Y.Z.zip` | CI（windows-latest，约 1 分钟） |
| Linux | `OpenBoard-Linux-vX.Y.Z.tar.gz` | CI（ubuntu，约 1 分钟） |

缺哪一端就去补对应构建环境，**不要拿旧版本的包改个名字顶替** —— 版本号对不上会让用户装完以为没更新。

### 云端构建（GitHub Actions）

`.github/workflows/` 下六个工作流，push `v*` tag 或手动触发。实测结论（2026-12）：

| 工作流 | runner | 实测 |
|---|---|---|
| Android | `ubuntu-latest` | ✅ 4 分钟，APK 自动挂到 Release |
| Windows | `windows-latest` | ✅ 1 分钟，MSVC + WebView2 |
| Linux | `ubuntu-latest` | ✅ 1 分钟 |
| macOS | `macos-latest` | ⚠️ 受平台容量限制，常在排队 15 分钟后被取消 |
| iOS | `macos-latest` | ⚠️ 同上（15 分钟拿不到机器就 `cancelled`，无步骤日志） |
| HarmonyOS | `ubuntu-latest` | ❌ 工具链 2.0 GB，海外 runner 从华为云镜像只有 60 KB/s，已改为手动 |

两种「失败」要分清：**有失败步骤**才是脚本/代码的问题；**`cancelled` 且 `steps=[]`** 是没拿到 runner，改 workflow 没有意义（参考 [GitHub 社区讨论](https://github.com/orgs/community/discussions/212075)）。

CI 每个工作流只上传自己那个包，所以校验文件不会自动更新。补完包后跑一次：

```bash
bash scripts/refresh_sha256.sh v10.4.0
```

它会从 Release 拉全部附件、按服务端大小校验、重算 SHA256 并替换 `SHA256SUMS.txt`。

> ⚠️ CI 构建的 APK 与本机构建**字节数相同但 SHA256 不同**（Gradle 签名时间戳），两个都正常，校验以 Release 上那份为准。

---

## 项目结构

```text
OpenBoard/
├── OpenBoardAndroid/    # 原生 Kotlin 安卓客户端
├── OpenBoardHarmony/    # HarmonyOS (ArkTS) 客户端
├── OpenBoardFlutter/    # Flutter 客户端
├── main.cpp             # Windows C++ WebView2 桌面端
├── webview2_sdk/        # WebView2 依赖 SDK
├── app/                 # 后端核心业务包
│   ├── config.py        # 全局配置中心 (JWT 密钥)
│   ├── database.py      # SQLite 连接池自动回收、数据种子化
│   ├── auth.py          # JWT 加解密、登录态与管理员拦截
│   └── routes/          # auth / messages / friends / groups / admin
├── templates/           # Jinja2 模板（index.html / admin.html）
├── run.bat / run.sh     # 一键启动脚本
├── requirements.txt
└── openboard-cf/        # ☁️ Cloudflare Workers 版本（线上跑的这套）
    ├── public/          # 静态前端（index.html / admin.html / game / static）
    ├── src/             # Worker 入口、Hono 路由、D1 封装、Web Crypto、Durable Object
    ├── scripts/         # setup / deploy / preflight / 回归测试
    ├── schema.sql       # D1 表结构
    ├── migrations/      # 旧 SQLite 数据导出脚本
    └── wrangler.toml    # Worker 配置（assets / D1 / KV / R2 / DO）
```

## 常见问题

<details>
<summary><b>免费额度够几个人用？</b></summary>

Workers 免费套餐每日 10 万请求、D1 每日 500 万行读取、R2 有 10 GB 存储额度。
按小群的量级（几十人、每天几千条消息）完全跑得下。Durable Object 按活跃时长计费，空闲不计。

真的用超了也不会突然停机扣费，而是返回错误 —— 换成 $5 的付费套餐基本就够很大一群人了。

</details>

<details>
<summary><b>数据真的在我手里吗？</b></summary>

在。消息存在你自己的 D1（或自托管时的 `board.db`），文件在你自己的 R2（或本地 `uploads/`）。
随时可以用 `wrangler d1 export` 或直接拷 `board.db` 导出，不经过任何第三方。

</details>

<details>
<summary><b>能不能用在公司内部 / 商用？</b></summary>

MIT 协议，可以，包括闭源商用。唯一要求是保留版权声明。
不过它定位是轻量小群聊，没有做审计合规、SSO、集群这些企业级能力。

</details>

<details>
<summary><b>为什么版本号已经到 10.x？</b></summary>

早期按每次改动的功能量递增版本号，迭代很快。功能上它还在 1.0 之前 —— 还在收敛，接口可能变。
遇到问题直接提 issue，通常当天回。

</details>

## 参与贡献

欢迎 PR 和 issue。开始之前请先看 [CONTRIBUTING.md](CONTRIBUTING.md)，里面写了本地怎么跑起来、两套后端为什么要保持 API 兼容。

使用类问题请发 [Discussions](https://github.com/openboard-chat/openboard/discussions)，bug 走 [issue 模板](https://github.com/openboard-chat/openboard/issues/new/choose)。

## 开源协议

[MIT License](LICENSE) · 历史版本更新日志见 [CHANGELOG.md](CHANGELOG.md)
