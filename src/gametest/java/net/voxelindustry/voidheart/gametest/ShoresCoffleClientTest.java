package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.shores.CoffleRopes;
import net.voxelindustry.voidheart.common.content.shores.army.Captive;
import net.voxelindustry.voidheart.common.content.shores.army.Coffles;
import net.voxelindustry.voidheart.common.content.shores.army.Herald;
import net.voxelindustry.voidheart.common.content.shores.army.MusterState;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.world.shores.ShoresCoffle;
import net.voxelindustry.voidheart.common.world.shores.ShoresDroves;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A coffle brought down a drove road for review: it forms at the road's start, its captives roped wrist to wrist and of its world's origin, its herald and
 * Taken driving it; one captive freed on the road leaves its rope to drop and crumble and its place in the pens empty; the rest walk through the gate and
 * are let into the pens' empty places, walking to them, and their world has that many fewer people to send. Pictures of it on the road, of the cut rope
 * and of the pens filled again.
 */
public class ShoresCoffleClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How many of the pens' places are emptied for it to fill. */
    private static final int EMPTIED             = 6;
    private static final int FORM_TICKS          = 1200;
    /** How long it walks before the first picture. */
    private static final int WALK_TICKS          = 240;
    /** Ticks after the freeing when the rope has dropped, and while it crumbles. */
    private static final int DROPPED_TICKS       = 10;
    private static final int CRUMBLING_TICKS     = 30;
    /** Slack on its walk's ticks at its pace, for its stops and stragglers. */
    private static final int WALK_SLACK_TICKS    = 2400;
    private static final int PEN_TICKS           = 90 * 20 + 600;
    /** How far from its place in the pens a captive let in may stand once there. */
    private static final double AT_PLACE         = 2.5;
    /** How far to the side of the coffle and above it the close pictures are taken from. */
    private static final double SIDE_SHOT        = 3.2;
    private static final double SHOT_RISE        = 0.6;
    /** Where in the pit the picture of the captive let in is taken from: how high over its floor, and how far toward its seaward side. */
    private static final double PIT_EYE          = 1.2;
    private static final double PIT_BACK         = 2.5;
    /** How far along the road the overview looks either way of its middle, and from how high; how far across the road from a cairn its picture is taken. */
    private static final int    ROAD_LOOK        = 18;
    private static final int    ROAD_RISE        = 7;
    private static final double CAIRN_BACK       = 6;
    /** How far inside the gatehouse the player waits for the coffle, over the road, looking at the first pen. */
    private static final int    GATE_IN          = 6;

    private static final String IN_SHORES = "execute in " + VoidShores.WORLD_KEY.identifier() + " run ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                // The shortest way of any dominion's
                int dominion = -1;
                ShoresDroves.Drove drove = null;
                double shortest = Double.MAX_VALUE;
                for (int each = 0; each < ShoresLanding.SEALED; each++)
                {
                    var muster = plan.muster(each);
                    if (muster == null)
                        continue;
                    for (var road : plan.droves(each).droves())
                    {
                        double length = ShoresCoffle.route(muster, road).length();
                        if (length < shortest)
                        {
                            shortest = length;
                            dominion = each;
                            drove = road;
                        }
                    }
                }
                expect(drove != null, "Some dominion should have a drove road");
                int d = dominion;
                var road = drove;
                var muster = plan.muster(d);
                var army = plan.army(d);
                int captives = army.captives().size();
                var moored = plan.moorings(d).moorings().get(road.mooring()).world();

                server.runCommand("gamemode spectator @a");
                // Stood at the start of the shortest way
                server.runCommand(IN_SHORES + "tp @a " + (road.walk().getFirst()[0] + 0.5) + " " + road.walk().getFirst()[1] + " " + (road.walk().getFirst()[2] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");

                // Its pens with room for it, as after a wave
                server.runCommand("voidheart shores muster mend " + d);
                server.runOnServer(minecraft -> MusterState.get(minecraft).take(d, EMPTIED, captives));
                int roomBefore = server.computeOnServer(minecraft -> MusterState.get(minecraft).penRoom(d, captives, n -> MusterWaves.reserves(d, n)));
                int peopleBefore = server.computeOnServer(minecraft -> MusterState.get(minecraft).peopleLeft(d, road.mooring(), road.people()));
                var lostBefore = server.computeOnServer(minecraft -> lost(MusterState.get(minecraft), d, captives));
                expect(roomBefore == EMPTIED, "The pens should have " + EMPTIED + " places empty, not " + roomBefore);

                server.runCommand("voidheart shores coffle " + d + " " + road.mooring());
                waitFor(context, server, FORM_TICKS, "The coffle should form at its road's start",
                        minecraft -> Coffles.coffle(d) != null && Coffles.coffle(d).phase() == Coffles.Phase.WALKING);
                int size = server.computeOnServer(minecraft -> Coffles.coffle(d).size());
                server.runOnServer(minecraft -> checkFormed(minecraft, d, size, moored == null ? TakenOrigin.OVERWORLD : TakenOrigin.ofWreck(moored)));
                expect(size >= ShoresCoffle.CAPTIVES_LEAST && size <= Math.min(ShoresCoffle.CAPTIVES_MOST, peopleBefore),
                        "A coffle should lead between " + ShoresCoffle.CAPTIVES_LEAST + " and " + ShoresCoffle.CAPTIVES_MOST + " captives, not " + size);
                waitForClient(context, 100, "Each captive but the first should be roped to the one ahead on the client", minecraft ->
                {
                    int roped = 0;
                    for (var entity : minecraft.level.entitiesForRendering())
                    {
                        if (entity instanceof Captive captive && CoffleRopes.ahead(minecraft.level, captive) != null)
                            roped++;
                    }
                    return roped == size - 1;
                });

                context.waitTicks(WALK_TICKS);
                double headAfterWalk = server.computeOnServer(minecraft -> Coffles.coffle(d).head());
                expect(headAfterWalk > ShoresCoffle.length(size) + 2, "The coffle's head should have walked on, not stayed at " + headAfterWalk);
                hideGui(context, true);
                server.runCommand("execute as @a run voidheart shores coffle where");
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-coffle-road");
                shootBeside(context, server, d, 1, "shores-coffle-rope");

                // A captive freed on the road: the rope drops from its neighbours and crumbles, and its place stays empty
                int freed = Math.min(1, size - 1);
                var neighbours = server.computeOnServer(minecraft -> free(minecraft, d, freed));
                waitForClient(context, 20, "A rope cut by the freeing should be left hanging from a neighbour",
                        minecraft -> neighbours.stream().anyMatch(id -> !CoffleRopes.looseFrom(id).isEmpty()));
                context.waitTicks(DROPPED_TICKS);
                shootBeside(context, server, d, freed, "shores-coffle-cut");
                context.waitTicks(CRUMBLING_TICKS);
                context.takeScreenshot("shores-coffle-crumbling");

                // The rest walk through the gate into the pens; the player waits by them, so their chunks stay loaded
                int[] pit = muster.pits().getFirst();
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(muster.axis() + 0.5, pit[1] + 12, -(ShoresMuster.CAMP_START + GATE_IN) + 0.5, pit[0] + 0.5, pit[1], pit[2] + 0.5));
                int walkTicks = (int) (shortest / ShoresCoffle.STEP) + WALK_SLACK_TICKS;
                waitFor(context, server, walkTicks, () -> "The coffle should reach the pens, its head at "
                        + (Coffles.coffle(d) == null ? "the end" : Coffles.coffle(d).head()), minecraft -> Coffles.coffle(d) == null);

                int brought = size - 1;
                server.runOnServer(minecraft ->
                {
                    var state = MusterState.get(minecraft);
                    int room = state.penRoom(d, captives, n -> MusterWaves.reserves(d, n));
                    expect(room == roomBefore - brought, "The pens should have " + (roomBefore - brought) + " places empty after the coffle, not " + room
                            + ": the freed captive's place stays empty");
                    int people = state.peopleLeft(d, road.mooring(), road.people());
                    expect(people == peopleBefore - size, "Its world should have " + (peopleBefore - size) + " people left, the freed one never given back, not " + people);
                });
                var filled = server.computeOnServer(minecraft ->
                {
                    var now = lost(MusterState.get(minecraft), d, captives);
                    var places = new ArrayList<Integer>(lostBefore);
                    places.removeAll(now);
                    return places;
                });
                expect(filled.size() == brought, "The coffle should fill " + brought + " places, not " + filled);
                waitFor(context, server, PEN_TICKS, () -> "Each captive let in should walk to its place in the pens: " + filled,
                        minecraft -> filled.stream().allMatch(number -> atPlace(minecraft, d, number)));

                // Down in the pit with the first let in, looking at it
                var first = army.captives().get(filled.getFirst());
                int[] firstPit = muster.pits().get(first.pit());
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(firstPit[0] + 0.5, firstPit[1] + PIT_EYE, firstPit[2] + 0.5 + PIT_BACK,
                        first.x() + 0.5, first.y() + 1, first.z() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-coffle-penned");

                // The longest drove road of the dominion, from over its middle looking along it, and one of its cairns
                var longest = plan.droves(d).droves().stream().max(java.util.Comparator.comparingInt(each -> each.walk().size())).orElseThrow();
                var walk = longest.walk();
                int[] middle = walk.get(walk.size() / 2);
                int[] onward = walk.get(Math.min(walk.size() - 1, walk.size() / 2 + ROAD_LOOK));
                int[] back = walk.get(Math.max(0, walk.size() / 2 - ROAD_LOOK));
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(back[0] + 0.5, back[1] + ROAD_RISE, back[2] + 0.5, onward[0] + 0.5, onward[1], onward[2] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-drove-road");
                if (!longest.cairns().isEmpty())
                {
                    int[] cairn = longest.cairns().get(longest.cairns().size() / 2);
                    int[] nearest = walk.stream().min(java.util.Comparator.comparingInt(step -> Math.abs(step[0] - cairn[0]) + Math.abs(step[2] - cairn[2])))
                            .orElseThrow();
                    double dx = nearest[0] - cairn[0];
                    double dz = nearest[2] - cairn[2];
                    double away = Math.max(1, Math.hypot(dx, dz));
                    server.runCommand(IN_SHORES + "tp @a " + aimedPose(cairn[0] + 1 + dx / away * CAIRN_BACK, cairn[1] + 1, cairn[2] + 1 + dz / away * CAIRN_BACK,
                            cairn[0] + 1, cairn[1] + 1, cairn[2] + 1));
                    context.waitTicks(SETTLE_TICKS);
                    world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                    context.takeScreenshot("shores-drove-cairn");
                }
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static List<Integer> lost(MusterState state, int dominion, int captives)
    {
        var lost = new ArrayList<Integer>();
        for (int number = 0; number < captives; number++)
        {
            if (state.gone(dominion, number))
                lost.add(number);
        }
        return lost;
    }

    /** Its captives stand roped in a line of its world's origin, its herald and Taken drive it, and all walk on its road. */
    private static void checkFormed(MinecraftServer minecraft, int dominion, int size, TakenOrigin origin)
    {
        var level = VoidShores.level(minecraft);
        var coffle = Coffles.coffle(dominion);
        var ids = coffle.captives();
        expect(ids.size() == size, "The coffle should lead " + size + " captives, not " + ids.size());
        Captive ahead = null;
        for (var id : ids)
        {
            expect(level.getEntity(id) instanceof Captive, "Captive " + id + " of the coffle should stand in the world");
            var captive = (Captive) level.getEntity(id);
            expect(captive.coffled(), "A captive of the coffle should know it walks in one");
            expect(captive.origin() == origin, "A captive should be of its moored world's origin " + origin + ", not " + captive.origin());
            expect(captive.ropedTo() == (ahead == null ? -1 : ahead.getId()), "Each captive should be roped to the one ahead of it");
            ahead = captive;
        }
        var drivers = coffle.drivers();
        expect(drivers.size() == 1 + ShoresCoffle.escort(size), "The coffle should be driven by a herald and " + ShoresCoffle.escort(size) + " Taken, not "
                + drivers.size());
        expect(level.getEntity(drivers.getFirst()) instanceof Herald, "A herald should walk at the coffle's head");
        for (var id : drivers.subList(1, drivers.size()))
            expect(level.getEntity(id) instanceof Taken, "The coffle should be driven by Taken");
    }

    /** Frees one of the coffle's captives as a hand laid on it would, and gives the ids of those roped to it either side. */
    private static List<Integer> free(MinecraftServer minecraft, int dominion, int index)
    {
        var level = VoidShores.level(minecraft);
        var ids = Coffles.coffle(dominion).captives();
        var neighbours = new ArrayList<Integer>();
        if (index > 0 && level.getEntity(ids.get(index - 1)) != null)
            neighbours.add(level.getEntity(ids.get(index - 1)).getId());
        if (index + 1 < ids.size() && level.getEntity(ids.get(index + 1)) != null)
            neighbours.add(level.getEntity(ids.get(index + 1)).getId());
        ((Captive) level.getEntity(ids.get(index))).free(level);
        return neighbours;
    }

    /** Whether a muster's captive by its number stands near its place in the pens, no longer led. */
    private static boolean atPlace(MinecraftServer minecraft, int dominion, int number)
    {
        var level = VoidShores.level(minecraft);
        var plan = ShoresPlan.of(level.getSeed());
        var held = plan.army(dominion).captives().get(number);
        var place = new BlockPos(held.x(), held.y(), held.z());
        for (var captive : level.getEntitiesOfClass(Captive.class, new AABB(place).inflate(AT_PLACE * 2)))
        {
            if (captive.dominion() == dominion && captive.captive() == number && !captive.settling() && !captive.coffled()
                    && captive.distanceToSqr(held.x() + 0.5, held.y(), held.z() + 0.5) < AT_PLACE * AT_PLACE * 4)
                return true;
        }
        return false;
    }

    /** A picture from the side of the coffle at one of its captives, looking at its wrists and the rope ahead of them. */
    private static void shootBeside(ClientGameTestContext context, TestServerContext server, int dominion, int captive, String name)
    {
        var pose = server.computeOnServer(minecraft ->
        {
            var coffle = Coffles.coffle(dominion);
            double behind = ShoresCoffle.captiveBehind(captive) - ShoresCoffle.GAP / 2;
            var eye = coffle.route().at(coffle.head() - behind, SIDE_SHOT);
            var at = coffle.route().at(coffle.head() - behind);
            return aimedPose(eye[0], eye[1] + SHOT_RISE, eye[2], at[0], at[1] + 0.9, at[2]);
        });
        server.runCommand(IN_SHORES + "tp @a " + pose);
        context.waitTicks(3);
        context.takeScreenshot(name);
    }
}
