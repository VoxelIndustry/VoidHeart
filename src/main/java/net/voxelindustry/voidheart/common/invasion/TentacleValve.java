package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * A valve of a docked tentacle: one of the swollen feeding sacs clinging to its lowest reach, through which the harvest is drawn up. It is held to the
 * tentacle wherever it sways ({@link TentacleValves}) and never moves of its own; struck by hand, arrow or blast, it bursts, and with every valve burst
 * the tentacle tears loose. It is never saved: the breach remembers which are burst, and the rest are hung again when the tentacle is next loaded.
 */
public class TentacleValve extends Mob
{
    private static final EntityDataAccessor<Integer> DATA_SIDE = SynchedEntityData.defineId(TentacleValve.class, EntityDataSerializers.INT);

    private long node;
    private int  valve = -1;

    public TentacleValve(EntityType<? extends TentacleValve> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, InvasionBalance.VALVE_HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.SCALE, InvasionBalance.VALVE_SCALE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_SIDE, Direction.NORTH.get3DDataValue());
    }

    void hang(long node, int valve, Direction toward)
    {
        this.node = node;
        this.valve = valve;
        entityData.set(DATA_SIDE, toward.get3DDataValue());
    }

    /**
     * Turns it to the side the tentacle is on now.
     */
    void clingToward(Direction toward)
    {
        entityData.set(DATA_SIDE, toward.get3DDataValue());
    }

    public long node()
    {
        return node;
    }

    public int valve()
    {
        return valve;
    }

    /**
     * The side of it the tentacle is on, which it clings to.
     */
    public Direction side()
    {
        return Direction.from3DDataValue(entityData.get(DATA_SIDE));
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level && !TentacleValves.holds(level, this))
            discard();
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level && valve >= 0)
            TentacleValves.burst(level, this);
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity)
    {
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return SoundEvents.SLIME_DEATH;
    }

    @Override
    public float getVoicePitch()
    {
        return 0.4F;
    }
}
