package gripe._90.megacells.integration.ae2things;

import java.util.function.Function;

import io.github.projectet.ae2things.item.DISKDrive;
import net.minecraft.world.item.Item;

import appeng.items.storage.StorageTier;

import gripe._90.megacells.integration.IntegrationHelper;

public class AE2ThingsIntegration implements IntegrationHelper {
    @Override
    public Function<Item.Properties, Item> createCell(StorageTier tier) {
        return p -> new DISKDrive(tier.componentSupplier().get(), tier.bytes() / 1024, tier.idleDrain());
    }
}
