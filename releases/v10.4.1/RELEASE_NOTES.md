# OpenBoard v10.4.1 —— 断了网，还能自己爬起来

## 一句话
修掉「断一次网就永久失联、必须退出登录重登」的老毛病，顺带补上上传进度条和好友备注。

---

## 一、断网一次就再也连不上

### 你看到的现象
地铁里信号断一下、切个 WiFi、锁屏半小时回来 —— 界面还停在聊天页，
消息发不出去，刷新没反应，**只有退出登录再登一次**才恢复。

### 根因：重连风暴
客户端的 WebSocket 有两个回调都在安排重连：

```
on('close')  → setTimeout(5s, reconnect)
on('error')  → setTimeout(5s, reconnect)
```

而重连函数进来第一件事是 `closeWebSocket()` —— 它自己又会触发一次 `close`，
于是每失败一轮就多出一个定时器。**定时器数量指数增长**，几轮下来把
socket 句柄和内存耗干，连带所有 HTTP 请求一起失败。这时候它已经不是
「连不上服务器」，而是**客户端自己把自己拖死了**，只能靠清空会话重置状态。

### 另一个坑：请求没有超时
HarmonyOS 的 `http` 默认 60 秒。弱网下一次握手挂在半空中，
表现就是转圈转到天荒地老 —— 你以为在加载，其实它在等一个永远不会来的响应。

### 怎么修的
- **单定时器状态机**：`wsConnecting` / `wsReconnectTimer` / `wsReconnectAttempt`，
  同一时刻只允许一个重连任务存在
- **指数退避**：2s → 4s → 8s → 16s → 封顶 30s，不再疯狂敲服务器
- **旧连接回调按对象身份丢弃**：切网时老 socket 迟到的 `close` 不会误伤新连接
- **主动关闭打标记**：用户主动断开（切房间、登出）不触发重连
- **10 秒看门狗**：握手卡死直接判死并进入退避，而不是干等 60 秒
- **关键请求补超时**：连接 8s / 读 15s，上传读 120s
- **401 自动回登录页**：`handleUnauthorized()` 统一处理，不用手动退出

---

## 二、上传文件有进度条了

以前点发送只看到「上传中」，大文件完全不知道是 1% 还是 99%。

- 用 `dataSendProgress` 事件取**真实已发包字节**，不是假动画
- 进度条显示在聊天页标题下方，带百分比和文件名
- **可以取消**：中途点叉会 destroy 请求，迟到的回调按请求 ID 丢弃，
  不会出现「取消了还弹成功」

---

## 三、好友备注（只有你自己看得见）

好友用户名太抽象，记不住是谁？现在可以自己起名字。

- 好友列表**长按** → 「✏️ 设置备注」
- 也可以点私聊页标题栏的笔形按钮
- 留空保存 = 清除，回落显示对方原昵称
- 列表按备注排序，私聊标题、气泡名字都会跟着变
- **群聊里仍显示真实昵称**，免得群里全是你的私人称呼

### 隐私边界（重要）
备注存在服务端独立表 `friend_remarks`，主键是 `(owner, friend)`：

```sql
LEFT JOIN friend_remarks r
  ON r.friend = u.username AND r.owner = 当前登录用户
```

`owner` 条件写死在 JOIN 里，所以**对方拉自己的好友列表时根本 join 不到你这条**。
你把他标成「好大儿」，他看到的一直是自己的昵称，也不知道你改过。

已验证：设置/清除、给自己设（400）、给非好友设（404）、A 设了 B 看不见，全部符合预期。

---

## 四、还有其他

- 网页版 / Windows 客户端补上备注入口（列表右键或标题栏按钮），之前只有鸿蒙端有
- 群组、大厅因接口返回 `{status,data}` 被直接当数组解析而静默消失的问题已修
- `/check_update` 增加 `mirror_url` 字段，直连 GitHub 龟速时自动走加速镜像

---

## 安装

| 平台 | 文件 | 说明 |
|---|---|---|
| Android | `OpenBoard-Client-v10.4.1.apk` | 直接安装，需允许未知来源 |
| Android 管理端 | `OpenBoard-Admin-v10.4.1.apk` | 管理员功能 |
| HarmonyOS | `OpenBoard-v10.4.1-harmonyos-unsigned.hap` | **未签名**，需自签或用 DevEco 安装 |
| Windows | `OpenBoard-Windows-v10.4.1.zip` | 解压运行 exe |
| Linux | `OpenBoard-Linux-v10.4.1.tar.gz` | 解压后执行 `./openboard` |

下载后请用随附的 `SHA256SUMS.txt` 校验：

```bash
sha256sum -c SHA256SUMS.txt
```

GitHub 直连慢的话，在链接前加代理：

```
https://gh-proxy.com/https://github.com/openboard-chat/openboard/releases/download/v10.4.1/OpenBoard-Client-v10.4.1.apk
```
