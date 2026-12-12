package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.Captive;
import net.voxelindustry.voidheart.common.content.shores.army.MusterState;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A muster's pens, kilns and waves on real blocks: its first pen holds the captives the plan put there, one freed by a hand laid on it is gone from the pen
 * and from the muster's count, and a broken crucible leaves two kilns standing. Its wave then forms on the drill yard as two thirds of a full one, marches
 * out of the gatehouse and, called back, walks in again and is gone. A second wave sent to the strand stays clear of the tide once it rises. Takes pictures of
 * the pen, the crucible, the column coming out of the gate and the wave at the tide's edge.
 */
public class ShoresWaveClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    OUT_OF_GATE_TICKS   = 6000;
    private static final int    BACK_IN_TICKS       = 4000;
    private static final int    TO_THE_TIDE_TICKS   = 6000;
    private static final int    TIDE_GRACE_TICKS    = 100;
    private static final int    TIDE_WATCH_TICKS    = 600;
    private static final int    TIDE_SAMPLE_TICKS   = 10;
    private static final double PEN_SEARCH          = 6;
    private static final double OVER_CAPTIVE        = 2.1;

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

                server.runCommand("execute as @a run voidheart shores pen " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-wave-pen");

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var muster = plan.muster(DOMINION);
                var army = plan.army(DOMINION);
                var penned = army.captives().stream().filter(captive -> captive.pit() == 0).toList();
                server.runOnServer(minecraft -> checkPen(minecraft, muster, penned));
                closeUp(context, server, penned.getFirst(), army.captives().indexOf(penned.getFirst()));
                freeOne(context, server, penned.getFirst(), army.captives().indexOf(penned.getFirst()));
                breakAKiln(context, world, server, muster);

                waveOutOfTheGate(context, world, server, muster, army.captives().size());
                waveToTheTide(context, world, server, muster);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The first pen holds every captive the plan put in it, each of its origin. */
    private static void checkPen(MinecraftServer minecraft, ShoresMuster muster, List<ShoresArmy.Captive> penned)
    {
        var level = VoidShores.level(minecraft);
        int[] pen = muster.pits().getFirst();
        var found = level.getEntitiesOfClass(Captive.class, new AABB(new BlockPos(pen[0], pen[1], pen[2])).inflate(PEN_SEARCH));
        expect(found.size() == penned.size(), "The first pen should hold its " + penned.size() + " captives, not " + found.size());
        for (var captive : found)
        {
            var held = penned.stream().filter(one -> Math.abs(one.x() + 0.5 - captive.getX()) < 3 && Math.abs(one.z() + 0.5 - captive.getZ()) < 3)
                    .findFirst();
            expect(held.isPresent(), "A captive at " + captive.blockPosition() + " should be one the plan put in the pen");
            expect(captive.dominion() == DOMINION, "A captive should be held by its own dominion's muster");
        }
    }

    /** A captive from a few steps off, at its height, its face turned to the camera. */
    private static void closeUp(ClientGameTestContext context, TestServerContext server, ShoresArmy.Captive held, int number)
    {
        var at = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getEntitiesOfClass(Captive.class,
                new AABB(new BlockPos(held.x(), held.y(), held.z())).inflate(PEN_SEARCH), one -> one.captive() == number).getFirst().position());
        server.runOnServer(minecraft -> VoidShores.level(minecraft).getEntitiesOfClass(Captive.class,
                new AABB(new BlockPos(held.x(), held.y(), held.z())).inflate(PEN_SEARCH), one -> one.captive() == number).getFirst().setNoAi(true));
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(at.x + 1.5, at.y + 0.2, at.z + 2.2, at.x, at.y + 1.3, at.z));
        server.runOnServer(minecraft ->
        {
            var captive = VoidShores.level(minecraft).getEntitiesOfClass(Captive.class, new AABB(new BlockPos(held.x(), held.y(), held.z())).inflate(PEN_SEARCH),
                    one -> one.captive() == number).getFirst();
            float yaw = (float) Math.toDegrees(Math.atan2(-1.5, 2.2));
            captive.setYRot(yaw);
            captive.setYHeadRot(yaw);
            captive.setYBodyRot(yaw);
        });
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("shores-wave-captive");
        server.runOnServer(minecraft -> VoidShores.level(minecraft).getEntitiesOfClass(Captive.class,
                new AABB(new BlockPos(held.x(), held.y(), held.z())).inflate(PEN_SEARCH), one -> one.captive() == number).getFirst().setNoAi(false));
    }

    /** A hand laid on a captive frees it: it is gone from its pen and from its muster's count. */
    private static void freeOne(ClientGameTestContext context, TestServerContext server, ShoresArmy.Captive held, int number)
    {
        server.runCommand("gamemode creative @a");
        // Held still and looked down on from just over its head, where nothing else stands between
        var captive = server.computeOnServer(minecraft ->
        {
            var one = VoidShores.level(minecraft).getEntitiesOfClass(Captive.class, new AABB(new BlockPos(held.x(), held.y(), held.z())).inflate(PEN_SEARCH),
                    each -> each.captive() == number).stream().findFirst().orElseThrow(() -> new AssertionError("Captive " + number + " should be in its pen"));
            one.setNoAi(true);
            return new Object[] { one.getId(), one.position() };
        });
        int id = (int) captive[0];
        var at = (Vec3) captive[1];
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(at.x, at.y + OVER_CAPTIVE, at.z, at.x, at.y + 1, at.z));
        fly(server);
        waitForClient(context, SETTLE_TICKS * 2, "The crosshair should rest on captive " + number,
                minecraft -> minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity().getId() == id);
        rightClick(context);
        waitFor(context, server, SETTLE_TICKS, "A freed captive should come apart and be gone", minecraft -> VoidShores.level(minecraft).getEntity(id) == null);
        server.runOnServer(minecraft -> expect(MusterState.get(minecraft).gone(DOMINION, number), "A freed captive should be gone from its muster's count"));
        server.runCommand("gamemode spectator @a");
    }

    /** Keeps a creative player up where they were put, since landing ends creative flight. */
    private static void fly(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    /** The first kiln's crucible stands on its hearth; broken, it leaves its muster two kilns. */
    private static void breakAKiln(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresMuster muster)
    {
        server.runCommand("execute as @a run voidheart shores kiln " + DOMINION);
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        int[] kiln = muster.kilns().getFirst();
        var pos = new BlockPos(kiln[0], kiln[1], kiln[2]);
        var eye = server.computeOnServer(minecraft -> player(minecraft).position());
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(eye.x, eye.y, eye.z, kiln[0] + 0.5, kiln[1] + 0.5, kiln[2] + 0.5));
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot("shores-wave-kiln");
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            expect(level.getBlockState(pos).is(ShoresContent.KILN_CRUCIBLE), "A crucible should stand on the first kiln's hearth at " + pos);
            level.destroyBlock(pos, false);
            expect(MusterState.get(minecraft).kilnsStanding(DOMINION) == ShoresMuster.KILNS - 1, "A broken crucible should leave its muster two kilns");
        });
    }

    /** Two kilns' worth of Taken form on the yard and come out of the gatehouse; called back, they walk in at the gate and are gone. */
    private static void waveOutOfTheGate(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresMuster muster,
                                         int captives)
    {
        int axis = muster.axis();
        int gateInland = ShoresMuster.CAMP_START;
        double feetZ = -(gateInland - 18) + 0.5;
        double feetX = axis + 10.5;
        server.runCommand("gamemode creative @a");
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + feetX + " 200 " + feetZ);
        context.waitTicks(SETTLE_TICKS);
        int ground = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(feetX),
                (int) Math.floor(feetZ)));
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, ground, feetZ, axis + 0.5,
                muster.floorAt(gateInland) + 2, -gateInland + 0.5));
        context.waitTicks(SETTLE_TICKS);
        server.runCommand("execute as @a run voidheart shores wave " + DOMINION);
        int expected = ShoresArmy.waveSize(ShoresMuster.KILNS - 1, captives - 1);
        server.runOnServer(minecraft ->
        {
            var wave = MusterWaves.wave(DOMINION);
            expect(wave != null && wave.size() == expected, "Two kilns standing should send a wave of " + expected + ", not " + (wave == null ? 0 : wave.size()));
        });

        waitFor(context, server, OUT_OF_GATE_TICKS, () -> "The wave should march out of the gatehouse, " + describe(server), minecraft ->
                waveTaken(minecraft).stream().anyMatch(taken -> -taken.getZ() < gateInland - 2));
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS * 2);
        context.takeScreenshot("shores-wave-gate");
        server.runOnServer(minecraft -> expect(MusterWaves.wave(DOMINION) != null
                                               && MusterWaves.wave(DOMINION).members().size() == expected, "Every Taken of the wave should march out"));

        // Called back with nobody near the gate, every one walks back in and is gone
        server.runOnServer(minecraft -> MusterWaves.recall(VoidShores.level(minecraft), DOMINION));
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + (axis + 60.5) + " 200 " + (-(gateInland - 60) + 0.5));
        waitFor(context, server, BACK_IN_TICKS, () -> "The wave should walk back in at its gate, " + describe(server), minecraft -> waveTaken(minecraft).isEmpty());
    }

    /**
     * A wave sent to someone seen on the strand marches to the road's end; the tide rising as it nears, it draws back and spreads round them clear of the
     * tide's line, and stays clear while it hunts.
     */
    private static void waveToTheTide(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresMuster muster)
    {
        int axis = muster.axis();
        server.runCommand("voidheart shores muster mend " + DOMINION);
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + (axis + 6.5) + " 200 -19.5");
        context.waitTicks(SETTLE_TICKS);
        int strand = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, axis + 6, -20));
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + (axis + 6.5) + " " + strand + " -19.5");
        context.waitTicks(2);
        server.runCommand("execute as @a run voidheart shores wave " + DOMINION);

        // Watched from inland, beside the road's end
        double feetX = axis + 16.5;
        double feetZ = -66.5;
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + feetX + " 200 " + feetZ);
        context.waitTicks(SETTLE_TICKS);
        int ground = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(feetX),
                (int) Math.floor(feetZ)));
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, ground + 4, feetZ, axis + 6.5, strand, -40));
        fly(server);

        waitFor(context, server, TO_THE_TIDE_TICKS, () -> "The wave should near the road's end, " + describe(server), minecraft ->
        {
            var wave = MusterWaves.wave(DOMINION);
            return wave != null && wave.phase() == MusterWaves.Phase.MARCHING && wave.head() < ShoresMuster.ROAD_START + 15;
        });
        server.runCommand("voidheart shores tide high");
        context.waitTicks(TIDE_GRACE_TICKS);
        for (int watched = 0; watched < TIDE_WATCH_TICKS; watched += TIDE_SAMPLE_TICKS)
        {
            server.runOnServer(minecraft ->
            {
                var level = VoidShores.level(minecraft);
                double line = ShoresTide.line(level.getGameTime() + ShoresClocks.get(minecraft).tideShift());
                for (var taken : waveTaken(minecraft))
                    expect(-taken.getZ() >= line + 1, "A Taken of the wave should keep clear of the tide's line at " + line + ", it stands at " + taken.position());
            });
            context.waitTicks(TIDE_SAMPLE_TICKS);
        }
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.takeScreenshot("shores-wave-tide");
        server.runOnServer(minecraft ->
        {
            var wave = MusterWaves.wave(DOMINION);
            expect(wave != null && wave.phase() != MusterWaves.Phase.MARCHING, "The wave should have broken up round the sighting, " + describe(minecraft));
            MusterWaves.recall(VoidShores.level(minecraft), DOMINION);
        });
        server.runCommand("voidheart shores tide low");
    }

    /** Every Taken out of a muster in a wave, or walking back in from one. */
    private static List<Taken> waveTaken(MinecraftServer minecraft)
    {
        var level = VoidShores.level(minecraft);
        var found = new java.util.ArrayList<Taken>();
        for (var entity : level.getAllEntities())
        {
            if (entity instanceof Taken taken && taken.isAlive() && taken.gate() != null)
                found.add(taken);
        }
        return found;
    }

    private static String describe(TestServerContext server)
    {
        return server.computeOnServer(ShoresWaveClientTest::describe);
    }

    private static String describe(MinecraftServer minecraft)
    {
        var wave = MusterWaves.wave(DOMINION);
        var taken = waveTaken(minecraft);
        return "wave " + (wave == null ? "none" : wave.phase() + " head " + wave.head()) + ", " + taken.size() + " out"
               + (taken.isEmpty() ? "" : ", first at " + taken.getFirst().position() + " ordered to " + taken.getFirst().ordered());
    }
}
