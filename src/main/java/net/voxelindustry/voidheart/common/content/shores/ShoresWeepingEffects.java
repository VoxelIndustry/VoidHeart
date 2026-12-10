package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.world.shores.WeepingPools;

import java.util.Arrays;

/**
 * What the Weeping does on the server. Players under the open sky of a weeping dominion don't heal naturally (through {@code MixinFoodDataWeeping}),
 * pools of black blood gather on open ground around them while it falls, and wading in a pool, wet or drying, raises corruption.
 */
public final class ShoresWeepingEffects
{
    /** How often wading in a pool raises corruption, and by how much. */
    public static final int POOL_TAINT_EVERY = 60;
    public static final int POOL_TAINT       = 1;

    // How hard the rain falls over each dominion this tick, read once a tick for the blocks and players that ask
    private static final float[] WEEPING = new float[VoidShores.DOMINIONS];

    private ShoresWeepingEffects()
    {
    }

    public static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
        {
            Arrays.fill(WEEPING, 0);
            return;
        }
        long now = level.getGameTime();
        var times = ShoresClocks.get(server).times(server);
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            WEEPING[dominion] = times.weeping(dominion, now);

        for (var player : level.players())
        {
            if (player.isSpectator())
                continue;
            if (now % POOL_TAINT_EVERY == 0 && level.getBlockState(player.blockPosition()).is(ShoresContent.BLACK_BLOOD_POOL))
                Corruption.raise(player, POOL_TAINT);
            float rain = weeping(player.getBlockX());
            var random = player.getRandom();
            if (rain > 0 && (now + player.getId()) % WeepingPools.EVERY == 0 && random.nextFloat() < rain)
                gather(level, player.getBlockX() + Mth.nextInt(random, -WeepingPools.REACH, WeepingPools.REACH),
                        player.getBlockZ() + Mth.nextInt(random, -WeepingPools.REACH, WeepingPools.REACH), random.nextLong());
        }
    }

    /** How hard the Weeping falls over the dominion holding a column, as of this tick. */
    public static float weeping(int x)
    {
        return WEEPING[ShoresTerrain.dominionNear(x)];
    }

    /** {@link #weeping}, for a column of any level: it only ever rains on the Shores. */
    public static float weepingAt(Level level, int x)
    {
        return level.dimension() == VoidShores.WORLD_KEY ? weeping(x) : 0;
    }

    /** Whether nothing stands over a point but the sky, which the Shores have no light of, so it is read from the topmost block of the column. */
    public static boolean outdoors(Level level, double x, double y, double z)
    {
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        return level.isLoaded(BlockPos.containing(x, y, z)) && Mth.floor(y) >= level.getHeight(Heightmap.Types.WORLD_SURFACE, blockX, blockZ);
    }

    /** Whether the Weeping keeps a player from healing naturally: on the Shores, under its open sky, while it falls there. */
    public static boolean withholdsHealing(ServerPlayer player)
    {
        return player.level().dimension() == VoidShores.WORLD_KEY && weeping(player.getBlockX()) > 0
               && outdoors(player.level(), player.getX(), player.getEyeY(), player.getZ());
    }

    /** Lays one pool at the top of a column and around it, on that same level only, where the rain falls and the ground takes it. */
    public static int gather(ServerLevel level, int x, int z, long seed)
    {
        var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
        if (weeping(x) <= 0 || !level.isLoaded(new BlockPos(x, 0, z)))
            return 0;
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int laid = 0;
        for (var cell : WeepingPools.cells(seed))
        {
            int cellX = x + cell[0];
            int cellZ = z + cell[1];
            var pos = new BlockPos(cellX, top, cellZ);
            if (!level.isLoaded(pos) || level.getHeight(Heightmap.Types.WORLD_SURFACE, cellX, cellZ) != top || weeping(cellX) <= 0)
            {
                if (laid == 0)
                    return 0;
                continue;
            }
            var state = pool.placed(level, pos);
            if (state == null)
            {
                // A pool that can't start where the rain picked doesn't start somewhere beside it
                if (laid == 0)
                    return 0;
                continue;
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            laid++;
        }
        return laid;
    }
}
