package net.voxelindustry.voidheart.common.invasion.worm;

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
 * One length of a worm's body, held by its head where its spine lies ({@link Jormungandr}). It has no will of its own: blows on it are blows on the
 * worm, sprayed from here, and it goes when its head does. It is never saved, its head making it again as it loads.
 */
public class WormSegment extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_HEAD  = SynchedEntityData.defineId(WormSegment.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_INDEX = SynchedEntityData.defineId(WormSegment.class, EntityDataSerializers.INT);

    // How long it waits with no head holding it before it goes
    private static final int ORPHAN_TICKS = 40;

    private int heldAt;

    public WormSegment(EntityType<? extends WormSegment> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void hold(Jormungandr head, int index)
    {
        entityData.set(DATA_HEAD, head.getId());
        entityData.set(DATA_INDEX, index);
        refreshDimensions();
    }

    void snapToPose(double x, double y, double z, float yaw, float pitch)
    {
        setPos(x, y, z);
        setYRot(yaw);
        setXRot(pitch);
        heldAt = tickCount;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_HEAD, -1);
        builder.define(DATA_INDEX, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_INDEX.equals(key))
            refreshDimensions();
    }

    /** @return its place in the body, 0 the first behind the head */
    public int index()
    {
        return entityData.get(DATA_INDEX);
    }

    public @Nullable Jormungandr head()
    {
        return level().getEntity(entityData.get(DATA_HEAD)) instanceof Jormungandr worm ? worm : null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        float girth = JormungandrBalance.girth(index());
        return EntityDimensions.scalable(girth, girth);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
            return;
        var head = head();
        if ((head == null || !head.isAlive()) && tickCount - heldAt > ORPHAN_TICKS)
            discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        var head = head();
        if (head == null || !head.isAlive())
            return false;
        return head.hurtFrom(level, source, damage, getBoundingBox().getCenter());
    }

    @Override
    public boolean isPickable()
    {
        return true;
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

    /** One part of a worm is the same worm. */
    @Override
    public boolean is(Entity other)
    {
        return this == other || other == head();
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
