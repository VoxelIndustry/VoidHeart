package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.palatine.wreck.KernacianCasketBlock;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckBlock;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckBodyBlock;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent;

import java.util.function.LongPredicate;
import java.util.function.BiConsumer;

/** What stands in a machines' site over the plan's stone: its pylons, its wrecks and the casket in the great one's chest. */
public final class WreckBlocks
{
    @FunctionalInterface
    public interface IntBiPredicate
    {
        boolean test(int x, int z);
    }

    private WreckBlocks()
    {
    }

    /** Every block of what stands in a site, those that draw themselves among them. */
    public static void each(WreckSite site, BiConsumer<BlockPos, BlockState> out)
    {
        for (var pylon : site.pylons())
        {
            out.accept(new BlockPos(pylon.x(), pylon.y(), pylon.z()), WreckContent.PYLON.defaultBlockState());
            pylon.cells().forEach(cell -> out.accept(new BlockPos(cell.x(), cell.y(), cell.z()), WreckBodyBlock.of(cell.layers())));
        }
        for (var wreck : site.wrecks())
        {
            out.accept(new BlockPos(wreck.x(), wreck.y(), wreck.z()), WreckBlock.of(wreck));
            wreck.cells().forEach(cell -> out.accept(new BlockPos(cell.x(), cell.y(), cell.z()), WreckBodyBlock.of(cell.layers())));
        }
        if (site.titan() != null)
        {
            int[] at = site.titan().stash();
            var faces = site.titan().axis() == PalatineVolumes.X ? site.titan().out() > 0 ? Direction.EAST : Direction.WEST : site.titan().out() > 0 ? Direction.SOUTH : Direction.NORTH;
            out.accept(new BlockPos(at[0], at[1], at[2]), WreckContent.CASKET.defaultBlockState().setValue(KernacianCasketBlock.FACING, faces));
        }
    }

    /** The rings of light a pylon's core throws round it: how far out, how high over its foot, how many places round and how bright. */
    private static final int[][] GLOW = { { 0, WreckSite.Pylon.CORE + 1, 1, 15 }, { 9, 3, 5, 15 }, { 18, 3, 9, 14 }, { 28, 3, 13, 11 }, { 38, 3, 16, 7 } };
    private static final int TITAN_GLOW = 15;

    /** Where the light of a pylon's core falls, wherever nothing of the plan stands between: unseen blocks of light, which go out with it. */
    public static void glow(long key, WreckSite.Pylon pylon, IntBiPredicate column, BiConsumer<BlockPos, BlockState> out)
    {
        for (int[] ring : GLOW)
        {
            for (int n = 0; n < ring[2]; n++)
            {
                double angle = 2 * Math.PI * n / ring[2] + ring[0];
                // Clear of the mast itself
                double reach = Math.max(1.5, ring[0]);
                int x = pylon.x() + (int) Math.round(Math.cos(angle) * reach), z = pylon.z() + (int) Math.round(Math.sin(angle) * reach), y = pylon.y() + ring[1];
                if (column.test(x, z) && seen(key, pylon, x, y, z))
                    out.accept(new BlockPos(x, y, z), light(ring[3]));
            }
        }
    }

    /** Where the fields crawl over the great one's plates and light them, until the last pylon goes out. */
    public static void glow(Titan titan, BiConsumer<BlockPos, BlockState> out)
    {
        titan.glow().forEach(at -> out.accept(new BlockPos(at[0], at[1], at[2]), light(TITAN_GLOW)));
    }

    /** All of a site's light in one chunk. */
    public static void glowIn(long key, WreckSite site, int chunkX, int chunkZ, BiConsumer<BlockPos, BlockState> out)
    {
        for (var pylon : site.pylons())
            glow(key, pylon, (x, z) -> x >> 4 == chunkX && z >> 4 == chunkZ, out);
        if (site.titan() != null)
        {
            glow(site.titan(), (pos, state) ->
            {
                if (pos.getX() >> 4 == chunkX && pos.getZ() >> 4 == chunkZ)
                    out.accept(pos, state);
            });
        }
    }

    private static BlockState light(int level)
    {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level);
    }

    private static boolean seen(long key, WreckSite.Pylon pylon, int x, int y, int z)
    {
        int steps = Math.max(1, (int) Math.hypot(x - pylon.x(), z - pylon.z()));
        int core = pylon.y() + WreckSite.Pylon.CORE;
        for (int step = 1; step <= steps; step++)
        {
            double t = (double) step / steps;
            if (!PalatinePlans.materialAt(key, (int) Math.round(pylon.x() + (x - pylon.x()) * t), (int) Math.round(core + (y - core) * t), (int) Math.round(pylon.z() + (z - pylon.z()) * t)).isAir())
                return false;
        }
        return true;
    }

    static void write(ChunkAccess chunk, long key, LongPredicate mended)
    {
        int chunkX = chunk.getPos().x(), chunkZ = chunk.getPos().z();
        for (var site : PalatinePlans.get(key, NodePos.containing(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ())).sites)
        {
            if (mended.test(site.id()))
                continue;
            each(site, (pos, state) ->
            {
                if (pos.getX() >> 4 != chunkX || pos.getZ() >> 4 != chunkZ)
                    return;
                chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
                if (state.getBlock() instanceof EntityBlock block)
                {
                    var tile = block.newBlockEntity(pos, state);
                    if (tile != null)
                        chunk.setBlockEntity(tile);
                }
            });
            glowIn(key, site, chunkX, chunkZ, (pos, state) ->
            {
                if (chunk.getBlockState(pos).isAir())
                    chunk.setBlockState(pos, state);
            });
        }
    }
}
