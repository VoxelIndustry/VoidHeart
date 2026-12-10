package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EntityTypes;
import net.voxelindustry.voidheart.client.curse.StigmaTimeline;
import net.voxelindustry.voidheart.client.curse.StigmaPresence;
import net.voxelindustry.voidheart.client.curse.StigmaPresences;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The stigma on its bearer's back, seen from behind, from the front and on the inventory's figure: whom it turns to watch, its grip shifting, and its
 * sliding off at the end.
 */
public class StigmaClientTest implements FabricClientGameTest
{
    private static final int    GROUND = -61;
    private static final double FEET   = GROUND + 1;

    // A villager four blocks to one side of the bearer, then the other
    private static final double WATCHED_OFFSET = 4;
    // How far its head must have turned toward a creature straight to one side, out of 90
    private static final float  TURNED_ENOUGH  = 60;
    private static final int    TURN_TICKS     = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);
            hideGui(context, true);

            standStill(context, server);
            server.runCommand("voidheart curse trigger stigma @a");
            expectRunning(server, CurseKind.STIGMA, "the stigma on open ground");
            waitForClient(context, 20, "Expected the rider on the player's own back", minecraft -> rider(minecraft) != null);

            testUnseenFromOwnEyes(context);
            testOnTheBack(context, server);
            testWatching(context, server);
            testOnTheFigure(context, server);
            testShift(context, server);
            testSlidingOff(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testUnseenFromOwnEyes(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(5);
        context.takeScreenshot("stigma-01-own-eyes");
    }

    private void testOnTheBack(ClientGameTestContext context, TestServerContext server)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-02-back").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-02-front").withSize(1280, 720));
    }

    /**
     * With no one else near, it watches the nearest creature, turning its head the short way round as it moves from one side to the other.
     */
    private void testWatching(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> spawn(minecraft, EntityTypes.VILLAGER, 0.5 + WATCHED_OFFSET, FEET, 0.5).setNoAi(true));
        // Facing south, east is on the bearer's left, a turn of -90
        waitTurned(context, TURN_TICKS, "toward the villager on the left", minecraft -> rider(minecraft).headYaw(1) < -TURNED_ENOUGH);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(2);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-03-watching-left").withSize(1280, 720));

        server.runOnServer(minecraft -> first(minecraft, EntityTypes.VILLAGER).teleportTo(0.5 - WATCHED_OFFSET, FEET, 0.5));
        waitTurned(context, TURN_TICKS * 2, "toward the villager on the right", minecraft -> rider(minecraft).headYaw(1) > TURNED_ENOUGH);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-03-watching-right").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(2);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-03-watching-right-back").withSize(1280, 720));

        server.runOnServer(minecraft -> first(minecraft, EntityTypes.VILLAGER).discard());
        context.waitTicks(5);
        expectClient(context, "Expected it to watch no one once the villager is gone", minecraft -> rider(minecraft).watched() == null);
    }

    /**
     * Alone, the bearer only finds it on their inventory's figure.
     */
    private void testOnTheFigure(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        context.waitTicks(5);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-04-inventory").withSize(1280, 720));
        context.setScreen(() -> null);
        server.runCommand("gamemode creative @a");
        context.waitTicks(5);
    }

    private void testShift(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tick freeze");
        context.waitTicks(2);
        context.runOnClient(minecraft ->
        {
            var rider = rider(minecraft);
            rider.skipTo(StigmaTimeline.nextShift(rider.seed(), 0) + StigmaTimeline.SHIFT_TICKS / 2);
        });
        expectClient(context, "Expected its grip shifting halfway through", minecraft -> StigmaTimeline.shift(rider(minecraft).seed(), rider(minecraft).time(1)) > 0.8F);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(2);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-05-shift-front").withSize(1280, 720));
        server.runCommand("tick unfreeze");
        context.waitTicks(2);
    }

    /**
     * At the end it lets go, slides down the bearer's back and comes apart into ash.
     */
    private void testSlidingOff(ClientGameTestContext context, TestServerContext server)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        server.runCommand("tick freeze");
        context.waitTicks(2);
        context.runOnClient(minecraft ->
        {
            var rider = rider(minecraft);
            rider.skipTo(rider.duration() - StigmaTimeline.SLIDE_TICKS + 30);
        });
        context.waitTicks(2);
        expectClient(context, "Expected it sliding off", minecraft -> StigmaTimeline.slide(rider(minecraft).time(1), rider(minecraft).duration()) > 0.3F);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-06-sliding").withSize(1280, 720));

        context.runOnClient(minecraft ->
        {
            var rider = rider(minecraft);
            rider.skipTo(rider.duration() - StigmaTimeline.DISSOLVE_TICKS / 2 - 4);
        });
        server.runCommand("tick unfreeze");
        context.waitTicks(4);
        context.takeScreenshot(TestScreenshotOptions.of("stigma-07-ash").withSize(1280, 720));

        waitForClient(context, StigmaTimeline.DISSOLVE_TICKS * 2, "Expected the rider gone once it has come apart", minecraft -> rider(minecraft) == null);
        server.runCommand("voidheart curse stop @a");
        waitFor(context, server, 20, "Expected the server to let go of the stigma once stopped", minecraft -> Curses.running(player(minecraft)) == null);
        context.takeScreenshot("stigma-08-gone");
    }

    private static void standStill(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FEET + " 0.5 0 5");
        context.waitTicks(10);
    }

    private static @Nullable StigmaPresence rider(Minecraft minecraft)
    {
        return minecraft.player == null ? null : StigmaPresences.of(minecraft.player.getId());
    }

    private static boolean watchesVillager(Minecraft minecraft)
    {
        var rider = rider(minecraft);
        return rider != null && rider.watched() != null && rider.watched().getType() == EntityTypes.VILLAGER;
    }

    private static void waitTurned(ClientGameTestContext context, int maxTicks, String where, Predicate<Minecraft> turned)
    {
        try
        {
            waitForClient(context, maxTicks, "Expected its head turned " + where, minecraft -> watchesVillager(minecraft) && turned.test(minecraft));
        }
        catch (AssertionError error)
        {
            float yaw = context.computeOnClient(minecraft -> rider(minecraft) == null ? Float.NaN : rider(minecraft).headYaw(1));
            boolean watching = context.computeOnClient(StigmaClientTest::watchesVillager);
            throw new AssertionError(error.getMessage() + ", its head is at " + yaw + (watching ? "" : " and it isn't watching the villager"), error);
        }
    }
}
