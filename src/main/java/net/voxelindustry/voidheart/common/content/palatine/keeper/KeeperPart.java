package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * One limb of a keeper of the palatine halls that can be struck on its own, set where its keeper holds it each tick. Blows on it are its keeper's to weigh
 * ({@link PalatineKeeper#hurtPart}). It is never saved, its keeper making it again as it loads, and goes when its keeper does.
 */
public class KeeperPart extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_KEEPER = SynchedEntityData.defineId(KeeperPart.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SLOT   = SynchedEntityData.defineId(KeeperPart.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float>   DATA_WIDTH  = SynchedEntityData.defineId(KeeperPart.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float>   DATA_HEIGHT = SynchedEntityData.defineId(KeeperPart.class, EntityDataSerializers.FLOAT);

    // How long it waits with no keeper before it goes
    private static final int ORPHAN_TICKS = 40;

    private int orphaned;

    public KeeperPart(EntityType<? extends KeeperPart> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void hold(PalatineKeeper keeper, int slot, float width, float height)
    {
        entityData.set(DATA_KEEPER, keeper.getId());
        entityData.set(DATA_SLOT, slot);
        entityData.set(DATA_WIDTH, width);
        entityData.set(DATA_HEIGHT, height);
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_KEEPER, -1);
        builder.define(DATA_SLOT, 0);
        builder.define(DATA_WIDTH, 1F);
        builder.define(DATA_HEIGHT, 1F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_WIDTH.equals(key) || DATA_HEIGHT.equals(key))
            refreshDimensions();
    }

    public int slot()
    {
        return entityData.get(DATA_SLOT);
    }

    public @Nullable PalatineKeeper keeper()
    {
        return level().getEntity(entityData.get(DATA_KEEPER)) instanceof PalatineKeeper keeper ? keeper : null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        return EntityDimensions.scalable(entityData.get(DATA_WIDTH), entityData.get(DATA_HEIGHT));
    }

    @Override
    public void tick()
    {
        super.tick();
        var keeper = keeper();
        if (level().isClientSide())
        {
            if (keeper != null)
                keeper.partSeen(this);
            return;
        }
        orphaned = keeper == null || !keeper.isAlive() ? orphaned + 1 : 0;
        if (orphaned > ORPHAN_TICKS)
            discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        var keeper = keeper();
        return keeper != null && keeper.isAlive() && keeper.hurtPart(level, source, damage, slot());
    }

    @Override
    public boolean isPickable()
    {
        var keeper = keeper();
        return keeper != null && keeper.isPickable();
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other)
    {
        return false;
    }

    /** One part of a keeper is the same keeper. */
    @Override
    public boolean is(Entity other)
    {
        return this == other || other == keeper();
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
