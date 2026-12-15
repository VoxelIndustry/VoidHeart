package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A sapper's charge set against a wall: it hisses, its lens lit, for its fuse, then blows a hole through the wall about three wide and three high, and hurts
 * whatever stands near. A blow on it before then breaks it open and it comes to nothing. Never saved: a charge unloaded mid-fuse is gone.
 */
public class SapperCharge extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_FUSE = SynchedEntityData.defineId(SapperCharge.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Direction> DATA_FACE = SynchedEntityData.defineId(SapperCharge.class, EntityDataSerializers.DIRECTION);

    /** How often its hiss sounds. */
    private static final int HISS_EVERY = 15;

    private @Nullable BlockPos wall;
    private BlockPos           keep = BlockPos.ZERO;
    private @Nullable LivingEntity sapper;

    public SapperCharge(EntityType<? extends SapperCharge> type, Level level)
    {
        super(type, level);
    }

    /** Sets it on the face of a wall toward a way, its blast sparing a keep's own ground. */
    public void plant(BlockPos wall, Direction face, BlockPos keep, @Nullable LivingEntity sapper)
    {
        this.wall = wall.immutable();
        this.keep = keep.immutable();
        this.sapper = sapper;
        entityData.set(DATA_FACE, face);
        entityData.set(DATA_FUSE, KeepBalance.CHARGE_FUSE);
        var at = Vec3.atCenterOf(wall).add(face.getStepX() * 0.5, -0.5 + 0.2, face.getStepZ() * 0.5);
        snapTo(at.x, at.y, at.z, face.toYRot(), 0);
    }

    public Direction face()
    {
        return entityData.get(DATA_FACE);
    }

    public int fuse()
    {
        return entityData.get(DATA_FUSE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_FUSE, KeepBalance.CHARGE_FUSE);
        builder.define(DATA_FACE, Direction.NORTH);
    }

    @Override
    public void tick()
    {
        super.tick();
        int fuse = fuse();
        var face = face();
        if (level().isClientSide())
        {
            var spark = position().add(face.getStepX() * 0.15, 0.45, face.getStepZ() * 0.15);
            level().addParticle(ParticleTypes.SMOKE, spark.x, spark.y, spark.z, face.getStepX() * 0.02, 0.03, face.getStepZ() * 0.02);
            if (random.nextInt(3) == 0)
                level().addParticle(ParticleTypes.SMALL_FLAME, spark.x, spark.y, spark.z, 0, 0.01, 0);
            return;
        }
        var level = (ServerLevel) level();
        if (wall == null || level.getBlockState(wall).isAir())
        {
            // Its wall gone from under it, it drops and comes to nothing
            defuse(level);
            return;
        }
        if ((KeepBalance.CHARGE_FUSE - fuse) % HISS_EVERY == 0)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SAPPER_CHARGE_FUSE, SoundSource.HOSTILE, 1.2F, 0.9F + (KeepBalance.CHARGE_FUSE - fuse) * 0.006F);
        if (fuse <= 1)
        {
            blow(level);
            return;
        }
        entityData.set(DATA_FUSE, fuse - 1);
    }

    /** Blows its hole: across the wall's face, from its foot up, into the wall and the block behind. */
    private void blow(ServerLevel level)
    {
        var face = face();
        var into = face.getOpposite();
        var across = face.getClockWise();
        for (int depth = 0; depth < KeepBalance.HOLE_DEPTH; depth++)
        {
            for (int side = -KeepBalance.HOLE_HALF; side <= KeepBalance.HOLE_HALF; side++)
            {
                for (int up = 0; up < KeepBalance.HOLE_HEIGHT; up++)
                {
                    var pos = wall.relative(into, depth).relative(across, side).above(up);
                    if (KeepBreaching.blown(level, pos, keep))
                        level.destroyBlock(pos, true, this);
                }
            }
        }
        var centre = Vec3.atCenterOf(wall).add(0, 0.5, 0);
        DamageSource source = level.damageSources().explosion(this, sapper);
        double reach = KeepBalance.CHARGE_BLAST;
        for (var struck : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(reach), entity -> entity.isAlive() && !(entity instanceof KeepEngine)))
        {
            double distance = struck.position().distanceTo(centre);
            if (distance > reach)
                continue;
            float damage = KeepBalance.CHARGE_DAMAGE * (float) (1 - distance / reach * 0.5);
            if (struck.hurtServer(level, source, damage))
            {
                var push = struck.position().subtract(centre).multiply(1, 0, 1);
                if (push.lengthSqr() > 1.0E-4)
                    struck.knockback(0.8, -push.x, -push.z, source, damage);
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y, centre.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, centre.x, centre.y, centre.z, 24, 1, 1, 1, 0.05);
        level.playSound(null, centre.x, centre.y, centre.z, VoidHeartSounds.SAPPER_CHARGE_BLAST, SoundSource.HOSTILE, 4, 0.8F + random.nextFloat() * 0.1F);
        discard();
    }

    private void defuse(ServerLevel level)
    {
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 10, 0.15, 0.15, 0.15, 0.02);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SAPPER_CHARGE_DEFUSE, SoundSource.HOSTILE, 1, 1);
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (isRemoved() || source.getEntity() instanceof KeepTroop)
            return false;
        defuse(level);
        return true;
    }

    @Override
    public boolean isPickable()
    {
        return !isRemoved();
    }

    /** The column of the keep whose sapper set it. */
    public BlockPos keep()
    {
        return keep;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < 96 * 96;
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
