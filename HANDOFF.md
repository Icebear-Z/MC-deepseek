# sptest-AI 项目交接清单

> 接手人：chatgptsol6.2
> 维护者：YG（游戏 ID：MisakiOVO_）
> 最后更新：2026-12-07

---

## 0. 一句话说明

这是一个 **Minecraft 1.21.11 Fabric 客户端 mod**（`sptest`），在原版「后台小号」功能之上加了一套 **AI 双脑系统**：聊天脑（对话）+ 动作脑（执行），让小号能听懂主人说话、自己在服务器里挖矿/跟随/种地/PVP。

---

## 1. 环境与工具链（**必须一致，否则编译不过**）

| 项目 | 值 |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.141.7+1.21.11 |
| Yarn mappings | `1.21.11+build.6`（**仅用于查表**，代码里全用 intermediary） |
| Fabric Loom | 1.15.5 |
| Gradle | 9.2.0（loom 1.13/1.14 要求 ≥8.14，8.8 会失败） |
| JDK | 21（`G:\project\java\tmp_jdk21\jdk_extracted\jdk-21.0.11+10`） |

### ⚠️ 关键 hack：identity mappings

原版 sptest 是反编译出来的，代码里全是 `class_746`、`method_23317` 这种 **intermediary 名字**。
为了让它们能编译，项目里放了一份「名字映射到自己」的 tiny 映射：

```
abotsp\mappings\identity.tiny        （186,876 行）
abotsp\mappings\identity.jar         ← loom 要求必须是 jar
```

`build.gradle` 里：

```gradle
mappings files('mappings/identity.jar')
```

**注意**：MC 的 intermediary 类都在 `net.minecraft` 平坦包下（`net.minecraft.class_746`），**不是** `net.minecraft.client.network.*`。写新代码时要么加 `import net.minecraft.class_746;`，要么写全限定名。

查 intermediary 名的办法：

```powershell
$map='C:\Users\33860\.gradle\caches\fabric-loom\1.21.11\net.fabricmc.yarn.1_21_11.1.21.11+build.6-v2\mappings.tiny'
Select-String -Path $map -Pattern 'net/minecraft/client/network/ClientPlayerInteractionManager$'
```

---

## 2. 目录地图

```
G:\project\java\abotsp\                        ← 主项目
├─ src\main\java\com\example\sptest\client\
│   ├─ ai\                                     ← 【本次新增的 AI 模块】
│   │   ├─ AiAgent.java        69KB  大脑主逻辑（双脑调度/计划锁/动作执行）
│   │   ├─ AiPerception.java   23KB  感知（态势/背包/方块计数/主人坐标）
│   │   ├─ AiScanner.java       9KB  空间扫描（外挂级：方块统计/矿石坐标/八向地形/实体）
│   │   ├─ AiConfig.java       6.8KB 配置读写（UTF-8，务必别用 FileWriter）
│   │   ├─ AiHud.java           3KB  左上角 HUD 面板
│   │   ├─ AiChatHub.java      2.6KB 聊天总线（订阅主客户端聊天栏）
│   │   ├─ AiRouter.java       1.9KB 每小号一个 agent，掉线重连自动重建
│   │   └─ AiAction.java       1.2KB 动作数据结构
│   ├─ alt\                                    ← 原版小号体系（不要乱动）
│   │   ├─ AltSession.java                    ← 每个小号一个假客户端（登录/世界/发包）
│   │   ├─ AltBaritoneManager.java            ← 给小号单独跑 Baritone（挖矿/寻路）
│   │   ├─ AltManager.java / AltSettings.java / CombatHelper.java ...
│   ├─ command\ClientCommands.java             ← /sptest 全部命令
│   ├─ gui\ (AltScreen / AttackSettingsScreen / MainScreen ...)
│   └─ SptestClient.java                       ← mod 入口（HUD、命令、tick 注册）
├─ mappings\identity.jar                       ← 编译 hack，千万别删
├─ build\libs\sptest-1.1.0-abot1.jar           ← 构建产物
└─ build.log / install.log
```

游戏侧：

```
D:\我的世界\.minecraft\versions\MC1.21.11\
├─ mods\sptest-1.1.0-abot1.jar     ← 装了这个才生效
├─ config\sptest_ai.json           ← AI 配置
└─ logs\latest.log                 ← 所有 [AI-*] 日志
```

参考资料：

