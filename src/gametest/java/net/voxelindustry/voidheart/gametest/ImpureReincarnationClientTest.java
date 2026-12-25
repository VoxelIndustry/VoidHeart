package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.ImpureReincarnation;
import net.voxelindustry.voidheart.common.content.abomination.ReincarnationRules;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.secondheart.HeartRules;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Impure Reincarnation: with no second heart to fire, a killing blow bursts the player's nearest Medium creature within reach and stands them up out of
 * it, or beside it where it stood under a ceiling too low for them; a ready heart goes first, and a creature past reach lets them die. Entering the Underway teaches its blueprint.
 */
public class ImpureReincarnationClientTest implements FabricClientGameTest
{
    private static final double X = 0.5, Z = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule immediate_respawn true");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " -90 15");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));

            blueprintComesWithTheUnderway(context, server);
            server.runOnServer(minecraft -> knowledge(minecraft).grant(ImpureReincarnation.RESEARCH));

            creatureTakesTheDeath(context, server);
            lowCeilingSetsThemBeside(context, server);
            readyHeartGoesFirst(context, server);
            creaturePastReachLetsThePlayerDie(context, server);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        }
    }

    private static void blueprintComesWithTheUnderway(ClientGameTestContext context, TestServerContext server)
    {
        expect(server.computeOnServer(minecraft -> !knowledge(minecraft).knowsBlueprint(Blueprints.IMPURE_REINCARNATION)),
                "Impure Reincarnation should stay hidden before the Underway");
        server.runCommand("execute as @a run voidheart underway enter");
        waitFor(context, server, 400, "Entering the Underway should teach Impure Reincarnation",
                minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.IMPURE_REINCARNATION));
        server.runCommand("execute in minecraft:overworld run tp @a " + X + " " + FLAT_FEET + " " + Z + " -90 15");
        context.waitTicks(40);
    }

    private static Abomination spawnMedium(ClientGameTestContext context, TestServerContext server, double dx)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft).getLast();
            body.setStaying(true);
            body.snapTo(X + dx, FLAT_FEET, Z, 90, 0);
        });
        context.waitTicks(10);
        return server.computeOnServer(minecraft -> bodies(minecraft).getLast());
    }

    private static List<Abomination> bodies(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return player.level().getEntitiesOfClass(Abomination.class, player.getBoundingBox().inflate(64), Abomination::isAlive);
    }

    private static void creatureTakesTheDeath(ClientGameTestContext context, TestServerContext server)
    {
        spawnMedium(context, server, 8);
        Vec3 at = server.computeOnServer(minecraft -> bodies(minecraft).getLast().position());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            SecondHeart.revoke(player);
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
            expect(player.isAlive(), "Expected the creature to take the player's death");
            expect(Math.abs(player.getHealth() - player.getMaxHealth() * ReincarnationRules.HEALTH_SHARE) < 0.01,
                    "Expected the player to stand up at half health, got " + player.getHealth());
        });
        context.waitTicks(2);
        context.takeScreenshot("impure-reincarnation-burst");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.position().distanceTo(at) < 0.6, "Expected the player to stand where the creature stood, " + player.position() + " vs " + at);
            expect(bodies(minecraft).isEmpty(), "Expected the creature gone for good");
        });
        context.waitTicks(30);
        context.takeScreenshot("impure-reincarnation-after");
        server.runCommand("effect clear @a");
        server.runOnServer(minecraft -> heal(minecraft));
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " -90 15");
    }

    /** A creature lower than its player, under a ceiling with room for it alone. */
    private static void lowCeilingSetsThemBeside(ClientGameTestContext context, TestServerContext server)
    {
        int y = FLAT_FEET + 1;
        server.runCommand("fill 7 " + y + " -1 9 " + y + " 1 minecraft:stone_slab[type=top]");
        spawnMedium(context, server, 8);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var body = bodies(minecraft).getLast();
            expect(body.getBbHeight() < 1.5 && body.position().distanceTo(new Vec3(X + 8, FLAT_FEET, Z)) < 0.6, "Expected the creature under the ceiling, at " + body.position());
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
            expect(player.isAlive(), "Expected the creature to take the player's death");
            expect(player.level().noBlockCollision(player, player.getBoundingBox().deflate(0.01)), "Expected the player clear of the ceiling, at " + player.position());
            expect(player.position().distanceTo(body.position()) < 4, "Expected the player near where the creature stood, at " + player.position());
        });
        context.waitTicks(10);
        server.runCommand("fill 7 " + y + " -1 9 " + y + " 1 minecraft:air");
        server.runCommand("effect clear @a");
        server.runOnServer(minecraft -> heal(minecraft));
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " -90 15");
    }

    private static void readyHeartGoesFirst(ClientGameTestContext context, TestServerContext server)
    {
        spawnMedium(context, server, 6);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            SecondHeart.grant(player, true);
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
            expect(SecondHeart.sequence(player) != null, "Expected a ready heart to fire first");
            expect(bodies(minecraft).size() == 1, "Expected the creature spared while the heart fires");
        });
        context.waitTicks(HeartRules.SEQUENCE_TICKS + 10);
        server.runOnServer(minecraft -> SecondHeart.revoke(player(minecraft)));
    }

    private static void creaturePastReachLetsThePlayerDie(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " -90 15");
        server.runOnServer(minecraft -> bodies(minecraft).getLast().snapTo(X + ReincarnationRules.REACH + 4, FLAT_FEET, Z, 90, 0));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.hurtServer(player.level(), player.damageSources().generic(), 1000);
            expect(player.isDeadOrDying(), "Expected a creature past reach to let the player die");
        });
        waitFor(context, server, 100, "Expected the player to respawn", minecraft -> player(minecraft).isAlive());
        server.runOnServer(minecraft -> expect(bodies(minecraft).size() == 1, "Expected the creature past reach untouched"));
    }
}
