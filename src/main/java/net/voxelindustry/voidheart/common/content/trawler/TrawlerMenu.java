package net.voxelindustry.voidheart.common.content.trawler;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/**
 * The trawler's hold and anchor bay beside the player's inventory. The hold is only taken from, and only an anchor the trawler made last goes back in
 * the bay.
 */
public class TrawlerMenu extends AbstractContainerMenu
{
    public static final int SLOT        = 18;
    public static final int HOLD_X      = 26;
    public static final int HOLD_Y      = 26;
    public static final int BAY_Y       = 100;
    public static final int GOLD_X      = 26;
    /** The first pearl slot, the others following it in a row. */
    public static final int PEARLS_X    = 46;
    public static final int BUNDLE_X    = 122;
    public static final int ANCHOR_X    = 166;
    public static final int INVENTORY_X = 26;
    public static final int INVENTORY_Y = 154;
    public static final int HOTBAR_GAP  = 4;

    /** The menu button laying out what the bay lacks from the player's hoards. */
    public static final int DRAW = 0;

    private static final int DRAWABLE_INTERVAL = 10;

    private static final int TRAWLER_SLOTS = TrawlerCrownTile.SLOTS;
    private static final int PLAYER_SLOTS  = 36;

    @Getter
    private final BlockPos      pos;
    private final Container     trawler;
    private final ContainerData data;
    private final Player        player;
    /** What the viewer's hoards hold of what the bay lacks, a {@link TrawlerCrownTile.Drawable}. */
    private final DataSlot      drawable = DataSlot.standalone();
    private int                 untilDrawable;

