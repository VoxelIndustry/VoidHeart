package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * A bunch of pus sacs budded from a vein, standing on the face the vein lay on. It swells on random ticks until ripe; ripe, it feels for anything
 * living that isn't of the void coming near, swells taut and hisses, and bursts a moment later, hurting and poisoning all such round it without
 * breaking anything. Its burst sets off other ripe clusters close by. Struck by a projectile or broken, it bursts at once. The vein it grew from shows
 * under it, its part of the network by its {@link #PIECE}, and is left behind when it bursts.
 */
public class BreachPustuleBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final IntegerProperty         STAGE  = IntegerProperty.create("stage", 0, InvasionBalance.PUSTULE_RIPE);
    public static final BooleanProperty         PRIMED = BooleanProperty.create("primed");
    public static final IntegerProperty         PIECE  = BreachFleshBlock.PIECE;

    /** How wide the blisters of each stage spread over the flesh, then how far they stand out of it, in pixels, primed ones last. */
    private static final int[][] SIZES = { { 6, 4 }, { 11, 6 }, { 14, 12 }, { 15, 15 }, { 16, 15 } };
    // By stage, then keyed by the side it stands on
    private static final List<Map<Direction, VoxelShape>> SHAPES = Arrays.stream(SIZES)
            .map(size -> Shapes.rotateAll(Block.boxZ(size[0], 0, size[1]))).toList();
    private static final int                         PUS    = 0xD8C878;

    public BreachPustuleBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(STAGE, 0).setValue(PRIMED, false).setValue(PIECE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, STAGE, PRIMED, PIECE);
    }

    public static boolean isRipe(BlockState state)
    {
        return state.is(InvasionContent.BREACH_PUSTULE) && state.getValue(STAGE) >= InvasionBalance.PUSTULE_RIPE;
    }

    /**
     * Whether something is of the void, which the pus leaves be: the mod's monsters, the breach's own creatures among them.
     */
    public static boolean ofTheVoid(Entity entity)
    {
        return entity instanceof VoidMonster || entity.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS);
    }

    private static boolean feels(Entity entity)
    {
        return entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator() && !ofTheVoid(living);
    }

    /**
     * Buds a cluster on one of a vein's faces lying on flesh, unless enough stand round it already.
     *
     * @return whether it budded
     */
    public static boolean bud(ServerLevel level, BlockPos pos, BlockState vein, RandomSource random)
    {
        var faces = MultifaceBlock.availableFaces(vein).stream()
                .filter(face -> BreachVeinBlock.growsOn(level.getBlockState(pos.relative(face))))
                .toList();
        if (faces.isEmpty() || crowded(level, pos))
            return false;
        var face = faces.get(random.nextInt(faces.size()));
        return level.setBlock(pos, BreachFleshBlock.at(InvasionContent.BREACH_PUSTULE.defaultBlockState().setValue(FACING, face.getOpposite()), pos),
                Block.UPDATE_ALL);
    }

    private static boolean crowded(ServerLevel level, BlockPos pos)
    {
        int near = 0, around = 0;
        int far = InvasionBalance.PUSTULE_SPREAD_RADIUS;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -far; dx <= far; dx++)
            for (int dy = -far; dy <= far; dy++)
                for (int dz = -far; dz <= far; dz++)
                {
                    if (!level.getBlockState(cursor.setWithOffset(pos, dx, dy, dz)).is(InvasionContent.BREACH_PUSTULE))
                        continue;
                    if (++around >= InvasionBalance.PUSTULE_SPREAD)
                        return true;
                    int bunch = InvasionBalance.PUSTULE_BUNCH_RADIUS;
                    if (Math.abs(dx) <= bunch && Math.abs(dy) <= bunch && Math.abs(dz) <= bunch && ++near >= InvasionBalance.PUSTULE_BUNCH)
                        return true;
                }
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES.get(state.getValue(PRIMED) ? SIZES.length - 1 : state.getValue(STAGE)).get(state.getValue(FACING).getOpposite());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var toward = state.getValue(FACING).getOpposite();
        var support = pos.relative(toward);
        return BreachVeinBlock.clingsTo(level, toward, support, level.getBlockState(support));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random)
    {
        if (directionToNeighbour == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return state;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return state.getValue(STAGE) < InvasionBalance.PUSTULE_RIPE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (random.nextFloat() < InvasionBalance.PUSTULE_SWELL_CHANCE)
            level.setBlock(pos, state.setValue(STAGE, state.getValue(STAGE) + 1), Block.UPDATE_ALL);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        // Ripe, it starts feeling for the living
        if (level instanceof ServerLevel server && isRipe(state) && !state.getValue(PRIMED) && !isRipe(oldState))
            server.scheduleTick(pos, this, InvasionBalance.PUSTULE_FEEL_TICKS + server.getRandom().nextInt(InvasionBalance.PUSTULE_FEEL_TICKS));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!isRipe(state))
            return;
        if (state.getValue(PRIMED))
        {
            burst(level, pos, state, true);
            return;
        }
        var middle = Vec3.atCenterOf(pos);
        boolean sensed = !level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(InvasionBalance.PUSTULE_TRIGGER),
                entity -> feels(entity) && PustuleBurst.senses(entity.position().add(0, entity.getBbHeight() * 0.5, 0).distanceToSqr(middle))).isEmpty();
        if (sensed)
            prime(level, pos, state, InvasionBalance.PUSTULE_FUSE_TICKS);
        else
            level.scheduleTick(pos, this, InvasionBalance.PUSTULE_FEEL_TICKS);
    }

    /**
     * Swells a ripe cluster taut to burst after a fuse.
     */
    public static void prime(ServerLevel level, BlockPos pos, BlockState state, int fuse)
    {
        if (!isRipe(state) || state.getValue(PRIMED))
            return;
        level.setBlock(pos, state.setValue(PRIMED, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), fuse);
        level.playSound(null, pos, SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.HOSTILE, 1, 0.5F + level.getRandom().nextFloat() * 0.2F);
        level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.HOSTILE, 1, 0.6F);
    }

    /**
     * Bursts the cluster: a ripe one hurts, poisons and throws back what lives round it and sets off its ripe neighbours, an unripe one only pops. Where it
     * stood, the vein it grew from is left if it still has something to lie on.
     *
     * @param leaveVein whether to put its vein back, or leave the spot to whatever is taking it
     */
    public static void burst(ServerLevel level, BlockPos pos, BlockState state, boolean leaveVein)
    {
        boolean ripe = isRipe(state);
        var middle = Vec3.atCenterOf(pos);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), middle.x, middle.y, middle.z, ripe ? 40 : 12, 0.3, 0.3, 0.3, 0.15);
        level.sendParticles(new DustParticleOptions(PUS, 1.6F), middle.x, middle.y, middle.z, ripe ? 30 : 6, 0.9, 0.6, 0.9, 0.05);
        level.sendParticles(ParticleTypes.ITEM_SLIME, middle.x, middle.y, middle.z, ripe ? 20 : 4, 0.6, 0.4, 0.6, 0.2);
        level.playSound(null, pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.HOSTILE, ripe ? 1.6F : 0.8F, 0.5F);
        level.playSound(null, pos, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.HOSTILE, ripe ? 1.4F : 0.6F, 0.6F);

        if (leaveVein)
        {
            var toward = state.getValue(FACING).getOpposite();
            var support = pos.relative(toward);
            var after = BreachVeinBlock.clingsTo(level, toward, support, level.getBlockState(support))
                    ? BreachFleshBlock.at(InvasionContent.BREACH_VEIN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(toward), true), pos)
                    : Blocks.AIR.defaultBlockState();
            level.setBlock(pos, after, Block.UPDATE_ALL);
        }
        if (!ripe)
            return;

        var source = level.damageSources().source(InvasionContent.PUSTULE_DAMAGE);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(InvasionBalance.PUSTULE_BURST_RADIUS), BreachPustuleBlock::feels))
        {
            var toward = living.position().add(0, living.getBbHeight() * 0.5, 0).subtract(middle);
            float damage = PustuleBurst.damageAt(toward.length());
            if (damage <= 0)
                continue;
            if (living.hurtServer(level, source, damage))
            {
                living.addEffect(new MobEffectInstance(MobEffects.POISON, InvasionBalance.PUSTULE_POISON_TICKS));
                var push = toward.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : toward.normalize();
                living.push(push.x * InvasionBalance.PUSTULE_PUSH, 0.25, push.z * InvasionBalance.PUSTULE_PUSH);
                living.needsSync = true;
            }
        }

        int chain = (int) Math.ceil(InvasionBalance.PUSTULE_CHAIN);
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -chain; dx <= chain; dx++)
            for (int dy = -chain; dy <= chain; dy++)
                for (int dz = -chain; dz <= chain; dz++)
                {
                    // Not itself, still standing when a player breaks it
                    if ((dx == 0 && dy == 0 && dz == 0) || dx * dx + dy * dy + dz * dz > InvasionBalance.PUSTULE_CHAIN * InvasionBalance.PUSTULE_CHAIN)
                        continue;
                    cursor.setWithOffset(pos, dx, dy, dz);
                    var other = level.getBlockState(cursor);
                    if (isRipe(other) && !other.getValue(PRIMED))
                        prime(level, cursor.immutable(), other, 3 + level.getRandom().nextInt(6));
                }
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile)
    {
        if (level instanceof ServerLevel server && state.is(this))
            burst(server, hit.getBlockPos(), state, true);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        // Broken, it bursts in the face of whoever broke it; the spot is theirs, so no vein is put back
        if (level instanceof ServerLevel server)
            burst(server, pos, state, false);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
