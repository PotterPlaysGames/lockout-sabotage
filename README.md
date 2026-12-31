<p align="center">
  <img src="media/cover.png" alt="Lockout Sabotage">
</p>

<p align="center">
  <strong>Complete bingo goals. Ruin your opponents' day.</strong>
</p>

<p align="center">
  A Fabric mod for Minecraft 26.4 that links <a href="https://modrinth.com/mod/yet-another-minecraft-bingo">Yet Another Bingo</a> and <a href="https://github.com/FERSPl/Handicap">Handicap</a>.
</p>

<p align="center">
  <a href="https://www.curseforge.com/minecraft/mc-mods/lockout-sabotage"><b>Download on CurseForge</b></a>
  · <a href="CHANGELOG.md">Changelog</a>
  · <a href="../../issues">Report a bug</a>
</p>

---

In a Lockout match, every second goal your team completes lets you pick a handicap and inflict it on the other team. It works with more than two teams too, and without Lockout.

![The panel for picking a sabotage](media/1-pick-a-sabotage.jpg)

## Features

- **Pick your sabotage:** choose from random handicaps in a small panel, while you keep playing
- **Twelve handicaps of its own**, on top of the ones in Handicap: Vampire, Squeaky Shoes, Musical Chairs, Bad Warranty and more
- **Mystery box:** could hit them twice, could hit you
- **Hidden square:** one secret goal may give a bonus sabotage
- **Pick your poison:** with nobody to sabotage, you pick handicaps for yourself and finish lines to cure them
- **Cure or Work it off:** ways to get rid of a handicap early. Every handicap has [its own chore](CHORES.md)
- **Twists for Bingo's other modes:** steal squares in Inventory, or get hit by secret handicaps in Hidden Items
- **A settings menu**, and a Sabotage page in Bingo's lobby menu
- **No impossible combos:** nobody gets two handicaps that would leave them stuck

| | |
|---|---|
| ![A player burning in the sun](media/2-vampire.jpg) | ![The game in black and white](media/3-color-blind.jpg) |
| **Vampire:** sunlight burns | **Color Blind:** what the victim sees |
| ![The Sabotage page in the lobby](media/5-lobby.jpg) | ![The settings menu](media/6-settings.jpg) |
| **Lobby:** the Sabotage page | **Settings:** change the rules |

## Requirements

Install all of these on the server and on every player's game:

| Mod | Version |
|---|---|
| Lockout Sabotage | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/lockout-sabotage) |
| [Handicap](https://github.com/FERSPl/Handicap/releases/tag/1.10) | 1.10.0 |
| [Yet Another Bingo](https://modrinth.com/mod/yet-another-minecraft-bingo/version/3.0.1+mc26.4) | 3.0.1 |
| [Fabric API](https://modrinth.com/mod/fabric-api) | 0.169.4 or newer |
| [Fabric Loader](https://fabricmc.net/use/) | 0.20.1 or newer |

The game will not start with any other version of Handicap or Yet Another Bingo. NeoForge and Forge are not supported, and neither is Carpet, which breaks Bingo's commands.

## Starting a match

```
/handicap settings timer off
/bingo options mode lockout
/bingo options goal 13 items
/bingo options end_when first_win
/join red <player>
/join blue <player>
/bingo start
```

- `/bingo options mode lockout` switches Lockout on **or off**, so check that it answers "Lockout". Without it, only the first team to get a square counts it towards a sabotage.
- Keep Handicap's **sync** setting off, or every sabotage hits your own team too.
- Pick with **Z**, **X** or **C**, and use **V** for the cure. You can change the keys in Controls.

## Settings

Open your inventory, click **Settings** on the Handicap panel, then **Lockout Sabotage...**. Changes save by themselves and apply right away.

<details>
<summary>The config file</summary>

They are stored in `config/lockoutsabotage.json` on the server. Restart it if you edit the file by hand.

- `sabotages`: which matches have them: `ALWAYS` (default), `WITH_OPPONENTS` (not when there is only one player or team) or `NEVER`
- `goalsPerSabotage`: how many goals a team completes for each sabotage, default 2. Use 1 for every goal.
- `maxSabotagesPerTeam`: the most sabotages each team can send in a match, default 4. Use 0 for no limit.
- `secondsToChoose`: default 15
- `choices`: 1 to 3
- `excludedHandicaps`: handicaps that are never offered
- `target`: who gets hit with 3 or more teams: `RANDOM_TEAM` (default), `LEADING_TEAM`, `ALL_TEAMS` or `PLAYER_CHOICE`
- `stealing`: in Bingo's Inventory mode with Lockout, whether taking a square another team lost gives a sabotage against them right away, default true. When alone, whether losing a square gives you a handicap.
- `hiddenSquareReturns`: in Bingo's Replace Goals, whether there can be another hidden square after one is found, default true
- `lineBonus`: without Lockout, whether the first team to finish a line gets a bonus sabotage, default true. When alone, whether a line cures one handicap, in any mode.
- `secretHandicaps`: in Bingo's Hidden Items mode, whether teams aren't told which handicap hit them, default true
- `singleUse`: in Bingo's Consume Items mode, whether each handicap can only come up once per match, default true
- `hiddenSquareChance`: how likely a match has a hidden square, in percent, default 50. Use 0 for never.
- `mysteryBox`: default true
- `escape`: how players can lose a handicap early: `NONE`, `CURE` (default) or `WORK_IT_OFF`
- `workDifficulty`: how hard the chores of `WORK_IT_OFF` are: `EASY`, `MEDIUM` (default) or `HARD`. [All chores](CHORES.md)
- `vampireKills`: whether sunlight can kill someone with Vampire, default false. If not, it stops at 2 hearts.
- `avoidClashes`: whether `clashingHandicaps` is used, default true. The menu calls it "Block bad combos".
- `clashingHandicaps`: groups of handicaps that are too much together. Nobody is given two from the same group at once.

</details>

## Modpack

[`modpack/`](modpack) has the settings for **Bingo: Lockout Sabotage**, a pack with everything set up, plus voice chat, shaders and a minimap that never shows other players.

## Building

1. Install JDK 25.
2. Download `handicap-fabric-1.10.0+mc26.4.jar` from [Handicap's releases](https://github.com/FERSPl/Handicap/releases/tag/1.10) and put it in `libs/`. Yet Another Bingo downloads by itself.
3. Run `./gradlew build`. The mod is in `build/libs/`.

[DEVELOPMENT.md](DEVELOPMENT.md) explains how the code fits together.

## Bugs and ideas

[Open an issue](../../issues) and say what happened, which version you have and what you were doing. A log helps a lot.

## Credits and license

Made by **PotterPlaysGames**. Most of the code was written with AI.

This is an unofficial add-on, not made or endorsed by the authors of the mods it connects. Thanks to **FERSPl** for Handicap and **fennifith** for Yet Another Bingo.

Released under the [MIT License](LICENSE).
