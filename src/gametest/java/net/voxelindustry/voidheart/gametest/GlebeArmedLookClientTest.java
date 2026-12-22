package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.voxelindustry.voidheart.client.glebe.GlebeStrikeRender;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;

import java.util.Comparator;
import java.util.function.IntFunction;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Pictures an Armed strain's thistles, a carpet's bed and a stalk's stand by day and at night, and the moments of their strikes: on their way, landing,
 * holding and ending, for a Thorned strain and a Nourishing one, and checks each is drawn and then gone.
 */
public class GlebeArmedLookClientTest implements FabricClientGameTest
{
    private static final int CELL = FLAT_FEET;

    /** Ticks after a strike begins at which it is pictured. */
    private static final int[] CARPET_MOMENTS = { 1, 3, 11, 14 };
    private static final int[] STALK_MOMENTS  = { 1, 2, 5, 11 };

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
                scene(context, server, new BlockPos(0, CELL, 0), "carpet", "thorned", CARPET_MOMENTS);
                scene(context, server, new BlockPos(40, CELL, 0), "carpet", "nourishing", CARPET_MOMENTS);
                scene(context, server, new BlockPos(0, CELL, 60), "stalk", "thorned", STALK_MOMENTS);
                scene(context, server, new BlockPos(40, CELL, 60), "stalk", "nourishing", STALK_MOMENTS);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void scene(ClientGameTestContext context, TestServerContext server, BlockPos at, String habit, String temper, int[] moments)
    {
        boolean stalk = habit.equals("stalk");
        String name = "glebe-look-" + habit + "-" + temper;
        tpFlying(server, at.getX() + 0.5, CELL, at.getZ() + 0.5);
        context.waitTicks(10);
        // One stalk alone among bricks, which hold no glebe, so nothing stands before what is pictured, and capped so its head isn't outgrown
        if (stalk)
        {
            server.runCommand("fill " + (at.getX() - 12) + " " + FLAT_GROUND + " " + (at.getZ() - 12) + " " + (at.getX() + 12) + " " + FLAT_GROUND + " "
                    + (at.getZ() + 12) + " stone_bricks");
            server.runCommand("setblock " + at.getX() + " " + FLAT_GROUND + " " + at.getZ() + " grass_block");
            server.runCommand("setblock " + at.getX() + " " + (CELL + 1) + " " + at.getZ() + " barrier");
            context.waitTicks(5);
        }
        server.runCommand("execute as @a at @s run voidheart glebe armed " + habit + " " + temper);
        context.waitTicks(5);
        server.runCommand("setblock " + at.getX() + " " + (CELL + 1) + " " + at.getZ() + " air");
        var head = headAt(server, at, stalk);
        double x = head.getX() + 0.5, y = head.getY(), z = head.getZ() + 0.5;
        if (temper.equals("thorned"))
        {
            aimFrom(context, server, x - 6, CELL + 3, z - 6, x, y, z, 20);
            context.takeScreenshot(name + "-bed");
            freezeTime(server, "midnight");
            context.waitTicks(10);
            context.takeScreenshot(name + "-night");
            freezeTime(server, "noon");
            // From ten blocks off, where a head should still be easy to spot
            aimFrom(context, server, x - 8, CELL + 1, z - 8, x, y, z, 20);
            context.takeScreenshot(name + "-far");
            aimFrom(context, server, x - 1.2, y - 0.4, z - 1.6, x, y + (stalk ? 1 : 0.4), z, 10);
            context.takeScreenshot(name + "-head");
        }

        int off = stalk ? 9 : 1;
        if (stalk)
            aimFrom(context, server, x + 5, Math.max(y - 1.5, CELL), z - 6, x + 5, y, z, 10);
        else
            aimFrom(context, server, x - 0.6, y + 0.6, z - 2.8, x + 0.6, y + 0.5, z, 10);
        target(server, head.getX() + off + 0.5, stalk ? CELL : y, z, temper.equals("nourishing"));
        strike(context, name, moments, moment -> name + "-strike-" + moment);
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(45);
        expect(context.computeOnClient(minecraft -> GlebeStrikeRender.active() == 0), "a strike is still drawn after it ended");
    }

    /** Pictures the next strike at each moment, held there meanwhile as waits and screenshots each pass ticks. */
    static void strike(ClientGameTestContext context, String name, int[] moments, IntFunction<String> picture)
    {
        context.waitFor(minecraft -> GlebeStrikeRender.active() > 0);
        try
        {
            for (int moment : moments)
            {
                context.runOnClient(minecraft -> GlebeStrikeRender.hold(moment));
                context.waitTick();
                expectClient(context, name + "'s strike was gone at tick " + moment, minecraft -> GlebeStrikeRender.age(minecraft.level) == moment);
                context.takeScreenshot(picture.apply(moment));
            }
        }
        finally
        {
            context.runOnClient(minecraft -> GlebeStrikeRender.hold(-1));
        }
    }

    /** Stands a husk there, or a wounded wolf of the player's for a strain that mends. */
    static void target(TestServerContext server, double x, double y, double z, boolean wounded)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            if (wounded)
            {
                var wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
                wolf.tame(player(minecraft));
                wolf.setNoAi(true);
                wolf.setHealth(4);
                wolf.snapTo(x, y, z, 90, 0);
                level.addFreshEntity(wolf);
                return;
            }
            var husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            husk.setNoAi(true);
            husk.snapTo(x, y, z, 90, 0);
            husk.setYHeadRot(90);
            husk.setYBodyRot(90);
            level.addFreshEntity(husk);
        });
    }

    private static BlockPos headAt(TestServerContext server, BlockPos at, boolean topped)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            return glebe.plantings().stream().flatMapToLong(planting -> java.util.Arrays.stream(glebe.heads(planting.id()))).mapToObj(BlockPos::of)
                    .filter(pos -> pos.closerThan(at, 24) && (!topped || minecraft.overworld().getBlockState(pos).getValue(GlebeStalkBlock.TOP)))
                    .min(Comparator.comparingDouble(pos -> pos.distSqr(at))).orElseThrow(() -> new AssertionError("no head grew at " + at));
        });
    }
}
