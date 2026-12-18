package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.voxelindustry.voidheart.client.curse.TitheBearer;
import net.voxelindustry.voidheart.client.curse.TitheBearers;
import net.voxelindustry.voidheart.client.curse.TitheTimeline;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The tithe falling over uneven ground in the morning sun, down a step, across a pit, up a step, over a ridge and half on a raised strip, each lane
 * captured from above and from the side for review.
 */
public class TitheTerrainClientTest implements FabricClientGameTest
{
    private static final int    GROUND = -61;
    private static final double FEET   = GROUND + 1;

    private static final int GROWN_AGE = TitheTimeline.GROWTH_END + 10;

    // Each kind of ground gets a lane of its own, running west from where the bearer stands at x 0.5
    private static final double LANE_GAP = 10;
    private static final String[] LANES  = {"down", "pit", "up", "ridge", "strip"};

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            // Morning, the sun low in the east, so the shadow falls west
            freezeTime(server, "2000");
            server.runCommand("weather clear");
            server.runCommand("gamemode creative @a");
            server.runCommand("fill -12 " + (GROUND + 1) + " -4 6 " + (GROUND + 4) + " " + (int) (LANES.length * LANE_GAP) + " air");
            for (int lane = 0; lane < LANES.length; lane++)
                carve(server, LANES[lane], laneZ(lane));
            context.waitTicks(10);
            hideGui(context, true);

            standAt(context, server, 0.5, laneZ(0));
            server.runCommand("voidheart curse trigger tithe @a");
            expectRunning(server, CurseKind.TITHE, "the tithe over uneven ground");
            waitForAge(context, GROWN_AGE);
            for (int lane = 0; lane < LANES.length; lane++)
            {
                // Half the shadow over the strip's edge
                double z = laneZ(lane) - (LANES[lane].equals("strip") ? 0.5 : 0);
                standAt(context, server, 0.5, z);
                context.waitTicks(15);
                expect(context.computeOnClient(minecraft -> bearer(minecraft).faceCount()) > 0, "Expected faces to lay the shadow on in lane " + LANES[lane]);
                String name = "tithe-terrain-" + lane + "-" + LANES[lane];
                view(context, server, 2.5, z, 5, 60, 90, name + "-above");
                view(context, server, -1.5, z + 5, 2.5, 25, 180, name + "-side");
            }
            server.runCommand("voidheart curse stop @a");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private static double laneZ(int lane)
    {
        return lane * LANE_GAP + 0.5;
    }

    /**
     * West of the bearer's spot: ground a block down, a pit two deep, ground a block up, a ridge a block high, or a strip a block high along the shadow's
     * north half.
     */
    private static void carve(TestServerContext server, String lane, double laneZ)
    {
        int z = (int) Math.floor(laneZ);
        String across = " " + (z - 2) + " ";
        String across2 = " " + (z + 2);
        switch (lane)
        {
            case "down" ->
            {
                server.runCommand("fill -8 " + GROUND + across + "-1 " + GROUND + across2 + " air");
                server.runCommand("fill -8 " + (GROUND - 1) + across + "-1 " + (GROUND - 1) + across2 + " grass_block");
            }
            case "pit" ->
            {
                server.runCommand("fill -2 " + (GROUND - 1) + across + "-2 " + GROUND + across2 + " air");
                server.runCommand("fill -2 " + (GROUND - 2) + across + "-2 " + (GROUND - 2) + across2 + " grass_block");
            }
            case "up" -> server.runCommand("fill -8 " + (GROUND + 1) + across + "-2 " + (GROUND + 1) + across2 + " grass_block");
            case "ridge" -> server.runCommand("fill -2 " + (GROUND + 1) + across + "-2 " + (GROUND + 1) + across2 + " grass_block");
            case "strip" -> server.runCommand("fill -8 " + (GROUND + 1) + " " + (z - 3) + " -1 " + (GROUND + 1) + " " + (z - 1) + " grass_block");
            default -> throw new IllegalArgumentException(lane);
        }
    }

    private static void standAt(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("tp @a " + x + " " + FEET + " " + z + " 90 55");
        context.waitTicks(3);
    }

    /**
     * A view from a hidden stand, as a witness would see the shadow, without moving the player and so the shadow.
     */
    private static void view(ClientGameTestContext context, TestServerContext server, double x, double z, double height, float pitch, float yaw, String name)
    {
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
        context.runOnClient(minecraft ->
        {
            var stand = stand(minecraft);
            stand.setYHeadRot(yaw);
            stand.yHeadRotO = yaw;
            minecraft.setCameraEntity(stand);
        });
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

    private static void waitForAge(ClientGameTestContext context, int age)
    {
        context.waitFor(minecraft -> bearer(minecraft) != null && bearer(minecraft).age() >= age, age + 100);
    }

    private static @Nullable TitheBearer bearer(Minecraft minecraft)
    {
        return minecraft.player == null ? null : TitheBearers.of(minecraft.player);
    }
}
