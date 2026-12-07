# Pick Up Chests & Stuff - Hytale 0.7.x and 0.8

A mod by **MugHeadStudios** (`MugHeadStudios:PickUpChests`).

![Pick Up Chests & Stuff icon](distribution/icon.png)

## Public listing

The [CurseForge submission materials](distribution/curseforge.md) include the
project description, original gold-chest pickup icon, and
release checklist. [Pick Up Chests & Stuff on CurseForge](https://www.curseforge.com/hytale/mods/pick-up-chests)
(the project slug stays `pick-up-chests`). Version 1.2.0 renames the mod from Pick Up Chests,
folds in workstations from the separate Pick Up Stations mod and adds a server toggle for
each type of thing. Version 1.1.0 added barrels and other storage.
The mod and original artwork are [All Rights Reserved](LICENSE).

A server-side Java plugin with a small asset pack: **crouch and interact with a
closed chest** to pick it up, keeping its contents. The default controls are
**CTRL + F**. By default you carry the intact chest in your hands, with its
original appearance and contents. Release crouch, aim at a valid placement
location and use **Secondary / right-click** to put it down before lifting another.
Supported chests explicitly enable Hytale's placement preview rather than using
its conditional default visibility. This applies to both carried chests and
chest items; other blocks and the normal placement restrictions are unchanged.
Pickup does not play block-shattering particles or breaking sounds.
**F / Interact while not carrying a chest opens
chests**. Crouching + Interact now picks them up instead.
Pickup accounts for queued crouch updates and uses the chest selected by the
interaction, so remote players do not depend on the server's last processed
crouch state or aim. The five-block pickup limit still applies.

While aiming at a chest within pickup range, a second prompt appears beneath
the normal open hint: **Crouch + Interact to carry chest** by default, or
**Crouch + Interact to pick up chest** in Inventory mode.
This is a single centered text line, without keycap boxes or icons. Selecting
Secondary changes the action name in the hint to **Secondary**.
The hint names actions rather than physical keys, so it does not display incorrect
default keys when controls are rebound. The default bindings are CTRL for Crouch,
F for Interact, and right-click for Secondary.
The hint remains visible while standing or crouching;
pickup still requires crouching. Looking away or moving out of range hides it;
the normal open hint is unchanged. While carrying, the prompt instead shows
**Release crouch; use Secondary to place chest**. The placement hint stays visible
until you put the chest down.

Supports vanilla single and double furniture chests (small and large), including stolen Goblin chests.

## What can be picked up

| Type | Setting | Examples |
| --- | --- | --- |
| Vanilla chests | `VanillaChests` | small, large and stolen Goblin furniture chests |
| Vanilla storage | `VanillaStorage` | barrels, crates and other Hytale storage blocks |
| Mod storage | `ModStorage` | storage blocks from other mods that use Hytale's `ItemContainerBlock` |
| Vanilla stations | `VanillaStations` | workbench, furnace, campfire, anvil and the other Hytale benches |
| Mod stations | `ModStations` | benches from other mods that use Hytale's `BenchBlock` |

Storage keeps its contents. Stations keep their saved block data, including their
upgrade tier and upgrade materials, and processing stations keep their processing data. "Vanilla" means
the block comes from Hytale's own asset pack; anything added by another mod counts as "mod".

Never picked up:

- Loot/stash containers that roll a droplist, including ones with a locked loot state.
- Loot props, encounter objectives and puzzle pieces that aren't player blocks
  (`Furniture_Ancient_Barrel`, `Furniture_Village_Crate`, `Furniture_Ancient_Sack`,
  `Throwable_Explosive_Barrel`, `Furniture_Goblin_Pot_Loot`, `Furniture_Goblin_Coffer`,
  `GoblinLab_Tinkering_Bench`), plus anything a server owner adds to `BlockedIds`.
- Storage or benches from mods that use their own private components instead of
  Hytale's standard ones (they aren't detected).

