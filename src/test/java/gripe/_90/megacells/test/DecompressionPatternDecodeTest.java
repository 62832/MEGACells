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
    void testDecodeValidPattern(MinecraftServer server) {
        var pattern = new DecompressionPattern(new ItemStack(Items.IRON_BLOCK), new ItemStack(Items.IRON_INGOT, 9));
        var decoded = PatternDetailsHelper.decodePattern(pattern.getDefinition(), server.overworld());
        assertThat(decoded).isInstanceOf(DecompressionPattern.class);
        assertThat(decoded.getDefinition()).isEqualTo(pattern.getDefinition());
        assertThat(decoded.getInputs()[0].getPossibleInputs()[0])
                .isEqualTo(pattern.getInputs()[0].getPossibleInputs()[0]);
        assertThat(decoded.getOutputs()).isEqualTo(pattern.getOutputs());
    }

    @Test
    void testIgnoreNonPattern(MinecraftServer server) {
        var ordinaryItem = new ItemStack(Items.STICK);
        assertThat(PatternDetailsHelper.isEncodedPattern(ordinaryItem)).isFalse();
        assertThat(PatternDetailsHelper.decodePattern(AEItemKey.of(ordinaryItem), server.overworld()))
                .isNull();
    }

    @Test
    void testIgnoreMalformedPatterns(MinecraftServer server) {
        var malformed1 = MEGAItems.SKY_STEEL_INGOT.stack();
        malformed1.set(
                MEGAComponents.ENCODED_DECOMPRESSION_PATTERN,
                new DecompressionPattern.Encoded(ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT)));
        assertThat(PatternDetailsHelper.decodePattern(AEItemKey.of(malformed1), server.overworld()))
                .isNull();

        var malformed2 = MEGAItems.SKY_STEEL_INGOT.stack();
        malformed2.set(
                MEGAComponents.ENCODED_DECOMPRESSION_PATTERN,
                new DecompressionPattern.Encoded(new ItemStack(Items.IRON_NUGGET, 9), ItemStack.EMPTY));
        assertThat(PatternDetailsHelper.decodePattern(AEItemKey.of(malformed2), server.overworld()))
                .isNull();

        var malformed3 = MEGAItems.SKY_STEEL_INGOT.stack();
        malformed3.set(
                MEGAComponents.ENCODED_DECOMPRESSION_PATTERN,
                new DecompressionPattern.Encoded(ItemStack.EMPTY, ItemStack.EMPTY));
        assertThat(PatternDetailsHelper.decodePattern(AEItemKey.of(malformed3), server.overworld()))
                .isNull();
    }
}
