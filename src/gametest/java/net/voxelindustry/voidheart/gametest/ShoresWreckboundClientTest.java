package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.content.shores.natives.Wreckbound;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresNatives;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreck;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Wreckbound on real blocks: it stands inside its wreck in its world's stuff, turns on a survival player who comes in, binds them with its blow and hauls
 * them back when they step away, keeps to its wreck when they run, turns on one of the army in its bounds, and mends with nobody to fight. Takes pictures of
 * it in its wreck and of it binding someone.
 */
public class ShoresWreckboundClientTest implements FabricClientGameTest
{
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    STRIKE_WAIT_TICKS   = 400;
    private static final int    HAUL_TICKS          = 20;
    private static final int    SNAP_WAIT_TICKS     = 10;
    private static final int    RUN_TICKS           = 100;
    private static final int    ARMY_WAIT_TICKS     = 200;
    private static final int    MEND_TICKS          = 3 * Wreckbound.MEND_EVERY + 5;
    private static final double SEARCH              = 3;
    private static final double AWAY                = 6;
    private static final double HAULED              = 1;
    private static final double VIEW                = 4;
    private static final double RUN                 = 24;
    private static final float  WOUND               = 30;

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
                var plan = ShoresPlan.of(seed);
                // An inland wreck's Wreckbound, with a clear way out of its wreck to step along
                Found found = null;
                for (int dominion = 0; dominion < ShoresPlan.DOMINIONS && found == null; dominion++)
                {
                    var wrecks = plan.wrecks(dominion).wrecks();
                    for (var stand : plan.natives(dominion).stands())
                    {
                        if (stand.kind() != ShoresNatives.Kind.WRECKBOUND || wrecks.get(stand.wreck()).tide())
                            continue;
                        int[] way = clearWay(wrecks.get(stand.wreck()), stand);
                        if (way != null)
                        {
                            found = new Found(stand, wrecks.get(stand.wreck()), way);
                            break;
                        }
                    }
                }
                expect(found != null, "Some inland wreck should keep a Wreckbound with a clear way out");
                var stand = found.stand();
                var wreck = found.wreck();
                int[] way = found.way();
                double bx = stand.x() + 0.5, by = stand.y(), bz = stand.z() + 0.5;
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                server.runCommand(in + aimedPose(bx + 5, by + 6, bz + 5, bx, by + 1.2, bz));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.waitTicks(SETTLE_TICKS);
                server.runCommand("gamemode creative @a");
                waitFor(context, server, SETTLE_TICKS * 2, "A Wreckbound should stand inside its wreck at " + stand, minecraft -> wreckbound(minecraft, stand) != null);
                server.runOnServer(minecraft ->
                {
                    var bound = wreckbound(minecraft, stand);
                    expect(bound.origin() == TakenOrigin.ofWreck(wreck), "The Wreckbound should wear its wreck's world, not " + bound.origin());
                    expect(bound.inBounds(bound.position(), 0), "The Wreckbound should stand within its wreck");
                });
                context.takeScreenshot("shores-wreckbound-wreck");
                // Up close along its way out, in the creative mode it leaves be
                server.runCommand(in + aimedPose(bx + way[0] * VIEW, by, bz + way[1] * VIEW, bx, by + 1.4, bz));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-wreckbound-near");

                // A survival player who comes in is struck and bound
                server.runCommand("effect give @a minecraft:resistance 1000 3 true");
                server.runCommand("gamemode survival @a");
                server.runCommand(in + aimedPose(bx + way[0] * 1.5, by, bz + way[1] * 1.5, bx, by + 1.6, bz));
                long[] struck = new long[1];
                waitFor(context, server, STRIKE_WAIT_TICKS, "The Wreckbound should strike and bind a player who comes in", minecraft ->
                {
                    heal(minecraft);
                    var bound = wreckbound(minecraft, stand);
                    struck[0] = VoidShores.level(minecraft).getGameTime();
                    return bound != null && bound.bound() == player(minecraft);
                });