The in-game hint and chat messages say "chest", "container" or "station" to match.
No new recipes, client patching or external libraries are needed.

### Server settings (`PickUpSettings.json`)

The plugin reads `PickUpSettings.json` from its data folder
(typically `mods/MugHeadStudios_PickUpChests/`) and tries to write it there on start.
Edit it while the server is stopped; changes apply on the next start.

```json
{
  "VanillaChests": true,
  "VanillaStorage": true,
  "ModStorage": true,
  "VanillaStations": true,
  "ModStations": true,
  "BlockedIds": [],
  "SettingsVersion": 1
}
```

- Each toggle switches one type on or off. Everything is on by default.
- `BlockedIds` lists extra item or block ids that must never be picked up.
- Turning a type off only stops new pickups. Items and carried blocks already picked up
  can still be placed, so nothing is lost.
- Personal settings (`/pickupchests`: carry in hands or inventory, Interact or Secondary)
  still apply to everything the server allows. The server toggles are file-only for now;
  they aren't in the `/pickupchests` panel because that panel is per-player.

**Upgrading from 1.1.0 or Pick Up Stations.** On the first start of 1.2.0
(`SettingsVersion` missing or 0) the old settings are imported once:

- `ContainerSupport.json` (Pick Up Chests 1.1.0): `AllContainers: false` turns off
  `VanillaStorage` and `ModStorage`. Its `BlockedIds` are copied.
- `StationSupport.json` from `mods/MugHeadStudios_PickUpStations/` (Pick Up Stations 1.1.0),
  if present: `BenchPrefixOnly: true` turns off `ModStations`. Its `BlockedIds` are copied.

The old files are left in place and are not read again.

### Pick Up Stations

Pick Up Stations is now part of this mod. If the old **Pick Up Stations** mod
(`MugHeadStudios:PickUpStations`) is still installed and enabled, Pick Up Chests & Stuff
detects it on start, leaves workstations to it and logs a warning. Chests and storage keep
working. Remove Pick Up Stations to use the station toggles here instead.

Items saved by either mod still work:

- Filled chests and containers from Pick Up Chests 1.1.0 keep the same item ids.
- Stations picked up into the inventory by Pick Up Stations are normal Hytale items with
  the station data attached, so they place with or without either mod.
- A station being carried in hands with Pick Up Stations (for example in a saved
  game) uses Hytale's native carried-block data, and this mod registers the carry
  controls for station items, so it can be placed after switching mods.

## Personal settings and carry mode

Run **`/pickupchests`** to open the game-styled settings panel. Every player can
use it without operator permissions. Changes apply immediately and are saved
with that player's character data on this world/server, including across restarts.

- **Inventory** (optional): puts the chest in an empty hotbar/storage slot.
  You can continue collecting items and carry multiple chest items as before.
- **Carry in hands** (default for players without saved settings): uses Hytale's native carried-block system, not an item
  selected in the hotbar. Carry one chest at a time, including with a full
  inventory, and place it using the game's native carried-block preview and placement.
  Release crouch and use Secondary (right-click by default) to place it.
  The crouched pickup gesture never places or replaces the chest you are holding.
  Other chest pickups, automatic ground loot, interactive item pickups,
  throwing, tool use and manual item dropping are blocked until you put it down.
  Placement restores its contents and immediately unlocks normal item collection.
- **Crouch + Interact** (default): CTRL + F with default controls.
- **Crouch + Secondary**: CTRL + right-click with default controls. In this mode
  F/Interact opens chests even while crouching.

The hint shows the selected action and says **"to carry chest"** in carry mode.
Existing saved mode choices are preserved; choose **Carry in hands** in
`/pickupchests` if you previously selected Inventory.
Change the physical keys through Hytale's **Controls** settings; the mod follows
those bindings rather than hard-coding CTRL, F or a mouse button. It does not add
a separate arbitrary client keybind or change other mods' controls.

