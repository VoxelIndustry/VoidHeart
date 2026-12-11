package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreck;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The tide of nothing over a dominion's strand: turned high, it hurts a player standing in it, draws them and a loose item seaward, and covers a tide
 * wreck's floor; turned low, it is gone. Takes pictures of the flood from the sand, from above its front, over a wreck, mid-rise and at low tide.
 */
public class ShoresTideClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How long a player stands in the tide to be hurt and drawn, a little over two of its hurts. */
    private static final int STAND_TICKS         = 50;
    private static final int RISE_HALF_TICKS     = ShoresTide.RISE / 2;
    /** Under the food natural healing needs. */
    private static final int HUNGRY              = 16;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            // The Weeping's clock would bring rain and fog into the pictures on the sped-up clock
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
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);

                server.runCommand("voidheart shores tide high");
                server.runCommand("gamemode survival @a");
                server.runCommand("voidheart curse stop @a");
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + landing.getX() + ".5 " + landing.getY() + " -20.5 180 0");
                context.waitTicks(SETTLE_TICKS);
                // Too hungry to heal, so what the tide takes shows whole
                server.runOnServer(minecraft ->
                {
                    player(minecraft).getFoodData().setFoodLevel(HUNGRY);
                    player(minecraft).getFoodData().setSaturation(0);
                });
                double startZ = server.computeOnServer(minecraft -> player(minecraft).getZ());
                float startHealth = server.computeOnServer(minecraft -> player(minecraft).getHealth());
                server.runOnServer(minecraft ->
                {
                    var item = new ItemEntity(VoidShores.level(minecraft), landing.getX() - 3.5, landing.getY() + 0.2, -20.5, new ItemStack(Items.BONE));
                    item.setPickUpDelay(32767);
                    item.addTag("shores_tide_test");
                    VoidShores.level(minecraft).addFreshEntity(item);
                });
                context.waitTicks(STAND_TICKS);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    expect(player.getHealth() <= startHealth - 2 * 2, "The tide should hurt a player standing in it, from " + startHealth + " to "
                            + player.getHealth());
                    expect(player.getZ() > startZ + 0.5, "The tide should draw a player seaward, from z " + startZ + " to " + player.getZ());
                    var items = VoidShores.level(minecraft).getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(64),
                            item -> item.entityTags().contains("shores_tide_test"));
                    expect(items.isEmpty() || items.getFirst().getZ() > -20.5 + 1, "The tide should draw a loose item seaward, not leave it at "
                            + (items.isEmpty() ? "" : items.getFirst().position()));
                });
                server.runCommand("gamemode spectator @a");
                server.runCommand("effect clear @a");
                server.runCommand("voidheart corruption set 0 @a");
                hideGui(context, true);

                // From the sand at the landing, over the flood toward the sea
                shoot(context, world, server, "high", "shores-tide-high", landing.getX() + 0.5, landing.getY() + 0.1, -36.5,
                        landing.getX() + 0.5, ShoresTide.SURFACE, 20);
                // From above its front, the foam along it and the flood behind
                shoot(context, world, server, "high", "shores-tide-front", landing.getX() + 0.5, ShoresTide.SURFACE + 7, -(ShoresTerrain.TIDE + 8),
                        landing.getX() + 0.5, ShoresTide.SURFACE, -(ShoresTerrain.TIDE - 6));
                // A tide wreck standing out of the flood
                var wreck = plan.wrecks(DOMINION).wrecks().stream().filter(ShoresWreck::tide).findFirst().orElseThrow();
                int wreckX = (wreck.minX() + wreck.maxX()) / 2;
                shoot(context, world, server, "high", "shores-tide-wreck", wreckX + 10.5, ShoresTide.SURFACE + 8, wreck.maxZ() + 6.5,
                        wreckX + 0.5, ShoresTide.SURFACE, (wreck.minZ() + wreck.maxZ()) / 2D);

                // Mid-rise, the front halfway up the tide zone
                shoot(context, world, server, "rising", "shores-tide-rising", landing.getX() + 0.5, ShoresTide.SURFACE + 10, -(ShoresTerrain.TIDE + 6),
                        landing.getX() + 0.5, ShoresTide.SURFACE, -10);

                shoot(context, world, server, "low", "shores-tide-low", landing.getX() + 0.5, landing.getY() + 0.1, -36.5,
                        landing.getX() + 0.5, ShoresTide.SURFACE, 20);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /**
     * Turns the tide once the place's chunks are drawn, since loading them can take minutes of the sped-up clock, and shoots it at that turn: at once
     * for a high or low tide, halfway up for a rising one.
     */
    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String tide, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runCommand("voidheart shores tide " + tide);
        context.waitTicks(tide.equals("rising") ? RISE_HALF_TICKS : SETTLE_TICKS);
        context.takeScreenshot(name);
    }
}