                // Stepping away, they are hauled back toward where it stood as they stepped, whether or not it follows
                double ox = bx + way[0] * AWAY, oz = bz + way[1] * AWAY;
                server.runCommand(in + aimedPose(ox, by, oz, bx, by + 1.6, bz));
                double[] haul = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var bound = wreckbound(minecraft, stand);
                    return new double[] { bound.getX(), bound.getZ(), Math.hypot(player.getX() - bound.getX(), player.getZ() - bound.getZ()), 0 };
                });
                context.waitTicks(2);
                context.takeScreenshot("shores-wreckbound-binding");
                waitFor(context, server, HAUL_TICKS, () -> "A bound player should be hauled back toward where the Wreckbound stood, but came only " + haul[3]
                        + " of " + haul[2] + " blocks nearer", minecraft ->
                {
                    heal(minecraft);
                    var player = player(minecraft);
                    haul[3] = Math.max(haul[3], haul[2] - Math.hypot(player.getX() - haul[0], player.getZ() - haul[1]));
                    return haul[3] >= HAULED;
                });

                // Run well clear while still bound, the binding snaps long before it would lapse
                server.runOnServer(minecraft -> expect(wreckbound(minecraft, stand).bound() == player(minecraft) && !player(minecraft).isCreative(),
                        "The survival player should still be bound before running clear"));
                server.runCommand(in + (bx + way[0] * RUN) + " " + (by + 2) + " " + (bz + way[1] * RUN));
                waitFor(context, server, SNAP_WAIT_TICKS, "The binding should snap once they are far off", minecraft -> wreckbound(minecraft, stand).bound() == null);
                server.runOnServer(minecraft -> expect(VoidShores.level(minecraft).getGameTime() < struck[0] + Wreckbound.BIND_TICKS - 1,
                        "The binding should snap on distance, before it would lapse"));
                // And it keeps to its wreck
                server.runCommand("gamemode creative @a");
                context.waitTicks(RUN_TICKS);
                server.runOnServer(minecraft ->
                {
                    var bound = wreckbound(minecraft, stand);
                    expect(bound.inBounds(bound.position(), Wreckbound.SLACK + 1), "The Wreckbound should keep to its wreck, not stand at " + bound.position());
                });

                // One of the army in its bounds is fought too
                server.runCommand(in + aimedPose(bx + 5, by + 6, bz + 5, bx, by + 1.2, bz));
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var taken = VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.COMMAND);
                    taken.snapTo(bx + way[0] * 1.5, by, bz + way[1] * 1.5, 0, 0);
                    taken.setNoAi(true);
                    taken.addTag("wreckbound_test");
                    level.addFreshEntity(taken);
                });
                waitFor(context, server, ARMY_WAIT_TICKS, "The Wreckbound should turn on one of the army in its wreck", minecraft ->
                {
                    var target = wreckbound(minecraft, stand).getTarget();
                    return target != null && target.getType() == VoidHeartEntities.TAKEN;
                });
                server.runCommand("kill @e[tag=wreckbound_test]");

                // With nobody to fight, it mends
                float[] wounded = new float[1];
                server.runOnServer(minecraft ->
                {
                    var bound = wreckbound(minecraft, stand);
                    bound.setTarget(null);
                    bound.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().generic(), WOUND);
                    wounded[0] = bound.getHealth();
                });
                context.waitTicks(MEND_TICKS);
                server.runOnServer(minecraft ->
                {
                    float now = wreckbound(minecraft, stand).getHealth();
                    expect(now >= wounded[0] + 2 * Wreckbound.MEND, "A Wreckbound with nobody to fight should mend, from " + wounded[0] + " to " + now);
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private record Found(ShoresNatives.Stand stand, ShoresWreck wreck, int[] way)
    {
    }

    /** A straight way from where it stands, along x or z, clear for a player to stand and walk for {@link #AWAY} blocks, or null. */
    private static int @Nullable [] clearWay(ShoresWreck wreck, ShoresNatives.Stand stand)
    {
        for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
        {
            boolean clear = true;
            for (int step = 1; step <= AWAY + 1 && clear; step++)
            {
                int x = stand.x() + way[0] * step, z = stand.z() + way[1] * step;
                clear = wreck.covers(x, z) && wreck.land(x, z) == stand.y() - 1 && wreck.code(x, stand.y(), z) == 0 && wreck.code(x, stand.y() + 1, z) == 0;
            }
            if (clear)
                return way;
        }
        return null;
    }

    private static @Nullable Wreckbound wreckbound(MinecraftServer minecraft, ShoresNatives.Stand stand)
    {
        var at = new BlockPos(stand.x(), stand.y(), stand.z());
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Wreckbound.class, new AABB(at).inflate(SEARCH + 24),
                bound -> bound.isAlive() && at.equals(bound.home()));
        return found.isEmpty() ? null : found.getFirst();
    }
}
