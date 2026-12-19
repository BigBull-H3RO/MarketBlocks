# Player Shops: Settings Overview

The **Settings** tab has **6 sub-tabs**. Server operators can hide the **Villager**, **Visuals**, and **Notifications** tabs globally in `config/marketblocks/singleoffer/general.toml`, and **I/O** is hidden when `enableChestExtension = false`.

---

## 1. General

- **Status (Open / Closed)**: Pauses purchases while keeping your offer and stock intact.
- **Shop Name**: Custom name (max 32 characters), shown in the GUI, `/mb search`, and the [Trade Book](Trade-Book).
- **Shop ID Badge**: Auto-generated ID (e.g. `#A1B2`). Click to copy to clipboard.
- **Shop Category**: `General`, `Blocks`, `Food & Potions`, `Weapons & Armor`, `Tools`, `Valuables`, `Misc`. Used by Trader NPCs to match shop interests.
- **Emit Redstone**: Pulses redstone on every sale. Comparators read input stock fullness.
- **Purchase XP Sound**: Plays a sound on completed purchases.
- **Admin Shop Toggle**: Visible only to operators (OP level 2) with `/mb admin editmode true`. See [Admin Shops](SingleOfferShop-Admin-Shop-Mode).

---

## 2. I/O (Automation)

- **Allow I/O**: Master toggle for hoppers, pipes, and adjacent chests.
- **Sided Routing** (**Back**, **Left**, **Right**, **Bottom**):
  - `INPUT`: Inserts items into stock.
  - `OUTPUT`: Extracts collected payments.
  - `DISABLED`: Blocks interaction on that face.
- **Auto-I/O (Chest Extension)**: When `enableChestExtension = true` in `singleoffer/general.toml`, pulls stock from and pushes profits to adjacent chests without hoppers.
- **Redstone Control**: `Ignored`, `Active on Low`, or `Active on High`.

---

## 3. Villager / Clerk

Spawns a visual clerk behind the shop counter (requires an open space behind the block):

- **Enable Clerk**: Master toggle (shows a warning icon if the space behind the counter is blocked).
- **Clerk Name**: Custom nametag above the clerk (max 32 characters).
- **Villager Profession**: Cycles through 15 villager professions.
- **Player Skin (`SKIN:`)**: Enter any Minecraft username to render that player's skin instead of a villager profession.
- **Effects**: Toggle **Purchase Particles**, **Purchase Sounds**, and **Payment Slot Sounds**.

---

## 4. Visuals

### Global
- **Visible**: Master toggle for 3D item rendering on the block.

### Trade Stand
- **Fullbright**: Renders the floating item at max brightness.
- **Bobbing**: Gentle vertical floating animation.
- **Scale**: `0.5x` – `1.5x`
- **Rotation**: `0°` – `360°`
- **Height Offset**: `-0.25` to `+0.25`

### Market Crate
- **Layout Mode**: `Stacked` or `Scattered`
- **Count**: `1` – `99` rendered items
- **Dynamic Fill Level**: Scales rendered item count to remaining input stock.
- **Fullbright**: Renders items at max brightness.
- **Scale**: `0.5x` – `1.5x`
- **Rotation**: `0°` – `360°`
- **Spacing Y**: `0.0` – `2.0`
- **Spacing XZ** (*Stacked*): `-0.5` to `2.0`
- **Chaos Rotation** (*Scattered*): `0%` – `100%`

---

## 5. Notifications

- **Notify on Purchase**: Chat message to the owner on each sale.
- **Notify Co-Owners**: Sends purchase and warning alerts to registered co-owners as well.
- **Notify on Out of Stock**: Alerts when input stock runs empty.
- **Notify on Output Full**: Alerts when profit storage reaches capacity.
- **Offline Queue**: Missed alerts are queued and delivered on next server login.

---

## 6. Access

Accessible only to the **Primary Owner** (and operators in edit mode):

- **Co-Owners**: Add up to 10 co-owners (`maxCoOwnersPerShop` in `general.toml`). Co-owners can manage stock, prices, and settings, but cannot remove the primary owner or clear the log.
- **Customer Access Filter**:
  - **Whitelist**: Only listed players can buy.
  - **Blacklist**: Everyone can buy except listed players.
  *(Admin Shops only support customer Whitelist/Blacklist filtering, not Co-Owners.)*
