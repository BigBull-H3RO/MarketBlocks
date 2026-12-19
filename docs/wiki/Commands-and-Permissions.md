# Commands & Permissions

All `/marketblocks` commands can be abbreviated with **`/mb`**.

---

## Player Commands

Available to all players without special permissions:

| Command | Alias | Description |
|---|---|---|
| `/marketblocks marketplace` | `/mb marketplace` | Opens the Marketplace GUI (requires `enableMarketplace = true`). |
| `/marketblocks search <item> [page]` | `/mb search <item> [page]` | Lists Player Shops, Admin Shops, and linked Marketplace hubs offering `<item>`. |
| `/marketblocks stats` | `/mb stats` | Shows the Top 10 Player/Admin Shops and Top 10 Marketplace offers by sales. |
| `/marketblocks stats shops` | `/mb stats shops` | Shows the Top 10 Player/Admin Shops by total sales. |
| `/marketblocks stats marketplace` | `/mb stats marketplace` | Shows the Top 10 Marketplace offers by lifetime purchases. |

### Search Result Actions
- **Hover preview**: Hovering over an entry shows the full trade offer, status (`[OPEN]` / `[CLOSED]`), and owner.
- **`[Waypoint]`**: Creates a JourneyMap or Xaero's waypoint, or prints coordinates in chat.
- **`[TP]`**: Teleports in front of the shop. Controlled in `config/marketblocks/main.toml` via `enableTeleport` (default `false`) and `teleportRequiresOp` (default `false`).

---

## Operator Commands

Requires **Operator Permission Level 2**:

```
/marketblocks admin <editmode|reload|resetlimits|marketplace|sale>
```

| Command | Description |
|---|---|
| `/mb admin editmode` | Toggles edit mode for the executing operator. |
| `/mb admin editmode <true\|false> [targets]` | Sets edit mode for yourself or target players (targets must have OP level 2). Persists across world rejoins and server restarts. |
| `/mb admin reload` | Reloads all TOML configs (and syncs them to clients), `marketplace.json`, and Trader JSON files. |
| `/mb admin resetlimits` | Resets all daily and stock limits across the Marketplace and all Admin Shops. |
| `/mb admin resetlimits daily [player\|shop_id]` | Resets daily limits globally, for a player, or for a single Admin Shop by ID. |
| `/mb admin resetlimits stock [shop_id]` | Refills stock and clears restock timers globally or for a single Admin Shop by ID. |
| `/mb admin resetlimits <player\|shop_id>` | Resets daily limits for a player, or both daily and stock limits for an Admin Shop ID. |
| `/mb admin marketplace link [name] [tp_pos]` | Links the targeted block (within 5 blocks) to the Marketplace. Optional display name and teleport coordinates. |
| `/mb admin marketplace unlink [name]` | Unlinks the targeted block or a registered hub by name. |
| `/mb admin sale marketplace set <offer> <percent> <duration_minutes>` | Sets a timed discount (`< 0`) or surcharge (`> 0`) on a Marketplace offer. Tab-completion shows page, slot `#`, item, and price. |
| `/mb admin sale marketplace remove <offer>` | Removes an active sale from a Marketplace offer. |
| `/mb admin sale shop set <shop_id> <percent> <duration_minutes>` | Sets a timed discount (`< 0`) or surcharge (`> 0`) on an Admin Shop by ID. Tab-completion shows `#ID \| Name (Item)`. |
| `/mb admin sale shop remove <shop_id>` | Removes an active sale from an Admin Shop by ID. |

*(The `sale` subcommands require `enableSales = true` in `config/marketblocks/main.toml`.)*

---

## Global Edit Mode (`editmode`)

When active (`/mb admin editmode true`):
1. Unlocks the in-game Marketplace Editor (Gear icon in the Marketplace GUI).
2. Reveals the **Admin Shop** toggle in shop settings (`Settings -> General`) and the **Limits** / **Pricing** editor buttons in Admin Shop Offers tabs.
3. Lets operators bypass shop ownership, locks, whitelists, and closed states on any shop block.
4. Persists per operator across reconnects and server restarts until explicitly turned off.

---

## Shop Breaking & Protection

| Player Role | Survival / Adventure | Creative (No Shift) | Creative (+ Shift) |
|---|:---:|:---:|:---:|
| **Primary Owner** | Normal break | Blocked | Dismantled safely |
| **Visitor / Non-Owner** | Blocked | Blocked | Blocked |
| **Operator (Non-Owner)** | Blocked | Blocked | Admin dismantle |
| **Admin Shop** | Blocked | Blocked | Admin dismantle |

- Default blast resistance is `3600000.0` (bedrock-level).
- Breaking a shop drops all remaining input stock and collected output payments.

---

## Internal Click Commands

Used automatically by chat click actions in `/mb search` and the Trade Book:
- `/marketblocks internal waypoint <x> <y> <z> <dim> <name>`
- `/marketblocks internal tp <dim> <x> <y> <z> [yaw pitch]`
