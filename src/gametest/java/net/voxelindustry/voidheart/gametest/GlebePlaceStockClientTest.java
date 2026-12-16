package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowth;
import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowthBlock;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresWeeds;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusWeeds;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.Comparator;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The far places sprout their own wild growth as they are written: in each Daedalus theme but the writhing, a patch stands where the district's plan
 * says, clinging to its stone, and moss sweats down the walls under the Underway's steam mains. The sickle cuts each for a scion bearing that place's
 * signature genes. On the Shores, wrack lines the tide's highest reach and blood rushes stand on the ash.
 */
public class GlebePlaceStockClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int DOMINION = 3;
    private static final int[] FACE_DX = { 0, 0, 0, 0, -1, 1 };
    private static final int[] FACE_DY = { -1, 1, 0, 0, 0, 0 };
    private static final int[] FACE_DZ = { 0, 0, -1, 1, 0, 0 };

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule spawn_mobs false");

            for (var theme : DaedalusTheme.values())
            {
                var growth = DaedalusWeeds.growthOf(theme);
                if (growth == null)
                    continue;
                var name = theme.name().toLowerCase(java.util.Locale.ROOT);
                server.runCommand("execute as @a run voidheart daedalus visit " + name);
                context.waitTicks(20);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

                var patch = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var plan = DistrictPlans.get(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ()));
                    return plan.weeds().stream().filter(weed -> weed.face() != 1)
                            .min(Comparator.comparingDouble(weed -> player.distanceToSqr(weed.x(), weed.y(), weed.z()))).orElse(null);
                });
                expect(patch != null, "the " + name + " district the player stands in sprouted no growth");
                var pos = new BlockPos(patch.x(), patch.y(), patch.z());
                // Stand two blocks off the face it clings to, a little higher on a wall, and look at it
                double feetX = patch.x() + 0.5 - FACE_DX[patch.face()] * 2;
                double feetY = patch.y() - FACE_DY[patch.face()] * 2 + (FACE_DY[patch.face()] == 0 ? -0.6 : -1.2);
                double feetZ = patch.z() + 0.5 - FACE_DZ[patch.face()] * 2;
                var dimension = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).dimension().identifier().toString());
                server.runCommand("execute in " + dimension + " run tp @a " + aimedPose(feetX, feetY, feetZ, patch.x() + 0.5, patch.y() + 0.5, patch.z() + 0.5));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                });
                context.waitTicks(3);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitFor(context, server, CHUNK_TIMEOUT_TICKS, () -> "the " + name + " growth should stand at " + pos + ", found "
                        + server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(pos)), minecraft ->
                        VoidDaedalus.level(minecraft).getBlockState(pos).getBlock() instanceof PlaceGrowthBlock block && block.growth == growth);
                // Past the district's title
                context.waitTicks(120);
                context.takeScreenshot("glebe-place-" + growth.id);

                var used = server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
                    var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
                    return player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit) + " in "
                           + player.level().dimension() + " at " + player.blockPosition() + " leaving " + player.level().getBlockState(pos)
                           + " items " + player.level().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(8)).size();
                });
                context.waitTicks(3);
                var cut = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2),
                        item -> item.getItem().is(GlebeContent.SCION)).stream().map(item -> ScionItem.genome(item.getItem())).toList());
                expect(cut.size() == 1, "the sickle gave " + cut.size() + " scions from the " + growth.id + ": " + used);
                for (var signed : growth.source.signature().entrySet())
                    expect(cut.getFirst().expressed(signed.getKey()) == signed.getValue(), "the " + growth.id + "'s scion doesn't show " + signed.getValue()
                            + ": " + cut.getFirst());
                expect(server.computeOnServer(minecraft -> !(VoidDaedalus.level(minecraft).getBlockState(pos).getBlock() instanceof PlaceGrowthBlock)),
                        "the cut " + growth.id + " stayed");
                server.runCommand("kill @e[type=item]");
            }

            // The Underway's mains sweat condensate moss down their walls
            server.runCommand("execute as @a run voidheart underway enter");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var moss = GlebeContent.PLACE_GROWTHS.get(PlaceGrowth.CONDENSATE_MOSS);
            var found = server.computeOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                var from = player(minecraft).blockPosition();
                BlockPos nearest = null;
                for (var pos : BlockPos.betweenClosed(from.getX() - 48, UnderwayLevels.LIVING_FLOOR, from.getZ() - 48, from.getX() + 48,
                        UnderwayLevels.LIVING_FLOOR + 8, from.getZ() + 48))
                {
                    if (level.isLoaded(pos) && level.getBlockState(pos).is(moss) && (nearest == null || pos.distSqr(from) < nearest.distSqr(from)))
                        nearest = pos.immutable();
                }
                return nearest;
            });
            expect(found != null, "no condensate moss grew under the mains near the fort's hatch");
            var wall = server.computeOnServer(minecraft ->
            {
                var state = VoidDaedalus.level(minecraft).getBlockState(found);
                for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL)
                {
                    if (net.minecraft.world.level.block.MultifaceBlock.hasFace(state, direction))
                        return direction;
                }
                return net.minecraft.core.Direction.NORTH;
            });
            var dimension = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).dimension().identifier().toString());
            server.runCommand("execute in " + dimension + " run tp @a " + aimedPose(found.getX() + 0.5 - wall.getStepX() * 2.5, found.getY() - 1.2,
                    found.getZ() + 0.5 - wall.getStepZ() * 2.5, found.getX() + 0.5, found.getY() + 0.5, found.getZ() + 0.5));
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.waitTicks(60);
            context.takeScreenshot("glebe-place-condensate_moss");
            cut(context, server, VoidDaedalus::level, found, PlaceGrowth.CONDENSATE_MOSS);

            // The Shores' wrack along the tide line, and rushes on the ash past the strand
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            for (var growth : new PlaceGrowth[] { PlaceGrowth.STRAND_WRACK, PlaceGrowth.BLOOD_RUSHES })
                shores(context, world, server, growth);

            // Each armillary theme with no flora of its own grows its own weed in its rooms
            for (var theme : net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme.values())
            {
                var growth = net.voxelindustry.voidheart.common.world.dungeon.DungeonWeeds.growthOf(theme);
                if (growth == null)
                    continue;
                var size = theme.comesIn(net.voxelindustry.voidheart.common.world.dungeon.DungeonSize.SMALL) ? "small" : "medium";
                server.runCommand("execute as @a run voidheart dungeon open " + size + "_" + theme.getSerializedName() + " 2");
                context.waitTicks(40);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                var block = GlebeContent.PLACE_GROWTHS.get(growth);
                BlockPos[] grew = new BlockPos[1];
                waitFor(context, server, CHUNK_TIMEOUT_TICKS, () -> "the " + theme.getSerializedName() + " bubble should grow its " + growth.id + ": "
                        + server.computeOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var address = net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress.at(player.getBlockX(), player.getBlockZ());
                    if (address == null)
                        return "the player stands in no bubble, in " + player.level().dimension() + " at " + player.blockPosition();
                    var grid = net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons.plan(minecraft.getLevel(net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons.WORLD_KEY).getSeed(), address).grid();
                    int cells = 0;
                    for (int x = 0; x < grid.width; x++)
                        for (int y = 0; y < grid.height; y++)
                            for (int z = 0; z < grid.depth; z++)
                                if (grid.material(x, y, z) == net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.WILD_GROWTH)
                                    cells++;
                    return address + " plans " + cells + " patches; player at " + player.blockPosition();
                }), minecraft ->
                {
                    var level = minecraft.getLevel(net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons.WORLD_KEY);
                    var player = player(minecraft);
                    var address = net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress.at(player.getBlockX(), player.getBlockZ());
                    if (address == null)
                        return false;
                    // The patch the plan lays nearest the player, once its chunk is loaded
                    var grid = net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons.plan(level.getSeed(), address).grid();
                    var origin = address.origin();
                    BlockPos nearest = null;
                    for (int x = 0; x < grid.width; x++)
                        for (int y = 0; y < grid.height; y++)
                            for (int z = 0; z < grid.depth; z++)
                                if (grid.material(x, y, z) == net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.WILD_GROWTH)
                                {
                                    var at = origin.offset(x, y, z);
                                    if (nearest == null || at.distSqr(player.blockPosition()) < nearest.distSqr(player.blockPosition()))
                                        nearest = at;
                                }
                    if (nearest == null)
                        return false;
                    player.teleportTo(nearest.getX() + 0.5, nearest.getY() + 1, nearest.getZ() + 0.5);
                    if (level.isLoaded(nearest) && level.getBlockState(nearest).is(block))
                        grew[0] = nearest;
                    return grew[0] != null;
                });
                var pos = grew[0];
                var face = server.computeOnServer(minecraft ->
                {
                    var state = minecraft.getLevel(net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons.WORLD_KEY).getBlockState(pos);
                    for (var direction : net.minecraft.core.Direction.values())
                    {
                        if (net.minecraft.world.level.block.MultifaceBlock.hasFace(state, direction))
                            return direction;
                    }
                    return net.minecraft.core.Direction.DOWN;
                });
                server.runCommand("execute in voidheart:dungeons run tp @a " + aimedPose(pos.getX() + 0.5 - face.getStepX() * 2 + (face.getAxis().isVertical() ? 1.5 : 0),
                        pos.getY() + (face == net.minecraft.core.Direction.DOWN ? 0.4 : -0.6), pos.getZ() + 0.5 - face.getStepZ() * 2 + (face.getAxis().isVertical() ? 1.5 : 0),
                        pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                });
                context.waitTicks(20);
                context.takeScreenshot("glebe-place-" + growth.id);
                cut(context, server, minecraft -> minecraft.getLevel(net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons.WORLD_KEY), pos, growth);
            }
        }
    }

    /** The ground the chunk writer lays at a column, its steepness taken from its four neighbours' tops as the writer does, or null where no land is. */
    private static ShoresTerrain.Ground writtenGround(ShoresPlan plan, long seed, int x, int z)
    {
        int top = ShoresTerrain.graded(plan, x, z, ShoresTerrain.top(plan, x, z));
        if (top == ShoresTerrain.NONE)
            return null;
        int steep = 0;
        for (int[] offset : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
        {
            int other = ShoresTerrain.graded(plan, x + offset[0], z + offset[1], ShoresTerrain.top(plan, x + offset[0], z + offset[1]));
            if (other != ShoresTerrain.NONE)
                steep = Math.max(steep, Math.abs(other - top));
        }
        return ShoresTerrain.ground(seed, x, z, steep);
    }

    /** Finds where the plan sprouts the growth near the landing, goes there and finds it standing, then looks at it and cuts it. */
    private static void shores(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world,
                               net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, PlaceGrowth growth)
    {
        var landing = VoidShores.landing(DOMINION);
        var spot = server.computeOnServer(minecraft ->
        {
            long seed = VoidShores.level(minecraft).getSeed();
            var plan = ShoresPlan.of(seed);
            for (int inland = 0; inland <= ShoresTerrain.MUSTERS; inland++)
            {
                for (int dx = 0; dx <= 120; dx++)
                {
                    int x = landing.getX() + dx;
                    int z = -inland;
                    var ground = writtenGround(plan, seed, x, z);
                    if (ground == null || ShoresWeeds.at(seed, x, z, ground) != growth)
                        continue;
                    if (plan.structures(ShoresTerrain.dominionNear(x)).stream().anyMatch(structure -> structure.builtSpan(x, z) != null))
                        continue;
                    return new BlockPos(x, ShoresTerrain.writtenTop(plan, x, z) + 1, z);
                }
            }
            return null;
        });
        expect(spot != null, "the plan sprouts no " + growth.id + " near the landing");
        var dimension = server.computeOnServer(minecraft -> VoidShores.level(minecraft).dimension().identifier().toString());
        server.runCommand("execute in " + dimension + " run tp @a " + aimedPose(spot.getX() + 3.5, spot.getY() + 1.5, spot.getZ() + 3.5,
                spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var block = GlebeContent.PLACE_GROWTHS.get(growth);
        BlockPos[] found = new BlockPos[1];
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "the " + growth.id + " should stand near " + spot, minecraft ->
        {
            var level = VoidShores.level(minecraft);
            for (var pos : BlockPos.betweenClosed(spot.getX() - 6, spot.getY() - 6, spot.getZ() - 6, spot.getX() + 6, spot.getY() + 6, spot.getZ() + 6))
            {
                if (level.getBlockState(pos).is(block))
                {
                    found[0] = pos.immutable();
                    return true;
                }
            }
            return false;
        });
        server.runCommand("execute in " + dimension + " run tp @a " + aimedPose(found[0].getX() + 2.5, found[0].getY() + 1, found[0].getZ() + 2.5,
                found[0].getX() + 0.5, found[0].getY() + 0.2, found[0].getZ() + 0.5));
        context.waitTicks(40);
        context.takeScreenshot("glebe-place-" + growth.id);
        cut(context, server, VoidShores::level, found[0], growth);
    }

    private static void cut(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
                            java.util.function.Function<net.minecraft.server.MinecraftServer, net.minecraft.server.level.ServerLevel> levelOf, BlockPos pos, PlaceGrowth growth)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
            useOn(player, pos);
        });
        context.waitTicks(3);
        var cut = server.computeOnServer(minecraft -> levelOf.apply(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2),
                item -> item.getItem().is(GlebeContent.SCION)).stream().map(item -> ScionItem.genome(item.getItem())).toList());
        expect(cut.size() == 1, "the sickle gave " + cut.size() + " scions from the " + growth.id);
        for (var signed : growth.source.signature().entrySet())
            expect(cut.getFirst().expressed(signed.getKey()) == signed.getValue(), "the " + growth.id + "'s scion doesn't show " + signed.getValue()
                    + ": " + cut.getFirst());
        server.runCommand("kill @e[type=item]");
    }
}
