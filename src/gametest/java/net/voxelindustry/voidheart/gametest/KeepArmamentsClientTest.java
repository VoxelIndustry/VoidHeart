package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.army.BallistaBolt;
import net.voxelindustry.voidheart.common.invasion.keep.army.EngineAim;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepBallista;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrisons;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTurret;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A keep's engines on a flat world. Away from the keep, with the player in survival: a ballista lays its line on them, which follows them, holds, and looses a
 * bolt along it, missing a player who stepped aside once it held and striking one who stood; a void-fire turret on a pillar charges and pours its beam on the
 * player below. At the keep, risen to its armaments: every ballista and turret post is built, and a wrecked engine is built again once its time has passed.
 * Captures the ballista laying and held, its bolt standing in the ground, the turret's beam, and a wall tower and the keep's roof with their engines. Run it
 * alone with -PgameTest=KeepArmaments; the captures are keep-armaments-*.png.
 */
public class KeepArmamentsClientTest implements FabricClientGameTest
{
    private static final int AWAY = 150;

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
            server.runCommand("gamerule natural_health_regeneration false");
            server.runCommand("voidheart invasion breaking off");
            server.runOnServer(KeepArmamentsClientTest::clearTaint);
            hideGui(context, true);

            var node = nearestNode(server);
            int reach = KeepPlan.REACH + 4;
            server.runCommand("forceload add " + (node.x() - reach) + " " + (node.z() - reach) + " " + (node.x() + AWAY + 40) + " " + (node.z() + reach));

            looks(context, server, world, node.x() + AWAY + 40, node.z());
            server.runCommand("gamemode survival @a");
            ballista(context, server, node.x() + AWAY, node.z());
            turret(context, server, node.x() + AWAY + 20, node.z());
            server.runCommand("gamemode creative @a");
            server.runCommand("effect give @a minecraft:instant_health 1 10");

            garrison(context, server, node);

