package net.voxelindustry.voidheart.common.content.conquest.portal;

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
import org.jspecify.annotations.Nullable;

/** A portal's hold, which is only taken from, the hauling of a world that was won through it and, while it waits, the wars it could be opened onto. */
public class GateMenu extends AbstractContainerMenu
{
    public static final int COLUMNS = 9, SLOT = 18, HOLD_X = 11, HOLD_Y = 22, INVENTORY_X = 11, INVENTORY_Y = 153, HOTBAR_GAP = 4;
    /** The buttons: having its world hauled, and from the second on each war it could be opened onto. */
    public static final int HAUL = 0, JOIN = 1, JOINS = 4;

    private static final int PLAYER_SLOTS = 36, TOLD_EVERY = 5;

    private final Player                     viewer;
    private final @Nullable ConquestCoreTile core;
    private       GateSight                  sight = GateSight.NONE;

    public GateMenu(int containerId, Inventory inventory, BlockPos pos)
    {
        super(GateContent.GATE_MENU, containerId);
        viewer = inventory.player;
        core = viewer.level().getBlockEntity(pos) instanceof ConquestCoreTile found ? found : null;
        Container hold = core == null || viewer.level().isClientSide() ? new SimpleContainer(GateBalance.HOLD) : core;
        for (int slot = 0; slot < GateBalance.HOLD; slot++)
            addSlot(new HoldSlot(hold, slot, HOLD_X + slot % COLUMNS * SLOT, HOLD_Y + slot / COLUMNS * SLOT));
        for (int slot = COLUMNS; slot < PLAYER_SLOTS; slot++)
            addSlot(new Slot(inventory, slot, INVENTORY_X + slot % COLUMNS * SLOT, INVENTORY_Y + (slot / COLUMNS - 1) * SLOT));
        for (int column = 0; column < COLUMNS; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));
    }

    public GateSight sight()
    {
        return sight;
    }

    public void see(GateSight sight)
    {
        this.sight = sight;
    }

    @Override
    public void broadcastChanges()
    {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player) || core == null || sight != GateSight.NONE && player.level().getGameTime() % TOLD_EVERY != 0)
            return;
        var now = GateTelling.sight(core, player);
        if (now.equals(sight))
            return;
        sight = now;
        ServerPlayNetworking.send(player, now);
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (core == null || !(player instanceof ServerPlayer presses))
            return false;
        if (id == HAUL)
            return GateTelling.sight(core, presses).allied() && core.haul();
        int join = id - JOIN;
        return join >= 0 && join < sight.joins().size() && Gates.join(presses, core, sight.joins().get(join).war());
    }

    @Override
    public boolean stillValid(Player player)
    {
        return viewer.level().isClientSide() || core != null && !core.isRemoved() && core.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        int inventory = GateBalance.HOLD, hotbar = inventory + PLAYER_SLOTS - COLUMNS, end = inventory + PLAYER_SLOTS;
        boolean moved = index < inventory ? moveItemStackTo(stack, inventory, end, true)
                : index < hotbar ? moveItemStackTo(stack, hotbar, end, false) : moveItemStackTo(stack, inventory, hotbar, false);
        if (!moved)
            return ItemStack.EMPTY;
        if (stack.isEmpty())
            slot.setByPlayer(ItemStack.EMPTY);
        else
            // Set again rather than only marked, since the hold hears of no change made to a stack it keeps
            slot.set(stack);
        slot.onTake(player, stack);
        return ItemStack.EMPTY;
    }

    private static final class HoldSlot extends Slot
    {
        private HoldSlot(Container container, int slot, int x, int y)
        {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return false;
        }
    }
}
