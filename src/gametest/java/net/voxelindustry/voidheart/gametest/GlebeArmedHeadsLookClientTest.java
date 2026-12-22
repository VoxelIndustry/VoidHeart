package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.glebe.GlebeStrikeRender;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Pictures an Armed creeper's, canopy's and root's heads, every habit's great plant, and the moments of their strikes, the root's briars rising, standing
 * and withering among them, and checks each strike is drawn and then gone. {@link GlebeArmedLookClientTest} pictures a plain carpet and stalk.
 */
public class GlebeArmedHeadsLookClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    /** How far apart the scenes stand, further than any of them reaches. */
    private static final int APART = 24;

    /**
     * One plant to picture: where its head and its foe stand from the scene's middle, where it is seen from, and the ticks into its strike to picture.
     */
    private record Scene(Allele habit, Allele temper, boolean great, double[] foe, double[] close, double[] eye, double[] look, int... moments)
    {
        String name()
        {
            return "glebe-heads-" + (habit.name() + "-" + temper.name()).toLowerCase(Locale.ROOT) + (great ? "-great" : "");
        }
    }

    private static final List<Scene> SCENES = List.of(
            new Scene(Allele.CREEPER, Allele.THORNED, false, new double[] { -3, 0 }, new double[] { -2.2, 1.7, -1.8 }, new double[] { -2.5, 1.9, -5 },
                    new double[] { -1.5, 1.2, 0.5 }, 1, 3, 5, 8),
            new Scene(Allele.CREEPER, Allele.NOURISHING, false, new double[] { -3, 0 }, null, new double[] { -2.5, 1.9, -5 }, new double[] { -1.5, 1.2, 0.5 }, 2, 4),
            new Scene(Allele.CREEPER, Allele.THORNED, true, new double[] { -4, 0 }, new double[] { -3, 2, -2.6 }, new double[] { -2.5, 2.2, -6 },
                    new double[] { -1.7, 1.3, 0.5 }, 1, 3, 6),
            new Scene(Allele.CANOPY, Allele.THORNED, false, new double[] { 0.4, -1.3 }, new double[] { -1.7, 1.9, 2.3 }, new double[] { -3, 1.9, 3.6 },
                    new double[] { 0.5, 0.9, 0.5 }, 3, 6, 9, 14),
            new Scene(Allele.CANOPY, Allele.NOURISHING, false, new double[] { 0.4, -1.3 }, null, new double[] { -3, 1.9, 3.6 }, new double[] { 0.5, 0.9, 0.5 }, 7, 13),
            new Scene(Allele.CANOPY, Allele.THORNED, true, new double[] { 0.4, -1.3 }, new double[] { -2.6, 1.7, 3 }, new double[] { -4, 2.2, 4.4 },
                    new double[] { 0.5, 1, 0.5 }, 3, 7, 13),
            new Scene(Allele.ROOT, Allele.THORNED, false, new double[] { 2, 0 }, new double[] { -1.2, 1.3, -1.4 }, new double[] { -3.6, 1.6, -2.2 },
                    new double[] { 1, 0.9, 0.5 }, 1, 3, 6, 60, 108, 111, 114),
            new Scene(Allele.ROOT, Allele.NOURISHING, false, new double[] { 2, 0 }, null, new double[] { -3.6, 1.6, -2.2 }, new double[] { 1, 0.9, 0.5 }, 30),
            new Scene(Allele.ROOT, Allele.THORNED, true, new double[] { 3, 0 }, new double[] { -2.4, 2.2, -2.6 }, new double[] { -5, 2.4, -3.4 },
                    new double[] { 1, 1.2, 0.5 }, 3, 30),
            new Scene(Allele.CARPET, Allele.THORNED, true, new double[] { 1.6, 0 }, new double[] { -2, 2, -2.4 }, new double[] { 1.6, 2, -4.6 },
                    new double[] { 1.9, 0.5, 0.5 }, 1, 3, 13),
            new Scene(Allele.STALK, Allele.THORNED, true, new double[] { 5, 0 }, new double[] { -2.4, 3.4, -2.8 }, new double[] { 2.6, 2.4, -6 },
                    new double[] { 2.6, 1.6, 0.5 }, 1, 5));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                hideGui(context, true);
                for (int i = 0; i < SCENES.size(); i++)
                    picture(context, server, SCENES.get(i), new BlockPos((i % 4) * APART, CELL, i / 4 * APART));
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void picture(ClientGameTestContext context, TestServerContext server, Scene scene, BlockPos at)
    {
        int x = at.getX(), z = at.getZ();
        tpFlying(server, x + 0.5, CELL + 3, z - 6);
        context.waitTicks(10);
        plant(server, scene, at);
        context.waitTicks(15);

        // A clump's head isn't always its middle cell, so the rest is set round wherever it stands
        var middle = middle(server, at);
        x += Mth.floor(middle[0]) - at.getX();
        z += Mth.floor(middle[2]) - at.getZ();
        if (scene.close != null)
        {
            aimFrom(context, server, x + scene.close[0], CELL + scene.close[1], z + scene.close[2], middle[0], middle[1], middle[2], 15);
            context.takeScreenshot(scene.name() + "-head");
        }
        aimFrom(context, server, x + scene.eye[0], CELL + scene.eye[1], z + scene.eye[2], x + scene.look[0], CELL + scene.look[1], z + scene.look[2], 15);
        GlebeArmedLookClientTest.target(server, x + scene.foe[0] + 0.5, CELL, z + scene.foe[1] + 0.5, scene.temper == Allele.NOURISHING && scene.habit != Allele.ROOT);
        if (scene.habit == Allele.ROOT)
            thicket(context, server, scene, at);
        else
            strike(context, scene);
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(30);
        expect(context.computeOnClient(minecraft -> GlebeStrikeRender.active() == 0), "a strike is still drawn after it ended");
    }

    private static void strike(ClientGameTestContext context, Scene scene)
    {
        context.waitFor(minecraft -> GlebeStrikeRender.active() > 0);
        for (int moment : scene.moments)
        {
            context.waitFor(minecraft -> GlebeStrikeRender.age(minecraft.level) >= moment || GlebeStrikeRender.active() == 0);
            long age = context.computeOnClient(minecraft -> GlebeStrikeRender.age(minecraft.level));
            expect(age >= moment, scene.name() + "'s strike was gone at tick " + moment);
            context.takeScreenshot(scene.name() + "-strike-" + String.format(Locale.ROOT, "%03d", moment));
        }
    }

    /** The briars are blocks of their own, timed from when the client first sees one. */
    private static void thicket(ClientGameTestContext context, TestServerContext server, Scene scene, BlockPos at)
    {
        context.waitFor(minecraft -> standing(minecraft.level, at) > 0);
        long start = context.computeOnClient(minecraft -> minecraft.level.getGameTime());
        for (int moment : scene.moments)
        {
            context.waitFor(minecraft -> minecraft.level.getGameTime() - start >= moment);
            expect(context.computeOnClient(minecraft -> standing(minecraft.level, at)) > 0, scene.name() + "'s briars were gone at tick " + moment);
            context.takeScreenshot(scene.name() + "-strike-" + String.format(Locale.ROOT, "%03d", moment));
        }
        context.waitFor(minecraft -> standing(minecraft.level, at) == 0);
    }

    private static long standing(net.minecraft.world.level.Level level, BlockPos at)
    {
        return BlockPos.betweenClosedStream(at.offset(-3, 0, -3), at.offset(3, 3, 3)).filter(pos -> level.getBlockState(pos).is(GlebeContent.GLEBE_THICKET)).count();
    }

    /** The middle of the head standing there. */
    private static double[] middle(TestServerContext server, BlockPos at)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            var found = new ArrayList<BlockPos>();
            glebe.plantings().forEach(planting ->
            {
                for (long head : glebe.heads(planting.id()))
                    if (BlockPos.of(head).closerThan(at, 6))
                        found.add(BlockPos.of(head));
            });
            if (found.size() != 1)
                throw new AssertionError(found.size() + " heads rather than one at " + at + " among " + glebe.plantings().stream()
                        .flatMapToLong(planting -> java.util.Arrays.stream(planting.cells())).filter(cell -> BlockPos.of(cell).closerThan(at, 6))
                        .mapToObj(cell -> BlockPos.of(cell).toShortString() + " aged " + glebe.cell(cell).age()).toList());
            var pos = found.getFirst();
            boolean root = minecraft.overworld().getBlockState(pos).is(GlebeContent.GLEBE_ROOT);
            return new double[] { pos.getX() + 0.5, pos.getY() + (root ? 1.4 : 0.6), pos.getZ() + 0.5 };
        });
    }

    /** Lays soil for one plant among bricks, which hold no glebe, and grows it ripe: one cell, or for a great plant its clump. */
    private static void plant(TestServerContext server, Scene scene, BlockPos at)
    {
        int x = at.getX(), z = at.getZ(), wide = scene.great ? 1 : 0;
        server.runCommand("fill " + (x - 9) + " " + GROUND + " " + (z - 9) + " " + (x + 9) + " " + GROUND + " " + (z + 9) + " stone_bricks");
        BlockPos cell;
        if (scene.habit == Allele.CREEPER)
        {
            server.runCommand("fill " + (x + 1) + " " + CELL + " " + (z - 2) + " " + (x + 1) + " " + (CELL + 3) + " " + (z + 2) + " stone_bricks");
            server.runCommand("fill " + (x + 1) + " " + (CELL + 1 - wide) + " " + (z - wide) + " " + (x + 1) + " " + (CELL + 1 + wide) + " " + (z + wide) + " grass_block");
            cell = at.above();
        }
        else
        {
            server.runCommand("fill " + (x - wide) + " " + GROUND + " " + (z - wide) + " " + (x + wide) + " " + GROUND + " " + (z + wide) + " grass_block");
            cell = scene.habit == Allele.CANOPY ? at.above(2) : scene.habit == Allele.ROOT ? at.below() : at;
        }
        var genome = Genome.pure(scene.habit, Allele.SESSILE, Allele.LIGHT, Allele.ARMED, scene.temper, Allele.YIELDS, Allele.FIXED);
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).plant(minecraft.overworld(), genome, cell, player(minecraft).getUUID()));
        server.runCommand("voidheart glebe grow 160");
    }
}
