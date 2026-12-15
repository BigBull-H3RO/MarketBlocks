# Marketplace: JSON Configuration Guide

Marketplace categories and offers are stored per world at:

```
<world>/marketblocks/marketplace.json
```

- **Atomic writes**: Saves via a `.tmp` file before replacing `marketplace.json`, and keeps `<world>/marketblocks/marketplace.json.bak` on every write.
- **Hot-reload**: Edit the file while the server is running and apply changes via `/mb admin reload`.

---

## Structure

```
MarketplaceData
└── pages [Array]
    └── MarketplacePage
        ├── name (String)
        └── offers [Array]
            └── MarketplaceOffer
                ├── id (UUID String or Int[4], optional)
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
| `name` | String | Yes | Category title (max 64 characters). |
| `offers` | Array | Yes | List of offers on this page. |

### Offer (`MarketplaceOffer`)
| Field | Type | Required | Description |
|---|---|:---:|---|
| `id` | String / Int[4] | No | Unique UUID (auto-generated if omitted). |
| `result` | ItemStack | Yes | Sold item (Minecraft 1.21+ `ItemStack` JSON format, including `components` if needed). |
| `payments` | Array | Yes | 1 or 2 payment `ItemStack` entries. |
| `limits` | Object | No | Purchase limits. Defaults to unlimited if omitted. |
| `pricing` | Object | No | Dynamic demand pricing. Defaults to disabled if omitted. |
| `runtime_state` | Object | No | Internal runtime counters (stock, temperature, demand, sales). Omit in manual templates. |

### Limits (`limits`)
| Field | Type | Default | Description |
|---|---|---|--- |
| `unlimited` | Boolean | `true` | `true` bypasses all limits; set `false` to enforce limits. |
| `daily_limit` | Integer | `null` | Max purchases per day (reset interval controlled by `dailyResetMode` in `marketplace.toml`). |
| `global_daily_limit` | Boolean | `null` (`false`) | `true` makes `daily_limit` a shared server-wide pool instead of per-player. |
| `stock_limit` | Integer | `null` | Max stock pool before restock cooldown triggers. |
| `restock_seconds` | Integer | `null` | Restock interval in real-time seconds. |
| `restock_amount` | Integer | `null` | Items restored per restock cycle when `restock_full` is not `true`. |
| `restock_full` | Boolean | `null` (`false`) | `true` refills stock directly to `stock_limit` on restock. |

### Dynamic Pricing (`pricing`)
| Field | Type | Default | Description |
|---|---|---|---|
| `enabled` | Boolean | `false` | Enables dynamic demand pricing for this offer. |
| `base_multiplier` | Double | `1.0` | Baseline multiplier at neutral demand (`0.0`). |
| `volatility` | String | `"normal"` | `"slow"`, `"normal"`, or `"fast"`. |
| `min_multiplier` | Double | `0.25` | Minimum price factor. |
| `max_multiplier` | Double | `4.0` | Maximum price factor. |

---

## Example `marketplace.json`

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
          ],
          "limits": {
            "unlimited": true
          },
          "pricing": {
            "enabled": false
          }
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
            "unlimited": false,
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
