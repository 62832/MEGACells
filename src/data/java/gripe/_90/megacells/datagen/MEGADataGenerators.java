package gripe._90.megacells.datagen;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.loading.DatagenModLoader;

import gripe._90.megacells.MEGACells;
import gripe._90.megacells.datagen.integration.DummyObjects;

@Mod(value = MEGACells.MODID, dist = Dist.CLIENT)
public class MEGADataGenerators {
    public MEGADataGenerators(IEventBus eventBus) {
        if (DatagenModLoader.isRunningDataGen()) {
            DummyObjects.init(eventBus);
            eventBus.addListener(MEGADataGenerators::onGatherData);
        }
    }

    @SubscribeEvent
    public static void onGatherData(GatherDataEvent event) {
        var generator = event.getGenerator();

        var output = generator.getPackOutput();
        generator.addProvider(event.includeClient(), new MEGALanguageProvider(output));

        var existing = event.getExistingFileHelper();
        generator.addProvider(event.includeClient(), new MEGAModelProvider(output, existing));

        var registries = event.getLookupProvider();
        generator.addProvider(event.includeServer(), new MEGARecipeProvider(output, registries));
        generator.addProvider(event.includeServer(), new MEGALootProvider(output, registries));
        generator.addProvider(event.includeServer(), new MEGADataMapProvider(output, registries));

        var blockTags = new MEGATagProvider.Blocks(output, registries, existing);
        generator.addProvider(event.includeServer(), blockTags);
        generator.addProvider(
                event.includeServer(),
                new MEGATagProvider.Items(output, registries, blockTags.contentsGetter(), existing));

        generator.addProvider(
                event.includeClient(),
                new OverrideModelProvider(generator.getPackOutput("optional_cell_colours"), existing));
    }
}
