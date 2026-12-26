package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.WarpBlightScreen;
import net.voxelindustry.voidheart.common.content.palatine.boss.BossRemnant;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.ArmRamp;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.CourtRule;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.Courts;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.HighSeneschal;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.HighSeneschal.Phase;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.LightWave;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms.Act;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.Statue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms.*;
import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.halls;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.setView;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.waitForLand;

/**
 * The High Seneschal in a real client, in the palatine halls: called by a warp shard laid on a statue, whose arms it takes up; its hands coming down where they
 * were marked and sparing whoever stepped away; its light knelt to, its arm laid down as a stair and climbed, a blow on its open chest telling and its light
 * throwing down whoever doesn't bow; a hand coming for whoever strikes while it holds one up; its statue breaking and given back whole, the next one waking;
 * come down on its feet, its staff and its bow; and its fall, whose staff holds out a weapon of which one is taken.
 */
public class HighSeneschalClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int SWEEP_STEPS = 4;
    private static final int VIEW_CHUNKS = 12;
    /** How far out from the wall one stands in court, clear of the lane its arm lies in. */
    private static final double OUT = 40;
    private static final int CLIMB_FROM = 12;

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
                var statue = find(context, world, server);
                called(context, server, statue);
                hands(context, server, statue);
                received(context, server, statue);
                refused(context, server, statue);
                broken(context, world, server, statue);
                standing(context, world, server);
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

    // What the court is asked

    private static HighSeneschal held(net.minecraft.server.MinecraftServer minecraft)
    {
        var seneschal = Courts.held(halls(minecraft));
        if (seneschal == null)
            throw new AssertionError("It should hold court");
        return seneschal;
    }

    private static <T> T ask(TestServerContext server, Function<HighSeneschal, T> what)
    {
        return server.computeOnServer(minecraft -> what.apply(held(minecraft)));
    }

    private static void tell(TestServerContext server, Consumer<HighSeneschal> what)
    {
        server.runOnServer(minecraft -> what.accept(held(minecraft)));
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, int ticks, Phase phase)
    {
        waitFor(context, server, ticks, () -> "It should come to " + phase + ", it is at " + ask(server, HighSeneschal::phase), minecraft -> held(minecraft).phase() == phase);
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    private static int count(TestServerContext server, net.minecraft.world.item.Item item)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(item));
    }

    private static Vec3 in(Statue statue, double u, double c, double y)
    {
        double[] at = statue.at(u, c, y);
        return new Vec3(at[0], at[1], at[2]);
    }

    private static void go(ClientGameTestContext context, TestServerContext server, Vec3 feet, Vec3 at)
    {
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(feet.x, feet.y, feet.z, at.x, at.y, at.z));
        context.waitTicks(3);
    }

    private static void heal(TestServerContext server)
    {
        server.runOnServer(GameTestKit::heal);
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("high-seneschal-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    /** Holds the world still, looks at it from somewhere else and comes back. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        server.runCommand("tick freeze");
        shootFrozen(context, server, name, from, at);
        server.runCommand("tick unfreeze");
    }

    /** Looks at the world, held still already, from somewhere else and comes back. */
    private static void shootFrozen(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(from.x, from.y - 1.6, from.z, at.x, at.y, at.z));
        context.waitTicks(4);
        shoot(context, name);
        server.runCommand("gamemode " + mode + " @a");
        server.runCommand("execute in voidheart:palatine run tp @a " + stood.x + " " + stood.y + " " + stood.z);
    }

    private static boolean wearsItsArms(TestServerContext server, Statue statue)
    {
        return server.computeOnServer(minecraft ->
        {
            boolean[] all = { true };
            statue.arms((x, y, z, material) -> all[0] &= halls(minecraft).getBlockState(new BlockPos(x, y, z)).is(PalatineBlocks.state(material, x, y, z).getBlock()));
            return all[0];
        });
    }

    private static int laid(TestServerContext server, Statue statue, int side)
    {
        return server.computeOnServer(minecraft ->
        {
            int[] count = { 0 };
            ArmRamp.cells(side, (u, c, y, piece) ->
            {
                int[] at = statue.block(u, c, y);
                var state = halls(minecraft).getBlockState(new BlockPos(at[0], at[1], at[2]));
                count[0] += state.is(SeneschalContent.ARM) || state.is(SeneschalContent.ARM_STAIRS) ? 1 : 0;
            });
            return count[0];
        });
    }

    // The scenes

    private static Statue find(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine seneschal");
        context.waitTicks(20);
        var statue = server.computeOnServer(minecraft ->
        {
            var at = player(minecraft).position();
            var near = Courts.nearest(halls(minecraft), at);
            if (near != null)
                return near;
            return Courts.near(halls(minecraft), player(minecraft).blockPosition(), 900).stream().sorted(Comparator.comparingDouble(one -> one.distance(at.x, at.z)))
                    .filter(one -> one.equals(Courts.nearest(halls(minecraft), in(one, 0, OUT, 0)))).findFirst().orElseThrow(() -> new AssertionError("No statue has room to call it at"));
        });
        System.out.println("High Seneschal called at " + statue);
        go(context, server, in(statue, 0, OUT, 0), in(statue, 0, 14, 60));
        waitForLand(context, world, server);
        return statue;
    }

    /** Lays what the player holds on a statue's plinth, from the floor before it. */
    private static void layShard(ClientGameTestContext context, TestServerContext server, Statue statue)
    {
        var foot = server.computeOnServer(minecraft ->
        {
            // The face of its plinth one can reach from the floor
            var level = halls(minecraft);
            for (int c = 24; c > 0; c--)
            {
                int[] at = statue.block(0, c, 1);
                if (!level.getBlockState(new BlockPos(at[0], at[1], at[2])).isAir())
                    return c;
            }
            throw new AssertionError("Its plinth should be there");
        });
        go(context, server, in(statue, 0.5, foot + 3, 0), in(statue, 0.5, foot + 1, 1.5));
        rightClick(context);
    }

    /** Small steps past something of it, the world held still, so that anything flickering as the view moves shows. */
    private static void sweep(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 step, Vec3 at)
    {
        server.runCommand("tick freeze");
        for (int n = 0; n < SWEEP_STEPS; n++)
            shootFrozen(context, server, name + "-sweep-" + n, from.add(step.scale(n)), at);
        server.runCommand("tick unfreeze");
    }

    private static void called(ClientGameTestContext context, TestServerContext server, Statue statue)
    {
        shootFrom(context, server, "statue", in(statue, 30, 58, 34), in(statue, 0, 10, 52));
        server.runCommand("clear @a");
        server.runCommand("gamemode survival @a");
        server.runCommand("give @a voidheart:warp_shard 2");
        layShard(context, server, statue);
        waitFor(context, server, 20, "A warp shard laid on a statue should call it", minecraft -> Courts.held(halls(minecraft)) != null);
        expect(count(server, VoidHeartItems.WARP_SHARD) == 1, "It should take one shard, left " + count(server, VoidHeartItems.WARP_SHARD));
        expect(ask(server, HighSeneschal::statue).equals(statue), "It should wake in the statue the shard was laid on");
        go(context, server, in(statue, 0, OUT, 0), in(statue, 0, 14, 60));
        context.waitTicks(34);
        shootFrom(context, server, "waking", in(statue, 20, 50, 48), in(statue, 0, 12, 60));
        waitForPhase(context, server, ARRIVE_TICKS, Phase.HOLD);
        expect(!wearsItsArms(server, statue), "It should have taken the statue's arms up");
        context.waitTicks(4);
        shootFrom(context, server, "worn", in(statue, 30, 58, 34), in(statue, 0, 12, 52));
        shootFrom(context, server, "worn-face", in(statue, 9, 36, 78), in(statue, 0, 12, 78));
        go(context, server, in(statue, 0, OUT, 0), in(statue, 0, 14, 60));
        shoot(context, "worn-from-floor");
        // A second shard calls nothing while it holds court
        layShard(context, server, statue);
        context.waitTicks(3);
        expect(count(server, VoidHeartItems.WARP_SHARD) == 1, "A call while it holds court should cost nothing");
        server.runCommand("clear @a");
    }

    private static void begin(TestServerContext server, Act act)
    {
        heal(server);
        server.runOnServer(minecraft -> held(minecraft).begin(act, player(minecraft)));
    }

    private static void hands(ClientGameTestContext context, TestServerContext server, Statue statue)
    {
        var stand = in(statue, 6, OUT, 0);
        var look = in(statue, 0, 14, 60);
        go(context, server, stand, look);
        begin(server, Act.SLAM);
        float whole = health(server);
        context.waitTicks(SLAM_RISE - 2);
        var aside = in(statue, 0.6, 0, 0).subtract(in(statue, 0, 0, 0));
        sweep(context, server, "arm", in(statue, 26, 38, 30), aside, in(statue, 6, 26, 26));
        sweep(context, server, "face", in(statue, 9, 36, 78), aside, in(statue, 0, 12, 78));
        shootFrom(context, server, "slam-raised", in(statue, 44, 40, 26), in(statue, 6, 26, 26));
        context.waitTicks(SLAM_FALL + 5);
        float slammed = whole - health(server);
        shootFrom(context, server, "slam-down", in(statue, 44, 40, 26), in(statue, 6, 26, 20));
        shootFrom(context, server, "slam-hand", in(statue, 18, OUT + 14, 8), in(statue, 6, OUT, 1));
        expect(slammed > SLAM_DAMAGE * 0.4, "A hand should tell on whoever stays under it, it cost " + slammed);

        waitForPhase(context, server, 100, Phase.HOLD);
        go(context, server, stand, look);
        begin(server, Act.SLAM);
        whole = health(server);
        context.waitTicks(SLAM_RISE - 6);
        go(context, server, in(statue, 6 + SLAM_RADIUS + 3, OUT, 0), look);
        context.waitTicks(SLAM_FALL + 8);
        expect(whole == health(server), "A hand should miss whoever stepped off its mark, it cost " + (whole - health(server)));

        waitForPhase(context, server, 100, Phase.HOLD);
        go(context, server, stand, look);
        begin(server, Act.SWEEP);
        whole = health(server);
        context.waitTicks(SWEEP_SET - 2);
        shootFrom(context, server, "sweep-set", in(statue, 60, 34, 34), in(statue, 0, 26, 14));
        context.waitTicks(SWEEP_DRAW / 2 + 1);
        shootFrom(context, server, "sweep-half", in(statue, 60, 34, 34), in(statue, 0, 26, 14));
        context.waitTicks(SWEEP_DRAW / 2 + 2);
        expect(whole - health(server) > SWEEP_DAMAGE * 0.4, "A hand drawn along the floor should tell, it cost " + (whole - health(server)));

        waitForPhase(context, server, 100, Phase.HOLD);
        go(context, server, stand, look);
        begin(server, Act.CLAP);
        whole = health(server);
        context.waitTicks(CLAP_SET - 1);
        shootFrom(context, server, "clap-set", in(statue, 34, 56, 30), in(statue, 6, 26, 20));
        context.waitTicks(CLAP_SHUT + 3);
        shootFrom(context, server, "clap-shut", in(statue, 34, 56, 30), in(statue, 6, 26, 20));
        float clapped = whole - health(server);
        expect(clapped > CLAP_DAMAGE * 0.4, "Hands shut on somebody should tell, they cost " + clapped);
        System.out.println("High Seneschal's slam cost " + slammed + ", its clap " + clapped);
        waitForPhase(context, server, 100, Phase.HOLD);
    }

    private static void sneak(ClientGameTestContext context, boolean down)
    {
        if (down)
            context.getInput().holdKey(options -> options.keyShift);
        else
            context.getInput().releaseKey(options -> options.keyShift);
    }

    private static void received(ClientGameTestContext context, TestServerContext server, Statue statue)
    {
        go(context, server, in(statue, 8, OUT, 0), in(statue, 0, 14, 60));
        heal(server);
        float whole = health(server);
        tell(server, seneschal -> seneschal.call(CourtRule.KNEEL));
        context.waitTicks(10);
        hideGui(context, false);
        shoot(context, "rule-called");
        hideGui(context, true);
        waitForPhase(context, server, CALL_TICKS + 5, Phase.RULE);
        double far = server.computeOnServer(minecraft -> statue.distance(player(minecraft).getX(), player(minecraft).getZ()));
        int out = LightWave.COURT.passes(far, false), back = LightWave.COURT.passes(far, true);
        float began = ask(server, seneschal -> seneschal.phaseTime(0));
        System.out.println("The light passes at " + out + " and " + back + ", " + far + " out");
        context.waitTicks(Math.max(1, out - 4 - (int) began));
        sneak(context, true);
        context.waitTicks(10);
        shootFrom(context, server, "light-out", in(statue, 62, 34, 26), in(statue, 0, 28, 4));
        context.waitTicks(10);
        sneak(context, false);
        while (ask(server, seneschal -> seneschal.phaseTime(0)) < back - 6)
            context.waitTick();
        shootFrom(context, server, "light-back", in(statue, 62, 34, 26), in(statue, 0, 28, 4));
        waitForPhase(context, server, 80, Phase.OFFER);
        expect(whole == health(server), "Whoever knelt to the light and stood as it came back should be let be, it cost " + (whole - health(server)));
        context.waitTicks(LAY_TICKS / 2);
        int side = ask(server, HighSeneschal::laidSide);
        shootFrom(context, server, "laying", in(statue, side * 70, 44, 46), in(statue, side * 14, 18, 36));
        waitForPhase(context, server, LAY_TICKS + 10, Phase.RECEIVE);
        int[] all = { 0 };
        ArmRamp.cells(side, (u, c, y, piece) -> all[0]++);
        expect(laid(server, statue, side) == all[0], "Its arm should lie whole, " + laid(server, statue, side) + " of " + all[0] + " blocks");

        // Up its last treads and onto the shelf, on foot
        double lane = ArmRamp.LANE + ArmRamp.WIDE / 2.0;
        int tread = ArmRamp.along(CLIMB_FROM, side);
        go(context, server, in(statue, tread + 0.5, lane, ArmRamp.SHELF - CLIMB_FROM + 1), in(statue, 0, lane, ArmRamp.SHELF + 2.6));
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(78);
        context.getInput().releaseKey(options -> options.keyUp);
        double top = server.computeOnServer(minecraft -> player(minecraft).getY() - statue.floor());
        expect(Math.abs(top - ArmRamp.SHELF - 1) < 0.1, "Its arm should be walked up onto the shelf, reached " + top);
        shootFrom(context, server, "received", in(statue, side * 70, 44, 46), in(statue, side * 14, 18, 36));
        shootFrom(context, server, "received-far", in(statue, side * 76, 40, 12), in(statue, side * 20, 20, 34));
        go(context, server, in(statue, 0.5, 17.4, ArmRamp.SHELF + 1), in(statue, 0, Statue.CHEST_OUT, Statue.SOCKET_UP));
        shoot(context, "chest");

        // Its light bowed to, once
        whole = health(server);
        while (ask(server, seneschal -> seneschal.bow(seneschal.phaseTime(0))) < 0)
        {
            sneak(context, true);
            context.waitTick();
        }
        context.waitTicks(16);
        sneak(context, false);
        expect(whole == health(server), "Whoever bows as its light runs down its arm should be let stand there, it cost " + (whole - health(server)));
        // A blow by hand on what is open
        float before = ask(server, LivingEntity::getHealth);
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(player(minecraft).getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD)));
        go(context, server, in(statue, 0.5, 17.4, ArmRamp.SHELF + 1), in(statue, 0, Statue.CHEST_OUT, Statue.SOCKET_UP));
        context.waitTicks(15);
        context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_LEFT, 2);
        context.waitTicks(3);
        float told = before - ask(server, LivingEntity::getHealth);
        expect(told > 8, "A blow on its open chest should tell well, told " + told);
        // Its next light, stood up to
        whole = health(server);
        waitFor(context, server, BOW_EVERY + 30, "Its light should throw off whoever doesn't bow", minecraft -> player(minecraft).getY() < statue.floor() + ArmRamp.SHELF - 3);
        System.out.println("A netherite blow told " + told + ", not bowing cost " + (whole - health(server)));
        expect(server.computeOnServer(minecraft -> player(minecraft).hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)), "Whoever is thrown off should be set down");
        context.waitTicks(6);
        shoot(context, "thrown-off");
        go(context, server, in(statue, 8, OUT, 0), in(statue, 0, 14, 60));
        server.runCommand("effect clear @a");
        waitForPhase(context, server, RECEIVE_TICKS, Phase.WITHDRAW);
        expect(laid(server, statue, side) == 0, "Withdrawn, none of its arm should be left lying, " + laid(server, statue, side) + " blocks are");
        waitForPhase(context, server, LAY_TICKS + 20, Phase.HOLD);
    }

    private static void refused(ClientGameTestContext context, TestServerContext server, Statue statue)
    {
        go(context, server, in(statue, 8, OUT, 0), in(statue, 0, 14, 60));
        heal(server);
        float whole = health(server);
        tell(server, seneschal -> seneschal.call(CourtRule.KNOCK));
        waitForPhase(context, server, CALL_TICKS + 5, Phase.RULE);
        context.waitTicks(CourtRule.RAISED + 2);
        shootFrom(context, server, "hand-raised", in(statue, 30, 58, 34), in(statue, 0, 12, 56));
        context.waitTicks(2);
        context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_LEFT, 2);
        System.out.println("Struck at " + ask(server, seneschal -> seneschal.phase() + " " + seneschal.phaseTime(0)) + ", swinging " + server.computeOnServer(minecraft -> player(minecraft).isSwinging()));
        waitFor(context, server, SLAM_RISE + SLAM_FALL + 30, "A hand should come for whoever strikes while its other is raised", minecraft -> player(minecraft).getHealth() < whole - REFUSED_DAMAGE * 0.4);
        waitFor(context, server, 260, () -> "Nobody kept its rule, so it should receive nobody, it is at " + ask(server, HighSeneschal::phase), minecraft -> held(minecraft).phase() == Phase.HOLD);
        heal(server);
    }

    private static void broken(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, Statue statue)
    {
        strike(context, server);
        float left = ask(server, seneschal -> seneschal.getHealth() / seneschal.getMaxHealth());
        expect(Math.abs(left - BREAKS[0]) < 0.01, "However hard it is struck only one statue should break, left " + left);
        context.waitTicks(SPENT_TICKS - 12);
        shootFrom(context, server, "spent", in(statue, 30, 58, 34), in(statue, 0, 14, 48));
        waitForPhase(context, server, 200, Phase.PASS);
        expect(wearsItsArms(server, statue), "The statue it leaves should have its own arms back");
        expect(laid(server, statue, 1) + laid(server, statue, -1) == 0, "Nothing of its arm should be left at the statue it leaves");
        var next = ask(server, HighSeneschal::statue);
        expect(!next.equals(statue), "It should go on to another statue");
        System.out.println("High Seneschal goes on to " + next);
        go(context, server, in(next, 0, OUT, 0), in(next, 0, 14, 60));
        waitForLand(context, world, server);
        waitForPhase(context, server, PASS_TICKS + ARRIVE_TICKS + 40, Phase.HOLD);
        shootFrom(context, server, "next", in(next, 30, 58, 34), in(next, 0, 12, 52));
        expect(!wearsItsArms(server, next), "It should have taken the next statue's arms up");
    }

    private static Vec3 beside(TestServerContext server, double ahead, double aside, double up)
    {
        return ask(server, seneschal ->
        {
            var way = Vec3.directionFromRotation(0, seneschal.getYRot());
            return seneschal.position().add(way.x * ahead - way.z * aside, up, way.z * ahead + way.x * aside);
        });
    }

    /** Breaks the statue it wears. */
    private static void strike(ClientGameTestContext context, TestServerContext server)
    {
        tell(server, HighSeneschal::receiveNow);
        waitForPhase(context, server, LAY_TICKS + 60, Phase.RECEIVE);
        server.runOnServer(minecraft -> held(minecraft).hurtServer(halls(minecraft), halls(minecraft).damageSources().playerAttack(player(minecraft)), 1000));
        expect(ask(server, HighSeneschal::phase) == Phase.SPENT, "Struck enough its statue should break");
    }

    private static void standing(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        strike(context, server);
        waitForPhase(context, server, 200, Phase.PASS);
        var last = ask(server, HighSeneschal::statue);
        go(context, server, in(last, 0, OUT, 0), in(last, 0, 14, 60));
        waitForLand(context, world, server);
        waitForPhase(context, server, PASS_TICKS + ARRIVE_TICKS + 40, Phase.HOLD);
        strike(context, server);
        waitForPhase(context, server, SPENT_TICKS + 40, Phase.GATHER);
        context.waitTicks(GATHER_TICKS / 2);
        double foot = in(last, 0, OUT, 0).y, stands = ask(server, seneschal -> seneschal.getY());
        expect(Math.abs(stands - foot) < 2, "Out of its last statue it should stand at its foot at " + foot + ", it is at " + stands);
        shootFrom(context, server, "gathering", beside(server, 14, 6, 6), beside(server, 0, 0, 5));
        waitForPhase(context, server, GATHER_TICKS, Phase.STRIDE);
        heal(server);
        shootFrom(context, server, "standing", beside(server, 13, 5, 5), beside(server, 0, 0, 4.8));
        shootFrom(context, server, "standing-close", beside(server, 5, 2, 9), beside(server, 0, 0, 8));
        shootFrom(context, server, "standing-back", beside(server, -12, 6, 6), beside(server, 0, 0, 4.8));

        go(context, server, beside(server, 4, 0, 0), beside(server, 0, 0, 5));
        float whole = health(server);
        tell(server, seneschal -> seneschal.attack(Phase.REAP));
        context.waitTicks(REAP_WINDUP - 2);
        shootFrom(context, server, "reap-drawn", beside(server, 14, 0, 7), beside(server, 0, 0, 4));
        context.waitTicks(REAP_TICKS + 3);
        expect(whole - health(server) > REAP_DAMAGE * 0.4, "Its staff should tell on whoever stands before it, it cost " + (whole - health(server)));
        waitForPhase(context, server, 60, Phase.STRIDE);

        heal(server);
        go(context, server, beside(server, 14, 0, 0), beside(server, 0, 0, 5));
        whole = health(server);
        tell(server, seneschal -> seneschal.attack(Phase.LINE));
        context.waitTicks(LINE_WINDUP - 3);
        shootFrom(context, server, "line-raised", beside(server, 8, 14, 6), beside(server, 4, 0, 4));
        context.waitTicks(LINE_TICKS / 2 + 3);
        shootFrom(context, server, "line-runs", beside(server, 8, 16, 6), beside(server, 10, 0, 2));
        context.waitTicks(LINE_TICKS / 2);
        expect(whole - health(server) > LINE_DAMAGE * 0.4, "Its line should tell on whoever stands in it, it cost " + (whole - health(server)));
        waitForPhase(context, server, 60, Phase.STRIDE);

        heal(server);
        go(context, server, beside(server, 12, 0, 0), beside(server, 0, 0, 5));
        whole = health(server);
        tell(server, seneschal -> seneschal.attack(Phase.BOW));
        context.waitTicks(LINE_WINDUP - 2);
        var from = beside(server, 12, 0, 0);
        double far = server.computeOnServer(minecraft -> Math.hypot(player(minecraft).getX() - held(minecraft).getX(), player(minecraft).getZ() - held(minecraft).getZ()));
        int out = LightWave.STANDING.passes(far, false) + LINE_WINDUP, back = LightWave.STANDING.passes(far, true) + LINE_WINDUP;
        boolean down = false;
        while (ask(server, HighSeneschal::phase) == Phase.BOW)
        {
            float at = ask(server, seneschal -> seneschal.phaseTime(0));
            boolean kneel = at > out - 5 && at < (out + back) / 2F;
            if (kneel != down)
                sneak(context, kneel);
            if (down && !kneel)
                shootFrom(context, server, "bow", from.add(0, 5, 0), beside(server, 0, 0, 3));
            down = kneel;
            context.waitTick();
        }
        sneak(context, false);
        expect(ask(server, HighSeneschal::phase) == Phase.FALTER, "Bowed to, it should falter, it is at " + ask(server, HighSeneschal::phase));
        expect(whole == health(server), "Whoever bows to it should be let be, it cost " + (whole - health(server)));
        context.waitTicks(20);
        shootFrom(context, server, "falter", beside(server, 12, 5, 5), beside(server, 0, 0, 4));
    }

    private static void fallen(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("clear @a");
        var player = server.computeOnServer(minecraft -> player(minecraft).getUUID());
        server.runOnServer(minecraft -> held(minecraft).hurtServer(halls(minecraft), halls(minecraft).damageSources().playerAttack(player(minecraft)), 100000));
        context.waitTicks(DEATH_TICKS / 2);
        expect(server.computeOnServer(minecraft -> halls(minecraft).getEntities(PalatineBosses.REMNANT, entity -> !entity.isRisen()).size()) == 1,
                "What is left should stand from the fall on, unseen, so that leaving the world loses nothing");
        shootFrom(context, server, "falling", beside(server, 12, 5, 5), beside(server, 0, 0, 4));
        waitFor(context, server, DEATH_TICKS + 20, "It should leave its staff where it fell", minecraft -> !halls(minecraft).getEntities(PalatineBosses.REMNANT, BossRemnant::isRisen).isEmpty());
        waitFor(context, server, 60, "Its fall should give each a warp shard", minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD) == 1);
        var staff = server.computeOnServer(minecraft -> halls(minecraft).getEntities(PalatineBosses.REMNANT, entity -> true).getFirst().position());
        shootFrom(context, server, "staff", staff.add(4, 3, 4), staff.add(0, 2.2, 0));
        go(context, server, staff.add(2.2, 0, 0), staff.add(0, 1.6, 0));
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof WarpBlightScreen, 60);
        context.waitTicks(10);
        shoot(context, "offer");
        int offered = context.computeOnClient(minecraft -> ((WarpBlightScreen) minecraft.gui.screen()).weapons().size());
        expect(offered == 4, "It should hold out all four, held out " + offered);
        click(context, context.computeOnClient(minecraft -> ((WarpBlightScreen) minecraft.gui.screen()).plateCenter(1)));
        shoot(context, "offer-picked");
        click(context, context.computeOnClient(minecraft -> ((WarpBlightScreen) minecraft.gui.screen()).keepCenter()));
        context.waitTicks(5);
        var blights = List.of(VoidHeartItems.WARP_BLIGHT_RAPIER, VoidHeartItems.WARP_BLIGHT_SCYTHE, VoidHeartItems.WARP_BLIGHT_SPEAR, VoidHeartItems.WARP_BLIGHT_CROSSBOW);
        var got = new ArrayList<Integer>();
        blights.forEach(blight -> got.add(count(server, blight)));
        expect(got.equals(List.of(0, 1, 0, 0)), "It should give the one picked, gave " + got);
        rightClick(context);
        context.waitTicks(5);
        expectClient(context, "Taken from, it should hold out nothing more", minecraft -> minecraft.gui.screen() == null);
        waitFor(context, server, 140, "Owing nobody, its staff should go", minecraft -> halls(minecraft).getEntities(PalatineBosses.REMNANT, entity -> true).isEmpty());
        expect(server.computeOnServer(minecraft -> net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState.get(minecraft)
                .saw(player, net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss.SENESCHAL)), "Its fall should be remembered");
        // Nobody answers so soon after, nor takes what is laid for them
        server.runCommand("clear @a");
        server.runCommand("give @a voidheart:warp_shard 1");
        var statue = server.computeOnServer(minecraft -> Courts.nearest(halls(minecraft), player(minecraft).position()));
        expect(statue != null, "There should be a statue near where it fell");
        layShard(context, server, statue);
        context.waitTicks(5);
        expect(count(server, VoidHeartItems.WARP_SHARD) == 1, "A call so soon after its fall should cost nothing");
        expect(server.computeOnServer(minecraft -> Courts.held(halls(minecraft)) == null), "It should hold no court once it fell");
    }
}
