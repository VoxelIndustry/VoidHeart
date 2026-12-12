package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Backwash on the real coast: with the tide high, one rises out of it near a survival player at its edge, rears, seizes them and drags them seaward, and
 * lets go and sinks away once struck hard enough. Takes pictures of it rising, rearing and holding.
 */
public class ShoresBackwashClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 3;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    RISE_WAIT_TICKS     = 900;
    private static final int    SEIZE_WAIT_TICKS    = 300;
    private static final int    DRAG_TICKS          = 20;
    private static final int    SEIZED_TICKS        = 2;
    private static final double DRAGGED             = 1.0;
    private static final double NEAR                = 10;
    /** How far from the tide's edge the player stands, inland. */
    private static final double ASHORE              = 0.5;
    private static final float  STRIKE              = 12;
    /** How far past the Backwash a held player looks down, for the picture from behind them. */
    private static final double PAST                = 3;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("voidheart shores tide high");

                var landing = VoidShores.landing(DOMINION);
                double x = landing.getX() + 0.5, z = -(ShoresTerrain.TIDE + ASHORE);
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                server.runCommand(in + aimedPose(x, landing.getY() + 4, z, x, landing.getY(), z + 6));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                int ground = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(x),
                        (int) Math.floor(z)));
                server.runCommand(in + aimedPose(x, ground, z, x, ground, z + 6));
                server.runCommand("effect give @a minecraft:resistance 1000 3 true");
                server.runCommand("gamemode survival @a");

                // The high tide raises one seaward of a survival player at its edge, and the test follows the first that rises within reach of them
                int[] id = { -1 };
                waitFor(context, server, RISE_WAIT_TICKS, "A Backwash should rise out of the high tide within reach of a player at its edge", minecraft ->
                {
                    heal(minecraft);
                    var player = player(minecraft);
                    VoidShores.level(minecraft).getEntitiesOfClass(Backwash.class, new AABB(player.blockPosition()).inflate(NEAR),
                            backwash -> backwash.isAlive() && backwash.state() != Backwash.SINKING && reaches(backwash, player))
                            .stream().findFirst().ifPresent(backwash -> id[0] = backwash.getId());
                    return id[0] >= 0;
                });
                look(context, server, in, id[0]);
                context.waitTicks(Backwash.RISE_TICKS / 2);
                context.takeScreenshot("shores-backwash-rising");
                server.runOnServer(minecraft ->
                {
                    var backwash = backwash(minecraft, id[0]);
                    var player = player(minecraft);
                    expect(backwash.getZ() > player.getZ(), "A Backwash should rise seaward of the player, at " + backwash.position() + " for " + player.position());
                });

                // Within its reach it rears back, then seizes them
                waitFor(context, server, SEIZE_WAIT_TICKS, "The Backwash should rear back at a player within its reach", minecraft ->
                {
                    heal(minecraft);
                    var backwash = backwash(minecraft, id[0]);
                    return backwash != null && backwash.state() == Backwash.REARING;
                });
                look(context, server, in, id[0]);
                context.waitTicks(Backwash.REAR_TICKS / 2);
                context.takeScreenshot("shores-backwash-rearing");
                waitFor(context, server, Backwash.REAR_TICKS * 2, "The Backwash should seize the player after rearing", minecraft ->
                {
                    heal(minecraft);
                    var backwash = backwash(minecraft, id[0]);
                    return backwash != null && backwash.held() == player(minecraft);
                });
                double before = server.computeOnServer(minecraft -> player(minecraft).getZ());
                context.waitTicks(SEIZED_TICKS);
                context.takeScreenshot("shores-backwash-seizing");
                context.waitTicks(DRAG_TICKS - SEIZED_TICKS);
                server.runOnServer(minecraft ->
                {
                    heal(minecraft);
                    double dragged = player(minecraft).getZ() - before;
                    expect(dragged >= DRAGGED, "A held player should be dragged seaward, but moved " + dragged);
                    expect(backwash(minecraft, id[0]).held() == player(minecraft), "The Backwash should still hold the player");
                });
                // From behind and above the one it holds, looking down past them at the arm, so the camera stays over the tide's sheet
                look(context, server, in, id[0], true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(2);
                context.takeScreenshot("shores-backwash-holding");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // Struck hard enough, it lets go and sinks away
                server.runOnServer(minecraft ->
                {
                    var backwash = backwash(minecraft, id[0]);
                    var level = VoidShores.level(minecraft);
                    expect(backwash.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), STRIKE), "The Backwash should take the blow");
                });
                waitFor(context, server, SETTLE_TICKS, "A Backwash struck hard enough should let go and sink", minecraft ->
                {
                    var backwash = backwash(minecraft, id[0]);
                    return backwash != null && backwash.state() == Backwash.SINKING && backwash.held() == null;
                });
                waitFor(context, server, Backwash.SINK_TICKS * 2, "The sunk Backwash should be gone", minecraft -> backwash(minecraft, id[0]) == null);
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Turns the player to face the Backwash where they stand. */
    private static void look(ClientGameTestContext context, TestServerContext server, String in, int id)
    {
        look(context, server, in, id, false);
    }

    /** Turns the player to face the Backwash where they stand, or down past it toward the sand beyond. */
    private static void look(ClientGameTestContext context, TestServerContext server, String in, int id, boolean down)
    {
        double[] at = new double[6];
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var backwash = backwash(minecraft, id);
            at[0] = player.getX();
            at[1] = player.getY();
            at[2] = player.getZ();
            at[3] = backwash.getX();
            at[4] = backwash.getY() + 2;
            at[5] = backwash.getZ();
        });
        if (down)
        {
            double dx = at[3] - at[0], dz = at[5] - at[2], length = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            at[3] = at[0] + dx / length * PAST;
            at[5] = at[2] + dz / length * PAST;
            at[4] = at[1] - PAST * 0.6;
        }
        server.runCommand(in + aimedPose(at[0], at[1], at[2], at[3], at[4], at[5]));
    }

    /** The Backwash the test follows, while it lives. */
    private static @Nullable Backwash backwash(MinecraftServer minecraft, int id)
    {
        return VoidShores.level(minecraft).getEntity(id) instanceof Backwash backwash && backwash.isAlive() ? backwash : null;
    }

    /** Whether a Backwash can rear at a player where they stand, as it judges its reach. */
    private static boolean reaches(Backwash backwash, Player player)
    {
        double dx = player.getX() - backwash.getX(), dz = player.getZ() - backwash.getZ();
        return dx * dx + dz * dz <= Backwash.REACH * Backwash.REACH && Math.abs(player.getY() - backwash.getY()) <= Backwash.REACH_UP + backwash.getBbHeight();
    }
}