```
G:\project\java\research\sptest-orig-decompile\     ← 原版 AltBaritoneManager 反编译
G:\project\java\research\minecraft-numen-1.21.1\    ← Numen 架构参考（docs/agent-loop.md 必读）
C:\Users\33860\Downloads\sptest-1.1.0 (2).jar       ← 原版 jar
```

---

## 3. 架构：双脑 + 计划锁 + 反馈循环

```
主人说话（聊天栏）
   ↓ AiChatHub 订阅主客户端聊天栏（GAME + CHAT 两个事件，需按正文去重）
   ↓ 只有「主人 + 提到鲸鲸」才入 inbox
┌──────────────────────────────────────────────┐
│ 【聊天脑】model = deepseek-chat               │
│  输入：人设 + 最近 10 条对话 + 简版现场       │
│  输出：{"say":"回话","task":"具体任务"}       │
│  职责：说话 + 判断要不要行动 + 定期 review     │
└──────────────────────────────────────────────┘
   ↓ task
┌──────────────────────────────────────────────┐
│ 【动作脑】subModel = deepseek-reasoner        │
│  输入：task + 完整现场 + 【扫描】+ 精确 JSON   │
│  输出：{"actions":["goto 1 2 3","wait 20"...]}│
│  职责：只出动作，不说话                       │
└──────────────────────────────────────────────┘
   ↓ 计划锁：一口气执行完（每动作间隔 6 tick）
   ↓ 跑完 → reportBackToChat()：现场+背包+血/饿 反馈
   ↓ 聊天脑 review：继续 / 换目标 / 收工
```

### 状态机

```java
enum Phase { IDLE, WAIT_MODEL, ACTIONS }
enum Hold  { NONE, DEAD, OWNER_STOP, BLOCKED, FAILED }
```

- `Hold.DEAD`：小号没连上/不在 PLAYING
- `Hold.OWNER_STOP`：主人说了「停」
- 只有**主人说话**才打断正在执行的计划（`[AI-INTERRUPT]`）

### 关键循环参数（AiConfig）

| 字段 | 默认 | 作用 |
|---|---|---|
| `maxActionLoops` | 5 | 一次任务最多几批动作（每批反馈给聊天脑） |
| `reviewEveryLoops` | 2 | 每几批才 review 一次（省 token） |
| `minComplexSteps` | 40 | 复杂任务（种地/PVP/挖矿收集）最少步数 |
| `maxComplexSteps` | 60 | 上限 |
| `actionGapTicks` | 6 | 动作间隔（0.3 秒） |
| `attackCooldownTicks` | 10 | 攻击冷却（0.5 秒） |
| `maxTokens` | 4000 | 动作脑输出预算（reasoner 推理也吃这个） |
| `chatMaxTokens` | 200 | 聊天脑输出预算 |
| `followDistance` | 3.5 | 跟随保持距离 |
| `gotoDistance` | 1.6 | 到达判定 |

---

## 4. 动作词表（动作脑只能从这里选）

| 命令 | 说明 | 底层实现 |
|---|---|---|
| `goto x y z` | 走过去 | `walkTowards()` |
| `follow 玩家名` | 持续跟随 | `tickFollow()` |
| `mine 方块ID 数量` | 挖矿 | **AltBaritoneManager** → Baritone `mine <block>`，本地数到量就 stop |
| `place x y z 面` | 放方块 | `interactionManager.interactBlock` |
| `attack 实体id` | 打实体（先走近） | `CombatHelper` |
| `npc [实体id]` | 右键 NPC | INTERACT + INTERACT_AT 双发 |
| `look yaw pitch` / `wait ticks` / `use` | 转向/等待/右键 | — |
| `eat` | 长按右键吃东西 | 每 tick `useItem`，最多 80 tick |
| `drop 物品 数量` | 丢背包物品 | 切格 + `dropSelectedItem` |
| `drophand 1\|64` | 丢手上 | `player.method_7290` |
| `select 0-8` | 切快捷栏 | `setSelectedSlot` + `UpdateSelectedSlotC2SPacket` |
| `move 物品 0-8` | 背包→快捷栏 | 两次 `clickSlot` |
| `plant 物品 数量` | 种地 | 选中种子 → 脚前方块上方 `interactBlock` |
| `sneak on\|off` / `stand` | 蹲/站 | `setAiSneak` + `PlayerInputC2SPacket` |
| `tpa [玩家]` / `rtp` / `command /xxx` | 传送/命令 | 命令通道 `method_45730` |
| `chat 一句话` / `stop` | 说话/停 | — |

> 未识别的命令会打 `[AI-UNKNOWN] 未知命令: xxx`，并把原文回灌给动作脑。

---

