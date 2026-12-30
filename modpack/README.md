# Bingo: Lockout Sabotage

The settings of the modpack, version 0.2.0, for Minecraft 26.4 on Fabric.

![Picking a sabotage in the modpack](media/2-pick-a-sabotage.jpg)

- `overrides/`: the settings both versions share, and the themed menu of the CurseForge version
- `curseforge/`: the CurseForge manifest and mod list
- `modrinth/`: the Modrinth index. That version uses the normal Minecraft menu.
- `server/`: start files, settings and instructions for a dedicated server. Its Bingo config also has `isLobbyMode` set to true.

There are no mods in here. To build a pack, add these to `overrides/`:

- **CurseForge:** `mods/` with Yet Another Bingo, and `shaderpacks/` with Complementary Unbound
- **Modrinth:** `mods/` with Lockout Sabotage

## What the settings do

- First to 13 in Lockout, with a sabotage every 3 goals and up to 5 per team
- JourneyMap and the locator bar never show other players
- Handicap's own timer is off, so handicaps only come from sabotages
- Voice chat uses `.` for its menu and `,` to mute, because V is the cure

The files in `overrides/config/yet-another-minecraft-bingo/` are based on the defaults of [Yet Another Bingo](https://gitlab.com/horrificdev/bingo) (LGPL-3.0).
