package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.muster.CommandingSkull;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** How a muster looks: a skull cast on its perch as its squad falls in, hooded, bared, and at the head of its column by day and at night. */
public class ConquestMusterLookClientTest implements FabricClientGameTest
{
    private static final int      Y     = FLAT_FEET;
    private static final BlockPos PERCH = new BlockPos(0, Y, 2);
    private static final Vec3     SKULL = new Vec3(0.5, Y + 2.3, 2.5);
    private static final int      WIDE  = 1280, HIGH = 720, WAIT = 1200;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, true);
                casting(context, server);
                leaving(context, server);
                marching(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void casting(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, Y, 6.5, 0.5, Y + 1.6, 0);
        context.waitTicks(5);
        server.runCommand("execute as @a at @s run voidheart conquest muster raise 8 medium flesh claws+horns+legs beast");
        for (int pieces : new int[] {2, 5, 7})
        {
            waitFor(context, server, WAIT, "The skull should come to " + pieces + " pieces", minecraft -> skull(minecraft) instanceof CommandingSkull skull && skull.pieces() >= pieces);
            server.runCommand("tick freeze");
            look(context, server, new Vec3(2, 0.3, 1.8), SKULL, "muster-cast-" + pieces);
            server.runCommand("tick unfreeze");
        }
        context.waitTicks(60);
        look(context, server, new Vec3(1.4, 0.2, 1.6), SKULL, "muster-hooded-front");
        look(context, server, new Vec3(-1.6, 0.4, -1.4), SKULL, "muster-hooded-back");
        look(context, server, new Vec3(-2.6, 0, 2.2), SKULL.subtract(0, 1, 0), "muster-perch");
        look(context, server, new Vec3(9, 5, 9), new Vec3(0.5, Y + 1, 5), "muster-ranks");
    }

    private static void leaving(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, Y, 14.5, 0.5, Y + 1.6, 40);
        context.waitTicks(5);
        server.runCommand("execute as @a at @s run voidheart conquest muster road 60");
        look(context, server, new Vec3(2.2, 0.4, 2.4), SKULL, "muster-before-leaving");
        waitFor(context, server, WAIT, "The hood should come off", minecraft -> minecraft.overworld().getBlockEntity(PERCH) instanceof PerchTile perch && !perch.hooded());
        for (int moment = 0; moment < 5; moment++)
        {
            context.takeScreenshot(TestScreenshotOptions.of("muster-bares-" + moment).withSize(WIDE, HIGH));
            context.waitTicks(4);
        }
        look(context, server, new Vec3(6, 1.5, 9), new Vec3(0.5, Y + 1.5, 5), "muster-presents");
    }

    private static void marching(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, WAIT, "The column should march out", minecraft -> skull(minecraft) instanceof CommandingSkull skull && skull.getZ() > 24);
        beside(context, server, new Vec3(1.6, 0.3, 2.4), 0.3, "muster-lead-front");
        beside(context, server, new Vec3(2.2, 0.3, 0.3), 0.1, "muster-lead-side");
        beside(context, server, new Vec3(-1.6, 0.6, -1.8), 0.1, "muster-lead-back");
        beside(context, server, new Vec3(9, 2, 4), -0.8, "muster-column");
        beside(context, server, new Vec3(3, -1.2, 8), -0.6, "muster-column-head");
        freezeTime(server, "midnight");
        context.waitTicks(10);
        beside(context, server, new Vec3(1.6, 0.3, 2.4), 0.3, "muster-lead-night");
        beside(context, server, new Vec3(7, 0, 6), -0.8, "muster-column-night");
        freezeTime(server, "noon");
        waitFor(context, server, WAIT * 2, "It should come to the last mark", minecraft -> skull(minecraft) instanceof CommandingSkull skull && skull.getZ() > 61.4);
        beside(context, server, new Vec3(6, 1, 5), -0.8, "muster-end");
        look(context, server, new Vec3(1.4, 0.4, 1.2), new Vec3(0.5, Y, 38.5), "muster-waymark");
        look(context, server, new Vec3(0.2, 2.6, 0.2), new Vec3(0.5, Y, 38.5), "muster-waymark-above");
    }

    private static void beside(ClientGameTestContext context, TestServerContext server, Vec3 off, double up, String name)
    {
        server.runCommand("tick freeze");
        var at = server.computeOnServer(minecraft -> skull(minecraft).position());
        look(context, server, off, at.add(0, up, 0), name);
        server.runCommand("tick unfreeze");
        context.waitTicks(2);
    }

    /** Pictures a point from off to one side of it, the eye rather than the feet standing there. */
    private static void look(ClientGameTestContext context, TestServerContext server, Vec3 off, Vec3 at, String name)
    {
        var eye = at.add(off);
        aimFrom(context, server, eye.x, eye.y - 1.62, eye.z, at.x, at.y, at.z, 4);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDE, HIGH));
    }

    private static @Nullable CommandingSkull skull(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(CommandingSkull.class, new AABB(PERCH).inflate(128)).stream().findFirst().orElse(null);
    }
}
