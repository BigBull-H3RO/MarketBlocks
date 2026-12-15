# Marketplace: Dynamic Pricing & Limits

Both **Marketplace offers** and **Admin Shops** share the same purchase limit and dynamic demand pricing engine.

---

## Purchase Limits

Configured per offer via the in-game **Limits Editor** (or `marketplace.json` for Marketplace offers):

| Parameter | Description |
|---|---|
| **`daily_limit`** | Maximum purchases per day before locking until reset. Leave blank (`null`) for unlimited. |
| **Daily Scope (`global_daily_limit`)** | `false` = per-player daily limit (default). `true` = shared server-wide daily pool. |
| **`stock_limit`** | Maximum available stock before the offer enters restock cooldown. |
| **`restock_seconds`** | Real-time seconds (while the server is running) until stock refills. |
| **Restock Amount (`restock_amount` / `restock_full`)** | Amount restored per restock tick: `+1`, `+10`, `+64`, `+100`, `+1000`, `Full` (`restock_full = true`), or any custom integer. |

### Daily Reset Mode
Controlled via `dailyResetMode` in `config/marketblocks/marketplace.toml` (for the Marketplace) and `config/marketblocks/singleoffer/general.toml` (for Admin Shops):
- **`MINECRAFT_DAY`** *(default)*: Resets every in-game Minecraft day (`24000` `dayTime` ticks).
- **`REAL_DAY`**: Resets once every 24 real-world hours at UTC midnight.

Operators can reset limits anytime via `/mb admin resetlimits`.

---

## Dynamic Demand Pricing

Each offer with dynamic pricing tracks two internal values:
1. **`demandLevel` (`-1.0` to `+1.0`)**: Determines the long-term price multiplier between `min_multiplier` (`-1.0`), `1.0x * base_multiplier` (`0.0`), and `max_multiplier` (`+1.0`).
2. **`temperature` (`0.0` to `1.0`)**: Short-term rapid-purchase heat. Consecutive buys raise temperature and accelerate how fast `demandLevel` climbs toward `max_multiplier` (up to `temperatureMaxBoost`, default `4.0x`).

### Price Scaling & Decay
- **Stepped Multiplier**: Displayed prices snap in `0.10x` steps with `0.09` hysteresis to prevent flickering between purchases. Payment counts are rounded (minimum `1` item).
- **Rapid-Purchase Cooling**: When no purchases occur, `temperature` cools linearly back to `0.0` over `temperatureCooldownSeconds` real-time seconds (default `120`s).
- **Long-Term Demand Decay**: Over elapsed **Minecraft days**, `demandLevel` decays linearly downward toward `-1.0` (`min_multiplier`) based on `baseDaysToMin` (default `24.0` Minecraft days at `normal` volatility).

### Volatility Presets

With default settings in `marketplace.toml` / `singleoffer/general.toml`:

| Volatility | Purchases to Max Demand (at 0% temp) | Purchases to 100% Temp | Minecraft Days to Min Demand |
|:---:|:---:|:---:|:---:|
| **`slow`** | `2x` base (`600`) | `1.5x` base (`30`) | `2x` base (`48.0` days) |
| **`normal`** | `1x` base (`300`) | `1x` base (`20`) | `1x` base (`24.0` days) |
| **`fast`** | `0.5x` base (`150`) | `0.6x` base (`12`) | `0.5x` base (`12.0` days) |

### Per-Offer Parameters

- **`enabled`**: Enables or disables dynamic pricing for this offer.
- **`base_multiplier`**: Baseline factor (default `1.0`).
- **`min_multiplier`**: Minimum factor (default `0.25`).
- **`max_multiplier`**: Maximum factor (default `4.0`).
- **`volatility`**: `slow`, `normal`, or `fast`.
