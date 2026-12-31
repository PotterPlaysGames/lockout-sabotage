# Changelog

## 0.6.0

### Added

- **Pick your poison:** play alone or as one team, and you now pick handicaps for yourself. Finishing a line cures one, and the hidden square cures them all. Works with or without Lockout, and with Bingo's other modes. To play normal bingo when alone, set "Sabotages" to "2+ teams".

- **Works without Lockout:** in regular bingo, only the first team to get a square counts it towards a sabotage.

- **Line bonus:** without Lockout, the first team to finish a line gets a bonus sabotage.

- **Secret handicaps:** in Hidden Items, you aren't told which handicap hit you, so you have to work it out.

- **Single-use handicaps:** in Consume Items, each handicap can only come up once per match.

- **Chore difficulty:** choose Easy, Medium (default) or Hard for "Work it off". Hard gives you 10 minutes for each chore, and a few handicaps have no way out at all.

- **Turn sabotages off:** the "Sabotages" setting can turn them off completely, even mid-match.

### Changed

- **A Sabotage page in the lobby menu:** the settings above Bingo's wall are gone. Press the red **Sabotage** button next to "Features" instead. It opens a page with everything about sabotages, and another one to turn each handicap on or off.

- **New chores for "Work it off":** every handicap now has its own chore, like drinking milk for Brittle Bones or placing torches for Blind.

- **Sabotages wait for the other team:** if everyone else has left, yours is kept until someone is back.

- **Musical Chairs:** dying no longer undoes a swap. Until the next swap, you come back where the last one put you.

### Fixed

- **Distant Horizons:** it kept showing the terrain of earlier rounds. Every new world now starts fresh.

- **Distant Horizons when hosting:** it kept working on the old world after Next Round, so far terrain was missing in the new one.

- **JourneyMap:** it kept showing the map of earlier rounds. Every new world now starts with an empty map.

- **Prosopagnosia:** JourneyMap still showed what mobs and players really look like. Its icons now match their disguises.

- **Handicap's lists:** this mod's own handicaps, such as Musical Chairs, were missing on screen and in the inventory.

- **Kleptomania:** you could still get rid of items with the TrashSlot mod. Its slot is now hidden and its keys do nothing until Kleptomania is gone.

- **Settings menu:** some buttons had no description when you hover over them.

## 0.5.1

- The author shown in the mod list is now PotterPlaysGames.

## 0.5.0

> **⚠️ This is a big update that changes a lot, so you may run into bugs.** If you find one, please leave a comment on the mod page saying what happened.

- **Choose who to sabotage:** with 3 or more teams, set "Hits" to "You choose" to pick the team before the handicap. Off by default.
- **Nine new handicaps:**
  - **Live Commentary:** chat announces everything they craft, eat and kill.
  - **Picky Eater:** they can't eat the same food twice in a row.
  - **Delicious:** monsters notice them from twice as far away.
  - **Cheap Tools:** their tools and weapons wear out three times as fast.
  - **Hoarder:** the fuller their inventory, the slower they walk, down to half speed.
  - **Stage Fright:** they mine much slower while an opponent is within 16 blocks.
  - **Bad Warranty:** each crafting table or furnace they open has a 1 in 4 chance to break 3 seconds later, along with everything inside.
  - **Musical Chairs:** they swap places with a random player after 1 minute, then every 5 minutes, with a 10 second warning.
  - **Vampire:** sunlight burns them unless they wear something on their head. It stops at 2 hearts, unless you turn on "Vampire can kill" next to it in the menu.
- **Our own handicaps explain themselves:** whoever gets one sees what it does in chat.
- **More bad combos are blocked:** such as Vampire with Armor Intolerance.
- **Bingo's Inventory mode now works with sabotages:** take a square another team lost and you get to sabotage them right away. It counts towards the limit, and works once per square for each team. Turn it off with "Stealing".
- **Bingo's Replace Goals now works with sabotages:** every square you score counts, and after someone finds the hidden square there can be another. Turn that off with "New hidden squares".
- **Sabotage settings on Bingo's lobby wall:** the main ones are now right above Bingo's own options, with the same kind of buttons: how often, the limit, the hidden square, the mystery box, the way out and who gets hit. "Stealing" and "New hidden squares" show up when their mode is on. Look at one to see what it does.
- **Bingo's own menu mentions sabotages:** the descriptions of Lockout, Inventory and Replace Goals say what each one does to them. So does a chat message when a match starts in Inventory or Replace Goals.
- **Work it off:** a new way to lose a handicap. Each sabotage comes with a small task, like killing 5 mobs, mining 64 blocks or jumping 60 times. Finish it and you lose that handicap. To use it, set "Way out" to "Work it off".
- **"Way out" replaces the Cure setting:** choose Cure, Work it off or None. They do the same job, so only one can be on. Your old Cure setting is kept.
- **Settings that do nothing are greyed out:** "Mystery box" with only 1 choice, and "Block bad combos" while stacking is off in Handicap. Point at them to see why.
- **Sabotage on the title screen:** the BINGO! button now says "+ SABOTAGE", and worlds made with it get a red [SABOTAGE] after the green [BINGO] in their name. Essential invites show it too.
- **Fixed: restarting in the middle of a match.** Bingo carries on with the match, but every team got its sabotages back and a second hidden square. Now the count is kept. The handicaps themselves are lifted, even after a crash.
- **Fixed: a comma after the last entry in the config file's bad combos list** stopped the game from starting.
- **Fixed: a very high `secondsToChoose`** ended every choice at once. The most is now 3600.

## 0.4.0

### New

- **Settings menu:** open your inventory, click Settings on the Handicap panel, then "Lockout Sabotage...". Changes save by themselves and apply right away, even mid-match. Only operators and the host can change them, unless Handicap is set to let everyone.
- **Mystery box:** your last choice is now "???". It could give the other team two handicaps at once, or it could backfire on you.
- **Cure:** if your team has a handicap, press V to spend your pick on removing it instead.
- **Hidden square:** one secret square on the card might give a bonus sabotage. You can set how likely it is, or turn it off.
- **3 or more teams:** choose whether a sabotage hits a random team, the leading team or all of them. The panel shows who you're about to hit.

### Changed

- With 3 or more teams, a sabotage now hits one random team by default. Before, it hit every other team.
- With the mystery box on, you choose from two handicaps and the box instead of three handicaps.
- You can turn "Block bad combos" on or off, and choose which handicaps can be picked, in the menu.
