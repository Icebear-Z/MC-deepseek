# sptest-ai-alt

> 让 Minecraft 小号拥有一个会思考、会记事、会自己学技能的 AI 伙伴。

基于 Fabric 的 Minecraft **1.21.11** 客户端模组：在同一个客户端里托管多个「AI 小号」，
由大语言模型（DeepSeek）驱动，通过聊天指挥它们挖矿、战斗、搬运、跟随、护卫……

<p align="center">
  <img alt="Minecraft" src="https://img.shields.io/badge/Minecraft-1.21.11-4caf50?style=flat-square">
  <img alt="Fabric" src="https://img.shields.io/badge/Fabric-Loader%200.20.1-dbbf5e?style=flat-square">
  <img alt="Java" src="https://img.shields.io/badge/Java-21-orange?style=flat-square">
  <img alt="License" src="https://img.shields.io/badge/License-MIT-blue?style=flat-square">
</p>

---

## ✨ 它能做什么

| 能力 | 说明 |
|---|---|
| 💬 **聊天驱动** | 在公屏或私聊里直接跟小号说话，它会理解意图并自己决定调什么技能 |
| 🧠 **双脑架构** | 「对话脑」负责理解与回应，「行动脑」负责规划与执行，流式输出 + 推理模式 |
| ⛏️ **通用技能** | 走到坐标、挖矿（Baritone）、种地、攻击、击杀、跟随、探索、吃东西、丢物品…… |
| 📦 **容器 / 仓库** | 开箱子、存取物品、登记仓库（一个家点 + 周围所有箱子）、删除仓库、读取潜影盒内容 |
| 🔮 **物品识别** | 读取物品完整组件：附魔、自定义名、属性、NBT，支持手持物品检测 |
| 📚 **记忆系统** | 长期记忆、容器记忆、家点、仓库清单，重启后依然记得 |
| 📓 **日记** | 每完成一件事，用第一人称写一句拟人日记到 `config/sptest_diary/` |
| 🧬 **自学习技能** | 模型可以把动作序列写成自己的「宏技能」（`learn_skill`），下次直接调用（`run_macro`） |
| ⚔️ **PVP** | 自动追击、全程锁定目标头部、疾跑、按 12.5 tick 节奏挥剑，目标丢失会追最后位置 |
| 🛡️ **护卫模式** | 跟随主人 3 格内，10 格内出现生物立刻用 PVP 打法击杀，饥饿值最高优先级 |
| 🌐 **跨服保活** | BungeeCord 跨服不再断开小号；掉线后 5 秒自动重连，直到你关闭游戏 |
| 🔁 **掉线重连** | 自动重连并恢复 AI 会话，不丢上下文 |
| 🗣️ **说话模式** | 公屏 / 私聊两种模式随时切换，私聊模式下你打的字自动变成 `/msg` 发给小号 |
| 🎛️ **HUD 面板** | 左上角显示每个小号的当前目标、动作、待处理消息；可用指令开关 |

---

## 🚀 快速开始

### 环境要求

- Minecraft **1.21.11**（Fabric）
- Fabric Loader **0.20.1+**
- Java **21**
- 网络能访问 DeepSeek API（或兼容的 OpenAI 风格端点）

### 构建

```bash
./gradlew build
```

产物在 `build/libs/sptest-1.1.0-abot1.jar`，丢进 `.minecraft/mods/` 即可。

> 仓库自带 `mappings/identity.jar` 与 `mappings/identity.tiny`（约 8 MB），编译必需，请勿删除。

### 配置

首次启动后会生成 `config/sptest_ai.json`：

```json
{
  "enabled": true,
  "ownerName": "YourMinecraftName",
  "displayName": "鲸鲸",
  "speechMode": "private",
  "model": "deepseek-reasoner",
  "thinkingEnabled": true,
  "maxTokens": 8192,
  "allowedPlayers": [],
  "followDistance": 3.0,
  "gotoDistance": 1.6,
  "maxActionLoops": 5,
  "maxGoalActions": 48,
  "autonomousGoals": true,
  "hudVisible": true
}
```

| 字段 | 说明 |
|---|---|
| `ownerName` | **唯一主人**。其他玩家叫「主人」不会被承认 |
| `displayName` | 小号的名字/称呼，用于识别是否在叫它 |
| `speechMode` | `public` 公屏说话 / `private` 私聊说话 |
| `model` | 模型名，如 `deepseek-reasoner`、`deepseek-chat` |
| `thinkingEnabled` | 是否开启思考模式（对 chat 类模型会附加 `thinking` 参数） |
| `allowedPlayers` | 允许交互的白名单玩家（不会有主人权限） |
| `hudVisible` | 左上角 HUD 是否显示 |

---

## 🎮 指令一览

在游戏聊天栏输入：

