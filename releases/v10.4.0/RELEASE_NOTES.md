# OpenBoard v10.4.0 发布说明

> 主题：**换了张脸，修掉那个「公告永远不显示」的 bug，首屏流量砍掉八成**

发布日期：2026-12-02

---

## 一、这次最值得升级的三个理由

### 1. 系统公告终于能显示了

上一版有个很隐蔽的 bug：管理员发了公告，用户端永远是空的，一个都看不见。

根因不在数据库，也不在权限，而在**前后端对返回格式的约定不一致**。后端有几个接口直接返回了裸数组：

```json
[{ "id": 1, "content": "..." }]
```

前端却是按包装格式解析的：

```js
if (result.status !== 'success') return;   // result.status 是 undefined
```

`undefined !== 'success'` 永远成立，所以整段渲染逻辑被静默跳过——**不报错、不崩溃，只是什么都不显示**。这种 bug 最难查，因为没有异常日志。

这次把 7 个接口统一改回 `{status, data}` 包装：

| 接口 | 影响的功能 |
|---|---|
| `GET /api/notifications` | 系统公告（就是你看到的这个问题） |
| `GET /api/favorites/emojis` | 收藏的表情 |
| `GET /api/favorites/messages` | 收藏的消息 |
| `GET /api/conversation-settings` | 会话设置 |
| `GET /api/messages/:id/reads` | 消息已读状态 |
| `GET /api/users` | 用户列表 + 拉黑标记 |
| `GET /api/user/login-history` | 登录历史 |

另外给公告加载加了兜底：即使接口抖动，也不会再导致进不去大厅——之前它挂在 `Promise.all` 里，一个请求失败，整个初始化就断了。

### 2. 首屏流量降 82.6%

弱网下的体验是这次优化的重点。实测数据：

| 指标 | 优化前 | 优化后 | 变化 |
|---|---|---|---|
| 首屏传输量 | 311 KB | 54 KB | **-82.6%** |
| 解码量 | 858 KB | 169 KB | **-80.3%** |
| 请求数 | 13 | 9 | -4 |

具体做了四件事：

- **Tailwind 从 CDN 换成预编译** —— 397 KB → 28 KB，只保留实际用到的类
- **FontAwesome 子集化** —— 150 KB → 4 KB，只打包页面里出现的 30 个图标
- **扫码库按需加载** —— 366 KB，只有点「扫码登录」时才下载
- **表情选择器按需加载** —— 540 KB，只有点表情按钮时才下载

> 需要说清楚的一点：**首屏时间没有明显改善**（DOM 可交互 1459ms → 1885ms）。
> 瓶颈是 RTT，不是传输量。实测 DNS 272ms + TCP 210ms + TLS 218ms，光建连就 428ms；
> 一个 1KB 的文件也要 778ms。流量优化省的是流量费和解码时间，
> 想让首屏变快，得解决网络链路本身。

### 3. 全新图标

蓝色气泡。全端统一——Web、Android、鸿蒙、Windows 都换了。

移动端做了 adaptive icon 适配：画布 108dp，安全区 72dp，背景层用径向拉伸铺满（不是简单放大，那样会出现双气泡重影）。各密度都有独立尺寸，不再是「五个目录放同一张 256×256」。

---

## 二、其他修复

| 问题 | 说明 |
|---|---|
| 扫码登录永远显示「生成失败」 | 二维码生成逻辑的时序问题 |
| 未登录时 JS 崩溃 | 访客态下某个变量未定义，导致整页脚本挂掉 |
| 图片裂图 | 加载失败时补占位图，不再显示破图图标 |
| CF 优选工具排序不准 | 原按握手时间排序，会把「握手快但丢包严重」的 IP 排前面。改为综合评分，实测 10 个丢包节点全部落到排除段 |

---

## 三、新增工具

**Termux 一键部署**：手机上装 Cloudflare Workers 版本，一条命令搞定。

```bash
pkg update -y && pkg install -y python curl && \
curl -sL "https://cdn.jsdelivr.net/gh/openboard-chat/openboard@main/tools/cf-optimize/install.sh" -o install.sh && \
bash install.sh
```

**Cloudflare IP 优选工具**：自动测速并挑出最快的 CF 入口 IP，生成 hosts 或配置片段。

---

## 四、安装包

| 文件 | 说明 | 大小 |
|---|---|---|
| `OpenBoard-Client-v10.4.0.apk` | 用户端 | 19.7 MB |
| `OpenBoard-Admin-v10.4.0.apk` | 管理端 | 5.9 MB |

**系统要求**：Android 7.0（API 24）及以上。

**升级方式**：直接覆盖安装即可，聊天记录存在服务端，不会丢。如果提示签名冲突，先卸载旧版再装。

校验：

```bash
sha256sum -c SHA256SUMS.txt
```

---

## 五、开发者信息

- 仓库：[openboard-chat/openboard](https://github.com/openboard-chat/openboard)
- 本次改动：75 个文件，+4961 / -102 行
- 客户端 `versionCode 100400` / `versionName 10.4.0`
- 服务端 `CURRENT_VERSION = v10.4.0`

> ⚠️ **服务端需要单独部署**。APK 装了新版本，但 Worker 那边如果不 `npm run bundle` + `wrangler deploy`，
> `/api/check_update` 返回的还是旧版本号。两边的版本号这次已统一到 10.4.0。
