package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.BileArc;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A burning spore the Cap Mother throws from its cap, falling in an arc through whatever stands in its way. Where it lands on a floor it takes root as a
 * sprout; on a wall or ceiling it drops to the floor under it, and in the air or over a drop it gutters out.
 */
public class CapSpore extends Projectile
{
    private static final int MAX_TICKS = 100;
    /** How far down under a wall or ceiling it hit it looks for a floor to root on. */
    private static final int DROP_REACH = 3;
    /** A side struck this close under its block's top counts as the top. */
    private static final double TOP_EDGE = 0.1;

    /** What becomes of the sprout it roots as, for a spore a litany threw; never saved. */
    private @Nullable Consumer<CapSprout> rooted;

    public CapSpore(EntityType<? extends CapSpore> type, Level level)
    {
        super(type, level);
    }

    public CapSpore(Level level, LivingEntity owner, Vec3 from, Vec3 to)
    {
        this(VoidHeartEntities.CAP_SPORE, level);
        setOwner(owner);
        setPos(from);
        setDeltaMovement(BileArc.launch(from, to));
    }

    /** Hands the sprout it roots as to a litany before it stands. */
    public CapSpore whenRooted(Consumer<CapSprout> rooted)
    {
        this.rooted = rooted;
        return this;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
        {
            if (tickCount > MAX_TICKS)
            {
                discard();
                return;
            }
            var hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() == HitResult.Type.BLOCK)
            {
                hitTargetOrDeflectSelf(hit);
                if (isRemoved())
                    return;
            }
        }
        var motion = getDeltaMovement();
        setPos(position().add(motion));
        setDeltaMovement(BileArc.step(motion));
        if (level().isClientSide())
        {
            level().addParticle(ParticleTypes.SMALL_FLAME, getX(), getY(), getZ(), 0, 0, 0);
            if (random.nextInt(2) == 0)
                level().addParticle(ParticleTypes.CRIMSON_SPORE, getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity)
    {
        return false;
    }

    @Override
    protected void onHitBlock(BlockHitResult result)
    {
        super.onHitBlock(result);
        if (!(level() instanceof ServerLevel level))
            return;
        // Falling onto a floor it may graze the block's side at its top edge: that lands on top too, never a hair into it
        int top = result.getBlockPos().getY() + 1;
        boolean onTop = result.getDirection() == Direction.UP || result.getLocation().y >= top - TOP_EDGE;
        var at = onTop ? new Vec3(result.getLocation().x, top, result.getLocation().z) : floorUnder(level, result);
        if (at != null)
            root(level, at);
        else
            level.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.01);
        discard();
    }

    private @Nullable Vec3 floorUnder(ServerLevel level, BlockHitResult result)
    {
        // Off the face it struck, then down to a floor
        var start = BlockPos.containing(result.getLocation().add(Vec3.atLowerCornerOf(result.getDirection().getUnitVec3i()).scale(0.3)));
        for (int down = 0; down <= DROP_REACH; down++)
        {
            var pos = start.below(down);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty())
                return null;
            var below = pos.below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))
                return new Vec3(result.getLocation().x, pos.getY(), result.getLocation().z);
        }
        return null;
    }

    private void root(ServerLevel level, Vec3 at)
    {
        var sprout = VoidHeartEntities.CAP_SPROUT.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (sprout == null)
            return;
        sprout.snapTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
        if (!level.noCollision(sprout))
            return;
        if (getOwner() instanceof LivingEntity mother)
            sprout.sowedBy(mother);
        if (rooted != null)
            rooted.accept(sprout);
        level.addFreshEntity(sprout);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, at.x, at.y + 0.1, at.z, 6, 0.15, 0.05, 0.15, 0.01);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.CAP_SPORE_ROOT, SoundSource.HOSTILE, 0.8F, 0.9F + random.nextFloat() * 0.2F);
    }
}
