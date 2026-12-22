package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.palatine.BreathPass;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer.Phase;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerGait;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerPall;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Pallbearer in a real client: walking its procession over open ground, passing whoever creeps by, stopping at a noise and hunting at the next, its
 * claw marked, slammed and raked, a leg broken and its mask struck, a warp shard watched, taken and dropped, salt keeping its claws off, sinking through
 * the ground, its pall smothering who stands under it, and one standing at its post in the palatine halls, darkening their lines.
 */
public class PallbearerClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int WALK_TICKS = 160;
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
            context.waitTicks(20);
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                looks(context, server);
                walks(context, server);
                hears(context, server);
                kneels(context, server);
                shards(context, server);
                salt(context, server);
                sinks(context, server);
                pall(context, server);
                posted(context, world, server);
            }
            finally
            {
                server.runCommand("effect clear @a");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("pallbearer-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    /** One alone in the flat world, facing south, once its limbs are made. */
    private static void stand(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(KeeperContent.PALLBEARER, bearer -> true).forEach(Pallbearer::discard));
        clearScene(server);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var bearer = KeeperContent.PALLBEARER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            bearer.snapTo(x, FLAT_FEET, z, 0, 0);
            bearer.setYHeadRot(0);
            bearer.setYBodyRot(0);
            bearer.setHome(BlockPos.containing(x, FLAT_FEET, z));
            level.addFreshEntity(bearer);
        });
        context.waitTicks(10);
    }

    private static <T> T ask(TestServerContext server, Function<Pallbearer, T> question)
    {
        return server.computeOnServer(minecraft -> question.apply(first(minecraft, KeeperContent.PALLBEARER)));
    }

    private static void tell(TestServerContext server, Consumer<Pallbearer> order)
    {
        server.runOnServer(minecraft -> order.accept(first(minecraft, KeeperContent.PALLBEARER)));
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, int ticks, Phase... wanted)
    {
        waitFor(context, server, ticks, () -> "It should come to " + Arrays.toString(wanted) + ", it is at " + ask(server, Pallbearer::phase),
                minecraft -> List.of(wanted).contains(first(minecraft, KeeperContent.PALLBEARER).phase()));
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        context.waitTicks(20);
        server.runCommand("tick freeze");
        var at = ask(server, Pallbearer::position);
        double x = at.x, y = FLAT_FEET, z = at.z;
        aimFrom(context, server, x + 32, y + 3, z + 4, x, y + 8, z);
        shoot(context, "side");
        aimFrom(context, server, x + 10, y + 1, z + 30, x, y + 9, z);
        shoot(context, "front");
        aimFrom(context, server, x - 14, y + 2, z - 28, x, y + 9, z);
        shoot(context, "back");
        aimFrom(context, server, x + 2, y, z + 6, x, y + 13, z);
        shoot(context, "under");
        aimFrom(context, server, x + 16, y + 26, z + 18, x, y + 10, z);
        shoot(context, "above");
        aimFrom(context, server, x + 3, y + 6, z + 24, x, y + 8.5, z + 15);
        shoot(context, "mask");
        server.runCommand("time set midnight");
        aimFrom(context, server, x + 14, y, z + 26, x, y + 9, z);
        shoot(context, "night");
        server.runCommand("time set noon");
        server.runCommand("tick unfreeze");
    }

    /** Its feet stand still on the ground while it goes on, and it goes the way it faces at its own pace. */
    private static void walks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        tpFlying(server, 34, FLAT_FEET + 4, 10);
        var from = ask(server, Pallbearer::position);
        var feet = new Vec3[PallbearerGait.LEGS];
        int[] planted = new int[PallbearerGait.LEGS];
        for (int tick = 0; tick < WALK_TICKS; tick++)
        {
            context.waitTick();
            for (int leg = 0; leg < feet.length; leg++)
            {
                int slot = leg;
                var foot = ask(server, bearer -> bearer.part(slot).position());
                expect(foot.y > FLAT_FEET - 0.01, "A foot sank under the ground, to " + foot);
                if (foot.y < FLAT_FEET + 0.01 && feet[leg] != null && foot.distanceTo(feet[leg]) < 1E-3)
                    planted[leg]++;
                feet[leg] = foot;
            }
            if (tick % 40 == 20)
            {
                var now = ask(server, Pallbearer::position);
                aimCamera(server, now.x + 30, FLAT_FEET + 3, now.z + 8, now.x, FLAT_FEET + 8, now.z);
                context.waitTicks(2);
                shoot(context, "walk-" + tick / 40);
            }
        }
        double gone = ask(server, Pallbearer::position).distanceTo(from);
        System.out.printf("Pallbearer walked %.1f blocks in %d ticks, its feet still for %s%n", gone, WALK_TICKS, Arrays.toString(planted));
        expect(gone > PROCESSION_SPEED * WALK_TICKS * 0.7, "It should walk on, it went " + gone + " blocks");
        for (int still : planted)
            expect(still > WALK_TICKS / 3, "Its feet should stand while it goes over them, they stood " + Arrays.toString(planted) + " ticks of " + WALK_TICKS);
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

    private static void hears(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        server.runCommand("gamemode survival @a");
        context.getInput().holdKey(options -> options.keyShift);
        survive(context, server, 14, 12);
        // The fall from where it last flew may have been heard
        waitForPhase(context, server, 400, Phase.PROCESSION);
        context.getInput().holdKeyFor(options -> options.keyUp, 40);
        expect(ask(server, Pallbearer::phase) == Phase.PROCESSION, "Whoever creeps by should be let be, it is at " + ask(server, Pallbearer::phase));

        context.getInput().releaseKey(options -> options.keyShift);
        context.getInput().holdKeyFor(options -> options.keyUp, 16);
        waitForPhase(context, server, 10, Phase.LISTEN);
        shootFrom(context, server, "listen", 18, 4, 22);
        waitForPhase(context, server, LISTEN_TICKS + 20, Phase.PROCESSION);

        survive(context, server, ask(server, Pallbearer::getX) + 10, ask(server, Pallbearer::getZ) + 10);
        context.getInput().holdKey(options -> options.keyUp);
        waitForPhase(context, server, 40, Phase.LISTEN);
        waitForPhase(context, server, LISTEN_GRACE + 40, Phase.HUNT, Phase.STRIKE);
        context.getInput().releaseKey(options -> options.keyUp);
        server.runOnServer(GameTestKit::heal);
        waitForPhase(context, server, 200, Phase.STRIKE);
        float before = health(server);
        context.waitTicks(WINDUP_TICKS / 2);
        expect(health(server) == before, "A claw still raised should hurt no one");
        server.runCommand("tick freeze");
        shootFrom(context, server, "claw-raised", 20, 5, 24);
        server.runCommand("tick unfreeze");
        // Whoever stands where it heard them is under it as it falls, the shot having left them there
        waitForPhase(context, server, 80, Phase.HUNT, Phase.PROCESSION);
        float lost = before - health(server);
        System.out.println("Pallbearer claw took " + lost);
        expect(lost > 0, "Its claw should land on whoever stayed where it heard them");

        // Its marks can be stepped out of
        server.runCommand("gamemode creative @a");
        stand(context, server, 0, 0);
        survive(context, server, 9, 14);
        var mark = new Vec3(9, FLAT_FEET, 14);
        tell(server, bearer -> bearer.setOn(mark));
        waitForPhase(context, server, 200, Phase.STRIKE);
        tp(server, 30, FLAT_FEET, 40);
        before = health(server);
        context.waitTicks(WINDUP_TICKS + SLAM_TICKS + 2);
        server.runCommand("gamemode spectator @a");
        server.runCommand("tick freeze");
        shootFrom(context, server, "claw-down", 22, 6, 26);
        server.runCommand("tick unfreeze");
        context.waitTicks(HOLD_TICKS + RAKE_TICKS);
        expect(health(server) == before, "Whoever left its mark should be missed");
        server.runCommand("gamemode creative @a");
    }

    /** A capture from beside it, the player put back where they stood after. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, double east, double up, double south)
    {
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        server.runCommand("gamemode spectator @a");
        var at = ask(server, Pallbearer::position);
        aimFrom(context, server, at.x + east, FLAT_FEET + up, at.z + south, at.x, FLAT_FEET + 7, at.z);
        shoot(context, name);
        tp(server, stood.x, stood.y, stood.z);
        server.runCommand("gamemode " + mode + " @a");
    }

    private static void kneels(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        tpFlying(server, 24, FLAT_FEET + 4, 20);
        double high = ask(server, bearer -> bearer.part(Pallbearer.MASK).getY());
        float whole = ask(server, Pallbearer::getHealth);
        server.runOnServer(minecraft ->
        {
            var bearer = first(minecraft, KeeperContent.PALLBEARER);
            bearer.part(0).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), LEG_HEALTH + 1);
        });
        expect(ask(server, Pallbearer::phase) == Phase.KNEEL, "A broken leg should bring it to its knees");
        float legged = ask(server, Pallbearer::getHealth);
        expect(whole - legged < LEG_HEALTH, "A leg should spare the body most of a blow, it took " + (whole - legged));
        context.waitTicks(50);
        double low = ask(server, bearer -> bearer.part(Pallbearer.MASK).getY());
        System.out.printf("Pallbearer mask from %.1f to %.1f over the ground%n", high - FLAT_FEET, low - FLAT_FEET);
        expect(low - FLAT_FEET < 2.5, "Kneeling its mask should be within reach, it is " + (low - FLAT_FEET) + " up");
        server.runCommand("tick freeze");
        shootFrom(context, server, "kneeling", 24, 3, 24);
        shootFrom(context, server, "kneeling-front", 4, 1, 28);
        server.runCommand("tick unfreeze");
        server.runOnServer(minecraft ->
        {
            var bearer = first(minecraft, KeeperContent.PALLBEARER);
            bearer.part(Pallbearer.MASK).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 20);
        });
        float struck = legged - ask(server, Pallbearer::getHealth);
        expect(struck > 40, "Its mask should take a blow hard as it kneels, 20 told " + struck);
        waitForPhase(context, server, KNEEL_TICKS + 20, Phase.PROCESSION, Phase.HUNT);
    }

    private static int shardsHeld(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD);
    }

    private static void shards(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        context.getInput().holdKey(options -> options.keyShift);
        survive(context, server, 12, 16);
        waitForPhase(context, server, 400, Phase.PROCESSION);
        server.runCommand("give @a voidheart:warp_shard 1");
        waitForPhase(context, server, 40, Phase.WATCH);
        var stopped = ask(server, Pallbearer::position);
        context.waitTicks(40);
        expect(ask(server, Pallbearer::position).distanceTo(stopped) < 0.01, "It should stand while it watches a shard's bearer");
        server.runCommand("tick freeze");
        shootFrom(context, server, "watching", 14, 3, 24);
        server.runCommand("tick unfreeze");

        tell(server, bearer -> bearer.setOn(player(bearer.level().getServer()).position()));
        waitFor(context, server, 300, "Its claw should take the shard", minecraft -> shardsHeld(minecraft) == 0);
        waitForPhase(context, server, 80, Phase.PROCESSION);
        context.getInput().releaseKey(options -> options.keyShift);
        server.runCommand("gamemode creative @a");
        tell(server, bearer -> bearer.hurtServer((net.minecraft.server.level.ServerLevel) bearer.level(), bearer.damageSources().genericKill(), Float.MAX_VALUE));
        context.waitTicks(20);
        server.runCommand("tick freeze");
        var fell = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Pallbearer.class, player(minecraft).getBoundingBox().inflate(100)).getFirst().position());
        aimFrom(context, server, fell.x + 24, FLAT_FEET + 4, fell.z + 20, fell.x, FLAT_FEET + 5, fell.z);
        shoot(context, "falling");
        server.runCommand("tick unfreeze");
        context.waitTicks(Pallbearer.DEATH_TICKS);
        boolean dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, player(minecraft).getBoundingBox().inflate(100)).stream()
                .anyMatch(item -> item.getItem().is(VoidHeartItems.WARP_SHARD)) || shardsHeld(minecraft) > 0);
        expect(dropped, "It should give back the shard it took as it falls");
        waitFor(context, server, 80, "Its limbs should go with it", minecraft -> minecraft.overworld().getEntities(KeeperContent.PART, part -> true).isEmpty());
        server.runCommand("clear @a");
    }

    private static void salt(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        context.getInput().holdKey(options -> options.keyShift);
        server.runCommand("fill 2 " + FLAT_FEET + " 2 20 " + FLAT_FEET + " 20 voidheart:salt_ward");
        survive(context, server, 11, 11);
        for (int tick = 0; tick < 120; tick++)
        {
            if (tick % 20 == 0)
                tell(server, bearer -> bearer.setOn(player(bearer.level().getServer()).position()));
            context.waitTick();
            expect(ask(server, Pallbearer::phase) != Phase.STRIKE, "It should set no claw on salt");
        }
        server.runCommand("gamemode creative @a");
        server.runCommand("fill 2 " + FLAT_FEET + " 2 20 " + FLAT_FEET + " 20 air");
        context.getInput().releaseKey(options -> options.keyShift);
    }

    private static void sinks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        tpFlying(server, 26, FLAT_FEET + 4, 24);
        var place = new Vec3(0, FLAT_FEET, 50);
        expect(ask(server, bearer -> bearer.sinkToward(place)), "It should find room to rise on open ground");
        context.waitTicks(SINK_TICKS / 2);
        server.runCommand("tick freeze");
        shootFrom(context, server, "sinking", 24, 4, 22);
        server.runCommand("tick unfreeze");
        waitForPhase(context, server, SINK_TICKS, Phase.RISE);
        double off = ask(server, bearer -> bearer.position().distanceTo(place));
        expect(off < 25, "It should rise by where it was going, it rose " + off + " blocks off");
        waitForPhase(context, server, RISE_TICKS + 10, Phase.PROCESSION);
    }

    private static void pall(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        context.getInput().holdKey(options -> options.keyShift);
        var under = ask(server, Pallbearer::position);
        survive(context, server, under.x, under.z + 2);
        waitFor(context, server, 30, "Its pall should smother who stands under it",
                minecraft -> player(minecraft).hasEffect(MobEffects.DARKNESS) && PallbearerPall.withholdsHealing(player(minecraft)));
        tp(server, under.x + 40, FLAT_FEET, under.z);
        waitFor(context, server, 40, "Out from under its pall they should heal again", minecraft -> !PallbearerPall.withholdsHealing(player(minecraft)));
        context.getInput().releaseKey(options -> options.keyShift);
        server.runCommand("gamemode creative @a");
        clearScene(server);
    }

    private static void posted(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
        setView(context, VIEW_CHUNKS);
        try
        {
            standsAtItsPost(context, world, server);
        }
        finally
        {
            setView(context, view);
        }
    }

    private static void setView(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    private static void standsAtItsPost(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        server.runCommand("execute as @a at @s run voidheart palatine keeper pallbearer");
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
        waitFor(context, server, 200, "One should stand at its post", minecraft -> !near(minecraft).isEmpty());
        context.waitTicks(20);
        for (int look = 0; look < 3; look++)
        {
            double[] sides = { 26, -30, 8 };
            double[] ahead = { 16, 6, 34 };
            int n = look;
            server.runCommand("tick unfreeze");
            context.waitTicks(30);
            server.runCommand("tick freeze");
            var pose = server.computeOnServer(minecraft ->
            {
                var bearer = near(minecraft).getFirst();
                var at = PallbearerGait.place(bearer.getX(), bearer.getZ(), bearer.getYRot(), ahead[n], sides[n]);
                return aimedPose(at[0], bearer.getY() + 3, at[1], bearer.getX(), bearer.getY() + 9, bearer.getZ());
            });
            server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run gamemode spectator @a");
            server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a " + pose);
            context.waitTicks(10);
            shoot(context, "halls-" + look);
            expectClient(context, "Its dark should lie on the halls' lines", minecraft -> BreathPass.shading());
        }
        server.runCommand("tick unfreeze");
        server.runCommand("effect give @a minecraft:night_vision 60 0 true");
        context.waitTicks(10);
        shoot(context, "halls-lit");
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine leave");
        context.waitTicks(20);
    }

    private static List<Pallbearer> near(MinecraftServer minecraft)
    {
        return player(minecraft).level().getEntitiesOfClass(Pallbearer.class, player(minecraft).getBoundingBox().inflate(96), Pallbearer::isAlive);
    }
}
