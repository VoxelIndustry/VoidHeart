package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.SealedApparatusTile;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The sealed throne's hall in the Shores: its grille stays down for a player who has seen only the six pilgrims fall and lifts once they have seen the
 * Precentor fall too; inside, the sealed pilgrim hangs pulled apart in its apparatus on the throne, its foot's block entity on both sides. Takes pictures
 * of the grille shut and up, and of the apparatus from before the throne, aside, close, from the way in and fully lit.
 */
public class ShoresSealedClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int MOVE_TICKS          = 200;
    private static final double BEFORE    = 3.5;
    private static final double SEEN_FROM = 9.5;
    /** Where the figure's middle hangs over its foot, in blocks. */
    private static final double FIGURE_MIDDLE = 2.4;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var citadel = ShoresPlan.of(seed).citadel(ShoresLanding.SEALED);
                expect(citadel.bound(), "The east end's citadel should hold the sealed throne");
                var grille = citadel.grille();
                int floor = grille.getFirst()[1];
                int gz = grille.getFirst()[2];
                double middleX = citadel.axis() + 0.5;
                double lookY = floor + (grille.getLast()[1] - floor) / 2.0;
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                // Shut for one who has seen none fall, and told so
                server.runCommand(in + aimedPose(middleX, floor, gz + BEFORE, middleX, lookY, gz + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores pilgrim unseen");
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                server.runCommand("gamemode survival @a");
                context.waitTicks(SETTLE_TICKS * 2);
                server.runCommand(in + aimedPose(middleX, floor, gz + SEEN_FROM, middleX, lookY, gz + 0.5));
                hideGui(context, false);
                context.waitTicks(5);
                context.takeScreenshot("shores-sealed-grille-shut");
                hideGui(context, true);
                server.runOnServer(minecraft ->
                {
                    expect(down(minecraft, grille) == grille.size(), "The sealed throne's grille should stay down for one who has seen none fall");
                    expect(walkInto(minecraft, middleX, floor, gz) > gz + 1, "The sealed throne's grille should stop the player walking into it");
                });

                // The six alone don't lift it
                server.runCommand("execute as @a run voidheart shores pilgrim seen");
                server.runCommand(in + aimedPose(middleX, floor, gz + BEFORE, middleX, lookY, gz + 0.5));
                context.waitTicks(SETTLE_TICKS * 2);
                server.runOnServer(minecraft -> expect(down(minecraft, grille) == grille.size(),
                        "The sealed throne's grille should stay down for one who has seen the six fall but not the Precentor"));

                // The Precentor's fall lifts it
                server.runCommand("execute as @a run voidheart shores pilgrim seen precentor");
                waitFor(context, server, MOVE_TICKS, "The sealed throne's grille should lift for one who has seen the Precentor fall",
                        minecraft -> down(minecraft, grille) == 0);
                context.waitTicks(5);
                context.takeScreenshot("shores-sealed-grille-up");
                server.runOnServer(minecraft -> expect(walkInto(minecraft, middleX, floor, gz) < gz, "The player should walk under the lifted grille"));

                // The apparatus on the throne, its foot's block entity on both sides
                int[] foot = citadel.apparatus();
                var footPos = new BlockPos(foot[0], foot[1], foot[2]);
                server.runCommand("gamemode spectator @a");
                double fx = foot[0] + 0.5;
                double fz = foot[2] + 0.5;
                double figureY = foot[1] + FIGURE_MIDDLE;
                look(context, server, in, fx, foot[1] + 0.8, fz + 7, fx, figureY, fz);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    expect(level.getBlockState(footPos).is(ShoresContent.SEALED_APPARATUS), "The apparatus's foot should stand on the sealed throne's seat");
                    expect(level.getBlockEntity(footPos) instanceof SealedApparatusTile, "The apparatus's foot should hold its block entity");
                });
                waitForClient(context, CHUNK_TIMEOUT_TICKS, "The client should have the apparatus's block entity",
                        minecraft -> minecraft.level != null && minecraft.level.getBlockEntity(footPos) instanceof SealedApparatusTile);
                context.waitTicks(10);
                context.takeScreenshot("shores-sealed-apparatus");
                look(context, server, in, fx + 5, foot[1] + 1.5, fz + 5, fx, figureY, fz);
                context.takeScreenshot("shores-sealed-apparatus-aside");
                look(context, server, in, fx - 1.2, foot[1] + 2.2, fz + 3.2, fx, foot[1] + 3.6, fz);
                context.takeScreenshot("shores-sealed-apparatus-close");
                int[] hall = citadel.hall();
                look(context, server, in, fx, hall[1], hall[5] - 1, fx, figureY, fz);
                context.takeScreenshot("shores-sealed-apparatus-far");
                server.runCommand("effect give @a minecraft:night_vision 1000 0 true");
                look(context, server, in, fx, foot[1] + 0.8, fz + 7, fx, figureY, fz);
                context.takeScreenshot("shores-sealed-apparatus-lit");
                server.runCommand("effect clear @a minecraft:night_vision");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void look(ClientGameTestContext context, TestServerContext server, String in, double x, double y, double z, double atX, double atY,
            double atZ)
    {
        server.runCommand(in + aimedPose(x, y, z, atX, atY, atZ));
        context.waitTicks(10);
    }

    private static ServerLevel level(MinecraftServer minecraft)
    {
        return VoidShores.level(minecraft);
    }

    private static BlockPos cell(int[] cell)
    {
        return new BlockPos(cell[0], cell[1], cell[2]);
    }

    private static int down(MinecraftServer minecraft, List<int[]> grille)
    {
        return (int) grille.stream().filter(cell -> level(minecraft).getBlockState(cell(cell)).is(ShoresContent.PRECENTOR_GRILLE)).count();
    }

    /** Stands the player just before the grille and has them walk three blocks on inland, returning where they end up. */
    private static double walkInto(MinecraftServer minecraft, double x, int floor, int gz)
    {
        var player = player(minecraft);
        player.teleportTo(level(minecraft), x, floor, gz + 1.5, Set.of(), 180, 0, true);
        player.move(MoverType.SELF, new Vec3(0, 0, -3));
        double z = player.getZ();
        player.teleportTo(level(minecraft), x, floor, gz + BEFORE, Set.of(), 180, 0, true);
        return z;
    }
}
