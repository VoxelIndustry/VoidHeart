package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.glebe.LidRender;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.CellTempers;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Lids;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The lids on what strains showing Teeming bear, on every yield and habit. One lineage alone, or beside another planter's, has them shut and never opens one;
 * two of one side open them for whoever comes within 12 blocks, shut the one looked straight at while others keep watching, and let go once they leave.
 */
public class TeemingLidsClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final List<Allele> YIELDS = List.of(FRUIT, GLOW, SAP, SHADE, SPORES, ESSENCE, NOTHING, ARMED);
    private static final List<Allele> HABITS = List.of(CARPET, STALK, ROOT, CREEPER, CANOPY);

    /** Where each row of plants starts, one yield every so many blocks along it, and one habit every so many further from it. */
    private static final BlockPos SHUT = new BlockPos(0, CELL, 0);
    private static final BlockPos OPEN = new BlockPos(0, CELL, 60);
    private static final int      STEP = 5, DEEP = 6;
    private static final int      CANOPY_HEIGHT = 2;

    private static final int SWEEP_FRAMES = 8;

    /** Where each planting was laid, by its id. */
    private static final Map<BlockPos, Integer> PLANTED = new HashMap<>();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        PLANTED.clear();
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
                shut(context, server);
                open(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static BlockPos place(BlockPos row, int yield, int habit)
    {
        return row.offset(yield * STEP, 0, habit * DEEP);
    }

    /** Lays a row for every habit with a strain for every yield, each planted by whoever is given, and grows it ripe. */
    private static void garden(ClientGameTestContext context, TestServerContext server, BlockPos row, boolean together)
    {
        int width = YIELDS.size() * STEP, depth = HABITS.size() * DEEP;
        tpFlying(server, row.getX() + width / 2.0, CELL + 8, row.getZ() + depth / 2.0);
        context.waitTicks(20);
        server.runCommand("fill " + (row.getX() - 3) + " " + GROUND + " " + (row.getZ() - 6) + " " + (row.getX() + width) + " " + GROUND + " " + (row.getZ() + depth)
                + " grass_block");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var state = GlebeState.get(level);
            for (int habit = 0; habit < HABITS.size(); habit++)
                for (int yield = 0; yield < YIELDS.size(); yield++)
                {
                    var at = place(row, yield, habit);
                    var kind = HABITS.get(habit);
                    if (kind == CREEPER)
                        for (int x = -1; x <= 1; x++)
                            for (int y = 0; y < 3; y++)
                                level.setBlockAndUpdate(at.offset(x, y, 1), Blocks.MOSS_BLOCK.defaultBlockState());
                    if (kind == ROOT)
                        at = at.below();
                    if (kind == CANOPY)
                        at = at.above(CANOPY_HEIGHT);
                    var genome = Genome.pure(kind, SESSILE, LIGHT, YIELDS.get(yield), INERT, HOLDS, TEEMING);
                    var owner = together ? player(minecraft).getUUID() : new UUID(yield, habit);
                    expect(state.mayHold(level, at, genome, owner), "nothing holds a " + name(kind) + " at " + at.toShortString());
                    int id = state.plant(level, genome, at, owner).id();
                    // Heads grow apart from each other, so not every cell of an Armed strain ripens
                    for (int more = 0; more == 0 || more < 40 && state.glebe().ripe(id).length == 0; more++)
                        state.grow(level, more == 0 ? GlebeBalance.RIPE_STEPS * 2 : 1, planting -> planting == id);
                    PLANTED.put(at, id);
                    expect(state.glebe().ripe(id).length > 0, name(YIELDS.get(yield)) + " " + name(kind) + " isn't ripe");
                }
        });
        var lids = together ? Lids.OPEN : Lids.SHUT;
        waitForClient(context, 200, "the row was never told its lids are " + lids, minecraft -> told(minecraft, row, lids));
        context.waitTicks(20);
    }

    private static boolean told(Minecraft minecraft, BlockPos row, Lids lids)
    {
        return PLANTED.keySet().stream().filter(at -> at.getZ() >= row.getZ() && at.getZ() < row.getZ() + HABITS.size() * DEEP).allMatch(at ->
        {
            var shown = minecraft.level.getChunkAt(at).getAttached(CellTempers.Attached.SHOWN);
            return shown != null && shown.lids(at.getX(), at.getY(), at.getZ()) == lids;
        });
    }

    private static void shut(ClientGameTestContext context, TestServerContext server)
    {
        garden(context, server, SHUT, false);
        pictures(context, server, SHUT, "lids-shut");
        expect(eyes(context).isEmpty(), "eyes are drawn in a garden of one lineage");
        near(context, server, SHUT, 5);
        context.takeScreenshot("lids-shut-five");
        near(context, server, SHUT, 10);
        context.takeScreenshot("lids-shut-ten");
        sweep(context, server, SHUT, "lids-shut");
    }

    private static void open(ClientGameTestContext context, TestServerContext server)
    {
        garden(context, server, OPEN, true);
        // Out of reach first, where all of them are shut
        double middle = OPEN.getX() + 2 * STEP;
        aimFrom(context, server, middle, CELL, OPEN.getZ() - 16, middle, CELL + 1, OPEN.getZ(), 40);
        expect(openEyes(context).isEmpty(), "some are open for someone 16 blocks off");
        context.takeScreenshot("lids-open-far");

        aimFrom(context, server, middle, CELL, OPEN.getZ() - 5, middle, CELL + 5, OPEN.getZ(), 0);
        context.takeScreenshot("lids-open-arriving");
        context.waitTicks(60);
        var open = openEyes(context);
        long inReach = context.computeOnClient(minecraft ->
        {
            var from = minecraft.player.getEyePosition();
            return PLANTED.keySet().stream().flatMap(at -> BlockPos.betweenClosedStream(at.offset(-2, -1, -2), at.offset(2, 3, 2)).map(BlockPos::immutable)).distinct()
                    .map(LidRender::at).filter(eye -> eye != null && eye.distanceTo(from) < 12).count();
        });
        // One in five never opens, but which ones grow here is chance
        expect(open.size() > inReach / 2 && open.size() <= inReach, open.size() + " of " + inReach + " eyes in reach are open");
        near(context, server, OPEN, 5);
        context.takeScreenshot("lids-open-five");
        near(context, server, OPEN, 10);
        context.takeScreenshot("lids-open-ten");
        pictures(context, server, OPEN, "lids-open");
        sweep(context, server, OPEN, "lids-open");
        stared(context, server);

        freezeTime(server, "midnight");
        near(context, server, OPEN, 5);
        context.takeScreenshot("lids-open-night");
        for (int yield : new int[] { 0, 1, 5 })
        {
            close(context, server, OPEN, yield, 0);
            context.takeScreenshot("lids-open-" + name(YIELDS.get(yield)) + "-night");
        }
        freezeTime(server, "noon");

        aimFrom(context, server, middle, CELL, OPEN.getZ() - 16, middle, CELL + 1, OPEN.getZ(), 40);
        expect(openEyes(context).isEmpty(), "some still watch someone who has gone 16 blocks off");
    }

    /** Looks straight at one that is open, which shuts while others go on, then away, and it opens again. */
    private static void stared(ClientGameTestContext context, TestServerContext server)
    {
        near(context, server, OPEN, 3);
        context.waitTicks(60);
        var watching = openEyes(context);
        expect(watching.size() > 1, "only " + watching.size() + " watch from close by");
        var one = watching.stream().min(java.util.Comparator.comparingDouble(at -> at.distSqr(BlockPos.containing(OPEN.getX() + 2 * STEP, CELL, OPEN.getZ())))).orElseThrow();
        var eye = context.computeOnClient(minecraft -> LidRender.at(one));
        aimFrom(context, server, eye.x - 0.4, CELL, eye.z - 2.2, eye.x, eye.y, eye.z, 12);
        expect(rows(context, one) == 0, "one looked straight at shows " + rows(context, one) + " rows of its eye");
        expect(!openEyes(context).isEmpty(), "every one shut because one was looked at");
        context.takeScreenshot("lids-stared");
        aimFrom(context, server, eye.x - 0.4, CELL, eye.z - 2.2, eye.x + 1.6, eye.y + 0.4, eye.z, 0);
        waitForClient(context, 120, "one no longer stared at never opened again", minecraft -> LidRender.rows(one) > 1);
        context.takeScreenshot("lids-stared-past");
    }

    private static int rows(ClientGameTestContext context, BlockPos at)
    {
        return context.computeOnClient(minecraft -> LidRender.rows(at));
    }

    private static List<BlockPos> eyes(ClientGameTestContext context)
    {
        return with(context, 0);
    }

    private static List<BlockPos> openEyes(ClientGameTestContext context)
    {
        return with(context, 1);
    }

    private static List<BlockPos> with(ClientGameTestContext context, int rows)
    {
        return context.computeOnClient(minecraft ->
        {
            var found = new ArrayList<BlockPos>();
            for (var at : PLANTED.keySet())
                for (var cell : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 3, 2)))
                    if (LidRender.rows(cell) >= rows && !found.contains(cell))
                        found.add(cell.immutable());
            return found;
        });
    }

    private static void near(ClientGameTestContext context, TestServerContext server, BlockPos row, double off)
    {
        double x = row.getX() + 2 * STEP;
        aimFrom(context, server, x, CELL, row.getZ() - off, x, CELL + 0.4, row.getZ() + 1, 40);
    }

    private static void close(ClientGameTestContext context, TestServerContext server, BlockPos row, int yield, int habit)
    {
        var at = place(row, yield, habit);
        double low = HABITS.get(habit) == CANOPY ? CELL + 2.6 : CELL + 0.5;
        // A little past it, or an open one would shut
        aimFrom(context, server, at.getX() + 0.1, CELL + (HABITS.get(habit) == CANOPY ? 0 : -0.3), at.getZ() - 1.4, at.getX() + 0.9, low + 0.4, at.getZ() + 0.5, 45);
    }

    private static void pictures(ClientGameTestContext context, TestServerContext server, BlockPos row, String name)
    {
        for (int habit = 0; habit < HABITS.size(); habit++)
            for (int yield = 0; yield < YIELDS.size(); yield++)
            {
                close(context, server, row, yield, habit);
                context.takeScreenshot(name + "-" + name(HABITS.get(habit)) + "-" + name(YIELDS.get(yield)));
            }
    }

    /** Moves a little at a time past a lid with the game held still, which would show it flicker against what it lies on. */
    private static void sweep(ClientGameTestContext context, TestServerContext server, BlockPos row, String name)
    {
        var at = place(row, 0, 0);
        close(context, server, row, 0, 0);
        server.runCommand("tick freeze");
        for (int frame = 0; frame < SWEEP_FRAMES; frame++)
        {
            aimFrom(context, server, at.getX() + 0.1 + frame * 0.05, CELL - 0.3, at.getZ() - 1.4, at.getX() + 0.9, CELL + 0.9, at.getZ() + 0.5, 2);
            context.takeScreenshot(name + "-sweep-" + frame);
        }
        server.runCommand("tick unfreeze");
    }

    private static String name(@Nullable Allele gene)
    {
        return gene == null ? "none" : gene.name().toLowerCase(Locale.ROOT);
    }
}
