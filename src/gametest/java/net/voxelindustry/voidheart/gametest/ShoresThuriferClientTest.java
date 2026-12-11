package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.shores.IncenseRender;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.HymnRing;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Thurifer;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.ThuriferIncense;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.ThuriferPattern;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Thurifer on real blocks: it hangs dormant before its throne, its censer on its chain from its right hand; struck it wakes and sings, swinging its
 * censer, and rings of false light run out from it along the floor; a ring burns a player standing in its way, and rings pass under one held in the
 * air as they cross them; its hymn grows by a ring as its pattern does; and slain it falls, its rings gone, and re-forms when reset. Takes pictures of
 * it dormant, the rings running down the nave, a ring passing under the player, its censer swung, and the grown hymn.
 */
public class ShoresThuriferClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RAISE_WAIT_TICKS    = 400;
    private static final int VEIL_WAIT_TICKS     = 200;
    /** Long enough for it to rest, raise its hand and send a ring. */
    private static final int MOVE_WAIT_TICKS     = 400;
    private static final int FALL_WAIT_TICKS     = Pilgrim.DEATH_TICKS + 100;
    /** How far down the nave from the throne the player stands, and how far back from it the dormant picture is taken. */
    private static final int    NAVE_DOWN = 17;
    private static final int    NAVE_BACK = 16;
    /** How much of a ring's burn the player's resistance lets through is enough to tell a hit. */
    private static final float  HURT      = 2;
    /** How high over the floor the player is held to pass over the rings. */
    private static final double ALOFT     = 1.0;
    /** Long enough for its incense to gather as it wakes and thin away as it falls. */
    private static final int    GATHER_TICKS = 80;
    private static final int    THIN_TICKS   = 50;
    /** Long enough for it to rest, sing a whole hymn and its rings to cross the nave to the player. */
    private static final int    HYMN_WAIT = Pilgrim.TELEGRAPH + ThuriferPattern.last(PilgrimRunes.STEPS - 1) + 200;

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
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == ShoresPilgrim.THURIFER).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                double naveX = throne[0] + 0.5, naveZ = throne[2] + NAVE_DOWN + 0.5;
                var atThrone = new Vec3(throne[0], throne[1] + 2.5, throne[2]);

                // Dormant before its throne, its censer in hand
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Thurifer should stand in its hall", minecraft -> thurifer(minecraft, hall) != null);
                server.runCommand(in + aimedPose(throne[0], hall[1], throne[2] + NAVE_BACK, throne[0], throne[1] + 2.5, throne[2]));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-thurifer-dormant");
                server.runOnServer(minecraft -> expect(!thurifer(minecraft, hall).isAwake(), "The Thurifer should sleep until struck"));

                // Struck, it wakes and the veil falls over the way in; the player's resistance lets a ring's burn through, a little
                server.runCommand("effect give @a minecraft:resistance 1000 1 true");
                server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    var thurifer = thurifer(minecraft, hall);
                    thurifer.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 4);
                    expect(thurifer.isAwake(), "A player's blow should wake the Thurifer");
                });
                waitFor(context, server, VEIL_WAIT_TICKS, "The blood veil should close the hall's way in", minecraft ->
                        citadel.wayIn().stream().allMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));

                // Its incense gathers round the throne as it wakes, the nave left clear; held over the floor, the player sees it gather
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                hold(context, server, GATHER_TICKS, minecraft -> holdAt(minecraft, naveX, hall[1] + ALOFT, naveZ, atThrone));
                context.takeScreenshot("shores-thurifer-incense");
                expect(thickness(context) == 0, "The nave should be clear of incense as the Thurifer wakes");

                // Down the nave, seen from behind the player, it sings and its rings run out along the floor
                float[] health = new float[1];
                server.runOnServer(minecraft -> health[0] = player(minecraft).getHealth());
                waitFor(context, server, MOVE_WAIT_TICKS, "The Thurifer should send its rings out", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    return rings(minecraft, hall).stream().anyMatch(ring -> ring.radius(0) > NAVE_DOWN / 2.0);
                });
                context.takeScreenshot("shores-thurifer-rings");

                // A ring burns the player standing in its way
                waitFor(context, server, MOVE_WAIT_TICKS, "A ring should burn the player standing in its way", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    return player(minecraft).getHealth() <= health[0] - HURT;
                });

                // Held over the floor as a jump would, the player lets its rings pass under them unharmed
                server.runCommand("effect give @a minecraft:instant_health 1 4 true");
                context.waitTicks(2);
                float[] lowest = new float[1];
                server.runOnServer(minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1] + ALOFT, naveZ, atThrone);
                    health[0] = lowest[0] = player(minecraft).getHealth();
                });
                Set<Integer> coming = new HashSet<>(), passed = new HashSet<>();
                waitFor(context, server, HYMN_WAIT, "A ring should reach the player held aloft", minecraft ->
                        aloft(minecraft, hall, naveX, naveZ, atThrone, lowest, coming, passed) && rings(minecraft, hall).stream()
                                .anyMatch(ring -> coming.contains(ring.getId()) && Math.abs(ring.radius(0) - reachTo(minecraft, ring)) < ThuriferPattern.BAND / 2));
                context.takeScreenshot("shores-thurifer-aloft");
                waitFor(context, server, HYMN_WAIT, "Two rings should pass under the player held aloft", minecraft ->
                        aloft(minecraft, hall, naveX, naveZ, atThrone, lowest, coming, passed) && passed.size() >= 2);
                expect(lowest[0] >= health[0], "No ring should burn a player held over the floor, from " + health[0] + " to " + lowest[0]);

                // Seen from below the dais, its censer swings as it sings
                double belowX = throne[0] + 3.5, belowZ = throne[2] + 10.5;
                Set<Integer> before = new HashSet<>(), sent = new HashSet<>();
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hymn(server, hall, 0, belowX, belowZ, before);
                waitFor(context, server, Pilgrim.TELEGRAPH + ThuriferPattern.beat(0) + SETTLE_TICKS, "The hymn should begin", minecraft ->
                {
                    holdAt(minecraft, belowX, hall[1] + ALOFT, belowZ, thurifer(minecraft, hall).position().add(0, 2, 0));
                    return sent(minecraft, hall, before, sent) >= ThuriferPattern.beat(0) / 2;
                });
                context.takeScreenshot("shores-thurifer-swing");
                waitFor(context, server, ThuriferPattern.last(0) + ThuriferPattern.AFTER + SETTLE_TICKS, "The hymn should end", minecraft ->
                {
                    holdAt(minecraft, belowX, hall[1] + ALOFT, belowZ, null);
                    return thurifer(minecraft, hall).move() != Thurifer.HYMN;
                });

                // Its pattern grown, its hymn sends a ring more, seen from back down the nave as its incense rolls on toward the player
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + PilgrimRunes.STEP_EVERY);
                double backZ = naveZ + NAVE_BACK;
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                before.clear();
                sent.clear();
                hymn(server, hall, 1, naveX, backZ, before);
                waitFor(context, server, Pilgrim.TELEGRAPH + ThuriferPattern.last(1) + SETTLE_TICKS, "The grown hymn should send all its rings", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1] + ALOFT, backZ, atThrone);
                    sent(minecraft, hall, before, sent);
                    return sent.size() >= ThuriferPattern.rings(1);
                });
                context.takeScreenshot("shores-thurifer-grown");
                waitFor(context, server, ThuriferPattern.AFTER + SETTLE_TICKS, "The grown hymn should end", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1] + ALOFT, backZ, atThrone);
                    sent(minecraft, hall, before, sent);
                    return thurifer(minecraft, hall).move() != Thurifer.HYMN + 1;
                });
                expect(sent.size() == ThuriferPattern.rings(1), "A grown hymn should send " + ThuriferPattern.rings(1) + " rings, not " + sent.size());

                // Rolled on, the incense closes round the player down the nave, and they see only a few blocks
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hold(context, server, rollTicks(0, PilgrimRunes.STEP_EVERY), minecraft -> holdAt(minecraft, naveX, hall[1] + ALOFT, naveZ, atThrone));
                context.takeScreenshot("shores-thurifer-incense-inside");
                expect(thickness(context) >= 0.5F, "Down the nave, the player should stand in the incense at the fifth rune");

                // At the last rune the incense fills the hall but for the floor by the way in
                int last = PilgrimRunes.RUNES - 1;
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + last);
                double doorZ = hall[5] - 3.5;
                hold(context, server, rollTicks(PilgrimRunes.STEP_EVERY, last), minecraft -> holdAt(minecraft, naveX, hall[1] + ALOFT, doorZ, atThrone));
                context.takeScreenshot("shores-thurifer-incense-last");
                expect(thickness(context) == 0, "The floor by the way in should stay clear of the incense at the last rune");

                // Slain, it falls: the veil lifts, its rings are gone and its fall is kept, and reset it re-forms
                server.runCommand("effect clear @a minecraft:invisibility");
                server.runOnServer(minecraft ->
                {
                    var thurifer = thurifer(minecraft, hall);
                    thurifer.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 100000);
                    expect(thurifer.isDeadOrDying(), "A great enough blow should slay the Thurifer");
                });
                waitFor(context, server, FALL_WAIT_TICKS, "The slain Thurifer should be gone, its veil lifted and its rings gone", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, null);
                    return thurifer(minecraft, hall) == null
                           && citadel.wayIn().stream().noneMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                            .is(ShoresContent.BLOOD_VEIL))
                           && rings(minecraft, hall).isEmpty();
                });
                server.runOnServer(minecraft -> expect(!PilgrimState.get(minecraft).stands(dominion), "The Thurifer's fall should be kept"));
                waitFor(context, server, SETTLE_TICKS * 3, "The player who fought the Thurifer should be given its censer once", minecraft ->
                        player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.THURIFERS_CENSER))
                        && PilgrimState.get(minecraft).owed(player(minecraft).getUUID()) == 0);
                hold(context, server, THIN_TICKS, minecraft -> holdAt(minecraft, naveX, hall[1] + ALOFT, naveZ, atThrone));
                expect(thickness(context) == 0, "The incense should thin away once the Thurifer falls");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                waitFor(context, server, RAISE_WAIT_TICKS, "The Thurifer should re-form before its throne", minecraft ->
                {
                    var thurifer = thurifer(minecraft, hall);
                    return PilgrimState.get(minecraft).stands(dominion) && thurifer != null && !thurifer.isAwake();
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Keeps the player aloft over the nave, noting their lowest health and which rings have yet to reach them and which have passed under them. */
    private static boolean aloft(MinecraftServer minecraft, int[] hall, double x, double z, Vec3 lookAt, float[] lowest, Set<Integer> coming,
                                 Set<Integer> passed)
    {
        holdAt(minecraft, x, hall[1] + ALOFT, z, lookAt);
        lowest[0] = Math.min(lowest[0], player(minecraft).getHealth());
        for (var ring : rings(minecraft, hall))
        {
            double to = reachTo(minecraft, ring), radius = ring.radius(0);
            if (radius < to - ThuriferPattern.BAND)
                coming.add(ring.getId());
            else if (radius > to + ThuriferPattern.BAND && coming.contains(ring.getId()))
                passed.add(ring.getId());
        }
        return true;
    }

    /** How far the player stands from a ring's foot, across the floor. */
    private static double reachTo(MinecraftServer minecraft, HymnRing ring)
    {
        var player = player(minecraft);
        return Math.hypot(player.getX() - ring.getX(), player.getZ() - ring.getZ());
    }

    /** Notes the rings sent since a hymn began, those out before it left aside, and returns how many ticks the first of them has run, or -1. */
    private static int sent(MinecraftServer minecraft, int[] hall, Set<Integer> before, Set<Integer> sent)
    {
        int oldest = -1;
        for (var ring : rings(minecraft, hall))
            if (!before.contains(ring.getId()))
            {
                sent.add(ring.getId());
                oldest = Math.max(oldest, ring.tickCount);
            }
        return oldest;
    }

    /** Sets the Thurifer singing a hymn of a step of its pattern at once, the player held over the floor, noting the rings already out. */
    private static void hymn(TestServerContext server, int[] hall, int step, double x, double z, Set<Integer> before)
    {
        server.runOnServer(minecraft ->
        {
            var thurifer = thurifer(minecraft, hall);
            holdAt(minecraft, x, hall[1] + ALOFT, z, thurifer.position().add(0, 2, 0));
            rings(minecraft, hall).forEach(ring -> before.add(ring.getId()));
            thurifer.startMove((byte) (Thurifer.HYMN + step), player(minecraft));
        });
    }

    /** Holds the player a number of ticks. */
    private static void hold(ClientGameTestContext context, TestServerContext server, int ticks, Consumer<MinecraftServer> holding)
    {
        int[] held = new int[1];
        waitFor(context, server, ticks + SETTLE_TICKS, "The player should be held", minecraft ->
        {
            holding.accept(minecraft);
            return ++held[0] >= ticks;
        });
    }

    /** How long the incense takes to roll on from one count of runes broken to another, and settle. */
    private static int rollTicks(int from, int to)
    {
        return (int) Math.ceil((ThuriferIncense.reach(to) - ThuriferIncense.reach(from)) / IncenseRender.ROLLS) + SETTLE_TICKS;
    }

    /** How deep in the Thurifer's incense the player's eye stands, as their client draws it. */
    private static float thickness(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> IncenseRender.thickness(minecraft.level, minecraft.player.getEyePosition()));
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

    /** The Thurifer alive in its hall. */
    private static @Nullable Thurifer thurifer(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Thurifer.class, box(hall), Thurifer::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** The rings running out in its hall. */
    private static List<HymnRing> rings(MinecraftServer minecraft, int[] hall)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(HymnRing.class, box(hall), ring -> !ring.isRemoved());
    }

    private static AABB box(int[] hall)
    {
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }
}
