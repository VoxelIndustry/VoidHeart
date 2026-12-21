package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowth;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresBiomeSource;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Arrays;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The coast of the Shores as the generator writes it: the strand, the land rising inland to the escarpment, the borders between dominions, the coast
 * fraying into islets past its ends and its underside over the void. Checks the written blocks against {@link ShoresTerrain} and takes a picture of each.
 */
public class ShoresCoastClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How far around the landing the written tops are compared with the plan's. */
    private static final int MATCH_REACH = 24;

    private static final Set<Block> STRAND_GROUND = Set.of(ShoresContent.BONE_SAND, ShoresContent.BLACK_GLASS);
    private static final Set<Block> INLAND_GROUND = Set.of(ShoresContent.ASH_SOIL, ShoresContent.SHORE_ROCK);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            // The Weeping's clock would bring rain and fog into the pictures on the sped-up clock
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var landing = VoidShores.landing(DOMINION);

                server.runOnServer(minecraft -> checkWorldMatchesPlan(minecraft, seed, landing));
                server.runOnServer(minecraft -> checkGround(minecraft, seed, landing));
                server.runOnServer(minecraft -> checkBiome(minecraft, plan, landing));

                // Arrived, looking inland over the strand toward the rising land
                shoot(context, world, server, "shores-coast-arrival", landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5,
                        landing.getX() + 0.5, landing.getY() + 6, landing.getZ() - 120);
                // From over the sea back at the strand's edge, its black glass and the underside's lip
                shoot(context, world, server, "shores-coast-surf", landing.getX() + 18, VoidShores.STRAND_Y + 6, 22,
                        landing.getX() - 4, ShoresTerrain.STRAND_TOP, -6);
                // From under the surf up at the underside hanging over the void
                shoot(context, world, server, "shores-coast-underside", landing.getX() + 0.5, 24, 36,
                        landing.getX() + 0.5, 50, -30);
                // From over the sea, high, the strand and the land rising behind it, as far as the fog lets through
                shoot(context, world, server, "shores-coast-wide", landing.getX() + 0.5, 96, 12,
                        landing.getX() + 0.5, 68, -90);
                // From the way, up at the escarpment
                int x = landing.getX();
                int wayTop = ShoresTerrain.top(seed, x, -440);
                shoot(context, world, server, "shores-coast-escarpment", x + 0.5, wayTop + 2, -440,
                        x + 0.5, ShoresTerrain.top(seed, x, -560) + 4, -560);

                for (var border : ShoresPlan.Border.values())
                {
                    int dominion = nearestBorder(plan, border);
                    int borderX = VoidShores.dominionWest(dominion);
                    int z = -260;
                    int groundTop = ShoresTerrain.top(seed, borderX - 50, z);
                    shoot(context, world, server, "shores-coast-" + border.name().toLowerCase() + "-border", borderX - 50, groundTop + 14, z + 30,
                            borderX, ShoresTerrain.top(seed, borderX, z) + 4, z);
                }

                // The west end, from above: the coast breaking into islets and then nothing
                shoot(context, world, server, "shores-coast-fray", ShoresTerrain.WEST - 40, 110, 30,
                        ShoresTerrain.WEST - 100, ShoresTerrain.STRAND_TOP, -50);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Whether a block is one of the far places' wild growths, which sprout on the ground as it is written and aren't the plan's. */
    private static boolean wildGrowth(BlockState state)
    {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return VoidHeart.MODID.equals(id.getNamespace()) && Arrays.stream(PlaceGrowth.values()).anyMatch(growth -> growth.id.equals(id.getPath()));
    }

    /**
     * Every column around the landing stands as high as the plan says, what the pilgrims built on it included.
     */
    private static void checkWorldMatchesPlan(MinecraftServer minecraft, long seed, BlockPos landing)
    {
        var level = VoidShores.level(minecraft);
        int mismatches = 0;
        String first = null;
        for (int x = landing.getX() - MATCH_REACH; x <= landing.getX() + MATCH_REACH; x++)
        {
            for (int z = -MATCH_REACH * 4; z <= MATCH_REACH; z++)
            {
                int planned = ShoresTerrain.writtenTop(ShoresPlan.of(seed), x, z);
                int written = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                if (written >= level.getMinY() && wildGrowth(level.getBlockState(new BlockPos(x, written, z))))
                    written--;
                boolean empty = written < level.getMinY();
                if (planned == ShoresTerrain.NONE ? !empty : planned != written)
                {
                    mismatches++;
                    if (first == null)
                        first = x + "," + z + " planned " + planned + " written " + written;
                }
            }
        }
        expect(mismatches == 0, mismatches + " columns stand at another height than planned, first " + first);
        int motion = level.getHeight(Heightmap.Types.MOTION_BLOCKING, landing.getX(), landing.getZ());
        expect(motion == VoidShores.STRAND_Y, "Heightmaps that skip untagged blocks should stand on the strand at " + VoidShores.STRAND_Y + ", not " + motion);
    }

    /**
     * Sand or glass on the strand, ash or rock inland, and nothing under the underside.
     */
    private static void checkGround(MinecraftServer minecraft, long seed, BlockPos landing)
    {
        var level = VoidShores.level(minecraft);
        var strand = level.getBlockState(landing.below()).getBlock();
        expect(STRAND_GROUND.contains(strand), "The landing should stand on bone sand or black glass, not " + strand);
        expect(level.getBlockState(landing).isAir(), "The landing should be open");

        // Beside the muster's camp, where the land is left as it lies
        int inlandZ = -(ShoresTerrain.MUSTERS - 40);
        int inlandX = ShoresPlan.of(seed).citadelX(DOMINION) + ShoresMuster.CAMP_HALF + ShoresMuster.CAMP_BLEND + 8;
        int top = ShoresTerrain.top(seed, inlandX, inlandZ);
        var inland = level.getBlockState(new BlockPos(inlandX, top, inlandZ)).getBlock();
        expect(INLAND_GROUND.contains(inland), "The land inland should be ash or rock, not " + inland);

        int bottom = ShoresTerrain.bottom(seed, landing.getX(), landing.getZ(), landing.getY() - 1);
        expect(!level.getBlockState(new BlockPos(landing.getX(), bottom, landing.getZ())).isAir(), "The column should reach down to its underside at " + bottom);
        expect(level.getBlockState(new BlockPos(landing.getX(), bottom - 1, landing.getZ())).isAir(), "Nothing should hang under the underside at " + bottom);
    }

    private static void checkBiome(MinecraftServer minecraft, ShoresPlan plan, BlockPos landing)
    {
        var level = VoidShores.level(minecraft);
        var expected = ShoresBiomeSource.key(plan.pilgrim(DOMINION));
        var biome = level.getBiome(landing);
        expect(biome.is(expected), "The landing should lie in " + expected.identifier() + ", not " + biome.getRegisteredName());
    }

    /** The border of that kind nearest the middle of the coast. */
    private static int nearestBorder(ShoresPlan plan, ShoresPlan.Border border)
    {
        int best = -1;
        for (int dominion = 1; dominion < VoidShores.DOMINIONS; dominion++)
        {
            if (plan.borderWest(dominion) == border && (best < 0 || Math.abs(dominion - DOMINION) < Math.abs(best - DOMINION)))
                best = dominion;
        }
        expect(best > 0, "The coast should have a " + border + " border");
        return best;
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot(name);
    }
}
