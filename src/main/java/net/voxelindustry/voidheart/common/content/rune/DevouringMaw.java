package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * The devouring bite's maw: two jaws of flesh that rise gaping round a creature, facing whoever called them, and snap shut on it. A bite holds a moment and
 * lets go; a devouring keeps them shut and the maw shrinks away with what it took. It follows its creature until it closes. It is never saved and nothing can
 * strike it.
 */
public class DevouringMaw extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_TARGET   = SynchedEntityData.defineId(DevouringMaw.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DEVOURED = SynchedEntityData.defineId(DevouringMaw.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float>   DATA_WIDTH    = SynchedEntityData.defineId(DevouringMaw.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float>   DATA_HEIGHT   = SynchedEntityData.defineId(DevouringMaw.class, EntityDataSerializers.FLOAT);

    /** Ticks it takes to rise gaping, when it snaps shut, how long a bite stays shut and takes to open, and how long a devouring takes to shrink away. */
    public static final int GAPE      = 3;
    public static final int CLOSES    = 7;
    public static final int BITE_HOLD = 3;
    public static final int OPENS     = 4;
    public static final int SINKS     = 2;
    public static final int SHRINKS   = 8;

    private @Nullable Predicate<LivingEntity> bite;

    public DevouringMaw(EntityType<? extends DevouringMaw> type, Level level)
    {
        super(type, level);
        noPhysics = true;
    }

    /**
     * Raises a maw round the creature, facing the caster. The bite runs when it closes and tells whether it devoured what it closed on.
     */
    public static DevouringMaw open(ServerLevel level, LivingEntity caster, LivingEntity target, Predicate<LivingEntity> bite)
    {
        var maw = new DevouringMaw(VoidHeartEntities.DEVOURING_MAW, level);
        maw.bite = bite;
        maw.setPos(target.getX(), target.getY(), target.getZ());
        maw.setYRot((float) (Mth.atan2(caster.getZ() - target.getZ(), caster.getX() - target.getX()) * Mth.RAD_TO_DEG) - 90);
        maw.entityData.set(DATA_TARGET, target.getId());
        maw.entityData.set(DATA_WIDTH, target.getBbWidth());
        maw.entityData.set(DATA_HEIGHT, target.getBbHeight());
        level.addFreshEntity(maw);
        return maw;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_TARGET, -1);
        builder.define(DATA_DEVOURED, false);
        builder.define(DATA_WIDTH, 0.6F);
        builder.define(DATA_HEIGHT, 1.8F);
    }

    public boolean devoured()
    {
        return entityData.get(DATA_DEVOURED);
    }

    public float preyWidth()
    {
        return entityData.get(DATA_WIDTH);
    }

    public float preyHeight()
    {
        return entityData.get(DATA_HEIGHT);
    }

    /** How long it lasts in all, by whether it devoured. */
    public static int lasts(boolean devoured)
    {
        return devoured ? CLOSES + SHRINKS : CLOSES + BITE_HOLD + OPENS + SINKS;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        var target = level.getEntity(entityData.get(DATA_TARGET)) instanceof LivingEntity living && living.isAlive() ? living : null;
        if (tickCount < CLOSES && target != null)
            setPos(target.getX(), target.getY(), target.getZ());
        else if (tickCount == CLOSES && target != null && bite != null)
            entityData.set(DATA_DEVOURED, bite.test(target));
        if (tickCount >= lasts(devoured()) || bite == null)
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