    public TrawlerMenu(int containerId, Inventory inventory, BlockPos pos)
    {
        super(TrawlerContent.TRAWLER_MENU, containerId);
        this.pos = pos;
        this.player = inventory.player;
        var level = inventory.player.level();
        var tile = !level.isClientSide() && level.getBlockEntity(pos) instanceof TrawlerCrownTile found ? found : null;
        this.trawler = tile != null ? tile : new SimpleContainer(TRAWLER_SLOTS);
        this.data = tile != null ? tile.data() : new SimpleContainerData(TrawlerCrownTile.DATA_COUNT);

        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(trawler, column + row * 9, HOLD_X + column * SLOT, HOLD_Y + row * SLOT)
                {
                    @Override
                    public boolean mayPlace(ItemStack stack)
                    {
                        return false;
                    }
                });
        addSlot(new BaySlot(trawler, TrawlerCrownTile.GOLD, GOLD_X));
        for (int pearl = 0; pearl < TrawlerCrownTile.PEARL_SLOTS; pearl++)
            addSlot(new BaySlot(trawler, TrawlerCrownTile.PEARLS + pearl, PEARLS_X + pearl * SLOT));
        addSlot(new BaySlot(trawler, TrawlerCrownTile.BUNDLE, BUNDLE_X));
        addSlot(new BaySlot(trawler, TrawlerCrownTile.ANCHOR, ANCHOR_X));

        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * SLOT, INVENTORY_Y + row * SLOT));
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));

        addDataSlots(data);
        addDataSlot(drawable);
        refreshDrawable();
    }

    private void refreshDrawable()
    {
        untilDrawable = DRAWABLE_INTERVAL;
        if (trawler instanceof TrawlerCrownTile tile && player instanceof ServerPlayer serverPlayer)
            drawable.set(tile.drawable(serverPlayer).ordinal());
    }

    @Override
    public void broadcastChanges()
    {
        if (--untilDrawable <= 0)
            refreshDrawable();
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (id != DRAW || !(trawler instanceof TrawlerCrownTile tile) || !(player instanceof ServerPlayer serverPlayer) || !tile.drawMissing(serverPlayer))
            return false;
        refreshDrawable();
        return true;
    }

    public TrawlerCrownTile.Drawable drawable()
    {
        return TrawlerCrownTile.Drawable.byOrdinal(drawable.get());
    }

    public static boolean isGold(ItemStack stack)
    {
        return stack.is(VoidHeartItems.RAVENOUS_GOLD_INGOT);
    }

    public static boolean isPearl(ItemStack stack)
    {
        return stack.is(VoidHeartItems.VOID_PEARL);
    }

    public static boolean isBundle(ItemStack stack)
    {
        for (var size : BundleSize.values())
            if (stack.is(CrystalBundles.bundle(CrystalKind.AZURIUM, size).asItem()))
                return true;
        return false;
    }

    /**
     * A bay slot takes what the tile lets in there. On the client, which has no tile, it guesses by item alone, and the server sets it right.
     */
    private static class BaySlot extends Slot
    {
        BaySlot(Container container, int slot, int x)
        {
            super(container, slot, x, BAY_Y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            if (container instanceof TrawlerCrownTile tile)
                return tile.canPlaceItem(getContainerSlot(), stack);
            if (TrawlerCrownTile.isPearlSlot(getContainerSlot()))
                return isPearl(stack);
            return switch (getContainerSlot())
            {
                case TrawlerCrownTile.GOLD -> isGold(stack);
                case TrawlerCrownTile.BUNDLE -> isBundle(stack);
                default -> stack.has(TrawlerContent.ANCHOR_CHARGE);
            };
        }

        @Override
        public int getMaxStackSize()
        {
            return getContainerSlot() == TrawlerCrownTile.ANCHOR ? 1 : super.getMaxStackSize();
        }
    }

    /** How far the anchor being made has got, from 0 to 1. */
    public float making()
    {
        return Math.clamp(data.get(TrawlerCrownTile.DATA_MAKING) / 1000F, 0, 1);
    }

    public TrawlerCrownTile.Problem problem()
    {
        return TrawlerCrownTile.Problem.byOrdinal(data.get(TrawlerCrownTile.DATA_PROBLEM));
    }

    /** @return 0 with no harvest, 1 while a bubble comes apart in the rings, 2 while it waits for room in the hold */
    public int harvest()
    {
        return data.get(TrawlerCrownTile.DATA_HARVEST);
    }

    /** Whether an anchor the trawler made last is out of the bay. */
    public boolean anchorOut()
    {
        return data.get(TrawlerCrownTile.DATA_OUT) != 0;
    }

    /** The anchor lying in the bay, or an empty stack. */
    public ItemStack anchor()
    {
        return slots.get(TRAWLER_SLOTS - 1).getItem();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        if (index < TRAWLER_SLOTS)
        {
            if (!moveItemStackTo(stack, TRAWLER_SLOTS, TRAWLER_SLOTS + PLAYER_SLOTS, true))
                return ItemStack.EMPTY;
        }
        else
        {
            int target = isGold(stack) ? TrawlerCrownTile.GOLD : isPearl(stack) ? TrawlerCrownTile.PEARLS : isBundle(stack) ? TrawlerCrownTile.BUNDLE
                    : stack.has(TrawlerContent.ANCHOR_CHARGE) ? TrawlerCrownTile.ANCHOR : -1;
            int span = target == TrawlerCrownTile.PEARLS ? TrawlerCrownTile.PEARL_SLOTS : 1;
            if (target >= 0)
            {
                if (!moveItemStackTo(stack, target, target + span, false))
                    return ItemStack.EMPTY;
            }
            else if (index < TRAWLER_SLOTS + 27)
            {
                if (!moveItemStackTo(stack, TRAWLER_SLOTS + 27, TRAWLER_SLOTS + PLAYER_SLOTS, false))
                    return ItemStack.EMPTY;
            }
            else if (!moveItemStackTo(stack, TRAWLER_SLOTS, TRAWLER_SLOTS + 27, false))
                return ItemStack.EMPTY;
        }

        if (stack.isEmpty())
            slot.setByPlayer(ItemStack.EMPTY);
        else
            slot.setChanged();
        if (stack.getCount() == copy.getCount())
            return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return trawler.stillValid(player);
    }
}
