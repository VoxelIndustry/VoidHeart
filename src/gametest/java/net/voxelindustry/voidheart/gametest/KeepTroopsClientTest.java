package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.army.FallenHallebardier;
import net.voxelindustry.voidheart.common.invasion.keep.army.FallenKnight;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrisons;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.EnumMap;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.spawn;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A keep's army on a flat world. Away from the keep: a guard's shield turns an arrow from the front but not from behind and lightens a blow, a braced
 * hallebardier throws back a horse ridden at it and parts its rider, a knight charges a foe from a run. At the keep, risen to its city: every ready post is
 * manned with its troop, and a post whose troop falls is manned again once its time has passed and nobody watches. Captures the three ranks at attention by
 * day, guarding, at night with their slits lit, mid-charge and at the gatehouse. Run it alone with -PgameTest=KeepTroops; the captures are keep-troops-*.png.
 */
public class KeepTroopsClientTest implements FabricClientGameTest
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
            server.runCommand("gamemode creative @a");
            server.runCommand("voidheart invasion breaking off");
            server.runOnServer(KeepTroopsClientTest::clearTaint);
            hideGui(context, true);

            var node = nearestNode(server);
            int reach = KeepPlan.REACH + 4;
            server.runCommand("forceload add " + (node.x() - reach) + " " + (node.z() - reach) + " " + (node.x() + AWAY + 40) + " " + (node.z() + reach));

            int bx = node.x() + AWAY;
            int bz = node.z();
            aimFrom(context, server, bx + 0.5, FLAT_FEET + 3, bz - 12.5, bx + 0.5, FLAT_FEET + 1, bz + 0.5);
            shieldTurnsBlowsFromTheFront(server, bx, bz);
            braceThrowsBackARider(context, server, bx + 10, bz);
            knightCharges(context, server, bx + 20, bz);
            dropsItsPlate(context, server, bx, bz);
            looks(context, server, bx + 34, bz);

            garrison(context, server, node);

            server.runCommand("execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep clear");
            server.runCommand("forceload remove all");
            server.runOnServer(KeepTroopsClientTest::clearTaint);
            hideGui(context, false);
        }
    }

    private static void shieldTurnsBlowsFromTheFront(TestServerContext server, int x, int z)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var guard = standing(minecraft, VoidHeartEntities.FALLEN_GUARD, x + 0.5, FLAT_FEET, z + 0.5, 0);
            float full = guard.getHealth();
            var arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.COMMAND);
            arrow.setPos(guard.getX(), guard.getY() + 1.2, guard.getZ() + 3);
            expect(!guard.hurtServer(level, level.damageSources().arrow(arrow, null), 6), "A guard's shield should turn an arrow from the front");
            expect(guard.getHealth() == full, "An arrow from the front should not hurt a guard, health " + guard.getHealth());
            guard.discard();

            // A fresh guard for each blow, so none lands in the last one's cooldown
            guard = standing(minecraft, VoidHeartEntities.FALLEN_GUARD, x + 0.5, FLAT_FEET, z + 0.5, 0);
            arrow.setPos(guard.getX(), guard.getY() + 1.2, guard.getZ() - 3);
            guard.hurtServer(level, level.damageSources().arrow(arrow, null), 8);
            float behind = full - guard.getHealth();
            expect(behind > 0, "An arrow from behind should hurt a guard");
            guard.discard();

            guard = standing(minecraft, VoidHeartEntities.FALLEN_GUARD, x + 0.5, FLAT_FEET, z + 0.5, 0);
            var striker = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            striker.setPos(guard.getX(), guard.getY(), guard.getZ() + 1.5);
            guard.hurtServer(level, level.damageSources().mobAttack(striker), 8);
            float front = full - guard.getHealth();
            expect(front > 0 && front < behind, "A blow from the front should land lighter than one from behind, " + front + " against " + behind);
            guard.discard();
        });
    }

    private static void braceThrowsBackARider(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        var ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var halberd = spawn(minecraft, VoidHeartEntities.FALLEN_HALLEBARDIER, x + 0.5, FLAT_FEET, z + 0.5);
            halberd.setYRot(0);
            var horse = spawn(minecraft, EntityTypes.HORSE, x + 0.5, FLAT_FEET, z + 7.5);
            horse.setNoAi(true);
            var rider = spawn(minecraft, EntityTypes.VILLAGER, x + 0.5, FLAT_FEET, z + 7.5);
            rider.setNoAi(true);
            rider.startRiding(horse, true, true);
            expect(rider.isPassenger(), "The villager should ride the horse");
            return new UUID[] { horse.getUUID(), rider.getUUID(), halberd.getUUID() };
        });
        boolean thrown = false;
        for (int tick = 0; tick < 40 && !thrown; tick++)
        {
            thrown = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var horse = (Mob) level.getEntity(ids[0]);
                var rider = level.getEntity(ids[1]);
                if (!rider.isPassenger())
                    return true;
                var charge = new Vec3(0, 0, -0.4);
                horse.setDeltaMovement(charge);
                horse.setPos(horse.position().add(charge));
                return false;
            });
            context.waitTick();
        }
        expect(thrown, "A braced hallebardier should part a rider from a horse charging it");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var horse = (Mob) level.getEntity(ids[0]);
            expect(horse.getHealth() < horse.getMaxHealth(), "The horse charging a hallebardier should be struck");
            for (var id : ids)
                level.getEntity(id).discard();
        });
    }

    private static void knightCharges(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        var ids = server.computeOnServer(minecraft ->
        {
            var knight = spawn(minecraft, VoidHeartEntities.FALLEN_KNIGHT, x + 0.5, FLAT_FEET, z + 0.5);
            var foe = spawn(minecraft, EntityTypes.VILLAGER, x + 0.5, FLAT_FEET, z + 9.5);
            foe.setNoAi(true);
            knight.setTarget(foe);
            return new UUID[] { knight.getUUID(), foe.getUUID() };
        });
        waitFor(context, server, 120, "the knight to set off at a run", minecraft ->
                ((KeepTroop) minecraft.overworld().getEntity(ids[0])).hasPose(KeepTroop.RUSHING));
        context.takeScreenshot("keep-troops-knight-charge");
        waitFor(context, server, 80, "the knight's charge to strike", minecraft ->
        {
            var foe = minecraft.overworld().getEntity(ids[1]);
            return foe == null || !foe.isAlive() || ((Villager) foe).getHealth() < ((Villager) foe).getMaxHealth();
        });
        server.runOnServer(minecraft ->
        {
            for (var id : ids)
            {
                var entity = minecraft.overworld().getEntity(id);
                if (entity != null)
                    entity.discard();
            }
        });
    }

    private static void dropsItsPlate(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        server.runOnServer(minecraft -> standing(minecraft, VoidHeartEntities.FALLEN_GUARD, x + 0.5, FLAT_FEET, z + 4.5, 0));
        server.runCommand("kill @e[type=voidheart:fallen_guard]");
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(x - 4, FLAT_FEET - 2, z, x + 4, FLAT_FEET + 4, z + 9));
            expect(dropped.stream().anyMatch(item -> item.getItem().is(Items.IRON_NUGGET)), "A slain guard should drop the iron of its plate, found " + dropped);
            dropped.forEach(ItemEntity::discard);
        });
    }

    private static void looks(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        var ids = server.computeOnServer(minecraft -> new UUID[] {
                standing(minecraft, VoidHeartEntities.FALLEN_GUARD, x - 1.5, FLAT_FEET, z + 0.5, 180).getUUID(),
                standing(minecraft, VoidHeartEntities.FALLEN_HALLEBARDIER, x + 0.5, FLAT_FEET, z + 0.5, 180).getUUID(),
                standing(minecraft, VoidHeartEntities.FALLEN_KNIGHT, x + 2.5, FLAT_FEET, z + 0.5, 180).getUUID() });
        aimFrom(context, server, x + 0.5, FLAT_FEET + 0.6, z - 5.5, x + 0.5, FLAT_FEET + 1.4, z + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("keep-troops-lineup");

        server.runOnServer(minecraft ->
        {
            for (var id : ids)
            {
                var troop = (KeepTroop) minecraft.overworld().getEntity(id);
                troop.setPose(KeepTroop.GUARDING, true);
                troop.setAggressive(troop instanceof FallenKnight);
            }
        });
        context.waitTicks(10);
        context.takeScreenshot("keep-troops-guarding");

        aimFrom(context, server, x + 5.5, FLAT_FEET + 0.8, z - 3.5, x + 0.5, FLAT_FEET + 1.4, z + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("keep-troops-side");

        freezeTime(server, "midnight");
        aimFrom(context, server, x + 0.5, FLAT_FEET + 0.6, z - 5.5, x + 0.5, FLAT_FEET + 1.4, z + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("keep-troops-night");
        freezeTime(server, "noon");
        server.runOnServer(minecraft ->
        {
            for (var id : ids)
                minecraft.overworld().getEntity(id).discard();
        });
    }

    private static void garrison(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        String at = "execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep";
        server.runCommand(at);
        server.runCommand(at + " stage city");
        server.runCommand(at + " rise all");
        long seed = server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).get(node.id()).seed());
        var plan = KeepPlan.of(seed);

        waitFor(context, server, 200, "every ready post to be manned", minecraft ->
        {
            var keep = KeepState.get(minecraft.overworld()).get(node.id());
            for (int index = 0; index < plan.posts().size(); index++)
            {
                if (KeepGarrison.ready(plan, index, keep.raised(), keep.stage()) && KeepGarrison.state(keep.garrison(), index) != KeepGarrison.MANNED)
                    return false;
            }
            return true;
        });
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var keep = KeepState.get(level).get(node.id());
            var expected = new EnumMap<KeepGarrison.Troop, Integer>(KeepGarrison.Troop.class);
            for (int index = 0; index < plan.posts().size(); index++)
            {
                if (KeepGarrison.ready(plan, index, keep.raised(), keep.stage()))
                    expected.merge(KeepGarrison.troop(plan, index), 1, Integer::sum);
            }
            var found = new EnumMap<KeepGarrison.Troop, Integer>(KeepGarrison.Troop.class);
            for (var mob : level.getEntitiesOfClass(Mob.class, new AABB(node.x(), FLAT_FEET - 8, node.z(), node.x(), FLAT_FEET + 48, node.z()).inflate(KeepPlan.REACH + 8, 0, KeepPlan.REACH + 8)))
            {
                var post = KeepGarrisons.postOf(mob);
                if (post != null && post[0] == node.id())
                    found.merge(KeepGarrison.troop(plan, (int) post[1]), 1, Integer::sum);
            }
            expect(found.equals(expected), "The keep should man each post with its troop, expected " + expected + ", found " + found);
            expect(expected.containsKey(KeepGarrison.Troop.KNIGHT) && expected.containsKey(KeepGarrison.Troop.HALLEBARDIER) && expected.containsKey(KeepGarrison.Troop.GUARD),
                    "A keep at its city should hold every rank, " + expected);
        });

        // The gatehouse and its guards from the causeway
        int[] gate = plan.gate();
        double outX = Math.signum(gate[0]) * 10, outZ = Math.signum(gate[2]) * 10;
        context.waitTicks(40);
        aimFrom(context, server, node.x() + gate[0] + outX + 0.5, FLAT_FEET + 3, node.z() + gate[2] + outZ + 0.5, node.x() + gate[0] + 0.5, FLAT_FEET + 2, node.z() + gate[2] + 0.5);
        context.waitTicks(20);
        context.takeScreenshot("keep-troops-gatehouse");

        // A hallebardier falls, and is stood back up once its time has passed with nobody watching
        int index = 0;
        while (KeepGarrison.troop(plan, index) != KeepGarrison.Troop.HALLEBARDIER)
            index++;
        int post = index;
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var mob : level.getEntitiesOfClass(FallenHallebardier.class, new AABB(node.x(), FLAT_FEET - 8, node.z(), node.x(), FLAT_FEET + 48, node.z()).inflate(KeepPlan.REACH + 8, 0, KeepPlan.REACH + 8)))
            {
                var tag = KeepGarrisons.postOf(mob);
                if (tag != null && tag[1] == post)
                    mob.kill(level);
            }
            var keep = KeepState.get(level).get(node.id());
            expect(KeepGarrison.state(keep.garrison(), post) >= KeepGarrison.FELL, "A post whose troop died should count it fallen");
            // A fresh world is younger than a re-manning takes, so the clock moves on past it, in whole garrison ticks
            long fell = level.getGameTime();
            minecraft.getWorldData().overworldData().setGameTime(fell + KeepBalance.REMAN_TICKS + KeepBalance.REMAN_GAP_TICKS + 20 - fell % 20);
            keep.setPost(post, KeepGarrison.fell(fell));
            keep.setLastReman(fell);
        });
        aimFrom(context, server, node.x() + 0.5, FLAT_FEET + 90, node.z() - 90.5, node.x() + 0.5, FLAT_FEET, node.z() + 0.5);
        waitFor(context, server, 200, "the fallen post to be manned again", minecraft ->
                KeepGarrison.state(KeepState.get(minecraft.overworld()).get(node.id()).garrison(), post) == KeepGarrison.MANNED);
    }

    /** Stands a mob still, already turned a way as it joins the level, so its clients never see it turned otherwise. */
    private static <T extends Mob> T standing(MinecraftServer minecraft, EntityType<T> type, double x, double y, double z, float yaw)
    {
        var level = minecraft.overworld();
        var mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x, y, z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        level.addFreshEntity(mob);
        return mob;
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
