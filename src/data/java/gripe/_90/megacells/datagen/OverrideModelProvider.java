package gripe._90.megacells.datagen;

import java.util.List;
import java.util.stream.Stream;

import org.jetbrains.annotations.NotNull;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Holder;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import appeng.core.AppEng;

import gripe._90.megacells.MEGACells;
import gripe._90.megacells.integration.Addons;

public class OverrideModelProvider extends ModelProvider {
    private static final List<String> TIERS = List.of("1k", "4k", "16k", "64k", "256k");
    private static final Material LED = new Material(AppEng.makeId("item/storage_cell_led"));

    public OverrideModelProvider(PackOutput output) {
        super(output, MEGACells.MODID);
    }

    // This pack only overrides AE2's and other add-ons' own cell item models, not anything under MEGA's namespace,
    // so opt out of the strict coverage validation the base class would otherwise enforce.
    @NotNull
    @Override
    protected Stream<? extends Holder<Block>> getKnownBlocks() {
        return Stream.empty();
    }

    @NotNull
    @Override
    protected Stream<? extends Holder<Item>> getKnownItems() {
        return Stream.empty();
    }

    @Override
    protected void registerModels(@NotNull BlockModelGenerators blockModels, @NotNull ItemModelGenerators itemModels) {
        cells(itemModels, AppEng.MOD_ID, "item_cell_housing", "item_storage_cell");
        cells(itemModels, AppEng.MOD_ID, "fluid_cell_housing", "fluid_storage_cell");

        cells(itemModels, Addons.APPMEK.getModId(), "chemical_cell_housing", "chemical_storage_cell");
        cells(itemModels, Addons.APPBOT.getModId(), "mana_cell_housing", "mana_storage_cell");
        cells(itemModels, Addons.ARSENG.getModId(), "source_cell_housing", "source_storage_cell");
        cells(itemModels, Addons.APPEX.getModId(), "experience_cell_housing", "experience_storage_cell");
        cells(itemModels, Addons.APPLIEDSOUL.getModId(), "soul_cell_housing", "soul_storage_cell");

        cells(itemModels, "ae2things", "disk_housing", "disk_drive");
    }

    private void cells(ItemModelGenerators itemModels, String namespace, String housingID, String cellPrefix) {
        var housing = new Material(Identifier.fromNamespaceAndPath(namespace, "item/" + housingID));

        for (var tier : TIERS) {
            var cell = Identifier.fromNamespaceAndPath(namespace, "item/" + cellPrefix + "_" + tier);
            var side = new Material(AppEng.makeId("item/storage_cell_side_" + tier));
            itemModels.generateLayeredItem(cell, housing, LED, side);
        }
    }

    @NotNull
    @Override
    public String getName() {
        return "Item Models (Classic Cell Colours)";
    }
}
