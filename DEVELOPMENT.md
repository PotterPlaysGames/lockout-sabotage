# Development notes

How the mod is put together, how the two mods it links behave, and the rules it follows. See the [README](README.md) for how to play and build.

A Minecraft add-on mod that links two existing mods, **Yet Another Bingo** (mainly its Lockout mode) and **Handicap**. Every second goal a team completes, the player who completed it is offered three random handicaps and picks one to inflict on the other team.

## Target

- Minecraft 26.4, Fabric, Java 25, Fabric Loom, Gradle 9.9+
- Versions live in `gradle.properties`. Set up from https://github.com/FabricMC/fabric-example-mod (branch `26.4`).
- Yet Another Bingo downloads through Gradle. Handicap's jar goes in `libs/`, which git ignores. Never commit it. The code compiles against it, so there is no GitHub build: it would fail without the jar.
- Our mod and Handicap are needed on the server and every client. Yet Another Bingo is only required on the server.
- `modpack/` has the settings of the modpack. See its own README.
- Our code is MIT. `pages/` has the texts for the mod and modpack pages, so keep them in step with changes players will notice.
- Handicap is on CurseForge and GitHub (waiting for review on Modrinth), and Yet Another Bingo is only on Modrinth, so each mod page needs a link to the missing one at the top.
- `CHANGELOG.md` collects changes under "Next version" until the next release.
- Fabric only. Do not add NeoForge or a multi-loader setup unless asked.
- The project first targeted NeoForge 26.1.2 with Lockout Bingo. It moved because Lockout Bingo has no 26.4 build.

Minecraft 26.4 is newer than most modding tutorials, and it is no longer obfuscated, so there are no mappings to configure. Check names against the game jar in the project and https://docs.fabricmc.net/. Do not trust remembered 1.20 or 1.21 code.

## The two mods

### Handicap 1.10.0

- Source: https://github.com/FERSPl/Handicap. Jar in use: `handicap-fabric-1.10.0-mc26.4.jar`.
- The methods below were confirmed in that jar. The behavior notes come from reading the `26.1` branch.
- Mod id `handicap`. Code is LGPLv3; assets are All Rights Reserved.
- There is no documented API, but these are public static in `HandicapManager`:
  - `give(ServerPlayer p, Handicap d, boolean announce)` returns false if the handicap is disabled or was not added
  - `remove(ServerPlayer p, Handicap d, boolean announce)`
  - `state()` returns `HandicapState`, with `get(uuid)`, `has(uuid, handicap)`, `isDisabled(handicap)`, `stacking()`, `sync()`
- `Handicap` is an enum with `id`, `displayName()`, `description()` and `byId(String)`
- `sync` has no command. It is only in Handicap's settings screen.
- `/handicap settings death` controls whether handicaps survive death. They do by default.
- Command fallback: `/handicap give <players> <id>`

Behavior that matters:

- **Sync must be off.** With sync on, `give` applies the handicap to every player, including the one who sent it. Check `state().sync()` when a match starts and warn loudly if it is on.
- With stacking off, `give(..., true)` replaces the player's current handicap.
- `give(..., true)` already shows Handicap's own announcement. Do not duplicate it.
- Its on-screen list defaults to the middle right, on top of the bingo scoreboard. `HandicapLink.moveListOffScoreboard` moves it to the bottom right on each client.
- Handicap's timer also hands out random handicaps. Suggested match settings: `/handicap settings timer off` and `/handicap settings stacking off`.

### Yet Another Bingo 3.0.1

- Source: https://gitlab.com/horrificdev/bingo, tag `release/3.0.1`. LGPL-3.0, written in Kotlin.
- Mod id `yet-another-minecraft-bingo`. It has a public API in `me.jfenn.bingo.api`; use only that.
- 25 goals on a 5x5 card
- Useful commands:
  - `/bingo options mode lockout` **toggles** Lockout, and the setting is remembered. Read the reply to see which way it went.
  - `/bingo options goal 13 items` makes it first to 13
  - `/bingo options end_when first_win`
  - `/join red <player>`, `/join blue <player>`, `/bingo start`, `/bingo end`
  - `/bingo card set <tile> <goal>` sets a goal, such as `b1 minecraft:egg`. Then `/give` the item to complete it. No command awards a goal directly.
