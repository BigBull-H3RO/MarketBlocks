package de.bigbull.marketblocks.feature.trader.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.TraderConfig;
import de.bigbull.marketblocks.platform.Services;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
import net.minecraft.core.Holder;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads and evaluates Trader NPC item base values, crafting-derived prices, blacklist, and names.
 */
public class TraderEconomyManager {
    private static final TraderEconomyManager INSTANCE = new TraderEconomyManager();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_RECIPE_DEPTH = 8;

    private final Map<Item, Double> baseValues = new HashMap<>();
    private final Set<Item> blacklist = new HashSet<>();
    private final Map<Item, Double> calculatedCache = new HashMap<>();
    private final Set<Item> uncalculableCache = new HashSet<>();
    private final List<String> traderNames = new ArrayList<>();
    private final Map<Item, List<RecipeEntry>> recipesByOutput = new HashMap<>();

    private final Path configDir;
    private RecipeManager cachedRecipeManager;
    private double cachedCraftingBonus = Double.NaN;

    private record RecipeEntry(Recipe<?> recipe, int resultCount) {
    }

    private TraderEconomyManager() {
        this.configDir = Services.PLATFORM.getConfigDirectory().resolve(Constants.MOD_ID).resolve("trader");
    }

    public static TraderEconomyManager get() {
        return INSTANCE;
    }

    public void clearCache() {
        calculatedCache.clear();
        uncalculableCache.clear();
        recipesByOutput.clear();
        cachedRecipeManager = null;
        cachedCraftingBonus = Double.NaN;
    }

    public void load() {
        try {
            Files.createDirectories(configDir);
            migrateOldFiles();
        } catch (Exception e) {
            Constants.LOG.error("Failed to prepare trader economy config directory", e);
            clearCache();
            return;
        }

        try {
            loadValues();
        } catch (Exception e) {
            Constants.LOG.error("Failed to load trader_item_values.json", e);
        }

        try {
            loadBlacklist();
        } catch (Exception e) {
            Constants.LOG.error("Failed to load trader_blacklist.json", e);
        }

        try {
            loadTraderNames();
        } catch (Exception e) {
            Constants.LOG.error("Failed to load trader_names.json", e);
        }

        clearCache();
    }

