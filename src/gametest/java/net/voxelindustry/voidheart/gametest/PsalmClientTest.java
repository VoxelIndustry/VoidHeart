package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.voxelindustry.voidheart.client.curse.CurseDirector;
import net.voxelindustry.voidheart.client.curse.PsalmCurse;
import net.voxelindustry.voidheart.client.curse.PsalmTimeline;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import net.voxelindustry.voidheart.common.curse.PsalmSite;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A grave dug out of the player's sight, still until they look at it, then what climbs out walking after them until it lunges and all of it is gone,
 * the server none the wiser.
 */
public class PsalmClientTest implements FabricClientGameTest
{
    private static final int    GROUND     = -61;
    private static final double FEET       = GROUND + 1;
    private static final int    UNSEEN_FOR = 200;
    private static final double WATCH_FROM = 7;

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
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);

            testPlaysOut(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testPlaysOut(ClientGameTestContext context, TestServerContext server)
    {
        // Looking north, -Z
        server.runCommand("tp @a 0.5 " + FEET + " 0.5 180 0");
        context.waitTicks(3);
        int entitiesBefore = server.computeOnServer(PsalmClientTest::entityCount);
        server.runCommand("voidheart curse trigger psalm @a");
        expectRunning(server, CurseKind.PSALM, "the grave curse on level ground");
        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).plot() != null, 20);

        var plot = context.computeOnClient(minecraft -> curse(minecraft).plot());
        double toX = plot.centerX() - 0.5;
        double toZ = plot.centerZ() - 0.5;
        expect(-toZ / Math.hypot(toX, toZ) < Math.cos(Math.toRadians(60)), "Expected the grave dug out of sight, it lies at " + toX + ", " + toZ);
        expect(plot.y() == FEET, "Expected the grave on the ground, at " + plot.y());
        expectClient(context, "Expected the player's name carved on it", minecraft -> curse(minecraft).name().equals(minecraft.player.getName().getString()));
        context.takeScreenshot("psalm-01-looking-away");

        context.waitTicks(UNSEEN_FOR);
        expectClient(context, "Expected nothing to stir while unseen", minecraft -> !curse(minecraft).risen());
        expectRunning(server, CurseKind.PSALM, "the grave curse still waiting to be seen");
        double headX = plot.headstone().getX() + 0.5;
        double headZ = plot.headstone().getZ() + 0.5;
        side(context, server, plot.centerX() - plot.stepZ() * 3.5 + plot.stepX() * 0.3, plot.centerZ() + plot.stepX() * 3.5 + plot.stepZ() * 0.3,
                plot.centerX(), plot.centerZ(), "psalm-02-tomb-side");
        side(context, server, plot.centerX() - plot.stepX() * 1.5, plot.centerZ() - plot.stepZ() * 1.5, plot.centerX(), plot.centerZ(), 1.2, 55,
                "psalm-02-tomb-above");
        side(context, server, headX - plot.stepZ() * 1.3 - plot.stepX() * 0.6, headZ + plot.stepX() * 1.3 - plot.stepZ() * 0.6, headX, headZ, -1.3, 12,
                "psalm-02-headstone-low");
        side(context, server, headX + plot.stepZ() * 1.2 + plot.stepX() * 1.2, headZ - plot.stepX() * 1.2 + plot.stepZ() * 1.2, headX, headZ, -0.9, 35,
                "psalm-02-headstone-behind");
        expectClient(context, "Expected a look from elsewhere not to count", minecraft -> !curse(minecraft).risen());

        // The foot of the grave, reading the headstone
        double footX = plot.x() + 0.5 - plot.stepX() * 1.2;
        double footZ = plot.z() + 0.5 - plot.stepZ() * 1.2;
        aimFrom(context, server, footX, FEET, footZ, headX, FEET + 0.7, headZ, 1);
        context.waitFor(minecraft -> curse(minecraft).risen(), 10);
        context.takeScreenshot(TestScreenshotOptions.of("psalm-03-name").withSize(1280, 720));

        double watchX = plot.centerX() - plot.stepX() * WATCH_FROM;
        double watchZ = plot.centerZ() - plot.stepZ() * WATCH_FROM;
        server.runCommand("tp @a " + aimedPose(watchX, FEET, watchZ, plot.centerX(), FEET + 0.4, plot.centerZ()));
        waitSince(context, 8);
        context.takeScreenshot("psalm-04-dirt-stirs");
        waitSince(context, PsalmTimeline.HAND_AT + 8);
        context.takeScreenshot("psalm-05-hands");
        waitSince(context, PsalmTimeline.SHOULDERS + 8);
        context.takeScreenshot("psalm-06-shoulders");
        waitSince(context, PsalmTimeline.STANDING - 8);
        context.takeScreenshot("psalm-07-climbing-out");
        side(context, server, plot.centerX() - plot.stepZ() * 4 - plot.stepX() * 2, plot.centerZ() + plot.stepX() * 4 - plot.stepZ() * 2,
                plot.centerX() - plot.stepX() * 0.5, plot.centerZ() - plot.stepZ() * 0.5, "psalm-08-out-side");

        double start = distance(context);
        waitSince(context, PsalmTimeline.STANDING + 12);
        context.takeScreenshot("psalm-09-walking");
        context.takeScreenshot(TestScreenshotOptions.of("psalm-09-walking-large").withSize(1280, 720));
        double later = distance(context);
        // Frozen, so the figure holds still while the stands frame it
        server.runCommand("tick freeze");
        context.waitTicks(2);
        var figure = context.computeOnClient(minecraft -> curse(minecraft).figure());
        var away = context.computeOnClient(minecraft -> curse(minecraft).figure().subtract(minecraft.player.position()).normalize());
        side(context, server, figure.x + away.x * 2.2, figure.z + away.z * 2.2, figure.x, figure.z, 0.2, 10, "psalm-09-walking-back");
        side(context, server, figure.x - away.x * 1.8 + away.z * 0.8, figure.z - away.z * 1.8 - away.x * 0.8, figure.x, figure.z, 0.3, 12,
                "psalm-09-walking-front");
        server.runCommand("tick unfreeze");
        expect(later < start - 1, "Expected it to walk toward the player, from " + start + " to " + later + " blocks away");
        expect(server.computeOnServer(PsalmClientTest::entityCount) == entitiesBefore, "Expected the server to know of no new entity");

        context.waitFor(minecraft -> curse(minecraft) == null || curse(minecraft).lunging(), 200);
        expectClient(context, "Expected it to lunge on reaching the player, not vanish before", minecraft -> curse(minecraft) != null && curse(minecraft).lunging());
        context.takeScreenshot("psalm-10-lunge");
        context.waitFor(minecraft -> curse(minecraft) == null, PsalmTimeline.LUNGE_TICKS + 5);
        context.waitTicks(2);
        context.takeScreenshot("psalm-11-gone");
        waitFor(context, server, 40, "Expected the server to let go of the grave curse once it has lunged", minecraft -> Curses.running(player(minecraft)) == null);
    }

    /**
     * A view from a hidden stand, which isn't the player looking.
     */
    private static void side(ClientGameTestContext context, TestServerContext server, double x, double z, double atX, double atZ, String name)
    {
        side(context, server, x, z, atX, atZ, 0.6, 28, name);
    }

    private static void side(ClientGameTestContext context, TestServerContext server, double x, double z, double atX, double atZ, double height, float pitch,
                             String name)
    {
        float yaw = (float) Math.toDegrees(Math.atan2(-(atX - x), atZ - z));
        server.runOnServer(minecraft ->
        {
            var stand = EntityTypes.ARMOR_STAND.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            stand.snapTo(x, FEET + height, z, yaw, pitch);
            stand.setYHeadRot(yaw);
            stand.setNoGravity(true);
            stand.setInvisible(true);
            minecraft.overworld().addFreshEntity(stand);
        });
        context.waitFor(minecraft -> stand(minecraft) != null, 20);
        context.runOnClient(minecraft -> minecraft.setCameraEntity(stand(minecraft)));
        context.waitTicks(2);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
        server.runOnServer(minecraft -> first(minecraft, EntityTypes.ARMOR_STAND).discard());
        context.waitTicks(2);
    }

    private static @Nullable ArmorStand stand(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof ArmorStand stand)
                return stand;
        return null;
    }

    private static void waitSince(ClientGameTestContext context, int ticks)
    {
        context.waitFor(minecraft -> curse(minecraft) == null || curse(minecraft).sinceLooked() >= ticks, ticks + 20);
    }

    private static double distance(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> curse(minecraft).figure().distanceTo(minecraft.player.position()));
    }

    private static int entityCount(MinecraftServer minecraft)
    {
        int count = 0;
        for (var entity : minecraft.overworld().getAllEntities())
            count++;
        return count;
    }

    private static @Nullable PsalmCurse curse(Minecraft minecraft)
    {
        return CurseDirector.active() instanceof PsalmCurse curse ? curse : null;
    }
}
