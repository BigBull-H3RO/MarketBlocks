# Changelog

## [Unreleased]

## [1.2.1] - 2026-12-21

### Added
- Trends & Sales section in the Trade Book displaying active Marketplace and Admin Shop sales with live countdowns, strikethrough prices, click-to-open Marketplace links, and NPC trends
- Config option to disable sales globally
- Config option to freeze dynamic pricing during active sales instead of resetting it to neutral
- Optional marketplace_default.json template in the config folder to pre-configure the Marketplace for new worlds and modpacks
- Gold sale-tag price badges, golden offer borders, and live countdown tooltips in the Marketplace and Admin Shops to distinguish active sales from dynamic pricing

### Changed
- Redesign the Admin Shop star icon without the dark frame and display it instead of a default player head in the Trade Book
- Remove the /marketblocks admin traderdebug command
- Persist admin edit mode across world rejoins and server restarts for operators
- Switch /marketblocks admin sale shop commands to Admin Shop IDs and show slot number and price in marketplace sale suggestions
- Move Top Sellers to the end of the Trade Book and remove the Marketplace Top section
- Save Marketplace editor changes immediately to marketplace.json, omit unused limit/pricing/runtime fields, and accept readable UUID strings and case-insensitive volatility values
- Improve Trade Book offer readability with a bronze-gray frame background and update outdated NPC Buyer wording to Wandering Shop Traders
- Unify promotional sales across Marketplace and Admin Shops so active sales override dynamic pricing directly and reset it to neutral afterwards by default

### Fixed
- Fix /marketblocks admin reload overwriting manually edited marketplace.json files with backups on syntax errors, and skip invalid single offers instead of failing the entire file
- Fix abnormal shadow artifacts on the front offer ledge of the Market Crate when adjacent blocks are placed nearby

## [1.2.0] - 2026-12-10 - "The Admin Economy and Trader Overhaul Update"

### Added
- Purchase limits (per-player or global daily limits, stock limits, and restock timers) and dynamic demand pricing for Admin Shops (Trade Stand and Market Crate)
- Configurable restock amounts (+1, +10, +64, +100, +1000, Full, or custom) in the offer limits editor
- Server config options to tune demand pricing curves, rapid-purchase temperature cooldowns, and daily reset mode (in-game Minecraft day or 24-hour real day)
- Separate client config toggles for shop and marketplace economy overlays (limit bars and price multipliers)
- Rank-based loot tables and purchased-goods drops for Trader NPCs
- Annoyance reaction when players repeatedly click Trader NPCs
- Admin command (/marketblocks admin traderdebug value) to inspect Trader NPC item valuations

### Changed
- Overhaul Trader NPC spawning with spherical spawn ranges and scaling shop-cluster caps
- Rework dynamic demand pricing for smoother price progression, in-game day decay, and a fast-cooling rapid-purchase boost
- Rework Trader NPC rage mode to trigger only in combat below 50% health while carrying purchased goods
- Improve Trader NPC offer selection to prioritize affordable trades and rename the default shop category from None to General
- Prevent Wandering Shop Traders from buying from Admin Shops by default
- Rename Wandering Shop Buyer and its spawn egg to Wandering Shop Trader
- Show Trader NPC nametags only when looking directly at them
- Switch default daily purchase limit resets from real-time UTC days to in-game Minecraft days
- Replace offer limit and pricing badges with compact vertical progress bars, a price multiplier badge, and an Admin Shop star icon
- Redesign the Admin Shop toggle button and update price-change displays to match vanilla villager styling
- Remove the Admin Shop advancement

### Fixed
- Fix /marketblocks admin resetlimits failing without a target or skipping Single-Offer Admin Shops, and add daily, stock, and Admin Shop ID targets
- Fix shop clerk NPC nametags floating permanently instead of showing only when looked at
- Fix low contrast on the Wealthy NPC rank label in the Trade Book economy guide
- Fix Trader NPCs purchasing items for free when payment items have no economy value
- Fix Trader NPCs getting stuck in rage mode when disabling rage mode in config
- Fix marketplace offer list resetting its scroll position on updates and capturing mouse-wheel scrolling outside the list
- Fix right-clicking multi-item marketplace offers charging full price for half a stack
- Fix marketplace restock timers resetting on every purchase and dynamic prices scaling past an item's max stack size
- Fix the marketplace advancement not triggering when opening via command or linked blocks
- Fix Xaero's Minimap/World Map waypoint share format, dimension IDs, and the Xaero compatibility toggle not applying
- Fix shop blast resistance config option not applying in-game
- Fix offline shop notifications from Nether/End shops not being delivered when logging into the Overworld
- Fix /marketblocks search showing closed shops or empty offers, and ignoring custom teleport coordinates and rotation on linked Marketplaces
- Fix broken formatting placeholders and swapped arguments in /marketblocks search and /marketblocks admin messages
- Fix incorrect valid-value comments in Market Crate and Trade Stand config files
- Fix ghost-air block desync when canceling a Trade Stand break in Creative mode
- Fix disabled shop navigation tabs missing or misplacing tooltips
- Fix overlapping multi-digit price labels and unclear price increase vs. discount styling in Marketplace offers
- Fix long translated labels overlapping UI controls in shop settings
- Fix JourneyMap shop and marketplace markers colliding across dimensions, retaining old names after edits, and persisting after disconnecting
- Fix double-clicking items in the player inventory accidentally triggering shop purchases
- Fix Admin Shop access tab allowing Co-Owners mode and dropping customer whitelist/blacklist entries on save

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
