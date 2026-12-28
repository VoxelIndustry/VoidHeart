package net.voxelindustry.voidheart.client.screen;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The kinds the works tab sorts what can be made into, each under a heading of its own, in the order they are shown: machines first, decorative
 * blocks last.
 */
enum WorksCategory
{
    MACHINES,
    FUNCTIONAL,
    GEAR,
    CONSUMABLES,
    MATERIALS,
    DECORATIVE;

    /** What a block does beyond standing there: answering a hand, redstone or its neighbours, ticking, or acting on what touches it. */
    private static final Set<String> BEHAVIOUR = Set.of("useWithoutItem", "useItemOn", "neighborChanged", "getSignal", "getDirectSignal", "isSignalSource",
            "getAnalogOutputSignal", "hasAnalogOutputSignal", "randomTick", "tick", "entityInside", "stepOn", "fallOn", "attack", "onProjectileHit");

    String key()
    {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * A block with a block entity is a machine, any other block functional when it does something of its own and decorative otherwise; what wears
     * down, is worn, strikes or digs, or stands alone in a stack is gear; what is eaten or drunk a consumable; the rest a material.
     */
    static WorksCategory of(ItemStack stack)
    {
        if (stack.getItem() instanceof BlockItem blockItem)
            return ofBlock(blockItem.getBlock().getClass());
        if (stack.has(DataComponents.CONSUMABLE) || stack.has(DataComponents.FOOD))
            return CONSUMABLES;
        if (stack.isDamageableItem() || stack.has(DataComponents.EQUIPPABLE) || stack.has(DataComponents.TOOL) || stack.has(DataComponents.WEAPON)
                || stack.getMaxStackSize() == 1)
            return GEAR;
        return MATERIALS;
    }

    /** A stained glass window has a block entity only to throw its light, so it is still decorative. */
    static WorksCategory ofBlock(Class<?> block)
    {
        if (StainedGlassBlock.class.isAssignableFrom(block))
            return DECORATIVE;
        return EntityBlock.class.isAssignableFrom(block) ? MACHINES : behaves(block) ? FUNCTIONAL : DECORATIVE;
    }

    /**
     * @return whether a block's own classes, below the game's, override any {@link #BEHAVIOUR}; the game's stairs, slabs, walls, pillars and panes,
     * and the mod's blocks that only pick a look by where they stand, do not
     */
    static boolean behaves(Class<?> block)
    {
        for (var type = block; type != null && !type.getName().startsWith("net.minecraft."); type = type.getSuperclass())
            for (var method : type.getDeclaredMethods())
                if (BEHAVIOUR.contains(method.getName()))
                    return true;
        return false;
    }

    /**
     * @return the items split by kind, in the kinds' order, each keeping the order it was listed in
     */
    static <T> List<List<T>> group(List<T> items, ToIntFunction<T> kind, int kinds)
    {
        var groups = new ArrayList<List<T>>(kinds);
        for (int index = 0; index < kinds; index++)
            groups.add(new ArrayList<>());
        for (var item : items)
            groups.get(kind.applyAsInt(item)).add(item);
        return groups;
    }
}
