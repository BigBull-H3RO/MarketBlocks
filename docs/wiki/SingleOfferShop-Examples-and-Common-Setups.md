# Player Shops: Setup Examples

Common configurations for Trade Stands and Market Crates.

---

## 1. Standard Player Shop

1. Place a **Trade Stand** or **Market Crate** and open it.
2. In **Offers**, set payments (e.g. `1x Emerald`) and result (e.g. `16x Bread`), then click **Create Offer**.
3. In **Inventory**, place Bread into the **Input** slots (left).
4. Optional in **Settings**:
   - **General**: Set a shop name and category (e.g. `Food & Potions`).
   - **Villager**: Enable the clerk and pick `Farmer`.
   - **Notifications**: Keep `Notify on Out of Stock` enabled.

---

## 2. Server Admin Shop (with Daily Limit)

1. Enable edit mode: `/mb admin editmode true`.
2. Place a **Trade Stand** and set the offer (e.g. `3x Iron Ingot` -> `1x Iron Pickaxe`).
3. Go to **Settings -> General**:
   - Enable **Admin Shop** (the Inventory tab disappears).
   - Set the shop name (e.g. `Starter Tools`).
4. Return to **Offers** and open the **Limits Editor** button on the right to set e.g. `Daily Limit = 1` per player.
5. Optional: Run `/mb admin sale shop set <shop_id> -50 120` for a 50% discount for 2 hours.

---

## 3. Automated Farm Shop (Hoppers & Chest Extension)

1. Point a hopper from your farm into the **Back** of the shop block.
2. Place a hopper or chest below the **Bottom** to collect payments.
3. In **Settings -> I/O**:
   - Enable **Allow I/O**.
   - Set **Back** = `INPUT` and **Bottom** = `OUTPUT`.
4. Optional in **Settings -> General**: Enable **Emit Redstone** to trigger a lamp or counter on every sale.
5. *(Alternative without hoppers)*: If `enableChestExtension = true` in `config/marketblocks/singleoffer/general.toml`, place chests directly adjacent to the shop and enable **Auto-I/O** in **Settings -> I/O**.

---

## 4. Shared Team Shop & Whitelist Outlet

- **Shared Team Shop**: Add teammates under **Settings -> Access -> Co-Owners** (max 10) and enable `Notify Co-Owners` in **Settings -> Notifications**.
- **Restricted Shop**: Switch **Settings -> Access** to **Whitelist** and add permitted player names.
