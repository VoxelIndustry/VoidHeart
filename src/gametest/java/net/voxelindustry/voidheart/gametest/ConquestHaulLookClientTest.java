package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Takes pictures of a world hauled in, on the table it was fought over and through the portal it was won by, from the chains' throw to what they leave. */
public class ConquestHaulLookClientTest implements FabricClientGameTest
{
    private static final int      Y       = FLAT_FEET;
    private static final int      WIDE    = 1280, HIGH = 720, WAIT = 1200;
    private static final Vec3     MIDDLE  = new Vec3(1, Y + 2.3, 6.5);
    private static final BlockPos CORE    = new BlockPos(3, Y + 2, 6);
    private static final BlockPos TABLE   = new BlockPos(0, Y, -8);
    private static final BlockPos ANCHOR  = TABLE.offset(-1, 0, -1);
    private static final double   TABLE_Z = TABLE.getZ() + 0.5;
    private static final int[]    MOMENTS = { 5, 14, 30, 62, 91, 110, 150, 176 };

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
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, true);
                table(server);
                won(context, server, "verdant holy");
                overTable(context, server);
                won(context, server, "verdant feudal");
                throughPortal(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void table(TestServerContext server)
    {
        server.runCommand("fill -5 " + FLAT_GROUND + " -13 5 " + FLAT_GROUND + " -4 voidheart:voidstone_bricks");
        server.runCommand("fill -1 " + Y + " -9 1 " + Y + " -7 voidheart:oculus_table");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
            player.getInventory().setSelectedSlot(0);
            useOn(player, TABLE);
            player.getInventory().setItem(0, ItemStack.EMPTY);
        });
    }

    private static void won(ClientGameTestContext context, TestServerContext server, String land)
    {
        if (server.computeOnServer(minecraft -> minecraft.overworld().getBlockEntity(CORE) == null))
            portal(context, server, "build");
        portal(context, server, "give " + land);
        portal(context, server, "fill");
        portal(context, server, "cross 4 medium flesh claws biped");
        context.waitTicks(20);
        portal(context, server, "steep 100");
        context.waitTicks(160);
        portal(context, server, "haul");
        for (int tries = 0; !server.computeOnServer(ConquestHaulLookClientTest::emptied); tries++)
        {
            expect(tries < 60, "The chains should go out once the hold has room");
            context.waitTicks(4);
        }
        waitForClient(context, WAIT, "The land won should be shown", minecraft -> WarTables.describe(ANCHOR).contains("land shown") && GateDoors.describe(CORE).contains("quads"));
    }

    /** Takes what its land pays out of the hold, which it would fill, until the chains go out. */
    private static boolean emptied(MinecraftServer minecraft)
    {
        ((ConquestCoreTile) minecraft.overworld().getBlockEntity(CORE)).clearContent();
        return Wars.of(player(minecraft).getUUID()).haul().begun();
    }

    private static void overTable(ClientGameTestContext context, TestServerContext server)
    {
        for (int moment : MOMENTS)
        {
            to(context, server, moment);
            over(context, server, "table-" + named(moment));
            if (moment == 62 || moment == 150)
            {
                aimFrom(context, server, 0.5, Y, TABLE_Z + 3.4, 0.5, Y + 1.1, TABLE_Z, 3);
                shot(context, "table-" + named(moment) + "-level");
                aimFrom(context, server, 1.6, Y + 0.2, TABLE_Z + 1.3, 0.3, Y + 1, TABLE_Z, 3);
                shot(context, "table-" + named(moment) + "-near");
            }
        }
        over(context, server, "table-gives-before");
        for (int step = 0; step < 40; step++)
        {
            double pulled = context.computeOnClient(minecraft -> WarTables.pulled(ANCHOR));
            if (pulled > 180 && pulled < 181.5)
                shot(context, "table-gives-%.2f".formatted(pulled).replace('.', '-'));
            context.waitTicks(2);
        }
        over(context, server, "table-after");
        context.waitTicks(140);
        over(context, server, "table-after-late");
        context.waitTicks(440);
        over(context, server, "table-over");
    }

    private static void throughPortal(ClientGameTestContext context, TestServerContext server)
    {
        for (int moment : MOMENTS)
        {
            to(context, server, moment);
            look(context, server, new Vec3(0.6, 0, -6), "portal-" + named(moment));
            VoidHeart.LOGGER.info("CONQUEST portal " + context.computeOnClient(minecraft -> GateDoors.describe(CORE)));
            if (moment == 110)
                costs(context, server);
        }
        for (int shard = 0; shard < 8; shard++)
        {
            context.waitTicks(20);
            shot(context, "portal-gives-" + shard);
        }
        context.waitTicks(200);
        look(context, server, new Vec3(0.6, 0, -6), "portal-after");
    }

    private static void costs(ClientGameTestContext context, TestServerContext server)
    {
        look(context, server, new Vec3(1, 0, -1.6), "portal-close");
        double close = frame(context);
        shot(context, "portal-close-after");
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ facing ~ ~1.6 ~-20");
        VoidHeart.LOGGER.info("CONQUEST COST " + close + " ms a frame close up, " + frame(context) + " ms with it behind, at " + context.computeOnClient(minecraft -> WarTables.pulled(ANCHOR)));
    }

    /** What a frame costs in real milliseconds. */
    private static double frame(ClientGameTestContext context)
    {
        context.waitTicks(10);
        long start = System.nanoTime();
        context.waitTicks(100);
        return Math.round((System.nanoTime() - start) / 1e6) / 100D;
    }

    private static String named(int moment)
    {
        return "%03d".formatted(moment);
    }

    /** Brings the haul on to a second and waits for both to show it. */
    private static void to(ClientGameTestContext context, TestServerContext server, int second)
    {
        portal(context, server, "haul " + second);
        waitForClient(context, WAIT, "The haul should be shown at " + second, minecraft -> WarTables.pulled(ANCHOR) >= second);
    }

    private static void over(ClientGameTestContext context, TestServerContext server, String name)
    {
        aimFrom(context, server, 0.5, Y + 0.75, TABLE_Z + 2.5, 0.5, Y + 0.9, TABLE_Z, 3);
        shot(context, name);
    }

    private static void portal(ClientGameTestContext context, TestServerContext server, String what)
    {
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.6, 10);
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal " + what);
        context.waitTicks(2);
    }

    private static void look(ClientGameTestContext context, TestServerContext server, Vec3 off, String name)
    {
        var eye = MIDDLE.add(off);
        aimFrom(context, server, eye.x, eye.y - 1.62, eye.z, MIDDLE.x, MIDDLE.y, MIDDLE.z, 4);
        shot(context, name);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        VoidHeart.LOGGER.info("CONQUEST haul " + name + " at " + context.computeOnClient(minecraft -> WarTables.pulled(ANCHOR)));
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDE, HIGH));
    }
}
