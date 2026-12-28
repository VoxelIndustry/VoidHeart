package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.glebe.GlebeOutlineRender;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.SickleSight;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Looking at a glebe with the sickle in hand outlines it, its sports and where it meets a rival; without the sickle, or looking away, nothing shows. A
 * mate's glebe beside it is no rival. A creeper is outlined on its wall, a stalk round its foot and a root over its ground.
 */
public class GlebeSickleSightClientTest implements FabricClientGameTest
{
    private static final int  GROUND = FLAT_GROUND;
    private static final int  CELL   = FLAT_FEET;
    private static final UUID OTHER  = new UUID(7, 8);

    private static final int CREEPER_X = 40;
    private static final int STALK_X   = 52;
    private static final int ROOT_X    = 64;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                hideGui(context, true);
                carpet(context, server);
                habits(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void carpet(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, CELL + 6, -8.5);
        context.waitTicks(10);
        server.runCommand("fill -10 " + CELL + " -8 12 " + (CELL + 6) + " 8 air");
        server.runCommand("fill -10 " + GROUND + " -8 12 " + GROUND + " 8 smooth_stone");
        server.runCommand("fill -5 " + GROUND + " -3 6 " + GROUND + " 3 grass_block");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            state.plant(level, Genome.pure(Allele.LIGHT, Allele.GLOW, Allele.HOLDS, Allele.WILD), new BlockPos(-3, CELL, 0), player(minecraft).getUUID());
            state.plant(level, Genome.pure(Allele.LIGHT, Allele.FRUIT, Allele.HOLDS, Allele.FIXED), new BlockPos(4, CELL, 0), OTHER);
        });
        int grown = 0;
        while (sports(server) < 3 && grown < 18000)
        {
            server.runCommand("voidheart glebe grow 300");
            context.waitTicks(1);
            grown += 300;
        }
        System.out.println("[SickleSight] " + sports(server) + " cells of sports after " + grown + " steps");
        expect(sports(server) > 0, "no sport came up in " + grown + " steps");

        var looked = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : BlockPos.betweenClosed(-5, CELL, -3, 1, CELL, 3))
                if (player(minecraft).getUUID().equals(GlebeState.get(level).ownerOf(GlebeState.get(level).glebe().lineageAt(pos.asLong()))))
                    return pos.immutable();
            throw new AssertionError("the player's glebe is gone");
        });
        aimFrom(context, server, -0.5, CELL + 4.5, -6.5, looked.getX() + 0.5, CELL, looked.getZ() + 0.5);
        context.waitTicks(20);
        expect(edges(context) == 0, "a glebe was outlined with no sickle in hand");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE)));
        waitForClient(context, 60, "the glebe looked at was never outlined", minecraft -> GlebeOutlineRender.edgeCount() > 0);
        context.waitTicks(15);
        context.takeScreenshot("sickle-sight-carpet");
        expect(rivals(server, looked) > 0, "the glebe meets no rival");

        aimFrom(context, server, 2, CELL + 0.2, -4.5, looked.getX() + 0.5, CELL, looked.getZ() + 0.5);
        context.waitTicks(15);
        context.takeScreenshot("sickle-sight-low");
        server.runCommand("time set midnight");
        context.waitTicks(10);
        context.takeScreenshot("sickle-sight-night");
        server.runCommand("time set noon");

        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, 1 + step * 0.05, CELL + 1.5, -4.5 + step * 0.06, looked.getX() + 0.5, CELL, looked.getZ() + 0.5, 2);
            context.takeScreenshot("sickle-sight-sweep-" + step);
        }
        server.runCommand("tick unfreeze");

        // Mates now, their strains no longer rivals
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, OTHER)).done() && covenants.change(book -> book.accept(OTHER, self)).done(), "no covenant was founded");
        });
        expect(rivals(server, looked) == 0, "a mate's glebe counts as a rival's");
        aimFrom(context, server, -0.5, CELL + 4.5, -6.5, looked.getX() + 0.5, CELL, looked.getZ() + 0.5);
        context.waitTicks(20);
        context.takeScreenshot("sickle-sight-mate");

        aimFrom(context, server, -0.5, CELL + 4.5, -6.5, -0.5, CELL + 30, -20);
        waitForClient(context, 60, "the outline stayed after looking away", minecraft -> GlebeOutlineRender.edgeCount() == 0);
    }

    private static void habits(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 52.5, CELL + 14, -16.5);
        context.waitTicks(20);
        server.runCommand("fill 32 " + CELL + " -8 72 " + (CELL + 8) + " 8 air");
        server.runCommand("fill 32 " + GROUND + " -8 72 " + GROUND + " 8 smooth_stone");
        for (int x : new int[] { STALK_X, ROOT_X })
            server.runCommand("fill " + (x - 2) + " " + GROUND + " -2 " + (x + 2) + " " + GROUND + " 2 grass_block");
        server.runCommand("fill " + CREEPER_X + " " + CELL + " -2 " + CREEPER_X + " " + (CELL + 3) + " 2 stone");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            var owner = player(minecraft).getUUID();
            state.plant(level, of(Allele.STALK, Allele.RUNNER), new BlockPos(STALK_X, CELL, 0), owner);
            state.plant(level, of(Allele.CREEPER, Allele.RUNNER), new BlockPos(CREEPER_X - 1, CELL + 1, 0), owner);
            state.plant(level, of(Allele.ROOT, Allele.RHIZOME), new BlockPos(ROOT_X, GROUND, 0), owner);
        });
        server.runCommand("voidheart glebe grow 600");
        context.waitTicks(5);
        // A sport of another temper partway up a stalk
        var up = server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            return BlockPos.of(java.util.Arrays.stream(glebe.planting(glebe.cell(new BlockPos(STALK_X, CELL, 0).asLong()).planting()).cells())
                    .filter(cell -> BlockPos.getY(cell) > CELL && glebe.lineageAt(BlockPos.offset(cell, Direction.DOWN)) == glebe.lineageAt(cell)).min().orElseThrow());
        });
        server.runCommand("execute positioned " + up.getX() + " " + up.getY() + " " + up.getZ() + " run voidheart glebe sport tread");
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> SickleSight.of(minecraft.overworld(), up).stream().anyMatch(spot -> spot.position() == up.asLong() && spot.sport())),
                "no sport sprang up the stalk at " + up);
        record View(String name, double x, double y, double z, double atX, double atY, double atZ)
        {
        }
        for (var view : List.of(
                new View("creeper", CREEPER_X - 5, CELL + 2, -3, CREEPER_X, CELL + 1.5, 0.5),
                new View("stalk", STALK_X - 3, CELL + 3, -4.5, STALK_X + 0.5, CELL + 0.5, 0.5),
                new View("root", ROOT_X - 2, CELL + 3, -4.5, ROOT_X + 0.5, CELL, 0.5)))
        {
            aimFrom(context, server, view.x, view.y, view.z, view.atX, view.atY, view.atZ);
            waitForClient(context, 60, "the " + view.name + " looked at was never outlined", minecraft -> GlebeOutlineRender.edgeCount() > 0);
            context.waitTicks(20);
            if (view.name.equals("stalk"))
                expect(context.computeOnClient(minecraft -> GlebeOutlineRender.sheetCount()) > 0, "the sport up the stalk isn't laid in gold");
            context.takeScreenshot("sickle-sight-" + view.name);
        }
    }

    private static Genome of(Allele habit, Allele spread)
    {
        return Genome.pure(habit, spread, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);
    }

    private static int edges(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> GlebeOutlineRender.edgeCount());
    }

    /** How many cells the sports of the player's first glebe hold. */
    private static int sports(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            int cells = 0;
            for (var planting : glebe.plantings())
                if (glebe.founder(planting.lineage()) != planting)
                    cells += planting.cells().length;
            return cells;
        });
    }

    /** How many of the sides of the glebe there meet a rival. */
    private static int rivals(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> SickleSight.of(minecraft.overworld(), pos).stream()
                .mapToInt(spot -> (int) Direction.stream().filter(spot::meetsRival).count()).sum());
    }
}
