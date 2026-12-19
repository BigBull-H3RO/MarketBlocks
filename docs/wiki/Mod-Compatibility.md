# Mod Compatibility & Integrations

Built-in integrations in **MarketBlocks**.

---

## Minimaps & Waypoints

### JourneyMap
- **Map Markers**: Trade Stands, Market Crates, and linked Marketplace hubs appear as map markers and update automatically on placement, rename, or removal.
- **Waypoints**: Clicking `[Waypoint]` in `/mb search` or shop coordinates in the Trade Book adds a JourneyMap waypoint.
- **Config**: `enableJourneyMapCompat = true` in `config/marketblocks/main.toml`.

### Xaero's Minimap & Worldmap
- **Chat Waypoints**: Clicking `[Waypoint]` in `/mb search` or shop coordinates in the Trade Book outputs a clickable Xaero waypoint link in chat.
- **Config**: `enableXaerosCompat = true` in `config/marketblocks/main.toml`.

### Without Map Mods
- Prints formatted `X, Y, Z` coordinates and dimension in chat.

---

## Recipe Viewers (JEI / REI / EMI)

- Registers shop side tabs and Marketplace category/navigation tabs as GUI exclusion areas so recipe overlays do not cover buttons.

---

## Jade

Configured in `config/marketblocks/main.toml` via `enableJadeCompat = true`:
- **Shops (Trade Stand & Market Crate)**: Displays status (`Open`, `Closed`, `Admin Shop`), shop name, owner, active offer items, and stock warnings (`Out of Stock`, `Output Full`).
- **Wandering Shop Traders**: Optionally displays the trader's remaining coin budget when `enableJadeTraderBudget = true` (default `false`).

---

## Land Claiming

### FTB Chunks
- Supported out of the box via the `ftbchunks:interact_whitelist` block tag (`trade_stand`, `trade_stand_top`, `marketcrate`). Customers can trade inside claimed chunks without extra setup.

### Open Parties and Claims (OpenPAC)
Add the shop blocks to `forcedBlockProtectionExceptionList` in `config/openpartiesandclaims-server.toml`:

```toml
forcedBlockProtectionExceptionList = [
    "interact$marketblocks:trade_stand",
    "interact$marketblocks:trade_stand_top",
    "interact$marketblocks:marketcrate"
]
```
Apply with `/openpac reload` or a server restart.
