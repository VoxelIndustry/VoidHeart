package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.glebe.LidRender;
import net.voxelindustry.voidheart.client.glebe.ShownLeaning;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Leaning;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;
import java.util.Locale;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A garden of three lineages showing Teeming, every habit in it, bowing to one spot: held at each of its steps for its looks, then let go, where what somebody
 * looks at waits while what is behind them bows, and saved with the level.
 */
public class GardenLeaningClientTest implements FabricClientGameTest
{
    private static final int      GROUND = FLAT_GROUND, CELL = FLAT_FEET;
    private static final int      SWEEP_FRAMES = 6;
    private static final int      WIDE = 16;
    /** Where the thick garden's middle lies along x. */
    private static final int      THICK = 90;

    private record Bed(int x, int z, Allele habit, Allele yield, boolean teems)
    {
    }

    /** Beds all round the middle, each habit where its bow is plain to see. */
    private static final List<Bed> BEDS = List.of(new Bed(-1, 1, CARPET, FRUIT, true), new Bed(2, -4, CARPET, GLOW, true), new Bed(-5, -2, CARPET, ESSENCE, true),
            new Bed(5, 2, STALK, NOTHING, false), new Bed(-6, 5, STALK, SAP, false), new Bed(6, -5, ROOT, FRUIT, false), new Bed(1, 7, ROOT, NOTHING, false),
            new Bed(-9, -7, CANOPY, SAP, false), new Bed(10, 7, CANOPY, NOTHING, false), new Bed(-11, 1, CREEPER, FRUIT, false), new Bed(11, -1, CARPET, ARMED, false),
            new Bed(3, 11, CARPET, NOTHING, false), new Bed(-4, 11, STALK, ARMED, false), new Bed(-3, -10, CARPET, SHADE, false), new Bed(4, -10, CARPET, SPORES, false));

