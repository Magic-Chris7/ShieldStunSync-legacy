# ShieldStunSync

Paper / Folia 服务端插件，用来修正高延迟下 shield-stun（眩晕破盾）判定失效的问题。

## 背景

shield-stun 要求两次点击落在同一个 tick：第一下打盾，盾被禁用；第二下因为前一下的伤害被盾挡成 0，可以穿过无敌帧打出完整击退。

延迟一过 40ms，同样的操作在服务端经常被拆到两个 tick，第二下就被无敌帧吃掉——玩家看着点上了，实际没晕。

插件不改伤害也不改击退，只在服务端把这个时间差补回来：按攻击者的实时延迟算出允许的窗口（3~5 tick），并在追击命中前清掉目标的受击无敌刻。

## 兼容

| 服务端 | 版本 |
| --- | --- |
| Paper | 1.21.11+ |
| Folia | 1.21.11+ |

Java 21。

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
| 60ms | 4 tick |
| 80ms | 4 tick |
| ≥ 100ms | 5 tick |

## 构建

```
mvn clean package
```

产物：`target/ShieldStunSync-1.0-SNAPSHOT.jar`

插件使用 bStats 收集匿名统计数据，可通过 `bstats: false` 关闭。Folia 环境下不会启用 bStats。
