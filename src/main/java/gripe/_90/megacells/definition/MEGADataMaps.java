package gripe._90.megacells.definition;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import gripe._90.megacells.MEGACells;
import gripe._90.megacells.misc.CompressionOverride;

public final class MEGADataMaps {
    public static final DataMapType<Item, Item> COMPRESSION_OVERRIDE = DataMapType.builder(
                    MEGACells.makeId("compression_overrides"), Registries.ITEM, CompressionOverride.CODEC)
            .build();
}
