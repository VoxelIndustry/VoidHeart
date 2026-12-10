package net.voxelindustry.voidheart.common.content.abomination.labour;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** What a labourer carries on a trip: one stack without a pouch, more with one. */
public final class Load
{
    private Load()
    {
    }

    /** Puts as much of the stack as fits, onto stacks of the same kind first; returns what is left. */
    public static ItemStack add(Container load, ItemStack stack)
    {
        if (stack.isEmpty())
            return ItemStack.EMPTY;
        for (int slot = 0; slot < load.getContainerSize() && !stack.isEmpty(); slot++)
        {
            var held = load.getItem(slot);
            if (held.isEmpty() || !ItemStack.isSameItemSameComponents(held, stack))
                continue;
            int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
            if (moved > 0)
            {
                held.grow(moved);
                stack.shrink(moved);
            }
        }
        for (int slot = 0; slot < load.getContainerSize() && !stack.isEmpty(); slot++)
            if (load.getItem(slot).isEmpty())
            {
                load.setItem(slot, stack.copy());
                stack.setCount(0);
            }
        load.setChanged();
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    /** Whether at least part of the stack fits. */
    public static boolean fits(Container load, ItemStack stack)
    {
        for (int slot = 0; slot < load.getContainerSize(); slot++)
        {
            var held = load.getItem(slot);
            if (held.isEmpty() || ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < held.getMaxStackSize())
                return true;
        }
        return false;
    }

    /** Whether every slot holds a full stack, so it can take nothing more. */
    public static boolean brimming(Container load)
    {
        for (int slot = 0; slot < load.getContainerSize(); slot++)
        {
            var held = load.getItem(slot);
            if (held.isEmpty() || held.getCount() < held.getMaxStackSize())
                return false;
        }
        return true;
    }

    public static boolean has(Container load, Predicate<ItemStack> wanted)
    {
        for (int slot = 0; slot < load.getContainerSize(); slot++)
        {
            var held = load.getItem(slot);
            if (!held.isEmpty() && wanted.test(held))
                return true;
        }
        return false;
    }

    /** Takes one of the first stack that is wanted. */
    public static ItemStack takeOne(Container load, Predicate<ItemStack> wanted)
    {
        for (int slot = 0; slot < load.getContainerSize(); slot++)
        {
            var held = load.getItem(slot);
            if (!held.isEmpty() && wanted.test(held))
            {
                var one = held.split(1);
                load.setChanged();
                return one;
            }
        }
        return ItemStack.EMPTY;
    }
}
