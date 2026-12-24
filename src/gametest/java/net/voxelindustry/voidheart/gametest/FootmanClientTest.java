package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman.Phase;
import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent;
import net.voxelindustry.voidheart.common.content.palatine.footman.MaskTilt;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.footman.FootmanBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Footmen in a real client. On open ground: a company at its posts, its masks cocking at a player and bouncing back before any of them moves, standing down once
 * they are out of sight, six shutting a player in and striking as one for all their blows together, a shield stopping only those it faces, one struck with its
 * glaive up missing the volley, one alone keeping off, one slain leaving its mask, and all of them back at their posts once left. In the palatine halls: a
 * company standing where the halls post it.
 */
public class FootmanClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int LAND_TIMEOUT_TICKS = 12_000, VIEW_CHUNKS = 8, LAND_CHUNKS = 3;
    private static final float HEALTH_LEFT = 400;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamerule natural_health_regeneration false");
            server.runCommand("gamemode creative @a");
            server.runCommand("attribute @p minecraft:max_health base set " + HEALTH_LEFT);
            tpFlying(server, 0, FLAT_FEET + 6, 40);
            context.waitTicks(20);
            var saved = saveClient(context);
            int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                looks(context, server);
                standsDown(context, server);
                volley(context, server);
                shield(context, server);
                flinches(context, server);
                alone(context, server);
                slain(context, server);
                returns(context, server);
                halls(context, world, server, view);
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
        context.takeScreenshot(TestScreenshotOptions.of("footman-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    private static void setView(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    private static List<Footman> all(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(FootmanContent.FOOTMAN, Footman::isAlive).stream().map(footman -> (Footman) footman).sorted(Comparator.comparingInt(Footman::getId)).toList();
    }

    private static <T> List<T> ask(TestServerContext server, Function<Footman, T> question)
    {
        return server.computeOnServer(minecraft -> all(minecraft).stream().map(question).toList());
    }

    /** An empty field, the player far off in creative. */
    private static void clear(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("clear @a");
        clearScene(server);
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(FootmanContent.FOOTMAN, footman -> true).forEach(Footman::discard));
        server.runCommand("fill -16 " + FLAT_FEET + " -16 16 " + (FLAT_FEET + 6) + " 16 air");
        tp(server, 0.5, FLAT_FEET, 0.5);
        context.waitTicks(3);
    }

    private static void stand(MinecraftServer minecraft, double x, double z, float yaw)
    {
        var footman = spawn(minecraft, FootmanContent.FOOTMAN, x, FLAT_FEET, z);
        footman.snapTo(x, FLAT_FEET, z, yaw, 0);
        footman.setYHeadRot(yaw);
        footman.setYBodyRot(yaw);
        footman.setPost(footman.blockPosition(), yaw);
    }

    /** So many in a ring so far round the middle, facing out. */
    private static void ring(TestServerContext server, int many, double off)
    {
        server.runOnServer(minecraft ->
        {
            for (int n = 0; n < many; n++)
            {
                double angle = 2 * Math.PI * n / many + 0.3;
                stand(minecraft, 0.5 + Math.cos(angle) * off, 0.5 + Math.sin(angle) * off, (float) Math.toDegrees(angle) - 90);
            }
        });
    }

    private static void survive(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(1);
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        server.runCommand("execute as @a at @s run voidheart palatine keeper footman spawn");
        context.waitTicks(10);
        expect(ask(server, Footman::phase).equals(java.util.Collections.nCopies(10, Phase.POST)), "Ten should stand at their posts, they are at " + ask(server, Footman::phase));
        aimFrom(context, server, 0.5, FLAT_FEET, 1.5, 0.5, FLAT_FEET + 1.4, 9);
        shoot(context, "company");
        aimFrom(context, server, 0.5, FLAT_FEET, 6.5, 3.5, FLAT_FEET + 1.2, 6.5);
        shoot(context, "one-front");
        aimFrom(context, server, 6, FLAT_FEET + 1, 4, 3.5, FLAT_FEET + 1.2, 6.5);
        shoot(context, "one-back");

        // Only their masks move
        var stood = ask(server, Footman::position);
        aimFrom(context, server, 0.5, FLAT_FEET, 2.5, 0.5, FLAT_FEET + 1.4, 9, 1);
        survive(context, server);
        waitFor(context, server, 12, "They should turn their masks on whoever they see", minecraft -> all(minecraft).stream().anyMatch(footman -> footman.phase() == Phase.LOOK));
        boolean over = false;
        float past = 0;
        for (int tick = 0; tick < 80; tick++)
        {
            if (tick == 6 || tick == 16 || tick % 4 == 0 && tick >= 24 && tick <= 60)
                shoot(context, "look-" + (tick < 10 ? "0" : "") + tick);
            var first = context.computeOnClient(minecraft ->
            {
                var seen = new float[] { 0, 0 };
                for (var entity : minecraft.level.entitiesForRendering())
                    if (entity instanceof Footman footman && footman.cock() != null)
                    {
                        float rolled = footman.rolled(1) * footman.cock().side();
                        seen[0] = Math.max(seen[0], rolled);
                        seen[1] = Math.min(seen[1], rolled);
                    }
                return seen;
            });
            over |= first[0] > 38;
            past = Math.min(past, first[1]);
            // Once the first sets off it shoulders past the rest
            var moved = server.computeOnServer(minecraft -> all(minecraft).stream().filter(footman -> all(minecraft).stream().noneMatch(other -> other.phase() == Phase.HUNT)).filter(footman -> stood.stream().noneMatch(at -> at.distanceTo(footman.position()) < 0.1)).toList());
            expect(moved.isEmpty(), "Looking, none should move but its mask, " + moved + " did");
            if (ask(server, Footman::phase).stream().allMatch(phase -> phase == Phase.HUNT))
                break;
            context.waitTick();
        }
        expect(over, "Their masks should have cocked over");
        expect(past < -12, "Their masks should have swung back past straight, they went to " + past);
        expect(ask(server, Footman::phase).stream().allMatch(phase -> phase == Phase.HUNT), "All should come once their masks hang straight, they are at " + ask(server, Footman::phase));
        System.out.println("Footmen's masks swung past straight by " + past);
        context.waitTicks(12);
        shoot(context, "coming");
        context.waitTicks(20);
        server.runCommand("gamemode spectator @a");
        aimFrom(context, server, 5, FLAT_FEET + 1.2, 0, 0.5, FLAT_FEET + 1, 3, 1);
        shoot(context, "coming-side");
    }

    private static void standsDown(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        server.runOnServer(minecraft -> stand(minecraft, 0.5, 8.5, 180));
        context.waitTicks(5);
        survive(context, server);
        waitFor(context, server, 12, "It should look", minecraft -> all(minecraft).getFirst().phase() == Phase.LOOK);
        context.waitTicks(4);
        server.runCommand("fill -4 " + FLAT_FEET + " 3 4 " + (FLAT_FEET + 4) + " 3 stone");
        waitFor(context, server, 100, "Out of its sight before its mask settled, it should let them be", minecraft -> all(minecraft).getFirst().phase() == Phase.POST);
        context.waitTicks(40);
        expect(ask(server, Footman::phase).equals(List.of(Phase.POST)) && ask(server, Footman::isAtPost).equals(List.of(true)), "It should stay at its post");
    }

    /** Sets a ring of them on the player at once and waits for their glaives to go up. */
    private static void beset(ClientGameTestContext context, TestServerContext server, int many)
    {
        clear(context, server);
        ring(server, many, 5);
        context.waitTicks(5);
        survive(context, server);
        server.runOnServer(minecraft -> all(minecraft).forEach(footman -> footman.rouse(minecraft.overworld(), player(minecraft))));
    }

    private static void waitRaised(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 100, () -> "Their glaives should go up, they stand " + ask(server, footman -> String.format("%.1f %s", Math.hypot(footman.getX() - 0.5, footman.getZ() - 0.5), footman.phase())),
                minecraft -> all(minecraft).stream().anyMatch(footman -> footman.cock() != null && footman.cock().kind() == MaskTilt.Kind.BLOW && footman.isCocked()));
    }

    private static int raised(TestServerContext server)
    {
        return (int) ask(server, footman -> footman.cock() != null && footman.cock().kind() == MaskTilt.Kind.BLOW && footman.isCocked()).stream().filter(up -> up).count();
    }

    private static void volley(ClientGameTestContext context, TestServerContext server)
    {
        beset(context, server, 8);
        waitRaised(context, server);
        int raised = raised(server);
        expect(raised >= 4 && raised <= RING, "Four to six should strike at once, " + raised + " do");
        context.waitTicks(4);
        shoot(context, "raised-first");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(1);
        shoot(context, "raised");
        expect(health(server) == HEALTH_LEFT, "Nothing should have landed yet, but they are at " + health(server));
        context.waitTicks(LAND_TICKS - 5);
        shoot(context, "landing");
        context.waitTicks(3);
        float lost = HEALTH_LEFT - health(server);
        System.out.println(raised + " Footmen struck for " + lost);
        expect(Math.abs(lost - raised * DAMAGE) < 0.01, raised + " blows should land in full, " + lost + " was lost");
        context.waitTicks(REST_TICKS / 2);
        expect(health(server) == HEALTH_LEFT - lost, "All should rest between volleys");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private static void shield(ClientGameTestContext context, TestServerContext server)
    {
        beset(context, server, 6);
        server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
        context.getInput().holdKey(options -> options.keyUse);
        waitRaised(context, server);
        int raised = raised(server);
        expect(server.computeOnServer(minecraft -> player(minecraft).isBlocking()), "The shield should be up");
        context.waitTicks(LAND_TICKS + 2);
        float lost = HEALTH_LEFT - health(server);
        context.getInput().releaseKey(options -> options.keyUse);
        System.out.println(raised + " Footmen struck a shield for " + lost);
        expect(lost > 0 && lost < raised * DAMAGE, "A shield should stop those it faces and no others, " + lost + " of " + raised * DAMAGE + " was lost");
    }

    private static void flinches(ClientGameTestContext context, TestServerContext server)
    {
        beset(context, server, 5);
        waitRaised(context, server);
        int raised = raised(server);
        server.runOnServer(minecraft ->
        {
            var struck = all(minecraft).stream().filter(Footman::isCocked).findFirst().orElseThrow();
            struck.hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 4);
        });
        context.waitTicks(LAND_TICKS + 2);
        float lost = HEALTH_LEFT - health(server);
        expect(Math.abs(lost - (raised - 1) * DAMAGE) < 0.01, "One struck should miss the volley, " + lost + " was lost to " + raised);
    }

    private static void alone(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        server.runOnServer(minecraft -> stand(minecraft, 0.5, 12.5, 180));
        context.waitTicks(5);
        survive(context, server);
        server.runOnServer(minecraft -> all(minecraft).forEach(footman -> footman.rouse(minecraft.overworld(), player(minecraft))));
        context.waitTicks(ALONE_TICKS - 30);
        double off = ask(server, footman -> Math.hypot(footman.getX() - 0.5, footman.getZ() - 0.5)).getFirst();
        expect(off > ALONE_OFF - 2.5, "Alone, it should keep off, it stands " + off + " off");
        shoot(context, "alone");
        waitFor(context, server, 160, "With nobody to wait for, it should come at last", minecraft -> player(minecraft).getHealth() < HEALTH_LEFT);
    }

    private static void slain(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        server.runOnServer(minecraft -> stand(minecraft, 0.5, 4.5, 180));
        aimFrom(context, server, 0.5, FLAT_FEET, 1, 0.5, FLAT_FEET + 0.7, 4.5);
        server.runOnServer(minecraft -> all(minecraft).getFirst().hurtServer(minecraft.overworld(), player(minecraft).damageSources().genericKill(), 1000));
        for (int tick : new int[] { 4, 5, 6, 10, 30 })
        {
            context.waitTicks(tick);
            shoot(context, "slain-" + tick);
        }
        // The last of it crumbling
        context.waitTicks(DEATH_TICKS - 55 - CRUMBLE_TICKS / 2);
        shoot(context, "slain-crumbling");
        context.waitTicks(CRUMBLE_TICKS);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(FootmanContent.FOOTMAN, footman -> true).isEmpty()), "Its mask should be gone in the end");
    }

    private static void returns(ClientGameTestContext context, TestServerContext server)
    {
        beset(context, server, 4);
        context.waitTicks(30);
        expect(ask(server, Footman::isAtPost).contains(false), "They should have left their posts");
        server.runCommand("gamemode creative @a");
        waitFor(context, server, 400, () -> "Left, they should all go back to their posts and stand as they stood, " + ask(server, footman -> footman.phase() + " " + footman.position() + " for " + footman.post()),
                minecraft -> all(minecraft).stream().allMatch(footman -> footman.phase() == Phase.POST && footman.isAtPost()));
        server.runOnServer(minecraft ->
        {
            var footman = all(minecraft).getFirst();
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, minecraft.registryAccess());
            footman.saveWithoutId(output);
            var read = FootmanContent.FOOTMAN.create(minecraft.overworld(), EntitySpawnReason.LOAD);
            read.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), output.buildResult()));
            expect(footman.post() != null && footman.post().equals(read.post()), "Its post should be read back as " + footman.post() + ", not " + read.post());
        });
    }

    private static void halls(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, int view)
    {
        clear(context, server);
        setView(context, VIEW_CHUNKS);
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        server.runCommand("execute as @a at @s run voidheart palatine keeper footman");
        context.waitTicks(20);
        waitFor(context, server, LAND_TIMEOUT_TICKS, "The halls round the player should generate", minecraft ->
        {
            var player = player(minecraft);
            var level = VoidPalatine.level(minecraft);
            for (int x = -LAND_CHUNKS; x <= LAND_CHUNKS; x++)
                for (int z = -LAND_CHUNKS; z <= LAND_CHUNKS; z++)
                    if (player.level() != level || !level.hasChunk(player.chunkPosition().x() + x, player.chunkPosition().z() + z))
                        return false;
            return true;
        });
        world.getConnection().waitForChunksRender(false, 2400);
        context.waitTicks(20);
        var near = server.computeOnServer(minecraft -> VoidPalatine.level(minecraft).getEntities(FootmanContent.FOOTMAN, footman -> footman.distanceTo(player(minecraft)) < 32).stream()
                .map(footman -> footman.phase() + " " + footman.isAtPost() + " " + footman.onGround()).toList());
        System.out.println("Footmen in the halls: " + near);
        expect(near.size() >= 8 && near.stream().allMatch("POST true true"::equals), "A company should stand at its posts, there are " + near);
        shoot(context, "halls-between");
        var middle = server.computeOnServer(minecraft -> VoidPalatine.level(minecraft).getEntities(FootmanContent.FOOTMAN, footman -> footman.distanceTo(player(minecraft)) < 32).stream()
                .map(footman -> footman.position()).reduce((a, b) -> a.add(b)).orElseThrow().scale(1.0 / near.size()));
        var from = server.computeOnServer(minecraft -> player(minecraft).position());
        var back = from.subtract(middle).multiply(1, 0, 1).normalize();
        var eye = from.add(back.scale(4));
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(eye.x, eye.y + 0.5, eye.z, middle.x, middle.y + 1.2, middle.z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(2);
        shoot(context, "halls-along");
        server.runCommand("execute as @a at @s run voidheart palatine keeper footman look");
        context.waitTicks(22);
        shoot(context, "halls-look");
        server.runCommand("execute as @a run voidheart palatine leave");
        context.waitTicks(20);
    }
}