## 5. 聊天与身份

- `ownerName` = `MisakiOVO_`（**唯一主人**，大小写不敏感匹配）
- `allowedPlayers` = 授权名单（`/sptest ai allow <名字>`），他们**不是主人**：
  - 50% 概率冷淡拒绝（`[AI-ALLOW] 拒绝`），按正文哈希固定结果
  - 接受时 task 里会标「（不是主人，来自 xxx）」
  - 回复里出现「主人」会被替换成「他」
- 陌生人说话：直接无视
- 说话模式：`/sptest ai msg`（私聊）/ `/sptest ai public`（公屏）

### 聊天去重（重要）

主客户端的 GAME 和 CHAT 两个事件会各投递一次，且箭头字符不同（`→` vs `»`）。
去重必须**按正文**：

```java
String core = line.replaceAll("[^\\p{IsHan}A-Za-z0-9]", "");
```

---

## 6. 构建 & 安装（**踩坑最多的地方**）

### 编译

```powershell
$env:JAVA_HOME='G:\project\java\tmp_jdk21\jdk_extracted\jdk-21.0.11+10'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd G:\project\java\abotsp
cmd /c ".\gradlew.bat build --no-daemon > build.log 2>&1"
```

### 安装（**游戏必须关闭**）

```powershell
# 关掉游戏后：
Copy-Item G:\project\java\abotsp\build\libs\sptest-1.1.0-abot1.jar `
          'D:\我的世界\.minecraft\versions\MC1.21.11\mods\sptest-1.1.0-abot1.jar' -Force
```

**不要**在游戏运行时覆盖 jar！JVM 正在读，替换后 class 加载会报：

```
ZipFile invalid LOC header (bad signature)
Failed to load class file for '...AttackSettingsScreen$1'
```

### 安装后必须验证

```powershell
(Get-FileHash build.jar).Hash -eq (Get-FileHash mods.jar).Hash      # 必须 True
# 并检查 zip 能打开、条目数正确（当前 106）
```

---

## 7. 日志速查表

| 标记 | 含义 |
|---|---|
| `[AI-INBOX] owner: ...` | 收到主人指令，入队 |
| `[AI-CALL] #N CHAT/ACTION model=...` | 调模型 |
| `[AI-TASK] ...` | 聊天脑给的任务 |
| `[AI-TASK-WEAK] ...` | 任务不够具体（没数字/太短） |
| `[AI-PLAN] steps=N [...]` | 动作脑给的计划 |
| `[AI-EXPAND] 计划只有 N 步` | 复杂任务步数不足，要求扩写 |
| `[AI-UNKNOWN] 未知命令: xxx` | 动作脑给了词表外的命令 |
| `[AI-ACT] start xxx` | 开始执行某动作 |
| `[AI-PLAN-DONE]` → `[AI-LOOP] round N` | 一批动作跑完，反馈循环 |
| `[AI-INTERRUPT]` | 主人插话，打断当前计划 |
| `[AI-BAR] mine xxx` | 转发给 Baritone |
| `[AI-SAY] private->MisakiOVO_: ...` | 实际发出的消息 |
| `[AI-DUP] drop duplicate` | 重复消息被丢弃 |
| `[AI-STALE] drop #N` | 过期响应被丢弃 |
| `[AI-RETRY] 模型返回空内容` | reasoner 把 token 花在推理上，自动重试 |

---

## 8. 已知坑（**接手必读**）

1. **源码编码**：所有源文件是 **UTF-8 无 BOM**。PowerShell 里 `Get-Content` 默认按 GBK 解码，看到的乱码是**显示问题**，不要用 `Set-Content` 写回（会真损坏）。
   - 读：`[System.IO.File]::ReadAllText($f,[System.Text.Encoding]::UTF8)`
   - 写：`[System.IO.File]::WriteAllText($f,$t,(New-Object System.Text.UTF8Encoding($false)))`

2. **字符串替换可能静默失败**：用 `$t.Replace(old,new)` 时若 `old` 不匹配，什么都不做也不报错。**改完必须验证**：
   ```powershell
   ([regex]::Matches($txt,'新加的字符串')).Count
   ```
   甚至要验证 class 里有没有：解压 jar 读 `AiAgent.class` 搜字符串。
   之前就因为这个，`[AI-EXPAND]` / `[AI-LOOP]` 一度“写了但没生效”。

3. **Baritone 的 `mine` 只接受方块名**，写 `mine stone 12` 会报
   `Error at argument #2: Expected ForBlockOptionalMeta`。
   正确做法：发 `mine stone`，本地监视 `block_counts` 到量后 `stop`。

