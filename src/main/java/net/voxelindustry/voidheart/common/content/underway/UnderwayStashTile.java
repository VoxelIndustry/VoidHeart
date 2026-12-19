package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a fort's locker, crate, cabinet or bin holds: a few slots, rolled from its stash's table the first time anything reaches in. A fort writes these
 * props without their block entity, so forts written before they held anything fill the same way; one a player set down holds only what they put in.
 */
public class UnderwayStashTile extends RandomizableContainerBlockEntity
{
    private NonNullList<ItemStack> items;
    // Whether its table was dealt or never will be: rolled, or set down by a player
    private boolean settled;

    public UnderwayStashTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.UNDERWAY_STASH, pos, state);
        items = NonNullList.withSize(slots(state), ItemStack.EMPTY);
    }

    private static int slots(BlockState state)
    {
        var stash = stash(state);
        return stash == null ? 5 : stash.slots();
    }

    private static @Nullable UnderwayStash stash(BlockState state)
    {
        return state.getBlock() instanceof UnderwayStashBlock block ? UnderwayStash.of(block.prop()) : null;
    }

    /** It holds only what it is given: set down by a player, it rolls nothing. */
    void settle()
    {
        settled = true;
        setChanged();
    }

    @Override
    public void unpackLootTable(@Nullable Player player)
    {
        // Dealt its table the first time anything reaches in, as long as it still stands where a fort wrote it
        if (!settled && lootTable == null && level instanceof ServerLevel server && server.dimension() == VoidDaedalus.WORLD_KEY
            && getBlockPos().getY() <= UnderwayLevels.TOP_Y)
        {
            var stash = stash(getBlockState());
            if (stash != null)
                setLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/" + stash.table())), server.getSeed() ^ getBlockPos().asLong() * 31);
        }
        if (!settled)
        {
            settled = true;
            setChanged();
        }
        super.unpackLootTable(player);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putBoolean("settled", settled);
        if (!trySaveLootTable(output))
            ContainerHelper.saveAllItems(output, items);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        settled = input.getBooleanOr("settled", false);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(input))
            ContainerHelper.loadAllItems(input, items);
    }

    @Override
    public int getContainerSize()
    {
        return items.size();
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
        return getBlockState().getBlock().getName();
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory)
    {
        return getContainerSize() == 9 ? new DispenserMenu(containerId, inventory, this) : new HopperMenu(containerId, inventory, this);
    }
}
