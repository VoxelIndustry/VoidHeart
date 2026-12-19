package net.voxelindustry.voidheart.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.mob.DragoonTactics;
import net.voxelindustry.voidheart.common.content.mob.KernacianDragoon;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Kernacian Dragoon against a party of four, two crowding it and two standing off: it must not kick for the whole fight, but vent the crowd off,
 * beam whoever stands off, and turn from one player to another.
 */
public class KernacianDragoonPartyClientTest implements FabricClientGameTest
{
    private static final double X = 300;
    private static final int FIGHT_TICKS = 20 * 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            context.waitTicks(20);
            context.getInput().pressKey(InputConstants.KEY_F1);
            server.runCommand("tp @a " + (X + 0.5) + " " + FLAT_FEET + " 0.5");
            context.waitTicks(20);
            clearArea(server, X);
            server.runCommand("gamemode survival @a");

            var mates = new ArrayList<UUID>();
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                // One mate crowds it beside the player, two stand off where only its beam reaches
                double[][] spots = { { X + 0.5, 2.5 }, { X + 10.5, 6.5 }, { X + 9.5, -7.5 } };
                for (int index = 0; index < spots.length; index++)
                {
                    var mate = FakePlayer.get(level, new GameProfile(UUID.nameUUIDFromBytes(("dragoon-mate-" + index).getBytes()), "mate" + index));
                    mate.setGameMode(GameType.SURVIVAL);
                    mate.snapTo(spots[index][0], FLAT_FEET, spots[index][1], 0, 0);
                    level.addFreshEntity(mate);
                    mates.add(mate.getUUID());
                }
                var dragoon = VoidHeartEntities.KERNACIAN_DRAGOON.create(level, EntitySpawnReason.COMMAND);
                dragoon.snapTo(X + 2.5, FLAT_FEET, 0.5, 90, 0);
                level.addFreshEntity(dragoon);
                for (var player : party(minecraft, mates))
                    FightParties.engage(dragoon, player);
                dragoon.setTarget(player(minecraft));
            });
            context.waitTicks(2);
            expect(server.computeOnServer(minecraft -> first(minecraft).fightParty().size()) == 4, "The dragoon should fight a party of four");

            int kicks = 0, longestKickRun = 0, run = 0, vents = 0, beams = 0;
            boolean kicking = false, venting = false, beaming = false;
            var targets = new HashSet<UUID>();
            var beamed = new HashSet<UUID>();
            for (int tick = 0; tick < FIGHT_TICKS; tick++)
            {
                var seen = server.computeOnServer(minecraft ->
                {
                    for (var player : party(minecraft, mates))
                        player.setHealth(player.getMaxHealth());
                    var dragoon = first(minecraft);
                    var target = dragoon.getTarget();
                    return new Object[] { dragoon.kickTicks() > 0, dragoon.isVenting(), dragoon.isFiring(), target == null ? null : target.getUUID(),
                            dragoon.isFiring() ? nearestTo(minecraft, mates, dragoon) : null };
                });
                boolean nowKicking = (Boolean) seen[0], nowVenting = (Boolean) seen[1], nowBeaming = (Boolean) seen[2];
                if (nowKicking && !kicking)
                {
                    kicks++;
                    longestKickRun = Math.max(longestKickRun, ++run);
                }
                if (nowVenting && !venting)
                {
                    vents++;
                    run = 0;
                }
                if (nowBeaming && !beaming)
                {
                    beams++;
                    run = 0;
                }
                if (seen[3] != null)
                    targets.add((UUID) seen[3]);
                if (seen[4] != null)
                    beamed.add((UUID) seen[4]);
                kicking = nowKicking;
                venting = nowVenting;
                beaming = nowBeaming;
                context.waitTick();
            }

            String report = "kicks " + kicks + ", longest kick run " + longestKickRun + ", vents " + vents + ", beams " + beams + ", targets " + targets.size()
                    + ", beamed " + beamed.size();
            System.out.println("DRAGOON PARTY: " + report);
            expect(longestKickRun <= DragoonTactics.KICK_STREAK, "It should be winded after " + DragoonTactics.KICK_STREAK + " kicks in a row: " + report);
            expect(vents >= 1, "It should vent the crowd off: " + report);
            expect(beams >= 2, "It should beam more than once: " + report);
            expect(targets.size() >= 3, "It should chase several of the party: " + report);
            expect(beamed.size() >= 2, "Its beam should land near more than one of the party: " + report);
            clearScene(server);
        }
    }

    private static List<ServerPlayer> party(net.minecraft.server.MinecraftServer minecraft, List<UUID> mates)
    {
        var level = minecraft.overworld();
        var players = new ArrayList<ServerPlayer>();
        players.add(player(minecraft));
        for (var id : mates)
        {
            if (level.getEntity(id) instanceof ServerPlayer mate)
                players.add(mate);
        }
        return players;
    }

    /** Whom the beam's end lies nearest. */
    private static UUID nearestTo(net.minecraft.server.MinecraftServer minecraft, List<UUID> mates, KernacianDragoon dragoon)
    {
        var end = dragoon.beamEnd();
        ServerPlayer nearest = null;
        for (var player : party(minecraft, mates))
        {
            if (nearest == null || player.getBoundingBox().getCenter().distanceTo(end) < nearest.getBoundingBox().getCenter().distanceTo(end))
                nearest = player;
        }
        return nearest.getUUID();
    }

    private static KernacianDragoon first(net.minecraft.server.MinecraftServer minecraft)
    {
        var found = minecraft.overworld().getEntities(VoidHeartEntities.KERNACIAN_DRAGOON, Entity::isAlive);
        if (found.isEmpty())
            throw new AssertionError("Expected a living dragoon");
        return found.getFirst();
    }
}
