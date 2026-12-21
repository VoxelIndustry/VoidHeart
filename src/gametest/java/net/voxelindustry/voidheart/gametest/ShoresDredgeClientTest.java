package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.shores.dredge.Dredging;
import net.voxelindustry.voidheart.common.content.shores.dredge.Grapnel;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresDredge;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Dredging on real blocks, by real clicks. A grapnel cast off the strand's edge sinks into the drift and catches a few seconds after, and reeled in brings
 * up a catch to its thrower and wears; cast again at the stretch it just picked, it hangs and never bites, and reeled in tells them the drift is picked
 * clean and brings up nothing; cast onto the land it lies there and brings up nothing; and cast off a mooring's chain it catches as off the strand. Takes
 * pictures of the line sinking, from the thrower's eyes and from behind them, and of the catch's jerk, off the strand and off the chain.
 */
public class ShoresDredgeClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    SINK_WAIT_TICKS     = 80;
    private static final int    BITE_WAIT_TICKS     = ShoresDredge.BITE_MOST + 40;
    private static final int    HAUL_WAIT_TICKS     = 120;
    private static final String IN                  = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores fret stop");
            server.runCommand("voidheart shores muster drill calm 600");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("voidheart curse stop @a");
                server.runCommand("voidheart shores dredge forget");
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("clear @a");
                server.runCommand("execute as @a run voidheart shores dredge");
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("gamemode survival @a");
                context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft -> expect(player(minecraft).getMainHandItem().is(VoidHeartItems.GRAPNEL), "The dredge command should hand a grapnel"));
                // The grapnel in the inventory, as the hotbar's and the survival inventory's slots show it
                context.getInput().pressKey(options -> options.keyInventory);
                waitForClient(context, SETTLE_TICKS, "The inventory should open", minecraft -> minecraft.gui.screen() instanceof InventoryScreen);
                context.takeScreenshot("shores-dredge-inventory");
                context.setScreen(() -> null);
                hideGui(context, true);

                // Cast off the strand's edge, it sinks into the drift, catches and reeled in brings up its catch, wearing the grapnel
                rightClick(context);
                waitFor(context, server, SINK_WAIT_TICKS, "A grapnel cast off the strand's edge should sink into the drift", minecraft -> state(minecraft) == Grapnel.SINKING);
                context.takeScreenshot("shores-dredge-sinking");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(2);
                context.takeScreenshot("shores-dredge-sinking-behind");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                waitFor(context, server, BITE_WAIT_TICKS, "A grapnel in the drift should catch within a few seconds", minecraft -> state(minecraft) == Grapnel.CAUGHT);
                context.waitTicks(2);
                context.takeScreenshot("shores-dredge-caught");
                reelIn(context, server, 1, "Reeling a caught grapnel in should bring up a catch");

                // Cast again at the stretch it just picked, it hangs and never bites, and reeled in brings up nothing and says so
                server.runCommand("execute as @a run voidheart shores dredge");
                context.waitTicks(SETTLE_TICKS);
                rightClick(context);
                waitFor(context, server, SINK_WAIT_TICKS, "A grapnel cast again should sink into the drift", minecraft -> state(minecraft) == Grapnel.SINKING);
                context.waitTicks(BITE_WAIT_TICKS);
                server.runOnServer(minecraft -> expect(state(minecraft) == Grapnel.SINKING, "The drift picked this tide should never catch again"));
                int caught = haul(server);
                rightClick(context);
                waitForClient(context, SETTLE_TICKS, "Reeling in at a picked stretch should say it is picked clean, not \"" + overlay(context) + "\"",
                        minecraft -> overlay(minecraft).contains("picked clean"));
                context.waitTicks(HAUL_WAIT_TICKS / 2);
                server.runOnServer(minecraft ->
                {
                    expect(Dredging.out(player(minecraft)) == null, "Reeling in should take the grapnel back");
                    expect(haul(minecraft) == caught, "A picked stretch should bring up nothing");
                    expect(player(minecraft).getMainHandItem().getDamageValue() == 1, "Reeling in nothing should not wear the grapnel");
                });

                // Cast onto the land, it lies there and brings up nothing
                var pose = server.computeOnServer(minecraft -> player(minecraft).position());
                server.runCommand(IN + pose.x + " " + pose.y + " " + pose.z + " 180 10");
                context.waitTicks(5);
                rightClick(context);
                waitFor(context, server, SINK_WAIT_TICKS, "A grapnel cast onto the land should lie there", minecraft -> state(minecraft) == Grapnel.LYING);
                context.waitTicks(SETTLE_TICKS);
                rightClick(context);
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft ->
                {
                    expect(Dredging.out(player(minecraft)) == null, "Reeling in should take a lying grapnel back");
                    expect(haul(minecraft) == caught, "A grapnel lying on land should bring up nothing");
                    expect(player(minecraft).getMainHandItem().getDamageValue() == 1, "Reeling in off the land should not wear the grapnel");
                });

                // Cast off a mooring's chain, it catches as off the strand
                server.runCommand("execute as @a run voidheart shores dredge chain");
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                var onChain = server.computeOnServer(minecraft -> player(minecraft).position());
                server.runCommand(IN + onChain.x + " " + onChain.y + " " + onChain.z + " -90 25");
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft -> expect(player(minecraft).onGround(), "The player should stand on the mooring's chain"));
                rightClick(context);
                waitFor(context, server, SINK_WAIT_TICKS, "A grapnel cast off a mooring's chain should sink into the drift", minecraft -> state(minecraft) == Grapnel.SINKING);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(2);
                context.takeScreenshot("shores-dredge-chain-behind");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                waitFor(context, server, BITE_WAIT_TICKS, "A grapnel off a chain should catch within a few seconds", minecraft -> state(minecraft) == Grapnel.CAUGHT);
                context.waitTicks(2);
                context.takeScreenshot("shores-dredge-chain-caught");
                reelIn(context, server, 2, "Reeling in off a chain should bring up a catch");
                server.runCommand("gamemode creative @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Reels the grapnel in by a right click and waits for its catch to reach the thrower's pack, the grapnel worn to the given damage. */
    private static void reelIn(ClientGameTestContext context, TestServerContext server, int damage, String message)
    {
        int before = haul(server);
        rightClick(context);
        waitFor(context, server, HAUL_WAIT_TICKS, () -> message + ": the pack holds " + haul(server) + " things from the void, as before " + before,
                minecraft -> haul(minecraft) > before);
        server.runOnServer(minecraft ->
        {
            expect(Dredging.out(player(minecraft)) == null, "Reeling in should take the grapnel back");
            var grapnel = player(minecraft).getMainHandItem();
            expect(grapnel.is(VoidHeartItems.GRAPNEL) && grapnel.getDamageValue() == damage,
                    "A catch should wear the grapnel to " + damage + ", not " + grapnel.getDamageValue());
        });
    }

    private static byte state(MinecraftServer minecraft)
    {
        var grapnel = Dredging.out(player(minecraft));
        return grapnel == null ? -1 : grapnel.state();
    }

    private static int haul(TestServerContext server)
    {
        return server.computeOnServer(ShoresDredgeClientTest::haul);
    }

    /** How many things the player holds besides their grapnel. */
    private static int haul(MinecraftServer minecraft)
    {
        int count = 0;
        for (ItemStack stack : player(minecraft).getInventory().getNonEquipmentItems())
        {
            if (!stack.isEmpty() && !stack.is(VoidHeartItems.GRAPNEL))
                count += stack.getCount();
        }
        return count;
    }
}
