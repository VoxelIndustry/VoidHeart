package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.function.BiConsumer;

/**
 * The cell cases and racks of the Underway's magazines, which a blast, fire or a bullet cooks off. A cooking case glows red and whines, rising, through the stages of its tell, then goes up, hurting
 * whatever stands in its reach and cooking the cases around it, so a chain runs along the racks. Breaking a cooking case defuses it, and water quenches it.
 * <p>
 * Only a fort arms its cases. One set down by a player, or standing in the atelier, never cooks, and drops itself when broken where an armed one drops nothing.
 */
public class UnderwayCellBlock extends UnderwayPropBlock
{
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");
    /** How far along its tell it is: 0 cold, then each stage hotter until it goes up. */
    public static final IntegerProperty COOK = IntegerProperty.create("cook", 0, UnderwayBalance.COOK_STAGES);

    public UnderwayCellBlock(Properties properties, UnderwayProp prop)
    {
        super(properties, prop);
        registerDefaultState(defaultBlockState().setValue(ARMED, false).setValue(COOK, 0));
    }

    /** @return whether a prop is one of the cell cases or racks that cook off */
    public static boolean isCell(UnderwayProp prop)
    {
        return prop == UnderwayProp.CELL_CASES || prop == UnderwayProp.CELL_RACK;
    }

    /**
     * Sets a case cooking, if it is armed, cold and dry.
     *
     * @param stage the stage of its tell it starts at, 1 for the whole of it
     * @return whether it started to cook
     */
    public static boolean cook(ServerLevel level, BlockPos pos, int stage)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof UnderwayCellBlock block) || !state.getValue(ARMED) || state.getValue(COOK) > 0 || isDrowned(level, pos))
            return false;
        level.setBlock(pos, state.setValue(COOK, stage), Block.UPDATE_ALL);
        level.scheduleTick(pos, block, UnderwayBalance.COOK_STAGE_TICKS);
        level.playSound(null, pos, VoidHeartSounds.UNDERWAY_CELL_WHINE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    /** @return whether water stands against a case, which keeps it from cooking */
    public static boolean isDrowned(LevelReader level, BlockPos pos)
    {
        if (level.getFluidState(pos.above()).is(FluidTags.WATER))
            return true;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER))
                return true;
        }
        return false;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        int stage = state.getValue(COOK);
        if (stage == 0)
        {
            // Told of fire beside it
            if (isAlight(level, pos))
                cook(level, pos, 1);
            return;
        }
        if (isDrowned(level, pos))
        {
            level.setBlock(pos, state.setValue(COOK, 0), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 1.2F);
            return;
        }
        if (stage < UnderwayBalance.COOK_STAGES)
        {
            level.setBlock(pos, state.setValue(COOK, stage + 1), Block.UPDATE_ALL);
            level.scheduleTick(pos, this, UnderwayBalance.COOK_STAGE_TICKS);
            return;
        }
        burst(level, pos);
    }

    /** It goes up: it is gone, whatever stands in its reach with nothing solid between is hurt and set burning, and the blast cooks the cases around it. */
    private static void burst(ServerLevel level, BlockPos pos)
    {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        var middle = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.EXPLOSION, middle.x, middle.y, middle.z, 2, 0.3, 0.2, 0.3, 0);
        level.sendParticles(ParticleTypes.FLAME, middle.x, middle.y, middle.z, 24, 0.5, 0.4, 0.5, 0.08);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, middle.x, middle.y, middle.z, 10, 0.4, 0.3, 0.4, 0.03);
        level.playSound(null, pos, VoidHeartSounds.UNDERWAY_CELL_BURST, SoundSource.BLOCKS, 2.0F, 1.0F);

        double reach = UnderwayBalance.COOK_REACH;
        var source = level.damageSources().source(UnderwayBlasts.COOK_OFF);
        for (var body : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(reach), UnderwayBlasts::canBeHurt))
        {
            var centre = body.getBoundingBox().getCenter();
            double away = centre.distanceTo(middle);
            if (away > reach || !isClear(level, middle, centre))
                continue;
            float damage = CookOff.damage(away);
            if (body.hurtServer(level, source, damage))
            {
                body.igniteForSeconds(UnderwayBalance.COOK_FIRE_SECONDS);
                body.knockback(0.6, middle.x - body.getX(), middle.z - body.getZ(), source, damage);
            }
        }
        UnderwayBlasts.cookOff(level, middle);
    }

    private static boolean isClear(ServerLevel level, Vec3 from, Vec3 to)
    {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    private static boolean isAlight(LevelReader level, BlockPos pos)
    {
        for (var side : Direction.values())
        {
            var beside = level.getBlockState(pos.relative(side));
            if (beside.is(BlockTags.FIRE) || beside.getFluidState().is(FluidTags.LAVA))
                return true;
        }
        return false;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbour,
            RandomSource random)
    {
        // Fire or lava set beside a cold armed case has its say on the next tick. Water poured on a cooking one quenches it at its next stage, before it can go up
        if (state.getValue(ARMED) && state.getValue(COOK) == 0 && (neighbour.is(BlockTags.FIRE) || neighbour.getFluidState().is(FluidTags.LAVA)))
            ticks.scheduleTick(pos, this, 1);
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile)
    {
        if (level instanceof ServerLevel server && projectile.mayInteract(server, hit.getBlockPos()))
            cook(server, hit.getBlockPos(), 1);
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops)
    {
        // An armed case cooks rather than being blown apart
        if (state.getValue(ARMED))
            cook(level, pos, 1);
        else
            super.onExplosionHit(state, level, pos, explosion, drops);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!stack.is(Items.FLINT_AND_STEEL) && !stack.is(Items.FIRE_CHARGE) || !state.getValue(ARMED) || state.getValue(COOK) > 0)
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (level instanceof ServerLevel server && cook(server, pos, 1))
        {
            if (stack.is(Items.FLINT_AND_STEEL))
                stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
            else
                stack.consume(1, player);
            player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide() && state.getValue(COOK) > 0)
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.8F);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        super.animateTick(state, level, pos, random);
        int stage = state.getValue(COOK);
        if (stage == 0)
            return;
        // Heat shimmers off it, then sparks, then flame licks out as it nears going up
        for (int puff = 0; puff < stage; puff++)
        {
            double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
            double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
            double y = pos.getY() + 0.4 + random.nextDouble() * 0.3;
            level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0.03, 0);
            if (stage >= 2)
                level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.01, 0);
            if (stage >= 3 && random.nextInt(2) == 0)
                level.addParticle(ParticleTypes.LAVA, x, y, z, 0, 0, 0);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(ARMED, COOK);
    }
}
