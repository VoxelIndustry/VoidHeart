package net.voxelindustry.voidheart.common.content.abomination.labour;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceTile;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * The furnaces a labourer keeps: furnaces, smokers and blast furnaces, and Void Furnaces, which burn no fuel. It takes their output once half a stack has
 * gathered or nothing is left to smelt, rather than an item at a time, and tops up their input
 * with more of what already smelts there, so a player chooses what each one smelts by setting it in. It tops up fuel with more of the same, and lays coal or
 * charcoal in an empty fuel slot while there is something to smelt. A Void Furnace working an Officiant's batch is left to it.
 */
public final class Furnaces
{
    private static final int VANILLA_INPUT  = 0;
    private static final int VANILLA_FUEL   = 1;
    private static final int VANILLA_OUTPUT = 2;

    /** What one furnace needs: output to take, and input and fuel wanted, each as a test for what may go in. */
    public record Needs(boolean output, @Nullable Predicate<ItemStack> input, @Nullable Predicate<ItemStack> fuel)
    {
        public boolean any()
        {
            return output || input != null || fuel != null;
        }
    }

    private Furnaces()
    {
    }

    public static boolean tended(@Nullable BlockEntity entity)
    {
        return entity instanceof AbstractFurnaceBlockEntity || entity instanceof VoidFurnaceTile;
    }

    public static Needs needs(BlockEntity entity)
    {
        // A batch an Officiant laid is its own, and touching it would tear its ticket up
        if (!(entity instanceof Container furnace) || entity instanceof VoidFurnaceTile voidFurnace && voidFurnace.getTicket() != null)
            return new Needs(false, null, null);
        var input = furnace.getItem(inputSlot(entity));
        var output = furnace.getItem(outputSlot(entity));
        Predicate<ItemStack> wantedInput = low(input) ? stack -> ItemStack.isSameItemSameComponents(stack, input) : null;
        Predicate<ItemStack> wantedFuel = null;
        if (entity instanceof AbstractFurnaceBlockEntity)
        {
            var fuel = furnace.getItem(VANILLA_FUEL);
            if (fuel.isEmpty() && !input.isEmpty())
                wantedFuel = stack -> stack.is(ItemTags.COALS);
            else if (low(fuel) && !fuel.isEmpty())
                wantedFuel = stack -> ItemStack.isSameItemSameComponents(stack, fuel);
        }
        boolean take = !output.isEmpty() && (input.isEmpty() || output.getCount() >= output.getMaxStackSize() * AbominationBalance.TOP_UP_SHARE);
        return new Needs(take, wantedInput, wantedFuel);
    }

    private static boolean low(ItemStack stack)
    {
        return !stack.isEmpty() && stack.getCount() < stack.getMaxStackSize() * AbominationBalance.TOP_UP_SHARE;
    }

    /** What lies in its output. */
    public static ItemStack output(BlockEntity entity)
    {
        return entity instanceof Container furnace ? furnace.getItem(outputSlot(entity)) : ItemStack.EMPTY;
    }

    /** Takes as much of its output as fits in the container; whether any was taken. */
    public static boolean collect(BlockEntity entity, Container carried)
    {
        if (!(entity instanceof Container furnace))
            return false;
        int slot = outputSlot(entity);
        var output = furnace.getItem(slot);
        if (output.isEmpty())
            return false;
        var left = Load.add(carried, output.copy());
        if (left.getCount() == output.getCount())
            return false;
        furnace.removeItem(slot, output.getCount() - left.getCount());
        furnace.setChanged();
        return true;
    }

    /** Lays what it carries that the furnace wants into its input and fuel; whether any went in. */
    public static boolean feed(BlockEntity entity, Container carried)
    {
        if (!(entity instanceof Container furnace))
            return false;
        var needs = needs(entity);
        boolean fed = false;
        if (needs.input() != null)
            fed |= fill(furnace, inputSlot(entity), carried, needs.input());
        if (needs.fuel() != null)
            fed |= fill(furnace, VANILLA_FUEL, carried, needs.fuel());
        if (fed)
            furnace.setChanged();
        return fed;
    }

    private static boolean fill(Container furnace, int slot, Container carried, Predicate<ItemStack> wanted)
    {
        boolean filled = false;
        for (int i = 0; i < carried.getContainerSize(); i++)
        {
            var stack = carried.getItem(i);
            if (stack.isEmpty() || !wanted.test(stack) || !furnace.canPlaceItem(slot, stack))
                continue;
            var present = furnace.getItem(slot);
            if (!present.isEmpty() && !ItemStack.isSameItemSameComponents(present, stack))
                continue;
            int room = Math.min(furnace.getMaxStackSize(stack), stack.getMaxStackSize()) - present.getCount();
            int moved = Math.min(room, stack.getCount());
            if (moved <= 0)
                continue;
            furnace.setItem(slot, stack.copyWithCount(present.getCount() + moved));
            stack.shrink(moved);
            carried.setItem(i, stack);
            filled = true;
        }
        return filled;
    }

    /** How many of a wanted item to bring: enough to fill the slot back up. */
    public static int wanted(BlockEntity entity, boolean fuel)
    {
        if (!(entity instanceof Container furnace))
            return 0;
        var present = furnace.getItem(fuel ? VANILLA_FUEL : inputSlot(entity));
        return present.isEmpty() ? 64 : present.getMaxStackSize() - present.getCount();
    }

    private static int inputSlot(BlockEntity entity)
    {
        return entity instanceof VoidFurnaceTile ? VoidFurnaceTile.INPUT : VANILLA_INPUT;
    }

    private static int outputSlot(BlockEntity entity)
    {
        return entity instanceof VoidFurnaceTile ? VoidFurnaceTile.OUTPUT : VANILLA_OUTPUT;
    }
}
