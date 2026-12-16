package gripe._90.megacells.datagen;

import java.util.List;

import org.jetbrains.annotations.NotNull;

import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import appeng.core.AppEng;

import gripe._90.megacells.MEGACells;
import gripe._90.megacells.integration.Addons;

public class OverrideModelProvider extends ItemModelProvider {
    private static final List<String> TIERS = List.of("1k", "4k", "16k", "64k", "256k");

    public OverrideModelProvider(PackOutput output, ExistingFileHelper existing) {
        super(output, MEGACells.MODID, existing);
    }

    @Override
    protected void registerModels() {
        cells("item", null);
        cells("fluid", null);

        cells("chemical", Addons.APPMEK);
        cells("mana", Addons.APPBOT);
        cells("source", Addons.ARSENG);
        cells("experience", Addons.APPEX);
        cells("soul", Addons.APPLIEDSOUL);

        var diskHousing = ResourceLocation.fromNamespaceAndPath("ae2things", "item/disk_housing");
        existingFileHelper.trackGenerated(diskHousing, TEXTURE);

        for (var tier : TIERS) {
            singleTexture("ae2things:disk_drive_" + tier, mcLoc("item/generated"), "layer0", diskHousing)
                    .texture("layer1", AppEng.makeId("item/storage_cell_led"))
                    .texture("layer2", AppEng.makeId("item/storage_cell_side_" + tier));
        }
    }

    private void cells(String keyType, Addons addon) {
        var namespace = addon == null ? AppEng.MOD_ID : addon.getModId();

        for (var tier : TIERS) {
            var cell = ResourceLocation.fromNamespaceAndPath(namespace, keyType + "_storage_cell_" + tier);
            var housing = ResourceLocation.fromNamespaceAndPath(namespace, "item/" + keyType + "_cell_housing");
            existingFileHelper.trackGenerated(housing, TEXTURE);
            singleTexture(cell.toString(), mcLoc("item/generated"), "layer0", housing)
                    .texture("layer1", AppEng.makeId("item/storage_cell_led"))
                    .texture("layer2", AppEng.makeId("item/storage_cell_side_" + tier));
        }
    }

    @NotNull
    @Override
    public String getName() {
        return "Item Models (Classic Cell Colours)";
    }
}