- Inventory mode and Replace Goals are supported (see "Bingo's other modes"). Set them with `/bingo options mode inventory` (a toggle) and `/bingo options play_to replace_goals` (`play_to cards 1` is normal).
- Do not run Carpet with it. Carpet breaks its commands.
- It logs an `Unsupported field: HourOfDay` error at match end outside its lobby mode. That is its own bug.

## Goal detection (done)

There is no "goal completed" event, so `BingoLink` checks the cards at the end of every server tick and `GoalTracker` compares them with the last tick.

- Gives the player, goal and team. If teammates complete a goal in the same tick, an online one gets the credit.
- `GAME_STARTED` and `GAME_ENDED` events mark the match. The winning goal arrives with `endedMatch` set to true.
- A goal counts once per match, and only if it was seen unclaimed first.
- Without Lockout every team can get a goal, but only the first one is reported. If two get it in the same tick, it is up to chance.
- A second `GoalTracker` does the same for whole lines (`lineFinished`). With several teams, `SabotageMatch` ignores it in Lockout.
- In Inventory mode, `goalsLost` reports the squares a team lost in one tick.
- With Lockout and Inventory mode together, a goal counts once for each team, and a claim says who held it before (`stolenFrom`).
- Replace Goals swaps a goal in the same tick it is claimed. The entry kept from the last tick still says who got it.

## How the code fits together

- `BingoLink` reports match start, claimed goals and match end to `SabotageMatch`, which holds the rules.
- `PickQueue` holds offers, queues and timeouts. `GoalTracker` spots new claims. `PickPace` decides which goals earn a pick. `ClashRules` keeps bad combinations apart, `Target` decides which team is hit, and `SpecialPicks` names the choices that are not handicaps. `Chore` has the chore of each handicap for "Work it off", and `WorkLog` how far everyone is. All of these are plain Java with unit tests.
- `WorkItOff` counts progress and time, and sends the list to the player. `ChoreCounter` knows which of Minecraft's statistics count towards each chore. To change a chore, edit `Chore`, `ChoreCounter`, its text in `en_us.json` and `CHORES.md`.
- `SabotagePool` combines Handicap's handicaps (`HandicapLink`) with our own (`ExtraHandicaps`).
- `network/` has the packets. `client/PickPanel` draws the panel and reads the keys (Z, X, C and V by default).
- `client/SettingsScreen` is the settings menu, opened by a button that `HandicapScreenLink` adds to Handicap's settings screen. It asks the server for the settings, sends each change, and shows what the server answers.
- `client/BingoScreenLink` draws "+ SABOTAGE" on Bingo's title screen button and adds a red `[SABOTAGE]` to the name of the world it makes. Essential's invites show that name. Bingo's own `[BINGO]` tag must stay first, because Bingo deletes finished worlds by it.
- Bingo's modes each have a twist: `STEALING` (Inventory with Lockout, or alone), `HIDDEN_SQUARE_RETURNS` (Replace Goals), `LINE_BONUS` (no Lockout, or alone), `SECRET_HANDICAPS` (Hidden Items) and `SINGLE_USE` (Consume Items). `Setting.isUseful` knows when each one applies.
- A secret handicap is shown as "???" everywhere its victims look: chat, Handicap's message and two lists, "Work it off" and the cure. `SabotagePool` knows which ones are secret, and `ExtrasPayload` tells the client.
- With one player or team, players pick handicaps for themselves (`SabotageMatch.alone`). It is decided when the match starts and saved with it, so it does not change when someone leaves. `NEED_OPPONENTS` and `NEED_COMPANY` list the handicaps that would do nothing then.
- If all opponents are offline, a sabotage goes in `SabotageMatch.waiting` until one is back.
- Do not add fields to packets that were in a released version, because players with another version could not read them. That is why `ModesPayload` is separate from `SettingsPayload`.
- `LobbyMenu` adds the red "Sabotage" button to Bingo's options wall in the lobby, and draws the two pages behind it. Bingo has no API for that. `BingoGameModesMixin` makes its "Features" button half as wide, `LobbyMenu` finds the wall's display entities by their `bingo-` tag and spawns matching ones, and `BingoMenuMixin` takes Bingo's own page away while one of ours is open (`BingoWall` is the link between them). `BingoStateMixin` closes ours when Bingo has something to show, such as its warning. Nothing of it is saved with the world. `client/PanelTip` draws the description of the button a player looks at.
- To see the lobby, press BINGO! on the title screen, or set `isLobbyMode` to true in Bingo's config on a dedicated server.
- `Setting` lists what the menu can change and the allowed range. A new setting needs an entry there, a field in `SabotageConfig`, a widget in `SettingsScreen` and its texts.
- Settings that overlap cannot be on together. Ones that exclude each other share one setting (`Escape`). Ones that another setting makes pointless are greyed out through `Setting.isUseful`, and the server refuses to change them.
- Whoever Handicap lets change its game rules may change ours (`HandicapConfig.allows`). Changes save and apply at once, even mid-match.
- Handicap rebuilds its screen when you switch tabs without any event, so our button is checked before every frame.
- Bingo resumes its match after a restart, so `SavedMatch` keeps the sabotage count and hidden square in the world's `lockoutsabotage.json`. Handicaps are lifted when the server stops. The file also lists what we gave, so they can be lifted after a crash too.
- Fabric's disconnect event can arrive on a network thread. Hand it to `server.execute`.

