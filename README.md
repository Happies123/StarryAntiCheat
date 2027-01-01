# StarryAntiCheat

一个基于 PacketEvents 的轻量级 Minecraft 反作弊插件，支持 Spigot / Paper / Folia（1.8.8 - 1.21+）。

## 环境要求

- Java 8 及以上
- 服务端前置：[PacketEvents](https://github.com/retrooper/packetevents)

## 构建

```bash
mvn clean package
```

编译产物位于 `target/StarryAntiCheat-1.0.0.jar`。

## 常用命令

- `/sac gui` - 打开反作弊管理界面
- `/sac alerts` - 开关提醒
- `/sac reload` - 重载配置

## 检测模块

包含 Combat（Reach、HitBox、Aim、KillAura、Velocity 等）、Movement（Speed、Strafe、Fly、NoSlow、NoFall 等）、Player（Scaffold、Timer、BadPackets 等）相关检测，可在 `config.yml` 中按需开关或调整阈值。