| 指令 | 作用 |
|---|---|
| `/sptest ai public` | 公屏说话模式 |
| `/sptest ai private` / `/sptest ai msg` | 私聊说话模式（你的普通发言也会自动转成 `/msg` 发给小号） |
| `/sptest ai hud [on\|off]` | 开关 HUD 面板（不带参数为切换） |
| `/sptest ai reload` | 重新读取配置与技能文件，无需重启游戏 |
| `/sptest ai allowlist` | 查看白名单 |

> 具体的小号管理指令以客户端命令补全为准。

---

## 💬 怎么跟它说话

直接聊天就行，小号会自己理解并行动：

```
你：鲸鲸 帮我挖 32 个石头
鲸鲸：挖一点应该够啦。
      → [AI-SKILL] mine ...

你：鲸鲸 把仓库里除钻石外的东西都挪到新木桶
鲸鲸：好呀，我这就来～

你：鲸鲸 护卫我
鲸鲸：（进入护卫模式，10 格内出现生物就过去打）

你：鲸鲸 和我PVP
鲸鲸：（疾跑过来，锁定你，按节奏挥剑）

你：鲸鲸 学习一下：以后我说「回家」就输入 /home
鲸鲸：学会「回家」啦
```

---

## 🧩 自学习技能

模型可以通过 `learn_skill` 把自己的经验保存成技能，存在 `config/sptest_dynamic_skills.json`：

```json
{
  "回家": {
    "desc": "主人教的回家指令",
    "steps": [
      { "name": "command", "args": { "command": "/home" } }
    ]
  }
}
```

下次说「回家」，模型会调用 `run_macro` → 解释器按顺序执行每一步。

支持占位符：

| 占位符 | 含义 |
|---|---|
| `{{owner}}` | 主人名字 |
| `{{target}}` | 当前消息原文 |

```json
{ "name": "command", "args": { "command": "/tpa {{owner}}" } }
```

---

## 🏗️ 项目结构

```
src/main/java/com/example/sptest/client/
├── ai/                 AI 核心（约 30 个类）
│   ├── AiAgent.java        对话/行动主循环、指令与反馈
│   ├── AiSkills.java       技能状态机（goto/mine/pvp/guard/...）
│   ├── AiModel.java        请求构造（thinking / reasoner 适配）
│   ├── AiMemory.java       长期记忆、容器与仓库
│   ├── AiDynamicSkills.java 自学习技能（宏）
│   ├── AiItemContents.java 物品组件/潜影盒读取
│   ├── AiHud.java          左上角 HUD 面板
│   ├── AiDiary.java        拟人日记
│   └── ...
├── alt/                小号会话（AltSession、AltManager、AiRouter…）
├── alt/                小号连接、跨服重连、聊天抓取
├── command/            客户端命令（/sptest）
├── mixin/              Mixin（聊天发送拦截、HUD 等）
└── ...                 视图、交互、Baritone 桥接等
```

### 几个关键设计

- **唯一主人**：只有 `ownerName` 对应的玩家能下达指令；白名单玩家只能普通聊天。
- **动作队列延时**：技能之间保留 `delay = 12` tick 的节奏，不是死循环刷指令。
- **容器记忆**：每次打开箱子都会记录内容（物品 ID、数量、组件），并随仓库一起保存。
- **仓库 = 家 + 周围所有箱子**：`warehouse_scan` 以你脚下为家点，扫描 16×16×16 内所有 chest/barrel。
- **反馈闭环**：技能结果（`result`）、位置/背包变化（`lastChange`）、重复次数都会回传给模型，让它自己决定要不要继续。
- **跨服保活**：`AltManager` 不再因为主号换服/退服而断开小号；断线后线程自动重连。

---

## 💾 数据文件

都位于 `.minecraft/config/` 或对应版本目录下：

| 文件 | 内容 |
|---|---|
| `sptest_ai.json` | 配置 |
| `sptest_ai_memory.json` | 长期记忆、容器记忆、仓库 |
| `sptest_dynamic_skills.json` | 自学习技能（宏） |
| `sptest_lessons.json` | 家点、仓库（家 + 箱子列表） |
| `sptest_diary/<小号>-<日期>.md` | 拟人日记 |
| `sptest_ai_journal/` | 技术日志（哈希校验） |

---

## ⚠️ 已知限制 & 路线图

**已实现**：PVP、护卫、自学习技能、仓库（多箱子）、潜影盒/附魔读取、跨服保活、公屏/私聊切换、HUD 开关、日记。

**规划中**：

- [ ] PVP 自动喝药（回血药水）
- [ ] 骑头跟随（右键目标头部，被甩下来自动重跟）
- [ ] 飞行跟随（检测并使用飞行药水）
- [ ] 行为 DSL：让模型能写带条件/循环的「行为」而不只是动作清单

---

## ⚖️ 使用须知

- 本项目是一个 **AI 驱动的 Minecraft 客户端模组**，需要你自己准备模型 API。
- 在多人生存服务器上使用自动化行为 **可能违反服务器规则**，账号风险由使用者自行承担。
- 本项目不包含任何服务器端插件，也不修改服务端逻辑。

---

## 📄 License

[MIT](LICENSE)
