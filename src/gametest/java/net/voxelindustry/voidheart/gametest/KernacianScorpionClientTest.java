package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Kernacian Scorpion in a real client: its looks by day, at night, empty and on a wall, then driven with the keys: walked and run, up and down a flight,
 * up a wall and over its top, leaping, taking its rider's blows out of its charge once each, and letting them off as it runs out; then in the palatine halls.
 */
public class KernacianScorpionClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int WALL_HIGH = 14, WALL_Z = 12;
    private static final int STEPS = 8;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                looks(context, server);
                paces(context, server);
                flight(context, server);
                climbs(context, server);
                pounces(context, server);
                blows(context, server);
                halls(context, world, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keySprint);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("scorpion-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    /** One alone on open ground, pointing south. */
    static void stand(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runCommand("ride @p dismount");
        clearScene(server);
        clearArea(server, 0);
        server.runCommand("fill -20 " + (FLAT_FEET + 9) + " -20 20 " + (FLAT_FEET + 24) + " 20 air");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var scorpion = ScorpionContent.SCORPION.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            scorpion.snapTo(x, FLAT_FEET, z, 0, 0);
            minecraft.overworld().addFreshEntity(scorpion);
        });
        context.waitTicks(15);
    }

    static <T> T ask(TestServerContext server, Function<KernacianScorpion, T> question)
    {
        return server.computeOnServer(minecraft -> question.apply(first(minecraft, ScorpionContent.SCORPION)));
    }

    static void tell(TestServerContext server, Consumer<KernacianScorpion> order)
    {
        server.runOnServer(minecraft -> order.accept(first(minecraft, ScorpionContent.SCORPION)));
    }

    /** Boards it as a player does, by using it, then looks a way. */
    static void board(ClientGameTestContext context, TestServerContext server, float yaw, float pitch)
    {
        server.runCommand("gamemode survival @a");
        var at = ask(server, KernacianScorpion::position);
        aimCamera(server, at.x - 3.6, at.y, at.z, at.x, at.y + 1, at.z);
        context.waitTicks(5);
        rightClick(context);
        waitFor(context, server, 20, "Using it should seat its rider", minecraft -> player(minecraft).getVehicle() instanceof KernacianScorpion);
        look(context, yaw, pitch);
        context.waitTicks(5);
    }

    static void look(ClientGameTestContext context, float yaw, float pitch)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.player.setYRot(yaw);
            minecraft.player.setXRot(pitch);
        });
    }

    static void camera(ClientGameTestContext context, CameraType type)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(type));
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        double y = FLAT_FEET;
        aimFrom(context, server, 8, y + 2.2, 6, 0, y + 2, 0);
        shoot(context, "kneeling");
        // One stands up only while ridden
        board(context, server, 0, 0);
        context.waitTicks(15);
        camera(context, CameraType.THIRD_PERSON_BACK);
        context.waitTicks(3);
        shoot(context, "ridden-back");
        camera(context, CameraType.THIRD_PERSON_FRONT);
        context.waitTicks(3);
        shoot(context, "ridden-front");
        look(context, 60, 5);
        context.waitTicks(1);
        shoot(context, "ridden-turning");
        camera(context, CameraType.FIRST_PERSON);
        look(context, 0, 0);
        context.waitTicks(20);
        shoot(context, "seat");

        server.runCommand("ride @p dismount");
        server.runCommand("gamemode creative @a");
        stand(context, server, 0, 0);
        aimFrom(context, server, 9, y + 1, 0.5, 0, y + 2.2, -0.5);
        shoot(context, "side");
        aimFrom(context, server, 2, y + 0.5, 8.5, 0, y + 2, 0);
        shoot(context, "front");
        aimFrom(context, server, -5, y + 2, -9, 0, y + 2.4, 0);
        shoot(context, "back");
        aimFrom(context, server, 4, y + 8, 5, 0, y + 1, 0);
        shoot(context, "above");
        aimFrom(context, server, 1.5, y + 2, 4.6, 0, y + 1.2, 1.5);
        shoot(context, "head");
        server.runCommand("time set midnight");
        aimFrom(context, server, 7, y + 1.5, 6, 0, y + 2, 0);
        shoot(context, "night");
        tell(server, scorpion -> scorpion.setCharge(CAPACITY / 10));
        context.waitTicks(5);
        shoot(context, "night-low");
        tell(server, scorpion -> scorpion.setCharge(0));
        context.waitTicks(5);
        shoot(context, "night-empty");
        server.runCommand("time set noon");
    }

    private static double driven(ClientGameTestContext context, TestServerContext server, int ticks)
    {
        var from = ask(server, KernacianScorpion::position);
        context.waitTicks(ticks);
        return ask(server, KernacianScorpion::position).subtract(from).horizontalDistance() / ticks * 20;
    }

    private static void paces(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, -18);
        board(context, server, 0, 10);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(20);
        double walk = driven(context, server, 40);
        context.getInput().holdKey(options -> options.keySprint);
        context.waitTicks(20);
        int before = ask(server, KernacianScorpion::charge);
        double run = driven(context, server, 40);
        int paid = before - ask(server, KernacianScorpion::charge);
        camera(context, CameraType.THIRD_PERSON_BACK);
        context.waitTicks(3);
        shoot(context, "running");
        camera(context, CameraType.FIRST_PERSON);
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        System.out.printf("Scorpion walks %.2f and runs %.2f blocks a second, %d charge for 2 s of it%n", walk, run, paid);
        expect(walk > 3.8 && walk < 5.2, "It should walk about 4.5 blocks a second, not " + walk);
        expect(run > 9 && run < 11, "It should run about 10 blocks a second, not " + run);
        expect(paid > 0, "Running should cost charge");
        server.runCommand("ride @p dismount");
    }

    /** Up a flight of whole blocks and back down it, without falling off a single tread. */
    private static void flight(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, -6);
        for (int step = 0; step < STEPS; step++)
            server.runCommand("fill -4 " + FLAT_FEET + " " + step + " 4 " + (FLAT_FEET + step) + " " + step + " deepslate_tiles");
        server.runCommand("fill -4 " + FLAT_FEET + " " + STEPS + " 4 " + (FLAT_FEET + STEPS - 1) + " 20 deepslate_tiles");
        board(context, server, 0, 10);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 40, "It should come onto the flight", minecraft -> first(minecraft, ScorpionContent.SCORPION).getY() > FLAT_FEET + 3);
        camera(context, CameraType.THIRD_PERSON_BACK);
        context.waitTicks(1);
        shoot(context, "flight");
        camera(context, CameraType.FIRST_PERSON);
        waitFor(context, server, 80, "It should walk up the flight", minecraft -> first(minecraft, ScorpionContent.SCORPION).getY() >= FLAT_FEET + STEPS - 0.01);
        context.waitTicks(10);
        context.getInput().releaseKey(options -> options.keyUp);
        look(context, 180, 10);
        context.waitTicks(25);
        context.getInput().holdKey(options -> options.keyUp);
        int aloft = 0;
        for (int tick = 0; tick < 100 && ask(server, KernacianScorpion::getY) > FLAT_FEET + 0.01; tick++)
        {
            context.waitTick();
            if (!context.computeOnClient(minecraft -> minecraft.player.getVehicle().onGround()))
                aloft++;
        }
        context.getInput().releaseKey(options -> options.keyUp);
        System.out.println("Scorpion came down the flight with " + aloft + " ticks off the ground");
        expect(ask(server, KernacianScorpion::getY) < FLAT_FEET + 0.01, "It should walk back down the flight");
        expect(aloft < 6, "It should keep its feet on the flight going down, it was off it " + aloft + " ticks");
        server.runCommand("ride @p dismount");
    }

    private static void climbs(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 6);
        server.runCommand("fill -10 " + FLAT_FEET + " " + WALL_Z + " 10 " + (FLAT_FEET + WALL_HIGH - 1) + " " + (WALL_Z + 8) + " polished_blackstone_bricks");
        board(context, server, 0, 0);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 80, () -> "Driven at a wall it should take to it, it is at " + ask(server, KernacianScorpion::position),
                minecraft -> first(minecraft, ScorpionContent.SCORPION).wall() == Direction.SOUTH);
        waitFor(context, server, 60, "It should climb", minecraft -> first(minecraft, ScorpionContent.SCORPION).getY() > FLAT_FEET + 4);
        context.getInput().releaseKey(options -> options.keyUp);
        double held = ask(server, KernacianScorpion::getY);
        context.waitTicks(20);
        expect(Math.abs(ask(server, KernacianScorpion::getY) - held) < 0.6, "Let be, it should hold where it is, it went from " + held + " to " + ask(server, KernacianScorpion::getY));
        shoot(context, "wall-seat");
        camera(context, CameraType.THIRD_PERSON_BACK);
        look(context, 60, 10);
        context.waitTicks(3);
        shoot(context, "wall-back");
        look(context, -80, 0);
        context.waitTicks(3);
        shoot(context, "wall-side");
        look(context, 90, 0);
        context.waitTicks(3);
        shoot(context, "wall-feet");
        // Along it, to the west
        context.getInput().holdKey(options -> options.keyUp);
        look(context, 90, 0);
        var before = ask(server, KernacianScorpion::position);
        context.waitTicks(12);
        shoot(context, "wall-along");
        var after = ask(server, KernacianScorpion::position);
        expect(before.x - after.x > 1.5 && Math.abs(after.y - before.y) < 0.8, "Looking along the wall it should go along it, from " + before + " to " + after);
        camera(context, CameraType.FIRST_PERSON);
        look(context, 0, -20);
        waitFor(context, server, 120, () -> "It should come over the top, it is at " + ask(server, KernacianScorpion::position), minecraft ->
        {
            var scorpion = first(minecraft, ScorpionContent.SCORPION);
            return scorpion.wall() == null && scorpion.onGround() && scorpion.getY() >= FLAT_FEET + WALL_HIGH - 0.01;
        });
        context.getInput().releaseKey(options -> options.keyUp);
        server.runCommand("ride @p dismount");
    }

    private static void pounces(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, -16);
        board(context, server, 0, 0);
        int before = ask(server, KernacianScorpion::charge);
        var from = ask(server, KernacianScorpion::position);
        context.getInput().holdKeyFor(options -> options.keyJump, 2);
        double highest = 0;
        for (int tick = 0; tick < 40; tick++)
        {
            context.waitTick();
            if (tick == 6)
            {
                camera(context, CameraType.THIRD_PERSON_BACK);
                context.waitTick();
                shoot(context, "pounce");
                camera(context, CameraType.FIRST_PERSON);
                expect(!ask(server, KernacianScorpion::isFlyingVehicle), "A hop should be nothing to whatever minds flyers");
            }
            highest = Math.max(highest, ask(server, KernacianScorpion::getY) - FLAT_FEET);
        }
        var gone = ask(server, KernacianScorpion::position).subtract(from);
        System.out.printf("Scorpion leapt %.1f blocks, %.1f high%n", gone.horizontalDistance(), highest);
        expect(gone.z > 8, "It should leap where its driver looks, it went " + gone);
        expect(highest > 1.2, "It should leave the ground, it rose " + highest);
        expect(!ask(server, KernacianScorpion::isFlyingVehicle), "Down again, it should no longer be flying");
        int paid = before - ask(server, KernacianScorpion::charge);
        expect(paid >= POUNCE_COST && paid < POUNCE_COST * 2, "It should be paid for once, it took " + paid);
        server.runCommand("ride @p dismount");
    }

    private static void blows(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        board(context, server, 0, 0);
        server.runOnServer(GameTestKit::heal);
        server.runCommand("summon minecraft:zombie 6 " + FLAT_FEET + " 0 {NoAI:1b}");
        int before = ask(server, KernacianScorpion::charge);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var foe = first(minecraft, net.minecraft.world.entity.EntityTypes.ZOMBIE);
            var source = level.damageSources().mobAttack(foe);
            player(minecraft).hurtServer(level, source, 15);
            first(minecraft, ScorpionContent.SCORPION).hurtServer(level, source, 15);
        });
        int paid = before - ask(server, KernacianScorpion::charge);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() == player(minecraft).getMaxHealth()), "Its rider should be spared a blow");
        expect(paid == 15 * BLOW_COST, "One blow on both should be paid once, it took " + paid);

        tell(server, scorpion -> scorpion.setCharge(0));
        waitFor(context, server, 10, "Out of charge it should let its rider off", minecraft -> player(minecraft).getVehicle() == null);
        var at = ask(server, KernacianScorpion::position);
        aimCamera(server, at.x - 3.6, at.y, at.z, at.x, at.y + 1, at.z);
        context.waitTicks(5);
        rightClick(context);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> player(minecraft).getVehicle() == null), "Nobody should ride one that is empty");
        server.runCommand("gamemode creative @a");
        clearScene(server);
    }

    /** On a threshold's dais, where whoever enters the halls first stands, ridden down it toward the Seat. */
    private static void halls(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 2400);
        server.runCommand("execute as @a at @s run voidheart scorpion spawn");
        context.waitTicks(20);
        var pose = server.computeOnServer(minecraft ->
        {
            var scorpion = inHalls(minecraft);
            var ahead = Vec3.directionFromRotation(0, scorpion.getYRot());
            var from = scorpion.position().add(ahead.scale(6)).add(ahead.cross(new Vec3(0, 1, 0)).scale(6));
            return aimedPose(from.x, from.y + 1, from.z, scorpion.getX(), scorpion.getY() + 2, scorpion.getZ());
        });
        server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run gamemode spectator @a");
        server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a " + pose);
        context.waitTicks(10);
        shoot(context, "halls");
        server.runCommand("gamemode survival @a");
        expect(server.computeOnServer(minecraft -> player(minecraft).startRiding(inHalls(minecraft))), "It should be ridden in the halls");
        float yaw = server.computeOnServer(minecraft -> inHalls(minecraft).getYRot());
        look(context, yaw, 8);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(30);
        camera(context, CameraType.THIRD_PERSON_BACK);
        context.waitTicks(2);
        shoot(context, "halls-ridden");
        context.getInput().releaseKey(options -> options.keyUp);
        camera(context, CameraType.FIRST_PERSON);
        server.runCommand("ride @p dismount");
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine leave");
        context.waitTicks(20);
    }

    private static KernacianScorpion inHalls(MinecraftServer minecraft)
    {
        return player(minecraft).level().getEntitiesOfClass(KernacianScorpion.class, player(minecraft).getBoundingBox().inflate(64)).getFirst();
    }
}
