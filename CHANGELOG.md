# Changelog

## [Unreleased]

### Added
- Add rank-based loot tables and anti-exploit purchased goods drops for Trader NPCs
- Add `/marketblocks admin traderdebug value <item>` command to inspect NPC item valuations
- Add annoyance reaction when players repeatedly spam-click Trader NPCs
- Add Marketplace-style purchase limits (per-player or global daily limit, stock limit, restock timer) and dynamic demand pricing to Admin Shops (Trade Stand & Market Crate)
- Add per-offer Per Player / Global daily limit mode selection and clearer status tooltips in Marketplace and Admin Shops
- Add separate client config toggles (`showShopLimitBars`, `showShopPriceFactor`, `showMarketplaceLimitBars`, `showMarketplacePriceFactor`) for shop and marketplace economy overlays
- Add `[DemandPricing]` tuning options (`baseTradesToMax`, `baseDaysToMin`, `temperatureMaxBoost`, `temperatureCooldownSeconds`, `temperatureTradesToMax`) and `dailyResetMode` (`MINECRAFT_DAY` / `REAL_DAY`) to Marketplace and Single-Offer shop configs
- Add configurable restock amounts (`+1`, `+10`, `+64`, `+100`, `+1000`, `Full`, or custom) to the offer limits editor

### Changed
- Overhaul Trader NPC spawning to use Vanilla-inspired distance spheres and scaling shop-cluster caps
- Rework Trader NPC rage mode to trigger only in combat when carrying purchased goods below 50% health
- Prioritize fair, affordable offers over window-shopping and replace `None` shop category with `General`
- Show Trader NPC nametags only when looking directly at them
- Replace offer limit and pricing text badges with compact vertical progress bars, price factor badge, and star admin shop icon
- Redesign Admin Shop toggle button and shorten label to `ADMIN SHOP: ON` / `ADMIN SHOP: OFF`
- Match vanilla villager price-change display with white old and new counts, `#BA370F` strikethrough, and matching price badge color
- Prevent Wandering Shop Traders from purchasing from Admin Shops by default (`allowAdminShops = false`)
- Rename `Wandering Shop Buyer` display name and spawn egg to `Wandering Shop Trader`
- Rework dynamic demand pricing into a smooth demand level (no 0.2 dead zone, `10%` stepped hysteresis, slow `gameTime` day decay) accelerated by a fast-cooling rapid-purchase temperature boost
- Switch default daily purchase limit resets in Marketplace and Single-Offer Admin Shops from real-time UTC days to in-game Minecraft days (`dayTime`)
- Move the price multiplier badge (`x1.00`) centered to the left of the offer preview and match limit/restock bar height to the result slot
- Remove the Admin Shop advancement

### Fixed
- Fix `/marketblocks admin resetlimits` failing without a target or skipping Single-Offer Admin Shops, and add `daily`, `stock`, and Admin Shop ID targets
- Improve contrast of the Wealthy NPC rank label in the Trade Book economy guide
- Fix SingleOfferShop clerk NPC names floating permanently instead of only appearing when looked at
- Fix Trader NPCs purchasing items for free when payment items have no economy value
- Fix Trader NPCs getting stuck in rage mode when disabling rage mode in config
- Fix marketplace offer list resetting its scroll position on updates and capturing mouse-wheel scrolling outside the list
- Fix right-clicking multi-item marketplace offers charging full price for half a stack
- Fix marketplace restock timers resetting on every purchase and dynamic prices scaling past an item's max stack size
- Fix the marketplace advancement not triggering when opening via command or linked blocks
- Fix Xaero's Minimap/World Map waypoint share format and dimension IDs
- Fix offline shop notifications from Nether/End shops not being delivered when logging into the Overworld
- Apply `enableXaerosCompat` and `shopBlastResistance` config options properly in-game
- Use custom `tp_pos` and rotation when teleporting to linked Marketplaces from `/marketblocks search`
- Hide `[Teleport]` for closed shops in `/marketblocks search` and exclude empty/air results
- Fix broken `%s` / swapped-argument messages in `/marketblocks search` and `/marketblocks admin` (`sale remove`, `unlink`)
- Fix wrong valid-value comments in `marketcrate.toml` and `tradestand.toml` (`layoutMode`, `redstoneControl`)
- Prevent ghost-air desync when a Trade Stand break is canceled locally (e.g., holding a sword in Creative)
- Show tooltips on disabled shop navigation tabs (such as the inventory tab in Admin Shop mode)
- Prevent overlapping multi-digit price labels and visually distinguish price increases from discounts in Marketplace offers
- Truncate long localized labels on sliders and group boxes to prevent UI overlap
- Fix JourneyMap shop and marketplace markers colliding across dimensions, retaining old names after edits, and persisting after disconnecting
- Fix disabled Inventory tab tooltip wrapping and placement in the single-offer shop screen
- Prevent double-clicking items in the player inventory (`PICKUP_ALL`) from triggering unintended purchases from shop result slots
- Disable the Co-Owners management mode in the Access tab for Admin Shops and preserve customer whitelist/blacklist entries when saving

## [1.1.0] - 2026-10-11 - "The Living Economy & Quality of Life Update"

### Added
- Hostile mobs actively target Trader NPCs, and Traders flee at full sprint speed from threats
- Organic Trader shopping behaviors: natural standing distance, wealth-based purchase quantities, and equipment capped at 1-2
- Native exclusion zones for Roughly Enough Items (REI) (Fabric & NeoForge)
- Trade stand showcase ergonomics: place showcases without sneaking and break easily with an axe
- NPC clerk player skins resolve reliably by player name or UUID
- Independent `enableTeleport` master toggle in `main.toml`

### Changed
- Default marketplace keybind updated to K (previously O, prevents vanilla Friends conflict) (26.2+)
- Overhauled default exchange values for vanilla items in `TraderEconomyManager`
- Separate configurable min/max budgets per trader tier in `trader.toml`
- Shop protection: only primary owners can dismantle shop blocks or remove showcases; co-owners manage stock safely
- Decoupled runtime version requirements for smoother modpack compatibility (NeoForge)

### Fixed
- Fix delayed side tabs and delete button popping in late on shop GUI (instant Frame-0 synchronization)
- Fix Trader NPCs getting stuck spinning on counter edges and resolve frozen departure routines
- Fix rapid double-clicks accidentally swallowing purchases in shopping menus
- Fix repetitive sound spam and 180° head-snapping on Clerk NPCs during fast purchases
- Fix lingering mining cracks on placed trade stands and misleading ownership messages
- Fix truncated texts, layout misalignments, and overlapping labels across all supported languages (de_de, en_us, es_es, fr_fr)
- Fix server autosave crash when bulk purchasing over 99 items
- Fix missing root advancement background texture

## [1.0.0] - 2026-09-27 - "Initial Multi-Loader Release"

### Added
- Full simultaneous support for Fabric and NeoForge
- Physical player shops: 2-block Trade Stand with glass showcase and 1-block rustic Market Crate with dynamic stock rendering
- Custom Clerk NPCs supporting 15 Villager professions and player skins
- Flexible shop pricing with 2-to-1 payment combinations and safe bulk purchasing
- Explosion immunity and grief protection for registered player shops
- Autonomous Wandering Traders acting as AI customers with 3 wealth tiers (Citizen, Wealthy, Noble)
- Central server marketplace with hotkey access, in-game admin editor, and dynamic demand pricing
- Mod integrations for Jade, JourneyMap, Xaero's Minimap/World Map, JEI, and FTB Chunks
- Full TOML configuration and multilingual support (English, German, Spanish, French)
