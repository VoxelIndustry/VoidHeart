package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

/**
 * The roots Treant's Rooting spreads on the ground under whoever took root. It stands where they stood and only spreads and withers; the litany's work
 * ({@link TreantRootingLitany}) tells it when to wither and takes it away. It is never saved and nothing can strike it.
 */
public class RootSpread extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_WITHERING = SynchedEntityData.defineId(RootSpread.class, EntityDataSerializers.INT);

    /** Ticks the roots take to spread, and to wither once let go. */
    public static final int SPREADS = 8;
    public static final int WITHERS = 6;

    public RootSpread(EntityType<? extends RootSpread> type, Level level)
    {
        super(type, level);
        noPhysics = true;
    }

    public static RootSpread spread(ServerLevel level, double x, double y, double z)
    {
        var roots = new RootSpread(VoidHeartEntities.ROOT_SPREAD, level);
        roots.setPos(x, y, z);
        roots.setYRot(level.getRandom().nextFloat() * 360);
        level.addFreshEntity(roots);
        return roots;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_WITHERING, -1);
    }

    /** Starts it withering; it goes once withered. */
    public void wither()
    {
        if (entityData.get(DATA_WITHERING) < 0)
            entityData.set(DATA_WITHERING, tickCount);
    }

    /** The tick it began withering, or -1. */
    public int witheringSince()
    {
        return entityData.get(DATA_WITHERING);
    }

    @Override
    public void tick()
    {
        super.tick();
        int since = witheringSince();
        if (!level().isClientSide() && since >= 0 && tickCount - since >= WITHERS)
            discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return false;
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
