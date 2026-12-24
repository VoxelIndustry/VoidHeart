package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.WarpBlightScreen;
import net.voxelindustry.voidheart.common.content.blight.ThrownBlightSpear;
import net.voxelindustry.voidheart.common.content.palatine.boss.BossRemnant;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.State;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.Weapon;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBolt;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeFireBlock;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeMaster;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgePhase;
import net.voxelindustry.voidheart.common.content.palatine.forge.Forges;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.ForgeHall;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.halls;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.setView;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.waitForLand;

/**
 * The forge's master in a real client: at work until somebody comes near, his needle's thrusts leaving threads he pulls, his weapon broken on the anvil and
 * another improved there, his scythe sparing whoever stands under its shaft, his pike's hole and his coming out of it, his bolts tying one down until struck, his
 * hammer and unfinished arm once all is broken, whoever keeps to the air shot down, and his fall, whose hammer holds out a weapon and whose hearth goes cold.
 */
public class ForgeMasterClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int VIEW_CHUNKS = 8;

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
                server.runCommand("execute as @a run voidheart palatine forge");
                waitForLand(context, world, server);
                waitFor(context, server, 200, "He should be at his anvil", minecraft -> Forges.held(halls(minecraft)) != null);
                context.waitTicks(10);
                working(context, server);
                needle(context, server);
                broken(context, server);
                scythe(context, server);
                improved(context, server);
                pike(context, server);
                repeater(context, server);
                last(context, server);
                aloft(context, server);
                fallen(context, server);
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart palatine leave");
                context.waitTicks(20);
            }
            finally
            {
                setView(context, view);
                restoreClient(context, server, saved);
            }
        }
    }

    private static ForgeMaster held(net.minecraft.server.MinecraftServer minecraft)
    {
        var master = Forges.held(halls(minecraft));
        if (master == null)
            throw new AssertionError("He should be in his forge");
        return master;
    }

    private static <T> T ask(TestServerContext server, Function<ForgeMaster, T> what)
    {
        return server.computeOnServer(minecraft -> what.apply(held(minecraft)));
    }

    private static void tell(TestServerContext server, Consumer<ForgeMaster> what)
    {
        server.runOnServer(minecraft -> what.accept(held(minecraft)));
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, int ticks, ForgePhase phase)
    {
        waitFor(context, server, ticks, () -> "He should come to " + phase + ", he is at " + ask(server, ForgeMaster::phase), minecraft -> held(minecraft).phase() == phase);
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    private static Vec3 beside(TestServerContext server, double ahead, double aside, double up)
    {
        return ask(server, master ->
        {
            var way = Vec3.directionFromRotation(0, master.getYRot());
            return new Vec3(master.getX() + way.x * ahead - way.z * aside, ForgeHall.FLOOR + up, master.getZ() + way.z * ahead + way.x * aside);
        });
    }

    private static void go(ClientGameTestContext context, TestServerContext server, Vec3 feet, Vec3 at)
    {
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(feet.x, feet.y, feet.z, at.x, at.y, at.z));
        context.waitTicks(1);
    }

    /** Has him in the middle of his hall with a weapon in his hand, and the player so far before him, whole. */
    private static void arm(ClientGameTestContext context, TestServerContext server, Weapon weapon, boolean warp, double far)
    {
        tell(server, master ->
        {
            master.setPos(ForgeHall.middleX() + 0.5, ForgeHall.FLOOR, ForgeHall.middleZ() + 0.5);
            master.setYRot(0);
            if (weapon != null)
                master.arm(weapon, warp);
        });
        server.runOnServer(GameTestKit::heal);
        go(context, server, beside(server, far, 0, 0), beside(server, 0, 0, 3));
    }

    private static void attack(TestServerContext server, ForgePhase phase)
    {
        tell(server, master -> master.attack(phase));
    }

    /** Holds the world still, looks at it from somewhere else and comes back. */
    private static void shoot(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        server.runCommand("tick freeze");
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(from.x, from.y - 1.6, from.z, at.x, at.y, at.z));
        context.waitTicks(4);
        context.takeScreenshot(TestScreenshotOptions.of("forge-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
        server.runCommand("gamemode " + mode + " @a");
        server.runCommand("execute in voidheart:palatine run tp @a " + stood.x + " " + stood.y + " " + stood.z);
        server.runCommand("tick unfreeze");
    }

    private static void side(ClientGameTestContext context, TestServerContext server, String name)
    {
        shoot(context, server, name, beside(server, 9, 9, 5), beside(server, 2.5, 0, 2.6));
    }

    private static boolean lit(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var state = halls(minecraft).getBlockState(new BlockPos(ForgeHall.middleX(), ForgeHall.FLOOR, ForgeHall.middleZ() - ForgeHall.HALF - 3));
            return state.is(ForgeContent.COALS) && state.getValue(ForgeFireBlock.LIT);
        });
    }

    private static void working(ClientGameTestContext context, TestServerContext server)
    {
        expect(ask(server, ForgeMaster::phase) == ForgePhase.WORK, "He should be at work");
        waitFor(context, server, 40, "His hearth should burn", minecraft -> halls(minecraft).getGameTime() > 0);
        expect(lit(server), "His hearth should burn while he is there");
        shoot(context, server, "hall", new Vec3(ForgeHall.middleX() + 0.5, ForgeHall.FLOOR + 2.6, ForgeHall.middleZ() + 22), new Vec3(ForgeHall.middleX() + 0.5, ForgeHall.FLOOR + 6, ForgeHall.middleZ() - 14));
        shoot(context, server, "work", beside(server, 10, 6, 4), beside(server, 1, 0, 3));
        shoot(context, server, "work-close", beside(server, 7, 1.5, 4.6), beside(server, 0, 0, 3.6));
        shoot(context, server, "work-back", beside(server, -6, 5, 5), beside(server, 0, 0, 3.4));
        server.runCommand("gamemode survival @a");
        context.waitTicks(40);
        expect(ask(server, ForgeMaster::phase) == ForgePhase.WORK, "He should work on while nobody comes near");
        go(context, server, beside(server, 11, 0, 0), beside(server, 0, 0, 4));
        waitForPhase(context, server, 20, ForgePhase.TAKE);
        context.waitTicks(TAKE_DRAWN + 6);
        side(context, server, "take");
        waitForPhase(context, server, 40, ForgePhase.STRIDE);
        expect(ask(server, ForgeMaster::weapon) == Weapon.NEEDLE, "He should have taken his needle up");
    }

    private static void needle(ClientGameTestContext context, TestServerContext server)
    {
        arm(context, server, Weapon.NEEDLE, false, 8);
        float whole = health(server);
        attack(server, ForgePhase.LUNGE);
        context.waitTicks(LUNGE_WINDUP - 2);
        side(context, server, "needle-drawn");
        context.waitTicks(5);
        side(context, server, "needle-thrust");
        context.waitTicks(LUNGE_TICKS + 2);
        expect(whole - health(server) > LUNGE_DAMAGE * 0.4, "His thrust should tell, it cost " + (whole - health(server)));
        int threads = server.computeOnServer(minecraft -> held(minecraft).threads(player(minecraft)));
        expect(threads >= 1, "His thrust should leave a thread");
        waitForPhase(context, server, LUNGE_EACH * LUNGES + 5, ForgePhase.UNSEAM);
        server.runOnServer(GameTestKit::heal);
        whole = health(server);
        context.waitTicks(UNSEAM_TICKS - 10);
        side(context, server, "needle-threads");
        waitForPhase(context, server, 30, ForgePhase.STRIDE);
        expect(whole - health(server) > UNSEAM_DAMAGE * 0.4, "The threads pulled should tell, it cost " + (whole - health(server)));
        expect(server.computeOnServer(minecraft -> held(minecraft).threads(player(minecraft))) == 0, "Pulled, no thread should be left");

        // Struck hard enough meanwhile, he lets them go
        arm(context, server, Weapon.NEEDLE, true, 8);
        attack(server, ForgePhase.LUNGE);
        context.waitTicks(LUNGE_EACH + LUNGE_WINDUP - 1);
        side(context, server, "needle-warp");
        waitForPhase(context, server, LUNGE_EACH * LUNGES, ForgePhase.UNSEAM);
        server.runOnServer(GameTestKit::heal);
        whole = health(server);
        strike(server, UNSEAM_CUT + 1);
        context.waitTicks(3);
        expect(ask(server, ForgeMaster::phase) != ForgePhase.UNSEAM && whole == health(server), "Struck enough he should let his threads go");
    }

    private static void strike(TestServerContext server, float damage)
    {
        server.runOnServer(minecraft ->
        {
            held(minecraft).hurtServer(halls(minecraft), halls(minecraft).damageSources().playerAttack(player(minecraft)), damage);
        });
    }

    private static void broken(ClientGameTestContext context, TestServerContext server)
    {
        arm(context, server, Weapon.NEEDLE, false, 10);
        tell(server, ForgeMaster::goBack);
        context.waitTicks(LEAP_WINDUP + LEAP_TICKS / 2);
        side(context, server, "leap");
        waitForPhase(context, server, 40, ForgePhase.TEMPER);
        server.runOnServer(GameTestKit::heal);
        go(context, server, beside(server, 11, 0, 0), beside(server, 0, 0, 4));
        float whole = health(server);
        context.waitTicks(TEMPER_FIRST + 10);
        shoot(context, server, "temper", beside(server, 12, 8, 6), beside(server, 2, 0, 1.5));
        shoot(context, server, "temper-close", beside(server, 6.5, 3, 4.5), beside(server, 1.5, 0, 2.6));
        context.waitTicks(14);
        expect(whole - health(server) > RING_DAMAGE * 0.4, "A ring should tell on whoever stands on the floor, it cost " + (whole - health(server)));
        strike(server, HEALTH * BREAKS_AT / TEMPER_SHARE + 5);
        context.waitTicks(2);
        expect(ask(server, ForgeMaster::phase) == ForgePhase.SHATTER, "Struck hard enough at the anvil his weapon should break, he is at " + ask(server, ForgeMaster::phase));
        expect(ask(server, master -> master.arsenal().state(Weapon.NEEDLE)) == State.BROKEN, "It should be broken for good");
        context.waitTicks(8);
        side(context, server, "shatter");
        waitForPhase(context, server, SHATTER_TICKS + 10, ForgePhase.TAKE);
        waitForPhase(context, server, TAKE_TICKS + 10, ForgePhase.STRIDE);
        expect(ask(server, ForgeMaster::weapon) == Weapon.SCYTHE, "He should take the next one up");
    }

    private static void scythe(ClientGameTestContext context, TestServerContext server)
    {
        arm(context, server, Weapon.SCYTHE, false, 7);
        float whole = health(server);
        shoot(context, server, "scythe", beside(server, 11, 7, 5), beside(server, 0, 0, 4));
        attack(server, ForgePhase.REAP);
        context.waitTicks(REAP_WINDUP + REAP_TICKS / 2);
        shoot(context, server, "scythe-reap", beside(server, 13, 4, 9), beside(server, 2, 0, 1.5));
        context.waitTicks(REAP_TICKS);
        expect(whole - health(server) > REAP_DAMAGE * 0.4, "His scythe should tell at its reach, it cost " + (whole - health(server)));
        arm(context, server, Weapon.SCYTHE, false, 2);
        whole = health(server);
        attack(server, ForgePhase.REAP);
        context.waitTicks(REAP_WINDUP + REAP_TICKS + 3);
        expect(whole == health(server), "Under its shaft nobody should be struck, it cost " + (whole - health(server)));
        arm(context, server, Weapon.SCYTHE, false, 8);
        attack(server, ForgePhase.RAISE);
        context.waitTicks(RAISE_AT + 4);
        side(context, server, "scythe-raise");
        expect(server.computeOnServer(minecraft -> !halls(minecraft).getEntities(VoidHeartEntities.WRAITH, entity -> true).isEmpty()), "He should raise wraiths");
    }

    private static void improved(ClientGameTestContext context, TestServerContext server)
    {
        tell(server, ForgeMaster::goBack);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> halls(minecraft).getEntities(VoidHeartEntities.WRAITH, entity -> entity.isAlive()).isEmpty()), "What he raised should go with the scythe");
        waitForPhase(context, server, 40, ForgePhase.TEMPER);
        server.runCommand("gamemode creative @a");
        waitForPhase(context, server, TEMPER_TICKS + 10, ForgePhase.STRIDE);
        server.runCommand("gamemode survival @a");
        expect(ask(server, master -> master.arsenal().state(Weapon.SCYTHE)) == State.WARP && ask(server, ForgeMaster::isWarp), "Left alone, he should better it");
        arm(context, server, Weapon.SCYTHE, true, 12);
        float whole = health(server);
        attack(server, ForgePhase.GATHER);
        double far = server.computeOnServer(minecraft -> player(minecraft).distanceTo(held(minecraft)));
        context.waitTicks(GATHER_WINDUP - 2);
        double near = server.computeOnServer(minecraft -> player(minecraft).distanceTo(held(minecraft)));
        expect(near < far - 1.5, "It should gather whoever is near in, from " + far + " to " + near);
        shoot(context, server, "scythe-gather", beside(server, 13, 6, 8), beside(server, 1, 0, 2));
        context.waitTicks(GATHER_TICKS + 4);
        expect(whole - health(server) > REAP_DAMAGE * 0.4 || near < REAP_INSIDE + 0.5, "Its round should tell, it cost " + (whole - health(server)));
    }

    private static List<ThrownBlightSpear> spears(net.minecraft.server.MinecraftServer minecraft)
    {
        return halls(minecraft).getEntitiesOfClass(ThrownBlightSpear.class, new AABB(held(minecraft).blockPosition()).inflate(60));
    }

    private static void pike(ClientGameTestContext context, TestServerContext server)
    {
        arm(context, server, Weapon.PIKE, false, 9);
        attack(server, ForgePhase.THROW);
        context.waitTicks(THROW_WINDUP - 3);
        side(context, server, "pike-drawn");
        waitFor(context, server, 20, "He should throw his pike", minecraft -> !spears(minecraft).isEmpty());
        expect(ask(server, ForgeMaster::isOut), "His hands should be empty of it");
        waitFor(context, server, 60, "It should open its hole", minecraft -> spears(minecraft).stream().anyMatch(ThrownBlightSpear::isHoleOpen));
        waitForPhase(context, server, 40, ForgePhase.STOMP);
        context.waitTicks(STOMP_FIRST + 12);
        shoot(context, server, "pike-stomp", beside(server, 13, 9, 8), beside(server, 3, 0, 1));
        waitFor(context, server, STOMP_MOST + 40, "His pike should come back to him", minecraft -> !held(minecraft).isOut());

        arm(context, server, Weapon.PIKE, true, 9);
        attack(server, ForgePhase.THROW);
        var stood = beside(server, 0, 0, 0);
        waitForPhase(context, server, THROW_WAIT + 40, ForgePhase.PLUNGE);
        context.waitTicks(SINK_TICKS + 4);
        var now = beside(server, 0, 0, 0);
        expect(now.distanceTo(stood) > 4, "He should come out where his pike opened a hole, he moved " + now.distanceTo(stood));
        shoot(context, server, "pike-plunge", beside(server, 10, 8, 6), beside(server, 0, 0, 2));
        waitFor(context, server, 60, "He should have his pike again", minecraft -> !held(minecraft).isOut() && held(minecraft).phase() != ForgePhase.PLUNGE);
    }

    private static List<ForgeBolt> tying(net.minecraft.server.MinecraftServer minecraft)
    {
        return halls(minecraft).getEntitiesOfClass(ForgeBolt.class, new AABB(held(minecraft).blockPosition()).inflate(60), bolt -> bolt.held() != null);
    }

    private static void repeater(ClientGameTestContext context, TestServerContext server)
    {
        arm(context, server, Weapon.REPEATER, false, 10);
        attack(server, ForgePhase.VOLLEY);
        context.waitTicks(VOLLEY_WINDUP + 3);
        side(context, server, "repeater");
        waitFor(context, server, 40, "A bolt should tie down whoever it strikes", minecraft -> !tying(minecraft).isEmpty());
        var bolt = server.computeOnServer(minecraft -> tying(minecraft).getFirst().position());
        go(context, server, bolt.add(3, 0, 0), bolt.add(0, 1, 0));
        context.waitTicks(3);
        shoot(context, server, "repeater-tied", bolt.add(1.5, 3, 6), bolt.add(1, 0.8, 0));
        go(context, server, bolt.add(TIE + 3, 0, 0), bolt.add(0, 1, 0));
        context.waitTicks(20);
        double far = server.computeOnServer(minecraft -> player(minecraft).position().distanceTo(bolt));
        expect(far < TIE + 1.5 || server.computeOnServer(minecraft -> tying(minecraft).isEmpty()), "It should hold them within its thread, they are " + far + " off");
        int tied = server.computeOnServer(minecraft -> tying(minecraft).size());
        if (tied > 0)
        {
            server.runOnServer(minecraft -> tying(minecraft).forEach(one -> one.hurtServer(halls(minecraft), halls(minecraft).damageSources().playerAttack(player(minecraft)), 1)));
            context.waitTicks(2);
            expect(server.computeOnServer(minecraft -> tying(minecraft).isEmpty()), "One blow should cut each");
        }

        arm(context, server, Weapon.REPEATER, true, 10);
        attack(server, ForgePhase.VOLLEY);
        waitForPhase(context, server, VOLLEY_WINDUP + VOLLEY_EVERY * 8 + VOLLEY_REST + 20, ForgePhase.CINCH);
        server.runOnServer(GameTestKit::heal);
        float whole = health(server);
        context.waitTicks(CINCH_AT + REEL_TICKS - 8);
        side(context, server, "repeater-cinch");
        context.waitTicks(12);
        expect(whole - health(server) > CINCH_DAMAGE * 0.4, "Reeled in, his bolts should burst, it cost " + (whole - health(server)));
    }

    private static void last(ClientGameTestContext context, TestServerContext server)
    {
        tell(server, ForgeMaster::lastNow);
        expect(ask(server, ForgeMaster::isLast) && ask(server, ForgeMaster::weapon) == null, "With all broken he should have only his hammer");
        arm(context, server, null, false, 9);
        shoot(context, server, "last", beside(server, 9, 4, 4), beside(server, 0, 0, 3));
        float whole = health(server);
        attack(server, ForgePhase.SMITE);
        context.waitTicks(LEAP_WINDUP + LEAP_TICKS / 2 + 2);
        side(context, server, "smite-leap");
        context.waitTicks(LEAP_TICKS / 2);
        side(context, server, "smite");
        expect(whole - health(server) > SMITE_DAMAGE * 0.4, "His leap should tell where they stood, it cost " + (whole - health(server)));

        arm(context, server, null, false, 13);
        whole = health(server);
        attack(server, ForgePhase.GRASP);
        context.waitTicks(GRASP_WINDUP + GRASP_TICKS - 1);
        shoot(context, server, "grasp", beside(server, 9, 11, 6), beside(server, 7, 0, 1.5));
        context.waitTicks(4);
        expect(whole - health(server) > GRASP_DAMAGE * 0.4, "His unfinished arm should reach them, it cost " + (whole - health(server)));
        waitForPhase(context, server, 30, ForgePhase.FLURRY);
        context.waitTicks(FLURRY_EACH + FLURRY_BLOW);
        side(context, server, "flurry");
        attack(server, ForgePhase.FALTER);
        context.waitTicks(14);
        side(context, server, "falter");
    }

    private static void aloft(ClientGameTestContext context, TestServerContext server)
    {
        arm(context, server, null, false, 12);
        server.runCommand("effect give @a minecraft:levitation 3 6 true");
        context.waitTicks(50);
        server.runCommand("effect give @a minecraft:slow_falling 20 0 true");
        waitFor(context, server, ALOFT_TICKS + 60, "Whoever keeps to the air should be tied down", minecraft -> !tying(minecraft).isEmpty());
        server.runCommand("effect clear @a");
        context.waitTicks(20);
    }

    private static void fallen(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("clear @a");
        arm(context, server, null, false, 6);
        strike(server, 100000);
        context.waitTicks(DEATH_TICKS / 3);
        expect(server.computeOnServer(minecraft -> halls(minecraft).getEntities(PalatineBosses.REMNANT, entity -> !entity.isRisen()).size()) == 1,
                "What is left should stand from the fall on, unseen, so that leaving the world loses nothing");
        side(context, server, "falling");
        waitFor(context, server, DEATH_TICKS + 20, "He should leave his hammer where he fell", minecraft -> !halls(minecraft).getEntities(PalatineBosses.REMNANT, BossRemnant::isRisen).isEmpty());
        waitFor(context, server, 60, "His fall should give each a warp shard", minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD) == 1);
        context.waitTicks(20);
        expect(!lit(server), "His hearth should go cold");
        expect(server.computeOnServer(minecraft -> Forges.held(halls(minecraft)) == null), "He shouldn't be back so soon");
        var hammer = server.computeOnServer(minecraft -> halls(minecraft).getEntities(PalatineBosses.REMNANT, entity -> true).getFirst().position());
        shoot(context, server, "hammer", hammer.add(3, 2.6, 4), hammer.add(0, 1.4, 0));
        go(context, server, hammer.add(2.2, 0, 0), hammer.add(0, 1.6, 0));
        context.waitTicks(3);
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof WarpBlightScreen, 60);
        int offered = context.computeOnClient(minecraft -> ((WarpBlightScreen) minecraft.gui.screen()).weapons().size());
        expect(offered == 4, "His hammer should hold out all four, held out " + offered);
        context.setScreen(() -> null);

        // Out again by the door
        go(context, server, new Vec3(ForgeHall.middleX() + 0.5, ForgeHall.FLOOR, ForgeHall.middleZ() + ForgeHall.HALF + 2.5), new Vec3(ForgeHall.middleX() + 0.5, ForgeHall.FLOOR + 1.6, ForgeHall.middleZ() + 40));
        waitFor(context, server, 100, "The forge's door should lead out", minecraft -> !ForgeHall.holds(player(minecraft).getX(), player(minecraft).getY(), player(minecraft).getZ()));
    }
}