### Our own handicaps

- **Main Character:** glows, and the "Creator" music disc follows them for everyone within 32 blocks
- **Squeaky Shoes:** every step squeaks
- **Oversharer:** posts coordinates in chat after 10 seconds, then every 3 minutes
- **Live Commentary:** chat announces what they craft, eat and kill, one line every 3 seconds at most
- **Picky Eater:** the last food eaten goes on Minecraft's item cooldown until they eat another
- **Delicious:** doubles the follow range of monsters within 48 blocks
- **Cheap Tools:** three times the wear, not on armor or shields
- **Hoarder:** up to 50% slower with a full inventory
- **Stage Fright:** mines 70% slower with an opponent within 16 blocks
- **Bad Warranty:** 1 in 4 opened crafting tables and furnaces break after 3 seconds. Nothing is given back.
- **Musical Chairs:** swaps with a random player in the same dimension after 1 minute, then every 5. Warns both 10 seconds ahead and waits until both are safe to move.
- **Vampire:** 1 heart per second in sunlight without headwear, after 5 seconds of grace. Stops at 2 hearts unless `vampireKills` is on.
- The bigger ones are classes in `HandicapEffects`, made in `ExtraHandicaps.newEffect`. Two mixins (`mixin/`) report tool wear and statistics through `HandicapHooks`.
- They follow Handicap's stacking and keep-on-death settings.
- `ExtrasInLists` on the client puts them in Handicap's two lists, through mixins on Handicap's own classes. Handicap has no API for that, so check it when Handicap updates.
- `SwapReturn` brings Musical Chairs victims back to where the last swap put them if they die. It lets them go if that spot is unsafe or they die again within 15 seconds.
- Distant Horizons keeps its terrain when Bingo makes a new world, and since 26.4 servers do not tell the client which world it is in. `WorldId` gives each world an id and `DistantHorizonsLink` gives each id its own folder.
- JourneyMap has the same problem. `JourneyMapLink` gives each id its own map folder, but only in worlds that Bingo replaces, so that players keep the maps of their ordinary worlds. It also gives JourneyMap the disguises of Prosopagnosia. All of it goes through optional mixins on JourneyMap's own classes, so check it when JourneyMap updates.
- TrashSlot, which the modpack has, would get around Kleptomania. Two optional mixins turn it off, one on each side.
- Rejected: Chicken Magnet, and Butterfingers (too close to ADHD and Dementia)

### Excluded by default

Inverted Vision, Stiff Neck and Dyslexia are left out on purpose. Paraplegia is out because you cannot climb a block until you craft a wheelchair. They are the default `excludedHandicaps` in `config/lockoutsabotage.json`. This only covers our picks, not Handicap's own timer.

### Clashes

Some pairs leave a player stuck: Amputated Leg only moves by jumping, and Paraplegia cannot jump. `clashingHandicaps` in the config lists groups (moving, seeing, mining and fighting, aiming, hotbar, and a few pairs), and `ClashRules` stops anyone from being given two from one group. It does not apply with stacking off, where the new one replaces the old one. If a pick can no longer land on anyone, it is swapped for a random one that can.

## Version 1 (built)

