package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant.Phase;
import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantForms.Form;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatinePosts;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.CellPlan;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.Sleeper;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.GisantBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Gisants in a real client. On open ground: two standing closed, letting whoever walks be, opening once one is struck, coming to stand across from one
 * another and working one form at once, their sweeps jumped and their cleaves stepped out of, brought to their knees together, one alone sweeping there and
 * back, salt keeping them out of the ground, a warp shard taken and given back. In the palatine halls: two standing among a court's sleepers as those
 * sleepers' own blocks, turning their heads after a warp shard, woken by a blow on another sleeper, coming out of others, back in their places as blocks once
 * their foe is gone, an alcove left empty where one was slain; and two beside a sealed door woken by its wicket opening.
 */
public class GisantClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final double APART = 6;
    private static final int VIEW_CHUNKS = 8, LAND_CHUNKS = 5, LAND_TIMEOUT_TICKS = 12_000;
    /** How far out cells are looked through for a pair of a kind. */
    private static final int SEARCH = 7;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamemode creative @a");
            server.runCommand("attribute @p minecraft:max_health base set 400");
            tpFlying(server, 0, FLAT_FEET + 6, 40);
            context.waitTicks(20);
            var saved = saveClient(context);
            int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                looks(context, server);
                wakes(context, server);
                works(context, server);
                dodged(context, server);
                kneels(context, server);
                alone(context, server);
                recessed(context, server);
                salt(context, server);
                shards(context, server);
                setView(context, VIEW_CHUNKS);
                server.runCommand("execute as @a run voidheart palatine enter");
                context.waitTicks(20);
                court(context, world, server);
                door(context, world, server);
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

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("gisant-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    private static void setView(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    // On open ground

    private static List<Gisant> both(MinecraftServer minecraft)
    {
        return new ArrayList<>(minecraft.overworld().getEntities(KeeperContent.GISANT, Gisant::isAlive).stream().sorted(Comparator.comparingInt(Gisant::getId)).toList());
    }

    private static <T> List<T> ask(TestServerContext server, Function<Gisant, T> question)
    {
        return server.computeOnServer(minecraft -> both(minecraft).stream().map(question).toList());
    }

    private static Vec3 at(double x, double up, double z)
    {
        return new Vec3(x + 0.5, FLAT_FEET + up, z + 0.5);
    }

    /** So many standing closed side by side facing south, the player before them in creative. */
    private static void stand(ClientGameTestContext context, TestServerContext server, int many)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("clear @a");
        // Gone at once, none left dying where the next ones stand
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(KeeperContent.GISANT, gisant -> true).forEach(Gisant::discard));
        clearScene(server);
        server.runCommand("fill -12 " + FLAT_FEET + " -12 12 " + FLAT_FEET + " 12 air");
        tp(server, 0.5, FLAT_FEET, 9.5);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            for (int n = 0; n < many; n++)
            {
                var gisant = spawn(minecraft, KeeperContent.GISANT, at(many == 1 ? 0 : n == 0 ? -APART : APART, 0, 0).x, FLAT_FEET, 0.5);
                gisant.snapTo(gisant.getX(), FLAT_FEET, 0.5, 0, 0);
                gisant.pairWith(77);
            }
        });
        context.waitTicks(5);
        expect(ask(server, Gisant::phase).stream().allMatch(phase -> phase == Phase.STILL), "They should stand still, they are at " + ask(server, Gisant::phase));
    }

    private static void survive(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runCommand("gamemode survival @a");
        tp(server, x, FLAT_FEET, z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(3);
    }

    /** Opens both at the player and has them stand to either side of them, held to what a scene tells them. */
    private static void open(ClientGameTestContext context, TestServerContext server, int many)
    {
        stand(context, server, many);
        survive(context, server, 0.5, 0.5);
        server.runOnServer(minecraft -> both(minecraft).getFirst().provoke(player(minecraft)));
        context.waitTicks(WAKE_TICKS + 3);
        server.runOnServer(minecraft ->
        {
            var two = both(minecraft);
            for (int n = 0; n < two.size(); n++)
            {
                two.get(n).snapTo(0.5 + (n == 0 ? -STATION : STATION), FLAT_FEET, 0.5, n == 0 ? -90 : 90, 0);
                two.get(n).yBodyRot = two.get(n).yHeadRot = two.get(n).getYRot();
            }
        });
        context.waitTicks(2);
    }

    private static void begin(TestServerContext server, Form form)
    {
        server.runOnServer(minecraft ->
        {
            var two = both(minecraft);
            for (int n = 0; n < two.size(); n++)
                two.get(n).begin(form, n == 0 ? 1 : -1);
        });
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, int ticks, Phase... wanted)
    {
        waitFor(context, server, ticks, () -> "Both should come to " + Arrays.toString(wanted) + ", they are at " + ask(server, Gisant::phase) + " " + ask(server, Gisant::position),
                minecraft -> both(minecraft).stream().allMatch(gisant -> List.of(wanted).contains(gisant.phase())));
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    /** A capture with everything held still, the player put back where they were after. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        server.runCommand("tick freeze");
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        String in = "execute in " + server.computeOnServer(minecraft -> player(minecraft).level().dimension().identifier().toString()) + " run ";
        server.runCommand("gamemode spectator @a");
        server.runCommand(in + "tp @a " + aimedPose(from.x, from.y - 1.6, from.z, at.x, at.y, at.z));
        context.waitTicks(4);
        shoot(context, name);
        server.runCommand("gamemode " + mode + " @a");
        server.runCommand(in + "tp @a " + stood.x + " " + stood.y + " " + stood.z);
        server.runCommand("tick unfreeze");
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 2);
        shootFrom(context, server, "closed", at(0, 5, 15), at(0, 4, 0));
        shootFrom(context, server, "closed-back", at(-11, 6, -9), at(-6, 4, 0));
        survive(context, server, 0.5, 6.5);
        context.waitTicks(100);
        expect(ask(server, Gisant::phase).stream().allMatch(phase -> phase == Phase.STILL), "Whoever walks by should be let be, they are at " + ask(server, Gisant::phase));
    }

    private static void wakes(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 2);
        survive(context, server, 0.5, 12.5);
        float whole = ask(server, Gisant::getHealth).getFirst();
        server.runOnServer(minecraft -> both(minecraft).getFirst().hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 20));
        float told = whole - ask(server, Gisant::getHealth).getFirst();
        expect(told > 0 && told <= 20 * CLOSED_SHARE + 0.01, "Closed, its steel should turn most of a blow, 20 told " + told);
        expect(ask(server, Gisant::phase).stream().allMatch(phase -> phase == Phase.WAKE), "A blow on one should wake both, they are at " + ask(server, Gisant::phase));
        int[] moments = { 12, 9, 8, 9 };
        for (int look = 0; look < moments.length; look++)
        {
            context.waitTicks(moments[look]);
            var one = ask(server, Gisant::position).getFirst();
            shootFrom(context, server, "waking-" + look, one.add(5, 5, 10), one.add(0, 4, 0));
        }
        waitForPhase(context, server, WAKE_TICKS, Phase.STRIDE, Phase.FORM);
        context.waitTicks(4);
        var one = ask(server, Gisant::position).getFirst();
        float yaw = ask(server, Gisant::getYRot).getFirst();
        var ahead = Vec3.directionFromRotation(0, yaw);
        var side = new Vec3(-ahead.z, 0, ahead.x);
        shootFrom(context, server, "open-front", one.add(ahead.scale(12)).add(side.scale(4)).add(0, 5, 0), one.add(0, 4.5, 0));
        shootFrom(context, server, "open-side", one.add(side.scale(ask(server, Gisant::position).getLast().subtract(one).dot(side) > 0 ? -13 : 13)).add(ahead.scale(3)).add(0, 5, 0), one.add(0, 4.5, 0));
        shootFrom(context, server, "open-back", one.add(ahead.scale(-11)).add(side.scale(5)).add(0, 6, 0), one.add(0, 4.5, 0));
        shootFrom(context, server, "face", one.add(ahead.scale(4.5)).add(side.scale(1.5)).add(0, 6.6, 0), one.add(0, 7, 0));
    }

    /** Left to themselves they come to stand across from one another and strike together. */
    private static void works(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 2);
        survive(context, server, 0.5, 12.5);
        float before = health(server);
        server.runOnServer(minecraft -> both(minecraft).getFirst().provoke(player(minecraft)));
        int forms = 0;
        for (int tick = 0; tick < 600 && forms < 3; tick++)
        {
            context.waitTick();
            var phases = ask(server, Gisant::phase);
            if (phases.stream().allMatch(phase -> phase == Phase.FORM))
            {
                forms++;
                var kinds = ask(server, Gisant::form);
                var sides = ask(server, Gisant::side);
                expect(kinds.get(0) == kinds.get(1) && sides.get(0) == -sides.get(1), "Their forms should mirror each other, " + kinds + " " + sides);
                var places = ask(server, Gisant::position);
                var foe = server.computeOnServer(minecraft -> player(minecraft).position());
                double turned = places.get(0).subtract(foe).multiply(1, 0, 1).normalize().dot(places.get(1).subtract(foe).multiply(1, 0, 1).normalize());
                expect(turned < -0.6, "They should stand across from one another, at " + places + " round " + foe);
                System.out.println("Gisants work " + kinds.getFirst() + " after " + tick + " ticks from " + places + " round " + foe);
                var ticks = kinds.getFirst().windup;
                context.waitTicks(ticks - 4);
                if (forms == 1)
                    shootFrom(context, server, "drawn-back", foe.add(3, 9, 15), foe.add(0, 3, 0));
                context.waitTicks(6);
                shootFrom(context, server, "blow-" + forms, foe.add(3, 9, 15), foe.add(0, 3, 0));
                waitForPhase(context, server, 80, Phase.STRIDE, Phase.SINK, Phase.AWAY);
            }
        }
        expect(forms == 3, "They should work three forms before they go by the stone, they worked " + forms);
        expect(before - health(server) > SWEEP_DAMAGE, "Whoever stands still should be struck, they lost " + (before - health(server)));
        System.out.println("Gisants took " + (before - health(server)) + " in three forms");
        waitForPhase(context, server, 60, Phase.SINK, Phase.AWAY);
        context.waitTicks(3);
        var one = ask(server, Gisant::position).getFirst();
        shootFrom(context, server, "sinking", one.add(6, 6, 9), one.add(0, 3, 0));
        waitForPhase(context, server, 60, Phase.RISE, Phase.STRIDE);
        server.runCommand("gamemode creative @a");
        waitForPhase(context, server, 200, Phase.CLOSE, Phase.STILL);
        waitForPhase(context, server, 60, Phase.STILL);
        expect(ask(server, gisant -> Math.abs(Math.abs(gisant.getX() - 0.5) - APART) < 0.1 && Math.abs(gisant.getZ() - 0.5) < 0.1).stream().allMatch(home -> home),
                "With nobody to fight they should stand where they stood, not at " + ask(server, Gisant::position));
    }

    private static void dodged(ClientGameTestContext context, TestServerContext server)
    {
        open(context, server, 2);
        begin(server, Form.SWEEP);
        float before = health(server);
        context.waitTicks(Form.SWEEP.windup + Form.SWEEP.blow + 2);
        float stood = before - health(server);
        expect(stood > 0, "A sweep should cut whoever stands");

        open(context, server, 2);
        begin(server, Form.SWEEP);
        before = health(server);
        context.waitTicks(Form.SWEEP.windup - 3);
        context.getInput().holdKeyFor(InputConstants.KEY_SPACE, 3);
        context.waitTicks(Form.SWEEP.blow + 2);
        expect(before == health(server), "A jump should clear both sweeps, it cost " + (before - health(server)));

        open(context, server, 2);
        begin(server, Form.CLEAVE);
        before = health(server);
        context.waitTicks(Form.CLEAVE.windup - SET_TICKS + 2);
        tp(server, 0.5, FLAT_FEET, 3.5);
        context.waitTicks(3);
        shootFrom(context, server, "cleave-raised", at(4, 8, 16), at(0, 5, 0));
        context.waitTicks(CLEAVE_TICKS + 3);
        expect(before == health(server), "A step aside should clear both cleaves, it cost " + (before - health(server)));
        shootFrom(context, server, "cleave-down", at(4, 8, 16), at(0, 3, 0));

        open(context, server, 2);
        begin(server, Form.CLEAVE);
        before = health(server);
        context.waitTicks(Form.CLEAVE.windup + CLEAVE_TICKS + 3);
        float cleft = before - health(server);
        expect(cleft > stood * 0.9, "A cleave should cut whoever stands under it, it cost " + cleft + " against a sweep's " + stood);
        System.out.println("Gisants' sweep cost " + stood + ", their cleave " + cleft);
    }

    private static void kneels(ClientGameTestContext context, TestServerContext server)
    {
        open(context, server, 2);
        strikeBody(server, 20);
        expect(ask(server, Gisant::phase).stream().noneMatch(phase -> phase == Phase.KNEEL), "One blow should not bring them down");
        for (int blow = 0; blow < 4; blow++)
        {
            context.waitTicks(11);
            strikeBody(server, 20);
        }
        expect(ask(server, Gisant::phase).stream().allMatch(phase -> phase == Phase.KNEEL), "One struck to its knees should bring its twin down, they are at " + ask(server, Gisant::phase));
        context.waitTicks(16);
        shootFrom(context, server, "kneeling", at(3, 6, 14), at(0, 3, 0));
        var one = ask(server, Gisant::position).getFirst();
        shootFrom(context, server, "kneeling-close", one.add(6, 5, 5), one.add(0.5, 3.5, 0));
        float whole = ask(server, Gisant::getHealth).getFirst();
        server.runOnServer(minecraft -> both(minecraft).getFirst().mask().hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 10));
        float told = whole - ask(server, Gisant::getHealth).getFirst();
        expect(told > 10 * KNEEL_SHARE, "Its mask should take more as it kneels, 10 told " + told);
        double height = server.computeOnServer(minecraft -> both(minecraft).getFirst().mask().getY() - both(minecraft).getFirst().getY());
        expect(height < 5, "Kneeling, its mask should come within reach, it is " + height + " up");
        waitForPhase(context, server, KNEEL_TICKS, Phase.STRIDE, Phase.FORM);
    }

    private static void strikeBody(TestServerContext server, float damage)
    {
        server.runOnServer(minecraft -> both(minecraft).getFirst().hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), damage));
    }

    private static void alone(ClientGameTestContext context, TestServerContext server)
    {
        open(context, server, 2);
        server.runOnServer(minecraft -> both(minecraft).getLast().hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), Float.MAX_VALUE));
        context.waitTicks(20);
        shootFrom(context, server, "slain", at(10, 6, 12), at(6, 3, 0));
        // Whatever it had begun beside its twin is worked to its end first
        waitFor(context, server, 80, "It should finish what it was at", minecraft -> both(minecraft).getFirst().phase() != Phase.FORM);
        var worked = new ArrayList<Form>();
        for (int tick = 0; tick < 500 && !worked.contains(Form.BOTH); tick++)
        {
            context.waitTick();
            server.runOnServer(GameTestKit::heal);
            if (ask(server, Gisant::phase).getFirst() == Phase.FORM)
                worked.add(ask(server, Gisant::form).getFirst());
        }
        expect(worked.contains(Form.BOTH) && !worked.contains(Form.SWEEP), "Left alone it should sweep there and back, it worked " + worked);
    }

    /** Hemmed in, with its foe's back to a wall so that nothing can stand across from them, one comes out of the floor before them. */
    private static void recessed(ClientGameTestContext context, TestServerContext server)
    {
        open(context, server, 1);
        server.runCommand("fill -12 " + FLAT_FEET + " -9 12 " + (FLAT_FEET + 8) + " -1 stone");
        // What it began before the wall stood is worked to its end first
        waitForPhase(context, server, 80, Phase.STRIDE);
        double stuck = ask(server, Gisant::getZ).getFirst();
        waitForPhase(context, server, 240, Phase.FORM);
        double out = ask(server, Gisant::getZ).getFirst();
        expect(out > stuck + 1, "It should come out before its foe, it is at " + out);
        expect(ask(server, Gisant::form).getFirst() == Form.CLEAVE, "Nothing should sweep along a wall, it works " + ask(server, Gisant::form));
        server.runCommand("fill -12 " + FLAT_FEET + " -9 12 " + (FLAT_FEET + 8) + " -1 air");
    }

    private static void salt(ClientGameTestContext context, TestServerContext server)
    {
        open(context, server, 1);
        server.runCommand("fill -7 " + FLAT_FEET + " -4 -4 " + FLAT_FEET + " 4 voidheart:salt_ward");
        context.waitTick();
        server.runOnServer(minecraft -> both(minecraft).getFirst().sink());
        context.waitTicks(3);
        expect(ask(server, Gisant::phase).getFirst() != Phase.SINK, "Salt by it should hold it out of the ground, it is at " + ask(server, Gisant::phase));
        server.runCommand("fill -12 " + FLAT_FEET + " -12 12 " + FLAT_FEET + " 12 air");
        server.runOnServer(minecraft -> both(minecraft).getFirst().sink());
        expect(ask(server, Gisant::phase).getFirst() == Phase.SINK, "Without it should sink, it is at " + ask(server, Gisant::phase));
    }

    private static int shardsHeld(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD);
    }

    private static void shards(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 2);
        survive(context, server, 5.5, 9.5);
        server.runCommand("give @a voidheart:warp_shard 1");
        context.waitTicks(50);
        expect(ask(server, Gisant::phase).stream().allMatch(phase -> phase == Phase.STILL), "They should only watch whoever bears a shard");
        expect(ask(server, gisant -> gisant.watched() != null).stream().allMatch(watches -> watches), "They should watch whoever bears a shard");
        shootFrom(context, server, "closed-watching", at(2, 5, 15), at(0, 5, 0));
        server.runOnServer(minecraft -> both(minecraft).getFirst().provoke(player(minecraft)));
        waitFor(context, server, 600, "Their blows should take the shard", minecraft -> shardsHeld(minecraft) == 0);
        waitForPhase(context, server, 200, Phase.CLOSE, Phase.STILL);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> both(minecraft).forEach(gisant -> gisant.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), Float.MAX_VALUE)));
        context.waitTicks(Gisant.DEATH_TICKS + 5);
        boolean dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, player(minecraft).getBoundingBox().inflate(60)).stream()
                .anyMatch(item -> item.getItem().is(VoidHeartItems.WARP_SHARD)) || shardsHeld(minecraft) > 0);
        expect(dropped, "They should give back the shard they took as they fall");
        waitFor(context, server, 80, "Their masks should go with them", minecraft -> minecraft.overworld().getEntities(KeeperContent.PART, part -> true).isEmpty());
        server.runCommand("clear @a");
    }

    // In the halls

    private static ServerLevel halls(MinecraftServer minecraft)
    {
        return VoidPalatine.level(minecraft);
    }

    private static void inHalls(TestServerContext server, String command)
    {
        server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run " + command);
    }

    private static Vec3 before(Sleeper sleeper, double ahead, double aside, double up)
    {
        return new Vec3(sleeper.middleX() + sleeper.dx() * ahead - sleeper.dz() * aside, sleeper.y() + up, sleeper.middleZ() + sleeper.dz() * ahead + sleeper.dx() * aside);
    }

    /** The nearest two of a kind that stand in for figures. */
    private static List<Sleeper> pair(TestServerContext server, BiPredicate<CellPlan, Sleeper> kind)
    {
        return server.computeOnServer(minecraft ->
        {
            long key = Palatine.key(halls(minecraft).getSeed());
            var here = NodePos.containing(player(minecraft).getBlockX(), player(minecraft).getBlockZ());
            for (int ring = 0; ring <= SEARCH; ring++)
            {
                for (int j = -ring; j <= ring; j++)
                {
                    for (int i = -ring; i <= ring; i++)
                    {
                        if (Math.max(Math.abs(i), Math.abs(j)) != ring)
                            continue;
                        var node = new NodePos(here.i() + i, here.j() + j);
                        var plan = PalatinePlans.get(key, node);
                        var sleepers = plan.sleepers;
                        var found = PalatinePosts.of(key, node).stream().filter(post -> post.kind() == PalatinePosts.Kind.GISANT)
                                .map(post -> sleepers.stream().filter(sleeper -> sleeper.x() == post.x() && sleeper.y() == post.y() && sleeper.z() == post.z()).findFirst().orElseThrow())
                                .filter(sleeper -> kind.test(plan, sleeper)).toList();
                        if (found.size() >= 2)
                            return found.subList(0, 2);
                    }
                }
            }
            throw new AssertionError("No two of that kind stand within " + SEARCH + " cells");
        });
    }

    private static void go(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, Vec3 feet, Vec3 at)
    {
        server.runCommand("gamemode creative @a");
        inHalls(server, "tp @a " + aimedPose(feet.x, feet.y, feet.z, at.x, at.y, at.z));
        context.waitTicks(5);
        context.waitFor(minecraft ->
        {
            int cx = minecraft.player.getBlockX() >> 4, cz = minecraft.player.getBlockZ() >> 4;
            for (int dz = -LAND_CHUNKS; dz <= LAND_CHUNKS; dz++)
                for (int dx = -LAND_CHUNKS; dx <= LAND_CHUNKS; dx++)
                    if (!minecraft.level.getChunkSource().hasChunk(cx + dx, cz + dz))
                        return false;
            return true;
        }, LAND_TIMEOUT_TICKS);
        world.getConnection().waitForChunksRender(false, 2400);
        context.waitTicks(10);
    }

    /** The one that stood in for a figure as the halls were written, found again by its place. */
    private static Gisant standing(MinecraftServer minecraft, Sleeper sleeper)
    {
        return halls(minecraft).getEntitiesOfClass(Gisant.class, new AABB(sleeper.middleX(), sleeper.y(), sleeper.middleZ(), sleeper.middleX(), sleeper.y(), sleeper.middleZ()).inflate(1.5), Gisant::isAlive)
                .stream().findFirst().orElseThrow(() -> new AssertionError("None stands for " + sleeper));
    }

    private static boolean blocks(TestServerContext server, Sleeper sleeper, Predicate<BlockState> are)
    {
        return server.computeOnServer(minecraft -> sleeper.all(cell -> are.test(halls(minecraft).getBlockState(new BlockPos(cell[0], cell[1], cell[2])))));
    }

    private static boolean whole(TestServerContext server, Sleeper sleeper)
    {
        return blocks(server, sleeper, state -> state.is(PalatineContent.METAL));
    }

    private static boolean empty(TestServerContext server, Sleeper sleeper)
    {
        return blocks(server, sleeper, BlockState::isAir);
    }

    private static List<Integer> ids(TestServerContext server, List<Sleeper> pair)
    {
        return server.computeOnServer(minecraft -> pair.stream().map(sleeper -> standing(minecraft, sleeper).getId()).toList());
    }

    private static Gisant of(MinecraftServer minecraft, int id)
    {
        if (halls(minecraft).getEntity(id) instanceof Gisant gisant)
            return gisant;
        throw new AssertionError("One of them is gone");
    }

    private static List<Phase> phases(TestServerContext server, List<Integer> ids)
    {
        return server.computeOnServer(minecraft -> ids.stream().map(id -> of(minecraft, id).phase()).toList());
    }

    private static void waitForHalls(ClientGameTestContext context, TestServerContext server, List<Integer> ids, int ticks, Phase... wanted)
    {
        waitFor(context, server, ticks, () -> "Both should come to " + Arrays.toString(wanted) + ", they are at " + phases(server, ids),
                minecraft -> ids.stream().allMatch(id -> List.of(wanted).contains(of(minecraft, id).phase())));
    }

    /** Saved and read back, one stands for the same figure, still if it was and on its way back to its place if it fought. */
    private static void saved(MinecraftServer minecraft, int id)
    {
        var gisant = of(minecraft, id);
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, minecraft.registryAccess());
        gisant.saveWithoutId(output);
        var read = KeeperContent.GISANT.create(halls(minecraft), EntitySpawnReason.LOAD);
        read.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), output.buildResult()));
        expect(gisant.figure() != null && gisant.figure().equals(read.figure()) && read.isFigure(), "It should be read back for " + gisant.figure() + ", not " + read.figure());
        var wanted = gisant.isStill() ? gisant.phase() : Phase.AWAY;
        expect(read.phase() == wanted, "At " + gisant.phase() + " it should be read back at " + wanted + ", not " + read.phase());
    }

    private static void court(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var pair = pair(server, (plan, sleeper) -> !sleeper.door());
        var first = pair.getFirst();
        System.out.println("Gisants among sleepers at " + pair);
        go(context, world, server, before(first, 5, 1, 0), before(first, 0, 0, 5));
        var ids = ids(server, pair);
        expect(phases(server, ids).stream().allMatch(phase -> phase == Phase.SET), "They should be the figures themselves, they are at " + phases(server, ids));
        expect(pair.stream().allMatch(sleeper -> whole(server, sleeper)), "The figures they stand for should be there");
        server.runOnServer(minecraft -> ids.forEach(id -> saved(minecraft, id)));
        shootFrom(context, server, "court-set", before(first, 6, 1.5, 5), before(first, 0, 0, 4.5));

        // The same place, its blocks taken up and drawn by it
        server.runCommand("give @a voidheart:warp_shard 1");
        waitForHalls(context, server, ids, 60, Phase.STILL);
        expect(pair.stream().allMatch(sleeper -> empty(server, sleeper)), "Watching, they should have taken their blocks up");
        shootFrom(context, server, "court-lifted", before(first, 6, 1.5, 5), before(first, 0, 0, 4.5));
        inHalls(server, "tp @a " + aimedPose(before(first, 5, 4, 0).x, first.y(), before(first, 5, 4, 0).z, first.middleX(), first.y() + 7, first.middleZ()));
        context.waitTicks(50);
        shootFrom(context, server, "court-watching", before(first, 6, 1.5, 5), before(first, 0, 0, 4.5));
        shootFrom(context, server, "court-watching-close", before(first, 4, 3.5, 7), before(first, 0, 0, 6));
        server.runCommand("clear @a");
        waitForHalls(context, server, ids, 60, Phase.SET);
        expect(pair.stream().allMatch(sleeper -> whole(server, sleeper)), "With no shard near they should be the figures again");

        // Another sleeper struck
        var other = server.computeOnServer(minecraft -> PalatinePlans.get(Palatine.key(halls(minecraft).getSeed()), NodePos.containing(first.x(), first.z())).sleepers.stream()
                .filter(sleeper -> !sleeper.door() && sleeper.y() == first.y() && !pair.contains(sleeper) && sleeper.distance(first.middleX(), first.y(), first.middleZ()) < 30)
                .min(Comparator.comparingDouble(sleeper -> sleeper.distance(first.middleX(), first.y(), first.middleZ()))).orElseThrow(() -> new AssertionError("No other sleeper stands near")));
        server.runCommand("gamemode survival @a");
        inHalls(server, "effect give @a minecraft:resistance 600 3 true");
        var feet = before(other, 3, 0, 0);
        inHalls(server, "tp @a " + aimedPose(feet.x, feet.y, feet.z, other.middleX(), other.y() + 2.5, other.middleZ()));
        context.waitTicks(20);
        expect(phases(server, ids).stream().allMatch(phase -> phase == Phase.SET), "Whoever only looks should be let be");
        context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_LEFT, 2);
        waitForHalls(context, server, ids, 10, Phase.WAKE);
        expect(pair.stream().allMatch(sleeper -> empty(server, sleeper)), "Waking, they should have left their places empty");
        context.waitTicks(14);
        shootFrom(context, server, "court-waking", before(first, 9, 3, 5), before(first, 0, 0, 4.5));
        context.waitTicks(22);
        shootFrom(context, server, "court-stepping", before(first, 12, 3, 5), before(first, 2, 0, 4.5));
        waitForHalls(context, server, ids, 40, Phase.STRIDE, Phase.FORM);

        // By the stone, out of another sleeper
        server.runOnServer(minecraft -> ids.forEach(id -> saved(minecraft, id)));
        server.runOnServer(minecraft -> ids.forEach(id -> of(minecraft, id).sink()));
        waitForHalls(context, server, ids, 30, Phase.AWAY);
        waitForHalls(context, server, ids, 40, Phase.RISE, Phase.STRIDE);
        // One of the two at least; with few sleepers near, the other comes out of the floor
        int swapped = server.computeOnServer(minecraft -> pair.get(0).equals(of(minecraft, ids.get(0)).figure()) ? 1 : 0);
        int moved = ids.get(swapped);
        var now = server.computeOnServer(minecraft -> of(minecraft, moved).figure());
        System.out.println("Gisants came out of " + server.computeOnServer(minecraft -> ids.stream().map(id -> of(minecraft, id).figure()).toList()));
        expect(now != null && !pair.contains(now), "It should come out of another sleeper, it came out of " + now);
        expect(empty(server, now), "The sleeper it came out of should be gone from its place");
        expect(whole(server, pair.get(swapped)), "Its own place should hold a sleeper again");
        context.waitTicks(12);
        shootFrom(context, server, "court-out", before(now, 11, 3, 5), before(now, 1, 0, 4));

        // Nobody left, they go back to being still
        server.runCommand("gamemode creative @a");
        waitForHalls(context, server, ids, 200, Phase.CLOSE, Phase.STILL, Phase.SET);
        waitForHalls(context, server, ids, 80, Phase.SET);
        expect(whole(server, now), "It should be the sleeper it last came out of");
        context.waitTicks(10);
        shootFrom(context, server, "court-home", before(now, 6, 1.5, 5), before(now, 0, 0, 4.5));

        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> of(minecraft, moved).provoke(player(minecraft)));
        context.waitTicks(WAKE_TICKS + 2);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> of(minecraft, moved).hurtServer(halls(minecraft), halls(minecraft).damageSources().genericKill(), Float.MAX_VALUE));
        context.waitTicks(Gisant.DEATH_TICKS + 20);
        expect(empty(server, now), "Slain, it should leave its alcove empty");
        shootFrom(context, server, "court-empty", before(now, 9, 2, 5), before(now, 0, 0, 4.5));
        server.runCommand("effect clear @a");
    }

    /** Whether the wicket beside a figure is one that opens, onto a narrow way. */
    private static boolean hasWicket(CellPlan plan, Sleeper sleeper)
    {
        for (int aside = -6; aside <= 6; aside++)
        {
            for (int back = 1; back <= 6; back++)
            {
                int x = sleeper.x() - sleeper.dx() * back - sleeper.dz() * aside, z = sleeper.z() - sleeper.dz() * back + sleeper.dx() * aside;
                if (NodePos.containing(x, z).equals(NodePos.containing(sleeper.x(), sleeper.z())) && plan.materialAt(x, sleeper.y(), z).isWicket())
                    return true;
            }
        }
        return false;
    }

    private static void door(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var pair = pair(server, (plan, sleeper) -> sleeper.door() && hasWicket(plan, sleeper));
        System.out.println("Gisants by a door at " + pair);
        var middle = before(pair.getFirst(), 0, 0, 0).add(before(pair.getLast(), 0, 0, 0)).scale(0.5);
        var ahead = new Vec3(pair.getFirst().dx(), 0, pair.getFirst().dz());
        go(context, world, server, middle.add(ahead.scale(7)), middle.add(0, 3, 0));
        var ids = ids(server, pair);
        expect(phases(server, ids).stream().allMatch(phase -> phase == Phase.SET), "They should be the figures by the door, they are at " + phases(server, ids));
        var side = new Vec3(-ahead.z, 0, ahead.x);
        shootFrom(context, server, "door-set", middle.add(ahead.scale(13)).add(side.scale(3)).add(0, 4, 0), middle.add(0, 5, 0));
        server.runCommand("gamemode survival @a");
        inHalls(server, "effect give @a minecraft:resistance 600 3 true");
        context.waitTicks(30);
        expect(phases(server, ids).stream().allMatch(phase -> phase == Phase.SET), "Whoever stands before the door should be let be");
        server.runCommand("give @a voidheart:warp_shard 1");
        waitForHalls(context, server, ids, 60, Phase.STILL);
        context.waitTicks(30);
        shootFrom(context, server, "door-watching", middle.add(ahead.scale(13)).add(side.scale(3)).add(0, 4, 0), middle.add(0, 5, 0));
        inHalls(server, "tp @a " + aimedPose(middle.x + ahead.x * 0.3, middle.y, middle.z + ahead.z * 0.3, middle.x - ahead.x * 3, middle.y + 1.5, middle.z - ahead.z * 3));
        waitForHalls(context, server, ids, 60, Phase.WAKE);
        context.waitTicks(30);
        shootFrom(context, server, "door-waking", middle.add(ahead.scale(14)).add(side.scale(4)).add(0, 5, 0), middle.add(0, 4, 0));
        // Somebody in the wicket's recess can't be stood across from, and is cleft at from before it
        waitForHalls(context, server, ids, 300, Phase.FORM);
        var worked = server.computeOnServer(minecraft -> ids.stream().map(id -> of(minecraft, id).form()).toList());
        expect(worked.stream().allMatch(form -> form == Form.CLEAVE), "Nothing should sweep into a recess, they work " + worked);
        context.waitTicks(Form.CLEAVE.windup - 3);
        shootFrom(context, server, "door-fight", middle.add(ahead.scale(20)).add(side.scale(8)).add(0, 8, 0), middle.add(ahead.scale(3)).add(0, 3, 0));
        server.runCommand("gamemode creative @a");
        server.runCommand("clear @a");
        server.runCommand("effect clear @a");
    }
}