    private static final List<BlockPos> CELLS = new ArrayList<>();
    private static       BlockPos       spot;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                hideGui(context, true);
                lay(context, server);
                steps(context, server);
                lids(context, server);
                unseen(context, server);
                thick(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void lay(ClientGameTestContext context, TestServerContext server)
    {
        CELLS.clear();
        tpFlying(server, 0.5, CELL + 10, 0.5);
        context.waitTicks(20);
        server.runCommand("fill -" + WIDE + " " + GROUND + " -" + WIDE + " " + WIDE + " " + GROUND + " " + WIDE + " grass_block");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            var owner = player(minecraft).getUUID();
            for (var bed : BEDS)
            {
                var at = new BlockPos(bed.x, bed.habit == ROOT ? GROUND : bed.habit == CANOPY ? CELL + 2 : CELL, bed.z);
                if (bed.habit == CREEPER)
                    for (int z = -2; z <= 2; z++)
                        for (int y = 0; y < 3; y++)
                            level.setBlockAndUpdate(at.offset(-1, y, z), Blocks.MOSS_BLOCK.defaultBlockState());
                var genome = Genome.pure(bed.habit, SESSILE, LIGHT, bed.yield, INERT, HOLDS);
                if (bed.teems)
                    genome = genome.bent(TEEMING);
                expect(state.mayHold(level, at, genome, owner), "nothing holds a " + bed + " at " + at.toShortString());
                int id = state.plant(level, genome, at, owner).id();
                // Enough of the fruit whose eyes are watched that some open whatever a few of them are like
                int wanted = bed == BEDS.getFirst() ? 5 : 1;
                for (int more = 0; more == 0 || more < 400 && state.glebe().ripe(id).length < wanted; more++)
                    state.grow(level, more == 0 ? GlebeBalance.RIPE_STEPS * 2 : 1, planting -> planting == id);
                expect(state.glebe().ripe(id).length >= wanted, bed + " has " + state.glebe().ripe(id).length + " ripe cells");
                for (long cell : state.glebe().planting(id).cells())
                    CELLS.add(BlockPos.of(cell));
            }
        });
        context.waitTicks(GlebeBalance.GARDEN_LOOKS + 20);
        find(server, BlockPos.ZERO.atY(CELL));
        expect(spot.distManhattan(new BlockPos(0, CELL, 0)) < 8, "the spot lies at " + spot.toShortString() + ", far from the garden's middle");
    }

    private static void find(TestServerContext server, BlockPos near)
    {
        spot = server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowsTo(near));
        expect(spot != null, "a garden of three lineages bows to nothing");
    }

    /** A garden left to run together, as a player's would, at each step from its edge and from over the spot. */
    private static void thick(ClientGameTestContext context, TestServerContext server)
    {
        CELLS.clear();
        tpFlying(server, THICK, CELL + 10, 0.5);
        context.waitTicks(20);
        server.runCommand("fill " + (THICK - 12) + " " + GROUND + " -12 " + (THICK + 12) + " " + GROUND + " 12 grass_block");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            var owner = player(minecraft).getUUID();
            var ids = new HashSet<Integer>();
            var beds = List.of(new Bed(-3, 0, CARPET, FRUIT, true), new Bed(4, -4, CARPET, GLOW, true), new Bed(3, 5, STALK, SAP, true), new Bed(-7, -6, ROOT, NOTHING, false),
                    new Bed(-6, 7, CARPET, NOTHING, false), new Bed(8, 1, STALK, NOTHING, false));
            for (var bed : beds)
            {
                var genome = Genome.pure(bed.habit, RUNNER, LIGHT, bed.yield, INERT, HOLDS, FIXED);
                ids.add(state.plant(level, bed.teems ? genome.bent(TEEMING) : genome, new BlockPos(THICK + bed.x, bed.habit == ROOT ? GROUND : CELL, bed.z), owner).id());
            }
            state.grow(level, GlebeBalance.RIPE_STEPS * 4, ids::contains);
            for (int id : ids)
                for (long cell : state.glebe().planting(id).cells())
                    CELLS.add(BlockPos.of(cell));
        });
        context.waitTicks(GlebeBalance.GARDEN_LOOKS + 20);
        find(server, new BlockPos(THICK, CELL, 0));
        for (int step = 0; step <= Leaning.STEPS; step++)
        {
            aimFrom(context, server, spot.getX() + 0.5, CELL + 4, spot.getZ() - 9, spot.getX() + 0.5, CELL, spot.getZ() + 1, 5);
            hold(context, server, step);
            context.takeScreenshot("leaning-thick-" + step + "-edge");
            aimFrom(context, server, spot.getX() - 7, CELL + 0.6, spot.getZ() - 1, spot.getX() + 0.5, CELL, spot.getZ() + 1, 20);
            context.takeScreenshot("leaning-thick-" + step + "-low");
            aimFrom(context, server, spot.getX() + 0.5, CELL + 9, spot.getZ() + 0.4, spot.getX() + 0.5, CELL, spot.getZ() + 0.5, 20);
            context.takeScreenshot("leaning-thick-" + step + "-above");
        }
        freezeTime(server, "midnight");
        aimFrom(context, server, spot.getX() + 0.5, CELL + 4, spot.getZ() - 9, spot.getX() + 0.5, CELL, spot.getZ() + 1, 20);
        context.takeScreenshot("leaning-thick-night");
        freezeTime(server, "noon");
    }

    /** Each step held, from the same places, by day and the last by night. */
    private static void steps(ClientGameTestContext context, TestServerContext server)
    {
        for (int step = 0; step <= Leaning.STEPS; step++)
        {
            hold(context, server, step);
            views(context, server, "leaning-" + step);
        }
        aimFrom(context, server, 0.5, CELL + 15, 0.4, 0.5, CELL, 0.5, 20);
        context.takeScreenshot("leaning-4-above");
        for (var bed : BEDS)
        {
            // Across the way it bows
            double dx = spot.getX() - bed.x, dz = spot.getZ() - bed.z, far = Math.max(1, Math.sqrt(dx * dx + dz * dz));
            double high = bed.habit == CANOPY ? CELL + 2 : bed.habit == STALK ? CELL + 1 : CELL + 0.4;
            var name = "leaning-bed-" + name(bed.habit) + "-" + name(bed.yield);
            for (int step : new int[] { 0, Leaning.STEPS })
            {
                hold(context, server, step);
                aimFrom(context, server, bed.x + 0.5 - dz / far * 3.4, high - 0.5, bed.z + 0.5 + dx / far * 3.4, bed.x + 0.5, high, bed.z + 0.5, 25);
                context.takeScreenshot(name + "-" + step);
            }
        }
        freezeTime(server, "midnight");
        views(context, server, "leaning-night");
        freezeTime(server, "noon");
        server.runCommand("tick freeze");
        for (int frame = 0; frame < SWEEP_FRAMES; frame++)
        {
            aimFrom(context, server, -6 + frame * 0.06, CELL, -8, 0, CELL + 0.5, 0, 2);
            context.takeScreenshot("leaning-sweep-" + frame);
        }
        server.runCommand("tick unfreeze");
    }

    private static void views(ClientGameTestContext context, TestServerContext server, String name)
    {
        aimFrom(context, server, spot.getX() + 0.5, CELL + 3.2, -14.5, spot.getX() + 0.5, CELL, spot.getZ(), 20);
        context.takeScreenshot(name + "-edge");
        aimFrom(context, server, spot.getX() + 0.5, CELL + 0.2, spot.getZ() + 0.5, -8, CELL + 0.2, -4, 20);
        context.takeScreenshot(name + "-spot");
    }

    private static void hold(ClientGameTestContext context, TestServerContext server, int step)
    {
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth garden lean " + step);
        waitForClient(context, 100, "the garden was never shown bowing " + step + " steps", minecraft ->
                CELLS.stream().allMatch(at -> step == 0 ? ShownLeaning.step(at) == 0 : ShownLeaning.step(at) == step));
        world(context);
    }

    /** Gives the chunks time to be drawn anew. */
    private static void world(ClientGameTestContext context)
    {
        context.waitFor(minecraft -> minecraft.levelRenderer.hasRenderedAllSections(), 400);
    }

    /** An eye stays on what it looks out of as that bows. */
    private static void lids(ClientGameTestContext context, TestServerContext server)
    {
        var fruit = BEDS.getFirst();
        var near = CELLS.stream().filter(at -> at.distManhattan(new BlockPos(fruit.x, CELL, fruit.z)) <= 2 && !at.equals(spot)).toList();
        // Close by, but looking over them: an eye stared at shuts
        aimFrom(context, server, fruit.x + 0.5, CELL, fruit.z + 4, fruit.x + 0.5, CELL + 2.6, fruit.z, 40);
        hold(context, server, 0);
        context.waitTicks(20);
        try
        {
            context.waitFor(minecraft -> near.stream().filter(at -> LidRender.rows(at) > 0).count() > 2, 400);
        }
        catch (AssertionError late)
        {
            throw new AssertionError("hardly an eye opened round the fruit: " + context.computeOnClient(minecraft -> near.stream().map(LidRender::rows).toList()), late);
        }
        var before = context.computeOnClient(minecraft -> near.stream().map(at -> LidRender.rows(at) > 0 ? LidRender.at(at) : null).toList());
        hold(context, server, Leaning.STEPS);
        try
        {
            context.waitFor(minecraft -> IntStream.range(0, near.size()).filter(i -> before.get(i) != null && LidRender.rows(near.get(i)) > 0 && LidRender.at(near.get(i)) != null
                    && before.get(i).distanceTo(LidRender.at(near.get(i))) > 0.03).count() > 1, 200);
        }
        catch (AssertionError late)
        {
            throw new AssertionError("hardly an eye went with its fruit as it bowed: from " + before + " to " + context.computeOnClient(minecraft -> near.stream().map(LidRender::at).toList()), late);
        }
        context.waitTicks(60);
        context.takeScreenshot("leaning-lids");
    }

    /** Let go again: what is in view waits, what is behind bows, and turning round has the rest follow. */
    private static void unseen(ClientGameTestContext context, TestServerContext server)
    {
        hold(context, server, 0);
        aimFrom(context, server, 0.5, CELL, 0.5, 0.5, CELL + 0.6, 16, 5);
        // Every patch's first step is due, and none has waited yet
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).freeBowed(minecraft.overworld(), BlockPos.ZERO.atY(CELL), 3000));
        context.waitTicks(60);
        int behind = bowing(context, -16, -9), ahead = bowing(context, 8, 16);
        expect(behind > 0, "nothing behind somebody's back bowed");
        expect(ahead == 0, ahead + " plants bowed while they were looked at");
        context.takeScreenshot("leaning-unseen-ahead");
        aimFrom(context, server, 0.5, CELL, 0.5, 0.5, CELL + 0.6, -16, 5);
        context.takeScreenshot("leaning-unseen-behind");
        context.waitTicks(60);
        expect(bowing(context, 8, 16) > 0, "what they looked away from never bowed");

        // In sight all along, the next step waits a minute and no more
        aimFrom(context, server, 0.5, CELL + 1, -15, 0.5, CELL, 0.5, 5);
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth garden lean 0");
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).freeBowed(minecraft.overworld(), BlockPos.ZERO.atY(CELL), 3000));
        context.waitTicks(900);
        expect(bowing(context, -8, 8) == 0, "plants bowed within a minute of being looked at");
        context.waitTicks(500);
        expect(bowing(context, -8, 8) > 0, "nothing bowed in sight after a minute");
    }

    /** How many plants between two places along z bow at all. */
    private static int bowing(ClientGameTestContext context, int from, int to)
    {
        return context.computeOnClient(minecraft -> (int) CELLS.stream().filter(at -> at.getZ() >= from && at.getZ() < to && ShownLeaning.step(at) > 0).count());
    }

    private static String name(Allele gene)
    {
        return gene.name().toLowerCase(Locale.ROOT);
    }
}
