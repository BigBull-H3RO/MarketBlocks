# Configuration Guide

Config files live under `config/marketblocks/` in your instance directory, and Marketplace data lives under `<world>/marketblocks/`.

Run `/mb admin reload` in-game to reload all TOML configs, `marketplace.json`, and Trader JSON files without restarting.

---

## Directory Structure

```
config/marketblocks/
├── main.toml                       (Teleport, Trade Book, sales toggle, integrations)
├── client.toml                     (Client rendering & economy overlay badges)
├── marketplace.toml                (Marketplace toggle, reset mode, demand curve, notifications)
├── marketplace_default.json        (Optional default Marketplace template for new worlds)
├── trader/
│   ├── trader.toml                 (Trader NPC spawning, budgets, saturation, loot, rage mode)
│   ├── trader_item_values.json     (Custom item coin values)
│   ├── trader_blacklist.json       (Items NPCs never buy)
│   └── trader_names.json           (Name pool for Trader NPCs)
└── singleoffer/
    ├── general.toml                (Shop limits, blast resistance, I/O, demand curve, tabs)
    ├── tradestand.toml             (Default settings for newly placed Trade Stands)
    └── marketcrate.toml            (Default settings for newly placed Market Crates)
```

---

## 1. Global Settings (`main.toml`)

### `[General Settings]`
| Key | Default | Description |
|---|---|---|
| `giveTradeBookOnFirstJoin` | `true` | Gives players a Trade Book on first join. |
| `enableTeleport` | `false` | Enables `[TP]` teleport links in `/mb search` and the Trade Book. |
| `teleportRequiresOp` | `false` | When `enableTeleport = true`, restricts teleporting to OP level 2. |
| `showShopIdWithName` | `true` | Shows shop ID alongside shop names (e.g. `My Shop (#A1F2)`). |
| `enableSales` | `true` | Enables promotional sales for Marketplace offers and Admin Shops, and shows sales in the Trade Book. |
| `freezeDynamicPricingDuringSale` | `false` | `false`: starting a sale resets dynamic pricing to `1.0x` and pauses it until the sale ends. `true`: freezes dynamic pricing during a sale and resumes from the same level afterwards. |

### `[Integrations]`
| Key | Default | Description |
|---|---|---|
| `enableXaerosCompat` | `true` | Xaero's Minimap/Worldmap chat waypoint links. |
| `enableJourneyMapCompat` | `true` | JourneyMap waypoints and live map markers. |
| `enableJadeCompat` | `true` | Jade tooltips on shops and Trader NPCs. |
| `enableJadeTraderBudget` | `false` | Shows Trader NPC remaining coin budget in Jade tooltips. |

---

## 2. Central Marketplace (`marketplace.toml`)

### `[General]`
| Key | Default | Description |
|---|---|---|
| `enableMarketplace` | `true` | Master toggle for the Marketplace GUI, hotkey, command, and Trade Book section. |
| `dailyResetMode` | `MINECRAFT_DAY` | `MINECRAFT_DAY` (every 24000 `dayTime` ticks) or `REAL_DAY` (24h UTC midnight). |

### `[Notifications]`
| Key | Default | Description |
|---|---|---|
| `showFirstJoinHint` | `true` | Sends a one-time chat hint with the Marketplace keybind on first join. |
| `buyerChatMessage` | `true` | Sends a private purchase confirmation to the buyer. |
| `broadcastPurchaseToAll` | `false` | Broadcasts Marketplace purchases to all online players. |

### `[DemandPricing]`
| Key | Default | Range | Description |
|---|---|---|---|
| `baseTradesToMax` | `300` | `1–100000` | Base purchases to reach max price from neutral (`1.0x`) at `NORMAL` volatility (`SLOW`: `2x`, `FAST`: `0.5x`). |
| `baseDaysToMin` | `24.0` | `0.1–10000.0` | Minecraft days without purchases to cool from neutral (`1.0x`) to min price at `NORMAL` (`SLOW`: `2x`, `FAST`: `0.5x`). |
| `temperatureMaxBoost` | `4.0` | `1.0–20.0` | Max price-rise acceleration at 100% rapid-purchase temperature (`1.0` disables boost). |
| `temperatureCooldownSeconds` | `120` | `1–86400` | Real-time seconds for temperature to cool from 100% back to 0%. |
| `temperatureTradesToMax` | `20` | `1–10000` | Consecutive purchases to heat temperature from 0% to 100% at `NORMAL` (`SLOW`: `1.5x`, `FAST`: `0.6x`). |

---

## 3. Player & Admin Shops (`singleoffer/general.toml`)

### `[ShopMechanics]`
| Key | Default | Description |
|---|---|---|
| `shopBlastResistance` | `3600000.0` | Explosion resistance of shop blocks (`3.0` to `3600000.0`). |
| `maxShopsPerPlayer` | `10` | Max active shops per player in Survival (`-1` for unlimited). |
| `maxCoOwnersPerShop` | `10` | Max co-owners per shop (`0–100`). |
| `enableChestExtension` | `false` | Enables adjacent chest Auto-I/O and shows the I/O tab in shop settings. |
| `chestIoInterval` | `20` | Ticks between adjacent chest I/O transfers. |
| `enableOutputWarning` | `true` | Shows warning icon when output storage nears capacity. |
| `outputWarningPercent` | `90` | Percentage threshold for output-full warnings (`1–100`). |
| `notificationCooldownTicks` | `1200` | Minimum ticks between repeated out-of-stock / output-full alerts. |
| `dailyResetMode` | `MINECRAFT_DAY` | `MINECRAFT_DAY` or `REAL_DAY` for Admin Shop daily limits. |