Put down a carried chest before changing these settings. Carrying uses native
death and disconnect handling: the chest is dropped into the world with its
contents, rather than silently converted to inventory mode. Recover it where
it was dropped. Normal world item-despawn rules apply; place valuable chests
before logging out. Stored inventories and their filters are not changed to
implement the ground-loot restriction.

## Filled chest indicator

- Filled chests use an original chest icon with a bright green contents/list
  badge in the hotbar and inventory. All filled chest styles share this indicator;
  their name and placed appearance still identify the original chest style.
- Hovering shows the original chest name followed by **(Contains items)**,
  total item quantity, occupied/capacity slots, and the first **three occupied
  slots** with quantities and localized item names. Additional occupied slots are
  summarized instead of overflowing the tooltip.
- Empty chests keep their vanilla icon and name. Filled chests do not stack.
- The icon, tooltip and contents survive saving/reloading and inventory moves.
- Single chests carried over from earlier development builds in your hotbar, storage or backpack
  are upgraded when you enter the world. Legacy items stored elsewhere can be
  placed and picked up again to get the indicator.

The server supplies the icon through Hytale's normal asset-pack download; players
do not need to install a separate client mod.

## Install in single-player (Windows)

1. Close your world and back up the save before trying a new mod.
2. Copy `build\PickUpChestsAndStuff-1.2.1.jar` into
   `%APPDATA%\Hytale\UserData\Mods`.
   Replace the existing JAR when updating. Remove any older `PickUpChests-1.0.0.jar` or
   `PickUpChests-1.1.0.jar` so only one copy is installed. Remove Pick Up Stations too
   if you want this mod to handle workstations.
3. Start Hytale **0.7.x** or **0.8** (pre-release 0.8.0-pre.7 or later), enable **PickUpChests** (shown as Pick Up Chests & Stuff in its description) in the world's mod list, and
   load the world. Restart the game if the newly copied mod is not listed.
4. Crouch and press Interact (default
   CTRL + F) at a closed chest, barrel, workstation or other supported block within five blocks. An empty hand works, as does
   holding an item. The plugin confirms pickup in chat. Use `/pickupchests`
   to choose carrying in hands or crouch + Secondary instead.
5. Release crouch and use Secondary (right-click by default) to place the carried
   chest, then open it to retrieve its contents. If you chose Inventory mode,
   select the resulting chest item in your hotbar and place it normally.

From PowerShell in this project, after building:

```powershell
$mods = Join-Path $env:APPDATA "Hytale\UserData\Mods"
New-Item -ItemType Directory -Force -Path $mods | Out-Null
Copy-Item ".\build\PickUpChestsAndStuff-1.2.1.jar" $mods -Force
```

Local builds automatically replace this JAR in your Hytale Mods directory;
the manual copy above is only needed when installing a separately supplied JAR.
You still need to enable the mod in your world's mod list.

## Install on a dedicated server

Stop the server, back up its universe, and put the production JAR in the
server's `mods` directory (relative to the server's working directory). Restart
the server. Its log should report `Enabled plugin MugHeadStudios:PickUpChests`.

This replaces the development plugin identity `Local:PickUpChests`. When
upgrading a world from a development build, check its mod list and enable
the MugHeadStudios version if needed.

