package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.shores.CenserSmokeRender;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.mark.CenserSmokes;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.CenserCourt;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Thurifer's marks for review: a censer court, sunk inside its kerb with a stair down into it, a great censer hung from its gallows over the urn on
 * its step, and its smoke lying in it to the rim. On its floor the client knows of the smoke and closes its fog; the throne's light passes over a player
 * there that it catches on the land by the court; and a Taken on the same floor can't make them out from across the court but can from near.
 */
public class ShoresCenserCourtClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int LOOK_TICKS          = 60;
    /** How many frames the frozen sweep over the smoke takes, and how far the camera moves between them. */
    private static final int    SWEEP_STEPS      = 6;
    private static final double SWEEP_STEP       = 0.15;
    /** How near a Taken stands on the floor when it can make out the player through the smoke. */
    private static final int NEAR                = 3;
    /** A share of the way through the light's sweep, a little short of where it falls on the player. */
    private static final double LEAD             = 0.04;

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
                int dominion = plan.dominionOf(ShoresPilgrim.THURIFER);
                var marks = plan.marks(dominion).marks();
                expect(!marks.isEmpty(), "The Thurifer's dominion " + dominion + " should have marks");
                for (var each : marks)
                    expect(each instanceof CenserCourt, "Every mark of the Thurifer's should be a censer court, not " + each);
                var eye = server.computeOnServer(minecraft -> ShoresClocks.get(minecraft).times(minecraft).eye(dominion));
                expect(eye != null, "Dominion " + dominion + "'s throne should keep watch");
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                // The first court, those the eye looks down into most steeply first, with a place on its floor and land beside it both in the eye's line
                var courts = marks.stream().map(CenserCourt.class::cast)
                        .sorted(Comparator.comparingDouble((CenserCourt each) -> (eye.getY() - each.feet())
                                                                                 / Math.hypot(eye.getX() - each.x(), eye.getZ() - each.z())).reversed())
                        .toList();
                server.runCommand("gamemode spectator @a");
                CenserCourt found = null;
                int[] hidden = null, land = null;
                var tried = new StringBuilder();
                for (var each : courts)
                {
                    server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + marks.indexOf(each));
                    context.waitTicks(SETTLE_TICKS);
                    world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                    hidden = server.computeOnServer(minecraft -> clearOfTheEye(minecraft, each, eye));
                    land = server.computeOnServer(minecraft -> landInSight(minecraft, each, eye));
                    if (hidden != null && land != null)
                    {
                        found = each;
                        break;
                    }
                    tried.append(" court ").append(marks.indexOf(each)).append(" at ").append(each.x()).append(", ").append(each.z())
                            .append(hidden == null ? " has no floor" : " has no land").append(" in the eye's line;");
                }
                if (found == null)
                    throw new AssertionError("No censer court of dominion " + dominion + " on seed " + seed + " has both a place on its floor and land beside it in"
                                             + " the line of the eye at " + eye + ":" + tried);
                var court = found;
                int index = marks.indexOf(court);
                int floor = court.court();
                var head = court.head();
                var right = head.getClockWise();
                var urn = new BlockPos(court.urn()[0], court.urn()[1], court.urn()[2]);
                var censer = new BlockPos(court.censer()[0], court.censer()[1], court.censer()[2]);
                int[] entry = court.entry();
                int[] before = court.beforeUrn();
                System.out.println("[ShoresCenserCourt] court " + index + " of dominion " + dominion + ", " + (court.half() * 2 + 1) + " wide sunk " + court.depth());

                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                server.runCommand("voidheart curse stop @a");
                hideGui(context, true);

                // Laid: the stair climbing out, the censer on its chain under the beam, the urn sealed on its step and keeping the court's smoke
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (int step = 1; step <= court.depth(); step++)
                    {
                        int[] block = court.step(step);
                        var state = level.getBlockState(new BlockPos(block[0], block[1], block[2]));
                        expect(state.is(ShoresContent.PALE_ASHLAR_STAIRS) && state.getValue(StairBlock.FACING) == head.getOpposite(),
                                "Step " + step + " should climb out " + head.getOpposite() + ", not " + state);
                    }
                    expect(level.getBlockState(censer).is(ShoresContent.HUNG_CENSER), "A censer should hang at " + censer + ", not " + level.getBlockState(censer));
                    expect(level.getBlockState(censer.above()).is(Blocks.IRON_CHAIN), "A chain should hold the censer, not " + level.getBlockState(censer.above()));
                    expect(level.getBlockState(censer.above(2)).is(ShoresContent.PALE_ASHLAR), "The gallows' beam should hold the chain");
                    var urnState = level.getBlockState(urn);
                    expect(urnState.is(ShoresContent.PALE_URN) && !urnState.getValue(PaleUrnBlock.OPEN), "A sealed urn should stand at " + urn + ", not " + urnState);
                    var tile = (PaleUrnTile) Objects.requireNonNull(level.getBlockEntity(urn));
                    expect(tile.smoke() != null && tile.smoke().half() == court.half(), "The urn should keep its court's smoke");
                });
                waitForClient(context, SETTLE_TICKS, "The client should know of the court's smoke",
                        minecraft -> CenserSmokes.seen(minecraft.level).stream().anyMatch(smoke -> smoke.urn().equals(urn)));

                // The court from its stair's top, from above, the censer from the floor, and the smoke from the land beside it
                double midX = court.x() + 0.5, midZ = court.z() + 0.5;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(entry[0] + 0.5 - head.getStepX() * 3 + right.getStepX() * 2, entry[1] + 2.2,
                        entry[2] + 0.5 - head.getStepZ() * 3 + right.getStepZ() * 2, midX, floor + 1, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-censer-court-foot");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX - head.getStepX() * 12 + right.getStepX() * 9, court.feet() + 10, midZ - head.getStepZ() * 12
                                                                    + right.getStepZ() * 9, midX, floor, midZ));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-censer-court-above");
                // From behind the urn, off the posts' line, looking back toward the stair
                int back = court.half() + 3;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX + head.getStepX() * back + right.getStepX() * 2, court.feet() + 2.6,
                        midZ + head.getStepZ() * back + right.getStepZ() * 2, midX - head.getStepX() * 2, floor + 1, midZ - head.getStepZ() * 2));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-censer-court-back");
                // Held still while the camera sweeps over the smoke, so frames differ only by where it looks from
                server.runCommand("tick freeze");
                for (int step = 0; step < SWEEP_STEPS; step++)
                {
                    double across = 2 - step * SWEEP_STEP * 2;
                    server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX + head.getStepX() * (back - step * SWEEP_STEP) + right.getStepX() * across, court.feet() + 2.6,
                            midZ + head.getStepZ() * (back - step * SWEEP_STEP) + right.getStepZ() * across, midX, floor + 1, midZ));
                    context.waitTicks(3);
                    context.takeScreenshot("shores-censer-court-smoke-sweep-" + step);
                }
                server.runCommand("tick unfreeze");

                // On its floor in survival: the smoke hides them, and their fog closes round them
                String onFloor = IN_SHORES + "tp @a " + aimedPose(before[0] + 0.5, before[1], before[2] + 0.5, censer.getX() + 0.5, censer.getY() + 0.5,
                        censer.getZ() + 0.5);
                server.runCommand("gamemode survival @a");
                server.runCommand("voidheart corruption set 0 @a");
                server.runCommand("execute as @a run voidheart shores sight 100");
                server.runCommand(onFloor);
                context.waitTicks(SETTLE_TICKS);
                expect(server.computeOnServer(minecraft -> CenserSmokes.hides(player(minecraft))), "A player on the court's floor should stand in its smoke");
                expectClient(context, "The client should close its fog round a player in the smoke",
                        minecraft -> CenserSmokeRender.thickness(minecraft.level, minecraft.gameRenderer.mainCamera().position()) >= 0.9F);
                context.takeScreenshot("shores-censer-court-censer");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(before[0] + 0.5, before[1], before[2] + 0.5, before[0] + 0.5 + right.getStepX() * 4, floor + 1.4,
                        before[2] + 0.5 + right.getStepZ() * 4));
                context.waitTicks(4);
                context.takeScreenshot("shores-censer-court-inside");

                // The throne's light passes over them on the floor where nothing else hides them, and catches them on the land by the court
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(hidden[0] + 0.5, hidden[1], hidden[2] + 0.5, eye.getX() + 0.5, eye.getY(), eye.getZ() + 0.5));
                context.waitTicks(2);
                expect(server.computeOnServer(minecraft -> CenserSmokes.hides(player(minecraft))), "The place in the eye's line should be in the smoke");
                long smoked = setSight(server, towardPlace(hidden, eye));
                context.waitTicks(ThroneSight.SWEEP);
                expect(!server.computeOnServer(minecraft -> seenSince(dominion, smoked)), "The light should pass over a player in a court's smoke");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(land[0] + 0.5, land[1], land[2] + 0.5, eye.getX() + 0.5, eye.getY(), eye.getZ() + 0.5));
                context.waitTicks(2);
                long open = setSight(server, towardPlace(land, eye));
                waitFor(context, server, ThroneSight.SWEEP, "The light should catch a player on the land beside the court",
                        minecraft -> seenSince(dominion, open));
                server.runCommand("execute as @a run voidheart shores sight 100");

                // A Taken across the court can't make them out through the smoke, but one near can
                int side = court.half();
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(at(court, -1, -side, 0.5), floor, at(court, -1, -side, 0.5, true), midX, floor + 1, midZ));
                context.waitTicks(4);
                var far = summonTaken(server, court, -1, side);
                context.waitTicks(LOOK_TICKS);
                expect(server.computeOnServer(minecraft -> far.getTarget() == null), "A Taken across the court should not see a player in its smoke");
                server.runCommand("kill @e[type=voidheart:taken]");
                var near = summonTaken(server, court, -1, -side + NEAR);
                waitFor(context, server, LOOK_TICKS, "A Taken " + NEAR + " blocks off should see a player in the smoke", minecraft -> near.getTarget() == player(minecraft));
                server.runCommand("kill @e[type=voidheart:taken]");

                server.runCommand("gamemode creative @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** A place's x or z on the court's floor, along its stair's way and across it. */
    private static double at(CenserCourt court, int along, int across, double offset)
    {
        return at(court, along, across, offset, false);
    }

    private static double at(CenserCourt court, int along, int across, double offset, boolean z)
    {
        var head = court.head();
        var right = head.getClockWise();
        return z ? court.z() + along * head.getStepZ() + across * right.getStepZ() + offset
                 : court.x() + along * head.getStepX() + across * right.getStepX() + offset;
    }

    private static Taken summonTaken(TestServerContext server, CenserCourt court, int along, int across)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            var taken = VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.COMMAND);
            taken.snapTo(at(court, along, across, 0.5), court.court(), at(court, along, across, 0.5, true), 0, 0);
            level.addFreshEntity(taken);
            return taken;
        });
    }

    /** A place on the court's floor under the open sky with nothing between a player's eye there and the throne's, or null. */
    private static int @Nullable [] clearOfTheEye(MinecraftServer minecraft, CenserCourt court, BlockPos eye)
    {
        var level = VoidShores.level(minecraft);
        var player = player(minecraft);
        for (int dz = -court.half(); dz <= court.half(); dz++)
            for (int dx = -court.half(); dx <= court.half(); dx++)
            {
                int x = court.x() + dx, z = court.z() + dz;
                var feet = new BlockPos(x, court.court(), z);
                if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir() || level.getBlockState(feet.below()).isAir())
                    continue;
                var at = new Vec3(x + 0.5, court.court() + player.getEyeHeight(), z + 0.5);
                if (VoidShores.outdoors(level, at.x, at.y, at.z) && inLine(minecraft, eye, at))
                    return new int[] { x, court.court(), z };
            }
        return null;
    }

    /** A place on the land a few blocks out from the court's kerb in the throne's eye's line, or null. */
    private static int @Nullable [] landInSight(MinecraftServer minecraft, CenserCourt court, BlockPos eye)
    {
        var level = VoidShores.level(minecraft);
        var player = player(minecraft);
        int out = court.half() + 3;
        for (int dz = -out; dz <= out; dz++)
            for (int dx = -out; dx <= out; dx++)
            {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != out)
                    continue;
                int x = court.x() + dx, z = court.z() + dz;
                var feet = new BlockPos(x, court.feet() + 1, z);
                if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir() || level.getBlockState(feet.below()).isAir())
                    continue;
                var at = new Vec3(x + 0.5, feet.getY() + player.getEyeHeight(), z + 0.5);
                if (VoidShores.outdoors(level, at.x, at.y, at.z) && inLine(minecraft, eye, at) && !CenserSmokes.hides(level, at.x, at.y, at.z))
                    return new int[] { x, feet.getY(), z };
            }
        return null;
    }

    private static boolean inLine(MinecraftServer minecraft, BlockPos eye, Vec3 at)
    {
        var level = VoidShores.level(minecraft);
        var hit = level.clip(new ClipContext(Vec3.atCenterOf(eye), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player(minecraft)));
        return hit.getType() == HitResult.Type.MISS;
    }

    /** The share of a sweep, in percent, a little short of where the light falls on a place. */
    private static int towardPlace(int[] at, BlockPos eye)
    {
        double target = ThroneSight.bearingTo(eye.getX() + 0.5, eye.getZ() + 0.5, at[0] + 0.5, at[2] + 0.5);
        double low = 0, high = 1;
        for (int i = 0; i < 40; i++)
        {
            double mid = (low + high) / 2;
            if (ThroneSight.bearing(mid * ThroneSight.SWEEP) < target)
                low = mid;
            else
                high = mid;
        }
        return (int) Math.max(0, Math.floor((low - LEAD) * 100));
    }

    private static long setSight(TestServerContext server, int percent)
    {
        server.runCommand("execute as @a run voidheart shores sight " + percent);
        return server.computeOnServer(minecraft -> VoidShores.level(minecraft).getGameTime());
    }

    private static boolean seenSince(int dominion, long time)
    {
        var sighting = ThroneWatch.lastSighting(dominion);
        return sighting != null && sighting.time() >= time;
    }
}
