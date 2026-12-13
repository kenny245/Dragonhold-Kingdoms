# Dragonhold Kingdoms · 龙冠诸国

[简体中文](README.md)　·　English　·　[Release 1.1.0](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.1.0)　·　[Report an issue](https://github.com/kenny245/Dragonhold-Kingdoms/issues)

**Who built a town in the valley while you were away?**

Dragonhold Kingdoms is a medieval single-player mod for Minecraft Java 1.18.2. In Northwind, seven neighboring realms choose land based on terrain, water and supplies. A line of tents can grow into a walled town. Ride back through the same valley a few days later and you might find a new banner above the gate.

<picture>
  <source media="(prefers-reduced-motion: reduce)" srcset="images/town.png">
  <img src="images/raising.webp" alt="In-game time-lapse of a meadow growing into the walled settlement of Maplefield" width="768">
</picture>

Maplefield · Time-lapse　[View the completed town](images/town.png) · [Watch the trailer on Bilibili](https://www.bilibili.com/video/BV1XcCDzdEf9/)

## Start a Northwind campaign

Use **Java 17, Minecraft Java 1.18.2 and Forge 40.3.12** in a separate instance. The in-game atlas and most narrative text are in Simplified Chinese.

| Download | Installation |
| --- | --- |
| [Dragonhold Kingdoms JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.1.0/DragonholdKingdoms-1.1.0-forge-1.18.2.jar) | Put the JAR in your instance's `mods` folder. Keep only one version. |
| [Northwind starter ZIP](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.1.0/Northwind-Starter-1.1.0.zip) | Extract into `saves`. You should have `saves/Northwind/level.dat`. |

1. If the folder name is already in use, rename the new folder before copying it. Never merge worlds.
2. Select **龙冠诸国 · 新境 / Northwind** in Singleplayer. The template starts in Survival on Normal difficulty with unexplored terrain.
3. Press **J** for the atlas and **Tab** for the frontier. Pick a banner, select a settlement and press **Enter** to track it.
4. The other seven realms act on their own. To send out your own settlers, select the leftmost orange crown and click **签发橙旗拓境令** twice to confirm. Expeditions use the simulated treasury and leave your inventory and storage alone.

**Use both downloads for the full simulation.** The JAR alone includes human villagers, permanent foreign settlements and patrols. Frontier development requires the Northwind seed and world marker. GitHub's automatic source archives are not installable mods.

The starter is tiny by design. [Its generator](make_starter.py) writes just world settings and a blank marker. Minecraft generates the terrain locally from seed `-5377699103830758403`. The central Dragonhold pin marks the orange realm's home location. **Build your own capital there.** The trailer's custom player capital, 84 named residents, dragon perches, redstone gate, shaders and third-party mods are separate from these downloads.

<details>
<summary>Can the public download build the town shown here?</summary>

We started a fresh playthrough using the two release files, without the custom capital or Ice and Fire. After the orange charter was signed, Maplefield completed all six construction stages. We counted six residents, five guards and three pioneers on site. A test tool accelerated the simulation for this check. Timing and local terrain can affect site selection, so use the frontier atlas to find your own first town.

</details>

## The frontier

- **Six construction phases.** Camps become farmsteads, workshops, villages, fortified towns and keeps. Builders lay approach roads and timber crossings where terrain permits. A mature settlement has six households and five guard posts.
- **Working town life.** Thirteen vanilla professions get distinctive clothing and accessories. Villagers retain their normal beds, jobs and trades. Children and wandering traders have their own looks.
- **A changing map.** Seven realms with a capital, village and outpost each, plus three independent factions, give you 24 permanent landmarks. Up to 28 new settlements can be founded by neighboring realms, or 32 with the orange crown enabled.
- **Border wars.** Food and manpower fund expeditions. Local casualties can change the outcome. Conquered towns change colors and garrisons. A deserted settlement can recover. Original capitals and the player's territories stay out of annexation.

![Librarian, cartographer, cleric and leatherworker](images/people.png)

## Reading the atlas

![A frontier campaign in progress](images/chart.png)

| Control | Action |
| --- | --- |
| J / Tab | Open the atlas and switch between the original map and frontier |
| 1 / 2 / 3 on the frontier | Holdings (拓境), history (国史), campaigns (战局) |
| Scroll or use arrow keys | Select another realm. Scroll through past events in history. |
| Select a settlement and press Enter | Track it or clear your marker. Right-click a pin for a shortcut. |

One economic turn takes roughly one minute at normal game speed. Sleeping advances the simulation. It stops when the world is closed. The map simulates distant activity without keeping distant chunks loaded. When you travel there, crews survey the actual land and build in batches. Unsuitable terrain may cause relocation. Player edits can halt construction. Population and army figures represent the simulation.

Ice and Fire 2.1.13 and Citadel are optional. With them, scribes and their lecterns integrate with the economy, and spacing rules help keep new roosts away from towns. Initial terrain generation can cause short frame drops. Direct army commands, player-issued declarations of war and treaty negotiation are outside this release.

This is the distribution repository for the mod and starter. The mod retains its **All Rights Reserved** notice. This unofficial project is not affiliated with or endorsed by Mojang or Microsoft.
