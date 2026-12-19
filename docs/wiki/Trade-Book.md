# Trade Book

The **Trade Book** is an interactive guidebook and live server shop directory. Players receive one automatically on first join if `giveTradeBookOnFirstJoin = true` in `config/marketblocks/main.toml`, or can craft it at a Crafting Table.

![Trade Book Recipe](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/trade_book_recipe.png)

---

## Book Sections

Right-clicking with the Trade Book fetches current server data and builds a clickable Table of Contents:

| Section | Contents |
|---|---|
| **Guide** | Built-in explanation of the economy, Trade Stands, and Market Crates. |
| **My Shops** | All shops owned by you, with status, stock, and offer details. |
| **Player Shops** | All open shops on the server that currently have an active offer (including Admin Shops, marked with a gold star icon instead of a player head). |
| **Trends & Sales** | Active timed sales on Marketplace offers and Admin Shops, plus current NPC item demand trends. |
| **Top Sellers** | Leaderboard of open shops ranked by total sales volume. |

---

## Interactive Actions

- **Table of Contents**: Click any section entry or page number to jump directly to that section.
- **Waypoints & Teleport**: Click shop coordinates in **My Shops**, **Player Shops**, or **Active Sales** to create a map waypoint (JourneyMap / Xaero's) or teleport to the shop (when `enableTeleport = true` in `main.toml`).

---

## Config Visibility Rules

The **Trends & Sales** section adapts automatically to server configuration:
- **Both enabled** (`enableSales = true` and Trader NPC spawning + dynamic pricing enabled): Shows **Trends & Sales** with both Active Sales and NPC Trends.
- **Only sales enabled**: Shows **Active Sales** only.
- **Only NPC dynamic pricing enabled**: Shows **NPC Trends** only.
- **Both disabled**: The section is hidden from the Trade Book.
