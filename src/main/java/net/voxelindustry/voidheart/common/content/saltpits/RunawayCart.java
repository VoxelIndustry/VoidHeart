package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A loaded ore cart let go down its line. It runs once along the rails, gathering speed by {@link CartRun}, throws aside whatever stands in its way, and
 * crashes where its line ends or something solid stands across it, leaving its wreck and its spilled ore.
 */
public class RunawayCart extends Entity
{
    public static final float DAMAGE = 10;
    public static final double KNOCK_SIDE = 0.9;
    public static final double KNOCK_UP = 0.35;
    private static final double SUBSTEP = 0.25;
    private static final double REACH = 0.15;
    private static final int MIN_ORE = 2;
    private static final int MAX_ORE = 4;
    private static final int ORE_RANGE = 2;
    private static final int DEBRIS = 30;

    private static final EntityDataAccessor<BlockState> DATA_STATE = SynchedEntityData.defineId(RunawayCart.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(RunawayCart.class, EntityDataSerializers.FLOAT);
    /** 0 on the flat, 1 running down a slope, -1 up one. */
    private static final EntityDataAccessor<Integer> DATA_SLOPE = SynchedEntityData.defineId(RunawayCart.class, EntityDataSerializers.INT);

    /** Set by the client, to start the rumble that follows a cart. */
    public static @Nullable Consumer<RunawayCart> clientStart;

    private final Set<UUID> struck = new HashSet<>();
    /** Where it snapped a trip: still flat line after the wire is gone. */
    private final Set<BlockPos> snapped = new HashSet<>();
    private boolean started;
    private double speed = CartRun.START_SPEED;

    public RunawayCart(EntityType<? extends RunawayCart> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    static RunawayCart launch(ServerLevel level, BlockPos pos, Direction facing, BlockState state)
    {
        var cart = new RunawayCart(SaltPitsContent.RUNAWAY_CART, level);
        cart.entityData.set(DATA_STATE, state);
        cart.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        cart.setYRot(facing.toYRot());
        level.addFreshEntity(cart);
        return cart;
    }

    public BlockState state()
    {
        return entityData.get(DATA_STATE);
    }

    public Direction facing()
    {
        return state().hasProperty(HorizontalDirectionalBlock.FACING) ? state().getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    public float speed()
    {
        return entityData.get(DATA_SPEED);
    }

    public int slope()
    {
        return entityData.get(DATA_SLOPE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_STATE, SaltPitsContent.ORE_CART.defaultBlockState());
        builder.define(DATA_SPEED, 0F);
        builder.define(DATA_SLOPE, 0);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel server))
        {
            if (!started)
            {
                started = true;
                if (clientStart != null)
                    clientStart.accept(this);
            }
            if (speed() > CartRun.START_SPEED * 2)
                SaltPitsEffects.cartSparks(level(), position(), Vec3.atLowerCornerOf(facing().getUnitVec3i()).scale(speed()), speed());
            return;
        }

        speed = CartRun.nextSpeed(speed, slope() > 0);
        entityData.set(DATA_SPEED, (float) speed);
        var facing = facing();
        double left = speed;
        while (left > 0)
        {
            double step = Math.min(SUBSTEP, left);
            left -= step;
            if (!advance(server, facing, step) || tickCount > CartRun.MAX_TICKS)
            {
                crash(server);
                return;
            }
            strike(server, facing);
        }
    }

    /**
     * Moves the cart along its line, following a slope up or down a block. False where the line ends or something solid stands across it.
     */
    private boolean advance(ServerLevel level, Direction facing, double step)
    {
        double x = getX() + facing.getStepX() * step;
        double z = getZ() + facing.getStepZ() * step;
        int cellY = (int) Math.floor(getY() + 1e-3);
        // The cart's nose, to stop before running into a wall rather than half into it
        var nose = BlockPos.containing(x + facing.getStepX() * 0.5, cellY, z + facing.getStepZ() * 0.5);
        var cell = BlockPos.containing(x, cellY, z);

        Rail rail = rail(level, cell);
        if (rail == null)
        {
            // Off the high end of a slope onto the flat above, or off the low end onto the flat below
            var below = rail(level, cell.below());
            var above = rail(level, cell.above());
            if (below != null)
            {
                cell = cell.below();
                rail = below;
            }
            else if (above != null)
            {
                cell = cell.above();
                rail = above;
            }
            else
                return false;
        }
        if (blocks(level, nose) && !nose.equals(cell) && !BaseRailBlock.isRail(level.getBlockState(nose)))
            return false;

        double y = cell.getY();
        int slope = 0;
        if (rail.rising != null)
        {
            y += CartRun.slopeHeight(x, z, cell.getX(), cell.getZ(), rail.rising);
            slope = rail.rising == facing ? -1 : rail.rising == facing.getOpposite() ? 1 : 0;
        }
        entityData.set(DATA_SLOPE, slope);
        setPos(x, y, z);
        return true;
    }

    private static boolean blocks(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty() && state.getCollisionShape(level, pos).max(Direction.Axis.Y) > 0.2;
    }

    private record Rail(@Nullable Direction rising)
    {
    }

    private @Nullable Rail rail(ServerLevel level, BlockPos pos)
    {
        if (snapped.contains(pos))
            return new Rail(null);
        var state = level.getBlockState(pos);
        // The trip strung across the line runs over a stretch of flat track, and the cart snaps it
        if (state.is(Blocks.TRIPWIRE))
        {
            snapped.add(pos.immutable());
            level.destroyBlock(pos, false);
            return new Rail(null);
        }
        if (!(state.getBlock() instanceof BaseRailBlock railBlock))
            return null;
        var shape = state.getValue(railBlock.getShapeProperty());
        return new Rail(switch (shape)
        {
            case ASCENDING_EAST -> Direction.EAST;
            case ASCENDING_WEST -> Direction.WEST;
            case ASCENDING_NORTH -> Direction.NORTH;
            case ASCENDING_SOUTH -> Direction.SOUTH;
            default -> null;
        });
    }

    private void strike(ServerLevel level, Direction facing)
    {
        var box = getBoundingBox().inflate(REACH, 0, REACH);
        DamageSource source = null;
        for (var victim : level.getEntitiesOfClass(LivingEntity.class, box, entity -> entity.isAlive() && !entity.isSpectator()))
        {
            if (!struck.add(victim.getUUID()))
                continue;
            if (source == null)
                source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SaltPitsContent.CART_DAMAGE), position());
            victim.hurtServer(level, source, DAMAGE);
            // Thrown to whichever side of the line it stood on
            var side = facing.getClockWise();
            double offset = (victim.getX() - getX()) * side.getStepX() + (victim.getZ() - getZ()) * side.getStepZ();
            if (offset < 0)
                side = side.getOpposite();
            victim.setDeltaMovement(side.getStepX() * KNOCK_SIDE + facing.getStepX() * speed * 0.5, KNOCK_UP, side.getStepZ() * KNOCK_SIDE + facing.getStepZ() * speed * 0.5);
            victim.needsSync = true;
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), VoidHeartSounds.CART_HIT, SoundSource.HOSTILE, 1.2F, 0.9F);
        }
    }

    private void crash(ServerLevel level)
    {
        var cell = BlockPos.containing(getX(), getY() + 0.2, getZ());
        var facing = facing();
        if (canTake(level, cell))
            level.setBlock(cell, SaltPitsContent.CART_WRECK.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), Block.UPDATE_ALL);
        spill(level, cell, facing);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), getX(), getY() + 0.5, getZ(), DEBRIS, 0.5, 0.3, 0.5,
                0.15);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RAW_COPPER_BLOCK.defaultBlockState()), getX(), getY() + 0.5, getZ(), DEBRIS / 2, 0.5, 0.3,
                0.5, 0.15);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.CART_CRASH, SoundSource.BLOCKS, 2, 0.8F + random.nextFloat() * 0.2F);
        discard();
    }

    /** Ore heaps tip out ahead and beside the wreck, onto floor that can hold them. */
    private void spill(ServerLevel level, BlockPos wreck, Direction facing)
    {
        int count = MIN_ORE + random.nextInt(MAX_ORE - MIN_ORE + 1);
        for (int tries = 0; tries < 24 && count > 0; tries++)
        {
            int along = random.nextInt(ORE_RANGE + 1);
            int aside = random.nextInt(ORE_RANGE * 2 + 1) - ORE_RANGE;
            var side = facing.getClockWise();
            var spot = wreck.relative(facing, along - 1).relative(side, aside);
            for (int dy = 1; dy >= -1; dy--)
            {
                var at = spot.above(dy);
                if (at.equals(wreck) || !canTake(level, at) || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP))
                    continue;
                level.setBlock(at, SaltPitsContent.SPILLED_ORE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                        Direction.Plane.HORIZONTAL.getRandomDirection(random)), Block.UPDATE_ALL);
                count--;
                break;
            }
        }
    }

    private static boolean canTake(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.isAir() || BaseRailBlock.isRail(state) || state.canBeReplaced();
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

    /** Never saved: its type is registered without saving, so a run cut short by an unload or a quit is simply gone. */
    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
