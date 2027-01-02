package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import org.jspecify.annotations.Nullable;

/** What an Officiant under it keeps supplied, a thing at a time, from its owner's hoard. */
public interface Supplied
{
    boolean lacks(ItemStack stack);

    void give(ItemStack stack, @Nullable Player giver);

    boolean asks();

    static @Nullable Supplied at(BlockGetter level, BlockPos pos)
    {
        var station = StationBlock.tileOf(level, pos);
        return station != null ? station : level.getBlockEntity(pos) instanceof Supplied supplied ? supplied : null;
    }
}
