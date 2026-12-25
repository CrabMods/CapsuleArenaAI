# Capsule Arena AI

Optional server-authoritative pilots for Capsule Arena Combat Port. Use Minecraft Java 1.21.1, NeoForge 21.1 and the matching framework on client and server. The AI mod ID is `capsulearena_ai`. Install the same set on each side.

## Practice without rooms / 普通世界对练

In Creative mode, dismount and face an open, flat area. Choose two catalog IDs. The first is yours. The second is your opponent. Difficulty is optional and defaults to medium.

```text
/capsuleai start 90001 90002 medium
/capsuleai stop
```

创造模式下离机，面向宽阔平地。前一台由你驾驶，后一台由机器人驾驶。难度可填 `easy`、`medium`、`hard`。命令支持补全可选的机体编号。

| ID | Mech | 机体 |
| --- | --- | --- |
| 90001 | Big Blue | 蓝色大肥鱼 |
| 90002 | Reset Dragon | 重置神龙 |
| 90003 | Corona | 封神骑士 |
| 90004 | Kurohane | 黑羽女仆 |
| 90011 | Prism Neko | 星棱双子 |
| 90012 | Celadon Fan | 青瓷云扇 |
| 90013 | Crimson Vesp | 猩红夜蜂 |
| 90014 | Infinity Omni | 无穷圣环 |
| 90015 | Crescent Codex | 新月秘典 |
| 90016 | Pulse Wave | 重音脉冲 |
| 90017 | Toast Scarf | 红围巾 |

## Practice with rooms / 联机对练

With Capsule Arena installed, press **B → AI practice**. One or more players can join the same side. In the default tactical mode each pilot faces a mirrored bot. The host can change difficulty before launch. Changing it clears ready flags. A scripted pack can provide its own unit selection.

同时安装竞技场后，按 **B → AI 对练**。默认策略每位玩家配一台同机型敌机。房主可切换难度，队友需重新准备。

## Policies

The original decision pipeline, script interpreter callbacks and actor clocks are reused. The AI observes targets and requests movement, selection and actions. The framework resolves them. The bundled [policy profiles](src/main/resources/data/capsulearena_ai/pilots) cover all three levels. An operator-specified `capsulearena.ai.pack` or an imported policy table overrides the defaults. A malformed explicit pack fails validation. No script is required for the built-ins. Script packs remain opt-in through `capsulearena.ai.script.easy`, `capsulearena.ai.script.medium` or `capsulearena.ai.script.hard`.

## Build

Use Java 21. This repository builds on its own against the framework archive named by `framework_version` in `gradle.properties`. Put `capsulearena-<version>.jar` in `libs/`, or pass `-Pcapsulearena_jar=<path>`, then run `./gradlew build`. A framework checkout beside this one is also searched. No Arena room implementation is required.

Code is distributed under Apache-2.0. See [NOTICE](NOTICE).