    private void migrateOldFiles() {
        Path oldDir = Services.PLATFORM.getConfigDirectory().resolve(Constants.MOD_ID);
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

            defaultObj.addProperty("minecraft:nether_star", 300.0);
            defaultObj.addProperty("minecraft:elytra", 250.0);
            defaultObj.addProperty("minecraft:dragon_breath", 8.0);
            defaultObj.addProperty("minecraft:wither_skeleton_skull", 35.0);
            defaultObj.addProperty("minecraft:heart_of_the_sea", 60.0);
            defaultObj.addProperty("minecraft:trident", 120.0);
            defaultObj.addProperty("minecraft:sponge", 15.0);
            defaultObj.addProperty("minecraft:end_crystal", 50.0);
            defaultObj.addProperty("minecraft:dragon_head", 100.0);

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

            defaultObj.addProperty("minecraft:gunpowder", 1.0);
            defaultObj.addProperty("minecraft:bone", 0.5);
            defaultObj.addProperty("minecraft:string", 0.3);
            defaultObj.addProperty("minecraft:spider_eye", 0.5);
            defaultObj.addProperty("minecraft:rotten_flesh", 0.2);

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
        if (obj == null) {
            return;
        }
        for (String key : obj.keySet()) {
            ResourceLocation loc = ResourceLocation.tryParse(key);
            if (loc == null) {
                Constants.LOG.warn("Invalid item resource location in trader_item_values.json: {}", key);
                continue;
            }
            Item item = BuiltInRegistries.ITEM.getValue(loc);
            if (item == Items.AIR) {
                continue;
            }
            JsonElement el = obj.get(key);
            if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                double val = el.getAsDouble();
                if (Double.isFinite(val) && val > 0.0) {
                    baseValues.put(item, val);
                } else {
                    Constants.LOG.warn("Ignoring non-positive or non-finite item value for {} in trader_item_values.json", key);
                }
            }
        }
    }

    private void loadBlacklist() throws IOException {
        Path file = configDir.resolve("trader_blacklist.json");
        if (!Files.exists(file)) {
            JsonArray defaultArr = new JsonArray();

            defaultArr.add("minecraft:bedrock");
            defaultArr.add("minecraft:barrier");
            defaultArr.add("minecraft:command_block");
            defaultArr.add("minecraft:chain_command_block");
            defaultArr.add("minecraft:repeating_command_block");
            defaultArr.add("minecraft:structure_block");
            defaultArr.add("minecraft:structure_void");
            defaultArr.add("minecraft:jigsaw");
            defaultArr.add("minecraft:light");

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

            defaultArr.add("minecraft:dead_bush");
            defaultArr.add("minecraft:fern");
            defaultArr.add("minecraft:tall_grass");
            defaultArr.add("minecraft:seagrass");
            defaultArr.add("minecraft:kelp");

            defaultArr.add("minecraft:poisonous_potato");

            Files.writeString(file, GSON.toJson(defaultArr));
        }

        blacklist.clear();
        JsonArray arr = GSON.fromJson(Files.readString(file), JsonArray.class);
        if (arr == null) {
            return;
        }
        for (JsonElement el : arr) {
            if (el == null || !el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
                continue;
            }
            ResourceLocation loc = ResourceLocation.tryParse(el.getAsString());
            if (loc == null) {
                Constants.LOG.warn("Invalid item resource location in trader_blacklist.json: {}", el.getAsString());
                continue;
            }
            Item item = BuiltInRegistries.ITEM.getValue(loc);
            if (item != Items.AIR) {
                blacklist.add(item);
            }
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
        if (arr == null) {
            return;
        }
        for (JsonElement el : arr) {
            if (el == null || !el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
                continue;
            }
            String name = el.getAsString().trim();
            if (!name.isEmpty()) {
                traderNames.add(name);
            }
        }
    }

    public String getRandomName(RandomSource random) {
        if (traderNames.isEmpty()) {
            return null;
        }
        return traderNames.get(random.nextInt(traderNames.size()));
    }

    public boolean isBlacklisted(Item item) {
        return blacklist.contains(item);
    }

    public Double getBaseValue(Item item) {
        return baseValues.get(item);
    }

    public Map<Item, Double> getBaseValues() {
        return Collections.unmodifiableMap(baseValues);
    }

    public @Nullable Double evaluateItem(Item item, RecipeManager recipeManager, @Nullable ServerLevel level) {
        return evaluateItem(item, recipeManager, level != null ? level.registryAccess() : null, level);
    }

    public @Nullable Double evaluateItem(
            Item item,
            RecipeManager recipeManager,
            @Nullable HolderLookup.Provider registries,
            @Nullable ServerLevel level) {
        if (item == null || isBlacklisted(item)) {
            return null;
        }

        double craftingBonus = TraderConfig.DYNAMIC_PRICING_CRAFTING_BONUS.get();
        if (!Double.isFinite(craftingBonus) || craftingBonus < 0.0) {
            craftingBonus = 0.0;
        }
        if (Double.compare(craftingBonus, cachedCraftingBonus) != 0) {
            calculatedCache.clear();
            uncalculableCache.clear();
            cachedCraftingBonus = craftingBonus;
        }

        if (uncalculableCache.contains(item)) {
            return null;
        }

        Double base = baseValues.get(item);
        if (base == null) {
            base = calculatedCache.get(item);
        }
        if (base == null && recipeManager != null && registries != null) {
            ensureRecipeIndex(recipeManager, level);
            Double calc = calculateFromRecipe(item, craftingBonus, new HashSet<>(), 0);
            if (calc != null && Double.isFinite(calc) && calc > 0.0) {
                calculatedCache.put(item, calc);
                base = calc;
            } else {
                uncalculableCache.add(item);
            }
        }

        if (base == null || !Double.isFinite(base) || base <= 0.0) {
            return null;
        }
        if (level != null) {
            double multiplier = NpcEconomySavedData.get(level).getDemandMultiplier(item, level);
            return base * multiplier;
        }
        return base;
    }

    @SuppressWarnings("deprecation")
    private void ensureRecipeIndex(RecipeManager recipeManager, @Nullable ServerLevel level) {
        if (recipeManager == cachedRecipeManager && !recipesByOutput.isEmpty()) {
            return;
        }
        recipesByOutput.clear();
        calculatedCache.clear();
        uncalculableCache.clear();
        cachedRecipeManager = recipeManager;

        ContextMap contextMap = level != null ? SlotDisplayContext.fromLevel(level)
                : new ContextMap.Builder().create(SlotDisplayContext.CONTEXT);

        for (RecipeHolder<?> holder : recipeManager.getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (!(recipe instanceof CraftingRecipe || recipe instanceof AbstractCookingRecipe || recipe instanceof SingleItemRecipe)) {
                continue;
            }
            ItemStack resultItem = ItemStack.EMPTY;
            for (RecipeDisplay display : recipe.display()) {
                resultItem = display.result().resolveForFirstStack(contextMap);
                if (!resultItem.isEmpty()) {
                    break;
                }
            }
            if (resultItem.isEmpty()) {
                continue;
            }
            recipesByOutput.computeIfAbsent(resultItem.getItem(), ignored -> new ArrayList<>())
                    .add(new RecipeEntry(recipe, Math.max(1, resultItem.getCount())));
        }
    }

    private @Nullable Double calculateFromRecipe(Item target, double craftingBonus, Set<Item> visited, int depth) {
        if (depth > MAX_RECIPE_DEPTH || isBlacklisted(target) || uncalculableCache.contains(target)) {
            return null;
        }
        Double cached = baseValues.get(target);
        if (cached != null) {
            return cached;
        }
        cached = calculatedCache.get(target);
        if (cached != null) {
            return cached;
        }
        if (!visited.add(target)) {
            return null;
        }

        List<RecipeEntry> candidates = recipesByOutput.getOrDefault(target, List.of());
        for (RecipeEntry entry : candidates) {
            double totalValue = 0.0;
            boolean valid = true;

            for (Ingredient ingredient : entry.recipe().placementInfo().ingredients()) {
                if (ingredient.isEmpty()) {
                    continue;
                }
                List<Holder<Item>> items = ingredient.items().toList();
                if (items.isEmpty()) {
                    valid = false;
                    break;
                }

                Double bestIngValue = null;
                for (Holder<Item> option : items) {
                    Item ingItem = option.value();
                    if (ingItem == Items.AIR || isBlacklisted(ingItem) || uncalculableCache.contains(ingItem)) {
                        continue;
                    }
                    Double ingValue = calculateFromRecipe(ingItem, craftingBonus, visited, depth + 1);
                    if (ingValue != null && Double.isFinite(ingValue) && ingValue > 0.0
                            && (bestIngValue == null || ingValue < bestIngValue)) {
                        bestIngValue = ingValue;
                    }
                }
                if (bestIngValue == null) {
                    valid = false;
                    break;
                }
                totalValue += bestIngValue;
            }

            if (valid && Double.isFinite(totalValue) && totalValue > 0.0) {
                double resultValue = (totalValue / entry.resultCount()) * (1.0 + craftingBonus);
                if (Double.isFinite(resultValue) && resultValue > 0.0) {
                    calculatedCache.put(target, resultValue);
                    visited.remove(target);
                    return resultValue;
                }
            }
        }

        visited.remove(target);
        return null;
    }
}
