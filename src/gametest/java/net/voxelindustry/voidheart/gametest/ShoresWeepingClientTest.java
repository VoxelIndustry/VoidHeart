package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.ShoresWeeping;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Weeping over a dominion's strand: called by review, it rains there and only there, keeps a hurt player under the open sky from healing though a
 * roof lets them, gathers pools of black blood on the sand around them, and once stopped lets the pools dry. Takes pictures of the rain on the strand, a
 * pool up close and the rain's edge seen from the next dominion.
 */
public class ShoresWeepingClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** Long enough for saturation to heal a hurt player several times over. */
    private static final int HEAL_TICKS          = 60;
    private static final int HURT_HEALTH         = 10;
    /** How long the rain falls before pools are counted, and how many it must have gathered near the player by then. */
    private static final int GATHER_TICKS        = 600;
    private static final int LEAST_POOLS         = 4;
    private static final int POOL_SEARCH         = 26;
    private static final int DRY_TIMEOUT_TICKS   = 4000;
    /** How far into the neighbouring dominion the border shot stands, inside the rain's reach so its edge shows. */
    private static final int BORDER_BACK         = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            // Only the rain this test calls falls, so the dominion beside it stays dry
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                var landing = VoidShores.landing(DOMINION);

                server.runCommand("voidheart shores tide low");
                server.runCommand("gamemode survival @a");
                server.runCommand("voidheart curse stop @a");
                server.runCommand("voidheart corruption set 0 @a");
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + landing.getX() + ".5 " + landing.getY() + " "
                                  + landing.getZ() + ".5 0 10");
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("voidheart shores weep " + DOMINION);
                context.waitTicks(ShoresWeeping.EASE + SETTLE_TICKS);

                expectClient(context, "The Weeping should rain over the dominion it falls on",
                        minecraft -> minecraft.level.getRainLevel(1) > 0.9F
                                     && minecraft.level.getPrecipitationAt(minecraft.player.blockPosition()) == Biome.Precipitation.RAIN);

                // Under the open sky a hurt player heals nothing however well fed
                float outdoors = healAfter(context, server);
                expect(outdoors <= HURT_HEALTH + 0.01F, "The Weeping should keep a player under the open sky from healing, yet they reached " + outdoors);
                // Under a roof they heal as ever
                server.runCommand("execute at @a run fill ~-1 ~3 ~-1 ~1 ~3 ~1 voidheart:pale_ashlar");
                float roofed = healAfter(context, server);
                expect(roofed > HURT_HEALTH + 2, "A roof should let a player heal under the Weeping, yet they stayed at " + roofed);
                server.runCommand("execute at @a run fill ~-1 ~3 ~-1 ~1 ~3 ~1 air");

                context.waitTicks(GATHER_TICKS);
                int gathered = server.computeOnServer(minecraft -> pools(minecraft).size());
                expect(gathered >= LEAST_POOLS, "The Weeping should gather pools of black blood on the strand, yet only " + gathered + " lie near the player");

                server.runCommand("gamemode spectator @a");
                server.runCommand("effect clear @a");
                server.runCommand("voidheart corruption set 0 @a");
                hideGui(context, true);

                // Along the strand inland, the rain falling over the pools
                shoot(context, world, server, "shores-weeping-strand", landing.getX() + 0.5, landing.getY() + 0.1, landing.getZ() + 0.5,
                        landing.getX() + 0.5, landing.getY() + 1, landing.getZ() - 30);
                // A pool from close over it
                var pool = server.computeOnServer(minecraft -> pools(minecraft).getFirst());
                shoot(context, world, server, "shores-weeping-pool", pool.getX() + 2.5, pool.getY() + 1.6, pool.getZ() + 2.5,
                        pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5);
                // From the dry dominion beside it, across the border into the rain
                int border = VoidShores.dominionWest(DOMINION);
                shoot(context, world, server, "shores-weeping-border", border - BORDER_BACK + 0.5, landing.getY() + 3, landing.getZ() + 0.5,
                        border + 20.5, landing.getY() + 2, landing.getZ() - 8.5);
                expectClient(context, "The Weeping should not rain over the dominion beside it",
                        minecraft -> minecraft.level.getPrecipitationAt(minecraft.player.blockPosition()) == Biome.Precipitation.NONE);

                // Stopped, it eases out and its pools dry
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + landing.getX() + ".5 " + (landing.getY() + 4) + " "
                                  + landing.getZ() + ".5");
                context.waitTicks(SETTLE_TICKS);
                server.runCommand("voidheart shores weep stop " + DOMINION);
                waitFor(context, server, DRY_TIMEOUT_TICKS, () -> "The pools should dry once the Weeping stops", minecraft -> pools(minecraft).isEmpty());
                expectClient(context, "The rain should stop with the Weeping", minecraft -> minecraft.level.getRainLevel(1) == 0);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Hurts the player, feeds them full, and returns their health after a while. */
    private static float healAfter(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(HURT_HEALTH);
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5);
        });
        context.waitTicks(HEAL_TICKS);
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    /** The pools of black blood near the player, nearest first. */
    private static java.util.List<BlockPos> pools(MinecraftServer minecraft)
    {
        var level = VoidShores.level(minecraft);
        var centre = player(minecraft).blockPosition();
        var found = new java.util.ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(centre.offset(-POOL_SEARCH, -12, -POOL_SEARCH), centre.offset(POOL_SEARCH, 12, POOL_SEARCH)))
        {
            if (level.getBlockState(pos).is(ShoresContent.BLACK_BLOOD_POOL))
                found.add(pos.immutable());
        }
        found.sort(java.util.Comparator.comparingDouble(pos -> pos.distSqr(centre)));
        return found;
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        // Loading the place can outlast the rain on the sped-up clock, so it is called again once it is drawn
        server.runCommand("voidheart shores weep " + DOMINION);
        context.waitTicks(ShoresWeeping.EASE + SETTLE_TICKS);
        context.takeScreenshot(name);
    }
}
