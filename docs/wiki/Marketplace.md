# Marketplace (Server Hub)

The **Marketplace** is a server-wide trading GUI organized into category pages. It can be disabled globally via `enableMarketplace = false` in `config/marketblocks/marketplace.toml`.

---

## Opening the Marketplace

1. **Keybind**: Press **`O`** (rebindable under **Options -> Controls -> Key Binds -> MarketBlocks**).
2. **Command**: Run `/marketblocks marketplace` or `/mb marketplace`.
3. **Linked World Blocks**: Right-click any block linked by an operator with `/mb admin marketplace link`. Linked blocks are protected from breaking by non-operators; if an operator breaks one, it unlinks automatically.

---

## GUI Overview

![Marketplace GUI Overview](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/marketplace_gui.png)

1. **Category Sidebar (Left)**: Click a category tab to switch pages. Arrows appear when more than 9 categories exist.
2. **Offer List**: Scrollable list showing up to 9 offers at once. Left-click an offer to load it into the trade slots.
3. **Auto-Fill Preview**: Click the central offer preview button to pull matching payment items from your inventory into the payment slots, or insert items manually.
4. **Purchasing (Result Slot)**:
   - **Left-click**: Buy 1 unit.
   - **Shift + Left-click**: Buy as many units as payment items, inventory space, and active limits allow.
5. **Status Indicators**: Displays countdown timers for depleted stock, daily limit lockouts, dynamic price multiplier badges, and active promotional sales.

*(Progress bars and price multiplier badges can be toggled per client in `config/marketblocks/client.toml`.)*

---

## In-Game Administration (Edit Mode)

Operators (OP level 2) can manage the Marketplace without editing JSON manually.

### 1. Enable Edit Mode
Run `/mb admin editmode true` (persists across rejoins and restarts for operators), open the Marketplace, and click the **Gear** button in the top-right to toggle editor controls.

![Marketplace In-Game Edit Mode](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/marketplace_edit_mode.png)

### 2. Manage Category Pages
- **Add Page (`+`)**: Create a new category page.
- **Rename Page (Pencil)**: Rename the active category page.
- **Delete Page (Trash)**: Delete the active category page and all its offers.

### 3. Create & Reorder Offers
1. Place 1–2 payment items in the payment slots and the sold item in the result slot.
2. Click **Add Offer (`+`)** next to the preview (items are saved as a template and returned to your inventory).
3. Use the **Up / Down arrows** to reorder offers, or **Delete (Trash)** to remove one.

### 4. Configure Limits & Dynamic Pricing
Select an offer in Edit Mode to access the two editor buttons on the right:

![Marketplace Offer Configuration](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/marketplace_edit_mode_2.png)

- **Limits Editor**: Daily limit, Per-Player vs. Global daily limit toggle, Stock limit, Restock timer (seconds), and Restock amount presets (`+1`, `+10`, `+64`, `+100`, `+1000`, `Full`, `Custom`).
- **Pricing Editor**: Dynamic pricing toggle, `base_multiplier`, `min_multiplier`, `max_multiplier`, and `volatility` (`slow`, `normal`, `fast`).

See [Dynamic Pricing & Limits](Marketplace-Dynamic-Pricing-and-Limits) and [JSON Configuration Guide](Marketplace-JSON-Configuration-Guide).

---

## Linking World Blocks

```
/mb admin marketplace link [name] [tp_pos]
```
- Links the block you are looking at (within 5 blocks) to the Marketplace.
- Optional `[name]` and `[tp_pos]` define the hub name and landing coordinates used by `/mb search` teleport buttons.
- Unlink via `/mb admin marketplace unlink [name]` (while looking at the block, or by registered hub name).

---

## Timed Sales

Requires `enableSales = true` in `config/marketblocks/main.toml`:

```
/mb admin sale marketplace set <offer> <percent> <duration_minutes>
/mb admin sale marketplace remove <offer>
```
- Negative `<percent>` applies a discount (e.g. `-20` = 20% off); positive `<percent>` applies a surcharge (e.g. `20` = +20% cost).
- Tab-completion lists page, slot index, offered item, payment price, and active sale tags.
- Active sales appear under **Trends & Sales** in the [Trade Book](Trade-Book).