### `[Notifications]` & `[Tabs]`
- `[Notifications]`: `buyerChatMessage` (`true`), `broadcastPurchaseToAll` (`false`).
- `[Tabs]`: Globally enable or hide shop setting tabs: `villager` (`true`), `visuals` (`true`), `notifications` (`true`).

### `[DemandPricing]`
Uses the same 5 tuning keys (`baseTradesToMax`, `baseDaysToMin`, `temperatureMaxBoost`, `temperatureCooldownSeconds`, `temperatureTradesToMax`) as `marketplace.toml` for Admin Shops with dynamic pricing enabled.

---

## 4. Block Placement Defaults (`tradestand.toml` & `marketcrate.toml`)

Applied when placing a new shop block. If a settings tab is disabled in `general.toml`, these values act as server defaults.

### Shared Sections (`[General]`, `[Villager]`, `[IO]`, `[Notifications]`)
| Section | Keys & Defaults |
|---|---|
| `[General]` | `emitRedstone = false`, `purchaseSound = true`, `isClosed = false` |
| `[Villager]` | `enabled = false`, `profession = NONE`, `purchaseParticles = true`, `purchaseSounds = true`, `paymentSlotSounds = false`, `usePlayerSkin = false` |
| `[IO]` | `redstoneControl = IGNORED`, `allowIo = false`, `autoIo = false` |
| `[Notifications]` | `notifyPurchase = true`, `notifyOutOfStock = true`, `notifyOutputFull = true`, `notifyCoOwners = false` |

### `[Visuals]`
| Key | Trade Stand Default | Market Crate Default | Notes |
|---|:---:|:---:|---|
| `visible` | `true` | `true` | Toggle 3D item rendering. |
| `fullbright` | `false` | `false` | Max light level. |
| `scale` | `1.0` | `1.0` | Range `0.5–1.5`. |
| `speed` | `0.75` | — | Rotation speed (`0.0–1.5`). |
| `heightOffset` | `0.0` | — | Vertical offset (`-0.25` to `0.25`). |
| `bobbing` | `false` | — | Floating up/down motion. |
| `itemCount` | — | `1` | Rendered items (`1–99`). |
| `layoutMode` | — | `STACKED` | `STACKED` or `SCATTERED`. |
| `dynamicFill` | — | `false` | Scales count with remaining stock. |
| `rotation` | — | `0.0` | Base angle (`0.0–360.0`). |
| `spacingXZ` | — | `0.0` | Horizontal spacing (`-0.25` to `0.25` in config). |
| `spacingY` | — | `0.0` | Vertical spacing (`0.0–2.0`). |
| `chaosRotation` | — | `0.0` | Random angle jitter (`0.0–1.0`). |

---

## 5. Trader NPCs (`trader/`)

### `trader.toml`
| Section | Keys & Defaults |
|---|---|
| `[Spawning]` | `enabled = true`, `preferDaytime = true` |
| `[Behavior]` | `despawnTicks = 48000`, `despawnPlayerDistance = 36`, `maxShopsPerVisit = 5`, `citizenMinBudget = 32`, `citizenMaxBudget = 128`, `wealthyMinBudget = 256`, `wealthyMaxBudget = 1024`, `nobleMinBudget = 1024`, `nobleMaxBudget = 8192`, `allowAdminShops = false`, `namesEnabled = true` |
| `[DynamicPricing]` | `enabled = true`, `decayRatePerHour = 0.05`, `minMultiplier = 0.25`, `saturationPerUnit = 0.005`, `craftingBonusPerStep = 0.10` |
| `[EasterEggs]` | `rageModeEnabled = true` |
| `[Loot]` | `dropRankLoot = true`, `purchasedGoodsDropChancePercent = 10`, `purchasedGoodsMaxDropQuantityPercent = 25` |

### JSON Data Files
- **`trader_item_values.json`**: Base coin values per item ID (e.g. `"minecraft:diamond": 15.0`). Unlisted items calculate automatically from recipes + `craftingBonusPerStep`.
- **`trader_blacklist.json`**: Array of item IDs that NPCs never buy.
- **`trader_names.json`**: Array of possible NPC names.

---

## 6. Client Settings (`client.toml`)

| Section | Key | Default | Description |
|---|---|---|---|
| `[Rendering]` | `enableShopItemRendering` | `true` | Master toggle for 3D shop item rendering (disable to improve FPS). |
| `[Interface]` | `showShopLimitBars` | `true` | Vertical daily/stock/restock bars in Admin Shops. |
| `[Interface]` | `showShopPriceFactor` | `true` | Dynamic price multiplier badge in Admin Shops. |
| `[Interface]` | `showMarketplaceLimitBars` | `true` | Vertical daily/stock/restock bars in Marketplace GUI. |
| `[Interface]` | `showMarketplacePriceFactor` | `true` | Dynamic price multiplier badge in Marketplace GUI. |

---

## 7. World Data (`<world>/marketblocks/`)

- **`marketplace.json`**: Active Marketplace category pages, offers, limits, pricing, and runtime state (seeded from `config/marketblocks/marketplace_default.json` on first world load if present).
- **`marketplace.json.bak`**: Automatic backup created before each overwrite.
