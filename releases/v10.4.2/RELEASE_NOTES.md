# OpenBoard v10.4.2 —— macOS 客户端来了，顺手修掉 4 个真 bug

## 一句话
首次提供 **macOS 安装包**；同时修掉备注双重转义、Android 重连退避失效等四个问题。

---

## 一、macOS 客户端（新）

`OpenBoard-macOS-v10.4.2.zip`，解压得到 `OpenBoard.app`，拖进「应用程序」即可。

- 与 Windows 版共用同一份 `main.cpp`，后端是 Cocoa + WebKit
- 内含完整 `.icns` 图标、版本号写入 `Info.plist`
- 最低系统 macOS 10.13
- **未签名、未公证**：首次打开需要在「系统设置 → 隐私与安全性」里允许，
  或右键 → 打开。这是 Apple 对非开发者账号签名应用的默认行为，不是包坏了

---

## 二、修掉的 bug

### 1. 备注里的 `&` 会变成 `&amp;`（双重转义）

服务端 `cleanText()` 会做 `escapeHtml`，把 `Tom & Jerry` 存成 `Tom &amp; Jerry`；
前端显示时再转义一次，用户看到的就是 `Tom &amp; Jerry`。

**备注是纯文本字段，不该在入库时转义。** 现在只去控制字符、按码点截断到 64 字，
转义交给各端输出时做（网页 `escapeHtml` / Android `TextView` / ArkUI `Text`）。
顺带把截断改成按码点，避免把 emoji 从中间切开。

### 2. Android 的指数退避其实一直没生效

`connect()` 里调了 `disconnect()`，而后者会 `reconnectAttempt = 0`：

```
断线 → 计数+1 → 2 秒后重连 → connect() → disconnect() → 计数清零 → 又断线 → 还是 2 秒
```

设计的 2s→4s→8s→16s→30s 退避**从来没真正跑起来过**，弱网下就是每 2 秒敲一次服务器。
现在拆出 `closeSocket()` 只关连接、不动计数，退避恢复正常。

### 3. 文件传输助手也能长按设备注

它不是好友关系，服务端会返回 404「对方不是你的好友」。
现在长按直接不响应，不再给用户一个必然失败的弹窗。

### 4. 没设昵称的好友会挤到列表最前面

排序键是 `COALESCE(NULLIF(remark,''), nickname)`，昵称为 NULL 时整键为 NULL，
SQLite 里 NULL 在 ASC 中排最前。补上 `username` 兜底。

---

## 安装

| 平台 | 文件 | 说明 |
|---|---|---|
| **macOS** | `OpenBoard-macOS-v10.4.2.zip` | **新增**，解压拖入应用程序 |
| Android | `OpenBoard-Client-v10.4.2.apk` | 直接安装 |
| Android 管理端 | `OpenBoard-Admin-v10.4.2.apk` | 管理员功能 |
| HarmonyOS | `OpenBoard-v10.4.2-harmonyos-unsigned.hap` | 未签名，需自签 |
| Windows | `OpenBoard-Windows-v10.4.2.zip` | 解压运行 exe |
| Linux | `OpenBoard-Linux-v10.4.2.tar.gz` | 解压后执行 |

下载后请用随附的 `SHA256SUMS.txt` 校验：

```bash
sha256sum -c SHA256SUMS.txt
```

GitHub 直连慢的话，在链接前加代理：

```
https://gh-proxy.com/https://github.com/openboard-chat/openboard/releases/download/v10.4.2/OpenBoard-Client-v10.4.2.apk
```
