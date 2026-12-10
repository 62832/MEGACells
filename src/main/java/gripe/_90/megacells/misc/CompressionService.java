package gripe._90.megacells.misc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridServices;
import appeng.api.stacks.AEItemKey;
import appeng.util.CraftingRecipeUtil;

import gripe._90.megacells.definition.MEGADataMaps;

public class CompressionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(CompressionService.class);
    private static final CompressionChain EMPTY = new CompressionChain(List.of());

    /**
     * Each chain is a list of "variants", where each variant consists of the item itself along with an associated value
     * dictating how much of the previous variant's item is needed to compress into that variant. This value will be
     * between 1 and 9 (inclusive) for any given item, or just 1 for the smallest base variant.
     */
    private static final List<CompressionChain> chains = new ArrayList<>();

    private static final Map<AEItemKey, CompressionChain> cachedChains = new WeakHashMap<>();

    public static void init() {
        PatternDetailsHelper.registerDecoder(DecompressionPatternDecoder.INSTANCE);
        GridServices.register(DecompressionService.class, DecompressionService.class);

        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> {
            var server = event.getServer();
            loadRecipes(server.getRecipeManager(), server.registryAccess());
        });

        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, event -> {
            // Only rebuild cache in the event of a data pack /reload and not when a new player joins
            if (event.getPlayer() == null) {
                var server = event.getPlayerList().getServer();
                loadRecipes(server.getRecipeManager(), server.registryAccess());
                PacketDistributor.sendToAllPlayers(new SyncCompressionChainsPacket(chains));
            } else {
                PacketDistributor.sendToPlayer(event.getPlayer(), new SyncCompressionChainsPacket(chains));
            }
        });
    }

    /**
     * Retrieves a compression chain containing a given item as any of its "variants".
     *
     * @param item The item to retrieve a corresponding chain for.
     * @return The {@link CompressionChain} corresponding to this item, or the {@code EMPTY} chain if no real chain
     * exists for it or the given item was {@code null}.
     */
    @NotNull
    public static CompressionChain getChain(@Nullable AEItemKey item) {
        if (item == null) {
            return EMPTY;
        }

        var cached = cachedChains.get(item);

        if (cached != null) {
            return cached;
        }

        for (var chain : chains) {
            if (chain.containsVariant(item)) {
                for (var j = 0; j < chain.size(); j++) {
                    cachedChains.put(AEItemKey.of(chain.getItem(j)), chain);
                }

                return chain;
            }
        }

        cachedChains.put(item, EMPTY);
        return EMPTY;
    }

    /**
     * Synchronises chains gathered on the server to connected clients. Required in order for the compression
     * <b>cutoff</b> feature of Bulk Cells to be accessible to clients playing on a multiplayer server.
     */
    public static void syncToClient(SyncCompressionChainsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            chains.clear();
            cachedChains.clear();
            chains.addAll(packet.chains());
        });
    }

    /**
     * (Re-)Initialises all compression chains upon initial server start-up, and upon any datapack {@code /reload}s in
     * case of any crafting recipes changing which may differ from those used to generate previous chains.
     */
    private static void loadRecipes(RecipeManager recipeManager, RegistryAccess access) {
        // Clear old chain cache in case of the server restarting or recipes being reloaded
        chains.clear();
        cachedChains.clear();

        var compressed = new ArrayList<CraftingRecipe>();
        var decompressed = new ArrayList<CraftingRecipe>();
        var overrides = new ArrayList<CompressionOverride>();

        for (var recipe : recipeManager.recipeMap().byType(RecipeType.CRAFTING)) {
            if (isCompressionRecipe(recipe.value(), access)) {
                compressed.add(recipe.value());
            } else if (isDecompressionRecipe(recipe.value())) {
                decompressed.add(recipe.value());
            }
        }

        compressed.removeIf(recipe -> isIrreversible(recipe, decompressed, overrides, access));
        decompressed.removeIf(recipe -> isIrreversible(recipe, compressed, overrides, access));

        // Keep a copy of the overrides list for logging purposes
        var initialOverrides = List.copyOf(overrides);

        // Prioritise recipes whose ingredients have only one potential item, to try and mitigate situations where items
        // have not been unified properly and some (modded) item's subsequent variant is of an identical resource from
        // a different mod than intended
        var ingredientSize = Comparator.<CraftingRecipe>comparingInt(
                r -> stacks(ingredients(r).getFirst()).size());
        compressed.sort(ingredientSize);
        decompressed.sort(ingredientSize);

        while (!compressed.isEmpty()) {
            var base = result(compressed.removeFirst()).copy();
            decompressed.removeIf(recipe -> ItemStack.isSameItemSameComponents(base, result(recipe)));
            chains.add(generateChain(base, compressed, decompressed, overrides, access));
        }

        LOGGER.info(
                "Initialised bulk compression. Gathered {} compression chains, with {} overrides.",
                chains.size(),
                initialOverrides.size() - overrides.size());
    }

    /**
     * Generates and returns a new {@link CompressionChain} given an initial "base variant" item, two lists of
     * "compression" and "decompression" recipe candidates and a list of "overrides" gathered previously. Operates
     * destructively on the given recipe lists in order to remove corresponding "opposite" recipes and prevent further
     * unnecessary reiterations with items already put into a previous chain.
     */
    private static CompressionChain generateChain(
            ItemStack baseVariant,
            List<CraftingRecipe> compressed,
            List<CraftingRecipe> decompressed,
            List<CompressionOverride> overrides,
            RegistryAccess access) {
        var lowerList = new ArrayList<ItemStack>();
        lowerList.add(baseVariant);

        var stackHashes = new ArrayList<Integer>();
        stackHashes.add(ItemStack.hashItemAndComponents(baseVariant));

        for (var lower = getNextVariant(baseVariant, decompressed, overrides, false, access); lower != null; ) {
            var stack = lower;

            if (stackHashes.contains(ItemStack.hashItemAndComponents(stack))) {
                if (stack.getCount() != 1) {
                    LOGGER.warn(
                            "Duplicate lower compression variant detected: {}. Check any recipe involving this item for problems.",
                            stack);
                }

                break;
            }

            lowerList.add(stack);
            compressed.removeIf(recipe -> ItemStack.isSameItemSameComponents(stack, result(recipe)));
            lower = getNextVariant(stack, decompressed, overrides, false, access);
        }

        var variantList = new ArrayList<ItemStack>();

        for (var i = lowerList.size(); i > 0; i--) {
            variantList.add(lowerList
                    .get(i - 1)
                    .copyWithCount(lowerList.get((i) % lowerList.size()).getCount()));
        }

        for (var higher = getNextVariant(baseVariant, compressed, overrides, true, access); higher != null; ) {
            if (stackHashes.contains(ItemStack.hashItemAndComponents(higher))) {
                if (higher.getCount() != 1) {
                    LOGGER.warn(
                            "Duplicate higher compression variant detected: {}. Check any recipe involving this item for problems.",
                            higher);
                }

                break;
            }

            var stack = higher;
            variantList.add(stack);
            decompressed.removeIf(recipe -> ItemStack.isSameItemSameComponents(stack, result(recipe)));
            higher = getNextVariant(stack, compressed, overrides, true, access);
        }

        var chain = new CompressionChain(variantList);
        LOGGER.debug("Gathered bulk compression chain: {}", chain);
        return chain;
    }

    /**
     * Retrieves the "next" variant for a given item based on a given list of recipes and overrides, and whether the
     * recipes given are "compression" or "decompression" recipes.
     */
    private static ItemStack getNextVariant(
            ItemStack item,
            List<CraftingRecipe> recipes,
            List<CompressionOverride> overrides,
            boolean compressed,
            RegistryAccess access) {
        for (var override : overrides) {
            if (compressed && ItemStack.isSameItemSameComponents(override.smaller(), item)) {
                overrides.remove(override);
                return override.larger();
            }

            if (!compressed && ItemStack.isSameItemSameComponents(override.larger(), item)) {
                overrides.remove(override);
                return override.smaller();
            }
        }

        for (var recipe : recipes) {
            for (var input : stacks(ingredients(recipe).getFirst())) {
                if (ItemStack.isSameItemSameComponents(item, input)) {
                    recipes.remove(recipe);
                    return result(recipe)
                            .copyWithCount(
                                    compressed
                                            ? ingredients(recipe).size()
                                            : result(recipe).getCount());
                }
            }
        }

        return null;
    }

    /**
     * Tests that a given recipe is a "decompression" recipe, i.e. a recipe with only a single ingredient presumably
     * being split into some quantity of a "smaller" result item.
     */
    private static boolean isDecompressionRecipe(CraftingRecipe recipe) {
        return ingredients(recipe).size() == 1;
    }

    /**
     * Tests that a given recipe is a "compression" recipe, i.e. a recipe where every non-empty ingredient is the same
     * and corresponds to the same set of item values. It is assumed that at least one such ingredient is being crafted
     * up into a "larger" item such as a storage block, of which no more than one (1) of this resulting item should be
     * crafted.
     */
    private static boolean isCompressionRecipe(CraftingRecipe recipe, RegistryAccess access) {
        if (result(recipe).getCount() != 1) {
            return false;
        }

        var ingredients = ingredients(recipe).stream().distinct().toList();

        if (ingredients.isEmpty()) {
            return false;
        }

        if (ingredients.size() == 1) {
            return true;
        }

        // Check further for any odd cases such as certain mods' metal ingot/block recipes post-unification
        var first = stacks(ingredients.getFirst());

        for (var i = 1; i < ingredients.size(); i++) {
            var stacks = stacks(ingredients.get(i));

            if (stacks.size() != first.size()) {
                return false;
            }

            for (var j = 0; j < stacks.size(); j++) {
                if (!ItemStack.isSameItemSameComponents(stacks.get(j), first.get(j))) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Tests a given recipe against a list of corresponding candidate recipes in the opposite direction to check whether
     * the initial recipe is (ir)reversible. In other words, given a compression recipe and a list of candidate
     * <b>de</b>compression recipes (without accounting for overrides), this method returns {@code true} if there is no
     * corresponding decompression recipe which can be carried out to "reverse" the result of the initial compression
     * recipe and hence restore the original quantity of the smaller variant item previously compressed.
     */
    private static boolean isIrreversible(
            CraftingRecipe recipe,
            List<CraftingRecipe> candidates,
            List<CompressionOverride> overrides,
            RegistryAccess access) {
        if (overrideRecipe(recipe, overrides, access)) {
            return false;
        }

        var testInput = stacks(ingredients(recipe).getFirst());
        var testOutput = result(recipe).getItem();

        for (var candidate : candidates) {
            var input = stacks(ingredients(candidate).getFirst());
            var output = result(candidate).getItem();

            var compressible = false;
            var decompressible = false;

            for (var i : input) {
                if (i.is(testOutput) && !isBlacklisted(i)) {
                    compressible = true;
                    break;
                }
            }

            for (var i : testInput) {
                if (i.is(output) && !isBlacklisted(i)) {
                    decompressible = true;
                    break;
                }
            }

            // spotless:off
            var sameQuantity = result(candidate).getCount() == ingredients(recipe).size()
                            && result(recipe).getCount() == ingredients(candidate).size();
            // spotless:on

            if (compressible && decompressible && sameQuantity) {
                return false;
            }
        }

        return true;
    }

    /**
     * It may be desirable for some items to be included as variants in a chain in spite of any recipes involving those
     * items not being reversible. Hence, we override any reversibility checks and generate a variant for such an item
     * based on its usually irreversible recipe.
     */
    private static boolean overrideRecipe(
            CraftingRecipe recipe, List<CompressionOverride> overrides, RegistryAccess access) {
        var output = result(recipe);

        if (isBlacklisted(output)) {
            return false;
        }

        var ingredients = ingredients(recipe);
        if (ingredients.isEmpty()) {
            return false;
        }

        for (var input : stacks(ingredients.getFirst())) {
            var inputVariant = input.typeHolder().getData(MEGADataMaps.COMPRESSION_OVERRIDE);

            if (inputVariant == null || inputVariant != output.getItem()) {
                continue;
            }

            var decompressed = isDecompressionRecipe(recipe);
            var larger = (decompressed ? input : output).copy();
            var smaller = decompressed ? output.copy() : input.copyWithCount(ingredients.size());

            var override = new CompressionOverride(larger, smaller);
            LOGGER.debug("Found bulk compression override: {}", override);
            overrides.add(override);

            return true;
        }

        return false;
    }

    /**
     * Conversely, it may be decided that some items should not be handled by the compression system at all and instead
     * excluded from any chains. In this case, a value of {@code "NONE"} for a given item within the overrides data map
     * (or equivalently, the "air" item that this value resolves to) specifies that this item should be excluded.
     */
    private static boolean isBlacklisted(ItemStack stack) {
        return stack.typeHolder().getData(MEGADataMaps.COMPRESSION_OVERRIDE) == Items.AIR;
    }

    private static List<Ingredient> ingredients(CraftingRecipe recipe) {
        return CraftingRecipeUtil.getIngredients(recipe).stream()
                .flatMap(Optional::stream)
                .toList();
    }

    private static List<ItemStack> stacks(Ingredient ingredient) {
        return ingredient
                .items()
                .map(holder -> holder.value().getDefaultInstance())
                .toList();
    }

    private static ItemStack result(CraftingRecipe recipe) {
        return CraftingRecipeUtil.getResult(recipe);
    }

    static String variantString(ItemStack stack) {
        var s = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();

        if (!stack.isComponentsPatchEmpty()) {
            s += "(*)";
        }

        return s;
    }
}
