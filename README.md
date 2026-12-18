<p align="center">
  <img src="docs/assets/icon.png" alt="MarketBlocks Logo" width="220">
</p>

<div align="center">

# MarketBlocks

**Player Shops, Server Marketplace & Trader NPCs for Minecraft**

[![Minecraft Versions](https://img.shields.io/badge/Minecraft-1.21.x%20|%2026.1.2%20|%2026.2%20|%2026.3%20|%2026.4-brightgreen.svg?style=flat&logo=minecraft)](https://www.curseforge.com/minecraft/mc-mods/marketblocks)&nbsp;
[![NeoForge](https://img.shields.io/badge/Modloader-NeoForge-e06522.svg?style=flat)](https://neoforged.net/)[![Fabric](https://img.shields.io/badge/%20-Fabric-dbb68a.svg?style=flat&logo=fabric)](https://fabricmc.net/)&nbsp;
[![Wiki](https://img.shields.io/badge/Documentation-GitHub_Wiki-blue.svg?style=flat&logo=github)](https://github.com/BigBull-H3RO/MarketBlocks/wiki)&nbsp;
[![License: MIT & Custom Assets](https://img.shields.io/badge/License-MIT_%26_Custom_Assets-0280ff.svg?style=flat)](https://github.com/BigBull-H3RO/MarketBlocks/blob/main/LICENSE)&nbsp;
[![CurseForge](https://cf.way2muchnoise.eu/1713762.svg)](https://www.curseforge.com/minecraft/mc-mods/marketblocks)&nbsp;
[![Modrinth](https://img.shields.io/modrinth/dt/apfBVEsm?logo=modrinth&label=&suffix=%20&style=flat&color=242629&labelColor=5ca424&logoColor=1c1c1c)](https://modrinth.com/mod/marketblocks)

</div>

---

**MarketBlocks** is a multi-loader Minecraft mod (**Fabric** & **NeoForge**) that adds physical player and admin shop blocks, a server-wide Marketplace GUI, an interactive Trade Book, and autonomous Wandering Shop Traders.

---

## Features

### Physical Player & Admin Shops (Trade Stand & Market Crate)

<p align="center">
  <img src="docs/assets/screenshots/player_shops.png" alt="MarketBlocks Player Shops" width="850">
</p>

- **Two Shop Blocks**: **Trade Stand** (2-block showcase counter) and **Market Crate** (1-block crate with stacked/scattered item displays and optional dynamic fill scaling).
- **2-to-1 Item Trades & Bulk Buy**: Up to 2 payment items per offer; hold **Shift** while clicking the result slot to buy in bulk.
- **Custom Visual Clerks**: Optional Villager clerk (15 professions) or player skin behind the shop counter.
- **Protection & Access Control**: Bedrock-level default blast resistance, owner/co-owner permissions (up to 10 co-owners), customer Whitelist/Blacklist, 100-entry transaction log, and optional hopper/chest I/O (`enableChestExtension`).
- **Admin Shop Mode**: Operators in edit mode (`/mb admin editmode true`) can switch shops to Admin Shops with infinite stock, voided payments, daily/stock purchase limits, restock timers, dynamic demand pricing, and timed sales.

### Central Server Marketplace

<p align="center">
  <img src="docs/assets/screenshots/marketplace_gui.png" alt="Marketplace GUI" width="850">
</p>

- **Access**: Keybind **`O`** (rebindable), `/mb marketplace`, or right-clicking blocks linked with `/mb admin marketplace link`.
- **In-Game Editor**: Create, rename, and delete category pages, add or reorder offers, and configure limits or pricing live in the GUI.
- **Purchase Limits & Restocks**: Per-player or global daily limits (`MINECRAFT_DAY` or `REAL_DAY` reset), stock limits, and configurable restock amounts.
- **Dynamic Demand Pricing**: Price multipliers step up with demand and rapid-purchase temperature, then cool down over time.
- **Timed Sales**: Schedule temporary discounts or surcharges on Marketplace offers and Admin Shops via `/mb admin sale`.

### Trade Book

- Interactive guidebook and live server shop directory (`giveTradeBookOnFirstJoin = true`).
- **Sections**: Guide, My Shops, Player Shops (including Admin Shops with star icon), Trends & Sales, and Top Sellers.
- Clickable coordinates create map waypoints or teleport to shops (if `enableTeleport = true`).

### Wandering Shop Traders (NPCs)

<p align="center">
  <img src="docs/assets/screenshots/trade_npc.png" alt="Autonomous Trader NPC" width="850">
</p>

- **Cluster Spawning**: Spawn in the Overworld near active shop clusters and visit multiple stands per tour, including across slabs and counters.
- **Ranks & Budgets**: **Citizen**, **Wealthy**, and **Noble** ranks with configurable coin budgets, price tolerances, rank loot, and carried-goods drops.
- **Valuation & Saturation**: Values items via `trader_item_values.json` and crafting/smelting/stonecutting recipes, tracking supply-and-demand saturation over time.

---

## Mod Compatibility

- **JourneyMap & Xaero's Maps**: Real-time JourneyMap markers and clickable chat waypoints via `/mb search <item>` and the Trade Book.
- **Jade**: Shop status, owner, offer, stock warnings, and optional trader coin budget (`enableJadeTraderBudget`).
- **JEI / REI / EMI**: Registers shop and Marketplace tabs as GUI exclusion areas.
- **FTB Chunks & OpenPAC**: Supports trading inside claimed chunks (`ftbchunks:interact_whitelist` / `forcedBlockProtectionExceptionList`).

---

## Quick Commands

All `/marketblocks` commands support the **`/mb`** alias:

| Command | Alias | Description |
|---|---|---|
| `/marketblocks marketplace` | `/mb marketplace` | Opens the Marketplace GUI (Default keybind: `O`). |
| `/marketblocks search <item> [page]` | `/mb search <item>` | Lists shops and linked marketplaces selling `<item>`. |
| `/marketblocks stats` | `/mb stats` | Displays Top 10 shops and Marketplace offers by sales. |

Operator commands (`/mb admin editmode`, `reload`, `resetlimits`, `marketplace link/unlink`, `sale`) are documented in the [Commands & Permissions Wiki](https://github.com/BigBull-H3RO/MarketBlocks/wiki/Commands-and-Permissions).

---

## Configuration

Configs are stored under `config/marketblocks/`:

- **`main.toml`**: First-join Trade Book, teleport permissions (`enableTeleport`, `teleportRequiresOp`), `enableSales`, and integration toggles.
- **`client.toml`**: Client rendering toggle (`enableShopItemRendering`) and GUI limit/price badges.
- **`marketplace.toml`**: `enableMarketplace`, `dailyResetMode`, notifications, and `[DemandPricing]` curve parameters.
- **`singleoffer/general.toml`**: Blast resistance, shop caps, `enableChestExtension`, `dailyResetMode`, `[DemandPricing]`, and GUI tab toggles.
- **`singleoffer/tradestand.toml` & `marketcrate.toml`**: Default placement settings for newly placed shops.
- **`trader/trader.toml` & `trader/*.json`**: Spawning, rank budgets, saturation, `[Loot]`, rage mode, custom item values, blacklist, and NPC names.

---

## Documentation & License

- **Wiki**: [GitHub Wiki](https://github.com/BigBull-H3RO/MarketBlocks/wiki)
- **Issues**: [GitHub Issue Tracker](https://github.com/BigBull-H3RO/MarketBlocks/issues)
- **License** ([`LICENSE`](LICENSE)): Source code is **MIT**; assets (textures, models, branding) are **All Rights Reserved** by BigBull-H3RO.
