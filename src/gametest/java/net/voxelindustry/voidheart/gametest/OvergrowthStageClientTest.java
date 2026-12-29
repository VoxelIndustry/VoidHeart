package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.MonstranceOpening;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a bud left to its time opens on: one flower that spares its garden's planter, takes kinds and grows by them where it has room, takes some by itself
 * while nobody is near, turns on whoever strikes it unharmed, and is as it was once its level is loaded again.
 */
public class OvergrowthStageClientTest implements FabricClientGameTest
{
    private static final int CELL = FLAT_FEET;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                tpFlying(server, 0.5, CELL, 0.5);
                context.waitTicks(20);
                opens(context, server);
                takes(context, server);
                keepsUnderARoof(context, server);
                struck(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                waitForClient(context, 200, "a Monstrance isn't there again once its level is loaded", minecraft -> flower(minecraft) != null && !flower(minecraft).petals().isEmpty());
                expect(server.computeOnServer(minecraft -> flowers(minecraft) == 1), "a loaded Monstrance stands more than once");
                expectClient(context, "a loaded Monstrance opens over again", minecraft -> flower(minecraft).age(0) == MonstranceOpening.ENDS);
                expectClient(context, "a loaded Monstrance lost its petals or its size: " + told(context), minecraft -> petals(minecraft) == 6 && flower(minecraft).size(1) == 2);
                expectClient(context, "a loaded one unrolls its petals over again", minecraft -> flower(minecraft).unrolled(0, 0) == 1);
                alone(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth " + command);
    }

    private static int flowers(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(InvasionContent.MONSTRANCE, any -> true).size();
    }

    private static Monstrance standing(MinecraftServer minecraft)
    {
        return first(minecraft, InvasionContent.MONSTRANCE);
    }

    private static Monstrance flower(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof Monstrance flower)
                return flower;
        return null;
    }

    private static int petals(Minecraft minecraft)
    {
        return flower(minecraft).petals().size();
    }

