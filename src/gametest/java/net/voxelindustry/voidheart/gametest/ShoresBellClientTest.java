package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.StairBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.army.Herald;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.mark.BellRopeBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.BellTolls;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellTile;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.BellFrame;
import net.voxelindustry.voidheart.common.world.shores.BellToll;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Comparator;
import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Precentor's marks for review: a bell frame, its great bell hung between its piers under the runed lintel and its rope down to the urn. Pulled by
 * hand in survival, the rope tolls the bell, which tells the muster of the place under it as if its throne had seen someone there, and the muster sends
 * its wave; pulled again, the bell hangs still. A Herald near when it tolls watches only toward it, missing a player off that way, until the bell lets
 * it go. Takes pictures of the frame from its step, from above, the bell from under it, the rope, and the bell at each end of its swing.
 */
public class ShoresBellClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int WAVE_TICKS          = 200;
    private static final int LOOK_TICKS          = 60;
    private static final int RAISE_TICKS         = 100;
    /** Where the Herald stands before the frame, and how far aside of its way to the bell the player stands. */
    private static final int HERALD_OUT          = 14;
    private static final int ASIDE               = 12;

    private static final String IN_SHORES = "execute in " + VoidShores.WORLD_KEY.identifier() + " run ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("difficulty normal");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                int dominion = plan.dominionOf(ShoresPilgrim.PRECENTOR);
                var marks = plan.marks(dominion).marks();
                expect(!marks.isEmpty(), "The Precentor's dominion " + dominion + " should have marks");
                for (var each : marks)
                    expect(each instanceof BellFrame, "Every mark of the Precentor's should be a bell frame, not " + each);
                var muster = Objects.requireNonNull(plan.muster(dominion));
                // The frame nearest the camp whose muster answers a sighting there
                var frame = (BellFrame) marks.stream()
                        .filter(each -> ShoresMarch.answers(muster, each.x() + 0.5, -each.z() - 0.5))
                        .min(Comparator.comparingDouble(each -> Math.hypot(each.x() - muster.axis(), each.z())))
                        .orElse(marks.getFirst());
                boolean answered = ShoresMarch.answers(muster, frame.x() + 0.5, -frame.z() - 0.5);
                int index = marks.indexOf(frame);
                int floor = frame.platform();
                var head = frame.head();
                var right = head.getClockWise();
                var urn = new BlockPos(frame.urn()[0], frame.urn()[1], frame.urn()[2]);
                var bell = new BlockPos(frame.bell()[0], frame.bell()[1], frame.bell()[2]);
                var knot = new BlockPos(frame.rope()[0], frame.rope()[1], frame.rope()[2]);
                int[] before = frame.beforeUrn();
                System.out.println("[ShoresBell] frame " + index + " of dominion " + dominion + ", " + (frame.half() * 2 + 1) + " wide, its front looking "
                                   + head.getOpposite() + (answered ? "" : "; its muster won't answer there, so no wave is checked"));

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + index);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("execute as @a run voidheart shores mark hush");
                server.runCommand("voidheart shores tide low");
                server.runCommand("voidheart curse stop @a");
                hideGui(context, true);

                // Laid: a step up at front and back, the piers, the bell hung facing its front, its rope knotted over the sealed urn
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (boolean front : new boolean[] { true, false })
                    {
                        int[] block = frame.step(front);
                        var state = level.getBlockState(new BlockPos(block[0], block[1], block[2]));
                        var climbs = front ? head : head.getOpposite();
                        expect(state.is(ShoresContent.PALE_ASHLAR_STAIRS) && state.getValue(StairBlock.FACING) == climbs,
                                "The " + (front ? "front" : "back") + " step should climb " + climbs + ", not " + state);
                    }
                    for (int side : new int[] { -BellFrame.PIER, BellFrame.PIER })
                    {
                        var pier = new BlockPos(frame.x() + side * right.getStepX(), floor + BellFrame.PIERS_TALL - 1, frame.z() + side * right.getStepZ());
                        expect(level.getBlockState(pier).is(ShoresContent.PALE_ASHLAR), "A pier should rise at " + pier + ", not " + level.getBlockState(pier));
                    }
                    var bellState = level.getBlockState(bell);
                    expect(bellState.is(ShoresContent.GREAT_BELL) && bellState.getValue(GreatBellBlock.FACING) == head,
                            "A great bell should hang at " + bell + " facing " + head + ", not " + bellState);
                    expect(level.getBlockEntity(bell) instanceof GreatBellTile tile && !tile.still(level.getGameTime()), "The bell should be ready to swing");
                    var knotState = level.getBlockState(knot);
                    expect(knotState.is(ShoresContent.BELL_ROPE) && knotState.getValue(BellRopeBlock.KNOT), "A knotted rope should hang at " + knot + ", not " + knotState);
                    for (int y = knot.getY() + 1; y <= floor + BellFrame.ROPE_HIGH; y++)
                    {
                        var rope = level.getBlockState(knot.atY(y));
                        expect(rope.is(ShoresContent.BELL_ROPE) && !rope.getValue(BellRopeBlock.KNOT), "The rope should run up at " + knot.atY(y) + ", not " + rope);
                    }
                    var urnState = level.getBlockState(urn);
                    expect(urnState.is(ShoresContent.PALE_URN) && !urnState.getValue(PaleUrnBlock.OPEN), "A sealed urn should stand at " + urn + ", not " + urnState);
                });

                // The frame from before its step, from above, the bell from under it and the rope from the platform
                double midX = frame.x() + 0.5, midZ = frame.z() + 0.5;
                context.takeScreenshot("shores-bell-foot");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX - head.getStepX() * 11 + right.getStepX() * 8, floor + 8, midZ - head.getStepZ() * 11
                                                                    + right.getStepZ() * 8, midX, floor + 2, midZ));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-bell-above");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX - head.getStepX() * 2 + right.getStepX() * 0.6, floor, midZ - head.getStepZ() * 2
                                                                    + right.getStepZ() * 0.6, midX, bell.getY() + 0.2, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-bell-under");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(before[0] + 0.5, before[1], before[2] + 0.5, midX, knot.getY() + 0.5, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-bell-rope");

                // In survival, the rope pulled by hand: the bell tolls, the muster hears of the place under it and sends its wave
                server.runCommand("gamemode survival @a");
                server.runCommand("voidheart corruption set 0 @a");
                server.runCommand("effect give @a minecraft:resistance 600 4 true");
                server.runCommand("execute as @a run voidheart shores sight 100");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(before[0] + 0.5, before[1], before[2] + 0.5, midX, knot.getY() + 0.5, midZ));
                context.waitTicks(4);
                long pulled = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getGameTime());
                rightClick(context);
                long tolled = server.computeOnServer(minecraft -> ((GreatBellTile) Objects.requireNonNull(VoidShores.level(minecraft).getBlockEntity(bell))).tolledAt());
                expect(tolled >= pulled, "Pulling the rope should toll the bell, not leave it at " + tolled);
                server.runOnServer(minecraft ->
                {
                    var sighting = ThroneWatch.lastSighting(dominion);
                    expect(sighting != null && sighting.time() == tolled && sighting.at().equals(urn),
                            "The muster should hear of the platform under the bell at " + urn + ", not " + sighting);
                });
                if (answered)
                    waitFor(context, server, WAVE_TICKS, "The muster should send its wave to the bell", minecraft -> MusterWaves.wave(dominion) != null);

                // The bell at each end of its swing, from off its front corner
                server.runCommand("gamemode spectator @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX - head.getStepX() * 6 + right.getStepX() * 6, floor + 3, midZ - head.getStepZ() * 6
                                                                    + right.getStepZ() * 6, midX, bell.getY() - 0.4, midZ));
                // Timed from the toll the client was sent, once it has it
                waitForClient(context, BellToll.LENGTH, "The client should see the bell swing out", minecraft -> clientTolled(minecraft, bell) == tolled
                        && minecraft.level.getGameTime() >= tolled + BellToll.FIRST);
                context.takeScreenshot("shores-bell-swing-out");
                waitForClient(context, BellToll.LENGTH, "The client should see the bell swing back", minecraft -> clientTolled(minecraft, bell) == tolled
                        && minecraft.level.getGameTime() >= tolled + BellToll.FIRST + BellToll.STROKE_EVERY);
                context.takeScreenshot("shores-bell-swing-back");

                // Pulled again, it hangs still
                server.runCommand("gamemode survival @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(before[0] + 0.5, before[1], before[2] + 0.5, midX, knot.getY() + 0.5, midZ));
                context.waitTicks(4);
                rightClick(context);
                long again = server.computeOnServer(minecraft -> ((GreatBellTile) Objects.requireNonNull(VoidShores.level(minecraft).getBlockEntity(bell))).tolledAt());
                expect(again == tolled, "A bell still hanging from its toll should not swing again, but was tolled at " + again);

                // A Herald before the frame when it tolls watches only toward it, missing a player well aside, until the bell lets it go
                server.runCommand("execute as @a run voidheart shores mark hush");
                double heraldX = midX - head.getStepX() * HERALD_OUT, heraldZ = midZ - head.getStepZ() * HERALD_OUT;
                int heraldY = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        (int) Math.floor(heraldX), (int) Math.floor(heraldZ)));
                var herald = server.computeOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var spawned = Objects.requireNonNull(VoidHeartEntities.HERALD.create(level, EntitySpawnReason.COMMAND));
                    spawned.snapTo(heraldX, heraldY, heraldZ, head.toYRot(), 0);
                    Objects.requireNonNull(spawned.getAttribute(Attributes.MOVEMENT_SPEED)).setBaseValue(0);
                    level.addFreshEntity(spawned);
                    return spawned;
                });
                double asideX = heraldX + right.getStepX() * ASIDE, asideZ = heraldZ + right.getStepZ() * ASIDE;
                int asideY = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        (int) Math.floor(asideX), (int) Math.floor(asideZ)));
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(asideX, asideY, asideZ, heraldX, heraldY + 1.5, heraldZ));
                context.waitTicks(4);
                expect(server.computeOnServer(minecraft -> herald.hasLineOfSight(player(minecraft))), "The Herald should have the player in its line of sight");
                server.runCommand("execute as @a run voidheart shores mark toll");
                context.waitTicks(LOOK_TICKS);
                server.runOnServer(minecraft ->
                {
                    long now = VoidShores.level(minecraft).getGameTime();
                    expect(bell.equals(BellTolls.lure(herald, now)), "The Herald should be turned to the bell, not " + BellTolls.lure(herald, now));
                    expect(!herald.isCalling(), "A Herald turned to the bell should not see a player well aside of it");
                });
                context.takeScreenshot("shores-bell-herald");
                server.runCommand("execute as @a run voidheart shores mark hush");
                waitFor(context, server, RAISE_TICKS, "Let go, the Herald should see the player aside and raise its horn", minecraft -> herald.isCalling());
                server.runCommand("kill @e[type=voidheart:herald]");

                server.runCommand("effect clear @a");
                server.runCommand("gamemode creative @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** When the client's copy of the bell was last tolled. */
    private static long clientTolled(net.minecraft.client.Minecraft minecraft, BlockPos bell)
    {
        return minecraft.level.getBlockEntity(bell) instanceof GreatBellTile tile ? tile.tolledAt() : Long.MAX_VALUE / 2;
    }
}
