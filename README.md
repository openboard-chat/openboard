# 💬 信语 (OpenBoard) - 现代化的极简轻量级多端即时通信平台

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Python Version](https://img.shields.io/badge/python-3.8+-blue.svg)](https://www.python.org/downloads/)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.100+-00a67d.svg?logo=fastapi)](https://fastapi.tiangolo.com/)
[![Cloudflare](https://img.shields.io/badge/Cloudflare-Workers-F6821F.svg?logo=cloudflare&logoColor=white)](https://workers.cloudflare.com/)

**信语 (OpenBoard)** 是一个基于 **Cloudflare Workers**（Hono + D1 + R2 + Durable Object）、**WebSocket** 构建的现代化极简即时通信平台，同时保留一套可自托管的 **FastAPI + SQLite** 实现。

当前 **v10.4.1** 聚焦「断线后能自己恢复」：修掉 WebSocket 重连风暴与请求无超时导致的永久失联，补上文件上传进度条，并新增仅自己可见的好友备注。

🌍 **线上体验地址**：[https://liuyan.luojunqi.xyz](https://liuyan.luojunqi.xyz)

📦 **下载安装包**：[GitHub Releases](https://github.com/openboard-chat/openboard/releases) —— Android 客户端 / 管理端 / 鸿蒙 HAP / iOS ipa / Windows exe，每个版本附 SHA256 校验和。

> 🚀 **国内网络下载不动 GitHub？** 走第三方加速通道，把 Release 链接原样拼在代理域名后面即可：
>
> ```
> https://gh-proxy.com/https://github.com/openboard-chat/openboard/releases/download/v10.4.1/OpenBoard-Client-v10.4.1.apk
> ```
>
> 实测同一台机器：直连 ~14 KB/s（20 MB 包下不完），经代理 ~204 KB/s（约 100 秒），下载后 SHA256 与官方包逐字节一致。
> 该代理是对 [WJQSERVER-STUDIO/ghproxy](https://github.com/WJQSERVER-STUDIO/ghproxy) 的公共免费部署，**非本项目基础设施**，可能限速或随时失效；下载后请用 `SHA256SUMS.txt` 校验，不一致就别装。
> 安卓客户端的「检查更新」已内置同样的兜底逻辑：官方直连失败会自动切到加速通道，再失败才提示手动下载。

> ☁️ **两套后端并存**：`openboard-cf/` 是 Cloudflare Workers 原生实现（线上跑的就是这套）；
> `app/` 是等价的 FastAPI + SQLite 自托管实现，适合本地部署或不想依赖云服务的场景。
> **两者 API 完全兼容**，各端客户端无需改动即可分别对接。详见下方 [☁️ Cloudflare 版本](#-cloudflare-版本-workers) 与 [部署教程](#-部署与使用教程)。

---

## 🚀 V10.4.0 更新说明

1. **全端统一新图标**：蓝色气泡图标替换旧图标，覆盖 Web（`favicon.ico` / PWA / apple-touch-icon）、Android、HarmonyOS、Flutter 与 Windows。移动端补齐了 adaptive icon 各密度资源（此前 5 个密度目录放的是同一张 256×256，等于没做适配），前景层与背景层用径向拉伸生成，不产生"圆中圆"接缝。
2. **修复 7 个接口静默失效**：`/api/notifications`（系统公告）、`/api/users`、`/api/favorites/emojis`、`/api/favorites/messages`、`/api/conversation-settings`、`/api/messages/:id/reads`、`/api/user/login-history` 此前返回裸数组，前端按 `{status, data}` 解析，导致 `if` 判断永不成立——**不报错、不崩溃，只是界面空白**。系统公告"加载不出来"就是这个原因。
3. **首屏传输量 311 KB → 54 KB（-82.6%）**：Tailwind 预编译（397 KB → 28 KB）、Font Awesome 子集化（150 KB → 4 KB，-97.2%）、二维码与表情库改为按需加载（各自 366 KB / 540 KB 不再进首屏）。
4. **三处稳定性修复**：扫码登录"生成失败"、未登录状态下的 JS 崩溃、图片裂图。
5. **CF 优选工具排序改进**：不再只按 TCP 握手耗时排序，改为综合评分，剔除"握手 200ms 但整请求 2.2s"这类连上就丢包的假快节点。

### v10.x 版本线

| 版本 | 主题 |
|---|---|
| v10.1.0 | 密码自助找回：401/403 响应带 `admin_contact`，前端渲染成可点击联系方式 |
| v10.2.0 | 自助重置密码扩展到 Android / 鸿蒙 / iOS / Windows；首次产出五端完整安装包 |
| v10.3.0 | 删除网页管理后台，用户管理、内容审核、数据看板、站点级禁言全部搬进管理端 App |
| v10.3.1 | 修复时间显示早 8 小时（服务端存 UTC 但出参不带时区标记） |
| **v10.4.1** | 断网后可自恢复（重连风暴 + 超时 + 401）、上传进度条、好友备注（当前版本） |
| v10.4.0 | 新图标 + 公告修复 + 首屏流量降 82.6% |

## v9.0.0 更新说明

1. **全端版本号升级**：安卓、鸿蒙、iOS、后端统一升级至 V9.0.0；
2. **删除了 HMS 依赖**：彻底清理了华为推送服务依赖（因此部署时**不再需要**配置 `HMS_APP_ID` / `HMS_CLIENT_SECRET`）；
3. **新增安卓检查更新与镜像测速**：自动检测更新，支持后台并发测试 GitHub 镜像延迟并自动切换；
4. **内置跨平台离线小游戏**：无需网络即可体验；
5. **已全端重新编译打包交付**。

## v7.7.0 更新

- **历史消息分页**：默认只加载最近 50 条，上滑按游标加载更早消息，避免移动端长会话卡顿和 502。
- **弱网可靠发送**：消息带客户端幂等 ID，显示发送中、已发送或失败，并支持失败重试与断线补拉。
- **消息能力**：支持两分钟内编辑与撤回、转发、全文/类型/日期搜索、收藏和已读回执。
- **群聊身份标识**：群消息气泡显示“昵称（@用户名）”，自己和其他成员的消息都能明确辨认。
- **媒体性能**：上传图片生成缩略图，网页上传前自动压缩，列表懒加载缩略图并保留原图查看。
- **手机网页布局**：会话列表改为按需打开的侧边抽屉，聊天区不再被侧栏挤出屏幕。
- **跨设备会话设置**：置顶、免打扰与最近已读位置写入服务端，在登录设备间同步。
- **群管理**：新增群公告、成员可见、入群审核、邀请处理、管理员、禁言、移除成员和操作审计。
- **安全中心**：新增登录历史、新设备/地区提醒、已登录设备管理、退出全部设备、可选 TOTP 两步验证和已读回执隐私开关。
- **自动化验证**：增加高级功能集成测试，并更新 Android、HarmonyOS、iOS、macOS 与 Linux 构建发布配置。

## v7.6.0 更新

- **网页加载提速**：Tailwind CSS、Font Awesome、二维码和 Emoji 组件改为本地静态资源，避免第三方 CDN 阻塞登录页。
- **登录状态恢复**：网页端支持保持登录 30 天；启动时先校验服务端 Session，失效后自动清理本地状态。
- **登录设备管理**：可查看账号的网页端与移动端登录设备，并在验证账号密码后远程退出指定设备。
- **会话安全**：JWT 增加唯一会话标识与撤销列表，退出或远程下线后旧 Token 立即失效。
- **消息稳定性**：保留 WebSocket 心跳、自动重连、二维码长轮询和并行初始化，降低代理网络下的等待时间。
- **服务端优化**：SQLite WAL、忙等待和消息索引优化；限制单用户 WebSocket 数量，广播增加超时与失效连接清理。
- **媒体优化**：上传头像自动校验、缩放和压缩，减少数据库体积与历史消息接口压力。

---

## ☁️ Cloudflare 版本 (Workers)

`openboard-cf/` 是本项目的 Cloudflare 原生实现，适合不想维护服务器、希望全球边缘加速与按需付费的场景。

| 原项目 | Cloudflare 版 | 说明 |
|---|---|---|
| FastAPI (Python) | **Hono** on Workers | Python Workers 无法运行 FastAPI（pydantic-core 为 Rust 扩展） |
| SQLite `board.db` | **D1** | SQLite 方言，表结构原样迁移 |
| 内存 `ConnectionManager` | **Durable Object** | 原实现连接存于进程内存，边缘多节点下必然失效 |
| 本地 `uploads/` | **R2** | Workers 无法做服务端图片处理 |
| PyJWT | Web Crypto HMAC-SHA256 | JWT 结构不变，旧 Token 可直接平移 |
| werkzeug 密码哈希 | PBKDF2-SHA256 | 保持同格式，旧库 `pbkdf2:` 哈希可直接用 |
| bleach | 内置 HTML 清洗 | 等价于 `bleach.clean(text, tags=[], strip=True)` |
| Jinja2 模板 | Workers Assets 静态托管 | `index.html` 本就不含模板变量，零改动搬运 |

**部署形态**（单个 Worker，一次部署）：

```
┌────────────────────────────────────────────────────┐
│  WebSocket ──▶ ChatHub Durable Object（全局广播）   │
│  /api/*    ──▶ Hono 路由（D1 + R2 + KV）            │
│  其它路径   ──▶ Assets（index.html / admin.html）    │
└────────────────────────────────────────────────────┘
```

> ⚠️ **为什么不是 Pages**：Cloudflare 官方兼容性矩阵明确写着
> `Durable Objects: Only available on Workers`。
> 早期按 Pages Functions + 独立 DO Worker（`script_name` 跨引用）实现时，
> 普通 HTTP 请求正常，但 **WebSocket 升级一律 500（`error code 1101`）** ——
> 带 `webSocket` 属性的 101 响应无法穿过 Pages → DO 的服务绑定边界，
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

## ✨ 核心特性更新 (v6.0)

### 📱 1. 全新原生安卓客户端 (OpenBoardAndroid)
使用 **Kotlin + MVVM** 架构与 **Material Design** 全新打造的原生 Android 应用：
- **⚡ WebSocket 实时通讯**：极低延迟的文字、图片及文件双向实时收发，实时展示对方“正在输入中...”状态。
- **🔔 华为推送服务 (HMS Push) 系统级集成**：即使 App 在后台或被系统深度休眠，后端也会自动调度华为推送通道，确保消息实时提醒触达。（*注：v8.0.0 起已移除该依赖*）
- **📝 长按操作气泡菜单**：支持在聊天气泡上长按呼出菜单，轻松执行“引用回复”、“复制”、“删除”或“撤回”操作。
- **🔗 引用回复与平滑滚动定位**：点击消息中引用的历史消息内容，列表会自动平滑滚动并闪烁定位到被引用的原始消息位置。
- **🖼️ 高清图片预览与保存**：点击聊天中的图片即可打开高清大图预览层，支持一键保存到系统相册。
- **📇 好友名片推送**：完美兼容名片格式，支持在会话中一键分享好友名片，点击名片即可直接拉起好友资料交互。

### 💻 2. Windows 客户端升级 (C++ WebView2 Desktop Client)
基于 **C++ + Edge WebView2** 编译的极致轻量级 Windows 桌面端（体积仅约 **800KB**，后台内存占用极低）：
- **⚙️ 一键开机自启**：系统托盘右键菜单集成“开机自启”设置项，一键写入或清除 Windows 注册表，带勾选状态自动同步。
- **📥 精准隐藏与正常最小化**：
  * 点击 **最小化** 按钮：窗口正常最小化到 Windows 任务栏（不消失），方便随时切换。
  * 点击 **关闭 (X)** 按钮：窗口自动隐藏至系统右下角小托盘后台挂机，避免误关并维持后台消息监听。
- **🔔 系统级 Toast 消息通知**：当有新消息且客户端处于后台时，调用 Windows 原生 API 弹出系统消息通知横幅，点击通知可自动还原并置顶激活窗口。
- **✨ 任务栏与托盘双重闪烁**：当有未读消息时，任务栏图标与系统托盘图标同步闪烁，直至用户点击并激活窗口后自动恢复正常。

### 🌐 3. 网页端（Web）重磅交互升级
- **🪂 全局拖拽文件/图片上传**：实现全局拖拽感知机制，将文件拖入网页任意位置即可拉起磨砂遮罩覆盖层，松开鼠标即可一键完成上传并发送。
- **📇 名片分享与快速社交**：消息输入框工具栏新增名片图标，点击可快捷推送好友名片（基于 `[user_card:username:nickname]` 协议）。接收端点击“查看个人资料”可直接跳转并向目标用户发起聊天或申请。

### ⚙️ 4. 后端服务 (Backend) 安全与架构升级
- **🛡️ 多设备安全并发限制（“强制下线”机制）**：
  * 引入 `user_devices` 设备状态绑定表。
  * 支持在网页端查看并管理登录设备；Android 推送设备记录保留最近 10 台，超出后自动撤销最旧 Session。
- **🛡️ JWT 强加密通行证与 API 安全拦截**：免除频繁读库校验，大幅减轻数据库并发负载，对 `/admin` 等敏感管理接口实现后端直接校对 Cookie 拦截。
- **🗃️ SQLite 自动回收连接**：通过依赖注入级别的 `get_db()` 自动生成器，确保每个 HTTP/WebSocket 请求完毕后强制自动关闭链接，彻底治愈 SQLite 锁表 `database is locked` 报错。

---

## 📖 部署与使用教程

本项目提供两套部署方式，**按需二选一**：

- **方案 A｜Cloudflare Workers**（推荐）：免运维、全球边缘加速、按量付费
- **方案 B｜自托管 Python 服务器**：完全私有、依赖可控、支持服务端图片处理

### 方案 A：部署到 Cloudflare

最简单的方式是直接跑仓库里的一键脚本：

```bash
cd openboard-cf
npm install
npm run setup         # 创建 D1 / R2 / KV 并把 id 自动写回 wrangler.toml
npm run preflight     # 本地 38 项链路自检（不碰云端资源）
npm run deploy        # npx wrangler deploy，一次搞定
npx wrangler secret put JWT_SECRET   # 务必做，否则任何人都能伪造 token
```

下面是等价的手工分步说明。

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

静态资源、API 路由、Durable Object 全在同一个 Worker 里，
**不存在分步顺序问题**，也不需要单独部署 DO。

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

#### B-1 启动服务

服务端基于 Python 3.8+ 运行：

* **Windows 部署**：直接双击运行根目录下的 **`run.bat`**。
* **Linux / macOS 部署**：打开终端，执行以下指令：
  ```bash
  python3 -m pip install -r requirements.txt
  chmod +x run.sh
  ./run.sh
  ```
> **注**：`run.sh` 默认直接启动服务，以避免每次重启都重复检查和安装依赖。首次部署或更新依赖后请先执行安装命令。

生产环境建议设置以下变量：

```bash
export JWT_SECRET="替换为足够长的随机字符串"
```

未设置 `JWT_SECRET` 时，程序会在项目目录生成权限为 `0600` 的 `.openboard_jwt_secret`。该文件和 `board.db` 都不应提交到仓库。

> **注**：v8.0.0 起已彻底移除华为推送（HMS）依赖，无需再配置 `HMS_APP_ID` 与 `HMS_CLIENT_SECRET`。

### 安卓客户端编译 (Android)
1. 在 Android Studio 中导入 `OpenBoardAndroid` 目录。
2. 在 `app/src/main/java/com/openboard/nativeapp/data/api/RetrofitClient.kt` 中修改 `BASE_URL` 为您的服务端 IP/域名。
   * 方案 A 填 Worker 域名（如 `https://openboard.你的子域.workers.dev` 或绑定的自定义域）
   * 方案 B 填自托管服务器地址（如 `http://192.168.1.100:5000`）
3. 连接测试设备，编译运行即可。如需生成 release 签名安装包，可执行：
   ```bash
   ./gradlew assembleRelease
   ```

### C++ 桌面端编译 (Windows)
如果您需要重新编译桌面客户端，请确保系统已安装 GCC/MinGW 编译器，并运行以下编译指令：
```bash
# 编译命令（需指定 webview2 依赖及 version 库）
windres resource.rc -O coff -o resource.o
g++ main.cpp resource.o -o OpenBoard.exe -Iwebview2_sdk/build/native/include -luser32 -lshell32 -lgdi32 -lole32 -lshlwapi -lversion -mwindows -std=c++17
```

### 发版：一条命令上传全部安装包

每个版本的所有产物统一放在 `releases/<tag>/`，文件名必须带版本号，然后：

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
- 要覆盖同名附件加 `--replace`；`releases/<tag>/.releaseignore` 可以排除冗余压缩包

每次发版必须齐的清单：

| 端 | 文件 | 构建方式 |
|---|---|---|
| Android 客户端 | `OpenBoard-Client-vX.Y.Z.apk` | 本机 Gradle 或 CI（ubuntu，约 4 分钟） |
| Android 管理端 | `OpenBoard-Admin-vX.Y.Z.apk` | 同上 |
| HarmonyOS | `OpenBoard-vX.Y.Z-harmonyos-unsigned.hap` | 本机 `scripts/build_hap.sh`（约 25 秒） |
| iOS | `OpenBoard-iOS-vX.Y.Z-Unsigned.ipa` | 仅 macOS + Xcode，或 CI（见下方限制） |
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

## 📂 项目结构

```text
OpenBoard/
├── OpenBoardAndroid/    # 原生 Kotlin 安卓客户端项目目录
├── OpenBoardFlutter/    # Flutter 客户端
├── OpenBoardHarmony/    # HarmonyOS 客户端
├── app/                 # 后端核心业务包
│   ├── config.py        # 全局配置中心 (JWT密钥)
│   ├── database.py      # SQLite连接池用完自动回收器、数据种子化
│   ├── auth.py          # JWT加解密与当前登录态/管理员权限拦截
│   └── routes/          # 业务路由逻辑分区 (auth、messages、friends、groups、admin)
├── main.cpp             # 现代 C++ WebView2 桌面客户端源码
├── webview2_sdk/        # Windows C++ WebView2 所需依赖 SDK
├── board.db             # 本地轻量级 SQLite 数据库 (已加入 gitignore)
├── run.bat              # Windows 服务端一键自动部署脚本
├── run.sh               # macOS / Linux 服务端一键自动部署脚本
├── requirements.txt     # 依赖包清单
├── templates/           # 精美前台网页界面模板 (Jinja2)
│   ├── index.html       # 信语网页交互主页 (支持拖拽上传、名片展示)
│   └── admin.html       # 🛡️ 信语 ROOT 系统管理后台
└── openboard-cf/        # ☁️ Cloudflare Workers 版本
    ├── public/          # 静态前端（index.html / admin.html / game / static）
    ├── src/             # Worker 入口、Hono 路由、D1 封装、Web Crypto、Durable Object
    ├── scripts/         # setup / deploy / preflight / 安卓回归 / 生产端到端测试
    ├── schema.sql       # D1 表结构
    ├── migrations/      # 旧 SQLite 数据导出脚本
    └── wrangler.toml    # Worker 配置（单文件，含 assets / D1 / KV / R2 / DO）
```

---

## 📄 开源协议
本项目采用 [MIT License](https://opensource.org/licenses/MIT) 开源协议。欢迎提交 PR 或 Issue。
