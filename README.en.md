# Dragonhold Kingdoms · Living Realms

**1.4.0 development · Forge 1.20.1**　[Regional markets](docs/dev/MARKETS-1.4.0.md) · [Town plans](docs/dev/BOROUGHS-1.4.0.md) · [Daily life](docs/dev/MARKET-LIFE-1.4.0.md) · [Build and verify](source/README.md). Try the new layouts in a fresh world. The published downloads below are for 1.3.10.

[简体中文](README.md) · English · [Get 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10) · [Docs](docs/README.md) · [Checksums](SHA256SUMS) · [Report an issue](https://github.com/kenny245/Dragonhold-Kingdoms/issues) · [MIT + NO CLAUDE · MITNC-1.0](LICENSE)

**Where does the smith go after you sell him iron?**

Follow him to the workshop or call him up for half a day at the gate. When he returns, he still has his injuries, friends, purse and unfinished work. If you run into him in the street, you can trade there.

<img src="images/talk-132.png" width="49%" alt="A resident explaining the work at hand"> <img src="images/living-orders.png" width="49%" alt="Field orders in the market square">

[Campaign table](images/living-march.png) · [Royal coffer](images/living-coffer.png) · Screenshots use the custom Dragonhold world and optional shaders.

**December 26, 2026 · 1.3.10 hotfix**　Ice and Fire dragon carcasses and skeletons no longer halt construction, alarm residents or draw guard fire. Revisit a stalled town so the worksite can check for danger again. If you already installed 1.3.10, download the updated JAR under the same filename and check its [SHA-256](SHA256SUMS).

**New in 1.3.10**　Fixes `CompatMixinPlugin` loading `IafWorldRegistry` too early so Ice and Fire `SurfaceSpacing` applies cleanly, guards `Human.Shoot` against degenerate zero/NaN arrow vectors, adds `ensureCanWrite` and bounded concurrent `builtColumns` snapshots in worldgen, verifies cross-kingdom depot auto-routing isolation, and organizes documentation under [docs/](docs/README.md). [Fixes and verification](docs/releases/RELEASE-1.3.10.md)

Read your current controls in the [Dragonhold Codex](images/codex-132-en.png). Press **K** to talk, choose a numbered reply or [walk around a proposed building](images/works-132.png) before signing the order.

## Choose one build

| Minecraft Java | Forge tested | Mod | Source |
| --- | --- | --- | --- |
| 1.18.2 mainline | 40.3.12 | [Get JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.10/DragonholdKingdoms-1.3.10-forge-1.18.2.jar) | [1.18.2](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.10/source) |
| 1.20.1 port | 47.4.23 | [Get JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.10/DragonholdKingdoms-1.3.10-forge-1.20.1.jar) | [1.20.1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.10-forge-1.20.1/source) |

**Full HMCL pack:** [Forge 1.20.1 with the prebuilt Northwind starter and Amber Tide (1.3.10)](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.10/Dragonhold-Kingdoms-1.3.10-MC1.20.1-HMCL.zip). Import as a new instance; the starter world name is kept (1.3.7), but the mod is 1.3.10.

Use Java 17. Put just the matching JAR in the instance’s `mods` folder. Start with default terrain and structures enabled. Choose your seed or try Northwind, `-5377699103830758403`. Seven kingdoms expand on their own. You decide when the Orange Banner sets out. The custom Dragonhold castle and its original population require their own map. Ice and Fire and shaders are separate downloads.

**Already on a converted 1.3.x world?** Stop the game or server, back up the entire world and mods, and install 1.3.10 for the same Minecraft version on both sides. Keep the configuration and all handover ledger files, including the .page files under data. No further conversion is needed. Restore the complete pre-upgrade backup and old mod to roll back.

**Coming from 1.2.x or earlier?** Make a full backup, then unpack the [world upgrade tool](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.10/DragonholdKingdoms-1.3.10-world-upgrade.zip) and run it against a closed copy. Enter the newly converted copy and retain the original. The tool acts on documented residents and preserves the Minecraft version. Restore the complete pre-upgrade backup and old mod set to roll back. [Migration instructions](docs/guides/P5-13-HISTORY.md)

## Follow a harvest

Watch a farmer replant a field and carry wheat to a public store. Three wheat bake one loaf. Empty the store and later batches must wait. A baker who has already taken a batch can finish it.

Ask a carrier about the load, or ask a neighbour to help. They hand over the same consignment. The store credits the goods on delivery. A working smith can turn raw iron into tools. Traders each keep their own stock, funds and quotas. Trade routes and the goods at their source limit restocking.

Open **J → Economy** for stores, receipts, taxes in transit and spendable copper. Sneak and use a capital store with empty hands to deposit or withdraw coins. Place a granary near the fields yourself, or use **Build → District** to authorise a 33 × 33 area with a material budget and a list of permitted buildings.

| Action | Controls |
| --- | --- |
| Meet a resident | **K** to inspect. Right-click a shopkeeper to trade. **T** switches to conversation |
| Open the realm | **J**, then **1–8**. **Shift + J** opens the previous atlas |
| Expand or appoint local rulers | **J → Tab** or the court shortcuts |
| Delegate construction | **J → Public works** sets locations, building types and a daily budget. Off by default |
| Read court mail | **Alt + J** opens dispatches or the active hearing. Use **J → Dispatches** to manage alerts |
| Preview a blueprint | **R** rotates the plan, **F** switches views. In Walk mode, aim and press **K** to move the plan, **J** to review or **Shift + J** to leave |
| Issue orders | Form companies in Military. Tap **V** to cycle, hold to choose and return to centre to cancel |
| Lead or delegate an expedition | Open the campaign map. Declaration, muster, recall and truce are separate decisions |
| Check standing | **J → R**. Restitution requires a peaceful settlement nearby |

Guards defend civilians, remember witnessed losses and help the wounded retreat. Archers deal with creepers and wild dragons. Training, injuries and a temporary posting belong to the same person. A witnessed regicide can trigger war.

**Scope** · Designed primarily for single-player. Remote farming covers verified, reachable, irrigated open-air wheat, carrots, potatoes and beetroot on the same level. Timber and stone depend on labor, reserves and deliveries. Delegation may temporarily load a single work site and nearby chunks. Demolition still requires a visit. Long journeys use finite freight capacity and cargo records. Network, dimension and third-party mod combinations have limited coverage.

[First day](docs/guides/P5-PLAY.md#english-quick-start) · [Commerce](docs/guides/P5-COMMERCE.md) · [Remote farms](docs/guides/P5-RETURN.md) · [Army](docs/guides/P5-ARMY.md) · [Build](source/README.md) · [Release checks](docs/releases/RELEASE-1.3.10.md)

## More to explore

[Seven realms guide](docs/guides/P4-PLAY.md) · [World creation](images/p25-new.png) · [Pioneers](images/release-123-frontier.png) · [The court](images/release-123-council.png) · [Full 1.2 guide](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.2.54/README.en.md)

<details>
<summary>1.2 releases and earlier screenshots</summary>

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
- Both downloads contain the mod alone. In a regular world, visit Windsalt Market or [open a shop](docs/guides/P4-MARKET.md) near your meeting point. The showcase castle and residents require their own save. Upgrade within the same Minecraft version. Moving a world between Minecraft versions is a separate process.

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

[First journey](docs/guides/P4-PLAY.md) · [Seven capitals](docs/guides/P4-CITIES.md) · [Shops and currency](docs/guides/P4-MARKET.md) · [Dynasties and treaties](docs/guides/DYNASTIES.md) · [Northwind coordinates and checks](docs/dev/P45.md) (Chinese)

### Crown and Vassals

Your town has 100 grain. Its people need 80. You ask for 50, and the governor offers 20 now and the rest later. You can agree, insist on full payment, or ride out with wheat yourself. Your governor will remember whether you kept your word.

<img src="images/p3-lord.png" width="48%" alt="Meeting the governor of a border town"> <img src="images/p3-answer.png" width="48%" alt="A different request for more time, showing 52 grain when the request was sent, 63 now, and 80 needed">

A visit to a fief and a second request for more time. The isolated client tests used accelerated turns and assisted camera movement. Most in-game text is in Simplified Chinese.

</details>

## Contributing

**The mod source, tests, original textures, building plans, terrain inputs and generators are available under the [MITNC-1.0 license](LICENSE).** [Build from source](source/README.md) · [Checkpoint and test records](docs/releases/CHECKPOINTS.md)

The maintained release is 1.3.10 (both the 1.18.2 mainline and the 1.20.1 port). Earlier source tags remain available for reference. Minecraft, Forge and third-party works retain their own licenses.

Issues and pull requests are welcome. Include the version, steps from a known starting state, expected result and actual result. Please leave out account information, private configuration and personal worlds.

This unofficial project is not affiliated with or endorsed by Mojang or Microsoft.
