# MarketBlocks Wiki

Documentation for **MarketBlocks** (Minecraft 1.21.1+, Fabric & NeoForge).

---

## Core Systems

### 1. Player Shops (Trade Stand & Market Crate)
Placeable shop blocks for item-to-item trading:
- **Blocks**: **Trade Stand** (2 blocks tall, floating item display) and **Market Crate** (1 block, item display inside).
- **Protection**: Explosion-resistant by default. Only the primary owner and operators in edit mode can break a shop.
- **Customization**: Shop name, ID, category, redstone output, NPC/player-skin clerk, item display settings, hopper/chest I/O, notifications, co-owners, and customer whitelist/blacklist.
- **Admin Shop Mode**: Infinite stock, voided payments, purchase limits, restock timers, dynamic demand pricing, and timed sales.
- **Guides**: [Overview](SingleOfferShop) | [Settings](SingleOfferShop-Settings) | [Admin Shops](SingleOfferShop-Admin-Shop-Mode) | [Examples](SingleOfferShop-Examples-and-Common-Setups)

### 2. Marketplace (Server Hub)
Server-wide trading GUI organized into category pages:
- **Access**: Keybind (`O` by default), `/mb marketplace`, or linked world blocks (`/mb admin marketplace link`).
- **In-Game Editor**: Operators can create pages, add/reorder/delete offers, and configure limits or dynamic pricing live in-game.
- **Guides**: [Overview](Marketplace) | [Dynamic Pricing & Limits](Marketplace-Dynamic-Pricing-and-Limits) | [JSON Guide](Marketplace-JSON-Configuration-Guide)

### 3. Trade Book
In-game handbook and live server directory item:
- **Contents**: Built-in economy/block guide, your own shops, active player/admin shops, active sales, NPC demand trends, and top sellers.
- **Guide**: [Trade Book](Trade-Book)

### 4. Trader NPCs (Wandering Shop Traders)
Autonomous Overworld buyers that visit open, stocked player shops:
- **Ranks**: **Citizen**, **Wealthy**, and **Noble**, each with configured budget ranges and price tolerances.
- **Economy**: Evaluates item values from `trader_item_values.json` and crafting recipes, with saturation-based pricing over time.
- **Guide**: [Trader NPCs](Trader-NPC)

---

## Server Reference

- [Commands & Permissions](Commands-and-Permissions): Player and operator commands (`/marketblocks`, `/mb`), edit mode, and shop protection rules.
- [Configuration Guide](Configuration-Guide): All `.toml` and `.json` files in `config/marketblocks/` and `<world>/marketblocks/`.
- [Mod Compatibility](Mod-Compatibility): JourneyMap, Xaero's Minimap/Worldmap, Jade, JEI, FTB Chunks, and OpenPAC.
