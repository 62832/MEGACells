package gripe._90.megacells.misc;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.IPatternDetailsDecoder;
import appeng.api.stacks.AEItemKey;

import gripe._90.megacells.definition.MEGAComponents;
import gripe._90.megacells.definition.MEGAItems;

public final class DecompressionPatternDecoder implements IPatternDetailsDecoder {
    public static final DecompressionPatternDecoder INSTANCE = new DecompressionPatternDecoder();

    private DecompressionPatternDecoder() {}

    @Override
    public boolean isEncodedPattern(ItemStack stack) {
        return stack.is(MEGAItems.SKY_STEEL_INGOT.asItem()) && stack.has(MEGAComponents.ENCODED_DECOMPRESSION_PATTERN);
    }

    @Nullable
    @Override
    public IPatternDetails decodePattern(AEItemKey definition, Level level) {
        var stack = definition.getReadOnlyStack();

        if (!isEncodedPattern(stack)) {
            return null;
        }

        var encoded = stack.get(MEGAComponents.ENCODED_DECOMPRESSION_PATTERN);

        if (encoded == null || encoded.from().isEmpty() || encoded.to().isEmpty()) {
            return null;
        }

        return new DecompressionPattern(definition, encoded);
    }
}
