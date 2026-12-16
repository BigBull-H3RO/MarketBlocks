# Marketplace: JSON Configuration Guide

Marketplace categories and offers are stored per world at:

```
<world>/marketblocks/marketplace.json
```

### Default Template for New Worlds & Modpacks
To pre-configure the Marketplace before a world is ever created, place a template file at:

```
config/marketblocks/marketplace_default.json
```

When a world loads for the first time with `enableMarketplace = true` and has no `<world>/marketblocks/marketplace.json` yet, MarketBlocks imports `marketplace_default.json` into the world automatically. If no template exists, an empty `{"pages": []}` file is created on first startup.

### Saving & Reloading
- **In-game edits** (creating/renaming/deleting pages, adding/moving/deleting offers, editing limits, pricing, or sales) are written to `marketplace.json` immediately on a background thread.
- **Purchases & runtime upkeep** save on a 60-second autosave interval and on server shutdown.
- **Atomic writes & backups**: Saves write to `.tmp` before replacing `marketplace.json` and keep `<world>/marketblocks/marketplace.json.bak`.
- **Safe reload**: Run `/mb admin reload` after editing `marketplace.json` manually. Syntax errors keep the current in-memory Marketplace intact without overwriting your edited file; invalid individual offers (e.g. removed mod items) are skipped and logged.
- **Disabling Marketplace**: Setting `enableMarketplace = false` in `marketplace.toml` pauses the Marketplace without deleting `marketplace.json`.

---

## Structure

```
MarketplaceData
└── pages [Array]
    └── MarketplacePage
        ├── name (String)
        └── offers [Array]
            └── MarketplaceOffer
                ├── id (UUID String, optional)
                ├── result (ItemStack)
                ├── payments [Array of ItemStacks, 1–2]
                ├── limits (OfferLimit, optional)
                ├── pricing (DemandPricing, optional)
                └── runtime_state (MarketplaceOfferRuntimeState, optional)
```

---

## Field Reference

### Page
| Field | Type | Required | Description |
|---|---|:---:|---|
| `name` | String | Yes | Category title (unique, max 64 characters). |
| `offers` | Array | No | List of offers on this page (max 50 per page, max 100 pages total). |

### Offer (`MarketplaceOffer`)
| Field | Type | Required | Description |
|---|---|:---:|---|
| `id` | UUID String | No | Unique UUID (auto-generated if omitted; legacy `Int[4]` arrays are still accepted on read). |
| `result` | ItemStack | Yes | Sold item (Minecraft 1.21+ `ItemStack` JSON format, including `components` if needed). |
| `payments` | Array | Yes | 1 or 2 payment `ItemStack` entries. |
| `limits` | Object | No | Purchase limits. Omit entirely for unlimited offers. |
| `pricing` | Object | No | Dynamic demand pricing. Omit entirely to leave disabled. |
| `runtime_state` | Object | No | Runtime counters (stock, temperature, demand, sales). Omitted automatically until used; leave out in manual templates. |

### Limits (`limits`)
Omit the `limits` block for unlimited offers. Adding `daily_limit` or `stock_limit` automatically enables limits (no `"unlimited": false` flag is needed).

| Field | Type | Default | Description |
|---|---|---|---|
| `daily_limit` | Integer | `null` | Max purchases per day (reset interval controlled by `dailyResetMode` in `marketplace.toml`). |
| `global_daily_limit` | Boolean | `false` | `true` makes `daily_limit` a shared server-wide pool instead of per-player. |
| `stock_limit` | Integer | `null` | Max stock pool before restock cooldown triggers. |
| `restock_seconds` | Integer | `null` | Restock interval in real-time seconds (requires `stock_limit`). |
| `restock_amount` | Integer | `1` | Items restored per restock cycle when `restock_full` is not `true`. |
| `restock_full` | Boolean | `false` | `true` refills stock directly to `stock_limit` on restock. |

### Dynamic Pricing (`pricing`)
| Field | Type | Default | Description |
|---|---|---|---|
| `enabled` | Boolean | `false` | Enables dynamic demand pricing for this offer. |
| `base_multiplier` | Double | `1.0` | Baseline multiplier at neutral demand (`0.0`). |
| `volatility` | String | `"normal"` | `"slow"`, `"normal"`, or `"fast"` (case-insensitive). |
| `min_multiplier` | Double | `0.25` | Minimum price factor. |
| `max_multiplier` | Double | `4.0` | Maximum price factor. |

---

## Example `marketplace.json` / `marketplace_default.json`

```json
{
  "pages": [
    {
      "name": "Building Supplies",
      "offers": [
        {
          "result": {
            "id": "minecraft:oak_log",
            "count": 64
          },
          "payments": [
            {
              "id": "minecraft:iron_ingot",
              "count": 8
            }
          ]
        }
      ]
    },
    {
      "name": "Exotics",
      "offers": [
        {
          "result": {
            "id": "minecraft:netherite_ingot",
            "count": 1
          },
          "payments": [
            {
              "id": "minecraft:diamond",
              "count": 8
            },
            {
              "id": "minecraft:emerald",
              "count": 32
            }
          ],
          "limits": {
            "stock_limit": 5,
            "restock_seconds": 3600,
            "restock_amount": 1,
            "daily_limit": 2,
            "global_daily_limit": false
          },
          "pricing": {
            "enabled": true,
            "volatility": "fast",
            "base_multiplier": 1.0,
            "min_multiplier": 0.5,
            "max_multiplier": 3.0
          }
        }
      ]
    }
  ]
}
```
