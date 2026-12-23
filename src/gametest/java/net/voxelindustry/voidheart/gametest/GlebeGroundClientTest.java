package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachGrowth;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.RibPlan;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the Glebe takes from the ground it stands on. A Blood-fed strain starves until a survival player pours black blood over it, then grows twice as fast
 * as a merely fed one, still does once the world is loaded again, and drinks from a pool but not from what the Weeper's Veil spills; another strain leaves
 * the bottle full. A Seep-fed Overgrows strain ripens beside a real breach's flesh and takes ground back from it, but never where its ribs stand.
 */
public class GlebeGroundClientTest implements FabricClientGameTest
{
    private static final BlockPos BLOOD = new BlockPos(40, FLAT_FEET, 0);
    private static final BlockPos LIGHT = new BlockPos(46, FLAT_FEET, 0);
    private static final BlockPos POOL  = new BlockPos(70, FLAT_FEET, 0);
    private static final int      STEPS = 8;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                flesh(context, server);
                blood(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(minecraft -> expect(GlebeState.get(minecraft.overworld()).groundFed(minecraft.overworld(), BLOOD, Allele.BLOOD),
                    "black blood poured before the world was saved should still feed the strain once it loads"));
        }
    }

    private static void blood(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 43.5, FLAT_FEET + 3, -4.5, 43.5, FLAT_FEET, 0.5, 20);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            glebe.plant(level, strain(Allele.SESSILE, Allele.BLOOD, Allele.YIELDS), BLOOD, null);
            glebe.plant(level, strain(Allele.SESSILE, Allele.LIGHT, Allele.YIELDS), LIGHT, null);
            glebe.grow(level, 4);
            expect(age(glebe, BLOOD) == 0, "a Blood-fed strain should starve with no black blood by it, grew to " + age(glebe, BLOOD));
            int light = age(glebe, LIGHT);

            var player = player(minecraft);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var hand = InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, new ItemStack(VoidHeartItems.BLACK_BLOOD));
            useOn(player, LIGHT);
            expect(player.getMainHandItem().is(VoidHeartItems.BLACK_BLOOD), "a strain that doesn't live on blood should leave the bottle full");
            useOn(player, BLOOD);
            expect(player.getMainHandItem().is(Items.GLASS_BOTTLE), "pouring the blood should leave the bottle, left " + player.getMainHandItem());
            player.setItemInHand(hand, new ItemStack(VoidHeartItems.BLACK_BLOOD));
            useOn(player, BLOOD);
            expect(player.getMainHandItem().is(VoidHeartItems.BLACK_BLOOD), "ground just drenched should refuse another bottle");
            player.setItemInHand(hand, ItemStack.EMPTY);
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);

            glebe.grow(level, STEPS);
            expect(age(glebe, LIGHT) == light + STEPS, "the Light-fed cell should have grown " + STEPS + " steps");
            expect(age(glebe, BLOOD) == 2 * STEPS, "on black blood the cell should grow twice as fast, grew " + age(glebe, BLOOD) + " in " + STEPS + " steps");

            // A pool is laid and read in one go, before it dries with no Weeping over it
            expect(!glebe.groundFed(level, POOL, Allele.BLOOD), "bare ground should not feed a Blood strain");
            var pool = ShoresContent.BLACK_BLOOD_POOL.defaultBlockState();
            level.setBlockAndUpdate(POOL.east(3), pool.setValue(BlackBloodPoolBlock.SPILLED, true));
        });
        context.waitTicks(1);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            expect(!glebe.groundFed(level, POOL, Allele.BLOOD), "blood spilled by the Veil should feed nothing");
            level.setBlockAndUpdate(POOL.west(3), ShoresContent.BLACK_BLOOD_POOL.defaultBlockState());
        });
        context.waitTicks(1);
        expect(server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).groundFed(minecraft.overworld(), POOL, Allele.BLOOD)),
                "a pool of black blood near should feed a Blood strain");
        context.waitTicks(20);
        context.takeScreenshot("glebe-ground-blood");
    }

    private static void flesh(ClientGameTestContext context, TestServerContext server)
    {
        var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
        expect(node != null, "Expected a ley lattice in the overworld");
        int x = node.x(), z = node.z();
        server.runCommand("forceload add " + (x - 48) + " " + (z - 48) + " " + (x + 48) + " " + (z + 48));
        aimFrom(context, server, x + 20.5, FLAT_FEET + 9, z + 20.5, x + 0.5, FLAT_FEET, z + 0.5, 40);
        server.runCommand("execute as @a run voidheart invasion break");
        double held = server.computeOnServer(minecraft -> breach(minecraft.overworld(), node).mass());
        server.runCommand("execute as @a run voidheart invasion mass " + (InvasionBalance.RIB_MASS[2] - held + 0.01));
        server.runCommand("execute as @a run voidheart invasion grow");
        waitFor(context, server, 400, () -> "the breach should raise three ribs and take its reach", minecraft ->
        {
            var breach = breach(minecraft.overworld(), node);
            return breach.ribs() >= 3 && breach.front() >= BreachShapes.front(breach).within(BreachGrowth.reach(breach.ribs()));
        });
        context.waitTicks(10);

        var changes = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            var before = fleshAround(level, x, z);
            // Two plots cut into the flesh, one astride the edge of the ribs' ground and one well outside it
            int near = (int) Math.ceil(RibPlan.GROUND_REACH), far = near + 6;
            for (int out : new int[] { near, far })
            {
                var cell = openGround(level, x + out, z);
                level.setBlockAndUpdate(cell.below(), Blocks.GRASS_BLOCK.defaultBlockState());
                level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
                before.remove(cell.below());
                expect(glebe.groundFed(level, cell, Allele.SEEP), "a breach's flesh should feed a Seep strain beside it at " + cell.toShortString());
                glebe.plant(level, strain(Allele.RUNNER, Allele.SEEP, Allele.OVERGROWS), cell, null);
            }
            // In one tick, so the breach takes nothing back meanwhile
            glebe.grow(level, GlebeBalance.RIPE_STEPS * 12);
            int ribs = 0, outside = 0;
            for (var pos : before)
            {
                if (level.getBlockState(pos).is(InvasionContent.BREACH_FLESH) || level.getBlockState(pos).is(InvasionContent.BREACH_GRISTLE)
                    || level.getBlockState(pos).is(InvasionContent.BREACH_BONE))
                    continue;
                double dx = pos.getX() - x, dz = pos.getZ() - z;
                if (dx * dx + dz * dz <= RibPlan.GROUND_REACH * RibPlan.GROUND_REACH)
                    ribs++;
                else
                    outside++;
            }
            return new int[] { ribs, outside, before.size() };
        });
        aimFrom(context, server, x + 26.5, FLAT_FEET + 10, z + 10.5, x + 14.5, FLAT_FEET, z + 0.5, 5);
        context.takeScreenshot("glebe-ground-flesh");
        expect(changes[1] > 0, "the glebe should have turned some of the breach's " + changes[2] + " blocks of flesh back to soil");
        expect(changes[0] == 0, "no flesh in the ribs' ground should ever turn, " + changes[0] + " blocks did");

        // Left to itself the breach stands on, and takes ground again
        int left = server.computeOnServer(minecraft -> fleshAround(minecraft.overworld(), x, z).size());
        waitFor(context, server, 2000, () -> "the breach should take back some of the ground it lost", minecraft -> fleshAround(minecraft.overworld(), x, z).size() > left);
    }

    private static Breach breach(ServerLevel level, LeyNode node)
    {
        return BreachState.get(level).breach(node.id());
    }

    private static Set<BlockPos> fleshAround(ServerLevel level, int x, int z)
    {
        var found = new HashSet<BlockPos>();
        for (var pos : BlockPos.betweenClosed(x - 40, FLAT_GROUND - 4, z - 40, x + 40, FLAT_GROUND + 1, z + 40))
        {
            var state = level.getBlockState(pos);
            if (state.is(InvasionContent.BREACH_FLESH) || state.is(InvasionContent.BREACH_GRISTLE) || state.is(InvasionContent.BREACH_BONE))
                found.add(pos.immutable());
        }
        return found;
    }

    /** The first open block over the ground of a column. */
    private static BlockPos openGround(ServerLevel level, int x, int z)
    {
        var at = new BlockPos(x, FLAT_FEET + 3, z);
        while (!level.getBlockState(at.below()).isSolidRender())
            at = at.below();
        return at;
    }

    private static Genome strain(Allele spread, Allele feed, Allele rivalry)
    {
        return Genome.pure(Allele.CARPET, spread, feed, Allele.NOTHING, Allele.INERT, rivalry, Allele.FIXED);
    }

    private static int age(GlebeState glebe, BlockPos pos)
    {
        var cell = glebe.glebe().cell(pos.asLong());
        return cell == null ? -1 : cell.age();
    }
}
