## 这个 PR 做了什么

<!-- 一句话说清。如果是修 bug，写「修复 #123：xxx」 -->

## 关联 issue

Closes #

## 改动的端

- [ ] Cloudflare Workers 后端（`openboard-cf/`）
- [ ] Python 后端（`app/`）
- [ ] Web 端
- [ ] Android
- [ ] HarmonyOS
- [ ] iOS / macOS
- [ ] Windows / Linux 桌面端
- [ ] 文档 / 脚本

## 怎么验证的

<!-- 跑了什么命令、点了哪些路径。贴一张截图更好 -->

## 自查

- [ ] 本地能跑起来（`npm run dev` 或 `./run.sh`）
- [ ] 没有提交密钥、`board.db`、`uploads/` 等不该进仓库的文件
- [ ] 涉及接口变更时，两套后端（CF / Python）保持 API 兼容
- [ ] 如果改了 UI，附了改动前后截图
