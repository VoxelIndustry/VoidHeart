package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A chandelier off its chain. It hangs where it was for a second, swaying wider and tinkling, then falls and shatters, crushing whatever stands within
 * {@link #CRUSH_RADIUS} of where it lands, and leaves its wreck on the floor. It falls once, so a hall it fell in stays safe.
 * <p>
 * Its position is the bottom of its drawing, a block under the hub it hung from.
 */
public class FallingChandelier extends Entity
{
    public static final int HOLD_TICKS = 20;
    public static final float DAMAGE = 10;
    public static final double CRUSH_RADIUS = 2;

    private static final double GRAVITY = 0.07;
    private static final double DRAG = 0.98;
    private static final double MAX_FALL_SPEED = 1.8;
    private static final int MAX_FALL_TICKS = 100;
    private static final int GOLD_SHARDS = 30;
    private static final int GLASS_SHARDS = 50;
    private static final double SHARD_SPREAD = 0.9;
    private static final double SHARD_SPEED = 0.18;

    private final Set<UUID> struck = new HashSet<>();

    public FallingChandelier(EntityType<? extends FallingChandelier> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    static FallingChandelier hang(ServerLevel level, BlockPos hub)
    {
        var chandelier = new FallingChandelier(TheatreContent.FALLING_CHANDELIER, level);
        chandelier.setPos(hub.getX() + 0.5, hub.getY() - 1, hub.getZ() + 0.5);
        level.addFreshEntity(chandelier);
        return chandelier;
    }

    public boolean isHanging()
    {
        return tickCount < HOLD_TICKS;
    }

    /** What it is drawn as: the block it was, standing a block over its position. */
    public BlockState drawn()
    {
        return TheatreContent.CHANDELIER.defaultBlockState();
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder)
    {
    }

    @Override
    public void tick()
    {
        super.tick();
        if (isHanging())
        {
            setDeltaMovement(Vec3.ZERO);
            if (level() instanceof ServerLevel server && tickCount % 6 == 0)
                server.playSound(null, getX(), getY() + 1, getZ(), TheatreSounds.CHANDELIER_TINKLE, SoundSource.BLOCKS, 0.8F, 1 + tickCount / 40F);
            return;
        }

        if (tickCount == HOLD_TICKS && level() instanceof ServerLevel server)
            server.playSound(null, getX(), getY() + 1, getZ(), TheatreSounds.CHANDELIER_FALL, SoundSource.BLOCKS, 1, 1);

        var motion = getDeltaMovement();
        setDeltaMovement(0, Math.max(-MAX_FALL_SPEED, (motion.y - GRAVITY) * DRAG), 0);
        move(MoverType.SELF, getDeltaMovement());

        if (level() instanceof ServerLevel server)
        {
            strike(server, getBoundingBox());
            if (onGround() || verticalCollisionBelow || tickCount > HOLD_TICKS + MAX_FALL_TICKS)
                shatter(server);
        }
    }

    private void strike(ServerLevel level, AABB area)
    {
        DamageSource source = level.damageSources().fallingBlock(this);
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, area, entity -> entity.isAlive() && !struck.contains(entity.getUUID())))
        {
            struck.add(entity.getUUID());
            entity.hurtServer(level, source, DAMAGE);
        }
    }

    private void shatter(ServerLevel level)
    {
        strike(level, new AABB(getX() - CRUSH_RADIUS, getY() - 0.5, getZ() - CRUSH_RADIUS, getX() + CRUSH_RADIUS, getY() + 2, getZ() + CRUSH_RADIUS));
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, net.voxelindustry.voidheart.common.setup.VoidHeartItems.RAVENOUS_GOLD_NUGGET), getX(), getY() + 0.4, getZ(), GOLD_SHARDS, SHARD_SPREAD, 0.2,
                SHARD_SPREAD, SHARD_SPEED);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), getX(), getY() + 0.4, getZ(), GLASS_SHARDS, SHARD_SPREAD, 0.3,
                SHARD_SPREAD, SHARD_SPEED);
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 12, SHARD_SPREAD, 0.1, SHARD_SPREAD, 0.02);
        level.playSound(null, getX(), getY(), getZ(), TheatreSounds.CHANDELIER_SHATTER, SoundSource.BLOCKS, 1.4F, 1);

        var floor = BlockPos.containing(getX(), getY() + 0.5, getZ());
        if (level.getBlockState(floor).canBeReplaced() && level.getFluidState(floor).isEmpty()
            && !level.getBlockState(floor.below()).getCollisionShape(level, floor.below()).isEmpty())
            level.setBlock(floor, TheatreContent.prop(TheatreProp.CHANDELIER_WRECK).defaultBlockState()
                    .setValue(TheatrePropBlock.FACING, net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(random)), Block.UPDATE_ALL);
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
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
