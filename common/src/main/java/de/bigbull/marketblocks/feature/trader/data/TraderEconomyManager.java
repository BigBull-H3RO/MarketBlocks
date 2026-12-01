package de.bigbull.marketblocks.feature.trader.data;

import com.google.gson.*;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.TraderConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import de.bigbull.marketblocks.platform.Services;
import net.minecraft.util.RandomSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class TraderEconomyManager {
    private static final TraderEconomyManager INSTANCE = new TraderEconomyManager();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Map<Item, Double> baseValues = new HashMap<>();
    private final Set<Item> blacklist = new HashSet<>();
    private final Map<Item, Double> calculatedCache = new HashMap<>();
    private final Set<Item> uncalculableCache = new HashSet<>();
    private final List<String> traderNames = new ArrayList<>();

    private Path configDir;

    private TraderEconomyManager() {
        this.configDir = Services.PLATFORM.getConfigDirectory().resolve("marketblocks").resolve("trader");
    }

    public static TraderEconomyManager get() {
        return INSTANCE;
    }

    public void clearCache() {
        calculatedCache.clear();
        uncalculableCache.clear();
    }

    public void load() {
        try {
            Files.createDirectories(configDir);
            migrateOldFiles();
            loadValues();
            loadBlacklist();
            loadTraderNames();
            clearCache();
        } catch (Exception e) {
            Constants.LOG.error("Failed to load trader economy config", e);
        }
    }

    private void migrateOldFiles() {
        Path oldDir = Services.PLATFORM.getConfigDirectory().resolve("marketblocks");
        for (String filename : List.of("trader_item_values.json", "trader_blacklist.json", "trader_names.json")) {
            Path oldFile = oldDir.resolve(filename);
            Path newFile = configDir.resolve(filename);
            if (Files.exists(oldFile) && !Files.exists(newFile)) {
                try {
                    Files.move(oldFile, newFile);
                    Constants.LOG.info("Migrated old trader config file {} to {}", oldFile, newFile);
                } catch (IOException e) {
                    Constants.LOG.warn("Failed to migrate old trader config file {} to {}", oldFile, newFile, e);
                }
            }
        }
    }

    private void loadValues() throws IOException {
        Path file = configDir.resolve("trader_item_values.json");
        if (!Files.exists(file)) {
            JsonObject defaultObj = new JsonObject();

            // --- Valuables & Ores ---
            defaultObj.addProperty("minecraft:netherite_ingot", 140.0);
            defaultObj.addProperty("minecraft:netherite_scrap", 25.0);
            defaultObj.addProperty("minecraft:diamond", 20.0);
            defaultObj.addProperty("minecraft:emerald", 10.0);
            defaultObj.addProperty("minecraft:gold_ingot", 5.0);
            defaultObj.addProperty("minecraft:iron_ingot", 2.5);
            defaultObj.addProperty("minecraft:copper_ingot", 0.6);
            defaultObj.addProperty("minecraft:lapis_lazuli", 1.0);
            defaultObj.addProperty("minecraft:redstone", 1.0);
            defaultObj.addProperty("minecraft:coal", 1.65);
            defaultObj.addProperty("minecraft:quartz", 1.0);
            defaultObj.addProperty("minecraft:amethyst_shard", 1.5);

            // --- Rare & Special ---
            defaultObj.addProperty("minecraft:totem_of_undying", 150.0);
            defaultObj.addProperty("minecraft:enchanted_golden_apple", 250.0);
            defaultObj.addProperty("minecraft:golden_apple", 20.0);
            defaultObj.addProperty("minecraft:shulker_shell", 30.0);
            defaultObj.addProperty("minecraft:saddle", 15.0);
            defaultObj.addProperty("minecraft:name_tag", 10.0);
            defaultObj.addProperty("minecraft:ender_pearl", 4.0);
            defaultObj.addProperty("minecraft:blaze_rod", 4.0);
            defaultObj.addProperty("minecraft:ghast_tear", 15.0);
            defaultObj.addProperty("minecraft:phantom_membrane", 3.0);

            // --- Late-Game Items ---
            defaultObj.addProperty("minecraft:nether_star", 300.0);
            defaultObj.addProperty("minecraft:elytra", 250.0);
            defaultObj.addProperty("minecraft:dragon_breath", 8.0);
            defaultObj.addProperty("minecraft:wither_skeleton_skull", 35.0);
            defaultObj.addProperty("minecraft:heart_of_the_sea", 60.0);
            defaultObj.addProperty("minecraft:trident", 120.0);
            defaultObj.addProperty("minecraft:sponge", 15.0);
            defaultObj.addProperty("minecraft:end_crystal", 50.0);
            defaultObj.addProperty("minecraft:dragon_head", 100.0);

            // --- Food & Farming ---
            defaultObj.addProperty("minecraft:cooked_beef", 1.0);
            defaultObj.addProperty("minecraft:cooked_porkchop", 1.0);
            defaultObj.addProperty("minecraft:cooked_mutton", 0.8);
            defaultObj.addProperty("minecraft:cooked_chicken", 0.7);
            defaultObj.addProperty("minecraft:bread", 0.6);
            defaultObj.addProperty("minecraft:apple", 0.35);
            defaultObj.addProperty("minecraft:carrot", 0.3);
            defaultObj.addProperty("minecraft:potato", 0.3);
            defaultObj.addProperty("minecraft:wheat", 0.2);
            defaultObj.addProperty("minecraft:sugar_cane", 0.25);
            defaultObj.addProperty("minecraft:leather", 1.2);
            defaultObj.addProperty("minecraft:feather", 0.15);
            defaultObj.addProperty("minecraft:slime_ball", 2.0);
            defaultObj.addProperty("minecraft:honey_bottle", 2.0);

            // --- Monster Loot ---
            defaultObj.addProperty("minecraft:gunpowder", 1.0);
            defaultObj.addProperty("minecraft:bone", 0.5);
            defaultObj.addProperty("minecraft:string", 0.3);
            defaultObj.addProperty("minecraft:spider_eye", 0.5);
            defaultObj.addProperty("minecraft:rotten_flesh", 0.2);

            // --- Blocks & Nature ---
            defaultObj.addProperty("minecraft:oak_log", 1.25);
            defaultObj.addProperty("minecraft:spruce_log", 1.25);
            defaultObj.addProperty("minecraft:birch_log", 1.25);
            defaultObj.addProperty("minecraft:jungle_log", 1.25);
            defaultObj.addProperty("minecraft:acacia_log", 1.25);
            defaultObj.addProperty("minecraft:dark_oak_log", 1.25);
            defaultObj.addProperty("minecraft:cherry_log", 1.5);
            defaultObj.addProperty("minecraft:mangrove_log", 1.5);
            defaultObj.addProperty("minecraft:obsidian", 3.0);
            defaultObj.addProperty("minecraft:glass", 0.3);
            defaultObj.addProperty("minecraft:cobblestone", 0.05);
            defaultObj.addProperty("minecraft:stone", 0.1);
            defaultObj.addProperty("minecraft:deepslate", 0.1);

            Files.writeString(file, GSON.toJson(defaultObj));
        }

        baseValues.clear();
        JsonObject obj = GSON.fromJson(Files.readString(file), JsonObject.class);
        for (String key : obj.keySet()) {
            ResourceLocation loc = ResourceLocation.tryParse(key);
            if (loc == null) {
                Constants.LOG.warn("Invalid item resource location in trader_item_values.json: {}", key);
                continue;
            }
            Item item = BuiltInRegistries.ITEM.get(loc);
            if (item != Items.AIR) {
                baseValues.put(item, obj.get(key).getAsDouble());
            }
        }
    }

    private void loadBlacklist() throws IOException {
        Path file = configDir.resolve("trader_blacklist.json");
        if (!Files.exists(file)) {
            JsonArray defaultArr = new JsonArray();

            // --- Admin / Creative Blocks ---
            defaultArr.add("minecraft:bedrock");
            defaultArr.add("minecraft:barrier");
            defaultArr.add("minecraft:command_block");
            defaultArr.add("minecraft:chain_command_block");
            defaultArr.add("minecraft:repeating_command_block");
            defaultArr.add("minecraft:structure_block");
            defaultArr.add("minecraft:structure_void");
            defaultArr.add("minecraft:jigsaw");
            defaultArr.add("minecraft:light");

            // --- Common / Spam Blocks ---
            defaultArr.add("minecraft:dirt");
            defaultArr.add("minecraft:coarse_dirt");
            defaultArr.add("minecraft:rooted_dirt");
            defaultArr.add("minecraft:grass_block");
            defaultArr.add("minecraft:podzol");
            defaultArr.add("minecraft:mycelium");
            defaultArr.add("minecraft:sand");
            defaultArr.add("minecraft:red_sand");
            defaultArr.add("minecraft:gravel");
            defaultArr.add("minecraft:netherrack");
            defaultArr.add("minecraft:end_stone");
            defaultArr.add("minecraft:tuff");
            defaultArr.add("minecraft:calcite");

            // --- Worthless Vegetation ---
            defaultArr.add("minecraft:dead_bush");
            defaultArr.add("minecraft:fern");
            defaultArr.add("minecraft:tall_grass");
            defaultArr.add("minecraft:seagrass");
            defaultArr.add("minecraft:kelp");

            // --- Miscellaneous ---
            defaultArr.add("minecraft:poisonous_potato");

            Files.writeString(file, GSON.toJson(defaultArr));
        }

        blacklist.clear();
        JsonArray arr = GSON.fromJson(Files.readString(file), JsonArray.class);
        for (JsonElement el : arr) {
            ResourceLocation loc = ResourceLocation.tryParse(el.getAsString());
            if (loc == null) {
                Constants.LOG.warn("Invalid item resource location in trader_blacklist.json: {}", el.getAsString());
                continue;
            }
            Item item = BuiltInRegistries.ITEM.get(loc);
            if (item != Items.AIR) {
                blacklist.add(item);
            }
        }
    }

    public void save() {
        try {
            Files.createDirectories(configDir);
            JsonObject valObj = new JsonObject();
            for (Map.Entry<Item, Double> entry : baseValues.entrySet()) {
                valObj.addProperty(BuiltInRegistries.ITEM.getKey(entry.getKey()).toString(), entry.getValue());
            }
            Files.writeString(configDir.resolve("trader_item_values.json"), GSON.toJson(valObj));

            JsonArray blArr = new JsonArray();
            for (Item item : blacklist) {
                blArr.add(BuiltInRegistries.ITEM.getKey(item).toString());
            }
            Files.writeString(configDir.resolve("trader_blacklist.json"), GSON.toJson(blArr));

        } catch (IOException e) {
            Constants.LOG.error("Failed to save trader economy config", e);
        }
    }

    private void loadTraderNames() throws IOException {
        Path file = configDir.resolve("trader_names.json");
        if (!Files.exists(file)) {
            JsonArray defaultArr = new JsonArray();
            defaultArr.add("Gilbert");
            defaultArr.add("Martha");
            defaultArr.add("Ezra");
            defaultArr.add("Finn");
            defaultArr.add("Iris");
            defaultArr.add("Hugo");
            defaultArr.add("Clara");
            defaultArr.add("Oscar");
            defaultArr.add("Petra");
            defaultArr.add("Emil");
            defaultArr.add("Rufus");
            defaultArr.add("Mabel");
            defaultArr.add("Jasper");
            defaultArr.add("Ada");
            defaultArr.add("Felix");
            defaultArr.add("Nora");
            defaultArr.add("Silas");
            defaultArr.add("Elara");
            defaultArr.add("Otto");
            defaultArr.add("Hazel");
            Files.writeString(file, GSON.toJson(defaultArr));
        }

        traderNames.clear();
        JsonArray arr = GSON.fromJson(Files.readString(file), JsonArray.class);
        for (JsonElement el : arr) {
            String name = el.getAsString().trim();
            if (!name.isEmpty()) {
                traderNames.add(name);
            }
        }
    }

    /**
     * Returns a random trader name from the configured list, or null if names are
     * empty.
     */
    public String getRandomName(RandomSource random) {
        if (traderNames.isEmpty())
            return null;
        return traderNames.get(random.nextInt(traderNames.size()));
    }

    public boolean isBlacklisted(Item item) {
        return blacklist.contains(item);
    }

    public void setBlacklisted(Item item, boolean blacklisted) {
        if (blacklisted)
            blacklist.add(item);
        else
            blacklist.remove(item);
        clearCache();
        save();
    }

    public Double getBaseValue(Item item) {
        return baseValues.get(item);
    }

    public Map<Item, Double> getBaseValues() {
        return Collections.unmodifiableMap(baseValues);
    }

    public void setValue(Item item, double value) {
        baseValues.put(item, value);
        clearCache();
        save();
    }

    public void removeValue(Item item) {
        baseValues.remove(item);
        clearCache();
        save();
    }

    /**
     * Tries to evaluate the value of an item.
     * Returns null if no value can be found or calculated.
     */
    public Double evaluateItem(Item item, RecipeManager recipeManager, ServerLevel level) {
        if (isBlacklisted(item) || uncalculableCache.contains(item))
            return null;

        Double base = null;
        if (baseValues.containsKey(item)) {
            base = baseValues.get(item);
        } else if (calculatedCache.containsKey(item)) {
            base = calculatedCache.get(item);
        } else if (recipeManager != null) {
            Double calc = calculateFromRecipe(item, recipeManager, new HashSet<>());
            if (calc != null) {
                calculatedCache.put(item, calc);
                base = calc;
            } else {
                uncalculableCache.add(item);
            }
        }

        if (base == null) {
            return null;
        }

        if (level != null) {
            double multiplier = NpcEconomySavedData.get(level).getDemandMultiplier(item, level);
            return base * multiplier;
        }

        return base;
    }

    private Double calculateFromRecipe(Item target, RecipeManager recipeManager, Set<Item> visited) {
        if (!visited.add(target)) {
            return null;
        }

        for (RecipeHolder<?> holder : recipeManager.getRecipes()) {
            if (holder.value() instanceof Recipe<?> recipe) {
                boolean validRecipeType = recipe instanceof CraftingRecipe
                        || recipe instanceof AbstractCookingRecipe
                        || recipe instanceof SingleItemRecipe;
                if (!validRecipeType) {
                    continue;
                }

                ItemStack resultItem;
                try {
                    resultItem = recipe.getResultItem(null);
                } catch (Exception e) {
                    continue;
                }
                if (resultItem != null && resultItem.getItem() == target) {
                    double totalValue = 0;
                    boolean valid = true;

                    for (Ingredient ingredient : recipe.getIngredients()) {
                        if (ingredient.isEmpty()) {
                            continue;
                        }

                        ItemStack[] items = ingredient.getItems();
                        if (items.length == 0) {
                            valid = false;
                            break;
                        }

                        Item ingItem = items[0].getItem();
                        if (isBlacklisted(ingItem) || uncalculableCache.contains(ingItem)) {
                            valid = false;
                            break;
                        }

                        Double ingValue = baseValues.get(ingItem);
                        if (ingValue == null) {
                            ingValue = calculatedCache.get(ingItem);
                        }
                        if (ingValue == null) {
                            ingValue = calculateFromRecipe(ingItem, recipeManager, visited);
                        }
                        if (ingValue == null) {
                            valid = false;
                            break;
                        }
                        totalValue += ingValue;
                    }

                    if (valid && totalValue > 0) {
                        double baseCost = totalValue / Math.max(1, resultItem.getCount());
                        double bonus = TraderConfig.DYNAMIC_PRICING_CRAFTING_BONUS.get();
                        visited.remove(target);
                        return baseCost * (1.0 + bonus);
                    }
                }
            }
        }

        visited.remove(target);
        return null;
    }
}
