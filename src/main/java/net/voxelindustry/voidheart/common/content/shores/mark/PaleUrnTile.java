package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a pale urn holds: a hopper's worth, rolled from its pilgrim's table the first time anything reaches in, when its lid comes off. The chunk writer
 * names the table. An urn in a Ferryman's barque also keeps the barque's hold, which it sends to clients alone, for its tide to be drawn there and draw
 * them ({@link BarqueHolds}). An urn on an Almoner's alms table tells {@link AlmsShrines} of each take from it by whoever took it, a swap for as many of
 * something else included, and gives nothing to a hopper, so its greed can't be got round. An urn in a Thurifer's censer court keeps the court's smoke, which it sends to clients for it to be drawn
 * and close their fog ({@link CenserSmokes}).
 */
public class PaleUrnTile extends RandomizableContainerBlockEntity
{
    private static final Component NAME = Component.translatable("block." + MODID + ".pale_urn");
    public static final int        SIZE = 5;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    // Its barque's hold, if it stands in one: each column's x and z from the urn, the height those in it stand at, and the way to the stern
    private int[]                  hold  = new int[0];
    private int                    holdFloor;
    private @Nullable Direction    stern;
    // Whether it stands on an alms table
    private boolean                alms;
    // The smoke of the court it stands in, if it stands in one: half the court's floor, the height those in it stand at and the land's top round it
    private int                    smokeHalf;
    private int                    smokeFloor;
    private int                    smokeFeet;

    public PaleUrnTile(BlockPos pos, BlockState state)
    {
        super(ShoresContent.PALE_URN_TILE, pos, state);
    }

    /** The table an urn at a pilgrim's mark rolls from. */
    public static ResourceKey<LootTable> table(ShoresPilgrim pilgrim)
    {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/shores_mark_" + pilgrim.getSerializedName()));
    }

    /** Fills it from a table, as the chunk writer does. */
    public void fill(ResourceKey<LootTable> table, long seed)
    {
        setLootTable(table, seed);
        setChanged();
    }

    /** Keeps the hold of the barque it stands in, as the chunk writer does. */
    public void hold(List<int[]> cells, int floor, Direction stern)
    {
        hold = new int[cells.size() * 2];
        for (int index = 0; index < cells.size(); index++)
        {
            hold[index * 2] = cells.get(index)[0] - getBlockPos().getX();
            hold[index * 2 + 1] = cells.get(index)[1] - getBlockPos().getZ();
        }
        holdFloor = floor;
        this.stern = stern;
        setChanged();
    }

    /** Marks it as standing on an alms table, as the chunk writer does. */
    public void alms()
    {
        alms = true;
        setChanged();
    }

    /** Keeps the smoke of the Thurifer's court it stands in, as the chunk writer does. */
    public void smoke(int half, int floor, int feet)
    {
        smokeHalf = half;
        smokeFloor = floor;
        smokeFeet = feet;
        setChanged();
    }

    /** The smoke of the court it stands in, or null. */
    public CenserSmokes.@Nullable Smoke smoke()
    {
        if (smokeHalf <= 0 || level == null)
            return null;
        return new CenserSmokes.Smoke(level, getBlockPos().immutable(), smokeHalf, smokeFloor, smokeFeet);
    }

    /** Whether it stands on an alms table. */
    public boolean isAlms()
    {
        return alms;
    }

    /** Whether anything of what a slot held before has left it: fewer of it, or something else in its place. */
    private boolean took(ItemStack[] before)
    {
        for (int slot = 0; slot < SIZE; slot++)
        {
            var now = items.get(slot);
            if (!before[slot].isEmpty() && (!ItemStack.isSameItemSameComponents(before[slot], now) || now.getCount() < before[slot].getCount()))
                return true;
        }
        return false;
    }

    /** A hopper takes nothing from an alms table's urn. */
    @Override
    public boolean canTakeItem(net.minecraft.world.Container target, int slot, ItemStack stack)
    {
        return !alms && super.canTakeItem(target, slot, stack);
    }

    /** The hold of the barque it stands in, or null. */
    public BarqueHolds.@Nullable Hold hold()
    {
        if (stern == null || hold.length == 0 || level == null)
            return null;
        var cells = new ArrayList<BlockPos>();
        for (int index = 0; index + 1 < hold.length; index += 2)
            cells.add(new BlockPos(getBlockPos().getX() + hold[index], holdFloor, getBlockPos().getZ() + hold[index + 1]));
        return BarqueHolds.Hold.of(level, getBlockPos(), cells, holdFloor, stern);
    }

