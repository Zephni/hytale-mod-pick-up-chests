# CurseForge submission

## Project fields

- **Game:** Hytale
- **Name:** Pick Up Chests & Stuff (slug stays `pick-up-chests`)
- **Author:** MugHeadStudios
- **Summary:** Pick up chests, barrels, crates and workstations with their contents and upgrades intact. Crouch + F to lift, right-click to place. Server toggles for each type.
- **License:** All Rights Reserved
- **Third-party distribution:** Allowed through CurseForge, for compatible launchers and clients.
- **Project type:** Mods (server plugin with included assets)
- **Category:** Quality of Life
- **Logo:** [icon.png](icon.png) (400 x 400 PNG; use the full square when cropping)
- **Gallery:** Screenshots are managed directly in [CurseForge Media](https://authors.curseforge.com/#/projects/1761154/media), not stored in Git.
- **Gallery title:** Carry a chest without emptying it
- **Gallery caption:** Carry a chest, container or station in your hands, then release crouch and use Secondary to place it with its contents intact.
- **Gallery video:** [Pick Up Chests - Gameplay Demo](https://www.youtube.com/watch?v=d01ba2S56XA)
- **Source:** https://github.com/Zephni/hytale-mod-pick-up-chests
- **Issues:** https://github.com/Zephni/hytale-mod-pick-up-chests/issues

## Description

Move your stuff without emptying it first.

**Pick Up Chests & Stuff** lets you crouch and interact with a closed chest,
barrel, crate, workbench, furnace or other station to lift it with everything
still inside. Carry it to its new home, release crouch, and use Secondary to
place it down.

### Options

To open your personal options, use `/pickupchests`:

| Option Name | Option Values |
| --- | --- |
| Pick up controls | Ctrl + F / Ctrl + Right Click |
| Pick up mode | Hold in hands / Inventory |
| Pickup types | Toggle each type for yourself |

In **Pickup types**, personal choices apply only to you and cannot override
server restrictions. The single-player owner and players with the
`pickupchests.settings.server` permission can also use the **Server** tab to
change the rules for everyone. Server changes apply and save immediately.

Server owners can also edit `PickUpSettings.json` in the mod's data folder
(`mods/MugHeadStudios_PickUpChests/`) while the server is stopped:

| Setting | What it covers | Default |
| --- | --- | --- |
| `VanillaChests` | Hytale's chests, including stolen Goblin chests | On |
| `VanillaStorage` | Hytale's barrels, crates and other storage | On |
| `ModStorage` | Storage from other mods | On |
| `VanillaStations` | Workbench, furnace, campfire and other Hytale benches | On |
| `ModStations` | Benches from other mods | On |
| `BlockedIds` | Item or block ids that can never be picked up | Empty |

File edits apply when the server restarts. Turning a type off only stops new
pickups; anything already picked up can still be placed.

### Gameplay video

<iframe src="https://www.youtube.com/embed/d01ba2S56XA" width="560" height="314" allowfullscreen="allowfullscreen"></iframe>

[Watch the gameplay demo on YouTube](https://www.youtube.com/watch?v=d01ba2S56XA).

You can also watch it in this project's Gallery tab.

### Features

- **Chests, barrels, crates and other storage:** Anything that uses Hytale's
  standard item container, including storage added by other mods that use it.
- **Workstations:** Workbench, furnace, campfire and the other benches keep
  their upgrade tier, upgrade materials and processing data. Benches from other
  mods that use Hytale's standard bench component work too.
- **Carry in your hands:** The default mode carries one block using Hytale's
  native placement preview, even when your inventory is full.
- **Keeps contents:** Everything stored inside stays there while you carry the
  block and after you place it again.
- **Optional inventory mode:** Store picked-up blocks in free inventory slots.
  Filled containers get a contents badge and a tooltip preview.
- **Personal settings:** Use `/pickupchests` to choose your carry mode,
  pickup action and enabled pickup types. No operator permission needed.
- **Server toggles:** Switch chests, storage and stations on or off separately,
  for vanilla and modded blocks, and block specific ids.
- **Native controls:** Follows your rebound Hytale actions. Default pickup is
  **CTRL + F**; default placement is **right-click after releasing crouch**.

It skips one-hit loot barrels, Goblin coffers, dungeon puzzle benches and similar
props that aren't meant to be moved. Mods that invent their own private inventory or bench, instead of
Hytale's standard components, will not be picked up.

### Coming from Pick Up Stations?

Pick Up Stations is now part of this mod. Remove Pick Up Stations and your
stations work here, including ones you picked up with it. Its
`StationSupport.json` settings are imported on first start. If you keep both
installed, Pick Up Stations keeps handling stations and the server log says so.

### Controls

With Hytale's default key bindings:

| Action | Controls |
| --- | --- |
| Pick up a closed chest, container or station | Hold **CTRL** (Crouch) and press **F** (Interact). |
| Place what you are carrying | **Release CTRL**, aim at a valid location, then **right-click** (Secondary). |
| Open it normally | Press **F** without crouching. |
| Change your personal settings | Enter **`/pickupchests`** in chat. |

In `/pickupchests`, you can switch pickup to **Crouch + Secondary**
(**CTRL + right-click** by default). With that option selected, **F** opens
chests and stations even while crouching.

You can also choose **Inventory** mode. Pick up the block using your selected
gesture, then select its item in your hotbar and place it normally.

Rebound keys work too: the mod follows Hytale's **Crouch**, **Interact**, and
**Secondary** actions rather than hard-coding these keys.

### Installation

Requires **Hytale 0.7.x, or 0.8 (0.8.0-pre.7 or later)**. Dedicated servers also require **Java 25**.

For single-player, put the release JAR in your Hytale `UserData\Mods` folder
and enable PickUpChests in the world's mod list. On Windows, this is normally
`%APPDATA%\Hytale\UserData\Mods`. Remove any older Pick Up Chests JAR first.

For a dedicated server, stop the server, put the JAR in its `mods` folder,
and restart. Players do not need a separate client plugin; the included assets
are supplied by the server.

### Before moving valuable things

- Back up your world and test the mod on a disposable save first.
- Close the chest or station before picking it up, and stay within five blocks.
- Put down what you are carrying before changing settings or logging out. Death
  or disconnect drops it into the world using native handling; normal despawn
  rules apply.
- While carrying in your hands, collecting items and using tools are blocked
  until you place it.
- **Place everything you picked up before uninstalling this mod.**
- Protection systems must implement Hytale's block break event;
  compatibility with custom protection mods needs testing.

By **MugHeadStudios**. Not affiliated with or endorsed by Hytale.

## Release files

CurseForge's Game version field is single-select and it rejects byte-identical
files, so each release (currently 1.2.1) ships as two JARs built from the same code. They differ only in
the manifest `Description`, which names the target (`Build for Hytale 0.7.` or
`Build for Hytale 0.8.`). Both declare the same `ServerVersion` range and run on
Hytale 0.7.x and 0.8.0-pre.7 or later; pick whichever matches your game.

| File | Game version tag | Display name |
| --- | --- | --- |
| `PickUpChestsAndStuff-1.2.1-hytale0.7.jar` | `0.7` | Pick Up Chests & Stuff 1.2.1 (Hytale 0.7) |
| `PickUpChestsAndStuff-1.2.1-hytale0.8.jar` | `0.8` (or the latest 0.8 pre-release tag) | Pick Up Chests & Stuff 1.2.1 (Hytale 0.8) |

Make them with `tools/make-release-variants.sh build/PickUpChestsAndStuff-1.2.1.jar OUTDIR`
after a tested build. Never upload the test JAR.

- **Release type:** Release
- **Dependencies:** No external mod dependencies. If Pick Up Stations is installed
  it is detected and keeps handling workstations.

### Changelog

**1.2.1**

- Fixed: with another carry or pickup mod installed, Crouch + Interact could show
  "You cannot pick up that ... here" while the other mod took the block. Pick Up Chests &
  Stuff no longer sends a fake "use block" event when lifting, so other mods are not
  triggered by it. Claims and protected areas are still respected.
- Messages now name the actual block (for example "Crude Chest" or "Workbench") and
  say why a pickup was refused: turned off in server or personal settings, on the
  server's blocked list, protected, or taken by another mod.
- Personal pickup toggles in `/pickupchests` (Personal / Server pages).

**1.2.0**

- Renamed to Pick Up Chests & Stuff.
- Workstations are now included (the Pick Up Stations mod is folded in): workbench,
  furnace, campfire and the other benches, keeping their upgrade tier, upgrade
  materials and processing data. Benches from other mods that use Hytale's
  standard bench component work too.
- New server file `PickUpSettings.json` with a toggle for each type: vanilla chests,
  vanilla storage, mod storage, vanilla stations and mod stations, plus `BlockedIds`.
  Everything is on by default.
- Settings from `ContainerSupport.json` (1.1.0) and Pick Up Stations'
  `StationSupport.json` are imported automatically on first start.
- If Pick Up Stations is still installed, workstations are left to it and the
  server log says so.
- Items picked up with 1.1.0 or with Pick Up Stations still place normally.
- Hints and chat messages say "chest", "container" or "station".

**1.1.0**

- Pick up barrels, crates, and other storage that uses Hytale's standard item
  container, including storage from other mods.
- Loot props, loot or stash containers, and crafting stations were skipped.
- New server file `ContainerSupport.json`: switch back to chests only, or block
  specific storage ids.
- Hints and chat messages say "container" when you lift something that is not a
  chest.
- One JAR runs on Hytale 0.7.x and on 0.8 (0.8.0-pre.7 or later).

**1.0.0**

- Pick up closed vanilla single and double chests without losing their contents.
- Carry in hands by default, with an optional inventory mode.
- Per-player carry and control settings through `/pickupchests`.
- Placement guidance and filled-chest inventory contents previews.

## Preparing and submitting

1. Use `distribution\icon.png` as the master listing artwork. It includes the
   author's manual edits; do not overwrite it with the original icon generator.
2. Run `.\build.ps1 -Test` from the repository root.
3. Sign in at https://authors.curseforge.com/ and create a Hytale project.
4. Use the fields and description above, upload the logo and gallery image,
   and select All Rights Reserved. Keep the online description in WYSIWYG mode:
   its More toolbar > Insert/edit media control inserts the YouTube player
   directly beneath the Gameplay video heading. Do not replace it with a
   Markdown-only link.
5. Obtain explicit user approval before restoring or uploading a release for
   moderation. Version 1.0.0 received that approval on 2026-10-23 at 13:37 BST.
6. Once approved by the user, select the supported game version and submit for
   moderation. Publication is not complete until CurseForge approves the project
   and file.

## Submitted project

- **Project ID:** 1761154
- **Project URL:** https://www.curseforge.com/hytale/mods/pick-up-chests
- **Author preview:** https://www.curseforge.com/hytale/mods/pick-up-chests/preview
- **Dashboard:** https://authors.curseforge.com/#/projects/1761154/files
- **Release file ID:** 9297248
- **Release publication:** Version 1.0.0 restored for review with explicit user
  approval on 2026-10-23 at 13:37 BST. Automatically publishes once approved by
  CurseForge. Future submissions still require explicit user approval.
- **Gallery:** Screenshot uploaded and titled "Carry a chest without emptying it".
- **Video:** Playable YouTube gallery entry added, with a link in the description.
  Featured Media enabled and verified after reloading (`isFeatured: true`).
  Featured Media alone did not render a player in the description preview.
  Inserted the player directly through the WYSIWYG editor's native media
  control; verified the reloaded project preview contains exactly one YouTube
  iframe for `d01ba2S56XA` with a Play video button.
- **Account:** Renamed to [MugHeadStudios](https://www.curseforge.com/members/mugheadstudios).
- **Logo:** Replaced with the author's edited artwork on 2026-10-23. The local
  master matches the supplied image; the saved 400 x 400 CurseForge logo was
  downloaded and verified pixel-for-pixel, with the full square included.
- **Verification:** Native regression tests passed, including 142 persistence
  round trips. The downloaded CurseForge release matches the tested JAR.
- **Release SHA-256:** `156F6E8782C936AEC981F2C51F0C44D1FC7A8E9B2E994B7CF5923A550C86D99E`

**Status:** Version 1.0.0 restored and submitted after final user approval on
2026-10-23. Verified CurseForge shows **Under Review** for release file 9297248.
Awaiting moderation; not yet confirmed publicly available.

**Description update:** On 2026-11-15, with user approval, the live description was
restyled to match Pick Up Stations: an Options section and table for
`/pickupchests` before the gameplay video, a Keeps contents feature, and the
Hytale 0.7.x requirement. Verified on the public page after reload.

**1.1.0 update (5 Dec 2026):** Description and file changelog updated for barrels
and other standard-component storage, plus 0.7 and 0.8 support. Upload
`build\\PickUpChests-1.1.0.jar` as a new release. Do not replace the 1.0.0 file.

**1.2.0 (prepared 5 Dec 2026, not uploaded):** Renamed to Pick Up Chests & Stuff with
stations and server toggles. Upload the two variant JARs as new files (0.7 and 0.8 tags),
update the project name, summary and description, and keep the `pick-up-chests` slug.
Needs explicit user approval before anything is uploaded or changed on CurseForge.

**1.2.1 (prepared 7 Dec 2026, not uploaded):** Fixes the "You cannot pick up that ... here"
report (LoneStar_144, 6 Dec). Upload the two 1.2.1 variant JARs as new files with the 0.7 and
0.8 tags. Needs explicit user approval before anything is uploaded or changed on CurseForge.
