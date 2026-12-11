package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.setup.VoidHeartMenus;

/**
 * A Ravenous tool's appetite above the player's inventory, so the other tools there can be looked over beside it. The slot the tool lies in is locked while
 * it is open; upgrades are taken through {@link AppetitePayloads.Take}.
 */
public class AppetiteMenu extends AbstractContainerMenu
{
    public static final int INVENTORY_X = 47;
    public static final int INVENTORY_Y = 144;
    private static final int HOTBAR_GAP = 4;

    private static final int MAIN_SLOTS = 27;
    private static final int ALL_SLOTS  = 36;

    private final int    toolSlot;
    private final Player player;

    public AppetiteMenu(int containerId, Inventory inventory, Integer toolSlot)
    {
        super(VoidHeartMenus.APPETITE, containerId);
        this.toolSlot = toolSlot;
        this.player = inventory.player;

        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(slot(inventory, column + row * 9 + 9, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
        for (int column = 0; column < 9; column++)
            addSlot(slot(inventory, column, INVENTORY_X + column * 18, INVENTORY_Y + 3 * 18 + HOTBAR_GAP));
    }

    /** Opens the appetite of the Ravenous tool in a slot of the player's own inventory. */
    public static void open(ServerPlayer player, int toolSlot)
    {
        var inventory = player.getInventory();
        if (toolSlot < 0 || toolSlot >= inventory.getContainerSize() || !player.isAlive() || player.isSpectator())
            return;
        var tool = inventory.getItem(toolSlot);
        if (!RavenousBite.bites(tool) || player.containerMenu instanceof AppetiteMenu open && open.toolSlot == toolSlot)
            return;
        // Closed here without telling the client, whose screen the opening replaces: the inventory gives back its crafting grid as its own closing would,
        // and turning to another tool doesn't drop the screen for a frame and pull the cursor to the middle
        if (player.containerMenu == player.inventoryMenu || player.containerMenu instanceof AppetiteMenu)
            player.doCloseContainer();
        player.openMenu(new ExtendedMenuProvider<Integer>()
        {
            @Override
            public Integer getScreenOpeningData(ServerPlayer player)
            {
                return toolSlot;
            }

            @Override
            public Component getDisplayName()
            {
                return tool.getHoverName();
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
            {
                return new AppetiteMenu(containerId, inventory, toolSlot);
            }
        });
    }

    private Slot slot(Inventory inventory, int index, int x, int y)
    {
        if (index != toolSlot)
            return new Slot(inventory, index, x, y);
        return new Slot(inventory, index, x, y)
        {
            @Override
            public boolean mayPickup(Player player)
            {
                return false;
            }

            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return false;
            }
        };
    }

    /** The slot of the player's inventory the tool lies in. */
    public int toolSlot()
    {
        return toolSlot;
    }

    public ItemStack tool()
    {
        return player.getInventory().getItem(toolSlot);
    }

    /** Moves between the inventory and the hotbar, as a shift click there does. */
    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player))
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        boolean moved = index < MAIN_SLOTS ? moveItemStackTo(stack, MAIN_SLOTS, ALL_SLOTS, false) : moveItemStackTo(stack, 0, MAIN_SLOTS, false);
        if (!moved)
            return ItemStack.EMPTY;
        if (stack.isEmpty())
            slot.setByPlayer(ItemStack.EMPTY);
        else
            slot.setChanged();
        if (stack.getCount() == original.getCount())
            return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }

    /** Keeps the number keys from swapping the tool out of the slot it lies in. */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player)
    {
        if (input == ContainerInput.SWAP && button == toolSlot)
            return;
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public boolean stillValid(Player player)
    {
        return player.isAlive() && RavenousBite.bites(tool());
    }
}
