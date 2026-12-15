package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * The void-fire turret on a keep's roof and its gatehouse: a fixed head that turns on its mount and pours the Dragoon's beam ({@link VoidFireBeam}) on a foe
 * below, charging first, then turning after them no faster than the beam may, over a longer reach from its height. It rests between beams.
 */
public class KeepTurret extends KeepEngine
{
    public static final double PIVOT_HEIGHT = 1.17;
    public static final double MUZZLE_AHEAD = 0.8;

    private static final EntityDataAccessor<Integer>  DATA_BEAM     = SynchedEntityData.defineId(KeepTurret.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_BEAM_END = SynchedEntityData.defineId(KeepTurret.class, EntityDataSerializers.VECTOR3);

    private Vec3 beamDirection = Vec3.ZERO;
    private int  resting;

    public KeepTurret(EntityType<? extends KeepTurret> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return engineAttributes(80, 14);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_BEAM, 0);
        builder.define(DATA_BEAM_END, new Vector3f());
    }

    /** How long it has charged and fired, from 1, or 0 at rest. */
    public int beamTicks()
    {
        return entityData.get(DATA_BEAM);
    }

    public boolean isFiring()
    {
        int ticks = beamTicks();
        return VoidFireBeam.isFiring(ticks) && !VoidFireBeam.isOver(ticks);
    }

    public Vec3 beamEnd()
    {
        var end = entityData.get(DATA_BEAM_END);
        return new Vec3(end.x(), end.y(), end.z());
    }

    @Override
    protected double pivotHeight()
    {
        return PIVOT_HEIGHT;
    }

    @Override
    protected double muzzleAhead()
    {
        return MUZZLE_AHEAD;
    }

    @Override
    protected double range()
    {
        return KeepBalance.TURRET_RANGE;
    }

    @Override
    protected double down()
    {
        return KeepBalance.TURRET_DOWN;
    }

    @Override
    protected double up()
    {
        return KeepBalance.TURRET_UP;
    }

    @Override
    protected void work(ServerLevel level, @Nullable LivingEntity target)
    {
        int ticks = beamTicks();
        if (ticks == 0)
        {
            if (resting > 0)
                resting--;
            if (resting > 0 || target == null)
            {
                rest(3);
                return;
            }
            beamDirection = Vec3.ZERO;
            playSound(VoidHeartSounds.DRAGOON_CHARGE, 2.5F, 0.8F);
        }
        ticks++;
        entityData.set(DATA_BEAM, ticks);
        var pivot = position().add(0, PIVOT_HEIGHT, 0);
        var wanted = target != null ? aimPoint(target).subtract(pivot).normalize() : beamDirection;
        if (wanted.lengthSqr() < 1e-6)
            wanted = Vec3.directionFromRotation(getXRot(), getYHeadRot());
        beamDirection = VoidFireBeam.aim(beamDirection, wanted, ticks);
        turnToward(beamDirection, 180);
        var from = pivot.add(beamDirection.scale(MUZZLE_AHEAD));
        if (VoidFireBeam.isFiring(ticks))
        {
            if (ticks == VoidFireBeam.CHARGE_TICKS + 1)
                playSound(VoidHeartSounds.DRAGOON_BEAM, 3, 0.8F);
            var end = VoidFireBeam.end(level, this, from, beamDirection, range());
            entityData.set(DATA_BEAM_END, new Vector3f((float) end.x, (float) end.y, (float) end.z));
            if (VoidFireBeam.burnsAt(ticks))
                VoidFireBeam.burnLiving(level, this, from, end, this::isFoe);
        }
        if (VoidFireBeam.isOver(ticks))
        {
            entityData.set(DATA_BEAM, 0);
            resting = KeepBalance.TURRET_REST;
        }
    }

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (!level().isClientSide())
            return;
        int ticks = beamTicks();
        if (ticks == 0)
            return;
        var from = muzzle(1);
        if (isFiring())
            VoidFireBeam.firing(level(), random, from, beamEnd(), ticks);
        else if (!VoidFireBeam.isFiring(ticks))
            VoidFireBeam.charging(level(), random, from, Vec3.directionFromRotation(getXRot(), getYHeadRot()), ticks);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.KEEP_TURRET;
    }
}
