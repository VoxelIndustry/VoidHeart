package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * What a keyed rune lets through: only the kind of item it is keyed to, and only blocks that are that item placed. A rune with no key lets anything through.
 */
public final class RuneKeys
{
    private RuneKeys()
    {
    }

    public static Identifier of(Item item)
    {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static boolean admits(@Nullable Identifier key, Item item)
    {
        return key == null || key.equals(of(item));
    }

    public static boolean admits(@Nullable Identifier key, ItemStack stack)
    {
        return admits(key, stack.getItem());
    }

    /** Whether a block is of the kind keyed: the item it is placed from, as a log from a log or a crop from its seeds. */
    public static boolean admits(@Nullable Identifier key, BlockState state)
    {
        if (key == null)
            return true;
        var item = state.getBlock().asItem();
        return item != Items.AIR && admits(key, item);
    }
}
