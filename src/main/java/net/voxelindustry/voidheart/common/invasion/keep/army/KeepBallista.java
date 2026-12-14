package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * A ballista on a keep's wall tower. It lays on a foe in reach, showing the line its bolt will take, which follows them, then holds still for a moment before
 * it looses ({@link EngineAim}); the bolt flies along the line held ({@link BallistaBolt}). Then it winds its arms back before it lays again.
 */
public class KeepBallista extends KeepEngine
{
    /** Its pivot's height over its feet, and how far before the pivot its bolt lies. */
    public static final double PIVOT_HEIGHT = 1.4;
    public static final double MUZZLE_AHEAD = 1.4;

    private static final EntityDataAccessor<Integer> DATA_LAYING = SynchedEntityData.defineId(KeepBallista.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WIND   = SynchedEntityData.defineId(KeepBallista.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_LINE_END = SynchedEntityData.defineId(KeepBallista.class, EntityDataSerializers.VECTOR3);

    private Vec3 heading = Vec3.ZERO;

    public KeepBallista(EntityType<? extends KeepBallista> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return engineAttributes(40, 8);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_LAYING, 0);
        builder.define(DATA_WIND, 0);
        builder.define(DATA_LINE_END, new Vector3f());
    }

    /** How long it has laid, from 1, or 0 when it lays on nobody. */
    public int laying()
    {
        return entityData.get(DATA_LAYING);
    }

    /** How long it has left winding its arms back after a bolt. */
    public int winding()
    {
        return entityData.get(DATA_WIND);
    }

    /** Where the line it lays ends. */
    public Vec3 lineEnd()
    {
        var end = entityData.get(DATA_LINE_END);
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
        return KeepBalance.BALLISTA_RANGE;
    }

    @Override
    protected double down()
    {
        return KeepBalance.BALLISTA_DOWN;
    }

    @Override
    protected double up()
    {
        return KeepBalance.BALLISTA_UP;
    }

    @Override
    protected void work(ServerLevel level, @Nullable LivingEntity target)
    {
        int wind = winding();
        if (wind > 0)
        {
            entityData.set(DATA_WIND, wind - 1);
            return;
        }
        int laying = laying();
        if (laying == 0)
        {
            if (target == null)
            {
                rest(KeepBalance.BALLISTA_TURN * 0.3F);
                return;
            }
            playSound(VoidHeartSounds.BALLISTA_LAY, 2, 0.9F + random.nextFloat() * 0.15F);
        }
        laying++;
        entityData.set(DATA_LAYING, laying);
        if (EngineAim.follows(laying) && target != null)
            heading = aimPoint(target).subtract(position().add(0, PIVOT_HEIGHT, 0)).normalize();
        if (heading.lengthSqr() < 1e-6)
            heading = Vec3.directionFromRotation(getXRot(), getYHeadRot());
        turnToward(heading, KeepBalance.BALLISTA_TURN);
        // The line runs from where the bolt lies as far as the bolt will fly
        var from = muzzleToward(position().add(0, PIVOT_HEIGHT, 0).add(heading));
        var end = level.clip(new ClipContext(from, from.add(heading.scale(range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        entityData.set(DATA_LINE_END, new Vector3f((float) end.x, (float) end.y, (float) end.z));
        if (!EngineAim.looses(laying))
            return;
        BallistaBolt.loose(level, this, from, heading);
        playSound(VoidHeartSounds.BALLISTA_LOOSE, 3, 0.8F + random.nextFloat() * 0.1F);
        entityData.set(DATA_LAYING, 0);
        entityData.set(DATA_WIND, KeepBalance.BALLISTA_WIND);
        heading = Vec3.ZERO;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.KEEP_BALLISTA;
    }
}