The server must run Hytale 0.7.x or 0.8 (0.8.0-pre.7 or later) with Java 25. Players do not need to install a
separate client plugin. See the official
[Hytale Server Manual](https://support.hytale.com/hc/en-us/articles/45326769420827-Hytale-Server-Manual)
for server setup and general mod installation.

## Build

On Linux/macOS, `./build.sh --server-jar PATH [--check-server-jar PATH] [--assets-zip PATH] [--test]`
does the same compile, compile-check, package and native test steps as `build.ps1`
(without the Windows install step). The official server JARs are published at
`https://maven.hytale.com/release` and `https://maven.hytale.com/pre-release`
(`com.hypixel.hytale:Server`); `Assets.zip` still comes from your own Hytale install.

Requires **JDK 25**, including `java`, `javac` and `jar` on `PATH`, and a legally
installed Hytale 0.7.x or 0.8 server JAR. No Maven/Gradle installation or downloads are
required. The server and game assets are not bundled.

```powershell
.\build.ps1
```

By default, this uses the release installation under
`%APPDATA%\Hytale\install\release\package\game\latest`. For another installation:

```powershell
.\build.ps1 -ServerJar "D:\Hytale\Server\HytaleServer.jar"
```

The current release is **1.2.1**. Builds overwrite `build\PickUpChestsAndStuff-1.2.1.jar`.
After a successful build (and successful tests when using `-Test`), the script
also copies the production JAR to `%APPDATA%\Hytale\UserData\Mods`, creating
the directory if needed and replacing the existing `PickUpChestsAndStuff-1.2.1.jar`.
Close your world before building and reopen it afterward to load the update.
Copy failures fail the build rather than reporting a successful installation.
The plugin manifest declares support for `>=0.7.0 <0.8.0 || >=0.8.0-pre.7 <0.9.0`,
so one JAR runs on both the release (0.7.x) and pre-release (0.8) patchlines.
Hytale's version check excludes pre-releases from a plain `<0.9.0` range, hence the
second clause. 0.8 added a `ChunkGrid` first argument to the `BreakBlockEvent`
constructor; `BlockEventCompat` picks the right constructor at runtime. The build compiles against the release server and, when the pre-release
is installed, also compiles the sources against it (`-CheckServerJar`) so API
differences fail the build. Building against one patch release does not
independently verify every release in the declared range.

On Windows, `build.bat` runs `build.ps1` (arguments pass through, for example
`build.bat -Test` or `build.bat -NoInstall`). Installation also copies the JAR to
`%APPDATA%\Hytale\data\pre-release\Mods` when the pre-release is installed, and removes
any other `PickUpChests*.jar` from both Mods folders after backing it up to
`build\old-installed`.

## Safety and limitations

- Inventory-mode pickup requires an empty hotbar/storage slot. It does not merge a filled
  chest into an existing stack. A full inventory leaves the chest untouched.
  Chat displays **"Make room in your hotbar or inventory to pick up the (block name)."** The same
  click cannot fall through to block placement or tool use after rejection.
- Close the chest first; pickup is refused while its inventory is open.
- The plugin respects world block-breaking restrictions and a cancellable
  `BreakBlockEvent` before removing anything, the same event Hytale's own carry
  interaction and normal block breaking use. Protection mods must implement it;
  custom protection systems need their own compatibility testing.
- Since 1.2.1 it does **not** send a synthetic `UseBlockEvent.Pre`. Other carry mods
  (for example ones that lift containers on crouch + use) react to that event by taking
  the block themselves, which made 1.2.0 report "You cannot pick up that ... here" while
  the block vanished. If a break listener cancels and the block is gone anyway, the
  player is told another mod removed it, and nothing is picked up twice.
- Refusal messages name the block (its in-game name, or a type word such as "barrel"
  or "workbench") and give the reason: turned off in server or personal settings,
  on the server's blocked list, protected, open, or not loaded.
- Contents use Hytale's native `BlockHolder` item metadata, not a separate file
  or a server-memory lookup. Normal native block placement restores the data.
- Contents are attached to the chest item. Destroying that item destroys its
  contents. Creative duplication copies them too; this is not an anti-cheat mod.
- Filled items reference this mod's item assets. **Place all filled chests before
  uninstalling the mod**, so their contents are safely back in world blocks.
- Pickup follows Hytale's Crouch and selected Interact/Secondary bindings. If you
  rebind those actions, use your new bindings. Other actions are unchanged unless
  crouching and aiming at a chest within five blocks, or already carrying a chest.
- No special placement override is installed. Chest joining, rotation, support,
  death drops and item movement follow Hytale's own behavior.
- Test on a disposable world before moving valuable items. Keep backups and
  avoid third-party inventory tools that discard item metadata.

## Validation

```powershell
.\build.ps1 -Test
# If Assets.zip is not beside the Server directory:
.\build.ps1 -Test -ServerJar "D:\Hytale\Server\HytaleServer.jar" -AssetsZip "D:\Hytale\Assets.zip"
```

This compiles the production mod, then starts an isolated offline Hytale server
under `build\test-server`, bound only to loopback on an automatically allocated
port. It stops automatically after startup and does not load your existing
saves. After the tests pass, the production JAR is installed into your local
Hytale Mods directory, just like a normal build; the test JAR is not installed there.

The test plugin checks ECS/command registration, both selectable crouch gestures
(rejecting standing and other actions), the Inventory + Interact defaults,
native per-player settings serialization for all four combinations, preserved
existing unarmed bindings, empty-slot/full inventory behavior, icon and settings/
pickup-hint asset registration, supported UI string escapes (Hytale UI does not
accept `\n` or `\t`; use wrapping or separate labels), all hint bindings, native hint layout anchors,
chest hint eligibility, tooltip limits, legacy inventory upgrades,
unchanged native placement block keys, and native serialization/deserialization
of every eligible installed chest variant. Persistence checks include empty and
filled chests, capacity, items in the first/last slots, item metadata and display
metadata, plus carried-block contents. The transient pickup guard is tested for
rejection without stack merging, unlocking after carrying, and preservation of
existing inventory filters. Results and server output are in `build\test-server`.
The test JAR is **not** the mod to install.

Regression tests also break empty and filled small/large crude chests in a
disposable world and check vanilla chest drops and content quantities. Inventory
guard tests verify that collecting and merging loot after putting a chest down
notifies the underlying hotbar/storage containers, so client inventory updates
are not lost behind a combined-inventory wrapper.

These are headless API/persistence tests, not an automated player/client test.
Before using a valuable save, manually verify:

1. With the default action, standing F/Interact opens a chest and CTRL + F picks
   it up. Switch to Crouch + Secondary: F opens it in both stances and CTRL +
   right-click picks it up. Neither action picks up chests without crouching.
2. Test pickup empty-handed and while holding a block/tool: move a
   filled small chest into inventory; placement restores every item and quantity.
3. Repeat for a large chest, interacting with both its main and filler blocks.
4. A full inventory prevents Inventory-mode pickup; an open chest or denied
   break permission prevents pickup in either mode.
5. Save/reload while holding a filled chest, then place and open it.
6. Check placement next to another chest and your server's protection mods.
7. Confirm the green-badged icon and hover contents preview for filled chests,
   and the normal icon/name for empty ones. Try more than three occupied slots.
8. Aim at a chest within five blocks while standing and crouching: check the
   pickup hint sits beneath the normal open hint at your resolution/UI scale,
   with native hotkeys and no extra background panel. It must show both Crouch
   and the selected action in either stance, but only pick up while crouching.
   Look away, move out of range and pick up the chest to check the hint hides.
   Rebind Crouch, Interact and Secondary, including a keyboard Secondary binding,
   and confirm labels/icons follow the selected bindings.
9. Open `/pickupchests` without operator permissions, select each combination,
   close/reopen the panel and reconnect/restart the world: your settings should
   persist independently from another player's choices.
10. Select Carry in hands, including with a full inventory. Pick up a filled
   small/large chest, try collecting ordinary ground loot and carryable dropped
   blocks, using tools, throwing/dropping items and picking up another chest.
   These must be blocked without losing ground loot or altering your inventory.
   Place it in valid space: contents must be restored and loot collection
   must resume. Invalid/protected placement must leave the chest in your hands.
11. On a disposable save, die or disconnect while carrying: recover the native
   dropped chest and verify every item, with no duplicate chest left behind.
   Also check normal world shutdown/restart and world travel while carrying.
