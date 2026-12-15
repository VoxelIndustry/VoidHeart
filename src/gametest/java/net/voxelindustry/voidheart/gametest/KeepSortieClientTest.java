package net.voxelindustry.voidheart.gametest;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSapper;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSiegeRam;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSortieMarch;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.invasion.keep.army.SapperCharge;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.ArrayList;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A keep's sorties on a flat world. First the sapper, the ram and a charge set on a wall stand still for a close look, the ram mid-swing. Then the keep,
 * risen to its city, notices a player walled into a cobblestone hut before its gate within its reach, and once its time has come a sortie forms in its
 * courtyard, marches out and fights round the hut: a sapper sets its charge against the wall and blows a hole through it. A charge struck before it blows
 * breaks open, the wall whole. The hut built again and the sortie's sappers kept away, a second sortie's ram batters its way in. Captures the looks, the
 * hole from inside and the battered wall. Run it alone with -PgameTest=KeepSortie; the captures are keep-sortie-*.png.
 */
public class KeepSortieClientTest implements FabricClientGameTest
{
    /** How far before the gate the hut stands, past the pits and within a city's reach. */
    private static final int HUT_OUT = 64;
    private static final int HUT_HALF = 3;
    private static final int LOOK_AWAY = 160;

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
            server.runCommand("voidheart invasion breaking off");
            server.runOnServer(KeepSortieClientTest::clearTaint);
            hideGui(context, true);

            var node = nearestNode(server);
            int reach = HUT_OUT + 16;
            server.runCommand("forceload add " + (node.x() - reach) + " " + (node.z() - reach) + " " + (node.x() + LOOK_AWAY + 16) + " " + (node.z() + reach));

            looks(context, server, world, node.x() + LOOK_AWAY, node.z());

            String at = "execute positioned " + node.x() + " " + FLAT_FEET + " " + node.z() + " run voidheart invasion keep";
            server.runCommand(at);
            server.runCommand(at + " stage city");
            server.runCommand(at + " rise all");
            long seed = server.computeOnServer(minecraft -> KeepState.get(minecraft.overworld()).get(node.id()).seed());
            var plan = KeepPlan.of(seed);
            var out = plan.outward();
            var hut = new BlockPos(node.x() + out[0] * HUT_OUT, FLAT_FEET, node.z() + out[2] * HUT_OUT);

            server.runCommand("effect give @a minecraft:resistance 100000 4 true");
            server.runCommand("effect give @a minecraft:saturation 100000 0 true");
            sapped(context, server, world, node, hut, out);
            defused(context, server, hut, out);
            battered(context, server, world, node, hut, out);

