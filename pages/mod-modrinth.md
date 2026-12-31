# Lockout Sabotage

**Complete bingo goals. Ruin your opponents' day.**

> **⚠️ You also need Handicap 1.10.0 (Fabric, for Minecraft 26.4)**
> It isn't on Modrinth yet, so download `handicap-fabric-1.10.0+mc26.4.jar` from [its GitHub release](https://github.com/FERSPl/Handicap/releases/tag/1.10).
> Put it in the `mods` folder on the server and every player's computer. The game won't start without it.

> **⚠️ Version 0.5.0 is a big update that changes a lot, so you may run into bugs.**

> **🤖 Made with AI:** I came up with the idea and the game rules, and most of the code was written with AI.

Lockout Sabotage connects two mods, **Yet Another Bingo** and **Handicap**. In a Lockout match, every second goal your team completes lets you pick a handicap and inflict it on the other team. Works with more than two teams too.

## How it works

1. **Complete goals.** Every second goal your team claims earns a sabotage.
2. **Pick your sabotage.** Two random handicaps and a mystery box appear in a small panel. Press **Z**, **X** or **C** to choose. You can keep moving and fighting while you decide.
3. **Watch them suffer.** Everyone online on the other team gets it, and chat tells the whole server who to blame.

You have 15 seconds to choose, or a handicap is picked at random. Each team gets up to 4 sabotages per match. When the match ends, the handicaps from sabotages are removed.

## Twists

- **Mystery box (???):** it could give the other team two handicaps at once, or it could blow up in your own face.
- **Cure:** if your team has a handicap, press **V** to use your pick on removing one instead.
- **Work it off:** swap the cure for this in the settings, and every handicap comes with its own chore, like drinking milk for Brittle Bones or placing torches for Blind. Finish it and you lose the handicap. Pick Easy, Medium or Hard. Hard has a time limit, and a few handicaps have no way out.
- **Hidden square:** one square on the card might secretly give a bonus sabotage. Nobody knows which until someone completes it.

Each one can be turned off, and you can set how often a hidden square appears.

## Playing alone: pick your poison

No opponents? Then you sabotage yourself. Every second goal, you pick which handicap **you** get. In co-op, the whole team gets it.

- **Finish a line** to cure one handicap.
- **Find the hidden square** to cure them all.
- **Mystery box:** half the time nothing happens, and half the time you get two.
- **Inventory:** lose a square and you get a random handicap.

It works with or without Lockout. If you'd rather play normal bingo when you're alone, set "Sabotages" to "2+ teams".

## More ways to play

Lockout Sabotage also has a twist for each of Yet Another Bingo's other modes. You can combine them, and turn each twist off:

- **Inventory (with Lockout):** you lose a square if you lose its item. Steal a square another team lost and you get to sabotage them right away.
- **Replace Goals:** squares are swapped for new ones as soon as you score them. Each one still counts towards a sabotage, and a new hidden square can appear after one is found.
- **Hidden Items:** you aren't told which handicap hit you, so you have to work it out.
- **Consume Items:** handicaps get used up too. Each one can only come up once per match.
- **Without Lockout:** only the first team to get a square counts it, and the first to finish a line gets a bonus sabotage.

## What you can inflict

Most of the handicaps in the Handicap mod, plus twelve new ones:

- **Main Character:** they glow, and theme music follows them everywhere
- **Squeaky Shoes:** every step squeaks loudly
- **Oversharer:** they post their coordinates in chat every few minutes
- **Live Commentary:** chat announces everything they craft, eat and kill
- **Picky Eater:** they can't eat the same food twice in a row
- **Delicious:** monsters notice them from twice as far away
- **Cheap Tools:** their tools wear out three times as fast
- **Hoarder:** the fuller their inventory, the slower they walk
- **Stage Fright:** they mine much slower while an opponent is close
- **Bad Warranty:** crafting tables and furnaces sometimes break while they use them, with everything inside
- **Musical Chairs:** every few minutes they swap places with a random player
- **Vampire:** sunlight burns them unless they cover their head. Whether it can kill is up to you.

