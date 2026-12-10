# ShieldStunSync

Minecraft **Paper / Folia** 服务端插件。按攻击者延迟补偿 shield-stun（眩晕破盾）的判定，让同 tick 双击在高延迟下也能正常生效。

## 背景

原版 shield-stun 依靠两次同 tick 点击：第一下被盾牌格挡并禁用盾牌，第二下打出全额伤害与击退。延迟较高时，第二次点击经常被无敌刻吃掉，操作成立却没有效果。

插件只做两件事：

- 根据攻击者延迟计算判定窗口（1~4 tick）
- 在追击命中前清除目标的无敌刻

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
  base-ticks: 1
  min-ping-ms: 25
  assume-ping-ms: 30
  ping-sample-interval: 5
  spike-threshold-ms: 20
  max-ticks: 4
  require-axe-followup: true
  clear-invulnerability: true
  max-distance: 4.5

debug: false

feedback:
  enabled: false
  sound: BLOCK_ANVIL_LAND
```

| 延迟 | 判定窗口 |
| --- | --- |
| ≤ 25ms | 1 tick |
| 60ms | 2 tick |
| 100ms | 3 tick |
| ≥ 150ms | 4 tick |

## 构建

```
mvn clean package
```

产物：`target/ShieldStunSync-1.0-SNAPSHOT.jar`

插件使用 bStats 收集匿名统计数据，可通过 `bstats: false` 关闭。Folia 环境下不会启用 bStats。
