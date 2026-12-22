package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.shores.FelledMessBlock;
import net.voxelindustry.voidheart.common.content.shores.FelledMessTile;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.shores.FelledMess;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The automatons felled about the Shores' sealed throne: goes to each by the review command, checks every one of its blocks and its block entity on both
 * sides, and the cracked ashlar round each hulk. Takes pictures of each, of the hulks from afar and
 * close, and of the hall whole.
 */
public class ShoresFelledMessClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int LEAST_CRACKED = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores fret stop");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var citadel = ShoresPlan.of(seed).citadel(ShoresLanding.SEALED);
                var felled = citadel.felled();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                for (int index = 0; index < felled.size(); index++)
                {
                    var mess = felled.get(index);
                    var name = "shores-felled-" + index + "-" + mess.pose().getSerializedName();
                    server.runCommand("execute as @a run voidheart shores felled " + index);
                    context.waitTicks(20);
                    world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                    server.runOnServer(minecraft ->
                    {
                        var level = VoidShores.level(minecraft);
                        for (var cell : mess.cells())
                        {
                            var pos = new BlockPos(cell.x(), cell.y(), cell.z());
                            var state = level.getBlockState(pos);
                            expect(state.equals(FelledMessBlock.of(cell)), name + " should have its " + cell.part() + " at " + pos + ", not " + state);
                            expect(level.getBlockEntity(pos) instanceof FelledMessTile == (cell.part() == FelledMess.Part.CORE),
                                    name + " should be drawn by its core alone, at " + pos);
                        }
                        if (mess.pose().hulk())
                            expect(cracked(minecraft, mess) >= LEAST_CRACKED, name + " should have cracked its wall, not " + cracked(minecraft, mess) + " blocks");
                    });
                    var core = new BlockPos(mess.x(), mess.y(), mess.z());
                    waitForClient(context, CHUNK_TIMEOUT_TICKS, "The client should have the block entity of " + name,
                            minecraft -> minecraft.level != null && minecraft.level.getBlockEntity(core) instanceof FelledMessTile);
                    context.waitTicks(10);
                    context.takeScreenshot(name + "-command");

                    if (mess.pose().hulk())
                    {
                        from(context, server, in, mess, 11, 0, 1, 4, name + "-far");
                        from(context, server, in, mess, 5, 3, 1, 4, name + "-aside");
                        from(context, server, in, mess, 4, 0, 4, 5, name + "-close");
                        from(context, server, in, mess, 5, -5, 1, 1, name + "-foot");
                        from(context, server, in, mess, -14, 4, 5, 4, name + "-outside");
                    }
                    else
                    {
                        from(context, server, in, mess, 4, 2, 0.6, 0.8, name + "-ahead");
                        from(context, server, in, mess, -3, 3, 2, 0.4, name + "-behind");
                    }
                }

                // The hall whole, from its way in, as it is lit and under night vision
                int[] hall = citadel.hall();
                double x = citadel.axis() + 0.5;
                server.runCommand(in + aimedPose(x, hall[1] + 3, hall[5] - 1, x, hall[1] + 3, hall[2]));
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.waitTicks(10);
                context.takeScreenshot("shores-felled-hall");
                server.runCommand("effect give @a minecraft:night_vision 1000 0 true");
                context.waitTicks(10);
                context.takeScreenshot("shores-felled-hall-lit");
                from(context, server, in, felled.getFirst(), 7, 2, 2, 4, "shores-felled-hulk-lit");
                server.runCommand("effect clear @a minecraft:night_vision");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Pictures one from so far ahead of it, to its right and over its feet, looking at a height over them. */
    private static void from(ClientGameTestContext context, TestServerContext server, String in, FelledMess mess, double ahead, double right, double up,
            double lookUp, String name)
    {
        int facing = mess.facing();
        int side = facing + 1 & 3;
        double x = mess.x() + 0.5;
        double z = mess.z() + 0.5;
        server.runCommand(in + aimedPose(x + ahead * Compass.dx(facing) + right * Compass.dx(side), mess.y() + up,
                z + ahead * Compass.dz(facing) + right * Compass.dz(side), x, mess.y() + lookUp, z));
        context.waitTicks(10);
        context.takeScreenshot(name);
    }

    private static long cracked(net.minecraft.server.MinecraftServer minecraft, FelledMess mess)
    {
        var level = VoidShores.level(minecraft);
        return BlockPos.betweenClosedStream(mess.x() - 5, mess.y() - 3, mess.z() - 5, mess.x() + 5, mess.y() + 12, mess.z() + 5)
                .filter(pos -> level.getBlockState(pos).is(ShoresContent.CITADEL_CRACKED_ASHLAR)).count();
    }
}
