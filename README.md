# ShieldStunSync (Legacy)

> Legacy 版本，保留 shield-stun 的最初实现与开发历史，不再更新。

Paper / Folia 服务端插件，用来修正高延迟下 shield-stun（眩晕破盾）判定失效的问题。

## 背景

眩晕破盾要在破盾后立刻补一下，两下落在同一个 tick 才生效。

延迟一高，服务端经常把这两下拆到不同 tick，第二下被无敌帧吃掉，看着点上了其实没打出来。

按攻击者的 ping 放宽判定窗口（3~5 tick），追击命中时清掉目标的无敌帧。伤害和击退保持原版。

## 兼容

| 服务端 | 支持 | 版本 |
| --- | --- | --- |
| Paper | 支持 | 1.21.11+ |
| Purpur | 支持 | 1.21.11+ |
| Folia | 支持 | 1.21.11+ |
| Spigot | 不支持 | — |
| Bukkit | 不支持 | — |
| Sponge | 不支持 | — |
| BungeeCord / Velocity / Waterfall | 不适用（代理端） | — |

Java 21。

Spigot / Bukkit 缺少 Paper 专有 API（`getGlobalRegionScheduler`、`getPluginMeta` 等），无法加载。

## 下载

- Modrinth：[https://modrinth.com/plugin/shieldstunsync-legacy](https://modrinth.com/plugin/shieldstunsync-legacy)
- GitHub Releases：[https://github.com/Magic-Chris7/ShieldStunSync-legacy/releases](https://github.com/Magic-Chris7/ShieldStunSync-legacy/releases)

## 命令

| 命令 | 说明 |
| --- | --- |
| `/sss status` | 查看运行状态 |
| `/sss reload` | 重载配置 |

别名：`/shieldstunsync`、`/sssync`

权限：`shieldstunsync.admin`（默认 OP）

## 配置

```yaml
enabled: true
worlds: []
bstats: true

compensation:
  base-ticks: 3
  min-ping-ms: 40
  assume-ping-ms: 40
  ping-sample-interval: 5
  spike-threshold-ms: 20
  max-ticks: 5
  clear-invulnerability: true
  max-distance: 4.5

debug: false

feedback:
  enabled: false
  sound: BLOCK_ANVIL_LAND
```

| 延迟 | 判定窗口 |
| --- | --- |
| ≤ 40ms | 3 tick |
| 50~90ms | 4 tick |
| ≥ 100ms | 5 tick |

## 构建

```
mvn clean package
```

产物：`target/ShieldStunSync-Legacy-1.0.0-dev-<提交哈希前7位>.jar`

插件使用 bStats 收集匿名统计数据，可通过 `bstats: false` 关闭。Folia 环境下不会启用 bStats。

## 赞助

如果这个插件帮到了你，可以在爱发电支持一下：[https://ifdian.net/a/Magic_Chris](https://ifdian.net/a/Magic_Chris)

## 许可证

本项目采用 [Apache License 2.0](LICENSE) 协议，Copyright 2026 Magic_Chris。
