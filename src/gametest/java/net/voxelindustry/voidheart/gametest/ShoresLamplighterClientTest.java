package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.effect.MobEffects;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.DarkHand;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Lamplighter;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplighterHands;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplighterPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.NaveLampBlock;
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
 * The Lamplighter on real blocks: it hangs dormant before its throne, its lantern hanging from its right hand, every lamp of its nave burning full; struck
 * it wakes and the dark falls over its hall beyond the lamps' light; it raises its left hand and the lamp the player stands by gutters, then is snuffed;
 * the player stands at it and kindles it again, no hand reaching for them while they tend it or stand in its light; lingering in the dark, a hand reaches
 * up at them and closes, slowing them; a rune breaking snuffs the lamp lighting the player; with its pattern grown its lamps burn lower and hands come
 * several at once; and slain it falls, every lamp burning full again, and re-forms when reset. Takes pictures of it dormant, its hall gone dark round the
 * lamps, the snuff's telegraph and the lamp snuffed, a lamp kindling, a hand rising and closing, the dark after a rune, its lamps burning low, and hands
 * at eight runes.
 */
public class ShoresLamplighterClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RAISE_WAIT_TICKS    = 400;
    private static final int VEIL_WAIT_TICKS     = 200;
    /** Long enough for it to wait out its gap between snuffs and pick its move. */
    private static final int MOVE_WAIT_TICKS     = 1200;
    /** How long the dark takes to fall over its hall as it wakes, and a little more. */
    private static final int DARK_FALLS_TICKS    = 50;
    private static final int FALL_WAIT_TICKS     = Pilgrim.DEATH_TICKS + 100;
    /** The lamp the player stands by, on the west slab of the nave's middle row, and how far beside its stand they stand. */
    private static final int    LAMP         = 2;
    private static final double BESIDE       = 1;
    /** How far down the nave the hall is seen from a corner of the dais, and how far aside of its throne. */
    private static final int    NAVE_LOOK    = 34;
    private static final int    DAIS_ASIDE   = 7;
    private static final int    NAVE_BACK    = 16;
    /** With its pattern grown to its third step, its lamps burn at their lowest. */
    private static final int    GROWN        = PilgrimRunes.STEP_EVERY * 2;
    /** How far ahead down the nave the player looks while hands reach for them, so they are seen from behind and above. */
    private static final int    HAND_LOOK    = 3;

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
                int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == ShoresPilgrim.LAMPLIGHTER).findFirst().orElseThrow();
                var citadel = plan.citadel(dominion);
                var throne = citadel.stations().getFirst();
                int[] hall = citadel.hall();
                var lamps = citadel.lamps();
                int[] lamp = lamps.get(LAMP);
                var lampAt = new BlockPos(lamp[0], lamp[1], lamp[2]);
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                // Beside the lamp's stand on its slab, east of it toward the aisle
                double byX = lamp[0] + 0.5 + BESIDE, byY = lamp[1] - ShoresCitadel.LAMP_STAND, byZ = lamp[2] + 0.5;
                String fromDais = in + aimedPose(throne[0] - DAIS_ASIDE, hall[1] + ShoresCitadel.DAIS_RISE, throne[2] + 1, throne[0], hall[1],
                        throne[2] + NAVE_LOOK);

                // Dormant before its throne, its lantern in hand and every lamp burning full
                server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, RAISE_WAIT_TICKS, "The Lamplighter should stand in its hall", minecraft -> lamplighter(minecraft, hall) != null);
                server.runCommand(in + aimedPose(throne[0], hall[1], throne[2] + NAVE_BACK, throne[0], throne[1] + 2.5, throne[2]));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-lamplighter-dormant");
                server.runOnServer(minecraft ->
                {
                    expect(!lamplighter(minecraft, hall).isAwake(), "The Lamplighter should sleep until struck");
                    expect(lamps.size() == ShoresCitadel.LAMPS.length, "The Lamplighter's hall should have its lamps");
                    for (int[] each : lamps)
                        expect(flame(minecraft, each) == LamplighterPattern.FULL, "Every lamp should burn full while it sleeps, not " + flame(minecraft, each));
                });

                // Struck, it wakes, the veil falls over the way in and the dark over its hall beyond the lamps' light
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    var lamplighter = lamplighter(minecraft, hall);
                    lamplighter.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 4);
                    expect(lamplighter.isAwake(), "A player's blow should wake the Lamplighter");
                });
                waitFor(context, server, VEIL_WAIT_TICKS, "The blood veil should close the hall's way in", minecraft ->
                        citadel.wayIn().stream().allMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL)));
                server.runCommand(fromDais);
                waitForClient(context, SETTLE_TICKS * 3, "The client should know the Lamplighter's hall and see it awake",
                        minecraft -> clientLamplighter(minecraft).filter(lamplighter -> lamplighter.isAwake() && lamplighter.hallKnown()).isPresent());
                context.waitTicks(DARK_FALLS_TICKS);
                context.takeScreenshot("shores-lamplighter-dark");
                server.runOnServer(minecraft ->
                {
                    var lamplighter = lamplighter(minecraft, hall);
                    var level = VoidShores.level(minecraft);
                    expect(lamplighter.inLight(level, byX, byZ), "Beside a lit lamp should lie in its light");
                    expect(!lamplighter.inLight(level, throne[0], throne[2] + NAVE_LOOK / 2.0), "The middle of the nave should lie in the dark");
                });

                // Stood by a lamp, it raises its left hand and that lamp gutters, then is snuffed; seen from behind the player, unseen themselves
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, MOVE_WAIT_TICKS, "The Lamplighter should raise its hand to snuff the player's lamp", minecraft ->
                {
                    var lamplighter = lamplighter(minecraft, hall);
                    var player = player(minecraft);
                    if (player.distanceToSqr(byX, byY, byZ) > 0.25)
                        player.teleportTo(byX, byY, byZ);
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, lamplighter.position().add(0, 2, 0));
                    return lamplighter.move() == Lamplighter.SNUFF && lamplighter.moveAge() >= Pilgrim.TELEGRAPH / 2
                           && flame(minecraft, lamp) == LamplighterPattern.GUTTERING;
                });
                context.takeScreenshot("shores-lamplighter-snuff-telegraph");
                waitFor(context, server, Pilgrim.TELEGRAPH, "The player's lamp should be snuffed", minecraft -> flame(minecraft, lamp) == LamplighterPattern.OUT);
                context.waitTicks(4);
                context.takeScreenshot("shores-lamplighter-snuffed");
                server.runOnServer(minecraft ->
                {
                    var lamplighter = lamplighter(minecraft, hall);
                    expect(!lamplighter.inLight(VoidShores.level(minecraft), byX, byZ), "With its lamp snuffed, the player should stand in the dark");
                    expect(VoidShores.level(minecraft).getBlockState(lampAt).is(ShoresContent.NAVE_LAMP), "A snuffed lamp should stay in place");
                });

                // Stood at it a few seconds, the player kindles it again, no hand reaching for them while they tend it nor once they stand in its light
                boolean[] reached = new boolean[1];
                context.waitTicks(LamplighterPattern.KINDLE_TICKS / 2);
                context.takeScreenshot("shores-lamplighter-kindling");
                waitFor(context, server, LamplighterPattern.KINDLE_TICKS * 2, "Standing at a snuffed lamp should kindle it again", minecraft ->
                {
                    var player = player(minecraft);
                    if (player.distanceToSqr(byX, byY, byZ) > 0.25)
                        player.teleportTo(byX, byY, byZ);
                    reached[0] |= !hands(minecraft, hall).isEmpty();
                    return flame(minecraft, lamp) > LamplighterPattern.GUTTERING;
                });
                for (int tick = 0; tick < LamplighterHands.GRACE + SETTLE_TICKS; tick++)
                {
                    context.waitTick();
                    server.runOnServer(minecraft -> reached[0] |= !hands(minecraft, hall).isEmpty());
                }
                expect(!reached[0], "No hand should reach for a player tending a lamp or standing in its light");

                // Lingering in the dark down the nave, a hand reaches up at them once their grace is out and closes on them
                double darkX = throne[0], darkZ = throne[2] + NAVE_LOOK / 2.0;
                server.runCommand(in + aimedPose(darkX, hall[1], darkZ, darkX, hall[1], darkZ - HAND_LOOK));
                waitFor(context, server, LamplighterHands.GRACE + LamplighterHands.CLOSES + SETTLE_TICKS, "A hand should reach up at the player lingering in the dark",
                        minecraft -> hands(minecraft, hall).stream().anyMatch(hand -> hand.tickCount >= LamplighterHands.CLOSES - 3));
                context.takeScreenshot("shores-lamplighter-hand-rising");
                waitFor(context, server, LamplighterHands.LIFE, "The hand should close on the player standing over it", minecraft ->
                        hands(minecraft, hall).stream().anyMatch(DarkHand::caught));
                context.waitTicks(2);
                context.takeScreenshot("shores-lamplighter-hand-grasp");
                server.runOnServer(minecraft -> expect(player(minecraft).hasEffect(MobEffects.SLOWNESS), "A hand closing on the player should slow them"));
                server.runCommand(in + aimedPose(byX, byY, byZ, byX, byY, byZ - 1));
                waitFor(context, server, LamplighterHands.LIFE + SETTLE_TICKS, "The hands should sink away", minecraft -> hands(minecraft, hall).isEmpty());

                // A rune breaking snuffs the lamp lighting the player
                server.runCommand("execute as @a at @a run voidheart shores pilgrim kindle");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune 1");
                waitFor(context, server, SETTLE_TICKS * 3, "A broken rune should snuff the lamp lighting the player",
                        minecraft -> lamplighter(minecraft, hall).broken() >= 1 && flame(minecraft, lamp) == LamplighterPattern.OUT);
                server.runCommand("effect clear @a minecraft:invisibility");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand(fromDais);
                context.waitTicks(SETTLE_TICKS * 2);
                context.takeScreenshot("shores-lamplighter-rune-dark");

                // With its pattern grown its lamps burn lower and reach less far, and hands come three at a time
                server.runCommand("execute as @a at @a run voidheart shores pilgrim kindle");
                server.runCommand("execute as @a at @a run voidheart shores pilgrim rune " + GROWN);
                waitFor(context, server, SETTLE_TICKS * 3, "The Lamplighter's runes should break", minecraft -> lamplighter(minecraft, hall).broken() == GROWN);
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                server.runCommand(in + aimedPose(darkX, hall[1], darkZ, darkX, hall[1], darkZ - HAND_LOOK));
                waitFor(context, server, LamplighterHands.GRACE + LamplighterHands.CLOSES + SETTLE_TICKS, "Several hands should reach up at once with its pattern grown",
                        minecraft -> hands(minecraft, hall).stream().filter(hand -> hand.tickCount >= LamplighterHands.CLOSES - 3).count() >= 2);
                context.takeScreenshot("shores-lamplighter-hands-grown");
                server.runCommand("effect clear @a minecraft:invisibility");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand(fromDais);
                context.waitTicks(SETTLE_TICKS * 2);
                context.takeScreenshot("shores-lamplighter-low");
                server.runOnServer(minecraft ->
                {
                    int low = 0;
                    for (int[] each : lamps)
                    {
                        int flame = flame(minecraft, each);
                        expect(flame == LamplighterPattern.OUT || flame == LamplighterPattern.GUTTERING || flame == LamplighterPattern.flame(GROWN),
                                "A lit lamp should burn low with its pattern grown, not at " + flame);
                        if (flame == LamplighterPattern.flame(GROWN))
                            low++;
                    }
                    expect(low > 0, "Some lamps should still burn, low");
                });

                // Slain, it falls: the veil lifts, every lamp burns full again and its fall is kept, and reset it re-forms
                server.runOnServer(minecraft ->
                {
                    var lamplighter = lamplighter(minecraft, hall);
                    lamplighter.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 100000);
                    expect(lamplighter.isDeadOrDying(), "A great enough blow should slay the Lamplighter");
                });
                waitFor(context, server, FALL_WAIT_TICKS, "The slain Lamplighter should be gone, its veil lifted and its lamps burning full", minecraft ->
                        lamplighter(minecraft, hall) == null
                        && citadel.wayIn().stream().noneMatch(cell -> VoidShores.level(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2]))
                                .is(ShoresContent.BLOOD_VEIL))
                        && lamps.stream().allMatch(each -> flame(minecraft, each) == LamplighterPattern.FULL));
                server.runOnServer(minecraft -> expect(!PilgrimState.get(minecraft).stands(dominion), "The Lamplighter's fall should be kept"));
                waitFor(context, server, SETTLE_TICKS * 3, "The player who fought the Lamplighter should be given its snuffer once", minecraft ->
                        player(minecraft).getInventory().contains(stack -> stack.is(VoidHeartItems.LAMPLIGHTERS_SNUFFER))
                        && PilgrimState.get(minecraft).owed(player(minecraft).getUUID()) == 0);
                server.runCommand("execute as @a at @a run voidheart shores pilgrim reset");
                waitFor(context, server, RAISE_WAIT_TICKS, "The Lamplighter should re-form before its throne", minecraft ->
                {
                    var lamplighter = lamplighter(minecraft, hall);
                    return PilgrimState.get(minecraft).stands(dominion) && lamplighter != null && !lamplighter.isAwake();
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The Lamplighter alive in its hall. */
    private static @Nullable Lamplighter lamplighter(MinecraftServer minecraft, int[] hall)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Lamplighter.class, box(hall), Lamplighter::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    /** The hands risen in its hall. */
    private static List<DarkHand> hands(MinecraftServer minecraft, int[] hall)
    {
        return VoidShores.level(minecraft).getEntitiesOfClass(DarkHand.class, box(hall));
    }

    /** The flame a lamp burns at now, or -1 where it is gone. */
    private static int flame(MinecraftServer minecraft, int[] lamp)
    {
        var state = VoidShores.level(minecraft).getBlockState(new BlockPos(lamp[0], lamp[1], lamp[2]));
        return state.is(ShoresContent.NAVE_LAMP) ? state.getValue(NaveLampBlock.FLAME) : -1;
    }

    /** The Lamplighter as the client sees it, nearest the player. */
    private static Optional<Lamplighter> clientLamplighter(Minecraft minecraft)
    {
        var found = minecraft.level.getEntitiesOfClass(Lamplighter.class, minecraft.player.getBoundingBox().inflate(96), Lamplighter::isAlive);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.getFirst());
    }

    private static AABB box(int[] hall)
    {
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }
}
