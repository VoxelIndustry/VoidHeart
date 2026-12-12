package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Weeper;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperSweep;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperTear;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Weeper on real blocks: it hangs dormant before its throne until a player strikes it, then the blood veil falls course by course over its hall's way
 * in, it weeps onto the floor round the player and the tear slows them, it sweeps a veil of blood down the hall that slows a player outside its gaps, its
 * third rune breaking raises Taken out of the blood and floods a third of its floor, its ninth the whole of it, and slain it comes apart, lifting the veil,
 * sinking the risen, putting out its throne's sight, giving the player its veil and re-forming when reset. Takes pictures of it dormant, the veil, a tear, the sweep coming, its
 * broken runes with the risen, the flooded hall and its fall.
 */
public class ShoresWeeperClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RAISE_WAIT_TICKS    = 400;
    private static final int VEIL_WAIT_TICKS     = 200;
    private static final int TEAR_WAIT_TICKS     = 400;
    private static final int RISE_WAIT_TICKS     = 200;
    /**
     * A broken rune may send it back to the throne, where it rests 20 seconds before drifting on, and the far end of the nave is a long
     * drift away, so this allows both.
     */
    private static final int DRIFT_WAIT_TICKS    = 1800;
    private static final int SWEEP_WAIT_TICKS    = 900;
    private static final int FLOOD_WAIT_TICKS    = 400;
    /** How near the coming veil is to the player when its picture is taken. */
    private static final double SWEEP_SEEN       = 7;
    /** How high over the hall's floor the flooded picture is taken, to look down on the blood. */
    private static final int FLOOD_EYE           = 4;
    /** Long enough for it to turn round to face the player. */
    private static final int TURN_TICKS          = 40;
    private static final int FALL_WAIT_TICKS     = Pilgrim.DEATH_TICKS + 100;
    /** How far down the nave from its throne station the dormant picture is taken, and how far before it the runes' one. */
    private static final int NAVE_BACK  = 16;
    private static final int RUNES_BACK = 6;
    private static final int BROKEN     = 3;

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
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == ShoresPilgrim.WEEPER).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                // Dormant before its throne, seen from down the nave
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Weeper should stand in its hall", minecraft -> weeper(minecraft, hall) != null);
                server.runCommand(in + aimedPose(throne[0], hall[1], throne[2] + NAVE_BACK, throne[0], throne[1] + 2, throne[2]));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-weeper-dormant");
                server.runOnServer(minecraft ->
                {
                    var weeper = weeper(minecraft, hall);
                    expect(!weeper.isAwake(), "The Weeper should sleep until struck");
                    expect(weeper.distanceToSqr(throne[0], throne[1], throne[2]) < 4, "The Weeper should hang at its throne station, not at " + weeper.position());
                    expect(PilgrimState.get(minecraft).stands(dominion), "The Weeper's dominion should have its pilgrim standing");
                });

                // Struck, it wakes and the veil falls over the way in
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var weeper = weeper(minecraft, hall);
                    weeper.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player), 4);
                    expect(weeper.isAwake(), "A player's blow should wake the Weeper");
                });
                waitFor(context, server, VEIL_WAIT_TICKS, "The blood veil should close the hall's way in", minecraft ->
                        citadel.wayIn().stream().allMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));
                int[] gate = citadel.wayIn().getFirst();
                server.runCommand(in + aimedPose(citadel.axis() + 0.5, hall[1], hall[5] - 6 + 0.5, citadel.axis() + 0.5, hall[1] + 4, gate[2] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-weeper-veil");

                // It weeps onto the floor round the player, and the tear slows them
                double px = citadel.axis() + 0.5, pz = throne[2] + NAVE_BACK;
                server.runCommand(in + aimedPose(px, hall[1], pz, px, hall[1], pz - 4));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, TEAR_WAIT_TICKS, "The Weeper should weep onto the floor round the player", minecraft ->
                        !VoidShores.level(minecraft).getEntitiesOfClass(WeeperTear.class, player(minecraft).getBoundingBox().inflate(Weeper.SPREAD + 2)).isEmpty());
                context.waitTicks(WeeperTear.FUSE - WeeperTear.FALL / 2 - 4);
                context.takeScreenshot("shores-weeper-tear");
                waitFor(context, server, WeeperTear.FUSE + SETTLE_TICKS, "A tear falling on the player should slow them",
                        minecraft -> player(minecraft).hasEffect(MobEffects.SLOWNESS));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // It sweeps a veil of blood down its hall toward the player, who is struck outside its gaps
                server.runCommand(in + aimedPose(px, hall[1], pz, px, hall[1] + 3, throne[2]));
                server.runCommand("effect clear @a minecraft:slowness");
                waitFor(context, server, SWEEP_WAIT_TICKS, "The Weeper should sweep a veil of blood down its hall", minecraft -> sweep(minecraft, hall) != null);
                server.runOnServer(minecraft ->
                {
                    // Out of its gaps, so it strikes
                    var sweep = sweep(minecraft, hall);
                    var player = player(minecraft);
                    for (int aside : new int[] { 4, -4, 5, -5, 6, -6 })
                        if (sweep.openAt(player.getX()) && !sweep.openAt(player.getX() + aside))
                            player.teleportTo(player.getX() + aside, player.getY(), player.getZ());
                    expect(!sweep.openAt(player.getX()), "The player should stand outside the veil's gaps");
                    expect(sweep.direction() > 0, "The veil should come down the hall toward the player");
                });
                waitFor(context, server, SWEEP_WAIT_TICKS, "The veil should come within sight of the player", minecraft ->
                {
                    var sweep = sweep(minecraft, hall);
                    return sweep == null || player(minecraft).getZ() - sweep.getZ() < SWEEP_SEEN;
                });
                context.takeScreenshot("shores-weeper-sweep");
                waitFor(context, server, SWEEP_WAIT_TICKS, "The veil passing over the player should slow them",
                        minecraft -> player(minecraft).hasEffect(MobEffects.SLOWNESS));

                // Its runes break dark, and at the third its muster rises out of the blood
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + BROKEN);
                waitFor(context, server, RISE_WAIT_TICKS, "The Weeper's runes should break", minecraft -> weeper(minecraft, hall).broken() == BROKEN);
                waitFor(context, server, RISE_WAIT_TICKS, "Taken should rise in the Weeper's hall at its third rune", minecraft -> risen(minecraft, hall) > 0);
                // Seen from before it once it has drifted down to a station in the nave and turned to the player
                waitFor(context, server, DRIFT_WAIT_TICKS, "The Weeper should drift to a station in the nave after its runes break", minecraft ->
                {
                    var weeper = weeper(minecraft, hall);
                    return weeper.getY() < hall[1] + 1.5 && weeper.getDeltaMovement().horizontalDistance() < 0.02;
                });
                double[] at = new double[3];
                server.runOnServer(minecraft ->
                {
                    var weeper = weeper(minecraft, hall);
                    at[0] = weeper.getX();
                    at[1] = weeper.getY();
                    at[2] = weeper.getZ();
                });
                server.runCommand(in + aimedPose(at[0], hall[1], at[2] + RUNES_BACK, at[0], at[1] + 2.2, at[2]));
                context.waitTicks(TURN_TICKS);
                context.takeScreenshot("shores-weeper-runes");
                server.runOnServer(minecraft -> expect(pooled(minecraft, citadel) >= citadel.hallFloor().size() * WeeperPattern.floodShare(BROKEN) * 0.9,
                        "A third of the hall's floor should be flooded at its third rune, not " + pooled(minecraft, citadel)));

                // At its ninth the whole open floor is blood, the slabs and dais dry
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + WeeperPattern.FULL_AT);
                waitFor(context, server, FLOOD_WAIT_TICKS, () -> "The Weeper's hall should flood whole at its ninth rune", minecraft ->
                        pooled(minecraft, citadel) == citadel.hallFloor().size());
                // Framed between sweeps, so no veil hangs between the camera and the floor
                waitFor(context, server, SWEEP_WAIT_TICKS, () -> "The Weeper's sweep should pass before the flooded hall is framed", minecraft ->
                        sweep(minecraft, hall) == null);
                var slab = citadel.slabs().getFirst();
                server.runCommand(in + aimedPose(slab[0] + 1.5, hall[1] + FLOOD_EYE, slab[1] + 1.5, citadel.axis() + 0.5, hall[1], slab[1] - 12));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-weeper-flood");

                // Slain, it comes apart: the veil lifts, the risen sink and its throne's sight goes out
                server.runOnServer(minecraft ->
                {
                    var weeper = weeper(minecraft, hall);
                    weeper.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 100000);
                    expect(weeper.isDeadOrDying(), "A great enough blow should slay the Weeper");
                });
                context.waitTicks(Pilgrim.DEATH_TICKS / 3);
                context.takeScreenshot("shores-weeper-fall");
                waitFor(context, server, FALL_WAIT_TICKS, "The slain Weeper should be gone, its veil lifted and its risen sunk", minecraft ->
                        weeper(minecraft, hall) == null && risen(minecraft, hall) == 0
                        && citadel.wayIn().stream().noneMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));
                server.runOnServer(minecraft -> expect(!PilgrimState.get(minecraft).stands(dominion), "The Weeper's fall should be kept"));
                waitFor(context, server, SETTLE_TICKS * 3, "The player who fought the Weeper should be given its veil once", minecraft ->
                        player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.WEEPERS_VEIL))
                        && PilgrimState.get(minecraft).owed(player(minecraft).getUUID()) == 0);
                waitForClient(context, SETTLE_TICKS * 5, "The client should learn the Weeper's throne no longer watches",
                        minecraft -> !ShoresClient.times().stands(dominion));

                // Reset, it re-forms before its throne, asleep
                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                waitFor(context, server, RAISE_WAIT_TICKS, "The Weeper should re-form before its throne", minecraft ->
                {
                    var weeper = weeper(minecraft, hall);
                    return PilgrimState.get(minecraft).stands(dominion) && weeper != null && !weeper.isAwake();
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The Weeper alive in its hall. */
    private static @Nullable Weeper weeper(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Weeper.class, box(hall), Weeper::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** How many risen Taken stand in its hall, not sinking. */
    private static int risen(MinecraftServer minecraft, int[] hall)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(Taken.class, box(hall),
                taken -> taken.isAlive() && !taken.isSinking() && taken.entityTags().contains(Pilgrim.RISEN_TAG)).size();
    }

    /** The veil of blood sweeping down its hall, if one is. */
    private static @Nullable WeeperSweep sweep(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(WeeperSweep.class, box(hall).inflate(1));
        return found.isEmpty() ? null : found.getFirst();
    }

    /** How much of its hall's open floor lies under blood. */
    private static int pooled(MinecraftServer minecraft, ShoresCitadel citadel)
    {
        var level = VoidShores.level(minecraft);
        int floor = citadel.hall()[1];
        return (int) citadel.hallFloor().stream().filter(cell -> level.getBlockState(new BlockPos(cell[0], floor, cell[1])).is(ShoresContent.BLACK_BLOOD_POOL))
                .count();
    }

    private static AABB box(int[] hall)
    {
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }
}
