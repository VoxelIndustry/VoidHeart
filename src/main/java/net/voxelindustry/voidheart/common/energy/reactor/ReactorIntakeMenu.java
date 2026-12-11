package net.voxelindustry.voidheart.common.energy.reactor;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;

/**
 * A reactor intake's allicium beside the player's inventory, with what the intake and the one across from it hold and what the reactor is doing.
 */
public class ReactorIntakeMenu extends AbstractContainerMenu
{
    public static final int SLOT_X      = 99;
    public static final int SLOT_Y      = 40;
    public static final int INVENTORY_X = 26;
    public static final int INVENTORY_Y = 112;
    public static final int HOTBAR_GAP  = 4;
    public static final int SLOT        = 18;

    /** Pairs left of the shard burning. */
    public static final int DATA_SHARD_PAIRS = 0;
    /** What the intake's tank holds, as a {@link Held} ordinal. */
    public static final int DATA_HELD        = 1;
    public static final int DATA_HELD_AMOUNT = 2;
    /** Contravoid held across the core. */
    public static final int DATA_PARTNER     = 3;
    /** The reactor's phase, as a {@link ReactorCycle.Phase} ordinal, or -1 without a core. */
    public static final int DATA_PHASE       = 4;
    public static final int DATA_COUNT       = 5;

    private static final int PLAYER_SLOTS = 36;

    /** What an intake holds, as its screen tells it. */
    public enum Held
    {
        NOTHING,
        CONTRAVOID,
        STILLNESS,
        FIERY,
        SUFFERING,
        ALLICIUM
    }

    @Getter
    private final BlockPos      pos;
    private final Container     intake;
    private final ContainerData data;

    public ReactorIntakeMenu(int containerId, Inventory inventory, BlockPos pos)
    {
        super(ContravoidReactorContent.REACTOR_INTAKE_MENU, containerId);
        this.pos = pos;
        var level = inventory.player.level();
        var tile = !level.isClientSide() && level.getBlockEntity(pos) instanceof ReactorIntakeTile found ? found : null;
        this.intake = tile != null ? tile : new SimpleContainer(1);
        this.data = tile != null ? dataOf(tile) : new SimpleContainerData(DATA_COUNT);

        addSlot(new Slot(intake, 0, SLOT_X, SLOT_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return stack.is(AlliciumContent.ALLICIUM_SHARD) && (!(container instanceof ReactorIntakeTile tile) || tile.canPlaceItem(0, stack));
            }

            @Override
            public int getMaxStackSize()
            {
                return ReactorBalance.INTAKE_SHARDS;
            }
        });

        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * SLOT, INVENTORY_Y + row * SLOT));
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));

        addDataSlots(data);
    }

    private static ContainerData dataOf(ReactorIntakeTile tile)
    {
        return new ContainerData()
        {
            @Override
            public int get(int index)
            {
                return switch (index)
                {
                    case DATA_SHARD_PAIRS -> tile.shardPairs();
                    case DATA_HELD -> heldOf(tile).ordinal();
                    case DATA_HELD_AMOUNT -> tile.amount();
                    case DATA_PARTNER ->
                    {
                        var partner = tile.partner();
                        yield partner != null && partner.holdsContravoid() ? partner.amount() : 0;
                    }
                    case DATA_PHASE ->
                    {
                        var level = tile.getLevel();
                        var core = level == null ? null : ContravoidReactorTile.coreAround(level, tile.getBlockPos());
                        yield core == null ? -1 : core.phase().ordinal();
                    }
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value)
            {
            }

            @Override
            public int getCount()
            {
                return DATA_COUNT;
            }
        };
    }

    private static Held heldOf(ReactorIntakeTile tile)
    {
        if (tile.holdsAllicium())
            return Held.ALLICIUM;
        var held = tile.held();
        if (held == EssenceRegistry.CONTRAVOID)
            return Held.CONTRAVOID;
        if (held == EssenceRegistry.STILLNESS)
            return Held.STILLNESS;
        if (held == EssenceRegistry.FIERY)
            return Held.FIERY;
        if (held == EssenceRegistry.SUFFERING)
            return Held.SUFFERING;
        return Held.NOTHING;
    }

    public ItemStack shards()
    {
        return slots.getFirst().getItem();
    }

    /** @return from 1 for a shard just drawn into the burn to 0 once it is spent */
    public float shardLeft()
    {
        return Math.clamp(data.get(DATA_SHARD_PAIRS) / (float) ReactorBalance.SHARD_PAIRS, 0, 1);
    }

    /** @return minutes of the fullest burn its allicium holds, the shard burning included */
    public float fusionMinutes()
    {
        var pairs = data.get(DATA_SHARD_PAIRS) + (long) shards().getCount() * ReactorBalance.SHARD_PAIRS;
        return (float) (pairs / ReactorBalance.MAX_PAIRS / 20 / 60);
    }

    public Held held()
    {
        var index = data.get(DATA_HELD);
        return index >= 0 && index < Held.values().length ? Held.values()[index] : Held.NOTHING;
    }

    public int heldAmount()
    {
        return data.get(DATA_HELD_AMOUNT);
    }

    public int partnerContravoid()
    {
        return data.get(DATA_PARTNER);
    }

    public ReactorCycle.Phase phase()
    {
        var index = data.get(DATA_PHASE);
        return index >= 0 && index < ReactorCycle.Phase.values().length ? ReactorCycle.Phase.values()[index] : null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        if (index == 0)
        {
            if (!moveItemStackTo(stack, 1, 1 + PLAYER_SLOTS, true))
                return ItemStack.EMPTY;
        }
        else if (slots.getFirst().mayPlace(stack))
        {
            if (!moveItemStackTo(stack, 0, 1, false))
                return ItemStack.EMPTY;
        }
        else if (index < 1 + 27)
        {
            if (!moveItemStackTo(stack, 1 + 27, 1 + PLAYER_SLOTS, false))
                return ItemStack.EMPTY;
        }
        else if (!moveItemStackTo(stack, 1, 1 + 27, false))
            return ItemStack.EMPTY;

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
        return intake.stillValid(player);
    }
}
