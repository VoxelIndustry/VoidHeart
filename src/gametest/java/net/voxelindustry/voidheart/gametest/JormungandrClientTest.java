package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.worm.Bellies;
import net.voxelindustry.voidheart.common.invasion.worm.BellyState;
import net.voxelindustry.voidheart.common.invasion.worm.Jormungandr;
import net.voxelindustry.voidheart.common.invasion.worm.JormungandrBalance;
import net.voxelindustry.voidheart.common.invasion.worm.JormungandrHeart;
import net.voxelindustry.voidheart.common.invasion.worm.MawGate;
import net.voxelindustry.voidheart.common.invasion.worm.WormBlood;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A breach's worm: at the call a land worm bursts out of the ground and slithers off, its body following; its blood withers and lays the ground
 * lifeless; it lunges at a player and swallows them into its belly, where they come back after dying; a blow on its heart raises defenders out of the
 * bile, and its heart broken kills it outside, leaving its cadaver and portals both ways. Then a sea worm swims a pool and swallows a boat with its
 * rider, who comes up on the bile still aboard. Run it alone with -PgameTest=Jormungandr.
 */
public class JormungandrClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        // All tests share one client: put its camera back as it was, even after a failure
        var incoming = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            scenes(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(incoming));
        }
    }

    private static void scenes(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("difficulty normal");
            // The test world spawns no mobs, and a breach sends its worm out only where monsters may come
            server.runCommand("gamerule spawn_mobs true");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 112) + " " + (z - 112) + " " + (x + 112) + " " + (z + 112));
            server.runCommand("tp @a " + (x + 20.5) + " " + (FLAT_FEET + 6) + " " + (z + 20.5));
            fly(server);
            world.getConnection().waitForChunksRender();

            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach != null && breach.isFormed();
            });
            server.runCommand("execute as @a at @a run voidheart invasion stage call");

            // At the call, a land worm comes out of the ground by itself
            waitFor(context, server, 400, "Expected a worm at the call", minecraft -> worm(minecraft) != null);
            var land = server.computeOnServer(minecraft -> !worm(minecraft).isSea());
            expect(land, "Expected a land worm by a land breach");
            // Its whole length out of the ground
            context.waitTicks(220);
            checkBody(server);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            var middle = server.computeOnServer(minecraft -> worm(minecraft).segments().get(JormungandrBalance.SEGMENTS / 2).position());
            aimFrom(context, server, middle.x + 16, FLAT_FEET + 10, middle.z + 16, middle.x, FLAT_FEET + 1, middle.z, 10);
            context.takeScreenshot("jormungandr-land");
            int seen = context.computeOnClient(minecraft ->
            {
                int count = 0;
                for (var entity : minecraft.level.entitiesForRendering())
                    if (entity instanceof net.voxelindustry.voidheart.common.invasion.worm.WormSegment)
                        count++;
                return count;
            });
            expect(seen == JormungandrBalance.SEGMENTS, "Expected the client to hold the worm's " + JormungandrBalance.SEGMENTS + " segments, has " + seen);
            aimFrom(context, server, middle.x + 6, FLAT_FEET + 5, middle.z + 6, middle.x, FLAT_FEET + 1, middle.z, 5);
            context.takeScreenshot("jormungandr-land-close");
            spray(server);


            // It lunges at a player on the ground and swallows them
            server.runCommand("tick freeze");
            server.runOnServer(minecraft ->
            {
                var worm = worm(minecraft);
                var player = player(minecraft);
                player.setGameMode(GameType.SURVIVAL);
                double rad = Math.toRadians(worm.getYRot());
                player.teleportTo(minecraft.overworld(), worm.getX() - Math.sin(rad) * 7, FLAT_FEET, worm.getZ() + Math.cos(rad) * 7, java.util.Set.of(),
                        worm.getYRot() + 180, 0, false);
                worm.hunt(player);
            });
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            server.runCommand("tick unfreeze");
            context.waitTicks(JormungandrBalance.WIND_UP_TICKS / 2);
            context.takeScreenshot("jormungandr-rearing");
            waitFor(context, server, 400, "Expected the worm to swallow the player", minecraft -> player(minecraft).level().dimension() == VoidDungeons.WORLD_KEY);
            int belly = server.computeOnServer(minecraft -> Bellies.at(player(minecraft).level(), player(minecraft).getX(), player(minecraft).getZ()));
            expect(belly >= 0, "Expected the player in a belly");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            world.getConnection().waitForChunksRender();
            waitFor(context, server, 200, "Expected the heart beating in the belly", minecraft -> heart(minecraft, belly) != null);
            var heartAt = Bellies.heart(belly);
            var arrival = Bellies.arrival(belly);
            expect(server.computeOnServer(minecraft -> player(minecraft).position().distanceTo(arrival) < 3),
                    "Expected the swallowed player on the belly's ledge");
            look(context, server, arrival.x, arrival.y + 1, arrival.z, heartAt.x, heartAt.y + 1, heartAt.z);
            context.takeScreenshot("jormungandr-belly");

            // Dying inside, they come back inside
            server.runCommand("kill @a");
            context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.player.respawn());
            waitFor(context, server, 200, "Expected the dead player back in the belly",
                    minecraft -> player(minecraft).isAlive() && Bellies.at(player(minecraft).level(), player(minecraft).getX(), player(minecraft).getZ()) == belly);

            // A blow on the heart raises defenders out of the bile; its entities load again after the player passed through the overworld respawning
            server.runCommand("gamemode creative @a");
            waitFor(context, server, 200, "Expected the heart beating again after the respawn", minecraft -> heart(minecraft, belly) != null);
            server.runOnServer(minecraft ->
            {
                var heart = heart(minecraft, belly);
                var level = VoidDungeons.level(minecraft);
                heart.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 10);
            });
            context.waitTicks(5);
            int defenders = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    new AABB(heartAt, heartAt).inflate(40), mob -> mob.entityTags().contains(JormungandrHeart.DEFENDER)).size());
            expect(defenders >= JormungandrBalance.WAVE_FIRST, "Expected a wave out of the bile, got " + defenders);
            look(context, server, heartAt.x + 6, heartAt.y + 3, heartAt.z - 6, heartAt.x, heartAt.y + 1.5, heartAt.z);
            context.takeScreenshot("jormungandr-heart");

            // Struck by someone standing by the heart, the wave comes up the island's shore at them rather than flapping in the bile
            server.runCommand("effect give @a minecraft:resistance infinite 4 true");
            server.runCommand("effect give @a minecraft:regeneration infinite 4 true");
            server.runCommand("gamemode survival @a");
            // Facing away from the heart, out over the shore the wave climbs
            server.runCommand("execute in voidheart:dungeons run tp @a " + (heartAt.x + 2) + " " + heartAt.y + " " + heartAt.z + " -90 25");
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var level = VoidDungeons.level(minecraft);
                for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(heartAt, heartAt).inflate(40),
                        mob -> mob.entityTags().contains(JormungandrHeart.DEFENDER)))
                    mob.discard();
                var heart = heart(minecraft, belly);
                heart.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), heart.getMaxHealth() * 0.2F);
            });
            var raised = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    new AABB(heartAt, heartAt).inflate(40), mob -> mob.entityTags().contains(JormungandrHeart.DEFENDER)).stream()
                    .map(mob -> mob.getType() == InvasionContent.GORGER).toList());
            expect(!raised.isEmpty() && !raised.contains(false), "Expected a wave of gorgers alone at a fighter well ashore, got " + raised);
            waitFor(context, server, 600, "Expected the wave to climb onto the island", minecraft ->
                    VoidDungeons.level(minecraft).getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(heartAt, heartAt).inflate(40),
                            mob -> mob.entityTags().contains(JormungandrHeart.DEFENDER) && !mob.isInWater() && mob.getY() >= heartAt.y - 0.1
                                   && Math.hypot(mob.getX() - heartAt.x, mob.getZ() - heartAt.z) < 6).size() > 0);
            context.takeScreenshot("jormungandr-wave-ashore");
            server.runCommand("gamemode creative @a");
            server.runCommand("effect clear @a");

            // The heart broken, the worm dies outside: its cadaver laid, its portals open both ways
            server.runCommand("execute as @a run voidheart invasion worm heart slay");
            waitFor(context, server, 100, "Expected the worm dead outside", minecraft ->
            {
                var state = BellyState.get(minecraft).get(belly);
                return state != null && state.over() && worm(minecraft) == null;
            });
            var maw = server.computeOnServer(minecraft -> BellyState.get(minecraft).get(belly).maw().pos());
            expect(server.computeOnServer(minecraft -> BellyState.get(minecraft).get(belly).rewarded()), "Expected the fighters paid");
            expect(server.computeOnServer(minecraft -> GameTestKit.knowledge(minecraft).knowsBlueprint(net.voxelindustry.voidheart.common.content.rune.FoughtLitanies.WORMS_GULP)),
                    "Expected the fight to teach the worm's gulp");
            waitFor(context, server, 60, "Expected the way out by the heart", minecraft -> !VoidDungeons.level(minecraft)
                    .getEntitiesOfClass(MawGate.class, new AABB(heartAt, heartAt).inflate(5), MawGate::inside).isEmpty());
            int tissue = server.computeOnServer(minecraft -> count(minecraft, maw, 20, InvasionContent.SEVERED_TISSUE.defaultBlockState().getBlock()));
            expect(tissue > 40, "Expected a cadaver of tissue by the maw, found " + tissue);

            // Out through the heart's way, to the maw, and back in through the maw
            server.runCommand("execute in voidheart:dungeons run tp @a " + heartAt.x + " " + (heartAt.y + 0.2) + " " + heartAt.z);
            waitFor(context, server, 100, "Expected the way out to lead to the maw", minecraft -> player(minecraft).level().dimension() == Level.OVERWORLD);
            world.getConnection().waitForChunksRender();
            var stood = server.computeOnServer(minecraft -> player(minecraft).position());
            lookIn("minecraft:overworld", context, server, stood.x + 6, stood.y + 5, stood.z + 6, maw.getX() + 0.5, maw.getY(), maw.getZ() + 0.5);
            context.takeScreenshot("jormungandr-cadaver");
            server.runCommand("tp @a " + (maw.getX() + 0.5) + " " + (maw.getY() - 0.8) + " " + (maw.getZ() + 0.5));
            waitFor(context, server, 100, "Expected the maw to lead back into the belly", minecraft -> player(minecraft).level().dimension() == VoidDungeons.WORLD_KEY);

            sea(context, server, world, x, z);
        }
    }

    /** The body lies behind the head, a segment every couple of blocks. */
    private static void checkBody(TestServerContext server)
    {
        var report = server.computeOnServer(minecraft ->
        {
            var worm = worm(minecraft);
            var segments = worm.segments();
            if (segments.size() != JormungandrBalance.SEGMENTS)
                return "Expected " + JormungandrBalance.SEGMENTS + " segments, has " + segments.size();
            Vec3 last = worm.position();
            for (var segment : segments)
            {
                double gap = segment.position().distanceTo(last);
                if (gap > JormungandrBalance.SPACING * 1.6)
                    return "Expected segments a couple of blocks apart, one is " + gap + " from the last";
                last = segment.position();
            }
            return null;
        });
        expect(report == null, String.valueOf(report));
    }

    /** Its blood withers what it covers and lays the ground it lands on lifeless. */
    private static void spray(TestServerContext server)
    {
        server.runCommand("tick freeze");
        var report = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var worm = worm(minecraft);
            var segment = worm.segments().get(JormungandrBalance.SEGMENTS / 2);
            var from = segment.getBoundingBox().getCenter();
            // Untouched grass where it lands, clear of the breach's flesh
            int bx = (int) Math.floor(from.x), bz = (int) Math.floor(from.z);
            for (int dx = -8; dx <= 8; dx++)
                for (int dz = -8; dz <= 8; dz++)
                    level.setBlockAndUpdate(new BlockPos(bx + dx, FLAT_GROUND, bz + dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
            var toward = from.add(4, 0, 0);
            var pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.snapTo(from.x + 3, FLAT_FEET, from.z, 0, 0);
            level.addFreshEntity(pig);
            WormBlood.spray(level, worm, from, toward);
            int lifeless = count(minecraft, new BlockPos(bx, FLAT_GROUND, bz), 8, InvasionContent.HARVESTED_GROUND);
            if (lifeless < 3)
                return "Expected the spray to lay ground lifeless, found " + lifeless;
            if (!pig.hasEffect(MobEffects.WITHER))
                return "Expected the pig in the spray withered";
            pig.discard();
            return null;
        });
        server.runCommand("tick unfreeze");
        expect(report == null, String.valueOf(report));
    }

    /** A sea worm in a pool swallows a boat with its rider, who comes up on the bile still aboard. */
    private static void sea(ClientGameTestContext context, TestServerContext server, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, int x, int z)
    {
        server.runCommand("execute in minecraft:overworld run tp @a " + (x + 0.5) + " " + (FLAT_FEET + 12) + " " + (z + 0.5));
        fly(server);
        // A pool six deep and wider than the worm is long, walled in glass, off the breach
        int px = x + 52, pz = z;
        int floor = FLAT_GROUND;
        server.runCommand("fill " + (px - 25) + " " + (floor + 1) + " " + (pz - 25) + " " + (px + 25) + " " + (floor + 7) + " " + (pz + 25) + " minecraft:glass");
        server.runCommand("fill " + (px - 24) + " " + (floor + 1) + " " + (pz - 24) + " " + (px + 24) + " " + (floor + 6) + " " + (pz + 24) + " minecraft:water");
        server.runCommand("fill " + (px - 24) + " " + (floor + 7) + " " + (pz - 24) + " " + (px + 24) + " " + (floor + 7) + " " + (pz + 24) + " minecraft:air");
        server.runCommand("execute as @a at @a run voidheart invasion worm wait");
        server.runCommand("execute as @a at @a run voidheart invasion worm summon sea");
        waitFor(context, server, 40, "Expected a sea worm", minecraft -> worm(minecraft) != null && worm(minecraft).isSea());
        server.runCommand("tp @e[type=voidheart:jormungandr] " + (px - 8.5) + " " + (floor + 4) + " " + (pz + 0.5));
        // Long enough for its whole length to swim into the pool after it
        context.waitTicks(260);
        var head = server.computeOnServer(minecraft -> worm(minecraft).position());
        expect(Math.abs(head.x - px) < 25 && Math.abs(head.z - pz) < 25, "Expected the sea worm to keep to the pool, at " + head);
        aimFrom(context, server, head.x - 12, floor + 13, head.z - 12, head.x, floor + 6, head.z, 5);
        context.takeScreenshot("jormungandr-sea");

        var rider = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
            boat.snapTo(px + 4.5, floor + 7, pz + 4.5, 0, 0);
            level.addFreshEntity(boat);
            var player = player(minecraft);
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(level, px + 4.5, floor + 7.5, pz + 4.5, java.util.Set.of(), 0, 0, false);
            player.startRiding(boat, true, true);
            worm(minecraft).hunt(player);
            return player.getVehicle() instanceof AbstractBoat;
        });
        expect(rider, "Expected the player in a boat on the pool");
        waitFor(context, server, 500, "Expected the sea worm to swallow the boat", minecraft -> player(minecraft).level().dimension() == VoidDungeons.WORLD_KEY);
        context.waitTicks(10);
        var aboard = server.computeOnServer(minecraft -> player(minecraft).getVehicle() instanceof AbstractBoat boat && boat.level() == player(minecraft).level());
        expect(aboard, "Expected the swallowed rider still in their boat on the bile");
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("jormungandr-boat-belly");
        server.runCommand("gamemode creative @a");
    }

    private static Jormungandr worm(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        for (var entity : level.getAllEntities())
            if (entity instanceof Jormungandr worm && worm.isAlive())
                return worm;
        return null;
    }

    private static JormungandrHeart heart(MinecraftServer minecraft, int belly)
    {
        var at = Bellies.heart(belly);
        var hearts = VoidDungeons.level(minecraft).getEntitiesOfClass(JormungandrHeart.class, new AABB(at, at).inflate(6), JormungandrHeart::isAlive);
        return hearts.isEmpty() ? null : hearts.getFirst();
    }

    private static int count(MinecraftServer minecraft, BlockPos around, int radius, net.minecraft.world.level.block.Block block)
    {
        int found = 0;
        var level = minecraft.overworld();
        for (var pos : BlockPos.betweenClosed(around.offset(-radius, -6, -radius), around.offset(radius, 6, radius)))
            if (level.getBlockState(pos).is(block))
                found++;
        return found;
    }

    private static void fly(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    /** Aims the player in the belly's dimension, flying where they are put. */
    private static void look(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        lookIn("voidheart:dungeons", context, server, feetX, feetY, feetZ, x, y, z);
    }

    private static void lookIn(String dimension, ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y,
            double z)
    {
        double dx = x - feetX, dy = y - (feetY + 1.62), dz = z - feetZ;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
        server.runCommand("execute in " + dimension + " run tp @a " + feetX + " " + feetY + " " + feetZ + " " + yaw + " " + pitch);
        fly(server);
        context.waitTicks(10);
    }
}
