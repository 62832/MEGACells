package gripe._90.megacells.test;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;

import gripe._90.megacells.definition.MEGAComponents;
import gripe._90.megacells.definition.MEGAItems;
import gripe._90.megacells.misc.DecompressionPattern;

@ExtendWith(EphemeralTestServerProvider.class)
public class DecompressionPatternDecodeTest {
    @Test
    void decodesRegisteredPatternDefinition(MinecraftServer server) {
        var original = new DecompressionPattern(new ItemStack(Items.IRON_BLOCK), new ItemStack(Items.IRON_INGOT, 9));

        var decoded = PatternDetailsHelper.decodePattern(original.getDefinition(), server.overworld());

        assertThat(decoded).isInstanceOf(DecompressionPattern.class);
        assertThat(decoded.getDefinition()).isEqualTo(original.getDefinition());
        assertThat(decoded.getInputs()[0].getPossibleInputs()[0])
                .isEqualTo(original.getInputs()[0].getPossibleInputs()[0]);
        assertThat(decoded.getOutputs()).isEqualTo(original.getOutputs());
    }

    @Test
    void ignoresDefinitionsWithoutMegaPatternData(MinecraftServer server) {
        var ordinaryItem = new ItemStack(Items.STICK);

        assertThat(PatternDetailsHelper.isEncodedPattern(ordinaryItem)).isFalse();
        assertThat(PatternDetailsHelper.decodePattern(AEItemKey.of(ordinaryItem), server.overworld()))
                .isNull();
    }

    @Test
    void rejectsEmptyPatternInputs(MinecraftServer server) {
        var malformed = MEGAItems.SKY_STEEL_INGOT.stack();
        malformed.set(
                MEGAComponents.ENCODED_DECOMPRESSION_PATTERN,
                new DecompressionPattern.Encoded(ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT)));

        assertThat(PatternDetailsHelper.decodePattern(AEItemKey.of(malformed), server.overworld()))
                .isNull();
    }
}
