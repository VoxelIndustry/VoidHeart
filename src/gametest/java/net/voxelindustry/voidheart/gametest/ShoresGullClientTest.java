package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.client.shores.ShoreGulls;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.natives.GullFlocks;
import net.voxelindustry.voidheart.common.world.shores.GullFlight;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The coast's gulls for review: a flock resting on the wrack, which a player walking up to leaves be, and which the same player sprinting at startles. It
 * rises with a clatter, its throne hears of the place it rose from and its muster sends its wave there, and it wheels over that place, then flies off along
 * the strand and settles on another perch. Takes pictures of the flock resting, close to, rising, wheeling over its perch and settled again.
 */
public class ShoresGullClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int TOLD_TICKS          = 100;
    /** How long the player walks at the flock, which brings them well inside its startling reach, and how long a sprint may take to startle it. */
    private static final int WALK_TICKS          = 50;
    private static final int SPRINT_TICKS        = 80;
    private static final int WAVE_TICKS          = 200;
    /** When the flock is pictured rising and wheeling, in ticks from when it rose. */
    private static final int RISING              = GullFlight.RISE / 2;
    private static final int WHEELING            = GullFlight.RISE + 120;
    /** Where the camera watches the wheel from: inland of the perch by so far, and under the wheel's height by so much. */
    private static final int WHEEL_OFF           = 13;
    private static final int WHEEL_UNDER         = 2;
    /** How long after the flock settles it is pictured, and from how far inland of its new perch. */
    private static final int SETTLED_AFTER       = 60;
    private static final int SETTLED_OFF         = 7;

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
                int dominion = plan.dominionOf(ShoresPilgrim.WEEPER);
                var muster = Objects.requireNonNull(plan.muster(dominion));

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores flock " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                server.runCommand("voidheart curse stop @a");
                hideGui(context, true);

                int index = server.computeOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var player = player(minecraft);
                    return GullFlocks.nearestResting(level, dominion, player.getX(), player.getZ(), level.getGameTime());
                });
                expect(index >= 0, "A flock should rest in dominion " + dominion);
                var resting = server.computeOnServer(minecraft -> GullFlocks.flocks(VoidShores.level(minecraft), dominion)[index]);
                boolean answered = ShoresMarch.answers(muster, resting.toX() + 0.5, -resting.toZ() - 0.5);
                System.out.println("[ShoresGull] flock " + index + " of dominion " + dominion + ", " + resting.birds() + " birds on the wrack at " + resting.toX() + " "
                                   + resting.toY() + " " + resting.toZ() + (answered ? "" : "; its muster won't answer there, so no wave is checked"));

                // The client is told of the flock, resting where the server has it
                waitForClient(context, TOLD_TICKS, "The client should be told of the flock", minecraft -> ShoreGulls.flight(dominion, index) != null);
                expectClient(context, "The client should have the flock resting on its perch", minecraft ->
                {
                    var flight = ShoreGulls.flight(dominion, index);
                    return flight.equals(resting) && flight.resting(minecraft.level.getGameTime());
                });

                // Resting on the wrack, from where the player stands and close to
                double perchX = resting.toX() + 0.5, perchZ = resting.toZ() + 0.5;
                context.takeScreenshot("shores-gull-rest");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(perchX - 3.5, resting.toY() + 0.6, perchZ - 2.5, perchX, resting.toY() + 0.2, perchZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-gull-close");

                // In survival, walking up to the flock leaves it be
                server.runCommand("gamemode survival @a");
                server.runCommand("voidheart corruption set 0 @a");
                server.runCommand("effect give @a minecraft:resistance 600 4 true");
                server.runCommand("execute as @a run voidheart shores sight 100");
                server.runCommand("execute as @a run voidheart shores flock " + dominion);
                context.waitTicks(SETTLE_TICKS);
                context.getInput().holdKey(options -> options.keyUp);
                context.waitTicks(WALK_TICKS);
                context.getInput().releaseKey(options -> options.keyUp);
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var player = player(minecraft);
                    double near = Math.hypot(player.getX() - perchX, player.getZ() - perchZ);
                    expect(near < GullFlocks.STARTLE, "The walk should bring the player inside the flock's reach, not leave them " + near + " off");
                    expect(GullFlocks.flocks(level, dominion)[index].resting(level.getGameTime()), "A player walking up should leave the flock resting");
                });

                // Sprinting at it startles it: it rises, its throne hears of the place it rose from, and its muster sends its wave there
                server.runCommand("execute as @a run voidheart shores flock " + dominion);
                context.waitTicks(SETTLE_TICKS);
                context.getInput().holdKey(options -> options.keySprint);
                context.getInput().holdKey(options -> options.keyUp);
                waitFor(context, server, SPRINT_TICKS, "A player sprinting at the flock should startle it", minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    return !GullFlocks.flocks(level, dominion)[index].resting(level.getGameTime());
                });
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keySprint);
                var flown = server.computeOnServer(minecraft -> GullFlocks.flocks(VoidShores.level(minecraft), dominion)[index]);
                var rose = new BlockPos(resting.toX(), resting.toY(), resting.toZ());
                expect(flown.fromX() == resting.toX() && flown.fromZ() == resting.toZ(), "The flock should rise from its perch, not " + flown);
                server.runOnServer(minecraft ->
                {
                    var sighting = ThroneWatch.lastSighting(dominion);
                    expect(sighting != null && sighting.time() == flown.roseAt() && sighting.at().equals(rose),
                            "The throne should hear of the place the flock rose from at " + rose + ", not " + sighting);
                });
                System.out.println("[ShoresGull] rose at " + flown.roseAt() + ", settling at " + flown.toX() + " " + flown.toY() + " " + flown.toZ() + " after "
                                   + (flown.landed() - flown.roseAt()) + " ticks");
                if (answered)
                    waitFor(context, server, WAVE_TICKS, "The muster should send its wave to where the flock rose", minecraft -> MusterWaves.wave(dominion) != null);

                // Rising off the wrack and wheeling over it, from inland, once the client has the flight the server started
                waitForClient(context, SETTLE_TICKS, "The client should be told of the flock's flight " + flown,
                        minecraft -> flown.equals(ShoreGulls.flight(dominion, index)));
                server.runCommand("gamemode spectator @a");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(perchX, resting.toY() + 3, perchZ - 12, perchX, resting.toY() + 5, perchZ));
                waitForClient(context, GullFlight.RISE + WHEELING, "The client should see the flock rise",
                        minecraft -> minecraft.level.getGameTime() >= flown.roseAt() + RISING);
                context.takeScreenshot("shores-gull-rise");
                double wheelY = resting.toY() + GullFlight.HEIGHT;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(perchX, wheelY - WHEEL_UNDER, perchZ - WHEEL_OFF, perchX, wheelY, perchZ));
                waitForClient(context, WHEELING, "The client should see the flock wheel", minecraft -> minecraft.level.getGameTime() >= flown.roseAt() + WHEELING);
                context.takeScreenshot("shores-gull-wheel");

                // Settled on another perch along the strand
                double toX = flown.toX() + 0.5, toZ = flown.toZ() + 0.5;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(toX - 2, flown.toY() + 2, toZ - SETTLED_OFF, toX, flown.toY() + 0.3, toZ));
                long landed = flown.landed();
                waitFor(context, server, (int) (landed - flown.roseAt()) + SETTLED_AFTER, "The flock should settle again", minecraft ->
                        VoidShores.level(minecraft).getGameTime() >= landed + SETTLED_AFTER);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                expectClient(context, "The client should have the flock resting on its new perch", minecraft ->
                        flown.equals(ShoreGulls.flight(dominion, index)) && ShoreGulls.flight(dominion, index).resting(minecraft.level.getGameTime()));
                context.takeScreenshot("shores-gull-settled");

                server.runCommand("execute as @a run voidheart shores flock settle");
                server.runCommand("effect clear @a");
                server.runCommand("gamemode creative @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }
}
