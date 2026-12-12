package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanCurrent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.HymnRing;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Precentor;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorPattern.Echo;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.ThuriferPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperSweep;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperTear;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ThroneVision;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Precentor on real blocks: it hangs dormant before its throne, its staff in hand; a player who hasn't seen the six fall can't touch it, and is told
 * so; one who has wakes it with a blow; it lifts its staff and strikes it down to cue each of the others' moves, then works it itself with the gift of the
 * one it echoes pale in its hand: the Weeper's tears and veil, the Ferryman's oar and current, the Almoner's coins and the Thurifer's hymn, and two at once;
 * on its own it alternates the first two of its order, and grown to its last step it does two at once; and slain it falls, what its echoes left gone, the
 * vision over the sea opening and its baton given, and re-forms when reset. Takes pictures of it dormant, a blow passing through it, its staff lifted to cue, each echo and a pair at once.
 */
public class ShoresPrecentorClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RAISE_WAIT_TICKS    = 400;
    private static final int VEIL_WAIT_TICKS     = 200;
    /** Long enough for it to rest and start a move, or to see a long one through. */
    private static final int MOVE_WAIT_TICKS     = 400;
    private static final int FALL_WAIT_TICKS     = Pilgrim.DEATH_TICKS + 100;
    /** How far down the nave from the throne the player stands, and how far back from it the dormant picture is taken. */
    private static final int    NAVE_DOWN = 17;
    private static final int    NAVE_BACK = 16;
    /** Where the player is held before the dais to see what it holds, from its throne, across and down the nave. */
    private static final double BELOW_X   = 3.5;
    private static final double BELOW_Z   = 10.5;
    private static final double ALOFT     = 1.0;
    /** How far before it the player stands for its oar to reach them, and how far the oar should throw them, at least. */
    private static final double SWEEP_NEAR      = 3;
    private static final double THROWN_AT_LEAST = 2;
    /** Narrowed to see what it holds from before the dais. */
    private static final int    CLOSE_FOV   = 30;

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
            int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == ShoresPilgrim.PRECENTOR).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                double naveX = throne[0] + 0.5, naveZ = throne[2] + NAVE_DOWN + 0.5;
                double belowX = throne[0] + BELOW_X, belowZ = throne[2] + BELOW_Z;
                var atThrone = new Vec3(throne[0], throne[1] + 2.5, throne[2]);

                // Dormant before its throne, its staff in hand
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Precentor should stand in its hall", minecraft -> precentor(minecraft, hall) != null);
                server.runCommand(in + aimedPose(throne[0], hall[1], throne[2] + NAVE_BACK, throne[0], throne[1] + 2.5, throne[2]));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-precentor-dormant");
                server.runOnServer(minecraft -> expect(!precentor(minecraft, hall).isAwake(), "The Precentor should sleep until struck"));

                // A player who hasn't seen the six fall strikes it, and their blow passes through it unfelt
                server.runCommand("effect give @a minecraft:resistance 1000 1 true");
                server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                server.runCommand("gamemode survival @a");
                server.runCommand("execute as @a run voidheart shores pilgrim unseen");
                hideGui(context, false);
                server.runOnServer(minecraft ->
                {
                    var precentor = precentor(minecraft, hall);
                    holdAt(minecraft, belowX, hall[1], belowZ, precentor.position().add(0, 2, 0));
                    boolean hurt = precentor.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 4);
                    expect(!hurt && !precentor.isAwake() && precentor.getHealth() == precentor.getMaxHealth(),
                            "A blow from a player who hasn't seen the six fall should pass through the Precentor");
                });
                waitForClient(context, SETTLE_TICKS * 2, "The player should be told their blow passes through it",
                        minecraft -> overlay(minecraft).contains("passes through"));
                context.takeScreenshot("shores-precentor-untouched");
                hideGui(context, true);

                // Having seen them fall, they wake it with a blow, and the veil falls over the way in
                server.runCommand("execute as @a run voidheart shores pilgrim seen");
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                server.runOnServer(minecraft ->
                {
                    var precentor = precentor(minecraft, hall);
                    precentor.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 4);
                    expect(precentor.isAwake(), "A blow from a player who has seen the six fall should wake the Precentor");
                });
                waitFor(context, server, VEIL_WAIT_TICKS, "The blood veil should close the hall's way in", minecraft ->
                        citadel.wayIn().stream().allMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));

                // On its own at first it cues one of the first two of its order, alone
                byte[] own = new byte[1];
                waitFor(context, server, MOVE_WAIT_TICKS, "The Precentor should cue an echo of its own", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    own[0] = precentor(minecraft, hall).move();
                    return own[0] != Pilgrim.RESTING;
                });
                server.runOnServer(minecraft ->
                {
                    var order = precentor(minecraft, hall).order();
                    expect(order.subList(0, 2).contains(PrecentorPattern.first(own[0])) && PrecentorPattern.second(own[0]) == null,
                            "At first it should cue one of the first two echoes of its order, " + order.subList(0, 2) + ", alone, not " + PrecentorPattern.first(own[0])
                            + " and " + PrecentorPattern.second(own[0]));
                });
                waitFor(context, server, MOVE_WAIT_TICKS, "Its own echo should end", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    return precentor(minecraft, hall).move() == Pilgrim.RESTING;
                });

                // Seen from before the dais, it lifts its staff to cue the Weeper's weeping, then wears the veil's echo as tears are marked round the player
                context.runOnClient(minecraft -> minecraft.options.fov().set(CLOSE_FOV));
                echo(server, hall, Echo.WEEP, null, belowX, belowZ);
                waitFor(context, server, Precentor.CUE, "It should lift its staff to cue", minecraft ->
                        close(minecraft, hall, belowX, belowZ) && precentor(minecraft, hall).moveAge() >= Precentor.CUE - 3);
                context.takeScreenshot("shores-precentor-cue");
                waitFor(context, server, Pilgrim.TELEGRAPH + SETTLE_TICKS, "It should weep its tears round the player", minecraft ->
                        close(minecraft, hall, belowX, belowZ) && !entities(minecraft, hall, WeeperTear.class).isEmpty()
                        && precentor(minecraft, hall).moveAge() >= Pilgrim.TELEGRAPH + 4);
                context.takeScreenshot("shores-precentor-weep");
                ended(context, server, hall, belowX, belowZ);

                // Down the nave, seen from behind the player, it sweeps the Weeper's veil of blood toward them
                context.runOnClient(minecraft ->
                {
                    minecraft.options.fov().set(fov);
                    minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                });
                echo(server, hall, Echo.VEIL, null, naveX, naveZ);
                waitFor(context, server, Pilgrim.TELEGRAPH + SETTLE_TICKS * 2, "It should sweep a veil down its hall", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    return !entities(minecraft, hall, WeeperSweep.class).isEmpty() && precentor(minecraft, hall).moveAge() >= Pilgrim.TELEGRAPH + 10;
                });
                context.takeScreenshot("shores-precentor-veil");
                ended(context, server, hall, naveX, naveZ);

                // Near it, it sweeps the Ferryman's oar round, throwing the player away
                double[] start = new double[2];
                server.runOnServer(minecraft ->
                {
                    var precentor = precentor(minecraft, hall);
                    double yaw = Math.toRadians(precentor.getYRot());
                    double x = precentor.getX() - Math.sin(yaw) * SWEEP_NEAR, z = precentor.getZ() + Math.cos(yaw) * SWEEP_NEAR;
                    var player = player(minecraft);
                    player.teleportTo(x, precentor.getY() - 1, z);
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, precentor.position().add(0, 1.5, 0));
                    start[0] = player.getX();
                    start[1] = player.getZ();
                    precentor.echo(Echo.OAR, null, player);
                });
                waitFor(context, server, Pilgrim.TELEGRAPH * 2, "It should swing the oar's echo",
                        minecraft -> precentor(minecraft, hall).moveAge() >= Pilgrim.TELEGRAPH + FerrymanPattern.SWING_TICKS / 2);
                context.takeScreenshot("shores-precentor-oar");
                waitFor(context, server, FerrymanPattern.sweepTicks(1), () -> "The oar's echo should throw the player away from where they stood at " + start[0]
                        + ", " + start[1], minecraft ->
                {
                    var player = player(minecraft);
                    return Math.hypot(player.getX() - start[0], player.getZ() - start[1]) >= THROWN_AT_LEAST;
                });
                server.runCommand("effect give @a minecraft:instant_health 1 4 true");
                ended(context, server, hall, naveX, naveZ);

                // Down the nave, it sends the Ferryman's current at the player
                echo(server, hall, Echo.CURRENT, null, naveX, naveZ);
                waitFor(context, server, Pilgrim.TELEGRAPH + SETTLE_TICKS, "It should send a current down its hall", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1] + ALOFT, naveZ, atThrone);
                    return entities(minecraft, hall, FerrymanCurrent.class).stream().anyMatch(current -> current.tickCount >= FerrymanPattern.FUSE + 4);
                });
                context.takeScreenshot("shores-precentor-current");
                ended(context, server, hall, naveX, naveZ);

                // Before the dais, it flings the Almoner's coins round the player, the purse's echo in its hand
                context.runOnClient(minecraft ->
                {
                    minecraft.options.fov().set(CLOSE_FOV);
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                });
                echo(server, hall, Echo.FLING, null, belowX, belowZ);
                waitFor(context, server, Pilgrim.TELEGRAPH + SETTLE_TICKS, "It should fling coins round the player", minecraft ->
                        close(minecraft, hall, belowX, belowZ) && !entities(minecraft, hall, BitingCoin.class).isEmpty());
                context.takeScreenshot("shores-precentor-fling");
                ended(context, server, hall, belowX, belowZ);

                // It sings the Thurifer's hymn, the censer's echo swinging in its hand
                echo(server, hall, Echo.HYMN, null, belowX, belowZ);
                waitFor(context, server, Pilgrim.TELEGRAPH + ThuriferPattern.beat(0) + SETTLE_TICKS, "It should send the hymn's rings", minecraft ->
                        close(minecraft, hall, belowX, belowZ) && !entities(minecraft, hall, HymnRing.class).isEmpty()
                        && precentor(minecraft, hall).moveAge() >= Pilgrim.TELEGRAPH + ThuriferPattern.beat(0) / 2);
                context.takeScreenshot("shores-precentor-hymn");
                ended(context, server, hall, belowX, belowZ);

                // Two at once: the Almoner's coins and the Weeper's veil, the purse in its hand and the veil over its hood
                echo(server, hall, Echo.FLING, Echo.VEIL, belowX, belowZ);
                waitFor(context, server, Pilgrim.TELEGRAPH + SETTLE_TICKS, "It should fling coins and sweep a veil at once", minecraft ->
                        close(minecraft, hall, belowX, belowZ) && !entities(minecraft, hall, BitingCoin.class).isEmpty()
                        && !entities(minecraft, hall, WeeperSweep.class).isEmpty());
                context.takeScreenshot("shores-precentor-mixed");
                ended(context, server, hall, belowX, belowZ);

                // Grown to its last step, it cues two at once of its own, of two pilgrims; the player only watches, unharmed and with its risen muster sunk
                // again, since their death would empty the hall and lay the fight out
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + PilgrimRunes.STEP_EVERY * PrecentorPattern.MIXED_FROM);
                waitFor(context, server, MOVE_WAIT_TICKS * 2, "Grown, it should cue two echoes at once", minecraft ->
                {
                    VoidShores.level(minecraft).getEntitiesOfClass(Taken.class, box(hall), taken -> taken.entityTags().contains(Pilgrim.RISEN_TAG))
                            .forEach(Taken::discard);
                    holdAt(minecraft, naveX, hall[1] + ALOFT, naveZ, atThrone);
                    own[0] = precentor(minecraft, hall).move();
                    return own[0] != Pilgrim.RESTING && precentor(minecraft, hall).moveAge() < Pilgrim.TELEGRAPH;
                });
                server.runOnServer(minecraft ->
                {
                    var first = PrecentorPattern.first(own[0]);
                    var second = PrecentorPattern.second(own[0]);
                    expect(second != null && first.whose() != second.whose(), "Grown, it should cue two echoes of two pilgrims at once, not " + first + " and " + second);
                });

                // Slain, it falls: the veil lifts, what its echoes left is gone and its fall is kept, and reset it re-forms
                server.runCommand("effect clear @a minecraft:invisibility");
                server.runOnServer(minecraft ->
                {
                    var precentor = precentor(minecraft, hall);
                    precentor.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 100000);
                    expect(precentor.isDeadOrDying(), "A great enough blow should slay the Precentor");
                });
                waitFor(context, server, FALL_WAIT_TICKS, "The slain Precentor should be gone, its veil lifted and what its echoes left gone", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, null);
                    return precentor(minecraft, hall) == null
                           && citadel.wayIn().stream().noneMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                            .is(ShoresContent.BLOOD_VEIL))
                           && entities(minecraft, hall, BitingCoin.class).isEmpty() && entities(minecraft, hall, HymnRing.class).isEmpty()
                           && entities(minecraft, hall, FerrymanCurrent.class).isEmpty() && entities(minecraft, hall, WeeperTear.class).isEmpty()
                           && entities(minecraft, hall, WeeperSweep.class).isEmpty();
                });
                server.runOnServer(minecraft -> expect(!PilgrimState.get(minecraft).stands(dominion), "The Precentor's fall should be kept"));
                waitFor(context, server, SETTLE_TICKS * 3, "The player who fought the Precentor should be given its baton once", minecraft ->
                        player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.PRECENTORS_BATON))
                        && PilgrimState.get(minecraft).owed(player(minecraft).getUUID()) == 0);
                server.runOnServer(minecraft -> expect(ThroneVision.showing(ShoresClocks.get(minecraft).times(minecraft).visionFrom(),
                        VoidShores.level(minecraft).getGameTime()), "The Precentor's fall should open the vision over the sea"));
                server.runCommand("voidheart shores vision stop");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                waitFor(context, server, RAISE_WAIT_TICKS, "The Precentor should re-form before its throne", minecraft ->
                {
                    var precentor = precentor(minecraft, hall);
                    return PilgrimState.get(minecraft).stands(dominion) && precentor != null && !precentor.isAwake();
                });
                server.runCommand("execute as @a run voidheart shores pilgrim unseen");
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                restoreClient(context, server, saved);
            }
        }
    }

    /** Holds the player at a place, looking up at the Precentor, and has it cue one echo or two at once on them. */
    private static void echo(TestServerContext server, int[] hall, Echo first, @Nullable Echo second, double x, double z)
    {
        server.runOnServer(minecraft ->
        {
            var precentor = precentor(minecraft, hall);
            holdAt(minecraft, x, hall[1] + ALOFT, z, precentor.position().add(0, 2, 0));
            precentor.echo(first, second, player(minecraft));
        });
    }

    /** Keeps the player before the dais, looking at the Precentor wherever it hangs. */
    private static boolean close(MinecraftServer minecraft, int[] hall, double x, double z)
    {
        holdAt(minecraft, x, hall[1] + ALOFT, z, precentor(minecraft, hall).position().add(0, 2, 0));
        return true;
    }

    /** Waits for its move to end, the player held where they are, and heals them. */
    private static void ended(ClientGameTestContext context, TestServerContext server, int[] hall, double x, double z)
    {
        waitFor(context, server, MOVE_WAIT_TICKS, "Its echo should end", minecraft ->
                close(minecraft, hall, x, z) && precentor(minecraft, hall).move() == Pilgrim.RESTING);
        server.runOnServer(GameTestKit::heal);
    }

    /** Keeps the player at a place, looking at a point, or as they look. */
    private static void holdAt(MinecraftServer minecraft, double x, double y, double z, @Nullable Vec3 lookAt)
    {
        var player = player(minecraft);
        if (player.distanceToSqr(x, y, z) > 0.01)
            player.teleportTo(x, y, z);
        player.setDeltaMovement(Vec3.ZERO);
        // Held up, they would otherwise gather a fall long enough to kill them when let down
        player.resetFallDistance();
        if (lookAt != null)
            player.lookAt(EntityAnchorArgument.Anchor.EYES, lookAt);
    }

    /** The Precentor alive in its hall. */
    private static @Nullable Precentor precentor(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Precentor.class, box(hall), Precentor::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** What its echoes left in its hall of a kind. */
    private static <T extends Entity> List<T> entities(MinecraftServer minecraft, int[] hall, Class<T> type)
    {
        Predicate<T> live = entity -> !entity.isRemoved();
        return VoidShores.level(minecraft).getEntitiesOfClass(type, box(hall).inflate(1), live);
    }

    private static AABB box(int[] hall)
    {
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }
}
