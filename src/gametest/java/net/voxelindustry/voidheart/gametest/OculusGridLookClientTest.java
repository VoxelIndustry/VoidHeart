package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.render.oculus.OculusGridLayer;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.content.oculus.OculusView;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.ClientSettings;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.restoreClient;

/**
 * Captures the grid layer of a table on two networks, for review: one laid flat over the ground, branching through a hub and a lantern, and one
 * climbing pillars to three heights and coming back down through a lantern. Ravenous Engines stand where energy is given and Void Furnaces where it
 * is drawn, both idle, while the test offers and draws at their blocks as they would.
 */
public class OculusGridLookClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

    // The flat network, around the origin
    private static final BlockPos FLAT_TABLE = new BlockPos(15, Y, 5);

    // The climbing network, 200 blocks east
    private static final int      CLIMB_X     = 200;
    private static final BlockPos CLIMB_TABLE = new BlockPos(CLIMB_X + 10, Y, 5);

    private static final Map<BlockPos, Long> OFFERS = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> ASKS   = new ConcurrentHashMap<>();
    private static volatile ServerLevel fixture;
    private static boolean hooked;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        hook();
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server);
            }
            finally
            {
                server.runOnServer(minecraft ->
                {
                    OFFERS.clear();
                    ASKS.clear();
                    fixture = null;
                });
                server.runCommand("forceload remove all");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        {
            server.runOnServer(minecraft -> fixture = minecraft.overworld());
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            server.runCommand("forceload add -48 -48 80 64");
            server.runCommand("forceload add " + (CLIMB_X - 48) + " -48 " + (CLIMB_X + 80) + " 64");
            server.runCommand("execute as @a run voidheart research grant voidheart:current_sight");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(20);

            buildFlat(server);
            buildClimb(server);
            context.waitTicks(20);

            hideGui(context, true);
            // The junction's branch north to its furnace, and the arc climbing from the first pillar to the second
            capture(context, server, FLAT_TABLE, "flat", 115, new BlockPos(16, Y + 1, 0), new BlockPos(16, Y + 1, -16));
            capture(context, server, CLIMB_TABLE, "climb", 110, climb(12, 3, 0), climb(22, 6, 8));
        }
    }

    /**
     * Engines on either side of a medium hub, which arcs east to a junction. From there one branch runs north to a furnace, one south-east to another,
     * and one east through a lantern to a small pylon and a third furnace.
     */
    private static void buildFlat(TestServerContext server)
    {
        pylon(server, new BlockPos(0, Y, 0), "medium");
        pylon(server, new BlockPos(16, Y, 0), "medium");
        pylon(server, new BlockPos(16, Y, -16), "medium");
        pylon(server, new BlockPos(28, Y, 14), "medium");
        server.runCommand("setblock 34 " + Y + " 0 voidheart:azurium_lantern");
        pylon(server, new BlockPos(50, Y, 0), "small");

        source(server, new BlockPos(-4, Y, -3), 70);
        source(server, new BlockPos(3, Y, -4), 70);
        machine(server, new BlockPos(18, Y, -19), 30);
        machine(server, new BlockPos(52, Y, 3), 45);
        machine(server, new BlockPos(30, Y, 17), 25);
        land(server);

        table(server, FLAT_TABLE);
    }

    /**
     * A stepped hill south of the network with a pylon and a furnace on it, and a pond by the hub, so the bare land has contours and water to show.
     */
    private static void land(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var pos = new BlockPos.MutableBlockPos();
            for (int x = 10; x <= 46; x++)
                for (int z = 18; z <= 42; z++)
                    for (int y = 0; y < hill(x, z); y++)
                        level.setBlockAndUpdate(pos.set(x, Y + y, z), Blocks.STONE.defaultBlockState());
            for (int x = -10; x <= -2; x++)
            {
                for (int z = 4; z <= 12; z++)
                {
                    if (Math.hypot(x + 6, z - 8) > 3.5)
                        continue;
                    level.setBlockAndUpdate(pos.set(x, Y - 1, z), Blocks.WATER.defaultBlockState());
                    level.setBlockAndUpdate(pos.set(x, Y - 2, z), Blocks.WATER.defaultBlockState());
                }
            }
        });
        pylon(server, new BlockPos(HILL_X, Y + hill(HILL_X, HILL_Z), HILL_Z), "medium");
        machine(server, new BlockPos(HILL_X + 3, Y + hill(HILL_X + 3, HILL_Z), HILL_Z), 15);
    }

    private static final int HILL_X = 28;
    private static final int HILL_Z = 30;

    /**
     * How many blocks the hill rises at a column.
     */
    private static int hill(int x, int z)
    {
        return Math.max(0, (int) Math.round(6 - Math.hypot((x - HILL_X) / 1.4, z - HILL_Z) * 0.5));
    }

    /**
     * Engines on the ground by a medium pylon, which arcs up to pylons on pillars at three heights. A furnace draws at the foot of the first pillar,
     * one on a ledge beside the second and one beside the top, and a lantern on a low pillar carries the current back down to a small pylon and a
     * furnace on the ground.
     */
    private static void buildClimb(TestServerContext server)
    {
        pylon(server, climb(0, 0, 0), "medium");
        pillarPylon(server, climb(12, 2, 0), "medium");
        pillarPylon(server, climb(22, 5, 8), "medium");
        pillarPylon(server, climb(12, 8, 18), "medium");
        column(server, climb(32, 3, 10));
        server.runCommand("setblock " + at(climb(32, 3, 10)) + " voidheart:azurium_lantern");
        pylon(server, climb(44, 0, 10), "small");

        source(server, climb(-3, 0, -3), 80);
        source(server, climb(2, 0, -4), 80);
        machine(server, climb(14, 0, 2), 20);
        column(server, climb(23, 5, 5));
        machine(server, climb(23, 5, 5), 30);
        column(server, climb(10, 8, 19));
        machine(server, climb(10, 8, 19), 25);
        machine(server, climb(46, 0, 12), 35);

        table(server, CLIMB_TABLE);
    }

    private static void capture(ClientGameTestContext context, TestServerContext server, BlockPos corner, String name, int drawn, BlockPos gazedFrom,
            BlockPos gazedTo)
    {
        var anchor = server.computeOnServer(minecraft -> OculusTableStructure.footprint(minecraft.overworld(), corner).orElseThrow().anchor());
        double centerX = corner.getX() + 3, centerZ = corner.getZ() + 3;
        double top = Y + 1.3;
        // Only a player standing near a table is told what it shows
        aimFrom(context, server, centerX, Y + 5.2, centerZ + 1.2, centerX, top, centerZ - 0.2, 10);
        context.waitFor(minecraft ->
        {
            var layer = OculusGridLayer.layer(anchor);
            return layer != null && layer.ends().stream().mapToLong(end -> end.taken()).sum() >= drawn - 3;
        }, 400);
        var layer = context.computeOnClient(minecraft -> OculusGridLayer.layer(anchor));
        expect(layer.ends().stream().mapToLong(end -> end.taken()).sum() <= drawn + 3, "The " + name + " network should draw about " + drawn + ", got " + layer.ends());

        aimFrom(context, server, centerX, Y + 3.6, centerZ + 1.4, centerX, top, centerZ - 0.1, 40);
        shoot(context, name + "-above");
        gaze(context, server, anchor, layer, name, gazedFrom, gazedTo, centerX, centerZ);
        readouts(context, server, anchor, layer, name);
        aimFrom(context, server, centerX, Y + 2.2, centerZ + 4.6, centerX, top + 0.2, centerZ, 10);
        shoot(context, name + "-south");
        aimFrom(context, server, centerX + 4.8, Y + 1.6, centerZ + 0.5, centerX, top + 0.3, centerZ, 10);
        shoot(context, name + "-east");
        aimFrom(context, server, centerX - 3.4, Y + 2.0, centerZ - 3.6, centerX, top + 0.3, centerZ, 10);
        shoot(context, name + "-northwest");
        // The land itself, seen from high over the network
        aimFrom(context, server, centerX + 6, Y + 40, centerZ + 30, centerX + 6, Y, centerZ - 6, 20);
        shoot(context, name + "-world");
    }

    /**
     * Looks along the middle of one arc from close by, and checks that it, and only it, is the one labelled.
     */
    private static void gaze(ClientGameTestContext context, TestServerContext server, BlockPos anchor,
            net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads.Layer layer, String name, BlockPos from, BlockPos to, double centerX,
            double centerZ)
    {
        var a = context.computeOnClient(minecraft -> OculusGridLayer.shownAt(anchor, from));
        var b = context.computeOnClient(minecraft -> OculusGridLayer.shownAt(anchor, to));
        expect(a != null && b != null, "Both ends of the " + name + " arc should be in the hologram");
        var middle = a.lerp(b, 0.5);
        aimFrom(context, server, middle.x + 0.6, middle.y + 0.9, middle.z + 1.6, middle.x, middle.y, middle.z, 10);
        var gazed = context.computeOnClient(minecraft -> OculusGridLayer.gazed());
        expect(gazed != null && gazed.startsWith("link:"), "Looking at the " + name + " arc should label it, got " + gazed);
        var link = layer.links().get(Integer.parseInt(gazed.substring("link:".length())));
        var ends = java.util.Set.of(layer.nodes().get(link.from()).bundle(), layer.nodes().get(link.to()).bundle());
        expect(ends.equals(java.util.Set.of(from, to)), "The " + name + " gaze should rest on the arc between " + from + " and " + to + ", got " + ends);
        shoot(context, name + "-gaze");

        // Looking up off the table labels nothing
        aimFrom(context, server, middle.x + 0.6, middle.y + 0.9, middle.z + 1.6, middle.x + 0.6, middle.y + 20, middle.z + 1.6, 5);
        expect(context.computeOnClient(minecraft -> OculusGridLayer.gazed()) == null, "Looking away should label nothing");
    }

    /**
     * Rests the eye on a pylon and on each kind of end, from low beside the table, so the table's own land stands before some of them.
     */
    private static void readouts(ClientGameTestContext context, TestServerContext server, BlockPos anchor,
            net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads.Layer layer, String name)
    {
        boolean pylonRead = false;
        for (int i = 0; i < layer.nodes().size() && !pylonRead; i++)
        {
            var node = layer.nodes().get(i);
            if (!node.lantern())
                pylonRead = readout(context, server, node.bundle(), context.computeOnClient(minecraft -> OculusGridLayer.shownAt(anchor, node.bundle())),
                        "node:" + i, name + "-readout-pylon");
        }
        expect(pylonRead, "The " + name + " hologram should show a pylon to read");
        var shown = new java.util.ArrayList<String>();
        for (int i = 0; i < layer.ends().size(); i++)
        {
            var end = layer.ends().get(i);
            if (!shown.contains(end.kind().name())
                    && readout(context, server, end.pos(), context.computeOnClient(minecraft -> OculusGridLayer.endShownAt(anchor, end.pos())), "end:" + i,
                    name + "-readout-" + end.kind().name().toLowerCase(java.util.Locale.ROOT)))
                shown.add(end.kind().name());
        }
        expect(!shown.isEmpty(), "The " + name + " hologram should show an end to read");
    }

    /**
     * Reads one glyph if the hologram shows it, checking that it, and nothing beside it, is the one labelled.
     */
    private static boolean readout(ClientGameTestContext context, TestServerContext server, BlockPos at,
            net.minecraft.world.phys.@org.jspecify.annotations.Nullable Vec3 point, String expected, String shot)
    {
        if (point == null)
            return false;
        aimFrom(context, server, point.x - 0.9, point.y + 0.25, point.z + 1.1, point.x, point.y, point.z, 10);
        var gazed = context.computeOnClient(minecraft -> OculusGridLayer.gazed());
        expect(expected.equals(gazed), "Looking at " + at + " should label " + expected + ", got " + gazed);
        shoot(context, shot);
        return true;
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("oculus-grid-" + name).withSize(1920, 1080));
    }

    private static BlockPos climb(int x, int height, int z)
    {
        return new BlockPos(CLIMB_X + x, Y + height, z);
    }

    private static void table(TestServerContext server, BlockPos corner)
    {
        server.runCommand("fill " + at(corner) + " " + at(corner.offset(5, 0, 5)) + " voidheart:oculus_table");
        server.runOnServer(minecraft ->
        {
            var id = player(minecraft).getUUID();
            for (var pos : OculusTableStructure.collect(minecraft.overworld(), corner))
                OculusTableStructure.getTile(minecraft.overworld(), pos).setOwner(Optional.of(id));
            // 1:12, wide enough for the whole network and tall enough for its highest pylon
            OculusTableStructure.updateView(minecraft.overworld(), corner, view -> view.zoomIn().zoomIn().zoomIn().toggleGrid());
        });
    }

    private static void source(TestServerContext server, BlockPos pos, long rate)
    {
        server.runCommand("setblock " + at(pos) + " voidheart:ravenous_engine[part=maw]");
        server.runCommand("setblock " + at(pos.above()) + " voidheart:ravenous_engine[part=chamber]");
        server.runOnServer(minecraft -> OFFERS.put(pos, rate));
    }

    private static void machine(TestServerContext server, BlockPos pos, long rate)
    {
        server.runCommand("setblock " + at(pos) + " voidheart:void_furnace");
        server.runOnServer(minecraft -> ASKS.put(pos, rate));
    }

    private static void pylon(TestServerContext server, BlockPos pos, String bundle)
    {
        server.runCommand("setblock " + at(pos) + " voidheart:azurium_pylon");
        server.runCommand("setblock " + at(pos.above()) + " voidheart:" + bundle + "_azurium_bundle[facing=up]");
    }

    /**
     * A stone column from the ground up to just under the position.
     */
    private static void column(TestServerContext server, BlockPos top)
    {
        if (top.getY() > Y)
            server.runCommand("fill " + top.getX() + " " + Y + " " + top.getZ() + " " + at(top.below()) + " minecraft:polished_deepslate");
    }

    private static void pillarPylon(TestServerContext server, BlockPos pos, String bundle)
    {
        column(server, pos);
        pylon(server, pos, bundle);
    }

    private static void hook()
    {
        if (hooked)
            return;
        hooked = true;
        // Only the fixture's own level, so nothing left over reaches a later test's world
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level != fixture)
                return;
            OFFERS.forEach((pos, amount) -> VoidEnergy.offer(level, pos, amount));
            ASKS.forEach((pos, amount) -> VoidEnergy.draw(level, pos, amount));
        });
    }

    private static String at(BlockPos pos)
    {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
