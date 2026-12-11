package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.content.shores.army.Herald;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A muster's heralds on real blocks: one stands at each of its posts on the seaward wall, one seeing a survival player inside the camp raises its horn,
 * struck, takes nobody for its target, and killed before it sounds it, calls nothing. Another left to sound it calls the muster's wave, which marches
 * down the road only as far as the player inside the gate and, called back, walks to the gate along the camp's floor. Takes pictures of a herald at its
 * post, one with its horn raised, and the wave come down to the gate.
 */
public class ShoresHeraldClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    RAISE_TICKS         = 100;
    private static final int    CALL_TICKS          = 200;
    private static final int    MARCH_TICKS         = 6000;
    private static final int    HUNT_TICKS          = 1200;
    private static final double POST_SEARCH         = 2;
    private static final double NEAR_GATE           = 100;
    private static final int    WALK_OFF            = 4;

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

                server.runCommand("execute as @a run voidheart shores herald " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var muster = plan.muster(DOMINION);
                var near = plan.army(DOMINION).posts().stream()
                        .filter(post -> post.kind() == ShoresArmy.Kind.WALL && Math.abs(post.x() - muster.axis()) < 20)
                        .toList();
                expect(near.size() == 2, "Two heralds should stand on the wall either side of the gate, not " + near.size());
                var east = near.stream().filter(post -> post.x() > muster.axis()).findFirst().orElseThrow();
                var west = near.stream().filter(post -> post.x() < muster.axis()).findFirst().orElseThrow();
                // From over the camp behind it, its horn slung on its back as it watches the strand
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(east.x() + 3.5, east.y() + 0.5, east.z() - 3.5,
                        east.x() + 0.5, east.y() + 1.2, east.z() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-herald-post");
                server.runOnServer(minecraft ->
                {
                    for (var post : near)
                        expect(heraldAt(minecraft, post) != null, "A herald should stand at its post on the wall at " + post);
                    // Only the one east of the gate keeps watch, so each call is that one's
                    for (var herald : VoidShores.level(minecraft).getEntitiesOfClass(Herald.class, gateBox(muster)))
                        herald.setNoAi(herald != heraldAt(minecraft, east));
                });

                // Seen from along the wall's walk, a few steps east of it
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(east.x() + WALK_OFF + 0.5, east.y(), east.z() + 0.5,
                        east.x() + 0.5, east.y() + 1.4, east.z() + 0.5));
                server.runCommand("gamemode survival @a");
                waitFor(context, server, RAISE_TICKS, "The herald should raise its horn at a survival player inside the camp", minecraft ->
                {
                    var herald = heraldAt(minecraft, east);
                    return herald != null && herald.isCalling();
                });
                context.waitTicks(Herald.WIND / 4);
                context.takeScreenshot("shores-herald-calling");

                // Killed with its horn still raised, it calls nothing
                server.runOnServer(minecraft ->
                {
                    var herald = heraldAt(minecraft, east);
                    expect(herald != null && herald.winding() > 0, "The herald should still be raising its horn");
                    herald.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 1);
                    expect(herald.getTarget() == null, "A struck herald should take nobody for its target, not " + herald.getTarget());
                    herald.kill(VoidShores.level(minecraft));
                });
                context.waitTicks(Herald.WIND + SETTLE_TICKS);
                server.runOnServer(minecraft -> expect(MusterWaves.wave(DOMINION) == null, "A herald killed before it sounds should call no wave"));

                // The one west of the gate sounds it, and the wave comes down the road to the player inside the gate
                server.runCommand("execute as @a run voidheart shores herald " + DOMINION);
                var sighting = server.computeOnServer(minecraft -> player(minecraft).position());
                double gateStop = server.computeOnServer(minecraft -> ShoresMarch.headStop(muster, sighting.x, -sighting.z,
                        ShoresTide.line(VoidShores.level(minecraft).getGameTime() + ShoresClocks.get(minecraft).tideShift())));
                expect(ShoresMarch.inCamp(muster, sighting.x, -sighting.z), "The herald command should stand the player inside the camp, not at " + sighting);
                expect(gateStop >= ShoresMuster.CAMP_START && gateStop < ShoresMarch.formingHead(muster),
                        "A wave called to someone inside the gate should march to a stop by the gate, not to " + gateStop);
                server.runOnServer(minecraft ->
                {
                    var herald = heraldAt(minecraft, west);
                    expect(herald != null, "The herald west of the gate should stand at its post");
                    herald.setNoAi(false);
                });
                waitFor(context, server, CALL_TICKS, "The second herald's horn should call the muster's wave", minecraft -> MusterWaves.wave(DOMINION) != null);
                server.runOnServer(minecraft ->
                {
                    var wave = MusterWaves.wave(DOMINION);
                    expect(Math.abs(wave.stop() - gateStop) < 1e-6, "A wave called to someone inside the gate should stop at " + gateStop + ", not at " + wave.stop());
                });
                server.runCommand("gamemode spectator @a");
                int gateInland = ShoresMuster.CAMP_START + 4;
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(muster.axis() + 3.5, muster.floorAt(gateInland) + 2,
                        -gateInland + 0.5, muster.axis() + 0.5, muster.floorAt(gateInland + 20) + 1, -(gateInland + 20) + 0.5));
                waitFor(context, server, MARCH_TICKS, () -> "The wave's front rank should come down the road to the gate, " + describe(server), minecraft ->
                {
                    var wave = MusterWaves.wave(DOMINION);
                    return wave != null && wave.phase() != MusterWaves.Phase.FORMING && wave.phase() != MusterWaves.Phase.MARCHING
                           && Math.abs(wave.head() - gateStop) < 1e-6 && frontRankAt(minecraft, wave, gateStop);
                });
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-herald-wave");

                // Called back once spread over the camp's floor, each walks along it to the gate rather than out of the camp and round
                waitFor(context, server, HUNT_TICKS, () -> "The wave should spread round the player and hunt, " + describe(server),
                        minecraft -> MusterWaves.wave(DOMINION) != null && MusterWaves.wave(DOMINION).phase() == MusterWaves.Phase.HUNTING);
                var members = server.computeOnServer(minecraft ->
                {
                    var ids = MusterWaves.wave(DOMINION).members();
                    MusterWaves.recall(VoidShores.level(minecraft), DOMINION);
                    return ids;
                });
                waitFor(context, server, SETTLE_TICKS, "Each of the wave called back should make for its gate", minecraft -> members.stream()
                        .allMatch(id -> !(VoidShores.level(minecraft).getEntity(id) instanceof ArmyMob taken) || taken.ordered() != null));
                server.runOnServer(minecraft ->
                {
                    for (var id : members)
                    {
                        if (VoidShores.level(minecraft).getEntity(id) instanceof ArmyMob taken && ShoresMarch.inCamp(muster, taken.getX(), -taken.getZ() - 1))
                            expect(-taken.ordered().z >= ShoresMuster.CAMP_START, "One of the wave inside the camp at " + taken.position()
                                    + " should walk to the gate along the camp's floor, not out of the camp to " + taken.ordered());
                    }
                });
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static AABB gateBox(ShoresMuster muster)
    {
        return new AABB(new BlockPos(muster.axis(), muster.floorAt(ShoresMuster.CAMP_START), -ShoresMuster.CAMP_START)).inflate(NEAR_GATE);
    }

    private static @Nullable Herald heraldAt(MinecraftServer minecraft, ShoresArmy.Post post)
    {
        List<Herald> found = VoidShores.level(minecraft).getEntitiesOfClass(Herald.class,
                new AABB(new BlockPos(post.x(), post.y(), post.z())).inflate(POST_SEARCH), Herald::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Whether the wave's front rank stands at a depth inland, no further from it than a rank may straggle. */
    private static boolean frontRankAt(MinecraftServer minecraft, MusterWaves.Wave wave, double inland)
    {
        var members = wave.members();
        for (int member = 0; member < Math.min(ShoresMarch.FILES, members.size()); member++)
        {
            var taken = VoidShores.level(minecraft).getEntity(members.get(member));
            if (taken == null || Math.abs(-taken.getZ() - inland) > ShoresMarch.STRAGGLE + 1)
                return false;
        }
        return !members.isEmpty();
    }

    private static String describe(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var wave = MusterWaves.wave(DOMINION);
            if (wave == null)
                return "no wave";
            var front = wave.members().stream().limit(ShoresMarch.FILES).map(id -> VoidShores.level(minecraft).getEntity(id))
                    .map(taken -> taken == null ? "gone" : String.valueOf(taken.position())).toList();
            return wave.phase() + " head " + wave.head() + " stop " + wave.stop() + ", " + wave.members().size() + " out, front rank at " + front;
        });
    }
}
