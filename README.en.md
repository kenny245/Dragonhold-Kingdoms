# Dragonhold Kingdoms · 龙冠诸国

> **World compatibility and royal court · Integration branch** — Build this branch and install one JAR. Keep Default terrain and Generate Structures enabled. Use J → Tab to open the frontier, then 4 for the court. See [new and existing worlds](source/P25.md), [governance](source/P3.md), [integration checks](source/INTEGRATION.md) and the [build guide](source/README.md). Use a complete world copy. Restore the matching world and mod together to roll back. The release links below still point to stable 1.2.2.

<img src="images/p3-lord.png" width="48%" alt="Meeting a governor in a border town"> <img src="images/p3-answer.png" width="48%" alt="The governor requested a deferral with 52 grain in store. The latest inventory shows 63, with 80 needed.">

Screenshots from isolated client checks in an upgraded world copy and a new Northwind world. A test harness accelerated the simulation and moved the observer.

[简体中文](README.md)　·　English　·　[Release 1.2.2](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.2)　·　[Report an issue](https://github.com/kenny245/Dragonhold-Kingdoms/issues)

**Who built a town in the valley while you were away?**

Dragonhold Kingdoms is a medieval single-player mod for Minecraft Java 1.18.2. In Northwind, seven neighboring realms choose land based on terrain, water and supplies. A line of tents can grow into a walled town. Ride back through the same valley a few days later and you might find a new banner above the gate.

## 1.2.2 · Walls and Livelihoods

You left a hamlet with a farm. When you return, the stone for a keep has arrived, but the road to the site is blocked. An army is approaching. What can the town count on?

**Once a site has been surveyed, only finished buildings contribute to its defense.** The farm keeps producing, builders keep their progress and the treasury waits for work to resume before paying for the next phase. Distant towns you have yet to visit keep developing as before.

- **Campaigns and history** — Both sides take their losses when soldiers fall in the same tick. Settler representatives and escorts keep their injuries and casualties across reloads. The four founding households retain their usual settlement rules.
- **Building and storage** — If a first camp cannot relocate, the same party tries again later. Crews recheck land after temporary structures are removed. Food, wood and stone have separate receipts. A change of banner still requires a handover and delivery to the depot.
- **Residents and trade** — Travelling residents keep their homes. A confirmed death in another dimension starts the vacancy timer back home. The reputation book shows when you can return and when you can trade. Merchants check prices again at purchase.
- **Save protection** — The mod preserves unreadable ledgers and pauses the actions that depend on them. A single invalid construction step leaves other towns free to build.

**Already playing?** Close Minecraft and back up the entire world folder. Replace the previous mod in `mods` with the [1.2.2 JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.2/DragonholdKingdoms-1.2.2-forge-1.18.2.jar). Skip the starter ZIP for existing worlds. The frontier ledger uses a newer format. To roll back, restore the pre-upgrade world and its matching JAR together.

Press **J → Tab** for the frontier atlas and **1 / 2 / 3** for holdings, history and campaigns. Use **J → R** for reputation and warrants.

[SHA-256 checksums](SHA256SUMS) · [Full release notes](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.2)

<details>
<summary>Armies, escorts and lost cargo</summary>

In two campaigns, defeating one extra attacker could turn a successful defense into an abandoned town. We replayed both battles from the same starting conditions. Both towns now hold.

- **Armies and battle reports** — Losses on the march carry into the siege. Reinforcements come from the original roster. Switching to Peaceful or disabling mob spawning recalls survivors and preserves casualties and expenses.
- **Builders and residents** — Clear a temporary obstruction and return to the site for work to resume. One stalled camp no longer blocks other expeditions. Returning settlers fill vacant homes gradually. Survivors keep their professions and trades. Escorts protect migrants, and local repairs no longer disable an entire capital.
- **Caravans and supplies** — Pausing departures keeps existing towns and missions running. A party can deliver only what it brings home. If one carrier dies on the return leg, **sneak and right-click the survivor with an empty hand** near the lost cargo. You have up to 30 seconds at normal speed, or until the mission ends.

</details>

<details>
<summary>Witnesses, warrants and loyalty</summary>

A scout dies outside the walls. The guards let you through the first time. When you return after a survivor has identified you at the gate, they recognize you. If nobody identified the attacker, the realm may hear only that a scout went missing.

**Press J for the atlas, R for reputation and warrants, then H for the rules.** Choose a banner to see the status of individual towns, incoming reports and your record.

- **Witnesses and pursuit.** A minor first hit can earn a warning. Serious, fatal or repeated attacks prompt intervention. Guards who only hear a cry investigate the scene. If they lose sight of you, they search the last known location and return to their posts.
- **Reputation and warrants.** Reports reach towns at different times. A warrant in one kingdom does not turn unrelated kingdoms against you. Healing residents and defending towns against raids or wild dragons can earn better prices and greater protection. Serious offenses survive a reload. The ledger explains how to make restitution.
- **Loyalty to the crown.** Your own subjects are more forgiving of mistakes. Continued abuse can slow building, drive people away, halt new expeditions and lead to rebellion. The game warns you while there is still time to restore trust.

</details>

<picture>
  <source media="(prefers-reduced-motion: reduce)" srcset="images/town.png">
  <img src="images/raising.webp" alt="In-game time-lapse of a meadow growing into the walled settlement of Maplefield" width="768">
</picture>

Maplefield · Time-lapse　[View the completed town](images/town.png) · [Watch the 1.1 frontier trailer on Bilibili](https://www.bilibili.com/video/BV1XcCDzdEf9/)

## First install and new campaigns

Use **Java 17, Minecraft Java 1.18.2 and Forge 40.3.12** in a separate instance. The in-game atlas and most narrative text are in Simplified Chinese.

| Download | Installation |
| --- | --- |
| [Dragonhold Kingdoms JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.2/DragonholdKingdoms-1.2.2-forge-1.18.2.jar) | Put the JAR in your instance's `mods` folder. Keep only one version. |
| [Northwind starter ZIP](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.2/Northwind-Starter-1.2.2.zip) | Extract into `saves`. You should have `saves/Northwind/level.dat`. |

1. If the folder name is already in use, rename the new folder before copying it. Never merge worlds.
2. Select **龙冠诸国 · 新境 / Northwind** in Singleplayer. The template starts in Survival on Normal difficulty with unexplored terrain.
3. Press **J** for the atlas and **Tab** for the frontier. Pick a banner, select a settlement and press **Enter** to track it.
4. The other seven realms act on their own. To send out your own settlers, select the leftmost orange crown and click **签发橙旗拓境令** twice to confirm. Expeditions use the simulated treasury and leave your inventory and storage alone.

**Use both downloads for the full simulation.** In a regular world, the JAR alone provides human villagers, permanent foreign settlements, patrols, witnesses and warrants. Frontier development requires the Northwind seed and world marker. GitHub's automatic source archives are not installable mods.

The starter is tiny by design. [Its generator](make_starter.py) writes just world settings and a blank marker. Minecraft generates the terrain locally from seed `-5377699103830758403`. The central Dragonhold pin marks the orange realm's home location. **Build your own capital there.** The trailer's custom player capital, 84 named residents, dragon perches, redstone gate, shaders and third-party mods are separate from these downloads.

<details>
<summary>Can the public download build the town shown here?</summary>

For the 1.1 trailer, we started a fresh playthrough using that release’s two files, without the custom capital or Ice and Fire. After the orange charter was signed, Maplefield completed all six construction stages. We counted six residents, five guards and three pioneers on site. A test tool accelerated the simulation for this check. Timing and local terrain can affect site selection, so use the frontier atlas to find your own first town.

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
| J → R → H | Open the atlas, view reputation and warrants, then read the rules. R returns to the previous page. |
| J → Tab | Switch between the original map and the frontier |
| 1 / 2 / 3 on the frontier | Holdings (拓境), history (国史), campaigns (战局) |
| Scroll or use arrow keys | Select another realm. Scroll through past events in history. |
| Select a settlement and press Enter | Track it or clear your marker. Right-click a pin for a shortcut. |

One economic turn takes roughly one minute at normal game speed. Sleeping advances the simulation. It stops when the world is closed. The map simulates distant activity without keeping distant chunks loaded. When you travel there, crews survey the actual land and build in batches. Unsuitable terrain may cause relocation. The atlas explains why a site is waiting for a clear path. Population and army figures represent the simulation.

Ice and Fire 2.1.13 and Citadel 1.11.3 are optional. With them, scribes and their lecterns integrate with the economy, and spacing rules help keep new roosts away from towns. Initial terrain generation can cause short frame drops. Direct army commands, player-issued declarations of war and treaty negotiation are outside this release.

## Contributing

**The mod source, tests, original textures, building plans, terrain inputs and generators are available under the [MIT license](LICENSE).** [Build from source](source/README.md) · [Checkpoint and test records](source/CHECKPOINTS.md)

Only 1.2.2 is maintained and distributed. Earlier source tags remain available for reference. Minecraft, Forge and third-party works retain their own licenses.

Issues and pull requests are welcome. Include the version, steps from a known starting state, expected result and actual result. Please leave out account information, private configuration and personal worlds.

This unofficial project is not affiliated with or endorsed by Mojang or Microsoft.
