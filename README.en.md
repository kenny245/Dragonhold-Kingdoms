# Dragonhold Kingdoms · P5 Living Realms for Forge 1.18.2

[Play and migrate](source/P5-PLAY.md#english-quick-start) · [Evidence and limits](source/P5-ACCEPTANCE.md) · [Build](source/README.md)

Development build for an isolated profile. Create a new world or convert a complete, closed backup. Keep your original world and mod set for rollback. P5 changes persistent data and network formats. The release notes below describe the previous public version.

# Dragonhold Kingdoms · 龙冠诸国

[简体中文](README.md)　·　English　·　[Download 1.2.54](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.54)　·　[SHA-256](SHA256SUMS)　·　[Report an issue](https://github.com/kenny245/Dragonhold-Kingdoms/issues)

**Minecraft Java · Forge · Java 17 · Singleplayer**

**Who built a town in the valley while you were away?**

Seven neighboring realms choose land based on terrain, water and supplies. A line of tents can grow into a walled town. Ride back through the same valley a few days later and you might find a new banner above the gate.

## 1.2.54 · Wartime Aggro and Defenses

| Minecraft | Download | Built with | Source |
| --- | --- | --- | --- |
| 1.18.2 mainline | [Download JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.54/DragonholdKingdoms-1.2.54-forge-1.18.2.jar) | Forge 40.3.12 | [Mainline](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.54/source) |
| 1.20.1 port | [Download JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.54/DragonholdKingdoms-1.2.54-forge-1.20.1.jar) | Forge 47.4.23 | [Port branch](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1/source) |

Hostile realms now treat the rival king as an enemy on sight, garrisons defend towns against all monsters and wild dragons, and townsfolk interact naturally with Ice and Fire dragons. **All ledger formats remain unchanged for seamless upgrades from 1.2.53.**

- **Wartime hostility & campaign self-defense.** While at war (`HOSTILE`), enemy town guards intercept the player on sight without adding personal criminal debt (cleared immediately upon truce) and enemy shops refuse service. Active campaign troops (`campaign != 0`) engage hostile players and defend themselves if attacked; fighting enemy troops in wartime no longer files a personal murder warrant. Witnessed regicide automatically declares war (`Reason.REGICIDE`) and carries 4 felony debt.
- **Universal hostile-mob defense & Ice and Fire tag.** Garrison guards defend against all vanilla and modded `Enemy` / `MONSTER` mobs, wild Ice and Fire dragons, and active town attackers—while strictly sparing tamed creatures, mounts, golems, and neutral mobs, and restricting Creepers to archers only. Adds `dragonkingdoms:pioneer` to `#iceandfire:villagers` so wild dragons hunt townsfolk (and townsfolk flee) while tamed dragons stay friendly and guards stand their ground against wild dragons.
- **Justice, stealth & restitution fixes.** Paying restitution now requires approaching a peaceful town (`Advice.TOWN`), scales with blood debt (`8 + 4 × (debt - 1)`), and works for individual players on dedicated servers. Indirect attacks via tamed dragons/breath, pets, TNT, and lingering potions attribute to their owner (with light passive-pet brushes forgiven). Crimson Wolves no longer ignore mounted players, holding archers counter-fire within range, worn armor/weapons expose invisible players, and accidental guard grazes no longer grant lethal retaliation immunity.

## 1.2.53 · The Capital Market

| Minecraft | Download | Built with | Source |
| --- | --- | --- | --- |
| 1.18.2 mainline | [Download JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.53/DragonholdKingdoms-1.2.53-forge-1.18.2.jar) | Forge 40.3.12 | [Mainline](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.53/source) |
| 1.20.1 port | [Download JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.53/DragonholdKingdoms-1.2.53-forge-1.20.1.jar) | Forge 47.4.23 | [Port branch](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1/source) |

**This is a corrected reissue of 1.2.53.** If you installed the first build, download the matching JAR again and check its [SHA-256](SHA256SUMS). Back up the entire world first. The previous build cannot read the updated market ledger.

In the custom Dragonhold save, sell 16 cobblestone to a mason for 6 copper or take carrots to a farmer. Butchers buy raw meat, fletchers buy feathers and cartographers sell Route Charts. Right-click a keeper to trade or their original workstation to locate them.

- Each keeper has separate stock and buying limits. Two masons in the same town can buy independently. Changing counters, leaving town or reloading keeps each seller’s balance. Public guild orders still count deliveries across the entire town.
- The 13 vanilla professions and the optional Ice and Fire scribe have distinct catalogues. Dedicated counters retain services such as lodging, horses and coin exchange.

- Original shops open without a framed Route Chart. The keeper can leave the counter and trade without a bed while in town with their original workstation intact and claimed. Only additional cartography shops require a framed chart.
- The 1.20.1 port fixes a crash during sign placement at Windsalt Market and other settlements.
- Both downloads contain the mod alone. In a regular world, visit Windsalt Market or [open a shop](source/P4-MARKET.md) near your meeting point. The showcase castle and residents require their own save. Upgrade within the same Minecraft version. Moving a world between Minecraft versions is a separate process.

## 1.2.52 · Letters from Court

**Right-click a noble with an empty hand** to open a parchment panel alongside the world. Check their office, traits and attitude, track their fief or answer a pending petition. Open the full court for more detail.

- Oak frames and parchment panels now appear across the map, towns, court and shops. Badges flag urgent business and confirmation prompts show the remaining time.
- A registered shopkeeper can trade away from the counter inside their own town, even without a personal bed. Approach the keeper to trade. Use the counter to locate them. In an older world, visit the stall if its fixtures need verification.
- A first grant clears the former royal shortage flag. Local needs are checked again on the next turn. Newly named towns avoid repetitive syllables. Existing names stay intact.

## 1.2.51 · Trade with the shopkeeper

Right-click the shopkeeper to buy or sell. If you cannot find them, right-click the counter to see their name and coordinates. Sneak to use the block itself.

Registered residents in their own settlement no longer open vanilla trades. Ordinary villagers, wandering traders and player-built shops run by unregistered cartographers keep their usual interactions. Existing worlds retain their residents, stock, orders and coins.

## 1.2.5 · Seven Realms and Trade Routes

Before hauling wheat from Sungrain to Ironridge, check how much the workshops will buy and what they will pay. Stop at Reed Quay or Windsalt Market to restock. At Ironridge, climb the rock gallery and spend your earnings on a forged lantern.

- **New worlds.** The seven capitals and the Dragonhold meeting point are at least 5,000 blocks apart, measured between centers on the horizontal plane. Each realm has distinctive architecture, villages, outposts and frontier towns. Jadeport looks for a navigable channel. Ironridge can occupy a cliff, valley or plateau.
- **Along the way.** Three independent factions can establish up to six additional settlements where the terrain permits. Watch for hostile camps and carry supplies for the gaps.
- **Court and diplomacy.** Rulers can agree to trade pacts and truces. Treaties survive succession. The chronicles keep track of reigns and events on the frontier.

[First journey](source/P4-PLAY.md) · [Seven capitals](source/P4-CITIES.md) · [Shops and currency](source/P4-MARKET.md) · [Dynasties and treaties](source/DYNASTIES.md) · [Northwind coordinates and checks](source/P45.md) (Chinese)

### Crown and Vassals

Your town has 100 grain. Its people need 80. You ask for 50, and the governor offers 20 now and the rest later. You can agree, insist on full payment, or ride out with wheat yourself. Your governor will remember whether you kept your word.

<img src="images/p3-lord.png" width="48%" alt="Meeting the governor of a border town"> <img src="images/p3-answer.png" width="48%" alt="A different request for more time, showing 52 grain when the request was sent, 63 now, and 80 needed">

A visit to a fief and a second request for more time. The isolated client tests used accelerated turns and assisted camera movement. Most in-game text is in Simplified Chinese.

## Start with one JAR

1. Choose the JAR for your Minecraft version from the table above. Place one copy of Dragonhold Kingdoms in the instance’s `mods` folder. No starter world or extra mods are required. GitHub’s source archives are for developers.
2. In **Singleplayer → Create New World**, keep **Default** terrain and **Generate Structures** enabled. Leave the seed blank, enter your own or click **Northwind**. Click again to restore your previous choice.
3. The seven realms expand on their own. Press **J → Tab** for the frontier atlas. Select the leftmost orange crown, click **Launch Pioneers** and confirm. Select a party and press **Enter** to track it. Surveying and relocation take time. One charter is enough.
4. Press **J → Tab → 4** for the court. Review **Lords** and **Heirs**. Once a camp is established, use **Fiefs** to appoint a governor or keep direct rule. Use **Taxes** to send supplies and check receipts. Read replies and petitions marked **!** under **Orders**.

[World creation](images/p25-new.png) · [First departure](images/release-123-frontier.png) · [Navigation on other seeds](images/p25-random.png) · [Court roster](images/release-123-council.png) · [Court guide in Chinese](source/P3.md)

Northwind uses seed `-5377699103830758403` with the orange meeting point at X 0, Z −56. On other seeds, find your home marker on the atlas. Build your own capital there. The showcase castle, 84 named residents, dragon perches, redstone gate and shaders are separate.

### Upgrade an existing world

**Quit Minecraft and back up the whole world and its original mods.** Replace the previous JAR with 1.2.54 and keep your terrain settings. An active Northwind save resumes with its existing charter and progress.

In a supported survival save, open **J → Tab** in the Overworld as the host. Choose **Enable Expansion!** to start the seven realms, or **Not Now** to decide later. The orange charter is a separate decision. New border towns and roads use chunks generated after you opt in. If nearby plots are already explored, the settlers look farther afield within supply range. If there is no suitable land left, start another world for expansion.

**Start a new Default world for the new capitals and 5,000-block spacing.** Existing worlds keep their layouts, settlements and progress. They receive no retroactive relocations or extra stops. Keep the entire world `data` directory intact. See [migration notes](source/P4-MIGRATION.md).

This release uses frontier ledger 20, justice ledger 2, commercial ledger 4, shop protocol 5, accord protocol 5, royal protocol 2, frontier protocol 14 and map protocol 6. **To roll back, restore the complete pre-upgrade world with its matching mods.** [Opt-in screen](images/p25-admit.png) · [Requirements and world settings](source/P25.md)

### Ruling from the court

- **Governors and fiefs** — Right-click a governor with an empty hand to talk. Personality, past dealings and local supplies can shape a governor's reply or lead to open defiance. To give aid in person, sneak and right-click the governor with wheat in your main hand.
- **Grain and relief** — The treasury and local stores keep separate accounts. Dispatches leave your inventory and chests alone. Ration appeals survive later orders. News of recalled aid reaches the governor who was promised it. Postponing a future collection during an exemption creates no new debt.
- **Succession** — Neighboring realms can follow a designated heir, elect a new ruler or appoint a regent. A succession preserves borders. Player death, respawn and logout leave your crown and past losses in place.
- **Defenses** — A surveyed town defends itself with completed buildings. Existing districts keep producing during a construction delay. After a change of banner, workers must take custody of old cargo and deliver it before it counts.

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

<details>
<summary>Can the public download build the town shown here?</summary>

For the 1.1 trailer, we started a fresh playthrough using that release’s two files, without the custom capital or Ice and Fire. After the orange charter was signed, Maplefield completed all six construction stages. We counted six residents, five guards and three pioneers on site. A test tool accelerated the simulation for this check. Timing and local terrain can affect site selection, so use the frontier atlas to find your own first town.

</details>

## The frontier

- **Six construction phases.** Camps become farmsteads, workshops, villages, fortified towns and keeps. Builders lay approach roads and timber crossings where terrain permits. A mature settlement has six households and five guard posts.
- **Working town life.** Thirteen vanilla professions get distinctive clothing and accessories. Villagers retain their normal beds and jobs. Children and wandering traders have their own looks.
- **A changing map.** Seven realms with a capital, village and outpost each, plus three independent factions, can provide up to 30 permanent landmarks beyond Dragonhold. Up to 28 new settlements can be founded by neighboring realms, or 32 with the orange crown enabled.
- **Border wars.** Food and manpower fund expeditions. Local casualties can change the outcome. Conquered towns change colors and garrisons. A deserted settlement can recover. Original capitals and the player's territories stay out of annexation.

![Librarian, cartographer, cleric and leatherworker](images/people.png)

## Reading the atlas

![A frontier campaign in progress](images/chart.png)

| Control | Action |
| --- | --- |
| J → M → C | Locate a counter in a visited district. Right-click its keeper to trade. |
| J → G | Read market letters. Confirm the current price and quantity at the shop. |
| J → Tab → 4 → D / V | Open diplomacy or dynasties and succession at court. |
| J → R → H | Open the atlas, view reputation and warrants, then read the rules. R returns to the previous page. |
| J → Tab | Switch between the original map and the frontier |
| 1 / 2 / 3 / 4 on the frontier | Holdings (拓境), history (国史), campaigns (战局), court (王廷) |
| Scroll or use arrow keys | Select another realm. Scroll through past events in history. |
| Select a settlement and press Enter | Track it or clear your marker. Right-click a pin for a shortcut. |

One economic turn takes roughly one minute at normal game speed. Sleeping advances the simulation. It stops when the world is closed. The map simulates distant activity without keeping distant chunks loaded. When you travel there, crews survey the actual land and build in batches. Unsuitable terrain may cause relocation. The atlas explains why a site is waiting for a clear path. Population and army figures represent the simulation.

## Compatibility

Full frontier play requires a Default Overworld with Generate Structures enabled. Superflat, single-biome worlds, other noise presets and custom world heights are outside the supported range. Turning off structures also disables new permanent outposts. The original Silver Tide capital stays as it was.

Earlier 1.18.2 builds were tested with Terralith 2.2.6 with Cristel Lib 1.0.0, Biomes O’ Plenty 16.0.0.134 with TerraBlender 1.2.0.126, and Regions Unexplored 0.4.1_1 with the same TerraBlender version, each in a separate world. These checks were not repeated for the release build. See [terrain notes](source/P4-TERRAIN.md), [versions and settings](source/P25.md) and [construction, delivery and reload checks](source/INTEGRATION.md). Mixed terrain packs, switching generators mid-save and multiplayer servers remain untested.

The 1.18.2 build supports optional integration with Ice and Fire 2.1.13 and Citadel 1.11.3. With them, scribes and their lecterns integrate with the economy, and spacing rules help keep new roosts away from towns. Initial terrain generation can cause short frame drops. Press **D** at court to negotiate trade and truces or break a pact with an embargo. Direct army commands and unrestricted declarations of war remain unavailable.

## Contributing

**The mod source, tests, original textures, building plans, terrain inputs and generators are available under the [MIT license](LICENSE).** [Build from source](source/README.md) · [Checkpoint and test records](source/CHECKPOINTS.md)

The maintained release is 1.2.54. Earlier source tags remain available for reference. Minecraft, Forge and third-party works retain their own licenses.

Issues and pull requests are welcome. Include the version, steps from a known starting state, expected result and actual result. Please leave out account information, private configuration and personal worlds.

This unofficial project is not affiliated with or endorsed by Mojang or Microsoft.
