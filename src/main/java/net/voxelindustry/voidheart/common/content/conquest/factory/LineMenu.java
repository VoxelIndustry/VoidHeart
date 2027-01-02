package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/**
 * A whole line, opened from any of its stations: the scores in its drum, and the slots of whichever station is chosen, which are the same slots for all of them.
 * Its viewer is told how the line stands as it changes.
 */
public class LineMenu extends AbstractContainerMenu
{
    public static final int SCORES_X = 14, SCORES_Y = 22, SCORES_APART = 20;
    public static final int STOCK_X = 14, STOCK_Y = 101, STOCK_ROW = 10;
    public static final int INVENTORY_X = 43, INVENTORY_Y = 153, HOTBAR_GAP = 4, SLOT = 18;

    private static final int STOCK        = ScoreDrumTile.SCORES;
    private static final int PLAYER       = STOCK + StationStock.MOST_SLOTS;
    private static final int PLAYER_SLOTS = 36;
    private static final int TOLD_EVERY   = 5;

    private final BlockPos  opened;
    private final Level     level;
    private final Player    viewer;
    private final Container stock;
    private final DataSlot  chosen = addDataSlot(DataSlot.standalone());
    private       LineSight sight  = LineSight.NONE;

    public LineMenu(int containerId, Inventory inventory, BlockPos opened)
    {
        super(FactoryContent.LINE_MENU, containerId);
        this.opened = opened;
        this.viewer = inventory.player;
        this.level = viewer.level();
        this.stock = level.isClientSide() ? new SimpleContainer(StationStock.MOST_SLOTS) : new Chosen(false);
        var scores = level.isClientSide() ? new SimpleContainer(ScoreDrumTile.SCORES) : new Chosen(true);
        for (int slot = 0; slot < ScoreDrumTile.SCORES; slot++)
            addSlot(new ScoreSlot(scores, slot, SCORES_X + slot * SCORES_APART, SCORES_Y));
        for (int slot = 0; slot < StationStock.MOST_SLOTS; slot++)
            addSlot(new StockSlot(stock, slot, STOCK_X + slot % STOCK_ROW * SLOT, STOCK_Y + slot / STOCK_ROW * SLOT));
        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * SLOT, INVENTORY_Y + row * SLOT));
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));
        if (tile(opened) instanceof StationTile station && !level.isClientSide())
            chosen.set(Math.max(0, stops().stream().map(LinePath.Stop::foot).toList().indexOf(station.getBlockPos())));
    }

    // What is shown ---------------------------------------------------------------------------------------------------

    public LineSight sight()
    {
        return sight;
    }

    public void see(LineSight sight)
    {
        this.sight = sight;
    }

    public int chosen()
    {
        return chosen.get();
    }

    /** The kind of the station chosen, or null before the line is told of. */
    public @Nullable Station station()
    {
        if (!level.isClientSide())
            return tile(chosenStop().foot()) instanceof StationTile station ? station.station() : null;
        return sight.stops().isEmpty() ? null : sight.stops().get(Math.clamp(chosen(), 0, sight.stops().size() - 1)).station();
    }

    public boolean hasDrum()
    {
        return level.isClientSide() ? sight.onLine() : tile(opened) instanceof StationTile station && station.drum() != null;
    }

    /** What lies in the slots of the station chosen. */
    public List<ItemStack> stocked()
    {
        return IntStream.range(0, stock.getContainerSize()).mapToObj(stock::getItem).toList();
    }

    public List<ItemStack> scores()
    {
        return slots.subList(0, STOCK).stream().map(Slot::getItem).toList();
    }

    // On the server ---------------------------------------------------------------------------------------------------

    private @Nullable StationTile tile(BlockPos foot)
    {
        return level.isLoaded(foot) && level.getBlockEntity(foot) instanceof StationTile station ? station : null;
    }

    private List<LinePath.Stop> stops()
    {
        var station = tile(opened);
        return station == null ? List.of(new LinePath.Stop(Station.DRUM, 0, opened)) : LineTelling.stops(station);
    }

    private LinePath.Stop chosenStop()
    {
        var stops = stops();
        return stops.get(Math.clamp(chosen(), 0, stops.size() - 1));
    }

    @Override
    public void broadcastChanges()
    {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || sight != LineSight.NONE && level.getGameTime() % TOLD_EVERY != 0 || tile(opened) == null)
            return;
        var now = LineTelling.sight(player.level(), tile(opened));
        if (now.equals(sight))
            return;
        sight = now;
        ServerPlayNetworking.send(player, now);
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (id < 0 || id >= LinePath.LONGEST)
            return false;
        chosen.set(id);
        return true;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return level.isClientSide() || tile(opened) instanceof StationTile station && station.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        boolean moved = index < PLAYER ? moveItemStackTo(stack, PLAYER, PLAYER + PLAYER_SLOTS, true)
                : lay(stack) || (index < PLAYER + 27 ? moveItemStackTo(stack, PLAYER + 27, PLAYER + PLAYER_SLOTS, false) : moveItemStackTo(stack, PLAYER, PLAYER + 27, false));
        if (!moved)
            return ItemStack.EMPTY;
        if (stack.isEmpty())
            slot.setByPlayer(ItemStack.EMPTY);
        else
            slot.setChanged();
        slot.onTake(player, stack);
        // Asked again, what one place had no room for would wander off to the hotbar
        return ItemStack.EMPTY;
    }

    /** Lays what it can of a stack among the scores or in the station chosen. */
    private boolean lay(ItemStack stack)
    {
        boolean laid = false;
        for (int index = 0; index < PLAYER && !stack.isEmpty(); index++)
        {
            var slot = slots.get(index);
            if (!slot.isActive() || !slot.mayPlace(stack))
                continue;
            int before = stack.getCount();
            slot.safeInsert(stack);
            laid |= stack.getCount() != before;
        }
        return laid;
    }

    /** Whatever the drum, or the station chosen, holds just now. */
    private final class Chosen implements Container
    {
        private final boolean scores;

        private Chosen(boolean scores)
        {
            this.scores = scores;
        }

        private @Nullable StationTile station()
        {
            if (scores)
                return tile(opened) instanceof StationTile station ? station.drum() : null;
            var station = tile(chosenStop().foot());
            return station == null || station.station() == Station.DRUM ? null : station;
        }

        @Override
        public int getContainerSize()
        {
            return scores ? ScoreDrumTile.SCORES : StationStock.MOST_SLOTS;
        }

        @Override
        public boolean isEmpty()
        {
            return station() == null || station().isEmpty();
        }

        private boolean has(int slot)
        {
            return station() != null && slot < station().getContainerSize();
        }

        @Override
        public ItemStack getItem(int slot)
        {
            return has(slot) ? station().getItem(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int amount)
        {
            return has(slot) ? station().removeItem(slot, amount) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot)
        {
            return has(slot) ? station().removeItemNoUpdate(slot) : ItemStack.EMPTY;
        }

        @Override
        public void setItem(int slot, ItemStack stack)
        {
            if (has(slot))
                station().setItem(slot, stack);
        }

        @Override
        public void setChanged()
        {
            if (station() != null)
                station().changed();
        }

        @Override
        public boolean stillValid(Player player)
        {
            return true;
        }

        @Override
        public void clearContent()
        {
        }
    }

    private final class ScoreSlot extends Slot
    {
        private ScoreSlot(Container container, int slot, int x, int y)
        {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return hasDrum() && StationStock.mayLie(Station.DRUM, scores(), index, stack);
        }

        @Override
        public int getMaxStackSize()
        {
            return 1;
        }

        @Override
        public boolean isActive()
        {
            return hasDrum();
        }
    }

    private final class StockSlot extends Slot
    {
        private StockSlot(Container container, int slot, int x, int y)
        {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return isActive() && StationStock.mayLie(station(), stocked(), getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize()
        {
            return isActive() && StationStock.keepsOne(station(), getContainerSlot()) ? 1 : LineBalance.STACK;
        }

        @Override
        public boolean isActive()
        {
            var station = station();
            return station != null && station != Station.DRUM && getContainerSlot() < StationStock.slots(station);
        }
    }
}
