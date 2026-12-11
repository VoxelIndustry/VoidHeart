package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * What a section's locker or a supply crate holds, rolled from its loot table on first opening as a barrel's is. A locker stays sealed while its
 * section is not secured; a crate never is.
 */
public class UnderwayCacheTile extends RandomizableContainerBlockEntity
{
    private static final int SIZE = 27;
    private static final int CHECK_INTERVAL = 20;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    public UnderwayCacheTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.UNDERWAY_CACHE, pos, state);
    }

    private boolean isSealed()
    {
        var state = getBlockState();
        return state.hasProperty(UnderwayLockerBlock.SEALED) && state.getValue(UnderwayLockerBlock.SEALED);
    }

    void tickSealed(ServerLevel level)
    {
        if ((level.getGameTime() + getBlockPos().asLong()) % CHECK_INTERVAL == 0)
            tryUnseal(level);
    }

    /**
     * Opens the locker if its section is secured.
     *
     * @return whether it stands open now
     */
    boolean tryUnseal(ServerLevel level)
    {
        if (!isSealed())
            return true;
        var security = UnderwaySecurity.of(level);
        var key = UnderwaySecurity.Key.at(getBlockPos());
        // Out of the Underway, where no section could keep it, it has no reason to stay shut
        if (security != null && key != null && !security.isSecured(level, key))
            return false;

        level.setBlockAndUpdate(getBlockPos(), getBlockState().setValue(UnderwayLockerBlock.SEALED, false));
        var pos = getBlockPos();
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, 0.6F);
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.4F, 1.8F);
        var front = getBlockState().getValue(UnderwayLockerBlock.FACING);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5 + front.getStepX() * 0.55, pos.getY() + 0.6, pos.getZ() + 0.5 + front.getStepZ() * 0.55,
                6, 0.2, 0.2, 0.2, 0.01);
        return true;
    }

    // A sealed locker gives nothing to a hopper, and takes nothing either
    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack)
    {
        return !isSealed();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        return !isSealed();
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (!trySaveLootTable(output))
            ContainerHelper.saveAllItems(output, items);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(input))
            ContainerHelper.loadAllItems(input, items);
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
        return getBlockState().getBlock().getName();
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory)
    {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    public void startOpen(ContainerUser user)
    {
        if (!remove && !user.getLivingEntity().isSpectator() && level != null)
            level.playSound(null, getBlockPos(), isLocker() ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.5F, 0.8F);
    }

    @Override
    public void stopOpen(ContainerUser user)
    {
        if (!remove && !user.getLivingEntity().isSpectator() && level != null)
            level.playSound(null, getBlockPos(), isLocker() ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 0.8F);
    }

    private boolean isLocker()
    {
        return getBlockState().hasProperty(UnderwayLockerBlock.SEALED);
    }
}
