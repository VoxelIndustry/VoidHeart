package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissures;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.ley.LeyLattice;

import java.util.ArrayList;
import java.util.function.Predicate;

/**
 * Sprouts void-touched weeds now and then round the ley nodes, Old Anchors among them, and void fissures near players in the overworld, a few at each,
 * so wild stock is always to be found without ever carpeting the land. A pylon's field with void energy to give raises charged ones, scarcer and only from
 * natural soil, so they come up beside a base and never through its floors.
 */
public final class WeedSprouting
{
    /** How often weeds may sprout, in ticks. */
    static final int INTERVAL     = 1200;
    /** How far round a player sites are looked for. */
    static final int SITE_REACH   = 64;
    /** How far round a site weeds grow. */
    static final int RADIUS       = 8;
    /** The most weeds standing round one site. */
    static final int MOST_PER_SITE = 3;
    /** How far from a pylon no other charged weed may stand for its field to raise one. */
    static final int CHARGED_SPACING = 16;
    /** How many spots of a field are tried for a charged weed. */
    private static final int CHARGED_TRIES = 8;

    private WeedSprouting()
    {
    }

    static void tick(ServerLevel level)
    {
        if (level.dimension() != Level.OVERWORLD || level.getGameTime() % INTERVAL != 0)
            return;
        var sites = new ArrayList<BlockPos>();
        var lattice = LeyLattice.get(level);
        for (var player : level.players())
        {
            if (player.isSpectator())
                continue;
            lattice.ifPresent(found -> found.nodesNear(player.getBlockX(), player.getBlockZ(), SITE_REACH)
                    .forEach(node -> sites.add(new BlockPos(node.x(), 0, node.z()))));
            for (var fissure : VoidFissures.loaded(level))
            {
                if (fissure.getBlockPos().closerThan(player.blockPosition(), SITE_REACH))
                    sites.add(fissure.getBlockPos());
            }
            sproutCharged(level, player.blockPosition());
        }
        sites.stream().distinct().forEach(site -> sprout(level, site));
    }

    /** Sprouts one weed round the site if it has fewer than its most. */
    public static boolean sprout(ServerLevel level, BlockPos site)
    {
        if (standing(level, site, RADIUS, false) >= MOST_PER_SITE)
            return false;
        var random = level.getRandom();
        return place(level, site.getX() + random.nextIntBetweenInclusive(-RADIUS, RADIUS), site.getZ() + random.nextIntBetweenInclusive(-RADIUS, RADIUS),
                GlebeContent.VOID_WEED.defaultBlockState(), pos -> true);
    }

    /**
     * Sprouts one charged weed in the field of a pylon near the position, one of those near picked at random so that a large grid raises no more than a
     * small one. Returns false when the pylon picked gives nothing, has a charged weed near it already or no bare soil in its field.
     */
    public static boolean sproutCharged(ServerLevel level, BlockPos near)
    {
        var grid = VoidGrid.get(level);
        if (grid == null)
            return false;
        var fields = grid.layout().pylons().stream().filter(pylon -> pylon.radius() > 0 && pylon.pos().closerThan(near, SITE_REACH)).toList();
        if (fields.isEmpty())
            return false;
        var random = level.getRandom();
        var pylon = fields.get(random.nextInt(fields.size()));
        if (standing(level, pylon.pos(), CHARGED_SPACING, true) > 0)
            return false;
        for (int attempt = 0; attempt < CHARGED_TRIES; attempt++)
        {
            int x = pylon.bundle().getX() + random.nextIntBetweenInclusive(-pylon.radius(), pylon.radius());
            int z = pylon.bundle().getZ() + random.nextIntBetweenInclusive(-pylon.radius(), pylon.radius());
            if (place(level, x, z, GlebeContent.VOID_WEED.defaultBlockState().setValue(VoidWeedBlock.CHARGED, true), pos -> pylon.covers(pos)
                    && level.getBlockState(pos.below()).is(BlockTags.SUBSTRATE_OVERWORLD) && VoidEnergy.availableStanding(level, pos) > 0))
                return true;
        }
        return false;
    }

    /** How many weeds stand within so many blocks of the site each way, charged ones or the others. */
    private static int standing(ServerLevel level, BlockPos site, int radius, boolean charged)
    {
        int standing = 0;
        var probe = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dz = -radius; dz <= radius; dz++)
            {
                int x = site.getX() + dx;
                int z = site.getZ() + dz;
                if (!level.isLoaded(probe.set(x, level.getMinY(), z)))
                    continue;
                // The same heightmap a weed is set by, so weeds under leaves are counted too
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (isWeed(level.getBlockState(probe.set(x, y - 1, z)), charged) || isWeed(level.getBlockState(probe.set(x, y, z)), charged))
                    standing++;
            }
        }
        return standing;
    }

    private static boolean isWeed(BlockState state, boolean charged)
    {
        return state.is(GlebeContent.VOID_WEED) && state.getValue(VoidWeedBlock.CHARGED) == charged;
    }

    /** Sets the weed on the open ground of a column where it can stand and the spot suits it. */
    private static boolean place(ServerLevel level, int x, int z, BlockState weed, Predicate<BlockPos> suits)
    {
        if (!level.isLoaded(new BlockPos(x, level.getMinY(), z)))
            return false;
        var pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        if (!level.shouldTickBlocksAt(pos))
            return false;
        var here = level.getBlockState(pos);
        if (!(here.isAir() || here.canBeReplaced() && here.getFluidState().isEmpty() && !here.is(GlebeContent.VOID_WEED)) || !weed.canSurvive(level, pos) || !suits.test(pos))
            return false;
        level.setBlock(pos, weed, net.minecraft.world.level.block.Block.UPDATE_ALL);
        return true;
    }
}
