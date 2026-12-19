# Trader NPCs (Wandering Shop Traders)

**Wandering Shop Traders** are autonomous NPCs that spawn in the Overworld near open, stocked player shops, inspect displayed offers, and buy items using a generated coin budget.

![Trader NPC Overview](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/trade_npc.png)

---

## Spawning & Despawning

### Spawning Conditions
Spawning is evaluated every **1200 ticks (60 seconds)** in the Overworld when `enabled = true` in `trader.toml`, `doMobSpawning` and `doTraderSpawning` are true, and (if `preferDaytime = true`) during daytime:
- **Shop Clusters**: Considers open shops within `128` blocks of an online player, grouped into `48`-block shop clusters within `64` blocks of a player.
- **Admin Shops**: Excluded by default (`allowAdminShops = false`).
- **Spawn Chance**: Base `5%` + `1.5%` per stocked shop + `1.0%` per distinct shop category, capped at `40%`.
- **Cluster & Global Caps**:
  - Local cap per cluster: `1` (1–2 shops), `2` (3–5), `3` (6–9), `4` (10–14), `5` (15+ shops).
  - Global Overworld cap: `max(12, 6 * online players)`.
- **Placement**: Spawns `20–36` blocks from a shop and at least `24` blocks away from players. Clusters with `10+` shops have a `20%` chance to spawn an extra caravan trader nearby.

### Despawning Conditions
A trader departs when:
- They have visited their target number of shops (`1` to `maxShopsPerVisit`, default `5`).
- Their coin budget is exhausted.
- Their lifetime expires (`despawnTicks`, default `48000` ticks / 40 minutes).

Before despawning with particles, departing traders walk away until they are at least `despawnPlayerDistance` (default `36`) blocks from players.

---

## Ranks & Budgets

| Rank | Spawn Chance | Default Budget Range | Price Tolerance | Item Rules |
|---|:---:|:---:|---|---|
| **Citizen** | 70% | `32 – 128` | Pays up to ~15% above base value (`0.85` tolerance) | General everyday goods |
| **Wealthy** | 25% | `256 – 1024` | Pays up to ~5% above base value (`0.95` tolerance) | Multi-unit buys when affordable |
| **Noble** | 5% | `1024 – 8192` | Pays at or below base value (`1.0` tolerance) | Ignores items worth `< 5.0` coins and skips plain `Blocks` / `Tools` categories |

All rank budget ranges can be customized in `config/marketblocks/trader/trader.toml` (`1 Emerald = 10`, `1 Diamond = 20`, `1 Iron = 2.5` by default).

---

## Interest Categories

Each trader rolls one **Interest Category** on spawn:

| Interest Category | Matching Shop Categories |
|---|---|
| **Farmer** | Food & Potions, Blocks, Misc |
| **Alchemist** | Food & Potions, Valuables |
| **Blacksmith** | Weapons & Armor, Tools, Blocks |
| **Valuables** | Valuables |
| **General** | All categories |

- **Matching shop category**: Can spend up to **100%** of remaining budget at that shop.
- **Non-matching category**: Limited to **20%** of remaining budget (`budget * 0.20`).

---

## Shopping Behavior & Inspection

- **Nametag**: Displayed only when looking directly at the trader (`namesEnabled = true`).
- **Right-click**: Prints the trader's rank, interest category, and status message in chat (1.5s cooldown).
- **Counter Reach**: Can reach across front slabs, fences, or counters to inspect and buy from shops.
- **Purchase & Rejection**: Buys items within budget and tolerance, logs the trade in the shop's Transaction Log, and skips overpriced, closed, or empty shops.
- **Drops on Death (`[Loot]`)**: Drops rank-based loot (`dropRankLoot = true`) and a configurable fraction of carried purchased goods (`purchasedGoodsDropChancePercent = 10`, `purchasedGoodsMaxDropQuantityPercent = 25`).
- **Defense (Rage Mode)**: If `rageModeEnabled = true` and a trader carrying purchased goods drops to `<= 50%` health in combat, they retaliate.

---

## NPC Economy & Dynamic Saturation

Configured in `config/marketblocks/trader/`:
- **`trader.toml`**: Spawn, behavior, saturation, loot, and rage mode settings.
- **`trader_item_values.json`**: Explicit coin values for vanilla or modded items. Unlisted items derive their value automatically from crafting, smelting, and stonecutting recipes (+10% crafting bonus per step via `craftingBonusPerStep`).
- **`trader_blacklist.json`**: Item IDs NPCs will never buy.
- **`trader_names.json`**: Pool of trader names.

Selling large quantities of an item to NPCs increases market saturation for that item (`saturationPerUnit`), lowering NPC valuation down to `minMultiplier` (`0.25` default) until saturation decays over time (`decayRatePerHour`). Current NPC item demand trends are shown in the **Trends & Sales** section of the [Trade Book](Trade-Book).

Run `/mb admin reload` to reload all trader JSON and TOML files without restarting.
