# StarryAntiCheat

一个基于 [PacketEvents](https://github.com/retrooper/packetevents) 写的 Minecraft 多版本反作弊插件，支持 1.8.8 - 1.21+（包括 Spigot、Paper、Purpur 和 Folia）。

平时自己折腾反作弊写的项目，核心检测参考了 Grim / Karhu 这类开源反作弊的思路——能用物理预测和事务确认（Transaction/Ping）算清楚的尽量不算死阈值，尽量少碰 NMS，靠 PacketEvents 一份代码跑全版本。

> 本插件由 GPT-6.3Astra 与 Gemini Neno 辅助开发。

预览一下预警格式：

```
✦ StarryAC » PlayerName 触发 ReachA (VL 3) [3.14/3.05] [42ms | Java / 765 (ViaVersion)]

```

## 运行环境

* **服务端**：Spigot / Paper / Purpur / Folia（1.8.8 - 1.21+）

* **Java**：Java 8 及以上

* **前置插件**：[PacketEvents](https://github.com/retrooper/packetevents/releases)（必装）

* **其他兼容**：装了 ViaVersion 会自动识别客户端协议号；装了 Geyser / Floodgate 会自动跳过基岩版玩家，避免协议差异带来的误判

## 安装

1. 先把对应服务端版本的 PacketEvents 丢进 `plugins/`。

2. 去 [Releases](https://www.google.com/search?q=https%3A%2F%2Fgithub.com%2FHappies123%2FStarryAntiCheat%2Freleases) 下载最新的 `StarryAntiCheat-1.2.2.jar` 放进 `plugins/`。

3. 重启服务端，自动生成 `plugins/StarryAntiCheat/config.yml`。

## 配置说明

配置文件尽量做得很精简，每个检测项只保留四个字段：`enabled`（开关）、`setback`（拉回/拦截）、`setback-vl`（从第几级 VL 开始拉回）、`commands`（达到指定 VL 时执行的控制台命令）。

刚装上建议先别急着配踢人命令，先跑两天看看服里有没有插件技能、特殊装备冲突，稳了再加惩罚：

```
checks:
  VelocityA:
    enabled: true
    setback: true
    setback-vl: 1
    commands:
      "5":
        - "tell %player% 检测到击退异常 (%check%)"
      "10":
        - "kick %player% 检测到作弊行为 (%check% VL:%vl%)"

```

可用变量：`%player%`、`%check%`、`%vl%`、`%uuid%`（同时也兼容 `{player}` 这种花括号写法）。改完配置直接 `/sac reload` 热重载，或者游戏里敲 `/sac gui` 点面板开关就行。

## 目前包含的检测（65 项）

游戏里也可以用 `/sac checks <检测名>` 查具体说明。

<details>
<summary>战斗类 Combat（24 项）</summary>

| 检测项 | 说明 | 
| ----- | ----- | 
| `ReachA` | 基于目标历史碰撞箱和延迟插值的攻击射线距离检测 | 
| `HitBoxA` | 攻击时当前帧与上一帧视线均未命中目标历史碰撞箱 | 
| `BacktrackA` | 对比非战斗基线 RTT 与战斗期下行延迟，拦截恶意拖包 | 
| `FakeLagA` | 战斗期上行移动包脉冲堆积与攻击同步度检测 | 
| `KillAuraA` | 短时间内连续切换攻击多个不同实体（MultiAura） | 
| `KillAuraB` | 隔着完整实心方块穿墙攻击 | 
| `KillAuraC` | 全版本隐身环绕假人（KillAura Bot） | 
| `AimA` | 攻击瞬间大幅甩头并快速回正 | 
| `AimB` | 转头步进违背鼠标灵敏度 GCD 量化规律 | 
| `AimC` | 中小角度静默甩头回正与纯水平磁吸 | 
| `AimD` | 大幅水平转向时俯仰角完全锁死或异常微漂移 | 
| `AimE` | 追踪移动目标时视线误差与方差持续过低 | 
| `AimF` | 0% 灵敏度绝对角模锁指纹与水平死区锁死 | 
| `AimG` | 同帧双转头夹击或脱战单帧静默回正 | 
| `AimH` | 双轴直线耦合、无过冲比例衰减、瞬吸急刹与插值断层 | 
| `AimI` | 二阶角加速度硬限幅或步长上限饱和 | 
| `AimJ` | 移动目标双点锁头、三维跟瞄与零延迟变向追踪 | 
| `AimK` | 灵敏度覆写、10° 阶跃吸附、双极高频抖动与锁停回正 | 
| `AimL` | 转头二维共线、速度缺口与定比曲线衰减 | 
| `AimM` | 原始偏航角 720° 阶跃注入、绝对角 GCD 模锁与非标灵敏度覆写 | 
| `AimN` | 目标变向零延迟响应与回归平滑零过冲锁跟 | 
| `AutoClickerA` | 战斗期 CPS 异常过高 | 
| `AutoClickerB` | 成组挥手时间间隔过于均匀 | 
| `NoSwingA` | 攻击前后未发送挥手包 | 

</details>

<details>
<summary>移动类 Movement（17 项）</summary>

| 检测项 | 说明 | 
| ----- | ----- | 
| `SpeedA` | 结合基础移速、药水、跳跃修正的单步水平速度检测 | 
| `SpeedB` | 连续 20 帧累计水平路程检测 | 
| `SpeedC` | 按上一帧地面摩擦与加速度预测水平位移 | 
| `StrafeA` | 空中二维水平速度矢量异常转向（AirStrafe / TargetStrafe） | 
| `FlyA` | 空中位移与原版重力模型偏差校验（覆盖异常下坠与 YPort） | 
| `FlyB` | 无支撑悬停或极慢升降 | 
| `FlyC` | 单次腾空超过可达最大高度 | 
| `StepA` | 单步异常上台阶高度 | 
| `NoFallA` | 无支撑伪造着地、悬空微跳与 NoGround 检测 | 
| `NoSlowA` | 使用物品时的 0.2f 减速预测与双帧确认（平地与跳吃） | 
| `NoSlowB` | 持续使用物品期间保持疾跑状态 | 
| `JesusA` | 长时间沿液体表面水平移动 | 
| `JesusB` | 水中二维物理模拟（WASD、液体阻力、深海探索者与流水）及水中异常升速 | 
| `FastClimbA` | 攀爬梯子或藤蔓时异常高速上升 | 
| `PhaseA` | 身体中心连续穿入完整实心方块 | 
| `VelocityA` | 水平击退矢量投影、99% WASD 模拟与滞空/落地动量反转检测 | 
| `VelocityB` | 垂直击退比例校验（覆盖 99% 微调减击退） | 

</details>

<details>
<summary>方块与搭路 World & Scaffold（13 项）</summary>

| 检测项 | 说明 | 
| ----- | ----- | 
| `ScaffoldA` | 搭路时点击非法底面或视线偏离支撑方块 | 
| `ScaffoldB` | 脚下连续搭路全程不潜行且保持疾跑高速 | 
| `ScaffoldC` | 搭路瞬间大幅低头/甩头并快速回正 | 
| `ScaffoldD` | 垂直向上异常快速搭高（Tower） | 
| `ScaffoldE` | 搭路绝对角量化模锁指纹 | 
| `ScaffoldF` | 同帧连续放置多个方块（MultiPlace） | 
| `ScaffoldG` | 空中 KeepY / Telly 疾跑搭路或定俯仰角 SafeWalk | 
| `ScaffoldH` | 搭路点击坐标（cursorPosition）校验与机械 1-Tick 边缘潜行脉冲 | 
| `BlockReachA` | 放置方块距离超限 | 
| `BlockReachB` | 破坏方块距离超限 | 
| `FastPlaceA` | 短时间内连续放置方块频率过高 | 
| `FastBreakA` | 单方块挖掘耗时过短 | 
| `NukerA` | 连续破坏方块速率异常 | 

</details>

<details>
<summary>交互与协议 Player & Packet（11 项）</summary>

| 检测项 | 说明 | 
| ----- | ----- | 
| `TimerA` | 移动包累计时间超前（变速） | 
| `TimerB` | 持续超出每秒移动包预算 | 
| `BadPacketsA` | 移动坐标非有限（NaN/Inf）或数值越界 | 
| `BadPacketsB` | 俯仰角越界（> 90°）或旋转数值非法 | 
| `BadPacketsC` | 切换至无效快捷栏槽位 | 
| `BadPacketsD` | 发送攻击自身实体 ID 的异常包 | 
| `PacketFloodA` | 单个服务端周期内检测队列溢出 | 
| `FastUseA` | 进食或饮用药水耗时过短 | 
| `FastBowA` | 射箭蓄力与拉弓时间不符 | 
| `InventoryA` | 容器点击速率异常过高 | 
| `InventoryB` | 连续转移物品的时间间隔过于均匀 | 

</details>

## 命令与权限

主命令是 `/starryac`，简写 `/sac`：

| 命令 | 作用 | 权限 | 
| ----- | ----- | ----- | 
| `/sac gui`（或 `menu`） | 打开游戏内控制面板 | `starryac.use` | 
| `/sac status` | 查看版本、启用检测数、在线采样人数和耗时 | `starryac.use` | 
| `/sac alerts` | 开关自己的预警提示 | `starryac.alerts` | 
| `/sac checks [名称]` | 查看全部检测状态，或查某一项的说明 | `starryac.use` | 
| `/sac info <玩家>` | 查看玩家实时状态和检测数据 | `starryac.use` | 
| `/sac reach <玩家>` | 查看玩家最近的攻击距离记录 | `starryac.use` | 
| `/sac logs <玩家>` | 查看玩家最近 10 条预警日志 | `starryac.use` | 
| `/sac reset <玩家>` | 清空玩家本次在线的 VL 和检测状态 | `starryac.admin` | 
| `/sac reload` | 重载 `config.yml` | `starryac.admin` | 

另外有一个 `starryac.bypass`（默认不给 OP，需要手动分配），给了之后会跳过所有检测。

## 自己编译

需要 JDK 8+ 和 Maven 3.6+：

```
git clone https://github.com/Happies123/StarryAntiCheat.git
cd StarryAntiCheat
mvn clean package

```

打完包在 `target/StarryAntiCheat-1.2.2.jar`。

## 反馈

如果遇到误判（FP）或者能稳定绕过的情况，直接提 [Issue](https://www.google.com/search?q=https%3A%2F%2Fgithub.com%2FHappies123%2FStarryAntiCheat%2Fissues) 就行。顺手贴一下服务端核心版本、客户端版本和完整的预警日志，复现起来会快很多。