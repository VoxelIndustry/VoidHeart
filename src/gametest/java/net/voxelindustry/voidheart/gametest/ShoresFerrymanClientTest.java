package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanCurrent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Ferryman on real blocks: it hangs dormant before its throne holding its oar upright, and struck it wakes; it sends a current of the tide down its
 * hall at the player, whose floor first runs with surf, then the tide rushes in and draws the player standing in it toward the Ferryman; it draws its oar
 * back and sweeps it round, throwing a player near it away; with its pattern grown it sends two currents at once, and its hall's own tide comes in from
 * the side walls until at high water only the slabs and the dais are dry, drawing a player in it toward the wall, with a Backwash rising out of it beside
 * them; and slain it falls, lifting the veil, and re-forms when reset. Takes pictures of it dormant, the current's telegraph and its tide running, the oar
 * drawn back and mid-sweep, two currents, its hall's tide coming in and at high water, and a Backwash rising out of it.
 */
public class ShoresFerrymanClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RAISE_WAIT_TICKS    = 400;
    private static final int VEIL_WAIT_TICKS     = 200;
    /** Long enough for it to rest and then pick the move wanted, which it may not at first. */
    private static final int MOVE_WAIT_TICKS     = 1200;
    /** How long the player is left standing in the current, and how far it should draw them in that time at least. */
    private static final int DRAWN_TICKS         = 20;
    private static final double DRAWN_AT_LEAST   = 1.5;
    /** How far the oar should throw a player it strikes, at least. */
    private static final double THROWN_AT_LEAST  = 1.5;
    private static final int FALL_WAIT_TICKS     = Pilgrim.DEATH_TICKS + 100;
    /** How far down the nave from the Ferryman the player stands to be sent a current, and how far ahead of it to be swept. */
    private static final int CURRENT_BACK = 12;
    private static final double SWEEP_NEAR = 3;
    /** How far ahead of the player, down the lane, the camera looks from behind them. */
    private static final int LANE_LOOK    = 8;
    private static final int NAVE_BACK    = 16;
    /** The raised slab nearest its throne on its west side, from which the two currents are seen. */
    private static final int SLAB         = 4;
    /** With its pattern grown to its third step, it sends two currents at once, and its hall's tide covers its whole open floor at high water. */
    private static final int GROWN        = PilgrimRunes.STEP_EVERY * 2;
    /** How far down the nave the flood is seen from a corner of the dais, so far aside of its throne, how long the client may take to see it turn, and where on the floor the player stands in it. */
    private static final int FLOOD_LOOK         = 34;
    private static final int FLOOD_ASIDE        = 7;
    private static final int FLOOD_WAIT_TICKS   = 60;
    private static final double FLOOD_IN        = 6.5;
    /** Down the nave from the Ferryman's throne, between the slabs and clear of where it hovers. */
    private static final int FLOOD_BACK         = 24;
    private static final int BACKWASH_WAIT_TICKS = 400;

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
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == ShoresPilgrim.FERRYMAN).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                // Dormant before its throne, its oar held upright
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Ferryman should stand in its hall", minecraft -> ferryman(minecraft, hall) != null);
                server.runCommand(in + aimedPose(throne[0], hall[1], throne[2] + NAVE_BACK, throne[0], throne[1] + 2.5, throne[2]));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-ferryman-dormant");
                server.runOnServer(minecraft ->
                {
                    var ferryman = ferryman(minecraft, hall);
                    expect(!ferryman.isAwake(), "The Ferryman should sleep until struck");
                    expect(PilgrimState.get(minecraft).stands(dominion), "The Ferryman's dominion should have its pilgrim standing");
                });

                // Struck, it wakes and the veil falls over the way in
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    var ferryman = ferryman(minecraft, hall);
                    ferryman.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 4);
                    expect(ferryman.isAwake(), "A player's blow should wake the Ferryman");
                });
                waitFor(context, server, VEIL_WAIT_TICKS, "The blood veil should close the hall's way in", minecraft ->
                        citadel.wayIn().stream().allMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));

                // It sends a current down its hall at the player standing far off: first the floor runs with surf, then the tide rushes in and draws them
                double px = throne[0], pz = throne[2] + CURRENT_BACK;
                server.runCommand(in + aimedPose(px, hall[1], pz, throne[0], hall[1], throne[2]));
                waitFor(context, server, MOVE_WAIT_TICKS, "The Ferryman should send a current at the player", minecraft ->
                {
                    var current = currents(minecraft, hall);
                    return !current.isEmpty() && current.getFirst().tickCount < FerrymanPattern.FUSE - 6;
                });
                server.runCommand(in + aimedPose(px, hall[1], pz, px, hall[1], pz - LANE_LOOK));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.waitTicks(FerrymanPattern.FUSE / 2);
                context.takeScreenshot("shores-ferryman-current-telegraph");
                waitFor(context, server, FerrymanPattern.FUSE + SETTLE_TICKS, "The current's tide should rush in under the player", minecraft ->
                {
                    var current = currents(minecraft, hall);
                    var player = player(minecraft);
                    return !current.isEmpty() && current.getFirst().drawsAt(player.getX(), player.getY(), player.getZ(), current.getFirst().tickCount);
                });
                double[] before = new double[1];
                server.runOnServer(minecraft -> before[0] = player(minecraft).distanceTo(ferryman(minecraft, hall)));
                context.waitTicks(DRAWN_TICKS);
                context.takeScreenshot("shores-ferryman-current");
                server.runOnServer(minecraft ->
                {
                    double after = player(minecraft).distanceTo(ferryman(minecraft, hall));
                    expect(before[0] - after >= DRAWN_AT_LEAST, "The current should draw the player toward the Ferryman, from " + before[0] + " to " + after);
                });
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                waitFor(context, server, MOVE_WAIT_TICKS, "The current should drain away", minecraft -> currents(minecraft, hall).isEmpty());

                // Near it, it draws its oar back and sweeps it round, throwing the player away; seen from behind the player, unseen themselves
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                double[] start = new double[3];
                waitFor(context, server, MOVE_WAIT_TICKS, "The Ferryman should draw its oar back to sweep", minecraft ->
                {
                    var ferryman = ferryman(minecraft, hall);
                    var player = player(minecraft);
                    if (ferryman.move() != Ferryman.SWEEP)
                    {
                        // Keep the player just ahead of it, so its oar reaches them whatever it picks
                        double yaw = Math.toRadians(ferryman.getYRot());
                        double x = ferryman.getX() - Math.sin(yaw) * SWEEP_NEAR, z = ferryman.getZ() + Math.cos(yaw) * SWEEP_NEAR;
                        if (player.distanceToSqr(x, player.getY(), z) > 1)
                        {
                            player.teleportTo(x, ferryman.getY() - 1, z);
                            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, ferryman.position().add(0, 1.5, 0));
                        }
                        return false;
                    }
                    start[0] = player.getX();
                    start[1] = player.getZ();
                    start[2] = ferryman.moveAge();
                    return ferryman.moveAge() >= FerrymanPattern.DRAW_TICKS && ferryman.moveAge() < Pilgrim.TELEGRAPH - 2;
                });
                context.takeScreenshot("shores-ferryman-oar-drawn");
                waitFor(context, server, Pilgrim.TELEGRAPH, "The Ferryman should swing its oar",
                        minecraft -> ferryman(minecraft, hall).moveAge() >= Pilgrim.TELEGRAPH + FerrymanPattern.SWING_TICKS / 2);
                context.takeScreenshot("shores-ferryman-oar-sweep");
                waitFor(context, server, FerrymanPattern.sweepTicks(1), () -> "The oar should throw the player away from where they stood at " + start[0] + ", "
                        + start[1], minecraft ->
                {
                    var player = player(minecraft);
                    return Math.hypot(player.getX() - start[0], player.getZ() - start[1]) >= THROWN_AT_LEAST;
                });

                server.runCommand("effect clear @a minecraft:invisibility");

                // With its pattern grown it sends two currents at once
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + GROWN);
                waitFor(context, server, SETTLE_TICKS * 3, "The Ferryman's runes should break", minecraft -> ferryman(minecraft, hall).broken() == GROWN);
                server.runCommand(in + aimedPose(px, hall[1], pz, px, hall[1], pz - LANE_LOOK));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, MOVE_WAIT_TICKS, "The Ferryman should send two currents at once with its pattern grown", minecraft ->
                {
                    var player = player(minecraft);
                    if (player.distanceToSqr(px, hall[1], pz) > 4)
                        player.teleportTo(px, hall[1], pz);
                    return currents(minecraft, hall).size() >= 2;
                });
                // Seen from a raised slab, out of the tide, with the Taken its broken runes raised put away so they don't stand in the way
                server.runCommand("kill @e[type=voidheart:taken,tag=" + Pilgrim.RISEN_TAG + "]");
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                var slab = citadel.slabs().get(SLAB);
                server.runCommand(in + aimedPose((slab[0] + slab[2]) / 2.0 + 0.5, hall[1] + 1, (slab[1] + slab[3]) / 2.0 + 0.5, throne[0], hall[1],
                        throne[2] + LANE_LOOK));
                context.waitTicks(FerrymanPattern.FUSE + SETTLE_TICKS);
                context.takeScreenshot("shores-ferryman-currents");

                // Its hall's own tide comes in from the side walls, seen down the nave from a corner of the dais with its currents put away: coming in, then at
                // high water over the whole open floor
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                String fromDais = in + aimedPose(throne[0] - FLOOD_ASIDE, hall[1] + ShoresCitadel.DAIS_RISE, throne[2] + 1, throne[0], hall[1],
                        throne[2] + FLOOD_LOOK);
                server.runCommand("execute as @a at @a run voidheart shores pilgrim flood rising");
                server.runCommand(fromDais);
                waitForClient(context, FLOOD_WAIT_TICKS, "The client should see the hall's tide coming in", minecraft ->
                {
                    float level = clientFerryman(minecraft).map(Ferryman::tideLevel).orElse(0F);
                    return level > 0.3F && level < 0.7F;
                });
                server.runCommand("kill @e[type=voidheart:ferryman_current]");
                context.waitTicks(2);
                context.takeScreenshot("shores-ferryman-flood-rising");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim flood high");
                server.runCommand(fromDais);
                waitForClient(context, FLOOD_WAIT_TICKS, "The client should see the hall's tide at high water",
                        minecraft -> clientFerryman(minecraft).map(Ferryman::tideLevel).orElse(0F) >= 1);
                server.runCommand("kill @e[type=voidheart:ferryman_current]");
                context.waitTicks(2);
                context.takeScreenshot("shores-ferryman-flood-high");
                server.runOnServer(minecraft ->
                {
                    var ferryman = ferryman(minecraft, hall);
                    expect(ferryman.tideLevel() >= 1, "The hall's tide should stand at high water");
                    for (int[] cell : citadel.hallFloor())
                        expect(ferryman.inTide(cell[0] + 0.5, hall[1], cell[1] + 0.5), "High water should cover the open floor at " + cell[0] + ", " + cell[1]);
                    for (int[] raised : citadel.slabs())
                        expect(!ferryman.inTide((raised[0] + raised[2]) / 2.0 + 0.5, hall[1] + 1, (raised[1] + raised[3]) / 2.0 + 0.5),
                                "The raised slabs should stay dry");
                    var dais = citadel.stations().getFirst();
                    expect(!ferryman.inTide(dais[0], hall[1] + ShoresCitadel.DAIS_RISE, dais[2]), "The dais should stay dry");
                });

                // Stood in it on the floor, it draws the player toward the nearer side wall, and a Backwash rises out of it between them and the wall
                double floodX = hall[0] + FLOOD_IN, floodZ = throne[2] + FLOOD_BACK;
                server.runCommand("effect clear @a minecraft:invisibility");
                server.runCommand(in + aimedPose(floodX, hall[1], floodZ, hall[0], hall[1], floodZ));
                // Its currents may run over them too, so the tide's own draw is read as the client works it out rather than from how they move
                waitForClient(context, SETTLE_TICKS, "The hall's tide should draw the player toward the west wall", minecraft ->
                {
                    var pull = clientFerryman(minecraft).map(ferryman -> ferryman.tidePull(minecraft.player)).orElse(null);
                    return pull != null && pull.x < 0;
                });
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, BACKWASH_WAIT_TICKS, "A Backwash should rise out of the hall's tide near the player and reach for them", minecraft ->
                {
                    var player = player(minecraft);
                    if (player.distanceToSqr(floodX, hall[1], floodZ) > 4 && backwashes(minecraft, hall).isEmpty())
                        player.teleportTo(floodX, hall[1], floodZ);
                    return backwashes(minecraft, hall).stream().anyMatch(backwash -> backwash.state() == Backwash.REARING || backwash.state() == Backwash.HOLDING);
                });
                context.waitTicks(Backwash.REAR_TICKS / 2);
                context.takeScreenshot("shores-ferryman-flood-backwash");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    for (var backwash : backwashes(minecraft, hall))
                        expect(backwash.getX() < player.getX() + 1, "The Backwash should rise between the player and the wall");
                });
                server.runCommand("execute as @a at @a run voidheart shores pilgrim flood low");
                waitFor(context, server, BACKWASH_WAIT_TICKS, "The hall's Backwashes should sink as its tide goes out", minecraft -> backwashes(minecraft, hall).isEmpty());
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // Slain, it falls: the veil lifts and its fall is kept, and reset it re-forms
                server.runOnServer(minecraft ->
                {
                    var ferryman = ferryman(minecraft, hall);
                    ferryman.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 100000);
                    expect(ferryman.isDeadOrDying(), "A great enough blow should slay the Ferryman");
                });
                waitFor(context, server, FALL_WAIT_TICKS, "The slain Ferryman should be gone, its currents with it and its veil lifted", minecraft ->
                        ferryman(minecraft, hall) == null && currents(minecraft, hall).isEmpty()
                        && citadel.wayIn().stream().noneMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));
                server.runOnServer(minecraft -> expect(!PilgrimState.get(minecraft).stands(dominion), "The Ferryman's fall should be kept"));
                waitFor(context, server, SETTLE_TICKS * 3, "The player who fought the Ferryman should be given its oar once", minecraft ->
                        player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.FERRYMANS_OAR))
                        && PilgrimState.get(minecraft).owed(player(minecraft).getUUID()) == 0);
                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                waitFor(context, server, RAISE_WAIT_TICKS, "The Ferryman should re-form before its throne", minecraft ->
                {
                    var ferryman = ferryman(minecraft, hall);
                    return PilgrimState.get(minecraft).stands(dominion) && ferryman != null && !ferryman.isAwake();
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The Ferryman alive in its hall. */
    private static @Nullable Ferryman ferryman(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Ferryman.class, box(hall), Ferryman::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** The currents running in its hall. */
    private static List<FerrymanCurrent> currents(MinecraftServer minecraft, int[] hall)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(FerrymanCurrent.class, box(hall));
    }

    /** The Backwashes risen out of its hall's tide. */
    private static List<Backwash> backwashes(MinecraftServer minecraft, int[] hall)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(Backwash.class, box(hall), backwash -> backwash.entityTags().contains(Ferryman.HALL_BACKWASH));
    }

    /** The Ferryman as the client sees it, nearest the player. */
    private static Optional<Ferryman> clientFerryman(Minecraft minecraft)
    {
        var found = minecraft.level.getEntitiesOfClass(Ferryman.class, minecraft.player.getBoundingBox().inflate(96), Ferryman::isAlive);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.getFirst());
    }

    private static AABB box(int[] hall)
    {
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }
}
