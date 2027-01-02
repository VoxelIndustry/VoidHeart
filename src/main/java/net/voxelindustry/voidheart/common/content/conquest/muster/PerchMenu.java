package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.conquest.war.Losses;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Seek;
import org.jspecify.annotations.Nullable;

/** A perch's mould and stock, how many of each score its squads take and the doctrine they go by. */
public class PerchMenu extends AbstractContainerMenu
{
    public static final int STOCK_X = 14, STOCK_Y = 128, STOCK_APART = 22;
    public static final int INVENTORY_X = 43, INVENTORY_Y = 153, HOTBAR_GAP = 4, SLOT = 18;
    /** The buttons: a pair for each score, then one for each thing a doctrine may say, whom it backs in turn, and pouring experience in. */
    public static final int FEWER = 0, MORE = 1, ROLES = 100, SEEKS = 110, LOSSES = 120, BACKS = 130, POURS = 140;

    private static final int PLAYER = PerchTile.SLOTS, PLAYER_SLOTS = 36, TOLD_EVERY = 5;

    private final BlockPos            perch;
    private final Player              viewer;
    private final @Nullable PerchTile tile;
    private       PerchSight          sight = PerchSight.NONE;

    public PerchMenu(int containerId, Inventory inventory, BlockPos perch)
    {
        super(MusterContent.PERCH_MENU, containerId);
        this.perch = perch;
        viewer = inventory.player;
        tile = viewer.level().getBlockEntity(perch) instanceof PerchTile found ? found : null;
        Container stock = tile == null || viewer.level().isClientSide() ? new SimpleContainer(PerchTile.SLOTS) : tile;
        for (int slot = 0; slot < PerchTile.SLOTS; slot++)
            addSlot(new StockSlot(stock, slot, STOCK_X + slot * STOCK_APART, STOCK_Y));
        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * SLOT, INVENTORY_Y + row * SLOT));
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));
    }

    public BlockPos perch()
    {
        return perch;
    }

    public PerchSight sight()
    {
        return sight;
    }

    public void see(PerchSight sight)
    {
        this.sight = sight;
    }

    @Override
    public void broadcastChanges()
    {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || tile == null || sight != PerchSight.NONE && player.level().getGameTime() % TOLD_EVERY != 0)
            return;
        tell(player);
    }

    private void tell(ServerPlayer player)
    {
        var now = MusterTelling.sight(player.level(), tile);
        if (now.equals(sight))
            return;
        sight = now;
        ServerPlayNetworking.send(player, now);
    }

    /** Has the perch call its squads something else, blank for nothing. */
    void rename(ServerPlayer player, String name)
    {
        if (tile == null || !stillValid(player))
            return;
        tile.setName(name);
        tell(player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (tile == null || id < 0)
            return false;
        var doctrine = tile.doctrine();
        if (id < ROLES)
        {
            if (id / 2 >= sight.rows().size())
                return false;
            tile.setRoll(tile.roll().with(sight.rows().get(id / 2).design(), id % 2 == MORE ? 1 : -1, tile.leads()));
        }
        else if (id < SEEKS && id - ROLES < Role.values().length)
            tile.setDoctrine(doctrine.as(Role.values()[id - ROLES]));
        else if (id >= SEEKS && id - SEEKS < Seek.values().length)
            tile.setDoctrine(doctrine.seeking(Seek.values()[id - SEEKS]));
        else if (id >= LOSSES && id - LOSSES < Losses.values().length)
            tile.setDoctrine(doctrine.bearing(Losses.values()[id - LOSSES]));
        else if (id == BACKS)
        {
            int next = doctrine.backs() == null ? 0 : doctrine.backs().ordinal() + 1;
            tile.setDoctrine(doctrine.backing(next == Role.values().length ? null : Role.values()[next]));
        }
        else if (id == POURS)
            tile.pour(player);
        else
            return false;
        if (player instanceof ServerPlayer told)
            tell(told);
        return true;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return viewer.level().isClientSide() || tile != null && !tile.isRemoved() && tile.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        boolean moved = index < PLAYER ? moveItemStackTo(stack, PLAYER, PLAYER + PLAYER_SLOTS, true)
                : moveItemStackTo(stack, 0, PLAYER, false)
                || (index < PLAYER + 27 ? moveItemStackTo(stack, PLAYER + 27, PLAYER + PLAYER_SLOTS, false) : moveItemStackTo(stack, PLAYER, PLAYER + 27, false));
        if (!moved)
            return ItemStack.EMPTY;
        if (stack.isEmpty())
            slot.setByPlayer(ItemStack.EMPTY);
        else
            slot.setChanged();
        slot.onTake(player, stack);
        return ItemStack.EMPTY;
    }

    private static final class StockSlot extends Slot
    {
        private StockSlot(Container container, int slot, int x, int y)
        {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return PerchTile.mayLie(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize()
        {
            return PerchTile.most(getContainerSlot());
        }
    }
}
