package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.palatine.BreathPass;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Verger;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Verger.Phase;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Verger in a real client, on two piers of the halls' size built on their grid: tending the first, turning to look at whoever comes near, set on
 * whoever comes up to it, its strike marked, landed and stepped out of, its shut plates turning blows its mask and its gaping ones take, going over to the
 * second pier and throwing aside what stands between, a warp shard watched, taken and dropped, salt keeping its mask off, sinking from one pier to the
 * other, and one at its post in the palatine halls.
 */
public class VergerClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int PIERS_APART = 48, PIER_TALL = 29;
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
            tpFlying(server, 24, FLAT_FEET + 6, 24);
            context.waitTicks(20);
            var saved = saveClient(context);
            int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                build(context, server);
                looks(context, server);
                rouses(context, server);
                strikes(context, server);
                crosses(context, server);
                shards(context, server);
                salt(context, server);
                sinks(context, server);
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
        context.takeScreenshot(TestScreenshotOptions.of("verger-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    private static void build(ClientGameTestContext context, TestServerContext server)
    {
        for (int x = 0; x <= PIERS_APART; x += PIERS_APART)
            server.runCommand("fill " + (x - 3) + " " + FLAT_FEET + " -3 " + (x + 2) + " " + (FLAT_FEET + PIER_TALL - 1) + " 2 deepslate_tiles");
        server.runCommand("fill -14 " + (FLAT_FEET + PIER_TALL) + " -14 62 " + (FLAT_FEET + PIER_TALL) + " 14 polished_deepslate");
        context.waitTicks(10);
    }

    /** One alone on the first pier, once its limbs are made. */
    private static void stand(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(KeeperContent.VERGER, verger -> true).forEach(Verger::discard));
        clearScene(server);
        context.waitTicks(3);
        server.runOnServer(minecraft -> spawn(minecraft, KeeperContent.VERGER, 0, FLAT_FEET, 0));
        context.waitTicks(10);
        var at = ask(server, Verger::position);
        expect(at.distanceTo(new Vec3(0, FLAT_FEET, 0)) < 0.01, "It should hold the pier it was stood by, it is at " + at);
    }

    private static <T> T ask(TestServerContext server, Function<Verger, T> question)
    {
        return server.computeOnServer(minecraft -> question.apply(first(minecraft, KeeperContent.VERGER)));
    }

    private static void tell(TestServerContext server, Consumer<Verger> order)
    {
        server.runOnServer(minecraft -> order.accept(first(minecraft, KeeperContent.VERGER)));
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, int ticks, Phase... wanted)
    {
        waitFor(context, server, ticks, () -> "It should come to " + Arrays.toString(wanted) + ", it is at " + ask(server, Verger::phase),
                minecraft -> List.of(wanted).contains(first(minecraft, KeeperContent.VERGER).phase()));
    }

    private static Vec3 mask(TestServerContext server)
    {
        return ask(server, verger -> verger.part(Verger.MASK).position().add(0, THICK / 2, 0));
    }

    private static void survive(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runCommand("gamemode survival @a");
        tp(server, x, FLAT_FEET, z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(5);
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    /** A capture with everything held still, the player put back where they stood after. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        server.runCommand("tick freeze");
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        server.runCommand("gamemode spectator @a");
        aimFrom(context, server, from.x, from.y, from.z, at.x, at.y, at.z);
        shoot(context, name);
        tp(server, stood.x, stood.y, stood.z);
        server.runCommand("gamemode " + mode + " @a");
        server.runCommand("tick unfreeze");
    }

    private static Vec3 over(double x, double up, double z)
    {
        return new Vec3(x, FLAT_FEET + up, z);
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        tpFlying(server, 24, FLAT_FEET + 6, 24);
        context.waitTicks(100);
        expect(ask(server, Verger::phase) == Phase.TEND, "Left alone it should tend its pier");
        shootFrom(context, server, "coiled", over(20, 6, 20), over(0, 13, 0));
        shootFrom(context, server, "coiled-back", over(-22, 3, -16), over(0, 13, 0));
        shootFrom(context, server, "coiled-close", over(9, 8, 8), over(0, 10, 0));
        for (int look = 0; look < 3; look++)
        {
            var mask = mask(server);
            var out = mask.subtract(0, mask.y, 0).normalize();
            var ahead = ask(server, verger -> verger.part(0).position().subtract(verger.part(1).position())).normalize();
            shootFrom(context, server, "mask-" + look, mask.add(out.scale(6)).add(ahead.scale(4)).add(0, -1.6, 0), mask);
            context.waitTicks(40);
        }
        double wound = ask(server, verger -> verger.part(12).position()).distanceTo(ask(server, verger -> verger.part(13).position()));
        expect(wound > SPACING * 0.5, "Its body should be strung out along its coils, two joints lie " + wound + " apart");
        server.runCommand("time set midnight");
        shootFrom(context, server, "night", over(16, 4, 18), over(0, 13, 0));
        server.runCommand("time set noon");
    }

    private static void rouses(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        survive(context, server, 12, 5);
        waitForPhase(context, server, 30, Phase.ROUSE);
        context.waitTicks(80);
        expect(ask(server, Verger::phase) == Phase.ROUSE, "Whoever keeps off its pier should be let be, it is at " + ask(server, Verger::phase));
        var mask = mask(server);
        double off = mask.distanceTo(over(12, 1.6, 5)), held = Math.hypot(mask.x, mask.z);
        System.out.printf("Verger looks at a player from %.1f blocks, leaning %.1f off its pier%n", off, held);
        expect(held > COIL + 2, "It should lean out to look, its mask is " + held + " from its pier's middle");
        shootFrom(context, server, "roused", over(17, 2, 9), mask);
        shootFrom(context, server, "roused-eyes", over(12, 0, 5), mask);
        tp(server, 40, FLAT_FEET, 20);
        waitForPhase(context, server, 30, Phase.TEND);
    }

    private static void strikes(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        survive(context, server, 8.6, 0);
        waitForPhase(context, server, 20, Phase.HUNT, Phase.STRIKE);
        tp(server, 13, FLAT_FEET, 0);
        waitForPhase(context, server, 200, Phase.STRIKE);
        float before = health(server);
        context.waitTicks(WINDUP_TICKS - 4);
        expect(health(server) == before, "Reared it should hurt no one yet");
        shootFrom(context, server, "reared", over(16, 2, 20), over(7, 8, 0));
        waitFor(context, server, LUNGE_TICKS + 12, "Its strike should land on whoever stays", minecraft -> player(minecraft).getHealth() < before);
        System.out.println("Verger strike took " + (before - health(server)));
        tell(server, verger -> expect(verger.phase() == Phase.STRIKE, "Its mask should lie there a while"));
        context.waitTicks(8);
        var mask = mask(server);
        expect(mask.y - FLAT_FEET < 4, "Its mask should lie in reach, it is " + (mask.y - FLAT_FEET) + " up");
        shootFrom(context, server, "struck", over(20, 3, 13), over(9, 5, 0));
        shootFrom(context, server, "struck-front", over(22, 1.2, 1), over(12, 3, 0));

        // Its mask takes a blow whole and more, a shut plate nearly none
        float whole = ask(server, Verger::getHealth);
        server.runOnServer(minecraft ->
        {
            var verger = first(minecraft, KeeperContent.VERGER);
            verger.part(Verger.MASK).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 20);
        });
        float masked = whole - ask(server, Verger::getHealth);
        context.waitTicks(25);
        whole = ask(server, Verger::getHealth);
        server.runOnServer(minecraft ->
        {
            var verger = first(minecraft, KeeperContent.VERGER);
            verger.part(JOINTS - 4).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 20);
        });
        float plated = whole - ask(server, Verger::getHealth);
        System.out.println("Verger took " + masked + " on its mask and " + plated + " on a shut plate, of 20");
        expect(masked > 25 && plated > 0 && plated < 4, "Its plates should turn what its mask takes, " + plated + " against " + masked);

        // Its mark can be stepped out of
        waitForPhase(context, server, 80, Phase.HUNT);
        survive(context, server, 13, 0);
        waitForPhase(context, server, 250, Phase.STRIKE);
        float kept = health(server);
        tp(server, 13, FLAT_FEET, 9);
        context.waitTicks(WINDUP_TICKS + LUNGE_TICKS + 4);
        expect(health(server) == kept, "Whoever left its mark should be missed");
    }

    private static void crosses(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        survive(context, server, 60, 16);
        server.runOnServer(minecraft ->
        {
            for (int n = 0; n < 5; n++)
            {
                var cow = spawn(minecraft, EntityTypes.COW, 24, FLAT_FEET, -8 + n * 4);
                cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
                cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
                cow.setHealth(100);
            }
        });
        tell(server, verger -> verger.setOn(player(verger.level().getServer())));
        waitForPhase(context, server, 400, Phase.CROSS);
        context.waitTicks(28);
        shootFrom(context, server, "crossing", over(24, 5, 34), over(20, 6, 0));
        waitForPhase(context, server, 120, Phase.BAR, Phase.STRIKE);
        shootFrom(context, server, "barring", over(24, 5, 34), over(24, 7, 0));
        shootFrom(context, server, "barring-close", over(27, 3, 14), over(20, 2, 2));
        shootFrom(context, server, "barring-under", over(24, 0.2, -14), over(24, 3, 0));
        boolean swept = server.computeOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypes.COW, cow -> cow.getHealth() < 100).size() > 0);
        expect(swept, "What stood in its way should be thrown aside");

        // Its body bars the way and its plates gape there
        double low = server.computeOnServer(minecraft ->
        {
            var verger = first(minecraft, KeeperContent.VERGER);
            double lowest = Double.MAX_VALUE;
            for (int slot = 0; slot < JOINTS; slot++)
                if (Math.abs(verger.part(slot).getX() - 24) < 10)
                    lowest = Math.min(lowest, verger.part(slot).getY() - FLAT_FEET);
            return lowest;
        });
        System.out.printf("Verger lies %.1f over the floor between its piers%n", low);
        expect(low < 1.5, "It should lie along the floor between them, it is " + low + " up");
        int middle = server.computeOnServer(minecraft ->
        {
            var verger = first(minecraft, KeeperContent.VERGER);
            int best = 0;
            for (int slot = 1; slot < JOINTS; slot++)
                if (Math.abs(verger.part(slot).getX() - 24) < Math.abs(verger.part(best).getX() - 24))
                    best = slot;
            return best;
        });
        context.waitTicks(15);
        float whole = ask(server, Verger::getHealth);
        server.runOnServer(minecraft -> first(minecraft, KeeperContent.VERGER).part(middle).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 20));
        float told = whole - ask(server, Verger::getHealth);
        expect(told > 18, "Stretched, its plates should let a blow through, 20 told " + told);

        waitFor(context, server, 900, "It should come over to the second pier", minecraft -> Math.abs(first(minecraft, KeeperContent.VERGER).getX() - PIERS_APART) < 0.01);
        for (int slot = 0; slot < JOINTS; slot++)
        {
            int n = slot;
            var at = ask(server, verger -> verger.part(n).position());
            expect(Math.hypot(at.x - PIERS_APART, at.z) < STRIKE_REACH + 2, "All of it should have come over, joint " + slot + " is at " + at);
        }
    }

    private static int shardsHeld(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD);
    }

    private static void shards(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        survive(context, server, 14, -20);
        server.runCommand("give @a voidheart:warp_shard 1");
        waitForPhase(context, server, 40, Phase.WATCH);
        context.waitTicks(80);
        shootFrom(context, server, "watching", over(16, 3, -12), over(3, 9, -5));
        tp(server, 13, FLAT_FEET, 0);
        tell(server, verger -> verger.setOn(player(verger.level().getServer())));
        waitFor(context, server, 600, "It should take the shard", minecraft ->
        {
            if (first(minecraft, KeeperContent.VERGER).phase() == Phase.HUNT)
                player(minecraft).teleportTo(13, FLAT_FEET, 0);
            return shardsHeld(minecraft) == 0;
        });
        server.runCommand("gamemode creative @a");
        waitForPhase(context, server, 80, Phase.TEND);
        tell(server, verger -> verger.hurtServer((ServerLevel) verger.level(), verger.damageSources().genericKill(), Float.MAX_VALUE));
        context.waitTicks(25);
        shootFrom(context, server, "falling", over(20, 6, 20), over(0, 13, 0));
        context.waitTicks(Verger.DEATH_TICKS);
        boolean dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, player(minecraft).getBoundingBox().inflate(100)).stream()
                .anyMatch(item -> item.getItem().is(VoidHeartItems.WARP_SHARD)) || shardsHeld(minecraft) > 0);
        expect(dropped, "It should give back the shard it took as it falls");
        waitFor(context, server, 80, "Its limbs should go with it", minecraft -> minecraft.overworld().getEntities(KeeperContent.PART, part -> true).isEmpty());
        server.runCommand("clear @a");
    }

    private static void salt(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        server.runCommand("fill 9 " + FLAT_FEET + " -4 17 " + FLAT_FEET + " 4 voidheart:salt_ward");
        survive(context, server, 13, 0);
        for (int tick = 0; tick < 200; tick++)
        {
            tell(server, verger -> verger.setOn(player(verger.level().getServer())));
            context.waitTick();
            expect(ask(server, Verger::phase) != Phase.STRIKE, "It should not come down on salt");
        }
        server.runCommand("gamemode creative @a");
        server.runCommand("fill 9 " + FLAT_FEET + " -4 17 " + FLAT_FEET + " 4 air");
    }

    private static void sinks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server);
        tpFlying(server, 24, FLAT_FEET + 6, 24);
        expect(ask(server, verger -> verger.sinkToward(over(PIERS_APART + 4, 0, 0))), "It should find the other pier to rise on");
        context.waitTicks(SINK_TICKS / 2);
        shootFrom(context, server, "sinking", over(20, 6, 20), over(0, 13, 0));
        waitForPhase(context, server, SINK_TICKS, Phase.RISE);
        expect(ask(server, Verger::getX) == PIERS_APART, "It should rise on the other pier");
        waitForPhase(context, server, RISE_TICKS + 10, Phase.TEND);
        clearScene(server);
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
        server.runCommand("execute as @a at @s run voidheart palatine keeper verger");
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
        waitFor(context, server, 200, "One should hold its pier", minecraft -> !near(minecraft).isEmpty());
        context.waitTicks(20);
        double[][] looks = { { 18, 3, 16 }, { -20, 8, 14 }, { 34, 4, -10 } };
        for (int look = 0; look < looks.length; look++)
        {
            var from = looks[look];
            var pose = server.computeOnServer(minecraft ->
            {
                var verger = near(minecraft).getFirst();
                return aimedPose(verger.getX() + from[0], verger.getY() + from[1], verger.getZ() + from[2], verger.getX(), verger.getY() + 13, verger.getZ());
            });
            server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run gamemode spectator @a");
            server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a " + pose);
            context.waitTicks(20);
            shoot(context, "halls-" + look);
            expectClient(context, "Its dark should lie on the halls' lines", minecraft -> BreathPass.shading());
        }
        server.runCommand("effect give @a minecraft:night_vision 60 0 true");
        context.waitTicks(10);
        shoot(context, "halls-lit");
        boolean crosses = server.computeOnServer(minecraft ->
        {
            var verger = near(minecraft).getFirst();
            return verger.crossToward(verger.position(), true);
        });
        expect(crosses, "It should have a way over to another pier from its post");
        server.runCommand("effect clear @a");
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine leave");
        context.waitTicks(20);
    }

    private static List<Verger> near(MinecraftServer minecraft)
    {
        return player(minecraft).level().getEntitiesOfClass(Verger.class, player(minecraft).getBoundingBox().inflate(96), Verger::isAlive);
    }
}
