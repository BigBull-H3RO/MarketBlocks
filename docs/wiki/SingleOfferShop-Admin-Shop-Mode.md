# Admin Shops (Admin Shop Mode)

An **Admin Shop** is a server-controlled Trade Stand or Market Crate with unlimited item stock and voided payments. Operators can additionally configure purchase limits, restock timers, dynamic demand pricing, and timed sales.

---

## Enabling Admin Shop Mode

Two requirements:
1. **Operator permission level 2**
2. **Global edit mode enabled**: `/marketblocks admin editmode true` (or `/mb admin editmode true`)

Open any Trade Stand or Market Crate, go to **Settings -> General**, and toggle **Admin Shop** on. Once enabled:
- A **gold star icon** appears in the top-right of the **Offers** tab and next to the shop in the [Trade Book](Trade-Book).
- The **Inventory** tab is hidden for all players.

---

## Behavior Comparison

| Feature | Normal Player Shop | Admin Shop |
|---|---|---|
| **Stock (Input)** | Physical items required | Unlimited |
| **Payments (Output)** | Stored in output slots | Voided |
| **Inventory Tab** | Visible to owner / co-owners | Hidden |
| **Out of Stock Warnings** | Triggered when empty | Replaced by optional offer limits |
| **Management** | Owner + up to 10 Co-Owners | Operators in edit mode (no Co-Owners) |
| **Limits & Dynamic Pricing** | Not available | Configurable in Offers tab (edit mode) |

---

## Purchase Limits & Dynamic Pricing

When **Admin Shop Mode** and `/mb admin editmode true` are active, two editor buttons appear on the right side of the **Offers** tab:

- **Limits Editor**:
  - **Daily Limit**: Max purchases per day (`MINECRAFT_DAY` by default, configurable via `dailyResetMode` in `config/marketblocks/singleoffer/general.toml`).
  - **Daily Scope**: Toggle between **Per-Player** and **Global** daily limits.
  - **Stock Limit**: Max available stock before the offer rests.
  - **Restock Timer (Seconds)** & **Restock Amount**: Refill quantity presets (`+1`, `+10`, `+64`, `+100`, `+1000`, `Full`, or `Custom`).
- **Pricing Editor**:
  - Enable demand-based price scaling per shop (`base_multiplier`, `min_multiplier`, `max_multiplier`, and `volatility`: `slow`, `normal`, `fast`).
  - Uses the `[DemandPricing]` curve parameters in `config/marketblocks/singleoffer/general.toml`.

*(Limit progress bars and price multiplier badges in the GUI can be toggled client-side in `client.toml` via `showShopLimitBars` and `showShopPriceFactor`.)*

---

## Timed Sales & Discounts

Requires `enableSales = true` in `config/marketblocks/main.toml`. Admin Shop sales use the shop's **ID** (e.g. `A1B2`) rather than its display name:

- **Start a sale**:
  ```
  /mb admin sale shop set <shop_id> <percent> <duration_minutes>
  ```
  - Negative `percent` applies a discount (e.g. `-25` = 25% off).
  - Positive `percent` applies a surcharge (e.g. `25` = +25% cost).
  - Tab-completion lists `#ID | Shop Name (Offered Item)`.
- **Remove a sale**:
  ```
  /mb admin sale shop remove <shop_id>
  ```
- Active Admin Shop sales also appear under **Trends & Sales** in the [Trade Book](Trade-Book) (even when the shop's chunk is unloaded).

---

## Resetting Limits & Searching

- **Reset limits**: `/mb admin resetlimits [daily|stock] [shop_id]`
- **Search**: `/mb search <item>` lists matching Admin Shops with `[Waypoint]` and optional `[TP]` actions.
- **Leaderboard**: `/mb stats shops` and the **Top Sellers** section in the Trade Book.
