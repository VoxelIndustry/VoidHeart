package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.worm.Jormungandr;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A sea worm and its breach's raft: it swims under the raft, goes after a player standing on it of its own accord, bursts up through it to swallow
 * them and leaves a hole of open water where it rose. Run it alone with -PgameTest=BreachWormRaft.
 */
public class BreachWormRaftClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs true");
            server.runCommand("gamemode creative @a");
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

            // A pool six deep, walled in glass, off the breach, rafted over its east half as a breach lays it
            int px = x + 52, pz = z, floor = FLAT_GROUND, raftY = floor + 6;
            server.runCommand("fill " + (px - 25) + " " + (floor + 1) + " " + (pz - 25) + " " + (px + 25) + " " + (floor + 7) + " " + (pz + 25) + " minecraft:glass");
            server.runCommand("fill " + (px - 24) + " " + (floor + 1) + " " + (pz - 24) + " " + (px + 24) + " " + (floor + 6) + " " + (pz + 24) + " minecraft:water");
            server.runCommand("fill " + (px - 24) + " " + (floor + 7) + " " + (pz - 24) + " " + (px + 24) + " " + (floor + 7) + " " + (pz + 24) + " minecraft:air");
            server.runCommand("fill " + px + " " + raftY + " " + (pz - 24) + " " + (px + 24) + " " + raftY + " " + (pz + 24) + " voidheart:breach_bloat");

            server.runCommand("execute as @a at @a run voidheart invasion worm wait");
            server.runCommand("execute as @a at @a run voidheart invasion worm summon sea");
            waitFor(context, server, 40, "Expected a sea worm", minecraft -> worm(minecraft) != null && worm(minecraft).isSea());
            // Under the raft, it swims rather than sticks
            server.runCommand("tp @e[type=voidheart:jormungandr] " + (px + 18.5) + " " + (floor + 3) + " " + (pz + 10.5));
            context.waitTicks(60);
            var moved = server.computeOnServer(minecraft -> worm(minecraft).position());
            expect(Math.hypot(moved.x - (px + 18.5), moved.z - (pz + 10.5)) > 3, "Expected the sea worm to swim under the raft, at " + moved);

            // A player standing on the raft, which it goes after of its own accord
            var stand = new BlockPos(px + 12, raftY + 1, pz);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.setGameMode(GameType.SURVIVAL);
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                player.teleportTo(minecraft.overworld(), stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), 0, 0, false);
            });
            server.runCommand("tp @e[type=voidheart:jormungandr] " + (px + 4.5) + " " + (floor + 3) + " " + (pz + 6.5));
            waitFor(context, server, 600, "Expected the sea worm to burst up through the raft and swallow the player on it",
                    minecraft -> player(minecraft).level().dimension() == VoidDungeons.WORLD_KEY);

            int[] hole = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                int water = 0, raft = 0;
                for (int dx = -4; dx <= 4; dx++)
                    for (int dz = -4; dz <= 4; dz++)
                    {
                        var at = new BlockPos(stand.getX() + dx, raftY, stand.getZ() + dz);
                        if (level.getBlockState(at).is(Blocks.WATER))
                            water++;
                        else if (level.getBlockState(at).is(InvasionContent.BREACH_BLOAT))
                            raft++;
                    }
                return new int[] { water, raft };
            });
            expect(hole[0] >= 9, "Expected a hole of open water torn in the raft where it rose, found " + hole[0] + " water and " + hole[1] + " raft");
            expect(hole[1] > 0, "Expected the raft round the hole left standing");
            // Back out of the belly, over the pool, to look at the hole
            server.runCommand("gamemode creative @a");
            server.runCommand("execute as @a run voidheart invasion worm leave");
            server.runCommand("effect clear @a");
            waitFor(context, server, 100, "Expected the player out of the belly", minecraft -> player(minecraft).level().dimension() == net.minecraft.world.level.Level.OVERWORLD);
            server.runCommand("execute in minecraft:overworld run tp @a " + (stand.getX() - 9.5) + " " + (raftY + 12) + " " + (stand.getZ() - 9.5));
            fly(server);
            context.waitFor(minecraft -> minecraft.level != null && minecraft.level.dimension() == net.minecraft.world.level.Level.OVERWORLD, 200);
            context.waitTicks(20);
            world.getConnection().waitForChunksRender();
            var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                aimFrom(context, server, stand.getX() - 10, raftY + 12, stand.getZ() - 10, stand.getX(), raftY, stand.getZ(), 5);
                context.takeScreenshot("breach-worm-raft-hole");
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            }
        }
    }

    private static void fly(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAbilities().flying = true;
            player(minecraft).onUpdateAbilities();
        });
    }

    private static Jormungandr worm(MinecraftServer minecraft)
    {
        for (var entity : minecraft.overworld().getAllEntities())
            if (entity instanceof Jormungandr worm && worm.isAlive())
                return worm;
        return null;
    }
}
