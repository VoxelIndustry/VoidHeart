package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.palatine.QuickeningDarkClient;
import net.voxelindustry.voidheart.common.content.abysswell.WellContent;
import net.voxelindustry.voidheart.common.content.abysswell.WellHeartTile;
import net.voxelindustry.voidheart.common.content.abysswell.WellSearch;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperPart;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart.State;
import net.voxelindustry.voidheart.common.content.palatine.quickening.Quickening;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningForms;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningMove;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningPhase;
import net.voxelindustry.voidheart.common.content.palatine.quickening.Quickenings;
import net.voxelindustry.voidheart.common.content.palatine.quickening.SeatGate;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatineSeat;
import net.voxelindustry.voidheart.common.world.palatine.SealedDoor;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.halls;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.setView;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.waitForLand;

/**
 * The Seat's foot in a real client: a sealed door that answers a warp shard only for whoever saw the other two fall, the way through it, what grows there woken,
 * its limbs set by the breath or cut away, its crystal open to blows only then, each of its moves landing and missed, the dark between two waves, everyone thrown
 * out of the halls once it is whole, before the well they came by with its portal shut or where they last stood outside, and its fall and what it gives.
 */
public class QuickeningClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int VIEW_CHUNKS = 10;
    private static final int WAVE_TICKS = (int) (PalatineBreath.PERIOD * 20);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamerule send_command_feedback false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamemode creative @a");
            server.runCommand("attribute @p minecraft:max_health base set 400");
            var saved = saveClient(context);
            int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                setView(context, VIEW_CHUNKS);
                var well = well(context, world, server);
                door(context, world, server);
                waking(context, server);
                growth(context, server);
                looks(context, server);
                moves(context, server);
                dark(context, server);
                whole(context, world, server, well);
                fallen(context, world, server);
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart palatine leave");
                context.waitTicks(20);
            }
            finally
            {
                server.runCommand("execute as @a run voidheart palatine breath free");
                setView(context, view);
                restoreClient(context, server, saved);
            }
        }
    }

    // Kit

    private static Quickening held(MinecraftServer minecraft)
    {
        var quickening = Quickenings.held(halls(minecraft));
        if (quickening == null)
            throw new AssertionError("It should hang at the Seat's foot");
        return quickening;
    }

    private static <T> T ask(TestServerContext server, Function<Quickening, T> what)
    {
        return server.computeOnServer(minecraft -> what.apply(held(minecraft)));
    }

    private static void tell(TestServerContext server, Consumer<Quickening> what)
    {
        server.runOnServer(minecraft -> what.accept(held(minecraft)));
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    private static boolean atFoot(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return player.level() == halls(minecraft) && SeatFoot.holds(player.getX(), player.getY(), player.getZ());
    }

    /** A place on the floor so far round to its right, so far out and so high over the floor. */
    private static Vec3 round(TestServerContext server, double degrees, double out, double up)
    {
        return ask(server, quickening ->
        {
            var way = Vec3.directionFromRotation(0, quickening.getYRot() + (float) degrees);
            return new Vec3(quickening.getX() + way.x * out, SeatFoot.FLOOR + up, quickening.getZ() + way.z * out);
        });
    }

    private static void go(ClientGameTestContext context, TestServerContext server, Vec3 feet, Vec3 at)
    {
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(feet.x, feet.y, feet.z, at.x, at.y, at.z));
        context.waitTicks(1);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, double degrees, double out)
    {
        server.runOnServer(GameTestKit::heal);
        server.runOnServer(minecraft -> player(minecraft).removeAllEffects());
        go(context, server, round(server, degrees, out, 0), round(server, 0, 0, 10));
    }

    private static void shoot(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        server.runCommand("tick freeze");
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(from.x, from.y - 1.6, from.z, at.x, at.y, at.z));
        context.waitTicks(4);
        context.takeScreenshot(TestScreenshotOptions.of("quickening-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
        server.runCommand("gamemode " + mode + " @a");
        server.runCommand("execute in voidheart:palatine run tp @a " + stood.x + " " + stood.y + " " + stood.z);
        server.runCommand("tick unfreeze");
    }

    private static void front(ClientGameTestContext context, TestServerContext server, String name)
    {
        shoot(context, server, name, round(server, 6, 34, 5), round(server, 0, 0, 9));
    }

    private static void strike(TestServerContext server, float damage)
    {
        server.runOnServer(minecraft -> held(minecraft).hurtServer(halls(minecraft), halls(minecraft).damageSources().playerAttack(player(minecraft)), damage));
    }

    private static List<KeeperPart> parts(MinecraftServer minecraft)
    {
        return halls(minecraft).getEntitiesOfClass(KeeperPart.class, held(minecraft).getBoundingBox().inflate(40), part -> !part.isRemoved());
    }

    /**
     * Waits for a wave of the breath to have just passed, so that none comes in the {@link PalatineBreath#PERIOD} after: given its limbs for review, the next
     * real wave would have it whole. What it is growing is cut away before the wave would set it.
     */
    private static void pastAWave(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        waitFor(context, server, WAVE_TICKS + 20, "A wave of the breath should pass", minecraft ->
        {
            var quickening = held(minecraft);
            double phase = PalatineBreath.phase(PalatineBreath.along(Palatine.key(halls(minecraft).getSeed()), quickening.getX(), quickening.getZ()),
                    PalatineBreath.seconds(halls(minecraft).getGameTime(), 0));
            if (phase > 0.9 && quickening.phase() == QuickeningPhase.HANG)
                quickening.cut();
            return phase > 0.005 && phase < 0.05;
        });
    }

    // What it checks

    private static InteractionResult lay(TestServerContext server, SealedDoor door)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var pos = new BlockPos(door.x(door.middle(), door.leaves()), door.floor() + 2, door.z(door.middle(), door.leaves()));
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
            return net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player, halls(minecraft), InteractionHand.MAIN_HAND, hit);
        });
    }

    /** Into the halls through a well's portal. @return where its heart stands */
    private static BlockPos well(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a at @s run voidheart abysswell build");
        var near = server.computeOnServer(minecraft -> player(minecraft).blockPosition());
        var well = server.computeOnServer(minecraft -> BlockPos.betweenClosedStream(near.offset(-8, -4, -8), near.offset(8, 4, 8))
                .filter(pos -> minecraft.overworld().getBlockState(pos).is(WellContent.WELL_HEART)).map(BlockPos::immutable).findFirst().orElseThrow());
        waitFor(context, server, 40, "The well should form", minecraft -> heart(minecraft, well).isFormed());
        server.runCommand("execute as @a at @s run voidheart abysswell open");
        waitFor(context, server, 2400, "Its portal should open", minecraft -> heart(minecraft, well).search().passable());
        var mouth = server.computeOnServer(minecraft -> heart(minecraft, well).mouth().getBottomCenter());
        server.runCommand("tp @a " + mouth.x + " " + mouth.y + " " + mouth.z);
        waitFor(context, server, 100, "The portal should lead to the halls", minecraft -> player(minecraft).level() == halls(minecraft));
        waitForLand(context, world, server);
        return well;
    }

    private static WellHeartTile heart(MinecraftServer minecraft, BlockPos well)
    {
        return (WellHeartTile) minecraft.overworld().getBlockEntity(well);
    }

    private static void door(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine door");
        waitForLand(context, world, server);
        var door = server.computeOnServer(minecraft ->
        {
            var at = player(minecraft).blockPosition();
            return SealedDoor.nearest(Palatine.key(halls(minecraft).getSeed()), at.getX(), at.getY(), at.getZ());
        });
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_SHARD, 2)));
        lay(server, door);
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> halls(minecraft).getEntities(QuickeningContent.GATE, gate -> true).isEmpty()
                && player(minecraft).getMainHandItem().getCount() == 2), "A door should stay shut, and take nothing, until the other two have fallen");
        server.runCommand("execute as @a run voidheart palatine quickening seen");
        lay(server, door);
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount() == 1), "The door should take one shard");
        var gate = server.computeOnServer(minecraft -> halls(minecraft).getEntities(QuickeningContent.GATE, entity -> true).getFirst());
        var face = server.computeOnServer(minecraft -> gate.face());
        var seam = server.computeOnServer(minecraft -> gate.position());
        server.runCommand("gamemode creative @a");
        context.waitTicks(SeatGate.PARTING_TICKS + 5);
        var before = seam.add(face.getStepX() * 26, 0, face.getStepZ() * 26);
        shoot(context, server, "door", before.add(0, 6, 0), seam.add(0, 16, 0));
        go(context, server, seam.add(face.getStepX() * 0.6, 0, face.getStepZ() * 0.6), seam);
        waitFor(context, server, 40, "Walking into the parted door should lead to the Seat's foot", QuickeningClientTest::atFoot);
        waitForLand(context, world, server);
        waitFor(context, server, 200, "It should hang there", minecraft -> Quickenings.held(halls(minecraft)) != null);
    }

    private static void waking(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(20);
        expect(ask(server, Quickening::phase) == QuickeningPhase.SLEEP, "It should sleep until somebody comes near");
        context.takeScreenshot(TestScreenshotOptions.of("quickening-arrival").withSize(SHOT_WIDTH, SHOT_HEIGHT));
        shoot(context, server, "asleep", round(server, 14, 30, 4), round(server, 0, 0, 13));
        shoot(context, server, "hall", round(server, 40, 74, 26), round(server, 0, 0, 10));
        float whole = ask(server, Quickening::getHealth);
        pastAWave(context, server);
        server.runCommand("gamemode survival @a");
        stand(context, server, 0, 36);
        waitFor(context, server, 20, "Somebody near should wake it", minecraft -> held(minecraft).phase() == QuickeningPhase.HANG);
        context.waitTicks(3);
        strike(server, 80);
        expect(ask(server, Quickening::getHealth) == whole, "Shut in its crystal nothing should hurt it");
    }

    private static void growth(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        tell(server, quickening -> quickening.grow(QuickPart.CLAW));
        context.waitTicks(60);
        expect(ask(server, quickening -> quickening.limb(QuickPart.CLAW)) == State.SOFT, "A limb it starts should be soft");
        expect(server.computeOnServer(minecraft -> parts(minecraft).size()) == 1, "A soft limb should be there to be struck");
        front(context, server, "claw-soft");
        shoot(context, server, "claw-close", round(server, -36, 24, 3), round(server, -50, 11, 4));
        tell(server, Quickening::breath);
        context.waitTicks(16);
        expect(ask(server, quickening -> quickening.limb(QuickPart.CLAW)) == State.HARD, "A wave of the breath should set it");
        front(context, server, "claw-hard");

        // Cut away before the next, its crystal opens
        server.runCommand("gamemode survival @a");
        stand(context, server, 0, 10);
        tell(server, quickening -> quickening.grow(QuickPart.GLAIVE));
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var part = parts(minecraft).getFirst();
            for (int n = 0; n < 40 && held(minecraft).phase() != QuickeningPhase.GAPE; n++)
            {
                held(minecraft).tickCount += 11;
                part.hurtServer(halls(minecraft), halls(minecraft).damageSources().playerAttack(player(minecraft)), 30);
            }
        });
        expect(ask(server, Quickening::phase) == QuickeningPhase.GAPE, "Cut away while soft, a limb should have its crystal open");
        expect(ask(server, quickening -> quickening.limb(QuickPart.GLAIVE)) == State.ABSENT, "What was cut away should be gone");
        server.runCommand("gamemode creative @a");
        context.waitTicks(30);
        front(context, server, "open");
        shoot(context, server, "open-close", round(server, 6, 13, 7), round(server, 0, 0, 7.5));
        float whole = ask(server, Quickening::getHealth);
        strike(server, 50);
        float cost = whole - ask(server, Quickening::getHealth);
        expect(cost > 20, "With its crystal open a blow should tell, it cost " + cost);
        for (int n = 0; n < 12; n++)
        {
            context.waitTicks(11);
            strike(server, 90);
        }
        expect(ask(server, Quickening::phase) != QuickeningPhase.GAPE, "Hurt enough it should shut its crystal again");
        cost = whole - ask(server, Quickening::getHealth);
        expect(cost <= HEALTH * GAPE_SHARE + 60, "One opening should cost it no more than its share, it cost " + cost);
    }

    /** Every limb, soft and set, pictured. */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(20);
        for (var part : List.of(QuickPart.WINGS, QuickPart.ARMS, QuickPart.COILS, QuickPart.GLAIVE))
        {
            if (ask(server, quickening -> quickening.limb(part)) == State.HARD)
                continue;
            tell(server, quickening -> quickening.grow(part));
            context.waitTicks(60);
            String name = part.name().toLowerCase(java.util.Locale.ROOT);
            double at = part == QuickPart.WINGS ? 125 : part == QuickPart.GLAIVE ? 0 : part.bearing() * 0.6;
            shoot(context, server, name + "-soft", round(server, at, 32, 7), round(server, 0, 0, 8));
            tell(server, quickening -> quickening.cut());
            context.waitTicks(4);
        }
    }

    private static void moves(ClientGameTestContext context, TestServerContext server)
    {
        pastAWave(context, server);
        server.runCommand("execute as @a run voidheart palatine quickening keep claw");
        context.waitTicks(20);
        server.runCommand("gamemode survival @a");

        // Its splinters
        float cost = move(context, server, QuickeningMove.SPLINTERS, 0, 24, 6 + QuickeningForms.MARK_TICKS - 5, "splinters", QuickeningForms.MARK_TICKS);
        expect(cost > SPLINTER_DAMAGE * 0.4, "Whoever stays on a mark should be struck, it cost " + cost);

        // Its claw, and whoever steps out from under it
        cost = move(context, server, QuickeningMove.CLAW, -10, 24, QuickeningForms.SLAM - 6, "claw-raised", QuickeningForms.SLAM + 2);
        expect(cost > SLAM_DAMAGE * 0.4, "Its claw should land on whoever stays under it, it cost " + cost);
        stand(context, server, -10, 24);
        float whole = health(server);
        tell(server, quickening -> quickening.attack(QuickeningMove.CLAW));
        context.waitTicks(QuickeningForms.AIMED + 3);
        stand(context, server, 40, 24);
        context.waitTicks(QuickeningForms.SLAM - QuickeningForms.AIMED);
        expect(health(server) == whole, "Out from under it, the claw should miss");
        shoot(context, server, "claw-down", round(server, 25, 30, 6), round(server, -10, 14, 3));

        // Its wings, from which a wall shelters
        tell(server, quickening -> quickening.keep(QuickPart.WINGS));
        context.waitTicks(10);
        double far = 26;
        cost = move(context, server, QuickeningMove.GALE, 0, far, QuickeningForms.GALE_FROM + 8, "gale", 30);
        double now = server.computeOnServer(minecraft -> Math.hypot(player(minecraft).getX() - held(minecraft).getX(), player(minecraft).getZ() - held(minecraft).getZ()));
        expect(now > far + 3 && cost > 0, "Its wings should push whoever is before them back, from " + far + " to " + now + ", and hurt, it cost " + cost);

        // Its hands
        tell(server, quickening -> quickening.keep(QuickPart.ARMS));
        context.waitTicks(10);
        cost = move(context, server, QuickeningMove.HANDS, 10, 24, 6 + QuickeningForms.MARK_TICKS + 5, "hands", 0);
        expect(cost > HAND_DAMAGE * 0.4, "Its hands should take hold of whoever stays, it cost " + cost);
        expect(server.computeOnServer(minecraft -> player(minecraft).hasEffect(MobEffects.SLOWNESS)), "Held by a hand, one should hardly move");

        // Its tail, passing under whoever is off the floor
        tell(server, quickening -> quickening.keep(QuickPart.COILS));
        context.waitTicks(10);
        cost = move(context, server, QuickeningMove.COIL, 0, 28, QuickeningForms.COIL_FROM + 16, "coil", 12);
        expect(cost > COIL_DAMAGE * 0.4, "Its tail should trip whoever stands in its way, it cost " + cost);

        // Its blade, the last it lacks
        pastAWave(context, server);
        server.runCommand("gamemode survival @a");
        tell(server, quickening -> quickening.keep(QuickPart.GLAIVE));
        if (ask(server, Quickening::phase) == QuickeningPhase.FINISHED)
            throw new AssertionError("Given its limbs for review it shouldn't be whole yet");
        context.waitTicks(10);
        cost = move(context, server, QuickeningMove.SWEEP, 0, 20, QuickeningForms.SWEEP_FROM + 8, "sweep", QuickeningForms.SWEEP_TICKS);
        expect(cost > SWEEP_DAMAGE * 0.4, "Its blade should strike whoever stands in its round, it cost " + cost);
        stand(context, server, 0, QuickeningForms.SWEEP_FAR + 6);
        whole = health(server);
        tell(server, quickening -> quickening.attack(QuickeningMove.SWEEP));
        context.waitTicks(QuickeningForms.SWEEP_FROM + QuickeningForms.SWEEP_TICKS + 2);
        expect(health(server) == whole, "Past its reach the blade should miss");
        server.runCommand("gamemode creative @a");
        context.waitTicks(10);
        front(context, server, "all");
        tell(server, Quickening::gape);
        context.waitTicks(20);
        shoot(context, server, "all-open", round(server, 0, 26, 4), round(server, 0, 0, 6));
        shoot(context, server, "all-side", round(server, 100, 40, 9), round(server, 0, 0, 8));
        shoot(context, server, "all-back", round(server, 180, 36, 9), round(server, 0, 0, 8));
        // Open, its own light holds the dark off; a move has it shut first
        tell(server, quickening -> quickening.attack(QuickeningMove.SWEEP));
        context.waitTicks(QuickeningForms.SWEEP_FROM + QuickeningForms.SWEEP_TICKS + 5);
    }

    /** Has it do a move with the player standing still before it, pictures it on the way, and gives what it cost them. */
    private static float move(ClientGameTestContext context, TestServerContext server, QuickeningMove move, double degrees, double out, int shotAt, String shot, int after)
    {
        stand(context, server, degrees, out);
        float whole = health(server);
        tell(server, quickening -> quickening.attack(move));
        context.waitTicks(shotAt);
        shoot(context, server, shot, round(server, degrees + 30, 38, 19), round(server, degrees, 12, 3));
        context.waitTicks(after);
        return whole - health(server);
    }

    private static float shown(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> QuickeningDarkClient.now(1));
    }

    private static void dark(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine breath 2");
        context.waitTicks(30);
        expect(shown(context) < 0.05F, "On a wave it should be light, it is dark by " + shown(context));
        front(context, server, "light");
        server.runCommand("execute as @a run voidheart palatine breath 70");
        context.waitTicks(30);
        expect(shown(context) > 0.95F, "Between two waves it should be dark, it is by " + shown(context));
        front(context, server, "dark");
        tell(server, quickening -> quickening.grow(QuickPart.ARMS));
        context.waitTicks(60);
        shoot(context, server, "dark-soft", round(server, 8, 26, 3), round(server, 0, 6, 5));
        server.runCommand("execute as @a run voidheart palatine breath free");
    }

    private static void whole(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, TestServerContext server, BlockPos well)
    {
        server.runCommand("gamemode survival @a");
        stand(context, server, 0, 40);
        tell(server, Quickening::finish);
        waitFor(context, server, 60, "It should rise", minecraft -> held(minecraft).phaseTime(0) >= 34);
        shoot(context, server, "whole-bursting", round(server, 6, 42, 3), round(server, 0, 0, 14));
        waitFor(context, server, 60, "It should stand", minecraft -> held(minecraft).phaseTime(0) >= 76);
        shoot(context, server, "whole", round(server, 4, 44, 3), round(server, 0, 0, 16));
        float left = health(server);
        waitFor(context, server, FINISH_TICKS, "Whole, it should have everyone gone", minecraft -> !atFoot(minecraft));
        expect(health(server) == left, "Thrown out, nobody should be hurt");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var heart = heart(minecraft, well);
            expect(player.level() == minecraft.overworld() && player.position().distanceTo(heart.outside()) < 3, "They should be out before the well they came by, not at "
                    + player.position() + " in " + player.level().dimension().identifier());
            expect(heart.search().phase() == WellSearch.Phase.CLOSING || heart.search().phase() == WellSearch.Phase.STILL, "Its portal should be cut off, not " + heart.search().phase());
        });
        expect(server.computeOnServer(minecraft -> Quickenings.held(halls(minecraft)) == null), "Nothing should hang at the Seat's foot once they are gone");
        context.waitTicks(SeatGate.PARTING_TICKS + 5);
        context.takeScreenshot(TestScreenshotOptions.of("quickening-out").withSize(SHOT_WIDTH, SHOT_HEIGHT));
        expect(server.computeOnServer(minecraft -> halls(minecraft).getEntities(QuickeningContent.GATE, gate -> true).isEmpty()), "The door should have shut");

        // Whoever came down by no well is back where they stood outside
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        server.runCommand("execute as @a run voidheart palatine quickening");
        waitForLand(context, world, server);
        waitFor(context, server, 200, "It should hang there again", minecraft -> Quickenings.held(halls(minecraft)) != null);
        tell(server, Quickening::finish);
        waitFor(context, server, FINISH_TICKS + 60, "Whole again, it should have everyone gone", minecraft -> !atFoot(minecraft));
        server.runOnServer(minecraft -> expect(player(minecraft).level() == minecraft.overworld() && player(minecraft).position().distanceTo(stood) < 8,
                "They should be back where they stood outside, not at " + player(minecraft).position() + " in " + player(minecraft).level().dimension().identifier()));
        context.waitTicks(20);
    }

    private static void fallen(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine quickening");
        waitForLand(context, world, server);
        waitFor(context, server, 200, "A door opened again, it should grow again", minecraft -> Quickenings.held(halls(minecraft)) != null);
        server.runCommand("clear @a");
        stand(context, server, 0, 20);
        context.waitTicks(5);
        tell(server, Quickening::gape);
        context.waitTicks(20);
        strike(server, 1);
        server.runCommand("execute as @a run voidheart palatine quickening slay");
        context.waitTicks(DEATH_TICKS / 3);
        front(context, server, "falling");
        waitFor(context, server, DEATH_TICKS + 40, () -> "Its fall should give each a handful of shards", minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD) == SHARDS);
        expect(server.computeOnServer(minecraft -> PalatineBossState.get(minecraft).saw(player(minecraft).getUUID(), PalatineBoss.QUICKENING)), "Its fall should be remembered");
        waitFor(context, server, 40, "Its fall should teach what was seen of the Seat", minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.EMPTY_SEAT));
        // What is held is still what fell until it has come apart
        waitFor(context, server, DEATH_TICKS + 40, "It should come apart", minecraft -> Quickenings.held(halls(minecraft)) == null);
        context.waitTicks(40);
        expect(server.computeOnServer(minecraft -> Quickenings.held(halls(minecraft)) == null), "It shouldn't grow again until a door is opened");

        // Out by the way they came
        var out = server.computeOnServer(minecraft ->
        {
            int quarter = PalatineSeat.quarter(Palatine.key(halls(minecraft).getSeed()));
            return new Vec3(SeatFoot.middleX() + SeatFoot.x(quarter, 0, SeatFoot.DOOR) + 0.5, SeatFoot.FLOOR, SeatFoot.middleZ() + SeatFoot.z(quarter, 0, SeatFoot.DOOR) + 0.5);
        });
        go(context, server, out, out.add(0, 1.6, 4));
        waitFor(context, server, 60, "The door at the Seat's foot should lead back", minecraft -> !atFoot(minecraft));
    }
}
