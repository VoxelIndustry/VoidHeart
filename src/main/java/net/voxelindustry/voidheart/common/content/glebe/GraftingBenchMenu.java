package net.voxelindustry.voidheart.common.content.glebe;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The bench's two parents, its mutagen and three outputs beside the player's inventory, with how far the graft has got, the Offering held, what it waits
 * on and what a strand would force. Only a player who studied Sport lays a mutagen.
 */
public class GraftingBenchMenu extends AbstractContainerMenu
{
    /** Whether the client's player has studied a research, set by the client, since the menu's slots ask on both sides. */
    public static java.util.function.Predicate<net.minecraft.resources.Identifier> clientKnows = research -> false;

    public static final int PANEL_W     = 300;
    public static final int PANEL_H     = 214;
    public static final int MOTHER_X    = 12;
    public static final int FATHER_X    = PANEL_W - 12 - 16;
    public static final int PARENT_Y    = 28;
    public static final int OUTPUT_X    = 124;
    public static final int OUTPUT_Y    = 70;
    public static final int MUTAGEN_X   = 142;
    public static final int MUTAGEN_Y   = 45;
    public static final int INVENTORY_X = (PANEL_W - 9 * 18) / 2 + 1;
    public static final int INVENTORY_Y = 128;
    public static final int HOTBAR_GAP  = 4;
    public static final int SLOT        = 18;

    private static final int BENCH_SLOTS  = GraftingBenchTile.SIZE;
    private static final int PLAYER_SLOTS = 36;

    @Getter
    private final BlockPos      pos;
    private final Container     bench;
    private final ContainerData data;
    private final boolean       knowsSport;

    public GraftingBenchMenu(int containerId, Inventory inventory, BlockPos pos)
    {
        super(GlebeContent.GRAFTING_BENCH_MENU, containerId);
        this.pos = pos;
        var level = inventory.player.level();
        var tile = !level.isClientSide() && level.getBlockEntity(pos) instanceof GraftingBenchTile found ? found : null;
        this.bench = tile != null ? tile : new SimpleContainer(BENCH_SLOTS);
        this.data = tile != null ? tile.data() : new SimpleContainerData(GraftingBenchTile.DATA_COUNT);
        this.knowsSport = level instanceof net.minecraft.server.level.ServerLevel server
                          ? net.voxelindustry.voidheart.common.content.research.Knowledge.of(server.getServer(), inventory.player.getUUID()).getCompleted()
                                  .contains(GlebeContent.SPORT)
                          : clientKnows.test(GlebeContent.SPORT);

        addSlot(new ParentSlot(bench, GraftingBenchTile.MOTHER, MOTHER_X, PARENT_Y));
        addSlot(new ParentSlot(bench, GraftingBenchTile.FATHER, FATHER_X, PARENT_Y));
        for (int i = 0; i < GraftingBenchTile.OUTPUTS; i++)
            addSlot(new Slot(bench, GraftingBenchTile.OUTPUT + i, OUTPUT_X + i * SLOT, OUTPUT_Y)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return false;
                }
            });
        addSlot(new Slot(bench, GraftingBenchTile.MUTAGEN, MUTAGEN_X, MUTAGEN_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return knowsSport && GlebeMutagens.isMutagen(stack);
            }

            @Override
            public boolean isActive()
            {
                return knowsSport || hasItem();
            }
        });

        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * SLOT, INVENTORY_Y + row * SLOT));
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));

        addDataSlots(data);
    }

    private static class ParentSlot extends Slot
    {
        ParentSlot(Container container, int slot, int x, int y)
        {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return stack.is(GlebeContent.SCION);
        }

        @Override
        public int getMaxStackSize()
        {
            return 1;
        }
    }

    public boolean knowsSport()
    {
        return knowsSport;
    }

    /** The allele a strand in the mutagen slot would force, or null with none chosen. */
    public @org.jspecify.annotations.Nullable Allele strandChoice()
    {
        int choice = data.get(GraftingBenchTile.DATA_CHOICE);
        return choice <= 0 || choice > Allele.values().length ? null : Allele.values()[choice - 1];
    }

    public float progress()
    {
        return Math.clamp(data.get(GraftingBenchTile.DATA_PROGRESS) / 1000F, 0, 1);
    }

    public int offering()
    {
        return data.get(GraftingBenchTile.DATA_OFFERING);
    }

    public boolean grafting()
    {
        return data.get(GraftingBenchTile.DATA_STATE) != 0;
    }

    /** Whether grafting is on but held up by its parents, its outputs or its Offering. */
    public boolean waiting()
    {
        return data.get(GraftingBenchTile.DATA_STATE) == 2;
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (player instanceof ServerPlayer serverPlayer && bench instanceof GraftingBenchTile tile)
            tile.press(serverPlayer, id);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        if (index < BENCH_SLOTS)
        {
            if (!moveItemStackTo(stack, BENCH_SLOTS, BENCH_SLOTS + PLAYER_SLOTS, true))
                return ItemStack.EMPTY;
        }
        else if (stack.is(GlebeContent.SCION) && (!slots.get(GraftingBenchTile.MOTHER).hasItem() || !slots.get(GraftingBenchTile.FATHER).hasItem()))
        {
            var parent = slots.get(slots.get(GraftingBenchTile.MOTHER).hasItem() ? GraftingBenchTile.FATHER : GraftingBenchTile.MOTHER);
            parent.setByPlayer(stack.split(1));
        }
        else if (slots.get(GraftingBenchTile.MUTAGEN).mayPlace(stack))
        {
            if (!moveItemStackTo(stack, GraftingBenchTile.MUTAGEN, GraftingBenchTile.MUTAGEN + 1, false))
                return ItemStack.EMPTY;
        }
        else if (index < BENCH_SLOTS + 27)
        {
            if (!moveItemStackTo(stack, BENCH_SLOTS + 27, BENCH_SLOTS + PLAYER_SLOTS, false))
                return ItemStack.EMPTY;
        }
        else if (!moveItemStackTo(stack, BENCH_SLOTS, BENCH_SLOTS + 27, false))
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
        return bench.stillValid(player);
    }
}
