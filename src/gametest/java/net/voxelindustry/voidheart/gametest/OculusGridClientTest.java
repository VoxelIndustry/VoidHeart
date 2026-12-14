package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.client.render.oculus.OculusGridLayer;
import net.voxelindustry.voidheart.client.render.oculus.OculusRenderer;
import net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusSight;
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
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A table standing in the first pylon's field of a chain that runs on through a lantern to a far pylon, with a source at its head and a machine at
 * its tail. Its owner learns Sight Along the Current: the table then sees around every pylon and lantern of the chain, but not a pylon standing apart,
 * and its grid layer shows what runs where.
 */
public class OculusGridClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

    private static final BlockPos P0      = new BlockPos(0, Y, 0);
    private static final BlockPos P1      = new BlockPos(11, Y, 0);
    private static final BlockPos P2      = new BlockPos(22, Y, 0);
    private static final BlockPos LANTERN = new BlockPos(38, Y, 0);
    private static final BlockPos P3      = new BlockPos(52, Y, 0);
    private static final BlockPos APART   = new BlockPos(120, Y, 0);
    private static final BlockPos SOURCE  = new BlockPos(-2, Y, -2);
    private static final BlockPos MACHINE = new BlockPos(54, Y, 2);
    /**
     * A 5x5 table south of the first pylon, its north row inside that pylon's field.
     */
    private static final BlockPos TABLE   = new BlockPos(-3, Y, 3);
    private static final long     RATE    = 40;

    private static final Map<BlockPos, Long> OFFERS = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> ASKS   = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> DRAWN  = new ConcurrentHashMap<>();
    /**
     * Where the strip of buttons stands for a player south of the table's middle column: on the south edge of its middle cell, raised over the table.
     */
    private static final double PANEL_X = TABLE.getX() + 2.5;
    private static final double PANEL_Y = Y + 0.5 + 0.5;
    private static final double PANEL_Z = TABLE.getZ() + 5 + 0.2;
    /**
     * The grid button, last of six 0.22 wide with 0.04 between, from the strip's middle.
     */
    private static final double GRID_OFFSET = -(6 * 0.22 + 5 * 0.04) / 2 + 5 * 0.26 + 0.11;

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
                run(context, world, server);
            }
            finally
            {
                server.runOnServer(minecraft ->
                {
                    OFFERS.clear();
                    ASKS.clear();
                    DRAWN.clear();
                    fixture = null;
                });
                server.runCommand("forceload remove all");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        {
            server.runOnServer(minecraft -> fixture = minecraft.overworld());
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            server.runCommand("forceload add -16 -16 136 16");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(20);

            pylon(server, P0);
            pylon(server, P1);
            pylon(server, P2);
            server.runCommand("setblock " + at(LANTERN) + " voidheart:azurium_lantern");
            pylon(server, P3);
            pylon(server, APART);
            server.runCommand("setblock " + at(SOURCE) + " voidheart:voidstone_chiseled");
            server.runCommand("setblock " + at(MACHINE) + " voidheart:voidstone_chiseled");
            server.runCommand("fill " + at(TABLE) + " " + at(TABLE.offset(4, 0, 4)) + " voidheart:oculus_table");
            context.waitTicks(10);
            // Owned by the player, as a table they placed would be
            server.runOnServer(minecraft ->
            {
                var id = player(minecraft).getUUID();
                for (var pos : OculusTableStructure.collect(minecraft.overworld(), TABLE))
                    OculusTableStructure.getTile(minecraft.overworld(), pos).setOwner(Optional.of(id));
                // 1:24, so the whole chain fits on the table
                OculusTableStructure.updateView(minecraft.overworld(), TABLE, OculusView::zoomIn);
            });
            context.waitTicks(60);

            var unknown = sight(server);
            expect(!unknown.network(), "Before the research the table should see through no network");
            expect(!seesAround(unknown, P3.above()), "Before the research the far pylon should be out of sight");

            server.runCommand("execute as @a run voidheart research grant voidheart:current_sight");
            context.waitTicks(10);
            var known = sight(server);
            expect(known.network(), "Once its owner knows Sight Along the Current, the table should see through the chain");
            expect(seesAround(known, P1.above()) && seesAround(known, P2.above()) && seesAround(known, P3.above()),
                    "The table should see around every pylon of the chain, got " + known.sources());
            expect(seesAround(known, LANTERN), "The table should see around the lantern of the chain");
            expect(!seesAround(known, APART.above()), "A pylon standing apart is no part of the network");
            expect(known.resolutionAt(MACHINE.getX() + 0.5, MACHINE.getZ() + 0.5) != OculusSight.Resolution.UNSEEN,
                    "The machine in the far pylon's field should be in sight");

            var anchor = server.computeOnServer(minecraft -> OculusTableStructure.footprint(minecraft.overworld(), TABLE).orElseThrow().anchor());
            context.waitFor(minecraft -> OculusRenderer.sight(anchor).map(OculusSight::network).orElse(false), 200);

            server.runOnServer(minecraft ->
            {
                OFFERS.put(SOURCE, RATE);
                ASKS.put(MACHINE, RATE);
            });
            context.waitTicks(20);
            server.runOnServer(minecraft -> DRAWN.clear());
            context.waitTicks(20);
            long drawn = server.computeOnServer(minecraft -> DRAWN.getOrDefault(MACHINE, 0L));
            expect(drawn >= RATE * 18, "The machine should draw about " + RATE + " a tick across the chain, drew " + drawn + " in 20 ticks");

            // Laid on by the table's own button, as a player would
            aimFrom(context, server, PANEL_X, Y, PANEL_Z + 2.3, PANEL_X + GRID_OFFSET, PANEL_Y, PANEL_Z, 10);
            context.getInput().pressKey(options -> options.keyUse);
            world.getConnection().waitForServerboundPackets();
            waitFor(context, server, 40, "The grid button should lay the current over the table", minecraft -> gridShown(minecraft.overworld()));
            context.waitFor(minecraft ->
            {
                var layer = OculusGridLayer.layer(anchor);
                return layer != null && layer.links().stream().allMatch(link -> link.flow() > 0) && layer.ends().size() >= 2;
            }, 200);
            checkLayer(context.computeOnClient(minecraft -> OculusGridLayer.layer(anchor)));

            hideGui(context, true);
            double centerX = TABLE.getX() + 2.5, centerZ = TABLE.getZ() + 2.5;
            double top = Y + 1.2;
            aimFrom(context, server, centerX, Y + 2.2, centerZ + 5, centerX, top, centerZ, 20);
            context.takeScreenshot("oculus-grid-south");
            aimFrom(context, server, centerX + 0.4, Y + 4, centerZ + 0.8, centerX + 0.4, top, centerZ - 0.4, 10);
            context.takeScreenshot("oculus-grid-above");
            aimFrom(context, server, centerX, Y + 2.2, centerZ - 5, centerX, top, centerZ, 10);
            context.takeScreenshot("oculus-grid-north");
            // Close over the chain, which runs east from the table's middle a little north of it
            double chainZ = centerZ + (P0.getZ() + 0.5 - centerZ) / 24;
            aimFrom(context, server, centerX + 1.1, Y + 2.6, chainZ + 0.9, centerX + 1.1, top, chainZ, 10);
            context.takeScreenshot("oculus-grid-close");

            server.runCommand("tick freeze");
            for (int step = 0; step < 6; step++)
            {
                aimFrom(context, server, centerX + 1.5 + step * 0.06, Y + 2.4, centerZ + 3 + step * 0.05, centerX + 1.5, top, centerZ - 0.5, 2);
                context.takeScreenshot("oculus-grid-sweep-" + step);
            }
            server.runCommand("tick unfreeze");

            server.runOnServer(minecraft ->
            {
                OFFERS.clear();
                ASKS.clear();
            });
            context.waitFor(minecraft ->
            {
                var layer = OculusGridLayer.layer(anchor);
                return layer != null && layer.links().size() == 4 && layer.links().stream().allMatch(link -> link.flow() == 0);
            }, 200);
            var idle = context.computeOnClient(minecraft -> OculusGridLayer.layer(anchor));
            expect(idle.links().size() == 4 && idle.links().stream().allMatch(link -> link.flow() == 0),
                    "With nothing moving, the layer should keep the chain's four arcs idle, got " + idle.links());
            aimFrom(context, server, centerX, Y + 2.2, centerZ + 5, centerX, top, centerZ, 10);
            context.takeScreenshot("oculus-grid-idle");
        }
    }

    private static boolean gridShown(ServerLevel level)
    {
        var tile = OculusTableStructure.getTile(level, TABLE);
        return tile != null && tile.getView().grid();
    }

    private static void checkLayer(OculusGridPayloads.Layer layer)
    {
        expect(layer.nodes().size() == 5, "The layer should hold the four pylons and the lantern of the chain, got " + layer.nodes().size());
        expect(layer.nodes().stream().filter(OculusGridPayloads.Node::lantern).count() == 1, "One node of the layer should be the lantern");
        expect(layer.links().size() == 4, "The chain should have four arcs, got " + layer.links());
        for (var link : layer.links())
            expect(Math.abs(link.flow() - RATE) <= 2, "Each arc should carry about " + RATE + " toward the machine, got " + link);
        var source = layer.ends().stream().filter(end -> end.pos().equals(SOURCE)).findFirst();
        var machine = layer.ends().stream().filter(end -> end.pos().equals(MACHINE)).findFirst();
        expect(source.isPresent() && source.get().kind() == OculusGridPayloads.Kind.SOURCE && Math.abs(source.get().given() - RATE) <= 2,
                "The source should show what it gives, got " + source);
        expect(machine.isPresent() && machine.get().kind() == OculusGridPayloads.Kind.MACHINE && Math.abs(machine.get().taken() - RATE) <= 2,
                "The machine should show what it takes, got " + machine);
    }

    private static OculusSight sight(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> OculusSight.of(minecraft.overworld(), TABLE));
    }

    private static boolean seesAround(OculusSight sight, BlockPos pos)
    {
        return sight.sources().stream().anyMatch(source -> source.pos().equals(pos) && source.lowRange() > 0);
    }

    /**
     * Offers and draws after everything else in the overworld ticked, as a source and machine block entity would.
     */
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
            ASKS.forEach((pos, amount) -> DRAWN.merge(pos, VoidEnergy.draw(level, pos, amount), Long::sum));
        });
    }

    private static void pylon(TestServerContext server, BlockPos pos)
    {
        server.runCommand("setblock " + at(pos) + " voidheart:azurium_pylon");
        server.runCommand("setblock " + at(pos.above()) + " voidheart:small_azurium_bundle[facing=up]");
    }

    private static String at(BlockPos pos)
    {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
