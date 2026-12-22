package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The thickets root heads have thrown up and that still stand: each lays its head's strike once on every foe that touches it, or, from a Nourishing
 * strain, mends once every wounded ally who passes through. Not saved: the blocks of one left by a restart stand out their time touching nobody.
 */
final class GlebeThickets
{
    /** How near a thicket's sides count as touching it. */
    private static final double TOUCH = 0.15;
    /** How near a thicket of the same planter a foe is held by it, so no other head spends itself on them. */
    private static final double HELD  = 1;

    private record Standing(@Nullable UUID owner, Allele feed, HeadStrike strike, BlockPos head, @Nullable GlebePot pot, List<BlockPos> cells, long until, Set<UUID> touched)
    {
        AABB bounds()
        {
            var bounds = new AABB(cells.getFirst());
            for (var cell : cells)
                bounds = bounds.minmax(new AABB(cell));
            return bounds;
        }
    }

    private static final Map<ServerLevel, List<Standing>> STANDING = new WeakHashMap<>();

    private GlebeThickets()
    {
    }

    /** Throws a thicket up over a head, square to the way the foe comes; false when one can't rise there or wouldn't stand in the foe's way. */
    static boolean raise(ServerLevel level, @Nullable UUID owner, Allele feed, HeadStrike strike, BlockPos head, @Nullable GlebePot pot, BlockPos surface,
                         LivingEntity foe)
    {
        var box = foe.getBoundingBox();
        if (holds(level, owner, box))
            return false;
        var middle = box.getCenter();
        var row = GlebeThicket.row(surface.getX(), surface.getZ(), middle.x, middle.z, foe.getBbWidth() / 2, strike.great());
        var side = side(level, owner);
        var cells = new ArrayList<BlockPos>();
        // Each block's columns out from the middle and blocks up from its column's foot, by which it grows
        var risings = new ArrayList<int[]>();
        for (var column : row)
        {
            var rising = column(level, side, new BlockPos(column.x(), surface.getY(), column.z()), GlebeThicket.height(strike.great()));
            // The middle comes first, and a thicket without it isn't one
            if (rising.isEmpty() && cells.isEmpty())
                return false;
            for (int up = 0; up < rising.size(); up++)
                risings.add(new int[] { Math.max(Math.abs(column.x() - surface.getX()), Math.abs(column.z() - surface.getZ())), up });
            cells.addAll(rising);
        }
        if (cells.isEmpty())
            return false;

        var thicket = GlebeContent.GLEBE_THICKET.defaultBlockState();
        boolean alongX = row.size() > 1 && row.get(1).x() != row.getFirst().x();
        for (int i = 0; i < cells.size(); i++)
        {
            var cell = cells.get(i);
            // Grass or a flower gives way, dropping what it would when broken
            if (!level.getBlockState(cell).isAir())
                level.destroyBlock(cell, true);
            level.setBlock(cell, thicket, Block.UPDATE_ALL);
            if (level.getBlockEntity(cell) instanceof GlebeThicketTile tile)
                tile.raise(side, strike.temper(), feed, alongX, risings.get(i)[0], risings.get(i)[1], level.getGameTime() + GlebeBalance.THICKET_TICKS);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), surface.getX() + 0.5, surface.getY() + 0.1,
                surface.getZ() + 0.5, 16, 0.8, 0.1, 0.8, 0.1);
        level.playSound(null, surface, SoundEvents.MANGROVE_ROOTS_PLACE, SoundSource.BLOCKS, strike.great() ? 1.4F : 1, 0.6F);
        STANDING.computeIfAbsent(level, any -> new ArrayList<>())
                .add(new Standing(owner, feed, strike, head, pot, List.copyOf(cells), level.getGameTime() + GlebeBalance.THICKET_TICKS, new HashSet<>()));
        return true;
    }

    /** The planter's side as it stands: themselves and their covenant. */
    private static Set<UUID> side(ServerLevel level, @Nullable UUID owner)
    {
        if (owner == null)
            return Set.of();
        var side = new HashSet<>(Covenants.matesOf(level.getServer(), owner));
        side.add(owner);
        return side;
    }

    /** The blocks one column rises in, on the ground at that height or a step off it, as many as have room; none where a creature it stops stands. */
    private static List<BlockPos> column(ServerLevel level, Set<UUID> side, BlockPos at, int height)
    {
        for (int step : new int[] { 0, 1, -1 })
        {
            var foot = at.above(step);
            if (!roomFor(level, side, foot) || !level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP))
                continue;
            var rising = new ArrayList<BlockPos>();
            for (int up = 0; up < height && roomFor(level, side, foot.above(up)); up++)
                rising.add(foot.above(up));
            return rising;
        }
        return List.of();
    }

    private static boolean roomFor(ServerLevel level, Set<UUID> side, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return (state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty())
               && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos),
                       living -> living.isAlive() && !living.isSpectator() && !GlebeThicketTile.passes(side, living)).isEmpty();
    }

    /** Whether a thicket of the same planter already stands before a foe. */
    private static boolean holds(ServerLevel level, @Nullable UUID owner, AABB foe)
    {
        for (var standing : STANDING.getOrDefault(level, List.of()))
        {
            if (!Objects.equals(owner, standing.owner))
                continue;
            for (var cell : standing.cells)
            {
                if (level.getBlockState(cell).is(GlebeContent.GLEBE_THICKET) && new AABB(cell).inflate(HELD).intersects(foe))
                    return true;
            }
        }
        return false;
    }

    /** Lays every standing thicket's strike on what touches it, and forgets those whose time is up. */
    static void tick(ServerLevel level)
    {
        var all = STANDING.get(level);
        if (all == null)
            return;
        long now = level.getGameTime();
        all.removeIf(standing -> now >= standing.until || now < standing.until - GlebeBalance.THICKET_TICKS);
        if (all.isEmpty())
        {
            STANDING.remove(level);
            return;
        }
        for (var standing : all)
            touch(level, standing);
    }

    private static void touch(ServerLevel level, Standing standing)
    {
        boolean mends = standing.strike.mends();
        var near = level.getEntitiesOfClass(LivingEntity.class, standing.bounds().inflate(TOUCH), living -> living.isAlive() && !living.isInvulnerable()
                && !standing.touched.contains(living.getUUID())
                && (mends ? GlebeStrikes.wounded(level, standing.owner, living) : GlebeStrikes.foe(level, standing.owner, living)));
        for (var living : near)
        {
            var cell = touched(level, standing, living);
            if (cell == null || !GlebeStrikes.worth(level, standing.strike, living))
                continue;
            standing.touched.add(living.getUUID());
            var from = Vec3.atCenterOf(cell);
            GlebeStrikes.show(level, standing.strike, standing.head, standing.pot, standing.feed, living, 0);
            level.playSound(null, living.getX(), living.getY(), living.getZ(), standing.strike.mends() ? SoundEvents.AZALEA_LEAVES_HIT : SoundEvents.SWEET_BERRY_BUSH_BREAK,
                    SoundSource.BLOCKS, 0.8F, 1.1F);
            if (GlebeStrikes.land(level, standing.strike, from, living))
                GlebeStrikes.feast(level, standing.head, standing.pot);
            GlebeStrikes.answer(standing.strike, standing.head, standing.pot, living);
        }
    }

    /** The standing block of the thicket nearest a creature that touches one, or null. */
    private static @Nullable BlockPos touched(ServerLevel level, Standing standing, LivingEntity living)
    {
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (var cell : standing.cells)
        {
            if (!new AABB(cell).inflate(TOUCH).intersects(living.getBoundingBox()) || !level.getBlockState(cell).is(GlebeContent.GLEBE_THICKET))
                continue;
            double distance = Vec3.atCenterOf(cell).distanceToSqr(living.position());
            if (distance < best)
            {
                best = distance;
                nearest = cell;
            }
        }
        return nearest;
    }
}