    private static String told(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> petals(minecraft) + " petals at size " + flower(minecraft).size(1));
    }

    /** By itself, its time run out. */
    private static void opens(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "garden 3");
        context.waitTicks(100);
        run(server, "bud");
        context.waitTicks(10);
        run(server, "bud at 99");
        run(server, "bud free");
        expect(!server.computeOnServer(OvergrowthStageClientTest::spared), "its planter is spared before anything opened");
        waitFor(context, server, 400, "a bud past its time never opened", minecraft -> flowers(minecraft) == 1);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD, any -> true).isEmpty()), "the bud still stands beside what it opened on");
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD_HEAD, any -> true).size() == 1), "it has no heart to strike, or two");
        expect(server.computeOnServer(OvergrowthStageClientTest::spared), "its garden's planter isn't spared");
        waitForClient(context, 300, "it never finished opening", minecraft -> flower(minecraft).age(0) == MonstranceOpening.ENDS);
        expectClient(context, "it opened with petals", minecraft -> petals(minecraft) == 0);
        run(server, "bud");
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD, any -> true).isEmpty()), "a bud came up beside a Monstrance");
    }

    private static boolean spared(MinecraftServer minecraft)
    {
        return OvergrowthTruce.get(minecraft.overworld()).spares(player(minecraft).getUUID());
    }

    private static void takes(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "monstrance take minecraft:cow");
        run(server, "monstrance take minecraft:cow");
        context.waitTicks(5);
        expectClient(context, "a kind taken twice isn't one petal", minecraft -> petals(minecraft) == 1 && flower(minecraft).unrolled(0, 0) < 0.3F);
        run(server, "monstrance plant minecraft:poppy");
        run(server, "monstrance plant minecraft:fern");
        context.waitTicks(5);
        expectClient(context, "two plants made a petal", minecraft -> petals(minecraft) == 1);
        run(server, "monstrance plant minecraft:cactus");
        context.waitTicks(120);
        expectClient(context, "three plants didn't make a petal", minecraft -> petals(minecraft) == 2 && flower(minecraft).petals().get(1).plant());
        expectClient(context, "a petal is still rolled up", minecraft -> flower(minecraft).unrolled(0, 0) == 1);
        expectClient(context, "it grew before its stage did", minecraft -> flower(minecraft).size(1) == 0);
        run(server, "monstrance take minecraft:pig");
        context.waitTicks(230);
        expectClient(context, "it didn't grow with its stage", minecraft -> flower(minecraft).size(1) == 1);
    }

    /** Its next size reaches a little over ten blocks up. */
    private static void keepsUnderARoof(ClientGameTestContext context, TestServerContext server)
    {
        var spot = server.computeOnServer(minecraft -> standing(minecraft).blockPosition());
        String roof = "fill " + (spot.getX() - 5) + " " + (spot.getY() + 9) + " " + (spot.getZ() - 5) + " " + (spot.getX() + 5) + " " + (spot.getY() + 9) + " " + (spot.getZ() + 5) + " ";
        server.runCommand(roof + "minecraft:stone");
        run(server, "monstrance away 90");
        context.waitTicks(230);
        expectClient(context, "an hour and a half alone brought it " + told(context), minecraft -> petals(minecraft) == 5);
        run(server, "monstrance away 60");
        context.waitTicks(230);
        expectClient(context, "it grew into a roof: " + told(context), minecraft -> petals(minecraft) == 6 && flower(minecraft).size(1) == 1);
        server.runCommand(roof + "minecraft:oak_leaves[persistent=true]");
        context.waitTicks(230);
        expectClient(context, "it doesn't grow through leaves: " + told(context), minecraft -> flower(minecraft).size(1) == 2);
        server.runCommand(roof + "minecraft:air");
    }

    private static void struck(ClientGameTestContext context, TestServerContext server)
    {
        var foot = server.computeOnServer(minecraft -> standing(minecraft).position());
        expect(server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            var at = player.getBoundingBox().move(foot.subtract(player.position()));
            return !level.getEntityCollisions(player, at).isEmpty() && level.getEntityCollisions(player, at.move(standing(minecraft).headAt().subtract(foot))).isEmpty();
        }), "its stem lets a player through, or its flower doesn't");

        // Somewhere behind it, with one of its creatures by
        float yaw = server.computeOnServer(minecraft -> standing(minecraft).yaw(0));
        var behind = foot.add(new Vec3(0, 0, -6).yRot(-yaw * Mth.DEG_TO_RAD));
        tpFlying(server, behind.x, CELL, behind.z);
        context.waitTicks(5);
        server.runCommand("execute positioned " + (behind.x + 5) + " " + CELL + " " + behind.z + " run voidheart invasion overgrowth changeling cow");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            standing(minecraft).hurtServer(level, level.damageSources().mobAttack(zombie), 50);
        });
        expect(server.computeOnServer(OvergrowthStageClientTest::spared), "a creature's blow ended its truce with a player");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            standing(minecraft).hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 50);
        });
        expect(!server.computeOnServer(OvergrowthStageClientTest::spared), "it still spares whoever struck it");
        expect(server.computeOnServer(minecraft -> first(minecraft, EntityTypes.COW).getTarget() == player(minecraft)), "its creature didn't turn on whoever struck it");
        context.waitTicks(3);
        expectClient(context, "it doesn't flinch", minecraft -> flower(minecraft).flinch(0) < Monstrance.FLINCHES);
        server.runCommand("kill @e[type=cow]");
        server.runCommand("gamemode creative @a");
        context.waitTicks(40);
        float off = server.computeOnServer(minecraft ->
        {
            var to = player(minecraft).position().subtract(standing(minecraft).position());
            return Math.abs(Mth.wrapDegrees(standing(minecraft).yaw(0) - (float) Math.toDegrees(Math.atan2(-to.x, to.z))));
        });
        expect(off < 15, "it faces " + off + " degrees past whoever struck it");
        expect(server.computeOnServer(minecraft -> flowers(minecraft) == 1), "a blow took it down");
    }

    /** However long it is left, it comes to the Choir and no further. */
    private static void alone(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "monstrance away 6000");
        context.waitTicks(10);
        expectClient(context, "left alone for days it has " + told(context), minecraft -> petals(minecraft) == 9);
        run(server, "monstrance stage eden");
        context.waitTicks(10);
        expectClient(context, "its wheel isn't full at its last stage: " + told(context), minecraft -> petals(minecraft) == 12);
        run(server, "monstrance take minecraft:goat");
        context.waitTicks(10);
        expectClient(context, "a full wheel took another petal", minecraft -> petals(minecraft) == 12);
        run(server, "monstrance forget");
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> flowers(minecraft) == 0 && minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD_HEAD, any -> true).isEmpty()),
                "something of it is left once it is forgotten");
    }
}