Nobody is given two handicaps of the same kind at once, such as two that slow them down, so matches stay playable.

## What you need

Install all of these on **the server and every player's game**, for Minecraft 26.4 on Fabric:

- Lockout Sabotage
- [Handicap](https://github.com/FERSPl/Handicap/releases/tag/1.10) **1.10.0**, from GitHub
- [Yet Another Bingo](https://modrinth.com/mod/yet-another-minecraft-bingo/version/3.0.1+mc26.4) **3.0.1**
- [Fabric API](https://modrinth.com/mod/fabric-api) **0.169.4** or newer
- Fabric Loader **0.20.1** or newer

The game will not start with any other version of Handicap or Yet Another Bingo.

## Starting a match

You need at least one player on each team. Run these commands:

```
/handicap settings timer off
/bingo options mode lockout
/bingo options goal 13 items
/bingo options end_when first_win
/join red <player>
/join blue <player>
/bingo start
```

- `/bingo options mode lockout` switches Lockout on **or off**. Check that it answers "Lockout".
- Turning Handicap's timer off stops it from also handing out random handicaps.
- Keep Handicap's **sync** setting off, or every sabotage hits your own team too.
- For a gentler match, run `/handicap settings stacking off`. Each new handicap then replaces the last one, so a mystery box gives one handicap at most.

## Settings

In Bingo's lobby, press the red **Sabotage** button on the options wall. It has the main settings and a list to turn each handicap on or off. For all of them, open your inventory, click **Settings** on the Handicap panel, then **Lockout Sabotage...**. Changes save by themselves and apply right away, even during a match. Whoever may change Handicap's game rules can change these too: operators and the host, unless you let everyone.

- **Sabotages:** on, only with 2 or more teams, or off (default on)
- **Sabotage every:** team goals needed for each sabotage (default 2)
- **Limit per team:** the most each team can send in a match (default 4, or none)
- **Time to pick:** 5 to 60 seconds (default 15)
- **Choices:** how many handicaps to choose from, 1 to 3 (default 3)
- **Hits:** with 3 or more teams, sabotage a random team, the leading team, all of them, or let the player choose (default random)
- **Hidden square:** the chance that a match has one, from off to 100% (default 50%)
- **Mystery box:** on or off (default on). Needs at least 2 choices.
- **Way out:** how players can lose a handicap early: Cure, Work it off or None (default Cure)
- **Chores:** Easy, Medium or Hard, for Work it off (default Medium)
- **Block bad combos:** stops anyone from having two handicaps that are too much together (default on). Only matters while stacking is on in Handicap.
- **Stealing:** for Inventory, whether stealing a square gives a sabotage, or losing one gives you a handicap when alone (default on)
- **New hidden squares:** for Replace Goals, whether there can be another after one is found (default on)
- **Line bonus:** for playing without Lockout, whether finishing a line first gives a bonus sabotage. When alone, whether it cures a handicap (default on)
- **Secret handicaps:** for Hidden Items, whether teams aren't told what hit them (default on)
- **Single-use handicaps:** for Consume Items, whether each one can only come up once per match (default on)
- **Handicaps you can pick:** turn each one on or off. "Vampire can kill" is next to Vampire (default off).

To change which handicaps count as a bad combo, edit `clashingHandicaps` in `config/lockoutsabotage.json` on the server and restart it.

Players can change the four keys in Minecraft's Controls menu.

## Not supported

- The Carpet mod, which breaks Yet Another Bingo's commands
- NeoForge and Forge

## Credits

This is an unofficial add-on. It is not made or endorsed by the authors of the mods it connects. Thanks to **FERSPl** for [Handicap](https://www.curseforge.com/minecraft/mc-mods/handicap) and **fennifith** for Yet Another Bingo.

The idea and game rules are by PotterPlaysGames. Released under the MIT License.
