<div align="center">

# ✦ StarryAntiCheat

**基于 PacketEvents 的轻量级 Minecraft 多版本反作弊插件**

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.8%20--%201.21%2B-4CAF50?style=flat-square)](https://github.com/Happies123/StarryAntiCheat)
[![Java](https://img.shields.io/badge/Java-8%2B-E76F00?style=flat-square)](https://adoptium.net/)
[![Folia](https://img.shields.io/badge/Folia-Supported-2196F3?style=flat-square)](https://papermc.io/software/folia)
[![PacketEvents](https://img.shields.io/badge/Depend-PacketEvents-7E57C2?style=flat-square)](https://github.com/retrooper/packetevents)
[![Release](https://img.shields.io/github/v/release/Happies123/StarryAntiCheat?style=flat-square&label=Release)](https://github.com/Happies123/StarryAntiCheat/releases)

[特性](#-主要特性) · [兼容性](#-兼容性) · [安装与配置](#-安装与配置) · [检测列表](#-检测列表共-58-项) · [命令与权限](#-命令与权限) · [源码构建](#-从源码构建) · [常见问题](#-常见问题)

</div>

## ✦ 简介

**StarryAntiCheat (SAC)** 是一款基于 [PacketEvents](https://github.com/retrooper/packetevents) 的协议层 Minecraft 反作弊插件，主打低占用、多版本兼容与实用可调。

核心思路参考了主流开源反作弊（Karhu / Grim）的物理校验与拉回设计：战斗距离与击退采用实体历史碰撞箱与 WASD 物理模拟，移动检测内置安全地面点追踪与防卡墙拉回，并通过 `/sac gui` 提供开箱即用的游戏内管理面板。

> 本插件由GPT-6.3Astra与Gemini Neno辅助

```text
✦ StarryAC » PlayerName 触发 ReachA (VL 3) [3.14/3.05] [42ms | Java / 765 (ViaVersion)]
```

---

## ✦ 主要特性

- **零 NMS 反射，全版本通吃**：完全依托 PacketEvents 读写数据包，一套 Jar 直接跑在 1.8.8 - 1.21+ 服务端。
- **原生适配 Folia 多线程**：调度、拉回与 GUI 均做了区域线程隔离，开箱支持 Folia。
- **58 项独立细分检测**：覆盖战斗、移动、搭路、方块交互与协议发包，每项均可单独控制 `enabled`、`buffer`、`mitigate` 与 `punish-vl`。
- **物理级战斗与移动校验**：
  - `ReachA` / `HitBoxA` 结合目标实体历史位置与延迟插值，减少疾跑打斗与高延迟误报。
  - `VelocityA` / `VelocityB` 支持 99% 水平/垂直微调减击退模拟校验。
  - `StrafeA` 基于 2D 水平速度矢量与摩擦加速度预测拦截空中异常变向。
  - `AimB` - `AimL` 与 `ScaffoldE` - `ScaffoldG` 针对常见平滑自瞄、GCD 异常与高速搭路做了专项覆盖。
- **防卡墙拉回与卡顿保护**：自动维护合法地面点并在拉回前做方块窒息校验；TPS 跌破阈值自动进入宽限期。
- **游戏内图形控制面板**：输入 `/sac gui` 即可直观查看状态、热切换各检测项开关，无需反复改配置文件。

---

## ✦ 兼容性

| 组件 / 服务端 | 支持情况 | 说明 |
| :--- | :---: | :--- |
| **Spigot / Paper / Purpur** | ✅ 支持 | 推荐 1.8.8 - 1.21+ |
| **Folia** | ✅ 支持 | `folia-supported: true`，GUI 与调度线程安全 |
| **PacketEvents** | ❗ 必装 | 前置依赖，需放入 `plugins/` 目录 |
| **ViaVersion** | ✅ 兼容 | 自动读取客户端协议版本并在预警中标注 |
| **Geyser / Floodgate** | ✅ 兼容 | 自动识别基岩版玩家避免协议差异误判 |

---

## ✦ 安装与配置

### 1. 安装步骤

1. 确保服务端运行在 **Java 8** 或更高版本。
2. 下载并安装对应版本的 [PacketEvents](https://github.com/retrooper/packetevents/releases)。
3. 前往本仓库 [Releases](https://github.com/Happies123/StarryAntiCheat/releases) 下载 `StarryAntiCheat-1.0.5.jar` 放入 `plugins/` 目录。
4. 重启服务端，首次启动会自动生成 `plugins/StarryAntiCheat/config.yml`。

### 2. 常用配置项速览

首次上服建议先开启 `monitor-only: true` 观察一段时间，确认贴合你服务器的玩法（如加速装备、特殊附魔等）后再开启拉回或处罚命令：

```yaml
# 观察模式：开启后只发提醒，不拉回也不执行处罚命令
monitor-only: false

# 达到 punish-vl 后执行的处罚命令，留空则不自动踢人
# 可用变量：%player% %check% %vl%
punish-command: "kick %player% 检测到异常行为 (%check%)"

# 服务端卡顿保护
min-tps: 18.0
lag-grace-seconds: 3

# 单项检测配置示例
checks:
  VelocityA:
    enabled: true
    buffer: 3       # 缓冲次数，越高越稳
    mitigate: true  # 是否拉回或拦截
    punish-vl: 0    # 0 表示仅告警不触发处罚命令
```

修改配置后在游戏内或控制台执行 `/sac reload` 即可热重载。

---

## ✦ 检测列表（共 58 项）

点击下方分类展开查看全部检测项及判定逻辑（游戏内亦可通过 `/sac checks <检测名>` 查看）：

<details>
<summary><b>⚔️ 战斗类 Combat（21 项）</b></summary>

| 检测项 | 检测说明 |
| :--- | :--- |
| `ReachA` | 攻击包眼位到目标实体客户端历史碰撞箱的射线距离校验 |
| `HitBoxA` | 当前与上一帧视线均未命中目标历史碰撞箱 |
| `KillAuraA` | 短时间内连续攻击多个不同实体（MultiAura） |
| `KillAuraB` | 隔着完整实心方块对目标造成伤害（穿墙攻击） |
| `VelocityA` | 水平击退校验（含 99% 精确 WASD 物理模拟与多击累计比例） |
| `VelocityB` | 垂直击退校验（覆盖 99% 垂直微调减击退） |
| `AimA` | 攻击瞬间大幅甩头并快速回正 |
| `AimB` | 战斗转头违背鼠标灵敏度 GCD 量化步进 |
| `AimC` | 中小角度 Silent KillAura 甩头回正与纯水平 Ghost AimAssist 磁吸检测 |
| `AimD` | 大幅水平转向时俯仰角锁死或低于灵敏度下限微漂移 |
| `AimE` | 面对移动目标时视线误差与方差持续过低（黏着锁头） |
| `AimF` | 0% 灵敏度绝对角量化模锁与水平死区锁死指纹 |
| `AimG` | 同帧双转头夹击或脱战单帧静默回正（Silent Rotation） |
| `AimH` | 双轴直线耦合、无过冲比例衰减或插值断层 |
| `AimI` | 二阶角加速度盒状硬限幅或步长上限饱和 |
| `AimJ` | 移动目标高精度双点锁头（中心/碰撞箱边缘）、三维跟瞄与零延迟变向追踪 |
| `AimK` | 异常灵敏度步进覆写、10°插值阶跃吸附、双极高频抖动与锁停回正检测 |
| `AimL` | 平滑转头引擎二维共线、ShortStop 速度缺口、Bezier/Sigmoid 定比衰减与偏移回弹检测 |
| `AutoClickerA` | 战斗中每秒挥手次数（CPS）异常过高 |
| `AutoClickerB` | 成组挥手时间间隔过于均匀（宏/连点器） |
| `NoSwingA` | 攻击前后均未发送挥手数据包 |

</details>

<details>
<summary><b>🏃 移动类 Movement（14 项）</b></summary>

| 检测项 | 检测说明 |
| :--- | :--- |
| `SpeedA` | 结合步速、药水效果与跳跃修正的单步水平速度校验 |
| `SpeedB` | 连续 20 个移动样本的累计水平路程校验 |
| `SpeedC` | 按上一帧地面摩擦与加速度预测水平位移 |
| `StrafeA` | 空中二维水平速度矢量异常转向（AirStrafe / TargetStrafe） |
| `FlyA` | 连续空中位移与原版重力模型的偏差校验 |
| `FlyB` | 无支撑悬停或异常缓慢升降 |
| `FlyC` | 单次腾空超过可达最大高度 |
| `StepA` | 单步异常上台阶高度 |
| `NoFallA` | 无支撑伪造着地状态（GroundSpoof / NoGround） |
| `NoSlowA` | 使用物品时的 0.2f 减速预测与双帧确认（覆盖平地与跳吃） |
| `NoSlowB` | 持续使用物品期间保持疾跑状态 |
| `JesusA` | 长时间沿液体表面水平行走 |
| `FastClimbA` | 攀爬梯子或藤蔓时异常高速上升 |
| `PhaseA` | 身体中心连续穿入完整实心方块 |

</details>

<details>
<summary><b>🧱 方块与搭路 World & Scaffold（12 项）</b></summary>

| 检测项 | 检测说明 |
| :--- | :--- |
| `ScaffoldA` | 搭路时点击非法底面或视线偏离支撑方块 |
| `ScaffoldB` | 脚下连续搭路全程不潜行且保持疾跑高速 |
| `ScaffoldC` | 搭路瞬间大幅低头/甩头并快速回正（Silent Scaffold） |
| `ScaffoldD` | 垂直向上异常快速搭高（Tower） |
| `ScaffoldE` | 搭路绝对角量化模锁指纹检测 |
| `ScaffoldF` | 同帧连续放置多个方块（MultiPlace） |
| `ScaffoldG` | 空中 KeepY / Telly 疾跑搭路或定俯仰角 SafeWalk |
| `BlockReachA` | 放置方块距离超限 |
| `BlockReachB` | 破坏方块距离超限 |
| `FastPlaceA` | 短时间内连续放置方块频率过高 |
| `FastBreakA` | 单方块从开始挖掘到破坏的耗时过短 |
| `NukerA` | 连续破坏方块速率异常 |

</details>

<details>
<summary><b>📦 交互与协议 Player & Packet（11 项）</b></summary>

| 检测项 | 检测说明 |
| :--- | :--- |
| `TimerA` | 移动包累计时间超前（变速） |
| `TimerB` | 持续超出每秒移动包数量预算 |
| `BadPacketsA` | 移动坐标非有限（NaN/Inf）或数值越界 |
| `BadPacketsB` | 俯仰角越界（> 90°）或旋转数值非法 |
| `BadPacketsC` | 切换至无效快捷栏槽位 |
| `BadPacketsD` | 发送攻击自身实体 ID 的异常包 |
| `PacketFloodA` | 单个服务端周期内检测队列溢出 |
| `FastUseA` | 进食或饮用药水耗时异常过短 |
| `FastBowA` | 射箭蓄力与拉弓时间不匹配 |
| `InventoryA` | 容器内点击速率异常过高 |
| `InventoryB` | 连续转移物品的时间间隔过于均匀 |

</details>

---

## ✦ 命令与权限

主命令为 `/starryac`，简写为 `/sac`。

| 命令 | 说明 | 所需权限 |
| :--- | :--- | :--- |
| `/sac gui` 或 `/sac menu` | 打开游戏内图形控制面板 | `starryac.use` |
| `/sac status` | 查看插件版本、启用项数、采样人数、tick 耗时与卡顿状态 | `starryac.use` |
| `/sac alerts` | 开关本次在线期间的个人预警提示 | `starryac.alerts` |
| `/sac checks [检测名]` | 列出全部检测开关状态，或查看指定检测项参数说明 | `starryac.use` |
| `/sac info <玩家>` | 查看指定玩家的实时状态与检测数据 | `starryac.use` |
| `/sac reach <玩家>` | 查看指定玩家的近期战斗距离采样记录 | `starryac.use` |
| `/sac logs <玩家>` | 查看指定玩家最近 10 条预警日志 | `starryac.use` |
| `/sac reset <玩家>` | 清空指定玩家本次在线的检测与 VL 记录 | `starryac.admin` |
| `/sac reload` | 热重载 `config.yml` 配置 | `starryac.admin` |

**权限节点**：
- `starryac.use`（默认 `op`）：查看状态、玩家数据与打开 GUI
- `starryac.alerts`（默认 `op`）：接收反作弊预警消息（兼容旧节点 `starryac.alert`）
- `starryac.admin`（默认 `op`）：重载配置与重置玩家数据（自动继承 `use` 与 `alerts`）
- `starryac.bypass`（默认 `false`）：免除所有反作弊检测

---

## ✦ 从源码构建

本地需安装 **JDK 8+** 与 **Maven 3.6+**。

```bash
git clone https://github.com/Happies123/StarryAntiCheat.git
cd StarryAntiCheat
mvn clean package
```

编译完成后，产物位于 `target/StarryAntiCheat-1.0.5.jar`。

---

## ✦ 常见问题

- **启动提示缺少前置或报错？**  
  请确认 `plugins/` 中已安装与服务端版本匹配的 [PacketEvents](https://github.com/retrooper/packetevents/releases)，且 Java 版本不低于 8。
- **服里有自定义移速装备 / 特殊技能导致误报怎么办？**  
  可在 `config.yml` 的 `limits` 中调高 `speed-multiplier`、`reach-margin` 等余量，或把对应单项的 `buffer` 调高 / 设为 `enabled: false`。
- **只想记录日志，不想把玩家拉回或踢出？**  
  把 `config.yml` 顶部的 `monitor-only` 改为 `true` 并执行 `/sac reload` 即可。

---

## ✦ 反馈与贡献

遇到误判（False Positive）或绕过（Bypass）欢迎在 [Issues](https://github.com/Happies123/StarryAntiCheat/issues) 提交反馈，附上服务端核心版本、客户端版本以及完整预警截图会更方便复现和修复。
