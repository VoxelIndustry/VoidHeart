package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.mob.WardGlanceRender;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dungeons that grow with the party in them, and the elites among their mobs, on real chunks.
 */
public class DungeonPartyClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int REINFORCEMENT_TICKS = 200;
    private static final float HIT = 4;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            lookAtFlames(context, server);
            server.runCommand("execute as @a run voidheart dungeon open medium_cathedral 5");
            context.waitTicks(100);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.waitTicks(40);

            checkElitesGenerated(server);
            lookAtNearestElite(context, server);
            checkReinforcements(context, server);
            checkClearedBringsNothing(context, server);
            checkTraits(context, server);
        }
    }

    /**
     * One elite of each family in a row by day, their flames seen from the front, from the side, and with their heads turned and tilted.
     */
    private static void lookAtFlames(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("time set noon");
        server.runCommand("weather clear");
        var types = List.<net.minecraft.world.entity.EntityType<? extends Mob>>of(VoidHeartEntities.VOID_GHOUL, VoidHeartEntities.CORRUPTED_CRAB_MEDIUM,
                VoidHeartEntities.FALLEN_ADEPT, VoidHeartEntities.ARCANE_EYE, VoidHeartEntities.WRAITH_BEAST, VoidHeartEntities.MARIONETTE_DANCER);
        var row = new ArrayList<Mob>();
        var origin = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            var ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition());
            for (int i = 0; i < types.size(); i++)
            {
                var mob = types.get(i).create(level, EntitySpawnReason.COMMAND);
                mob.snapTo(ground.getX() + 0.5 + (i - 2.5) * 2.5, ground.getY() + (mob.isNoGravity() ? 1 : 0), ground.getZ() + 0.5, 180, 0);
                mob.setYHeadRot(180);
                mob.setYBodyRot(180);
                mob.setNoAi(true);
                mob.setNoGravity(true);
                EliteMobs.make(mob, EliteAffix.WARDED);
                level.addFreshEntity(mob);
                row.add(mob);
            }
            return Vec3.atBottomCenterOf(ground);
        });

        server.runCommand("execute as @a run tp @s " + origin.x + " " + (origin.y + 1.2) + " " + (origin.z - 7) + " facing " + origin.x + " " + (origin.y + 1.6) + " " + origin.z);
        context.waitTicks(60);
        context.takeScreenshot("elite-flames-front");
        server.runCommand("execute as @a run tp @s " + (origin.x + 9) + " " + (origin.y + 2) + " " + (origin.z - 1) + " facing " + origin.x + " " + (origin.y + 1.6) + " " + origin.z);
        context.waitTicks(20);
        context.takeScreenshot("elite-flames-side");

        // Heads turned aside and tipped down: the flame should stay over each brow
        server.runOnServer(minecraft ->
        {
            for (var mob : row)
            {
                mob.setYHeadRot(130);
                mob.setXRot(35);
            }
        });
        server.runCommand("execute as @a run tp @s " + origin.x + " " + (origin.y + 1.2) + " " + (origin.z - 7) + " facing " + origin.x + " " + (origin.y + 1.6) + " " + origin.z);
        context.waitTicks(20);
        context.takeScreenshot("elite-flames-turned");
        wardGlances(context, server, row, origin);
        server.runOnServer(minecraft -> row.forEach(Entity::discard));
    }

    /**
     * A blow on a warded elite glances off: shards light up where it met the ward and fall away, and the last charge shatters wider.
     */
    private static void wardGlances(ClientGameTestContext context, TestServerContext server, List<Mob> row, Vec3 origin)
    {
        server.runOnServer(minecraft -> row.forEach(mob -> mob.setXRot(0)));
        server.runCommand("execute as @a run tp @s " + (origin.x + 1.2) + " " + (origin.y + 0.4) + " " + (origin.z - 3.2) + " facing " + origin.x + " " + (origin.y + 1.2) + " " + origin.z);
        context.waitTicks(10);
        for (int hit = 0; hit < DungeonBalance.WARD_CHARGES; hit++)
        {
            boolean last = hit == DungeonBalance.WARD_CHARGES - 1;
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                for (var mob : row)
                {
                    mob.damageCooldownTime = 0;
                    mob.hurtServer((ServerLevel) mob.level(), mob.damageSources().playerAttack(player), 1);
                }
            });
            GameTestKit.waitForClient(context, 10, "the client never drew a glance off the ward", minecraft -> WardGlanceRender.active() > 0);
            if (hit == 0 || last)
            {
                String name = last ? "ward-glance-broken-" : "ward-glance-";
                context.takeScreenshot(name + "lit");
                context.waitTicks(3);
                context.takeScreenshot(name + "cracking");
                context.waitTicks(3);
                context.takeScreenshot(name + "falling");
            }
            context.waitTicks(12);
        }
        server.runOnServer(minecraft -> row.forEach(mob -> expect(mob.getHealth() == mob.getMaxHealth(), "the ward let a blow through onto " + mob)));
    }

    private static void checkElitesGenerated(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var tracked = tracked(minecraft);
            var elites = tracked.stream().filter(EliteMobs::isElite).toList();
            System.out.println("[DungeonParty] depth 5 medium cathedral holds " + tracked.size() + " loaded mobs, " + elites.size() + " elites: "
                               + elites.stream().map(mob -> mob.getType().toShortString() + "/" + EliteMobs.affix(mob).getSerializedName()).toList());
            expect(!tracked.isEmpty(), "Expected the dungeon's mobs to be tracked");
            expect(!elites.isEmpty(), "Expected elites in a depth 5 dungeon");
            for (var elite : elites)
            {
                double base = elite.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
                expect(Math.abs(elite.getMaxHealth() - base * DungeonBalance.ELITE_HEALTH) < 0.01, "An elite should have twice its health: " + elite);
                expect(elite.getHealth() == elite.getMaxHealth(), "An elite should start whole: " + elite);
            }
        });
    }

    private static void lookAtNearestElite(ClientGameTestContext context, TestServerContext server)
    {
        var at = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return tracked(minecraft).stream().filter(EliteMobs::isElite)
                    .min(java.util.Comparator.comparingDouble(mob -> mob.distanceToSqr(player)))
                    .map(Entity::position).orElse(null);
        });
        if (at == null)
            return;
        server.runCommand("execute as @a at @s run tp @s " + (at.x + 3) + " " + (at.y + 1) + " " + at.z + " facing " + at.x + " " + (at.y + 1) + " " + at.z);
        context.waitTicks(40);
        context.takeScreenshot("dungeon-elite");
        server.runCommand("execute as @a at @s run tp @s " + (at.x + 3) + " " + (at.y + 1) + " " + at.z);
    }

    private static void checkReinforcements(ClientGameTestContext context, TestServerContext server)
    {
        // Back at the entry, where the party arrives
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var address = DungeonAddress.at(player.getBlockX(), player.getBlockZ());
            var entry = VoidDungeons.entry(dungeonLevel(minecraft), address);
            player.teleportTo(entry.getX() + 0.5, entry.getY(), entry.getZ() + 0.5);
        });
        context.waitTicks(20);

        int before = server.computeOnServer(minecraft -> tracked(minecraft).size());
        int returning = server.computeOnServer(minecraft -> DungeonReinforcements.arrive(minecraft, player(minecraft).getUUID(), address(minecraft)));
        expect(returning == 0, "Whoever opened the dungeon should bring nothing coming back, brought " + returning);

        // Where each mob was first seen: mobs wander once they stand, so a newcomer is judged by where it took shape, not where it walked since
        Map<UUID, Double> firstSeen = new HashMap<>();
        server.runOnServer(minecraft -> tracked(minecraft).forEach(mob -> firstSeen.put(mob.getUUID(), -1D)));
        int brought = server.computeOnServer(minecraft -> DungeonReinforcements.arrive(minecraft, java.util.UUID.randomUUID(), address(minecraft)));
        expect(brought > 0, "A newcomer should bring reinforcements");
        for (int tick = 0; tick < REINFORCEMENT_TICKS; tick++)
        {
            context.waitTick();
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                for (var mob : tracked(minecraft))
                    firstSeen.putIfAbsent(mob.getUUID(), (double) mob.distanceTo(player));
            });
        }

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var mobs = tracked(minecraft);
            int pending = VoidDungeons.state(minecraft).pending(address(minecraft)).size();
            var party = VoidDungeons.state(minecraft).party(address(minecraft));
            System.out.println("[DungeonParty] newcomer brought " + brought + ": " + before + " -> " + mobs.size() + " loaded, " + pending + " waiting, party " + party);
            expect(mobs.size() > before, "Reinforcements should have taken shape: " + before + " -> " + mobs.size());
            expect(mobs.size() - before + pending <= brought, "No more than the wave should come");
            for (var mob : mobs)
            {
                double shapedAt = firstSeen.getOrDefault(mob.getUUID(), -1D);
                if (shapedAt >= 0)
                    expect(shapedAt >= DungeonBalance.REINFORCEMENT_CLEARANCE - 1, "A reinforcement took shape " + shapedAt + " blocks from the player: " + mob);
            }
        });
        server.runCommand("execute as @a run voidheart dungeon party");
    }

    private static void checkClearedBringsNothing(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = dungeonLevel(minecraft);
            var state = VoidDungeons.state(minecraft);
            var address = address(minecraft);
            // What has not taken shape yet is spent, as though it had been killed
            for (var pending : List.copyOf(state.pending(address)))
                state.removePending(address, pending);
            for (var mob : tracked(minecraft))
                mob.kill(level);
        });
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            var party = VoidDungeons.state(minecraft).party(address(minecraft));
            System.out.println("[DungeonParty] after the slaughter: " + party);
        });
        // Mobs in unloaded corners still count, so finish the count from what is left of the plan
        server.runOnServer(minecraft ->
        {
            var state = VoidDungeons.state(minecraft);
            var address = address(minecraft);
            var party = state.party(address);
            int needed = (int) Math.ceil(party.held() * DungeonBalance.CLEARED_SHARE) - party.killed();
            System.out.println("[DungeonParty] kills still needed to clear (unloaded mobs): " + Math.max(0, needed));
            for (int i = 0; i < needed; i++)
                state.updateParty(address, 0, net.voxelindustry.voidheart.common.world.dungeon.DungeonParty::kill);
            expect(state.party(address).isCleared(), "The dungeon should be cleared");
            int brought = DungeonReinforcements.arrive(minecraft, java.util.UUID.randomUUID(), address);
            expect(brought == 0, "A newcomer to a cleared dungeon should bring nothing, brought " + brought);
        });
    }

    private static void checkTraits(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = dungeonLevel(minecraft);
            var at = player(minecraft).position().add(4, 0, 0);

            var warded = spawn(level, at, EliteAffix.WARDED);
            for (int hit = 0; hit < DungeonBalance.WARD_CHARGES; hit++)
            {
                warded.damageCooldownTime = 0;
                warded.hurtServer(level, level.damageSources().generic(), HIT);
            }
            expect(warded.getHealth() == warded.getMaxHealth(), "A ward should turn aside its first hits, health " + warded.getHealth());
            warded.damageCooldownTime = 0;
            warded.hurtServer(level, level.damageSources().generic(), HIT);
            expect(warded.getHealth() < warded.getMaxHealth(), "A spent ward should let hits through");

            // A second hit right after a block is no harder, so it must not slip through the cooldown the block left
            var quick = spawn(level, at.add(-6, 0, 0), EliteAffix.WARDED);
            quick.hurtServer(level, level.damageSources().generic(), HIT);
            quick.hurtServer(level, level.damageSources().generic(), HIT);
            expect(quick.getHealth() == quick.getMaxHealth(), "A hit no harder than the one just turned aside should not land, health " + quick.getHealth());

            var common = spawn(level, at.add(0, 0, 3), null);
            var hard = spawn(level, at.add(0, 0, -3), EliteAffix.HASTENED);
            float before = common.getHealth();
            common.hurtServer(level, level.damageSources().mobAttack(hard), HIT);
            expect(Math.abs(before - common.getHealth() - HIT * DungeonBalance.ELITE_DAMAGE) < 0.01, "An elite's blow should land harder: " + (before - common.getHealth()));
            expect(hard.getAttributeValue(Attributes.MOVEMENT_SPEED) > hard.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), "A hastened elite should be faster");

            var vampire = spawn(level, at.add(3, 0, 0), EliteAffix.VAMPIRIC);
            vampire.setHealth(10);
            var victim = spawn(level, at.add(3, 0, 3), null);
            victim.hurtServer(level, level.damageSources().mobAttack(vampire), HIT);
            expect(vampire.getHealth() > 10, "A vampiric elite should heal from its blow, health " + vampire.getHealth());

            var touched = spawn(level, at.add(-3, 0, 0), EliteAffix.VOID_TOUCHED);
            var withered = spawn(level, at.add(-3, 0, 3), null);
            withered.hurtServer(level, level.damageSources().mobAttack(touched), HIT);
            expect(withered.hasEffect((Holder<MobEffect>) MobEffects.WITHER), "A void-touched elite's blow should wither");

            var splitting = spawn(level, at.add(0, 0, 6), EliteAffix.SPLITTING);
            var box = splitting.getBoundingBox().inflate(4);
            var ghoulsBefore = new java.util.HashSet<>(level.getEntities(VoidHeartEntities.VOID_GHOUL, box, Entity::isAlive));
            splitting.hurtServer(level, level.damageSources().generic(), 1000);
            var copies = level.getEntities(VoidHeartEntities.VOID_GHOUL, box, ghoul -> ghoul.isAlive() && !ghoulsBefore.contains(ghoul));
            expect(copies.size() == DungeonBalance.SPLITTING_COPIES, "A splitting elite should leave " + DungeonBalance.SPLITTING_COPIES + " copies, found " + copies.size());
            for (var copy : copies)
            {
                expect(!EliteMobs.isElite(copy), "A split copy should be common");
                expect(!copy.entityTags().contains(DungeonMobSpawner.TRACKED_TAG), "A split copy is no part of the dungeon's count");
                expect(copy.getMaxHealth() < copy.getAttribute(Attributes.MAX_HEALTH).getBaseValue(), "A split copy should be lesser");
            }
        });
        context.waitTicks(10);
        context.takeScreenshot("dungeon-elite-traits");
        server.runCommand("execute as @a at @s run kill @e[type=!player]");
    }

    private static Mob spawn(ServerLevel level, Vec3 at, EliteAffix affix)
    {
        var mob = VoidHeartEntities.VOID_GHOUL.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(at.x, at.y, at.z, 0, 0);
        mob.setNoAi(true);
        if (affix != null)
            EliteMobs.make(mob, affix);
        level.addFreshEntity(mob);
        return mob;
    }

    private static List<Mob> tracked(MinecraftServer minecraft)
    {
        var address = address(minecraft);
        var found = new ArrayList<Mob>();
        for (var entity : dungeonLevel(minecraft).getAllEntities())
        {
            if (entity instanceof Mob mob && mob.isAlive() && entity.entityTags().contains(DungeonMobSpawner.TRACKED_TAG)
                && address.equals(DungeonAddress.at(entity.getBlockX(), entity.getBlockZ())))
                found.add(mob);
        }
        return found;
    }

    private static DungeonAddress address(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return DungeonAddress.at(player.getBlockX(), player.getBlockZ());
    }

    private static ServerPlayer player(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst();
    }

    private static ServerLevel dungeonLevel(MinecraftServer minecraft)
    {
        return minecraft.getLevel(VoidDungeons.WORLD_KEY);
    }

    private static void expect(boolean condition, String message)
    {
        if (!condition)
            throw new AssertionError(message);
    }
}
