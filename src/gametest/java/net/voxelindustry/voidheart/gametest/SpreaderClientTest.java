package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;
import net.voxelindustry.voidheart.common.invasion.BileTentacle;
import net.voxelindustry.voidheart.common.invasion.BreachCocoon;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.CocoonWalls;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.InfestationState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.Spreader;
import net.voxelindustry.voidheart.client.render.invasion.SwarmClient;
import net.voxelindustry.voidheart.common.invasion.Swarm;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * Spreaders, the infestations they plant and the swarm over them, round a grown breach: a spreader's cocoon hangs from a wall; a ripe one lets out a
 * spreader in place of a shoggoth, which drifts some blocks over the ground out to untainted land and plants a nexus there; the nexus turns the land
 * round it to flesh for its breach, dissolves a chicken and turns a horse into a gorger; and the swarm over it strikes a player flying there, not one on
 * the ground. Run it alone with -PgameTest=Spreader.
 */
public class SpreaderClientTest implements FabricClientGameTest
{
    // Where the spreader's cocoon is put down, on the breach's flesh, and how far past the flesh's reach the spreader is sent
    private static final int HATCH_DX = 22, HATCH_DZ = 18;
    private static final int PAST     = 30;
    // A wall to hang a cocoon from, out on clean ground the other way
    private static final int WALL_DX  = -70, WALL_DZ = 0;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            int far = InvasionBalance.REACH_LAST + PAST + InvasionBalance.NEXUS_RADIUS + 8;
            server.runCommand("forceload add " + (x - far) + " " + (z - 40) + " " + (x + far) + " " + (z + 40));
            aimFrom(context, server, x + 14.5, FLAT_FEET + 4, z + 14.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 40);
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            server.runCommand("execute as @a run voidheart invasion mass " + InvasionBalance.RIB_MASS[InvasionBalance.RIBS - 1]);
            server.runCommand("execute as @a run voidheart invasion grow");
            waitFor(context, server, 400, "Every rib should stand", minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach != null && breach.ribs() == InvasionBalance.RIBS;
            });
            context.waitTicks(40);
            hideGui(context, true);

            checkWallCocoon(context, server, x, z, node.id());
            var spot = checkFlight(context, server, x, z);
            checkNexus(context, server, spot, node.id());
            checkSwarm(context, server, spot);
            checkDelete(context, server, x, z, spot, node.id());
            server.runCommand("gamemode creative @a");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * A spreader's cocoon finds a wall near where it is spun and hangs from it.
     */
    private static void checkWallCocoon(ClientGameTestContext context, TestServerContext server, int x, int z, long node)
    {
        int wx = x + WALL_DX, wz = z + WALL_DZ;
        server.runCommand("fill " + (wx - 2) + " " + FLAT_FEET + " " + wz + " " + (wx + 2) + " " + (FLAT_FEET + 3) + " " + wz + " minecraft:stone_bricks");
        context.waitTicks(5);
        var cling = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var wall = CocoonWalls.find(level, new BlockPos(wx, FLAT_FEET, wz + 2), level.getRandom());
            expect(wall != null, "A wall should be found next to the stone bricks");
            var cocoon = BreachCocoon.spin(level, wall.at(), 0, node, 0.6F, true, wall.toward());
            expect(cocoon != null && cocoon.holdsSpreader() && cocoon.cling() == wall.toward(), "The cocoon should hang from the wall holding a spreader");
            return wall;
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var cocoon = minecraft.overworld().getEntitiesOfClass(BreachCocoon.class, new AABB(BlockPos.containing(cling.at())).inflate(2)).getFirst();
            expect(cocoon.position().distanceTo(cling.at()) < 0.2, "The cocoon should stay where it hangs, is at " + cocoon.position() + " not " + cling.at());
        });
        var at = cling.at();
        var out = Vec3.atLowerCornerOf(cling.toward().getOpposite().getUnitVec3i());
        aimFrom(context, server, at.x + out.x * 4 + 2, at.y + 0.5, at.z + out.z * 4 + 2, at.x, at.y + 0.3, at.z, 20);
        context.takeScreenshot("spreader-cocoon-wall");
        aimFrom(context, server, at.x + out.x * 3 - out.z * 3, at.y + 0.4, at.z + out.z * 3 + out.x * 3, at.x, at.y + 0.3, at.z, 10);
        context.takeScreenshot("spreader-cocoon-wall-side");
        server.runCommand("kill @e[type=voidheart:breach_cocoon]");
    }

    /**
     * A ripe spreader's cocoon lets out a spreader and no shoggoth; sent out past the flesh, it drifts five to seven blocks over the ground and plants a
     * nexus where it stops.
     */
    private static Vec3 checkFlight(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        int hx = x + HATCH_DX, hz = z + HATCH_DZ;
        server.runCommand("execute positioned " + (hx + 0.5) + " " + FLAT_FEET + " " + (hz + 0.5) + " rotated 0 0 run voidheart invasion cocoon 98 spreader");
        aimFrom(context, server, hx + 0.5, FLAT_FEET + 2, hz + 7.5, hx + 0.5, FLAT_FEET + 1, hz + 0.5, 10);
        waitFor(context, server, 400, "The ripe spreader's cocoon should hatch", minecraft ->
                !minecraft.overworld().getEntitiesOfClass(Spreader.class, around(hx, hz, 8)).isEmpty());
        context.waitTicks(10);
        context.takeScreenshot("spreader-hatched");
        var spot = new Vec3(x + InvasionBalance.REACH_LAST + PAST + 0.5, 0, z + 0.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getEntitiesOfClass(LesserShoggoth.class, around(hx, hz, 8)).isEmpty(), "A spreader's cocoon should let out no shoggoth");
            level.getEntitiesOfClass(Spreader.class, around(hx, hz, 8)).getFirst().seek(spot);
        });

        double low = Double.MAX_VALUE, high = 0;
        boolean shot = false;
        for (int tick = 0; tick < 1200; tick += 10)
        {
            context.waitTicks(10);
            var flight = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var spreaders = level.getEntitiesOfClass(Spreader.class, new AABB(spot.x - 120, FLAT_FEET - 8, spot.z - 60, spot.x + 20, FLAT_FEET + 40, spot.z + 60));
                if (spreaders.isEmpty())
                    return null;
                var spreader = spreaders.getFirst();
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spreader.getBlockX(), spreader.getBlockZ());
                return new double[] { spreader.getX(), spreader.getY(), spreader.getZ(), spreader.getY() - ground, spreader.hover() };
            });
            if (flight == null)
                break;
            double across = Math.hypot(spot.x - flight[0], spot.z - flight[2]);
            // Cruising once it has climbed off the cocoon and before it sinks over the spot
            if (tick >= 100 && across > 6)
            {
                low = Math.min(low, flight[3]);
                high = Math.max(high, flight[3]);
                if (!shot && across < 30)
                {
                    aimFrom(context, server, flight[0] - 2, flight[1] - 2, flight[2] + 8, flight[0], flight[1] - 0.5, flight[2], 1);
                    context.takeScreenshot("spreader-drifting");
                    aimFrom(context, server, flight[0] + 1, flight[1] - 5.5, flight[2] + 6, flight[0], flight[1] - 0.5, flight[2], 1);
                    context.takeScreenshot("spreader-drifting-below");
                    shot = true;
                }
            }
        }
        expect(shot, "The spreader should have been seen drifting toward the spot");
        expect(low >= InvasionBalance.SPREADER_HOVER_MIN - 1.2 && high <= InvasionBalance.SPREADER_HOVER_MAX + 1.2,
                "The spreader should drift five to seven blocks over the ground, was " + low + " to " + high);
        var nexus = server.computeOnServer(minecraft -> InfestationState.get(minecraft.overworld()).covering(spot.x, spot.z));
        expect(nexus != null, "The spreader should have planted a nexus at the spot");
        expect(Math.hypot(nexus.nexus().getX() + 0.5 - spot.x, nexus.nexus().getZ() + 0.5 - spot.z) < 2, "The nexus should stand at the spot, is at " + nexus.nexus());
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockState(nexus.nexus()).is(InvasionContent.FLESH_NEXUS),
                "The nexus block should stand in the ground"));
        var at = Vec3.atBottomCenterOf(nexus.nexus());
        aimFrom(context, server, at.x + 3, at.y + 2.5, at.z + 3, at.x, at.y + 1, at.z, 20);
        context.takeScreenshot("spreader-nexus-planted");
        return at;
    }

    /**
     * The nexus turns the land round it to flesh, feeding its breach; a chicken on its flesh dissolves, and a horse that stays there turns into a gorger.
     */
    private static void checkNexus(ClientGameTestContext context, TestServerContext server, Vec3 at, long node)
    {
        double before = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node).mass());
        server.runCommand("execute as @a positioned " + at.x + " " + at.y + " " + at.z + " run voidheart invasion nexus grow");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            int flesh = 0, columns = 0;
            for (int dx = -InvasionBalance.NEXUS_RADIUS; dx <= InvasionBalance.NEXUS_RADIUS; dx += 3)
                for (int dz = -InvasionBalance.NEXUS_RADIUS; dz <= InvasionBalance.NEXUS_RADIUS; dz += 3)
                {
                    if (dx * dx + dz * dz > 16 * 16)
                        continue;
                    columns++;
                    if (FleshBlocks.isFlesh(level.getBlockState(BlockPos.containing(at.x + dx, FLAT_FEET - 1, at.z + dz))))
                        flesh++;
                }
            expect(flesh > columns * 0.8, "The land round the nexus should have turned to flesh, " + flesh + " of " + columns);
            double after = BreachState.get(level).breach(node).mass();
            expect(after > before, "What the nexus turned should feed its breach, mass " + before + " then " + after);
        });
        aimFrom(context, server, at.x + 18, at.y + 14, at.z + 18, at.x, at.y, at.z, 20);
        context.takeScreenshot("spreader-infestation");

        int cx = (int) Math.floor(at.x) + 6, cz = (int) Math.floor(at.z);
        int hx = (int) Math.floor(at.x) - 6, hz = (int) Math.floor(at.z);
        server.runCommand("summon minecraft:chicken " + (cx + 0.5) + " " + FLAT_FEET + " " + (cz + 0.5) + " {NoAI:1b}");
        server.runCommand("summon minecraft:horse " + (hx + 0.5) + " " + FLAT_FEET + " " + (hz + 0.5) + " {attributes:[{id:\"minecraft:movement_speed\",base:0.0}]}");
        aimFrom(context, server, at.x, at.y + 3, at.z + 9, at.x, at.y + 0.5, at.z, 20);
        double fed = server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node).mass());
        context.takeScreenshot("spreader-nexus-mobs");
        waitFor(context, server, 200, "The chicken on the nexus's flesh should dissolve", minecraft ->
                minecraft.overworld().getEntitiesOfClass(Chicken.class, around(cx, cz, 3)).isEmpty());
        server.runOnServer(minecraft ->
        {
            double after = BreachState.get(minecraft.overworld()).breach(node).mass();
            expect(after > fed, "The dissolved chicken should feed the breach, mass " + fed + " then " + after);
        });
        waitFor(context, server, InvasionBalance.NEXUS_TURN_TICKS + 100, "The horse should turn into a gorger", minecraft ->
                minecraft.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.equine.Horse.class, around(hx, hz, 4)).isEmpty()
                        && !minecraft.overworld().getEntitiesOfClass(Gorger.class, around(hx, hz, 4)).isEmpty());
        context.waitTicks(10);
        context.takeScreenshot("spreader-horse-turned");
        server.runCommand("kill @e[type=voidheart:gorger]");
    }

    /**
     * Clouds of gnats gather over the infestation; the swarm strikes a survival player flying there, its nearest cloud pouring onto them, and lets
     * them be on the ground.
     */
    private static void checkSwarm(ClientGameTestContext context, TestServerContext server, Vec3 at)
    {
        server.runCommand("effect give @a minecraft:regeneration 60 0 true");
        aimFrom(context, server, at.x + 18, at.y + 4, at.z + 18, at.x, at.y + 6, at.z, 1);
        context.waitFor(minecraft -> SwarmClient.clouds() > 0 && SwarmClient.gnats() >= 300, 600);
        context.waitTicks(60);
        for (int frame = 0; frame < 3; frame++)
        {
            context.takeScreenshot("spreader-swarm-clouds-" + frame);
            context.waitTicks(4);
        }
        aimFrom(context, server, at.x + 7, at.y + 6, at.z + 7, at.x, at.y + 6, at.z, 1);
        context.takeScreenshot("spreader-swarm-close");

        server.runCommand("gamemode survival @a");
        aimFrom(context, server, at.x + 5, at.y + 9, at.z + 5, at.x - 4, at.y + 6, at.z - 4, 1);
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.setHealth(player.getMaxHealth());
        });
        context.waitFor(minecraft -> SwarmClient.hunting(), 200);
        context.waitTicks(25);
        context.takeScreenshot("spreader-swarm-attack");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(2);
        context.takeScreenshot("spreader-swarm-attack-outside");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            var player = GameTestKit.player(minecraft);
            var source = player.getLastDamageSource();
            expect(source != null && source.is(Swarm.DAMAGE), "A player flying over the infestation should be struck by the swarm, last hurt by " + source);
            expect(player.gameMode() == GameType.SURVIVAL, "The player should be in survival");
            player.getAbilities().flying = false;
            player.getAbilities().mayfly = false;
            player.onUpdateAbilities();
            player.teleportTo(at.x + 5, at.y, at.z + 5);
        });
        context.waitTicks(80);
        server.runOnServer(minecraft ->
        {
            var source = GameTestKit.player(minecraft).getLastDamageSource();
            expect(source == null || !source.is(Swarm.DAMAGE), "A player on the ground should be let be by the swarm, last hurt by " + source);
        });
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }

    /**
     * Deleting the invasion takes its breach, its infestations, every block they grew and every creature of theirs, and lays dirt under grass where
     * the flesh lay.
     */
    private static void checkDelete(ClientGameTestContext context, TestServerContext server, int x, int z, Vec3 spot, long node)
    {
        server.runCommand("execute as @a run voidheart invasion cocoon 50");
        server.runCommand("execute as @a run voidheart invasion gorger");
        context.waitTicks(5);
        server.runCommand("execute as @a positioned " + x + " " + FLAT_FEET + " " + z + " run voidheart invasion delete");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(BreachState.get(level).breach(node) == null, "The deleted breach should be gone");
            expect(InfestationState.get(level).all().stream().noneMatch(infestation -> infestation.node() == node), "Its infestations should be gone");
            int reach = InvasionBalance.REACH_LAST + PAST + InvasionBalance.NEXUS_RADIUS + 8;
            var box = new AABB(x - reach, level.getMinY(), z - reach, x + reach, level.getMaxY(), z + reach);
            for (var kind : List.of(Gorger.class, BreachCocoon.class, Spreader.class, BileTentacle.class))
                expect(level.getEntitiesOfClass(kind, box).isEmpty(), "No " + kind.getSimpleName() + " of the deleted invasion should be left");
            int left = 0;
            var where = new StringBuilder();
            var pos = new BlockPos.MutableBlockPos();
            for (int bx = x - reach; bx <= x + reach; bx++)
                for (int bz = z - reach; bz <= z + reach; bz++)
                    for (int y = FLAT_GROUND - 6; y <= FLAT_FEET + 24; y++)
                    {
                        var state = level.getBlockState(pos.set(bx, y, bz));
                        if (FleshBlocks.isFlesh(state) || state.is(InvasionContent.BREACH_ACID))
                        {
                            if (left < 12)
                                where.append(' ').append(bx - x).append(',').append(y).append(',').append(bz - z).append('=').append(state.getBlock().getDescriptionId());
                            left++;
                        }
                    }
            expect(left == 0, left + " blocks of the deleted invasion are left, from the breach:" + where);
            expect(level.getBlockState(BlockPos.containing(spot.x, FLAT_GROUND, spot.z)).is(Blocks.GRASS_BLOCK),
                    "Flesh ground should turn back to grass on top");
        });
        aimFrom(context, server, x + 14.5, FLAT_FEET + 8, z + 14.5, x + 0.5, FLAT_FEET, z + 0.5, 10);
        context.takeScreenshot("spreader-deleted");
        context.waitTicks(100);
        context.takeScreenshot("spreader-deleted-later");
    }

    private static AABB around(int x, int z, double reach)
    {
        return new AABB(new BlockPos(x, FLAT_FEET, z)).inflate(reach, 24, reach);
    }
}
