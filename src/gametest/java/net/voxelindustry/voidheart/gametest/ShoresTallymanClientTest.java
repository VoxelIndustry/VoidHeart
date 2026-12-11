package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyStoneBlock;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Tallyman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallymanPattern;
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
 * The Tallyman on real blocks: it hangs dormant before its throne, its ledger hanging from its right hand, every tally stone of its nave lit; struck it
 * wakes, raises its left hand and marks the player with a count of five strokes over their head, which runs down; stood at a lit stone, the player strikes
 * the count off and the stone goes dark; marked and standing still, the count runs out and its stroke comes down on them; marked and stepping away in its
 * beat, it misses them; a rune breaking marks them; and slain it falls, its marks gone, its stones lit again and its ledger given, and re-forms when
 * reset. Takes pictures of it dormant, the count over the player's head, the count on the HUD, a count being struck off and the stone gone dark, the
 * stroke raised and come down.
 */
public class ShoresTallymanClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RAISE_WAIT_TICKS    = 400;
    private static final int VEIL_WAIT_TICKS     = 200;
    /** Long enough for it to wait out its first gap and mark. */
    private static final int MOVE_WAIT_TICKS     = 600;
    private static final int FALL_WAIT_TICKS     = Pilgrim.DEATH_TICKS + 100;
    /** The stone the player strikes at, on the west slab of the nave's middle row, and how far beside its stand they stand. */
    private static final int    STONE        = 2;
    private static final double BESIDE       = 1;
    /** How far down the nave from the throne the player stands to be marked, away from every stone, and how far aside they step to dodge. */
    private static final int    NAVE_DOWN    = 17;
    private static final double DODGE        = 3;
    private static final int    NAVE_BACK    = 16;
    /** How much of the blow's damage the player's resistance lets through is enough to tell a hit. */
    private static final float  HURT         = 2;
    /** Long enough for a whole count to run out at its slowest and its stroke to come down. */
    private static final int    BLOW_WAIT    = TallymanPattern.countTicks(0) + TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL + SETTLE_TICKS * 2;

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
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == ShoresPilgrim.TALLYMAN).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                var stones = citadel.tallies();
                int[] stone = stones.get(STONE);
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                // Beside the stone's stand on its slab, east of it toward the aisle
                double byX = stone[0] + 0.5 + BESIDE, byY = stone[1] - ShoresCitadel.TALLY_STAND, byZ = stone[2] + 0.5;
                double naveX = throne[0] + 0.5, naveZ = throne[2] + NAVE_DOWN + 0.5;
                var atThrone = new Vec3(throne[0], throne[1] + 2.5, throne[2]);
                var atStone = new Vec3(stone[0] + 0.5, stone[1] + 0.5, stone[2] + 0.5);

                // Dormant before its throne, its ledger in hand and every stone lit
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Tallyman should stand in its hall", minecraft -> tallyman(minecraft, hall) != null);
                server.runCommand(in + aimedPose(throne[0], hall[1], throne[2] + NAVE_BACK, throne[0], throne[1] + 2.5, throne[2]));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-tallyman-dormant");
                server.runOnServer(minecraft ->
                {
                    expect(!tallyman(minecraft, hall).isAwake(), "The Tallyman should sleep until struck");
                    expect(stones.size() == ShoresCitadel.TALLIES.length, "The Tallyman's hall should have its stones");
                    for (int[] each : stones)
                        expect(lit(minecraft, each), "Every tally stone should be lit while it sleeps");
                });

                // Struck, it wakes and the veil falls over the way in; the player's resistance lets a blow's harm through, a little
                server.runCommand("effect give @a minecraft:resistance 1000 1 true");
                server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    var tallyman = tallyman(minecraft, hall);
                    tallyman.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 4);
                    expect(tallyman.isAwake(), "A player's blow should wake the Tallyman");
                });
                waitFor(context, server, VEIL_WAIT_TICKS, "The blood veil should close the hall's way in", minecraft ->
                        citadel.wayIn().stream().allMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));

                // Down the nave, it raises its hand and marks the player with a whole count, seen from behind the player, unseen themselves
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, MOVE_WAIT_TICKS, "The Tallyman should mark the player", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    return tallyman(minecraft, hall).markOn(player(minecraft)) != null;
                });
                server.runOnServer(minecraft -> expect(tallyman(minecraft, hall).markOn(player(minecraft)).strokes() == TallymanPattern.STROKES,
                        "A fresh mark should hold a whole count"));
                waitForClient(context, SETTLE_TICKS, "The client should see the mark over the player", minecraft -> clientMark(minecraft).isPresent());
                context.waitTicks(4);
                context.takeScreenshot("shores-tallyman-marked");
                waitFor(context, server, TallymanPattern.strokeTicks(0) * 2 + SETTLE_TICKS, "The count should run down", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, atThrone);
                    var mark = tallyman(minecraft, hall).markOn(player(minecraft));
                    return mark != null && mark.strokes() <= TallymanPattern.STROKES - 2;
                });
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);
                context.waitTicks(2);
                context.takeScreenshot("shores-tallyman-count-hud");
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));

                // Stood at a lit stone a moment, the player strikes the count off and the stone goes dark
                waitFor(context, server, TallymanPattern.STRIKE_TICKS, "Standing at a lit stone should start striking the count off", minecraft ->
                {
                    holdAt(minecraft, byX, byY, byZ, atStone);
                    var mark = tallyman(minecraft, hall).markOn(player(minecraft));
                    return mark != null && mark.striking() >= TallymanPattern.STRIKE_TICKS / 2;
                });
                context.takeScreenshot("shores-tallyman-striking");
                waitFor(context, server, TallymanPattern.STRIKE_TICKS * 2, "Striking long enough at a lit stone should strike the count off", minecraft ->
                {
                    holdAt(minecraft, byX, byY, byZ, atStone);
                    return tallyman(minecraft, hall).markOn(player(minecraft)) == null;
                });
                context.waitTicks(4);
                context.takeScreenshot("shores-tallyman-struck");
                server.runOnServer(minecraft ->
                {
                    expect(!lit(minecraft, stone), "A stone a count was struck off at should go dark");
                    expect(VoidShores.level(minecraft).getBlockState(new BlockPos(stone[0], stone[1], stone[2])).is(ShoresContent.TALLY_STONE),
                            "A dark stone should stay in place");
                });

                // Marked and standing still, the count runs out and its stroke comes down on them
                float[] health = new float[1];
                server.runCommand(in + aimedPose(naveX, hall[1], naveZ, naveX, hall[1] + 1.5, naveZ - 6));
                server.runCommand("execute as @a at @a run voidheart shores pilgrim mark");
                waitFor(context, server, BLOW_WAIT, "The player's count should run out into the blow", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, null);
                    health[0] = player(minecraft).getHealth();
                    return marks(minecraft, hall).stream().anyMatch(mark -> mark.falling() && mark.blowAge(0) >= TallymanPattern.BLOW_BEAT / 2F);
                });
                context.takeScreenshot("shores-tallyman-blow-raised");
                waitFor(context, server, TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL, "The stroke should come down", minecraft ->
                        marks(minecraft, hall).stream().anyMatch(mark -> mark.falling() && mark.blowAge(0) > TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL));
                context.waitTicks(2);
                context.takeScreenshot("shores-tallyman-blow-down");
                server.runOnServer(minecraft -> expect(player(minecraft).getHealth() <= health[0] - HURT,
                        "The stroke should land on a player who stood still, from " + health[0] + " to " + player(minecraft).getHealth()));
                waitFor(context, server, TallymanPattern.BLOW_LIES + SETTLE_TICKS, "The fallen stroke should fade", minecraft -> marks(minecraft, hall).stream()
                        .noneMatch(TallyMark::falling));

                // Marked again, the player steps out from under the stroke in its beat and it misses
                server.runCommand("effect give @a minecraft:instant_health 1 4 true");
                server.runCommand(in + aimedPose(naveX, hall[1], naveZ, naveX, hall[1], naveZ - 3));
                server.runCommand("execute as @a at @a run voidheart shores pilgrim mark");
                waitFor(context, server, BLOW_WAIT, "The player's count should run out again", minecraft ->
                {
                    holdAt(minecraft, naveX, hall[1], naveZ, null);
                    return marks(minecraft, hall).stream().anyMatch(TallyMark::falling);
                });
                server.runCommand(in + aimedPose(naveX + DODGE, hall[1], naveZ, naveX, hall[1], naveZ));
                server.runOnServer(minecraft -> health[0] = player(minecraft).getHealth());
                waitFor(context, server, TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL + SETTLE_TICKS, "The stroke should come down beside the player",
                        minecraft -> marks(minecraft, hall).stream().noneMatch(mark -> mark.falling() && mark.blowAge(0) <= TallymanPattern.BLOW_BEAT
                                                                                                            + TallymanPattern.BLOW_FALL));
                server.runOnServer(minecraft -> expect(player(minecraft).getHealth() >= health[0],
                        "The stroke should miss a player who stepped away, from " + health[0] + " to " + player(minecraft).getHealth()));

                // A rune breaking marks every fighter not marked
                waitFor(context, server, BLOW_WAIT, "The player should be unmarked before the rune", minecraft ->
                {
                    var tallyman = tallyman(minecraft, hall);
                    var mark = tallyman.markOn(player(minecraft));
                    if (mark != null)
                        mark.discard();
                    return tallyman.move() == Pilgrim.RESTING && marks(minecraft, hall).isEmpty();
                });
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune 1");
                waitFor(context, server, SETTLE_TICKS, "A broken rune should mark the player", minecraft ->
                        tallyman(minecraft, hall).broken() >= 1 && tallyman(minecraft, hall).markOn(player(minecraft)) != null);

                // Slain, it falls: the veil lifts, its marks are gone, every stone is lit again and its fall is kept, and reset it re-forms
                server.runCommand("effect clear @a minecraft:invisibility");
                server.runOnServer(minecraft ->
                {
                    var tallyman = tallyman(minecraft, hall);
                    tallyman.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 100000);
                    expect(tallyman.isDeadOrDying(), "A great enough blow should slay the Tallyman");
                });
                waitFor(context, server, FALL_WAIT_TICKS, "The slain Tallyman should be gone, its veil lifted, its marks gone and its stones lit", minecraft ->
                        tallyman(minecraft, hall) == null
                        && citadel.wayIn().stream().noneMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL))
                        && marks(minecraft, hall).isEmpty()
                        && stones.stream().allMatch(each -> lit(minecraft, each)));
                server.runOnServer(minecraft -> expect(!PilgrimState.get(minecraft).stands(dominion), "The Tallyman's fall should be kept"));
                waitFor(context, server, SETTLE_TICKS * 3, "The player who fought the Tallyman should be given its ledger once", minecraft ->
                        player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.TALLYMANS_LEDGER))
                        && PilgrimState.get(minecraft).owed(player(minecraft).getUUID()) == 0);
                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                waitFor(context, server, RAISE_WAIT_TICKS, "The Tallyman should re-form before its throne", minecraft ->
                {
                    var tallyman = tallyman(minecraft, hall);
                    return PilgrimState.get(minecraft).stands(dominion) && tallyman != null && !tallyman.isAwake();
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Keeps the player standing at a place, looking at a point, or as they look. */
    private static void holdAt(MinecraftServer minecraft, double x, double y, double z, @Nullable Vec3 lookAt)
    {
        var player = player(minecraft);
        if (player.distanceToSqr(x, y, z) > 0.25)
            player.teleportTo(x, y, z);
        if (lookAt != null)
            player.lookAt(EntityAnchorArgument.Anchor.EYES, lookAt);
    }

    /** The Tallyman alive in its hall. */
    private static @Nullable Tallyman tallyman(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Tallyman.class, box(hall), Tallyman::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** The marks counting or falling in its hall. */
    private static List<TallyMark> marks(MinecraftServer minecraft, int[] hall)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(TallyMark.class, box(hall), mark -> !mark.isRemoved());
    }

    /** Whether a stone is lit now. */
    private static boolean lit(MinecraftServer minecraft, int[] stone)
    {
        var state = VoidShores.level(minecraft).getBlockState(new BlockPos(stone[0], stone[1], stone[2]));
        return state.is(ShoresContent.TALLY_STONE) && state.getValue(TallyStoneBlock.LIT);
    }

    /** The mark the client sees on its player. */
    private static Optional<TallyMark> clientMark(Minecraft minecraft)
    {
        var found = minecraft.level.getEntitiesOfClass(TallyMark.class, minecraft.player.getBoundingBox().inflate(8), mark -> mark.marks(minecraft.player));
        return found.isEmpty() ? Optional.empty() : Optional.of(found.getFirst());
    }

    private static AABB box(int[] hall)
    {
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }
}
