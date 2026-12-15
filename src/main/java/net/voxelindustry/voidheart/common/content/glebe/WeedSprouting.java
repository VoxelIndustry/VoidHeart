package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissures;
import net.voxelindustry.voidheart.common.ley.LeyLattice;

import java.util.ArrayList;

/**
 * Sprouts void-touched weeds now and then round the ley nodes, Old Anchors among them, and void fissures near players in the overworld, a few at each,
 * so wild stock is always to be found without ever carpeting the land.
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
        }
        sites.stream().distinct().forEach(site -> sprout(level, site));
    }

    /** Sprouts one weed round the site if it has fewer than its most. */
    public static boolean sprout(ServerLevel level, BlockPos site)
    {
        var random = level.getRandom();
        int standing = 0;
        var probe = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++)
        {
            for (int dz = -RADIUS; dz <= RADIUS; dz++)
            {
                int x = site.getX() + dx;
                int z = site.getZ() + dz;
                if (!level.isLoaded(probe.set(x, level.getMinY(), z)))
                    continue;
                // The same heightmap a weed is set by, so weeds under leaves are counted too
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (level.getBlockState(probe.set(x, y - 1, z)).is(GlebeContent.VOID_WEED) || level.getBlockState(probe.set(x, y, z)).is(GlebeContent.VOID_WEED))
                    standing++;
            }
        }
        if (standing >= MOST_PER_SITE)
            return false;

        int x = site.getX() + random.nextIntBetweenInclusive(-RADIUS, RADIUS);
        int z = site.getZ() + random.nextIntBetweenInclusive(-RADIUS, RADIUS);
        var pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        if (!level.shouldTickBlocksAt(pos))
            return false;
        var here = level.getBlockState(pos);
        var weed = GlebeContent.VOID_WEED.defaultBlockState();
        if (!(here.isAir() || here.canBeReplaced() && here.getFluidState().isEmpty() && !here.is(GlebeContent.VOID_WEED)) || !weed.canSurvive(level, pos))
            return false;
        level.setBlock(pos, weed, net.minecraft.world.level.block.Block.UPDATE_ALL);
        return true;
    }
}