1. A team completes its second, fourth, sixth or eighth goal in **Lockout** mode. The player who completed it gets the pick. (0.6.0 added the other modes.)
2. The server picks three different handicaps. Skip any that are disabled or that no opponent can be given (they have it, or it clashes).
3. That player sees a small panel with the three names and picks with a key.
4. Every online member of the other team gets the chosen handicap.
5. Everyone sees who sabotaged whom and with what, and hears a loud sound.

Rules:

- A pick every 2 team goals, and at most 4 picks per team each match. Every goal was too much in a first to 13. Both are settings.
- Goals that earn no pick show the player how many more their team needs.
- The panel is a HUD overlay, **not a full screen**, so nobody dies while choosing.
- Three rebindable keys. Do not default to 1, 2 and 3, which are the hotbar.
- 15 seconds to choose, then the server picks one of the three at random.
- Finishing another goal while choosing adds it to a queue.
- Disconnecting with a pick pending counts as a timeout.
- The winning goal gives no pick.
- When the match ends, clear pending picks and remove only the handicaps this mod added.
- A revoked goal does not undo its sabotage.

Config (all but the clashing groups are in the settings menu): goals per sabotage, most sabotages per team (0 for no limit), seconds to choose, number of choices (up to 3, one per key), excluded handicap ids, and groups of clashing ones.

## Added after version 1

All of these are in the settings menu.

- **More than two teams:** a sabotage hits a random rival team by default, or the leading one, or all. It is decided when the pick is earned, and the panel names the team. With "You choose" (off by default) the player picks a team first, then the handicap, each with its own timer. A timeout on the team makes the whole pick random.
- **Mystery box:** takes the place of the last choice, if there are at least two. 2 in 4 gives two handicaps (one with stacking off), 1 in 4 gives one, 1 in 4 hits the opener.
- **Cure:** an extra fourth choice, only when the team has a handicap. Removes one from everyone online on the team, wherever it came from.
- **Work it off:** instead of the cure, never with it (both are the "Way out" setting, default Cure). Every handicap has its own chore, scaled by Easy, Medium or Hard. Finishing it removes that handicap from that player only. If another handicap makes it impossible, sneaking replaces it. On Hard there are 10 minutes for each chore, counted only while the player is online, and some milder handicaps have no way out. The list only shows chores that can still be done.
- **Bingo's other modes:** in Inventory mode with Lockout, taking a square another team lost gives a sabotage against that team at once (`stealing`). It uses the limit but not the progress to the next pick. In Replace Goals, a new square can be hidden after one is found (`hiddenSquareReturns`). With both on, goals are replaced before anyone can lose them.
- `ClientLanguageMixin` adds a line to Bingo's own descriptions: any `lockoutsabotage.added_to.<key>` text goes after the text of `<key>`.
- **Hidden square:** decided when the card is first seen. A bonus pick outside the limit. Which goal it is only goes in the debug log.
- A timeout never picks the mystery box or the cure.

Bingo empties its teams when a match ends, so everyone has to `/join` again.

## Not in version 1

Do not build these until asked, but do not block them either:

- **Shield:** save a pick to block the next sabotage
- **Reverse card:** send a sabotage back
- **Harder goals, nastier choices**
- **Chat Decides:** Twitch or YouTube chat votes on the handicap

## Code rules

- The server decides everything. The client only sends which option was picked, and the server checks that the player has a pending pick and the option is valid.
- Keep all Yet Another Bingo code in one class (`BingoLink`, plus `LobbyMenu` and the `Bingo...Mixin` classes for its lobby wall) and all Handicap code in another (`HandicapLink`, plus `HandicapScreenLink` and `BingoScreenLink` for their client-only screens). An update to either mod should break one file.
- Keep the pick, queue and timeout logic free of Minecraft classes where practical, and unit test it.
- Change game state only on the server thread.
- Keep client-only classes out of code that loads on a dedicated server.
- If either mod is missing or an unsupported version, fail at startup with a clear message.
- Pin exact versions of both mods.

## Testing

- `./gradlew build` must pass before calling anything done.
- Run a dedicated server and two clients. Singleplayer will not catch side or packet bugs.
- Check each of these in game:
  - Every second team goal offers a pick, and the fifth pick never comes
  - The other team gets the handicap and the sender does not
  - Timeout, two quick goals, and disconnecting mid-pick
  - Match end clears everything
  - The panel is still usable while blind
- Say what was actually run and what was not. A passing build does not mean it works in game.
