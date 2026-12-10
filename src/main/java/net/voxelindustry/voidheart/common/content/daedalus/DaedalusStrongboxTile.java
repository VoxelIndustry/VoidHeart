package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusGarrisonState;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusGarrisons;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobPlan;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobSpawner;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a strongbox holds, rolled from its loot table on first opening as a barrel's is, and which garrison keeps it sealed. The garrison is found
 * from where it stands, and how many of it stood is worked out from the plan the first time one of them falls, then kept.
 */
public class DaedalusStrongboxTile extends RandomizableContainerBlockEntity
{
    private static final Component NAME = Component.translatable("block." + MODID + ".daedalus_strongbox");
    private static final int SIZE = 27;
    private static final int CHECK_INTERVAL = 20;
    // Apart from NO_GARRISON, which is an answer
    private static final int UNKNOWN = -2;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int garrison = UNKNOWN;
    private int standing = UNKNOWN;

    public DaedalusStrongboxTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.DAEDALUS_STRONGBOX, pos, state);
    }

    void tickSealed(ServerLevel level)
    {
        if ((level.getGameTime() + getBlockPos().asLong()) % CHECK_INTERVAL != 0)
            return;
        var district = district(level);
        if (district == null)
            return;
        // Nothing to work out until one of them has fallen
        if (DaedalusGarrisonState.get(level.getServer()).fallen(district, garrison(level, district)) > 0)
            tryUnseal(level);
    }

    /**
     * Opens the strongbox if all of its garrison has fallen.
     *
     * @return whether it stands open now
     */
    boolean tryUnseal(ServerLevel level)
    {
        if (!getBlockState().getValue(DaedalusStrongboxBlock.SEALED))
            return true;
        var district = district(level);
        // Out of a district, where no garrison could keep it, it has no reason to stay shut
        if (district != null)
        {
            int index = garrison(level, district);
            if (index != DaedalusMobPlan.NO_GARRISON)
            {
                if (standing == UNKNOWN)
                {
                    standing = DaedalusMobSpawner.standing(DistrictPlans.get(level.getSeed(), district), index);
                    setChanged();
                }
                if (DaedalusGarrisonState.get(level.getServer()).fallen(district, index) < standing && !garrisonGone(level, district, index))
                    return false;
            }
        }

        level.setBlockAndUpdate(getBlockPos(), getBlockState().setValue(DaedalusStrongboxBlock.SEALED, false));
        var pos = getBlockPos();
        level.playSound(null, pos, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 8, 0.25, 0.05, 0.25, 0.01);
        return true;
    }

    /**
     * Whether none of its garrison is left anywhere in its district, with every chunk of it loaded, which frees a strongbox whose garrison never
     * stood in full: chunks generated before garrisons were, or mobs taken by something other than death. Its mobs are fenced into the district,
     * not the room, so the whole district is searched: one that wandered off is still standing.
     */
    private boolean garrisonGone(ServerLevel level, DistrictPos district, int index)
    {
        int minX = district.originX();
        int minZ = district.originZ();
        int maxX = minX + DistrictPos.SIZE - 1;
        int maxZ = minZ + DistrictPos.SIZE - 1;
        for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++)
        {
            for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++)
            {
                if (!level.areEntitiesActuallyLoadedAndTicking(new ChunkPos(chunkX, chunkZ)))
                    return false;
            }
        }
        var tag = DaedalusGarrisonState.tag(district, index);
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(minX, level.getMinY(), minZ, maxX + 1, level.getMaxY() + 1, maxZ + 1),
                entity -> entity.isAlive() && entity.entityTags().contains(tag)).isEmpty();
    }

    private DistrictPos district(ServerLevel level)
    {
        var pos = getBlockPos();
        if (level.dimension() != VoidDaedalus.WORLD_KEY || !DistrictPos.isInsideDistrict(pos.getX(), pos.getZ()))
            return null;
        return DistrictPos.at(pos.getX(), pos.getZ());
    }

    private int garrison(ServerLevel level, DistrictPos district)
    {
        if (garrison == UNKNOWN)
        {
            var pos = getBlockPos();
            garrison = DaedalusGarrisons.at(DistrictPlans.get(level.getSeed(), district), pos.getX(), pos.getY(), pos.getZ());
            setChanged();
        }
        return garrison;
    }

    // A sealed strongbox gives nothing to a hopper, and takes nothing either
    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack)
    {
        return !getBlockState().getValue(DaedalusStrongboxBlock.SEALED);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        return !getBlockState().getValue(DaedalusStrongboxBlock.SEALED);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (!trySaveLootTable(output))
            ContainerHelper.saveAllItems(output, items);
        output.putInt("garrison", garrison);
        output.putInt("standing", standing);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(input))
            ContainerHelper.loadAllItems(input, items);
        garrison = input.getIntOr("garrison", UNKNOWN);
        standing = input.getIntOr("standing", UNKNOWN);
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
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    public void startOpen(net.minecraft.world.entity.ContainerUser user)
    {
        if (!remove && !user.getLivingEntity().isSpectator() && level != null)
            level.playSound(null, getBlockPos(), SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.5F, 0.7F);
    }

    @Override
    public void stopOpen(net.minecraft.world.entity.ContainerUser user)
    {
        if (!remove && !user.getLivingEntity().isSpectator() && level != null)
            level.playSound(null, getBlockPos(), SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 0.7F);
    }
}
