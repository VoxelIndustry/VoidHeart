package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mausoleum.Dullahan;
import net.voxelindustry.voidheart.common.content.mausoleum.MaleficentWisp;
import net.voxelindustry.voidheart.common.content.mausoleum.MausoleumBalance;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.mausoleum.MausoleumAddress;
import net.voxelindustry.voidheart.common.world.mausoleum.MausoleumPlacer;
import net.voxelindustry.voidheart.common.world.mausoleum.MausoleumPlan;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * No wisp of the Dullahan is ever out of the fight's reach for long, since nothing harms the rider while one burns: not one whose prey left the
 * mausoleum, one shut in a burial chamber, nor one let go beside a wall.
 */
public class MausoleumWispsClientTest implements FabricClientGameTest
{
    private static final int INDEX = 0;
    private static final int LOAD_TIMEOUT_TICKS = 2400;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            server.runCommand("execute as @a run voidheart mausoleum enter");
            context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension() == VoidDungeons.WORLD_KEY, LOAD_TIMEOUT_TICKS);
            waitFor(context, server, LOAD_TIMEOUT_TICKS, "The rider never showed up", minecraft -> !riders(minecraft).isEmpty());
            try
            {
                server.runCommand("effect give @a minecraft:resistance infinite 255 true");
                besideWall(context, server);
                preyGone(context, server);
                shutIn(context, server);
            } finally
            {
                server.runCommand("effect clear @a");
                server.runCommand("gamemode creative @a");
            }
        }
    }

    /** A party's wisps leave the crown into the open even with the rider against the hall's wall. */
    private static void besideWall(ClientGameTestContext context, TestServerContext server)
    {
        release(context, server, 7.8, 80.5, 7);
        server.runOnServer(minecraft ->
        {
            var wisps = wisps(minecraft);
            expect(wisps.size() == 4, "A party of seven met " + wisps.size() + " wisps");
            for (var wisp : wisps)
            {
                expect(VoidDungeons.level(minecraft).noCollision(wisp), "A wisp was let go inside the wall at " + local(wisp.position()));
                expect(wisps.stream().noneMatch(other -> other != wisp && other.position().distanceToSqr(wisp.position()) < 0.01), "Two wisps hang as one at " + local(wisp.position()));
            }
        });
    }

    /** With its prey gone to another dimension, a wisp turns on whoever is left, and putting it out bares the rider. */
    private static void preyGone(ClientGameTestContext context, TestServerContext server)
    {
        release(context, server, 24.5, 80.5, 1);
        server.runOnServer(minecraft ->
        {
            var gone = FakePlayer.get(minecraft.overworld());
            var wisp = wisps(minecraft).getFirst();
            // At the wisp's own coordinates, so that only the other level tells them gone
            gone.setPos(wisp.position());
            wisp.setTarget(gone);
            expect(wisp.getTarget() == gone, "The wisp never took the player who leaves as its prey");
        });
        waitFor(context, server, 20, "The wisp still hunts a player who left", minecraft ->
                wisps(minecraft).getFirst().getTarget() == minecraft.getPlayerList().getPlayers().getFirst());
        checkPutOut(context, server);
    }

    /** One shut in a burial chamber comes back to the crown, and putting it out bares the rider. */
    private static void shutIn(ClientGameTestContext context, TestServerContext server)
    {
        release(context, server, 24.5, 80.5, 1);
        var chamber = server.computeOnServer(minecraft ->
        {
            var room = MausoleumPlacer.plan(VoidDungeons.level(minecraft).getSeed(), INDEX).chambers().getFirst();
            var wisp = wisps(minecraft).getFirst();
            var at = origin().add(room.x() + 0.5, room.y() + 1, room.z() + 0.5);
            wisp.snapTo(at.x, at.y, at.z);
            return at;
        });
        context.waitTicks(MausoleumBalance.WISP_STRAY_TICKS / 2);
        expect(server.computeOnServer(minecraft -> !inHall(wisps(minecraft).getFirst().position())), "The wisp left the chamber at " + chamber + " by itself");
        waitFor(context, server, MausoleumBalance.WISP_STRAY_TICKS, "The wisp stayed shut in the chamber", minecraft -> inHall(wisps(minecraft).getFirst().position()));
        checkPutOut(context, server);
    }

    private static void checkPutOut(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var source = level.damageSources().playerAttack(minecraft.getPlayerList().getPlayers().getFirst());
            var rider = riders(minecraft).getFirst();
            expect(!rider.hurtServer(level, source, 5), "The rider was hurt while its wisp burned");
            wisps(minecraft).getFirst().hurtServer(level, source, 1000);
            expect(!rider.wispsBurning(), "The rider still counts the wisp put out");
            // As a share, since the blow may size the rider up for a party grown by one
            float before = rider.getHealth() / rider.getMaxHealth();
            expect(rider.hurtServer(level, source, 5) && rider.getHealth() / rider.getMaxHealth() < before, "The rider can't be hurt with its wisp put out");
        });
    }

    /** Starts the fight again with the rider at a place in the hall, the player five blocks further in, and lets its first flame go. */
    private static void release(ClientGameTestContext context, TestServerContext server, double x, double z, int party)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart mausoleum reset");
        waitFor(context, server, 40, "The mausoleum never came back to one rider", minecraft -> riders(minecraft).size() == 1 && wisps(minecraft).isEmpty());
        var feet = origin().add(x, MausoleumPlan.FLOOR_Y, z + 5);
        server.runCommand(String.format(Locale.ROOT, "execute in voidheart:dungeons run tp @a %f %f %f", feet.x, feet.y, feet.z));
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var rider = riders(minecraft).getFirst();
            var at = origin().add(x, MausoleumPlan.FLOOR_Y, z);
            rider.snapTo(at.x, at.y, at.z, 90, 0);
            rider.setYBodyRot(90);
            for (int mate = 0; mate < party; mate++)
                rider.fightParty().engage(new UUID(1, mate), level.getGameTime());
            rider.setHealth(rider.getMaxHealth() * 8 / 9);
            rider.release(level);
        });
        server.runCommand("kill @e[type=voidheart:wraith]");
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, int timeout, String failure, Predicate<MinecraftServer> condition)
    {
        for (int tick = 0; tick < timeout; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError(failure);
    }

    private static void expect(boolean condition, String failure)
    {
        if (!condition)
            throw new AssertionError(failure);
    }

    private static List<Dullahan> riders(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(Dullahan.class, bounds(), Dullahan::isAlive);
    }

    private static List<MaleficentWisp> wisps(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(MaleficentWisp.class, bounds(), MaleficentWisp::isAlive);
    }

    private static boolean inHall(Vec3 position)
    {
        var local = local(position);
        return MausoleumPlan.inHall(local.x, local.z);
    }

    private static Vec3 local(Vec3 position)
    {
        return position.subtract(origin());
    }

    private static Vec3 origin()
    {
        return Vec3.atLowerCornerOf(MausoleumAddress.origin(INDEX));
    }

    private static AABB bounds()
    {
        return new AABB(origin(), origin().add(MausoleumPlan.WIDTH, MausoleumPlan.HEIGHT, MausoleumPlan.LENGTH));
    }
}