            server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep clear");
            server.runCommand("forceload remove all");
            server.runOnServer(KeepArmamentsClientTest::clearTaint);
            hideGui(context, false);
        }
    }

    /** Both engines side by side, at rest, for a close look; the player is in creative, so neither lays on them. */
    private static void looks(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, int x, int z)
    {
        server.runCommand("gamemode creative @a");
        var ids = server.computeOnServer(minecraft -> new UUID[] {
                engine(minecraft, VoidHeartEntities.KEEP_BALLISTA, x - 2, z, 30).getUUID(),
                engine(minecraft, VoidHeartEntities.KEEP_TURRET, x + 2, z, -30).getUUID() });
        aimFrom(context, server, x + 0.5, FLAT_FEET + 0.5, z + 6.5, x + 0.5, FLAT_FEET + 0.9, z + 0.5);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
        context.takeScreenshot("keep-armaments-look");
        aimFrom(context, server, x - 5.5, FLAT_FEET + 1.5, z - 3.5, x + 0.5, FLAT_FEET + 0.9, z + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("keep-armaments-look-back");
        server.runOnServer(minecraft ->
        {
            for (var id : ids)
                minecraft.overworld().getEntity(id).discard();
        });
    }

    /** A ballista lays on the player 16 blocks before it: they step aside as its line holds and the bolt misses, then stand and are struck. */
    private static void ballista(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        server.runCommand("effect give @a minecraft:instant_health 1 10");
        var id = server.computeOnServer(minecraft -> engine(minecraft, VoidHeartEntities.KEEP_BALLISTA, x, z, 0).getUUID());
        aimFrom(context, server, x + 0.5, FLAT_FEET, z + 16.5, x + 0.5, FLAT_FEET + 1.2, z + 0.5);
        waitFor(context, server, 60, "the ballista to lay on the player", minecraft -> ballista(minecraft, id).laying() > 0);
        context.waitTicks(6);
        context.takeScreenshot("keep-armaments-ballista-laying");
        waitFor(context, server, 40, "the ballista's line to hold", minecraft -> EngineAim.locked(ballista(minecraft, id).laying()));
        float before = health(server);
        // Stepped aside, out of the held line
        aimFrom(context, server, x + 4.5, FLAT_FEET, z + 16.5, x + 0.5, FLAT_FEET + 1.2, z + 0.5, 0);
        waitFor(context, server, 40, "the bolt to stand in the ground", minecraft -> !minecraft.overworld()
                .getEntitiesOfClass(BallistaBolt.class, new AABB(x - 10, FLAT_FEET - 4, z, x + 10, FLAT_FEET + 4, z + 60), BallistaBolt::isStuck).isEmpty());
        expect(health(server) == before, "A bolt along a held line should miss a player who stepped out of it, health " + before + " to " + health(server));
        context.takeScreenshot("keep-armaments-ballista-bolt");

        // Standing in the next line
        aimFrom(context, server, x + 0.5, FLAT_FEET, z + 16.5, x + 0.5, FLAT_FEET + 1.2, z + 0.5);
        waitFor(context, server, KeepBalance.BALLISTA_WIND + 40, "the ballista to hold its next line", minecraft -> EngineAim.locked(ballista(minecraft, id).laying()));
        context.takeScreenshot("keep-armaments-ballista-held");
        float standing = health(server);
        waitFor(context, server, 40, "the bolt to strike the player who stood", minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth() < standing);
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(id).discard());
        server.runCommand("effect give @a minecraft:instant_health 1 10");
        server.runCommand("kill @e[type=voidheart:ballista_bolt]");
    }

    /** A turret on a pillar charges and pours its beam on the player standing 14 blocks off its foot. */
    private static void turret(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        int top = FLAT_FEET + 12;
        // A column a block wide, as the turret stands on a roof's corner, so it reaches down past its own footing
        server.runCommand("fill " + x + " " + FLAT_FEET + " " + z + " " + x + " " + (top - 1) + " " + z + " minecraft:polished_deepslate");
        var id = server.computeOnServer(minecraft ->
        {
            var turret = (KeepTurret) VoidHeartEntities.KEEP_TURRET.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            turret.snapTo(x + 0.5, top, z + 0.5, 0, 0);
            turret.setPost(new BlockPos(x, top, z), 0);
            minecraft.overworld().addFreshEntity(turret);
            return turret.getUUID();
        });
        server.runCommand("effect give @a minecraft:instant_health 1 10");
        aimFrom(context, server, x + 0.5, FLAT_FEET, z + 14.5, x + 0.5, top + 1, z + 0.5);
        float before = health(server);
        waitFor(context, server, 120, "the turret to fire its beam", minecraft -> ((KeepTurret) minecraft.overworld().getEntity(id)).isFiring());
        // Between two burns, with the flames on the player put out, so the capture shows the beam rather than the fire on the screen
        server.runOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().clearFire());
        context.waitTicks(2);
        context.takeScreenshot("keep-armaments-turret-beam");
        waitFor(context, server, 40, "the beam to burn the player", minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth() < before
                || minecraft.getPlayerList().getPlayers().getFirst().isOnFire());
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(id).discard());
        server.runCommand("effect give @a minecraft:instant_health 1 10");
        server.runCommand("effect give @a minecraft:fire_resistance 5 0");
    }

    private static void garrison(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        String at = "execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep";
        server.runCommand(at);
        server.runCommand(at + " stage armament");
        server.runCommand(at + " rise all");
        long seed = server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).get(node.id()).seed());
        var plan = KeepPlan.of(seed);

        waitFor(context, server, 200, "every engine to be built", minecraft ->
        {
            var keep = KeepState.get(minecraft.overworld()).get(node.id());
            for (int index = 0; index < plan.posts().size(); index++)
            {
                var troop = KeepGarrison.troop(plan, index);
                if ((troop == KeepGarrison.Troop.BALLISTA || troop == KeepGarrison.Troop.TURRET) && KeepGarrison.state(keep.garrison(), index) != KeepGarrison.MANNED)
                    return false;
            }
            return true;
        });
        server.runOnServer(minecraft ->
        {
            int ballistae = 0;
            int turrets = 0;
            for (var mob : minecraft.overworld().getEntitiesOfClass(Mob.class, keepArea(node), mob -> KeepGarrisons.postOf(mob) != null))
            {
                if (mob instanceof KeepBallista)
                    ballistae++;
                else if (mob instanceof KeepTurret)
                    turrets++;
            }
            expect(ballistae == 4 && turrets == 2, "A keep at its armaments should stand four ballistae and two turrets, found " + ballistae + " and " + turrets);
        });

        // A wall tower's roof with its ballista, then the keep's roof and the gatehouse with their turrets
        var tower = server.computeOnServer(minecraft -> firstOf(minecraft, node, KeepBallista.class).blockPosition());
        aimFrom(context, server, tower.getX() + 6.5, tower.getY() + 3, tower.getZ() + 6.5, tower.getX() + 0.5, tower.getY() + 1, tower.getZ() + 0.5);
        context.waitTicks(20);
        context.takeScreenshot("keep-armaments-tower");
        var roof = server.computeOnServer(minecraft ->
        {
            KeepTurret highest = null;
            for (var turret : minecraft.overworld().getEntitiesOfClass(KeepTurret.class, keepArea(node)))
            {
                if (highest == null || turret.getY() > highest.getY())
                    highest = turret;
            }
            return highest.blockPosition();
        });
        aimFrom(context, server, roof.getX() + 7.5, roof.getY() + 4, roof.getZ() + 7.5, roof.getX() + 0.5, roof.getY() + 1, roof.getZ() + 0.5);
        context.waitTicks(20);
        context.takeScreenshot("keep-armaments-keep-turret");

        // A ballista wrecked is built again once its time has passed with nobody watching
        var post = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var ballista = firstOf(minecraft, node, KeepBallista.class);
            int index = (int) KeepGarrisons.postOf(ballista)[1];
            ballista.kill(level);
            var keep = KeepState.get(level).get(node.id());
            expect(KeepGarrison.state(keep.garrison(), index) >= KeepGarrison.FELL, "A wrecked ballista's post should count it fallen");
            long fell = level.getGameTime();
            minecraft.getWorldData().overworldData().setGameTime(fell + KeepBalance.REMAN_TICKS + KeepBalance.REMAN_GAP_TICKS + 20 - fell % 20);
            keep.setPost(index, KeepGarrison.fell(fell));
            keep.setLastReman(fell);
            return index;
        });
        aimFrom(context, server, node.x() + 0.5, FLAT_FEET + 90, node.z() - 90.5, node.x() + 0.5, FLAT_FEET, node.z() + 0.5);
        waitFor(context, server, 200, "the wrecked ballista to be built again", minecraft ->
                KeepGarrison.state(KeepState.get(minecraft.overworld()).get(node.id()).garrison(), post) == KeepGarrison.MANNED
                && minecraft.overworld().getEntitiesOfClass(KeepBallista.class, keepArea(node), KeepBallista::isAlive).size() == 4);
    }

    private static <T extends Mob> T firstOf(MinecraftServer minecraft, LeyNode node, Class<T> type)
    {
        var found = minecraft.overworld().getEntitiesOfClass(type, keepArea(node), mob -> mob.isAlive() && KeepGarrisons.postOf(mob) != null);
        expect(!found.isEmpty(), "Expected a " + type.getSimpleName() + " at the keep");
        return found.getFirst();
    }

    private static AABB keepArea(LeyNode node)
    {
        return new AABB(node.x(), FLAT_FEET - 8, node.z(), node.x(), FLAT_FEET + 60, node.z()).inflate(KeepPlan.REACH + 8, 0, KeepPlan.REACH + 8);
    }

    private static <T extends Mob> T engine(MinecraftServer minecraft, EntityType<T> type, int x, int z, float yaw)
    {
        var level = minecraft.overworld();
        var mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x + 0.5, FLAT_FEET, z + 0.5, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        if (mob instanceof net.voxelindustry.voidheart.common.invasion.keep.army.KeepEngine engine)
            engine.setPost(new BlockPos(x, FLAT_FEET, z), yaw);
        level.addFreshEntity(mob);
        return mob;
    }

    private static KeepBallista ballista(MinecraftServer minecraft, UUID id)
    {
        return (KeepBallista) minecraft.overworld().getEntity(id);
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
    }

    private static LeyNode nearestNode(TestServerContext server)
    {
        var found = server.computeOnServer(minecraft ->
        {
            var topology = LeyTopology.get(minecraft.overworld()).orElseThrow();
            LeyNode best = null;
            for (var region : topology.lattice().regionsAround(0, 0, 1024, true))
            {
                for (var candidate : region.nodes())
                {
                    if (best == null || (long) candidate.x() * candidate.x() + (long) candidate.z() * candidate.z() < (long) best.x() * best.x() + (long) best.z() * best.z())
                        best = candidate;
                }
            }
            return best;
        });
        expect(found != null, "Expected a ley node near the spawn");
        return found;
    }

    private static void clearTaint(MinecraftServer minecraft)
    {
        var state = LeyTaintState.get(minecraft.overworld());
        for (long tainted : new LongArrayList(state.tainted()))
            state.set(tainted, 0);
        LeyTaint.clear();
    }
}
