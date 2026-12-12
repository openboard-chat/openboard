# 参与贡献

感谢你愿意花时间。这个项目维护者只有一个人，所以下面这些约定能省很多来回。

## 先确认这是不是 PR 该解决的事

| 你想做的事 | 该去哪里 |
|---|---|
| 报 bug | [新建 issue](https://github.com/openboard-chat/openboard/issues/new/choose)，用 bug 模板 |
| 提功能建议 | issue，用功能模板。**先说场景再说方案** |
| 问「怎么部署」「能不能跑在 XX 上」 | [Discussions](https://github.com/openboard-chat/openboard/discussions) |
| 改代码 | 直接提 PR，大的改动建议先开 issue 对一下方向 |

## 本地跑起来

### Cloudflare 后端（线上用的这套）

```bash
cd openboard-cf
npm install
npx wrangler d1 execute openboard-db --local --file=./schema.sql
npm run dev
```

`npm run dev` 会同时起静态资源、API 和 Durable Object，和线上行为一致。
改完先跑 `npm run preflight`（38 项本地链路自检，不碰云端）。

### Python 后端

```bash
pip install -r requirements.txt
./run.sh          # 默认 http://127.0.0.1:5000
```

## 一条硬规则：两套后端的 API 必须保持兼容

`openboard-cf/` 和 `app/` 是同一套 API 的两个实现。**改接口时两边都要改**，否则客户端切后端就会崩。

具体表现：

- 加字段 → 两边都加，客户端要能容忍字段缺失
- 改响应结构 → 两套同时改，且 `/api/*` 的成功响应保持 `{status, data}` 形状（历史上因为返回裸数组，7 个接口静默失效过）
- 新增接口 → `openboard-cf/src/` 和 `app/routes/` 都要有

## 不要提交的东西

`board.db` · `uploads/` · `.openboard_jwt_secret` · `.dev.vars` · 任何 `wrangler.toml` 里的真实 id 与密钥 · 构建产物（`*.apk` / `*.hap` / `*.exe`，它们走 Releases）

跑一次 `git status` 再提交。密钥进了历史就要重写仓库，很麻烦。

## 客户端改动

| 端 | 目录 | 语言 |
|---|---|---|
| Web | `openboard-cf/public/index.html`、`templates/index.html` | 原生 JS，无构建 |
| Android | `OpenBoardAndroid/` | Kotlin + MVVM |
| HarmonyOS | `OpenBoardHarmony/` | ArkTS |
| Windows / Linux | `main.cpp` | C++17 + WebView2 |

改 UI 请在 PR 里附改动前后的截图 —— 这个项目没有设计稿，截图是唯一的评审依据。

## 提交信息

不用严格遵循 Conventional Commits，但请让人一眼看懂改了什么：

```
修复：切后台 30 秒后重连一直转圈
新增：好友备注（仅自己可见）
优化：首屏 Tailwind 改预编译，体积 397KB → 28KB
```

## PR 检查清单

- [ ] 本地能跑起来
- [ ] 没提交密钥和数据文件
- [ ] 改了接口 → 两套后端都改了
- [ ] 改了 UI → 附截图
- [ ] 说明怎么验证的（跑了什么、点了哪些路径）

## 关于响应时间

通常当天回。如果超过三天没动静，直接在 PR 里 @ 我，可能是漏看了。