            server.runCommand("gamemode creative @a");
            server.runCommand(at + " clear");
            server.runCommand("forceload remove all");
            server.runOnServer(KeepSortieClientTest::clearTaint);
            hideGui(context, false);
        }
    }

    /** A sapper with its charge on its back, a ram, and a charge set on a wall, held still; then the ram swinging its beam. */
    private static void looks(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, int x, int z)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("fill " + (x + 2) + " " + FLAT_FEET + " " + (z - 2) + " " + (x + 4) + " " + (FLAT_FEET + 2) + " " + (z - 2) + " minecraft:cobblestone");
        var ids = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var sapper = still(VoidHeartEntities.KEEP_SAPPER.create(level, EntitySpawnReason.COMMAND), x - 2.5, z + 0.5, 150);
            var ram = still(VoidHeartEntities.KEEP_SIEGE_RAM.create(level, EntitySpawnReason.COMMAND), x + 0.5, z + 1.5, 200);
            var charge = VoidHeartEntities.SAPPER_CHARGE.create(level, EntitySpawnReason.COMMAND);
            // Its blast spares anything within a far keep's reach: here, nothing
            charge.plant(new BlockPos(x + 3, FLAT_FEET, z - 2), Direction.SOUTH, new BlockPos(x + 4000, FLAT_FEET, z), null);
            level.addFreshEntity(sapper);
            level.addFreshEntity(ram);
            level.addFreshEntity(charge);
            return new UUID[] { sapper.getUUID(), ram.getUUID(), charge.getUUID() };
        });
        aimFrom(context, server, x + 0.5, FLAT_FEET + 1, z + 7.5, x + 0.5, FLAT_FEET + 0.8, z + 0.5);
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
        context.takeScreenshot("keep-sortie-look");
        // The charge comes to nothing before it blows
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(ids[2]).discard());
        aimFrom(context, server, x - 5.5, FLAT_FEET + 1.5, z - 3.5, x + 0.5, FLAT_FEET + 0.8, z + 1.5);
        server.runOnServer(minecraft -> minecraft.overworld().broadcastEntityEvent(minecraft.overworld().getEntity(ids[1]), (byte) 61));
        context.waitTicks(20);
        context.takeScreenshot("keep-sortie-ram-swing");
        server.runOnServer(minecraft ->
        {
            for (int i = 0; i < 2; i++)
                minecraft.overworld().getEntity(ids[i]).discard();
        });
        server.runCommand("fill " + (x + 2) + " " + FLAT_FEET + " " + (z - 2) + " " + (x + 4) + " " + (FLAT_FEET + 2) + " " + (z - 2) + " minecraft:air");
    }

    private static Mob still(Mob mob, double x, double z, float yaw)
    {
        mob.snapTo(x, FLAT_FEET, z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        return mob;
    }

    /** Noticed in the hut, the keep sends a sortie once its time has come, and a sapper blows a hole through the hut's wall. */
    private static void sapped(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, BlockPos hut, int[] out)
    {
        buildHut(server, hut);
        server.runCommand("gamemode survival @a");
        insideHut(context, server, hut, out);
        // Long enough since its last sortie, as a keep that has stood a while
        server.runOnServer(minecraft ->
        {
            long now = minecraft.overworld().getGameTime();
            minecraft.getWorldData().overworldData().setGameTime(now + KeepBalance.SORTIE_EVERY);
            KeepState.get(minecraft.overworld()).get(node.id()).setLastSortie(0);
        });
        waitFor(context, server, KeepBalance.SORTIE_NOTICE + 80, "the keep to send a sortie at the player in the hut", minecraft ->
                !KeepSortieMarch.members(minecraft.overworld(), KeepState.get(minecraft.overworld()).get(node.id())).isEmpty());
        server.runOnServer(minecraft ->
        {
            var sortie = KeepSortieMarch.members(minecraft.overworld(), KeepState.get(minecraft.overworld()).get(node.id()));
            expect(sortie.stream().anyMatch(mob -> mob instanceof KeepSapper), "A city's sortie should bring sappers");
            expect(sortie.stream().anyMatch(mob -> mob instanceof KeepSiegeRam), "A city's sortie should bring a ram");
            expect(sortie.stream().allMatch(mob -> mob instanceof KeepTroop troop && troop.orders() != null), "Every one of a sortie should carry its orders");
            // The ram stays home this time, so the wall is the sappers' to breach
            sortie.stream().filter(mob -> mob instanceof KeepSiegeRam).forEach(Mob::discard);
        });
        var charged = new boolean[1];
        waitFor(context, server, KeepBalance.SORTIE_MARCH + KeepBalance.SORTIE_FIGHT, () -> "a sapper's charge to blow a hole in the hut; " + sortieState(server, node, hut), minecraft ->
        {
            if (!minecraft.overworld().getEntitiesOfClass(SapperCharge.class, new AABB(hut).inflate(8)).isEmpty())
                charged[0] = true;
            return charged[0] && holes(minecraft, hut) >= 3;
        });
        int blown = server.computeOnServer(minecraft -> holes(minecraft, hut));
        expect(blown >= 6, "A charge should blow a hole about three wide and three high through the hut's wall, " + blown + " blocks gone");
        facingHole(context, server, hut);
        // The client takes the broken blocks a few ticks after the server, then meshes their chunk again
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("keep-sortie-breach");
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> KeepSortieMarch.disband(minecraft.overworld(), KeepState.get(minecraft.overworld()).get(node.id())));
    }

    /** A charge struck before it blows breaks open, its wall whole. */
    private static void defused(ClientGameTestContext context, TestServerContext server, BlockPos hut, int[] out)
    {
        buildHut(server, hut);
        var wall = hut.offset(out[0] * -HUT_HALF, 0, out[2] * -HUT_HALF);
        var face = Direction.getApproximateNearest(-out[0], 0, -out[2]);
        var id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var charge = VoidHeartEntities.SAPPER_CHARGE.create(level, EntitySpawnReason.COMMAND);
            charge.plant(wall, face, new BlockPos(hut.getX() + 4000, FLAT_FEET, hut.getZ()), null);
            level.addFreshEntity(charge);
            return charge.getUUID();
        });
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            level.getEntity(id).hurtServer(level, level.damageSources().playerAttack(player), 1);
        });
        context.waitTicks(KeepBalance.CHARGE_FUSE + 10);
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getEntity(id) == null, "A struck charge should break open");
            expect(holes(minecraft, hut) == 0, "A charge struck before it blows should leave its wall whole; " + gaps(minecraft, hut));
        });
    }

    /** A second sortie, its sappers kept away, and its ram batters its way into the hut. */
    private static void battered(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node, BlockPos hut, int[] out)
    {
        buildHut(server, hut);
        server.runCommand("gamemode survival @a");
        insideHut(context, server, hut, out);
        server.runCommand("execute as @p at @p run voidheart invasion keep sortie now");
        var swung = new boolean[1];
        waitFor(context, server, KeepBalance.SORTIE_MARCH + KeepBalance.SORTIE_FIGHT, "the ram to batter its way into the hut", minecraft ->
        {
            var level = minecraft.overworld();
            var keep = KeepState.get(level).get(node.id());
            var sortie = new ArrayList<>(KeepSortieMarch.members(level, keep));
            sortie.stream().filter(mob -> mob instanceof KeepSapper).forEach(Mob::discard);
            expect(level.getEntitiesOfClass(SapperCharge.class, new AABB(hut).inflate(12)).isEmpty(), "No charge should be set while the ram batters");
            for (var mob : sortie)
            {
                if (mob instanceof KeepSiegeRam ram && ram.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(hut)) < 36)
                    swung[0] = true;
            }
            return holes(minecraft, hut) > 0;
        });
        expect(swung[0], "The ram should have come up to the hut");
        facingHole(context, server, hut);
        // The client takes the broken blocks a few ticks after the server, then meshes their chunk again
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("keep-sortie-battered");
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> KeepSortieMarch.disband(minecraft.overworld(), KeepState.get(minecraft.overworld()).get(node.id())));
    }

    /** Where each of a keep's sortie stands and what it is about, for a failure's message. */
    private static String sortieState(TestServerContext server, LeyNode node, BlockPos hut)
    {
        return server.computeOnServer(minecraft ->
        {
            var line = new StringBuilder("hut at " + hut.toShortString() + ", holes " + holes(minecraft, hut) + ":");
            for (var mob : KeepSortieMarch.members(minecraft.overworld(), KeepState.get(minecraft.overworld()).get(node.id())))
            {
                var troop = (KeepTroop) mob;
                line.append(String.format(" %s at %s %s target %s%s;", mob.getType().toShortString(), mob.blockPosition().toShortString(),
                        troop.orders() == null ? "no orders" : troop.orders().phase(), mob.getTarget() == null ? "none" : mob.getTarget().getName().getString(),
                        mob instanceof KeepSapper sapper && sapper.carrying() ? " carrying" : ""));
            }
            return line.toString();
        });
    }

    /** A cobblestone hut around a place, walls three high under a roof, its floor the land. */
    private static void buildHut(TestServerContext server, BlockPos hut)
    {
        int x = hut.getX();
        int z = hut.getZ();
        int y = hut.getY();
        server.runCommand("fill " + (x - HUT_HALF) + " " + y + " " + (z - HUT_HALF) + " " + (x + HUT_HALF) + " " + (y + 3) + " " + (z + HUT_HALF) + " minecraft:cobblestone");
        server.runCommand("fill " + (x - HUT_HALF + 1) + " " + y + " " + (z - HUT_HALF + 1) + " " + (x + HUT_HALF - 1) + " " + (y + 2) + " " + (z + HUT_HALF - 1) + " minecraft:air");
        server.runCommand("kill @e[type=item]");
    }

    /** The player at the hut's middle, looking at its wall toward the keep. */
    private static void insideHut(ClientGameTestContext context, TestServerContext server, BlockPos hut, int[] out)
    {
        aimFrom(context, server, hut.getX() + 0.5 + out[0], hut.getY(), hut.getZ() + 0.5 + out[2],
                hut.getX() + 0.5 - out[0] * HUT_HALF, hut.getY() + 1, hut.getZ() + 0.5 - out[2] * HUT_HALF);
    }

    /** The player across the hut from the first gap in its walls, looking at it. */
    private static void facingHole(ClientGameTestContext context, TestServerContext server, BlockPos hut)
    {
        var gap = server.computeOnServer(minecraft ->
        {
            for (int dy = 0; dy <= 2; dy++)
            {
                for (int dx = -HUT_HALF; dx <= HUT_HALF; dx++)
                {
                    for (int dz = -HUT_HALF; dz <= HUT_HALF; dz++)
                    {
                        if ((Math.abs(dx) == HUT_HALF || Math.abs(dz) == HUT_HALF) && !minecraft.overworld().getBlockState(hut.offset(dx, dy, dz)).is(Blocks.COBBLESTONE))
                            return hut.offset(dx, 0, dz);
                    }
                }
            }
            return hut;
        });
        int dx = Integer.signum(gap.getX() - hut.getX());
        int dz = Integer.signum(gap.getZ() - hut.getZ());
        aimFrom(context, server, hut.getX() + 0.5 - dx * 2, hut.getY(), hut.getZ() + 0.5 - dz * 2, gap.getX() + 0.5, hut.getY() + 1.2, gap.getZ() + 0.5, 2);
    }

    private static String gaps(MinecraftServer minecraft, BlockPos hut)
    {
        var line = new StringBuilder();
        for (int dx = -HUT_HALF; dx <= HUT_HALF; dx++)
            for (int dz = -HUT_HALF; dz <= HUT_HALF; dz++)
                for (int dy = 0; dy <= 2; dy++)
                {
                    var state = minecraft.overworld().getBlockState(hut.offset(dx, dy, dz));
                    if ((Math.abs(dx) == HUT_HALF || Math.abs(dz) == HUT_HALF) && !state.is(Blocks.COBBLESTONE))
                        line.append(dx).append(',').append(dy).append(',').append(dz).append('=').append(state.getBlock().getDescriptionId()).append(' ');
                }
        return line.toString();
    }

    /** How many blocks of the hut's walls are gone. */
    private static int holes(MinecraftServer minecraft, BlockPos hut)
    {
        var level = minecraft.overworld();
        int gone = 0;
        for (int dx = -HUT_HALF; dx <= HUT_HALF; dx++)
        {
            for (int dz = -HUT_HALF; dz <= HUT_HALF; dz++)
            {
                if (Math.abs(dx) != HUT_HALF && Math.abs(dz) != HUT_HALF)
                    continue;
                for (int dy = 0; dy <= 2; dy++)
                {
                    if (!level.getBlockState(hut.offset(dx, dy, dz)).is(Blocks.COBBLESTONE))
                        gone++;
                }
            }
        }
        return gone;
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
