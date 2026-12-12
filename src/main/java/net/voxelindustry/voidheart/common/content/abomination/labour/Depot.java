package net.voxelindustry.voidheart.common.content.abomination.labour;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The containers touching a labourer's chime post, on either of its blocks: a chest, a barrel, a Fold onto the hoard. A furnace touching it is tended, not
 * filled, so it is never one.
 */
public final class Depot
{
    private final List<Storage<ItemVariant>> stores;

    private Depot(List<Storage<ItemVariant>> stores)
    {
        this.stores = stores;
    }

    public static Depot around(ServerLevel level, BlockPos chime)
    {
        var stores = new ArrayList<Storage<ItemVariant>>();
        for (var part : new BlockPos[] { chime, chime.above() })
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var pos = part.relative(side);
                if (Furnaces.tended(level.getBlockEntity(pos)))
                    continue;
                var storage = ItemStorage.SIDED.find(level, pos, side.getOpposite());
                if (storage != null && !stores.contains(storage))
                    stores.add(storage);
            }
        return new Depot(stores);
    }

    public boolean exists()
    {
        return !stores.isEmpty();
    }

    /** Whether it would take at least part of this stack. */
    public boolean takes(ItemStack stack)
    {
        if (stack.isEmpty())
            return false;
        var kind = ItemVariant.of(stack);
        try (var transaction = Transaction.openOuter())
        {
            for (var store : stores)
                if (store.supportsInsertion() && store.insert(kind, stack.getCount(), transaction) > 0)
                    return true;
        }
        return false;
    }

    /** Puts as much of the stack in as it takes, returning what is left. */
    public ItemStack insert(ItemStack stack)
    {
        if (stack.isEmpty())
            return stack;
        var kind = ItemVariant.of(stack);
        long left = stack.getCount();
        try (var transaction = Transaction.openOuter())
        {
            for (var store : stores)
                if (left > 0 && store.supportsInsertion())
                    left -= store.insert(kind, left, transaction);
            transaction.commit();
        }
        return left <= 0 ? ItemStack.EMPTY : stack.copyWithCount((int) left);
    }

    /** Empties as much of the container into it as it takes; whether anything went in. */
    public boolean empty(Container carried)
    {
        boolean moved = false;
        for (int slot = 0; slot < carried.getContainerSize(); slot++)
        {
            var stack = carried.getItem(slot);
            if (stack.isEmpty())
                continue;
            var left = insert(stack);
            moved |= left.getCount() != stack.getCount();
            carried.setItem(slot, left);
        }
        return moved;
    }

    /** Whether it holds any of the kind. */
    public boolean has(Predicate<ItemStack> wanted)
    {
        for (var store : stores)
            for (var view : store.nonEmptyViews())
                if (wanted.test(view.getResource().toStack()))
                    return true;
        return false;
    }

    /** Takes up to this many of the first kind it holds that is wanted. */
    public ItemStack extract(Predicate<ItemStack> wanted, int most)
    {
        for (var store : stores)
        {
            if (!store.supportsExtraction())
                continue;
            for (var view : store.nonEmptyViews())
            {
                var kind = view.getResource();
                if (!wanted.test(kind.toStack()))
                    continue;
                try (var transaction = Transaction.openOuter())
                {
                    long taken = store.extract(kind, Math.min(most, kind.toStack().getMaxStackSize()), transaction);
                    if (taken <= 0)
                        continue;
                    transaction.commit();
                    return kind.toStack((int) taken);
                }
            }
        }
        return ItemStack.EMPTY;
    }
}