4. **Baritone 干活期间 AI 必须完全放手**（`baritoneActive`），否则 AI 每 tick 写 `setAiInput` 会把 Baritone 的输入顶掉 → `Unable to find any path` → 黑名单。

5. **`deepseek-reasoner` 不支持 `temperature`**，传了会 400；而且 `max_tokens` 包含推理 token，给小了会返回**空内容**。

6. **`PlayerInventory.selectedSlot` 是 private**，用 `method_61496(int)`；`BlockPos.getZ` 是 `method_10260()`（不是 10262）。

7. **`sendChatMessage` 不会自动识别 `/`**，命令必须走 `sendChatCommand`（`method_45730`）。

8. **`#` 前缀会被主号的 Baritone 抢走**，所以给 AI 的原生指令用 `@mine` / `@drop` 这种。

9. **`AltSession` 掉线重连会换新实例**，`AiRouter` 必须检测 `agent.getSession() != session` 后重建，否则 AI 挂在死对象上。

10. **HUD 注册**用 `HudElementRegistry.addLast`（1.21.11），不是老的 `HudRenderCallback`。

---

## 9. 命令清单

### 游戏内 `/sptest ...`

```
/sptest ai on | off                 开关 AI
/sptest ai key <sk-xxx>             API key
/sptest ai url <baseUrl>            端点
/sptest ai model <name>             聊天脑模型
/sptest ai msg | private | public   说话模式（私聊/公屏）
/sptest ai allow <名字>             授权某人的指令
/sptest ai unallow <名字>
/sptest ai allowlist
/sptest ai status                   查看状态
/sptest ai stop                     全体停手
/sptest ai say <名字> <文本>        让小号说话
```

### 聊天栏原生指令（不走模型）

```
@mine <方块> [数量]      Baritone 挖矿
@stop                   停
@drophand all           丢手上整组
@drop <物品> <数量>      丢指定物品
@select <0-8>           切快捷栏
@move <物品> <0-8>       背包→快捷栏
```

---

## 10. 测试清单（改完代码照这个跑）

- [ ] 重启游戏 → `[Sptest-AI] HUD 面板已注册`
- [ ] `[Sptest-AI] 聊天监听已挂到主客户端聊天栏`
- [ ] 说「鲸鲸在吗」→ 只回一句，`[AI-DUP]` 出现一次（说明去重生效）
- [ ] 「鲸鲸 跟着我」→ `follow mode`，你走开它跟着（`pos=` 持续变化）
- [ ] 「鲸鲸 把胡萝卜丢给我」→ `[AI-PLAN] [drop(...)]` → `[Sptest-Alt] 丢手上物品`
- [ ] 「鲸鲸 种 5 个糖」→ `[AI-PLAN] [plant(...)]` → `[Sptest-Alt] 种下`
- [ ] 「鲸鲸 挖 5 个石头」→ `[AI-BAR] mine stone` → 到量自动 stop
- [ ] 让授权者说话 → 只有一次反应（拒绝或接受，不重复）
- [ ] `/sptest ai status` 显示各小号 phase/hold

---

## 11. 待办 / 可改进

1. **动作质量**：聊天脑仍会给出模糊任务（`[AI-TASK-WEAK]`），可加“二次追问”机制强制补全坐标/物品/数量。
2. **Lua 脚本层**：Numen 用 Lua 让模型一次写几十步程序（条件/循环），比 JSON 动作数组更像人。参考 `research\minecraft-numen-1.21.1\docs\adr\control\0006-lua.md`。
3. **记忆**：目前只有 10 条对话历史；可加“长期记忆”（主人偏好、常做的事）。
4. **多小号协同**：`AiRouter` 支持多号，但没有号间协作（一个挖矿一个送东西）。
5. **PVP**：`attack` 只是走过去打；缺走位、闪避、喝药、换装备。
6. **`move`（背包→快捷栏）在部分服务器被拒**：需要按服务器 `clickSlot` 支持情况降级成“让主人手动放”。
7. `[AI-EXPAND]` 依赖关键词（种/挖/打/收集…），可改成“任务描述长度+动词”判断。

---

## 12. 快速上手三步

1. 读 `AiAgent.java` 的 `tick()` → 看懂状态机
2. 读 `buildChatBody()` / `buildActionBody()` → 看懂两个脑的提示词
3. 读 `parseCommand()` → 看懂动作词表

然后跑一遍第 10 节的测试清单，就能确认环境可用。
