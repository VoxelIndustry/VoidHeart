package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.army.WreckDebris;
import net.voxelindustry.voidheart.common.content.shores.army.WreckEngine;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Wreck-engine on real blocks: it stands at its post at the drill yard's seaward edge, heaves and slams its fists on a survival player just before it,
 * turns round on one far behind it and hurls a piece of itself that strikes them, and takes a blow from behind, on its rune, far harder than one from
 * before it. Takes pictures of the engine at its post, heaving, slamming, its debris in flight and the rune in its back.
 */
public class ShoresWreckEngineClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    SLAM_WAIT_TICKS     = 200;
    private static final int    HURL_WAIT_TICKS     = 400;
    private static final double POST_SEARCH         = 2;
    private static final double NEAR                = 32;
    /** Where the player stands to be slammed, before it, and to be hurled at, behind it inland. */
    private static final double SLAM_FROM           = 2.6;
    private static final int    HURL_FROM           = 14;
    private static final float  HIT                 = 10;
    private static final double BLOW_FROM           = 3;
    private static final int    SWING_TICKS         = 4;
    private static final int    FLIGHT_TICKS        = 8;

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

                server.runCommand("execute as @a run voidheart shores army " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var muster = plan.muster(DOMINION);
                var post = plan.army(DOMINION).posts().stream()
                        .filter(at -> at.kind() == ShoresArmy.Kind.ENGINE && at.x() > muster.axis())
                        .findFirst().orElseThrow();
                double ex = post.x() + 0.5, ez = post.z() + 0.5;
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                // From before it and a little aside, looking up at its bulk
                server.runCommand(in + aimedPose(ex + 3, post.y() + 1.5, ez + 9, ex, post.y() + 1.6, ez));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-wreck-engine-post");
                server.runOnServer(minecraft -> expect(engineAt(minecraft, post, POST_SEARCH) != null, "A Wreck-engine should stand at its post at " + post));

                // The rest of the army held still, a survival player just before it is heaved over and slammed
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    MusterWaves.recall(level, DOMINION);
                    var engine = engineAt(minecraft, post, POST_SEARCH);
                    for (var mob : level.getEntitiesOfClass(ArmyMob.class, engine.getBoundingBox().inflate(NEAR * 2)))
                        mob.setNoAi(mob != engine);
                });
                server.runCommand("effect give @a minecraft:resistance 1000 3 true");
                server.runCommand("gamemode survival @a");
                server.runCommand(in + aimedPose(ex, post.y(), ez + SLAM_FROM, ex, post.y() + 2.2, ez));
                waitFor(context, server, SLAM_WAIT_TICKS, "The engine should heave its fists over a player before it",
                        minecraft -> engineAt(minecraft, post, NEAR).act() == WreckEngine.HEAVING);
                context.waitTicks(WreckEngine.HEAVE * 2 / 3);
                context.takeScreenshot("shores-wreck-engine-heave");
                waitFor(context, server, WreckEngine.HEAVE + SETTLE_TICKS, "The engine's slam should strike the player before it",
                        minecraft -> player(minecraft).getLastHurtByMob() instanceof WreckEngine);
                // Once the client has seen the fists come down
                context.waitTicks(SWING_TICKS);
                context.takeScreenshot("shores-wreck-engine-slam");
                server.runOnServer(GameTestKit::heal);

                // Far behind it, inland: it turns round and hurls a piece of itself, which strikes the player
                int hurlInland = -post.z() + HURL_FROM;
                double hz = -hurlInland + 0.5;
                server.runCommand(in + aimedPose(ex, muster.floorAt(hurlInland), hz, ex, post.y() + 2, ez));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, HURL_WAIT_TICKS, "The engine should turn and hurl a piece of itself at a player far behind it",
                        minecraft -> !VoidShores.level(minecraft).getEntitiesOfClass(WreckDebris.class, new AABB(BlockPos.containing(ex, post.y(), ez)).inflate(NEAR))
                                .isEmpty());
                context.waitTicks(FLIGHT_TICKS);
                context.takeScreenshot("shores-wreck-engine-hurl");
                waitFor(context, server, HURL_WAIT_TICKS, "The hurled piece should strike the player", minecraft ->
                {
                    var source = player(minecraft).getLastDamageSource();
                    return source != null && source.getDirectEntity() instanceof WreckDebris;
                });
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // Held still and facing the sea, it takes a blow from before it and the same blow from behind, on its rune
                float[] dealt = new float[2];
                server.runOnServer(minecraft ->
                {
                    var engine = engineAt(minecraft, post, NEAR);
                    engine.setNoAi(true);
                    engine.setYRot(ShoresArmy.FACING_SEAWARD);
                    engine.setYBodyRot(ShoresArmy.FACING_SEAWARD);
                    engine.setYHeadRot(ShoresArmy.FACING_SEAWARD);
                });
                dealt[0] = blow(context, server, in, post, ex, post.y(), engine -> engine.getZ() + BLOW_FROM);
                dealt[1] = blow(context, server, in, post, ex, post.y(), engine -> engine.getZ() - BLOW_FROM);
                expect(dealt[1] > dealt[0] * 1.8F, "A blow from behind should land far harder than one from before, not " + dealt[1] + " against " + dealt[0]);

                // Its back, the rune lit in the hollow
                server.runCommand("gamemode spectator @a");
                double[] at = new double[3];
                server.runOnServer(minecraft ->
                {
                    var engine = engineAt(minecraft, post, NEAR);
                    at[0] = engine.getX();
                    at[1] = engine.getY();
                    at[2] = engine.getZ();
                });
                server.runCommand(in + aimedPose(at[0] - 2, at[1] + 1.2, at[2] - 5, at[0], at[1] + 1.6, at[2]));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-wreck-engine-rune");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private interface Along
    {
        double z(WreckEngine engine);
    }

    /** Stands the player before or behind the engine and strikes it as them, returning what it took. */
    private static float blow(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, String in,
            ShoresArmy.Post post, double x, double y, Along along)
    {
        double[] z = new double[1];
        server.runOnServer(minecraft -> z[0] = along.z(engineAt(minecraft, post, NEAR)));
        server.runCommand(in + x + " " + y + " " + z[0]);
        context.waitTicks(2);
        return server.computeOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            var engine = engineAt(minecraft, post, NEAR);
            engine.damageCooldownTime = 0;
            engine.setHealth(engine.getMaxHealth());
            float before = engine.getHealth();
            engine.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), HIT);
            return before - engine.getHealth();
        });
    }

    /** The engine posted at a post, within some distance of it. */
    private static @Nullable WreckEngine engineAt(MinecraftServer minecraft, ShoresArmy.Post post, double search)
    {
        var at = new BlockPos(post.x(), post.y(), post.z());
        var found = VoidShores.level(minecraft).getEntitiesOfClass(WreckEngine.class, new AABB(at).inflate(search),
                engine -> engine.isAlive() && at.equals(engine.post()));
        return found.isEmpty() ? null : found.getFirst();
    }
}