    private void showHold()
    {
        if (level == null || !level.isClientSide())
            return;
        var shown = hold();
        if (shown != null)
            BarqueHolds.seen(shown);
        var smoke = smoke();
        if (smoke != null)
            CenserSmokes.seen(smoke);
    }

    @Override
    public void clearRemoved()
    {
        super.clearRemoved();
        showHold();
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        if (level != null && level.isClientSide())
        {
            BarqueHolds.gone(getBlockPos());
            CenserSmokes.gone(getBlockPos());
        }
    }

    /** Clients are sent its hold or its court's smoke alone, never what it holds. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        var tag = new CompoundTag();
        if (stern != null && hold.length > 0)
        {
            tag.putIntArray("hold", hold);
            tag.putInt("hold_floor", holdFloor);
            tag.putInt("stern", stern.get2DDataValue());
        }
        if (smokeHalf > 0)
            tag.putIntArray("smoke", new int[] { smokeHalf, smokeFloor, smokeFeet });
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Sets its lid back on over what a table rolls, for review. */
    public void reset(ServerLevel level, ResourceKey<LootTable> table)
    {
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        setLootTable(table, level.getSeed() ^ getBlockPos().asLong());
        level.setBlockAndUpdate(getBlockPos(), getBlockState().setValue(PaleUrnBlock.OPEN, false));
        setChanged();
    }

    @Override
    public void unpackLootTable(@Nullable Player player)
    {
        boolean sealed = getLootTable() != null;
        super.unpackLootTable(player);
        if (sealed && level instanceof ServerLevel server && getBlockState().is(ShoresContent.PALE_URN) && !getBlockState().getValue(PaleUrnBlock.OPEN))
        {
            server.setBlockAndUpdate(getBlockPos(), getBlockState().setValue(PaleUrnBlock.OPEN, true));
            server.playSound(null, getBlockPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (!trySaveLootTable(output))
            ContainerHelper.saveAllItems(output, items);
        if (stern != null && hold.length > 0)
        {
            output.putIntArray("hold", hold);
            output.putInt("hold_floor", holdFloor);
            output.putInt("stern", stern.get2DDataValue());
        }
        if (alms)
            output.putBoolean("alms", true);
        if (smokeHalf > 0)
            output.putIntArray("smoke", new int[] { smokeHalf, smokeFloor, smokeFeet });
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(input))
            ContainerHelper.loadAllItems(input, items);
        hold = input.getIntArray("hold").orElse(new int[0]);
        holdFloor = input.getIntOr("hold_floor", 0);
        stern = input.getInt("stern").map(Direction::from2DDataValue).orElse(null);
        alms = input.getBooleanOr("alms", false);
        int[] smoke = input.getIntArray("smoke").orElse(new int[0]);
        smokeHalf = smoke.length == 3 ? smoke[0] : 0;
        smokeFloor = smoke.length == 3 ? smoke[1] : 0;
        smokeFeet = smoke.length == 3 ? smoke[2] : 0;
        showHold();
    }

    @Override
    public int getContainerSize()
    {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems()
    {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items)
    {
        this.items = items;
    }

    @Override
    protected Component getDefaultName()
    {
        return NAME;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory)
    {
        return alms ? new AlmsMenu(containerId, inventory) : new HopperMenu(containerId, inventory, this);
    }

    /** An alms urn's menu: every click that takes from the urn is a take of the player who clicked. */
    private final class AlmsMenu extends HopperMenu
    {
        AlmsMenu(int containerId, Inventory inventory)
        {
            super(containerId, inventory, PaleUrnTile.this);
        }

        @Override
        public void clicked(int slot, int button, ContainerInput input, Player player)
        {
            var before = new ItemStack[SIZE];
            for (int index = 0; index < SIZE; index++)
                before[index] = items.get(index).copy();
            super.clicked(slot, button, input, player);
            if (player instanceof ServerPlayer taker && level instanceof ServerLevel server && took(before))
                AlmsShrines.took(server, getBlockPos(), taker);
        }
    }

    @Override
    public void startOpen(ContainerUser user)
    {
        if (!remove && !user.getLivingEntity().isSpectator() && level != null)
            level.playSound(null, getBlockPos(), SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.4F, 0.7F);
    }
}
