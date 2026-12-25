package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.FlightWatch;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Nightjar;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Nightjar.Phase;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.NightjarBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Nightjars in a real client, under a vault built for them: hanging wrapped in their wings, letting whoever walks be, going after whoever flies, hanging
 * poised before them and passing through them, each pass taking a third of their lift and the third dropping them, missed by diving, thrown off by a blow,
 * a second and a third joining, all going home once their flyer is down, drawing back into the vault when struck from the ground, a warp shard watched,
 * taken and dropped, a glider and a flyer grounded with their lift gone, and a roost in the palatine halls.
 */
public class NightjarClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int VAULT = FLAT_FEET + 48, APART = 11;
    private static final double ALOFT = FLAT_FEET + 34;
    private static final int VIEW_CHUNKS = 10, LAND_CHUNKS = 7, LAND_TIMEOUT_TICKS = 12_000;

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
                server.runCommand("fill -20 " + VAULT + " -10 20 " + (VAULT + 2) + " 10 deepslate_tiles");
                looks(context, server);
                walked(context, server);
                hunts(context, server);
                dodged(context, server);
                joins(context, server);
                struck(context, server);
                shards(context, server);
                grounded(context, server);
                setView(context, VIEW_CHUNKS);
                posted(context, world, server);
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
        context.takeScreenshot(TestScreenshotOptions.of("nightjar-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    /** So many hanging side by side under the vault, the player on the ground in creative. */
    private static void hang(ClientGameTestContext context, TestServerContext server, int many)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
        tp(server, 0, FLAT_FEET, 60);
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(KeeperContent.NIGHTJAR, jar -> true).forEach(Nightjar::discard));
        clearScene(server);
        context.waitTicks(FLIGHT_OVER);
        server.runOnServer(minecraft ->
        {
            for (int n = 0; n < many; n++)
                spawn(minecraft, KeeperContent.NIGHTJAR, (n % 2 == 0 ? n / 2 : -(n + 1) / 2) * APART + 0.5, VAULT - HANG, 0.5);
        });
        context.waitTicks(5);
        expect(ask(server, Nightjar::phase) == Phase.ROOST, "One made under a vault should hang from it at once, it is at " + ask(server, Nightjar::phase));
    }

    private static final int FLIGHT_OVER = 65;

    private static <T> T ask(TestServerContext server, Function<Nightjar, T> question)
    {
        return server.computeOnServer(minecraft -> question.apply(first(minecraft, KeeperContent.NIGHTJAR)));
    }

    private static void tell(TestServerContext server, Consumer<Nightjar> order)
    {
        server.runOnServer(minecraft -> order.accept(first(minecraft, KeeperContent.NIGHTJAR)));
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, int ticks, Phase... wanted)
    {
        waitFor(context, server, ticks, () -> "It should come to " + Arrays.toString(wanted) + ", it is at " + ask(server, Nightjar::phase) + " " + ask(server, Nightjar::position),
                minecraft -> List.of(wanted).contains(first(minecraft, KeeperContent.NIGHTJAR).phase()));
    }

    private static void walk(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runCommand("gamemode survival @a");
        tp(server, x, FLAT_FEET, z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(5);
    }

    /** Holds the player up in survival as wings would. */
    private static void fly(MinecraftServer minecraft)
    {
        var abilities = player(minecraft).getAbilities();
        abilities.mayfly = true;
        abilities.flying = true;
        player(minecraft).onUpdateAbilities();
    }

    private static void aloft(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(NightjarClientTest::fly);
        server.runCommand("tp @a " + x + " " + ALOFT + " " + z);
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            fly(minecraft);
        });
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> FlightWatch.flies(player(minecraft))), "The player should fly in survival");
    }

    private static int taken(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> StolenLift.taken(player(minecraft)));
    }

    /** A capture with everything held still, the player put back where they were after. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        server.runCommand("tick freeze");
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        boolean flew = server.computeOnServer(minecraft -> player(minecraft).getAbilities().flying);
        server.runCommand("gamemode spectator @a");
        aimFrom(context, server, from.x, from.y - 1.6, from.z, at.x, at.y, at.z);
        shoot(context, name);
        server.runCommand("gamemode " + mode + " @a");
        if (flew)
            server.runOnServer(NightjarClientTest::fly);
        server.runCommand("tp @a " + stood.x + " " + stood.y + " " + stood.z);
        server.runCommand("tick unfreeze");
    }

    private static Vec3 middle(TestServerContext server)
    {
        return ask(server, Nightjar::middle);
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        hang(context, server, 3);
        context.waitTicks(60);
        var middle = middle(server);
        expect(ask(server, Nightjar::getXRot) == 90, "It should hang head down, it is tipped " + ask(server, Nightjar::getXRot));
        expect(Math.abs(middle.y - (VAULT - HANG + BODY / 2)) < 0.01, "It should keep to its roost, it is at " + middle);
        shootFrom(context, server, "roost", middle.add(4, -10, 26), middle.add(0, -1, 0));
        shootFrom(context, server, "roost-back", middle.add(-6, -4, -20), middle);
        shootFrom(context, server, "roost-close", middle.add(5, -5, 9), middle.add(0, -1, 0));
        shootFrom(context, server, "roost-under", middle.add(3, -24, 5), middle);
        shootFrom(context, server, "roost-feet", middle.add(6, 2, 8), middle.add(0, 4, 0));
        server.runCommand("time set midnight");
        shootFrom(context, server, "roost-night", middle.add(4, -10, 26), middle.add(0, -1, 0));
        server.runCommand("time set noon");
    }

    private static void walked(ClientGameTestContext context, TestServerContext server)
    {
        hang(context, server, 1);
        walk(context, server, 0, 6);
        context.waitTicks(120);
        expect(ask(server, Nightjar::phase) == Phase.ROOST, "Whoever goes on foot should be let be, it is at " + ask(server, Nightjar::phase));
    }

    private static void hunts(ClientGameTestContext context, TestServerContext server)
    {
        hang(context, server, 1);
        var roost = ask(server, Nightjar::position);
        aloft(context, server, 0, 70);
        waitForPhase(context, server, NOTICE_TICKS + 15, Phase.STIR);
        context.waitTicks(12);
        shootFrom(context, server, "stirring", middle(server).add(10, -5, 18), middle(server));
        waitForPhase(context, server, 40, Phase.STALK);
        context.waitTicks(16);
        for (int look = 0; look < 3; look++)
        {
            var at = middle(server);
            shootFrom(context, server, "flying-" + look, at.add(14, look == 1 ? -9 : 7, 16), at);
            context.waitTicks(5);
        }
        var flown = ask(server, jar -> Vec3.directionFromRotation(jar.getXRot(), jar.getYRot()));
        shootFrom(context, server, "flying-face", middle(server).add(flown.scale(11)).add(2, 1, 1), middle(server).add(flown.scale(3)));
        waitForPhase(context, server, 220, Phase.POISE);
        context.waitTicks(POISE_TICKS - 6);
        var eyes = server.computeOnServer(minecraft -> player(minecraft).getEyePosition());
        shootFrom(context, server, "poised", eyes, middle(server));
        var ahead = eyes.subtract(middle(server)).normalize();
        shootFrom(context, server, "face", middle(server).add(ahead.scale(9)).add(5, 1, 0), middle(server).add(ahead.scale(3)));
        shootFrom(context, server, "poised-close", middle(server).add(ahead.scale(11)).add(2, -1, 2), middle(server));
        waitForPhase(context, server, 20, Phase.PASS);
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        context.waitTicks(8);
        shootFrom(context, server, "passing", middle(server).add(ahead.scale(10)).add(0, 7, 0), middle(server));
        waitFor(context, server, 30, "Its pass should take a third of their lift", minecraft -> StolenLift.taken(player(minecraft)) == 1);
        float hurt = before - server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(hurt > 0 && hurt <= PASS_DAMAGE * 1.5, "A pass should hurt, it took " + hurt);
        System.out.println("Nightjar pass took " + hurt);

        for (int pass = 2; pass <= 3; pass++)
        {
            int wanted = pass;
            int waited = 0;
            while (taken(server) < wanted)
            {
                context.waitTick();
                expect(++waited < 400, "Pass " + wanted + " should come before the lift is back, " + taken(server) + " are gone and it is at " + ask(server, Nightjar::phase));
                // Climbing against the pull is the flyer's own to do; here they are held at their height
                if (waited % 20 == 0)
                    server.runCommand("tp @a 0 " + ALOFT + " 70");
            }
            System.out.println("Nightjar pass " + pass + " landed after " + waited + " ticks");
        }
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> !player(minecraft).getAbilities().flying), "The third pass should drop whoever flies");
        expectClient(context, "Their own client should let go of its flight too", minecraft -> !minecraft.player.getAbilities().flying);
        waitFor(context, server, 100, "They should fall to the ground", minecraft -> player(minecraft).onGround());
        server.runCommand("gamemode survival @a");
        waitForPhase(context, server, 140, Phase.HOME);
        waitForPhase(context, server, 500, Phase.FOLD);
        context.waitTicks(16);
        shootFrom(context, server, "folding", middle(server).add(8, -4, 18), middle(server));
        waitForPhase(context, server, 60, Phase.ROOST);
        expect(ask(server, Nightjar::position).distanceTo(roost) < 0.01, "It should hang where it hung, " + roost + ", not at " + ask(server, Nightjar::position));
    }

    private static void dodged(ClientGameTestContext context, TestServerContext server)
    {
        hang(context, server, 1);
        aloft(context, server, 0, 70);
        waitForPhase(context, server, 400, Phase.PASS);
        server.runCommand("tp @a 0 " + (ALOFT - 9) + " 70");
        waitForPhase(context, server, 60, Phase.WHEEL);
        expect(taken(server) == 0, "Whoever dives under a pass should keep their lift");

        // A blow on its open mouth throws it off
        waitForPhase(context, server, 400, Phase.POISE);
        float whole = ask(server, Nightjar::getHealth);
        server.runOnServer(minecraft -> first(minecraft, KeeperContent.NIGHTJAR).part(Nightjar.HEAD)
                .hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 20));
        float told = whole - ask(server, Nightjar::getHealth);
        expect(told > 30, "Its open mouth should take more, 20 told " + told);
        expect(ask(server, Nightjar::phase) == Phase.WHEEL, "A blow as it hangs poised should throw it off, it is at " + ask(server, Nightjar::phase));
    }

    private static void joins(ClientGameTestContext context, TestServerContext server)
    {
        hang(context, server, 3);
        aloft(context, server, 0, 70);
        int[] joined = { -1, -1, -1 };
        for (int tick = 0; tick < NOTICE_TICKS + JOIN_TICKS * 2 + 60; tick++)
        {
            int hunting = server.computeOnServer(minecraft ->
            {
                // Kept up, as somebody who dodges them all would be
                player(minecraft).removeEffect(VoidHeartEffects.STOLEN_LIFT);
                return (int) minecraft.overworld().getEntities(KeeperContent.NIGHTJAR, jar -> jar.getTarget() != null).size();
            });
            for (int n = 0; n < hunting; n++)
                if (joined[n] < 0)
                    joined[n] = tick;
            if (tick % 20 == 0)
                server.runCommand("tp @a 0 " + ALOFT + " 70");
            context.waitTick();
        }
        System.out.println("Nightjars joined at " + Arrays.toString(joined));
        expect(joined[0] >= 0 && joined[1] > joined[0] + JOIN_TICKS / 2 && joined[2] > joined[1] + JOIN_TICKS / 2, "They should join one after another, at " + Arrays.toString(joined));
        walk(context, server, 0, 70);
        server.runOnServer(minecraft -> player(minecraft).getAbilities().flying = false);
        waitFor(context, server, 700, "All of them should go home once their flyer is down",
                minecraft -> minecraft.overworld().getEntities(KeeperContent.NIGHTJAR, jar -> jar.phase() == Phase.ROOST).size() == 3);
    }

    private static void struck(ClientGameTestContext context, TestServerContext server)
    {
        hang(context, server, 1);
        walk(context, server, 0, 12);
        float whole = ask(server, Nightjar::getHealth);
        server.runOnServer(minecraft -> first(minecraft, KeeperContent.NIGHTJAR).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 20));
        float told = whole - ask(server, Nightjar::getHealth);
        expect(told > 0 && told <= 20 * FOLDED_SHARE + 0.01, "Its folded wings should turn most of a blow, 20 told " + told);
        expect(ask(server, Nightjar::phase) == Phase.SINK, "Struck from the ground it should draw back, it is at " + ask(server, Nightjar::phase));
        context.waitTicks(SINK_TICKS / 2);
        shootFrom(context, server, "sinking", middle(server).add(5, -6, 14), middle(server).add(0, 1, 0));
        waitForPhase(context, server, SINK_TICKS, Phase.AWAY);
        float left = ask(server, Nightjar::getHealth);
        server.runOnServer(minecraft -> first(minecraft, KeeperContent.NIGHTJAR).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 20));
        expect(ask(server, Nightjar::getHealth) == left, "Nothing of it should be there to strike");
        waitForPhase(context, server, AWAY_TICKS + 5, Phase.RISE);
        waitForPhase(context, server, RISE_TICKS + 5, Phase.ROOST);
    }

    private static int shardsHeld(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD);
    }

    private static void shards(ClientGameTestContext context, TestServerContext server)
    {
        hang(context, server, 1);
        server.runCommand("give @a voidheart:warp_shard 1");
        // Near enough to be felt: a ledge under the vault
        server.runCommand("fill 6 " + (VAULT - 22) + " 12 10 " + (VAULT - 22) + " 16 deepslate_tiles");
        server.runCommand("gamemode survival @a");
        tp(server, 8, VAULT - 21, 14);
        waitForPhase(context, server, 40, Phase.WATCH);
        context.waitTicks(40);
        expect(ask(server, Nightjar::phase) == Phase.WATCH, "It should only watch whoever bears a shard on foot");
        shootFrom(context, server, "watching", new Vec3(8, VAULT - 19.4, 14), middle(server).add(0, -2, 0));
        shootFrom(context, server, "watching-close", middle(server).add(5, -7, 9), middle(server).add(0, -3, 0));
        aloft(context, server, 0, 70);
        waitFor(context, server, 500, "Its pass should take the shard", minecraft -> shardsHeld(minecraft) == 0);
        waitForPhase(context, server, 100, Phase.HOME, Phase.FOLD, Phase.ROOST);
        server.runCommand("gamemode creative @a");
        var last = middle(server);
        tell(server, jar -> jar.hurtServer((ServerLevel) jar.level(), jar.damageSources().genericKill(), Float.MAX_VALUE));
        context.waitTicks(20);
        shootFrom(context, server, "falling", last.add(12, 4, 16), last);
        context.waitTicks(Nightjar.DEATH_TICKS);
        boolean dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, player(minecraft).getBoundingBox().inflate(200)).stream()
                .anyMatch(item -> item.getItem().is(VoidHeartItems.WARP_SHARD)) || shardsHeld(minecraft) > 0);
        expect(dropped, "It should give back the shard it took as it falls");
        waitFor(context, server, 80, "Its limbs should go with it", minecraft -> minecraft.overworld().getEntities(KeeperContent.PART, part -> true).isEmpty());
        server.runCommand("fill 6 " + (VAULT - 22) + " 12 10 " + (VAULT - 22) + " 16 air");
        server.runCommand("clear @a");
    }

    /** Lift taken pulls a flyer down by thirds and ends a glide, without a Nightjar near. */
    private static void grounded(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        double[] sunk = new double[2];
        for (int thirds = 0; thirds < 2; thirds++)
        {
            server.runCommand("effect clear @a");
            aloft(context, server, 0, 70);
            if (thirds > 0)
                server.runCommand("effect give @a voidheart:stolen_lift 10 1 true");
            double from = server.computeOnServer(minecraft -> player(minecraft).getY());
            context.waitTicks(20);
            sunk[thirds] = from - server.computeOnServer(minecraft -> player(minecraft).getY());
        }
        System.out.println("Hovering 20 ticks sinks " + Arrays.toString(sunk) + " with none and two thirds of the lift gone");
        expect(Math.abs(sunk[0]) < 0.5 && sunk[1] > 1, "Lift gone should pull a flyer down, they sank " + Arrays.toString(sunk));

        server.runCommand("effect clear @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            player.getAbilities().flying = false;
            player.getAbilities().mayfly = false;
            player.onUpdateAbilities();
        });
        server.runCommand("tp @a 0 " + (ALOFT + 60) + " 70 0 10");
        context.waitTicks(4);
        server.runOnServer(minecraft -> player(minecraft).startFallFlying());
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> player(minecraft).isFallFlying() && FlightWatch.flies(player(minecraft))), "They should be gliding");
        server.runCommand("effect give @a voidheart:stolen_lift 3 2 true");
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> !player(minecraft).isFallFlying()), "With their lift gone a glider should fall");
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
        server.runCommand("clear @a");
        server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
        tp(server, 0, FLAT_FEET, 60);
    }

    private static void setView(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    private static void posted(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        server.runCommand("execute as @a at @s run voidheart palatine keeper nightjar");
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
        waitFor(context, server, 200, "Three should hang over the floor", minecraft -> near(minecraft).size() >= ROOST);
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> near(minecraft).stream().allMatch(jar -> jar.phase() == Phase.ROOST)), "They should hang at their posts");
        shoot(context, "halls-under");
        var roost = server.computeOnServer(minecraft -> near(minecraft).stream().map(Nightjar::middle).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / near(minecraft).size()));
        double[][] looks = { { 16, -12, 14 }, { -12, -6, 18 } };
        for (int look = 0; look < looks.length; look++)
        {
            var from = looks[look];
            server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run gamemode spectator @a");
            server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a "
                    + aimedPose(roost.x + from[0], roost.y + from[1], roost.z + from[2], roost.x, roost.y, roost.z));
            context.waitTicks(20);
            shoot(context, "halls-" + look);
        }
        server.runCommand("effect give @a minecraft:night_vision 60 0 true");
        context.waitTicks(10);
        shoot(context, "halls-lit");
        server.runCommand("effect clear @a");
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine leave");
        context.waitTicks(20);
    }

    /** The roost over the player: the three nearest across. */
    private static List<Nightjar> near(MinecraftServer minecraft)
    {
        return player(minecraft).level().getEntitiesOfClass(Nightjar.class, player(minecraft).getBoundingBox().inflate(200), Nightjar::isAlive).stream()
                .sorted(java.util.Comparator.comparingDouble(jar -> Math.hypot(jar.getX() - player(minecraft).getX(), jar.getZ() - player(minecraft).getZ()))).limit(ROOST).toList();
    }
}
