package gripe._90.megacells.datagen.integration;

import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import gripe._90.megacells.MEGACells;
import gripe._90.megacells.definition.MEGAItems;
import gripe._90.megacells.integration.Addons;
import io.github.projectet.ae2things.item.AETItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.conditions.ModLoadedCondition;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class AE2ThingsIntegrationData extends RecipeProvider {
    public static final ItemLike DISK_HOUSING = AETItems.DISK_HOUSING;

    public AE2ThingsIntegrationData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    public static List<ItemLike> getCells() {
        return List.of(
                AETItems.DISK_DRIVE_1K,
                AETItems.DISK_DRIVE_4K,
                AETItems.DISK_DRIVE_16K,
                AETItems.DISK_DRIVE_64K,
                AETItems.DISK_DRIVE_256K);
    }

    public static void recipes(RecipeOutput output) {
        var conditional = output.withConditions(new ModLoadedCondition(Addons.AE2THINGS.getModId()));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, MEGAItems.MEGA_DISK_HOUSING)
                .pattern("aba")
                .pattern("b b")
                .pattern("cdc")
                .define('a', AEBlocks.QUARTZ_VIBRANT_GLASS)
                .define('b', AEItems.SKY_DUST)
                .define('c', Items.NETHERITE_INGOT)
                .define('d', MEGAItems.SKY_STEEL_INGOT)
                .unlockedBy("has_cell_component_256k", has(AEItems.CELL_COMPONENT_256K))
                .save(conditional, MEGACells.makeId("cells/mega_disk_housing"));
    }
}
