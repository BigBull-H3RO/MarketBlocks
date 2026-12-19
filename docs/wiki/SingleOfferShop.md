# Player Shops (Trade Stand & Market Crate)

A **Player Shop** is a placeable trading block (**Trade Stand** or **Market Crate**) for item-to-item trades with grief protection, stock storage, and access control.

![Player Shops Overview](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/player_shops.png)

---

## Crafting Recipes

| Trade Stand | Market Crate | Trade Book |
|:---:|:---:|:---:|
| ![Trade Stand Recipe](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/trade_stand_recipe.png)<br>*(2 blocks tall, floating item display)* | ![Market Crate Recipe](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/market_crate_recipe.png)<br>*(1 block, interior stock display)* | ![Trade Book Recipe](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/trade_book_recipe.png)<br>*(Guidebook & shop directory)* |

---

## Ownership & Protection

### Claiming Ownership
- A newly placed shop has no owner.
- Ownership is assigned permanently to the first player who configures an offer and clicks **Create Offer**.

### Protection Rules
- **Non-owners** cannot break the block.
- **Explosion resistance** defaults to bedrock level (`3600000.0` in `config/marketblocks/singleoffer/general.toml`).
- **Creative mode**: Owners and operators (OP level 2) must **hold Shift** to break a shop. Left-clicking without Shift cancels the break.
- **Dismantling**: Breaking a shop drops all stored stock and collected payments.

### Co-Owners & Tab Access
The primary owner can add up to **10 Co-Owners** in **Settings -> Access** (`maxCoOwnersPerShop` in `general.toml`).

| Tab | Primary Owner | Co-Owner | Operator (Edit Mode) | Customer |
|---|:---:|:---:|:---:|:---:|
| **Offers** | Full | Full | Full | Buy only |
| **Inventory** | Full | Full | Full | Denied |
| **Settings** | Full | Full | Full | Denied |
| **Log** | View & Clear | View only | Full | Denied |

When Admin Shop Mode is active, the **Inventory** tab is hidden for everyone. See [Admin Shops](SingleOfferShop-Admin-Shop-Mode).

---

## Setting Up an Offer

1. Place a **Trade Stand** or **Market Crate** and right-click to open it.
2. In the **Offers** tab:
   - Put 1 or 2 payment items in the **Payment Slots** (left).
   - Put the sold item in the **Result Slot** (right).
   - Click **Create Offer** (green checkmark) to activate the trade and claim ownership.

![Shop Offers GUI](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/shop_offer_gui.png)

3. In the **Inventory** tab:
   - **Input Storage (Left)**: Put the items you want to sell.
   - **Output Storage (Right)**: Collect customer payments here.

![Shop Inventory GUI](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/shop_inventory_gui_2.png)

---

## Buying from a Shop

1. **Insert payment**: Click the large **Offer Preview** button above the slots to auto-fill payment items from your inventory, or place them manually.
2. **Collect goods** from the **Result Slot** (right):
   - **Left-click**: Buy 1 unit.
   - **Shift + Left-click**: Buy as many units as your inserted payment and stock allow.

---

## Transaction Log

![Shop Transaction Log](https://raw.githubusercontent.com/BigBull-H3RO/MarketBlocks/main/docs/assets/screenshots/wiki/shop_log_gui.png)

- Stores up to **100 entries** showing buyer name/head, paid items, bought items, and relative time.
- Consecutive purchases by the same buyer within 20 seconds are merged with a counter (`x5`).
- Only the primary owner (or an operator in edit mode) can clear the log.

---

## Next

- [Settings Overview](SingleOfferShop-Settings)
- [Admin Shops](SingleOfferShop-Admin-Shop-Mode)
- [Setup Examples](SingleOfferShop-Examples-and-Common-Setups)
