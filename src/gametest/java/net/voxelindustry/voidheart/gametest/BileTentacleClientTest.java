package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.BileTentacle;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * Bile tentacles in a grown breach's pools: they rise in every pool, never two side by side; one grabs a pig that strays near, drags it under and holds
 * it there till it dies, its mass going to the breach, as an item dissolved in the bile does; cut down, one sinks and the pool waits before growing
 * another. Run it alone with -PgameTest=BileTentacle.
 */
public class BileTentacleClientTest implements FabricClientGameTest
{
    // How many swings a sword gets to cut a tentacle down, a full swing apart
    private static final int CUT_SWINGS  = 8;
    private static final int SWING_TICKS = 14;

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

            LeyNode node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + 64) + " " + (z + 64));
            aimFrom(context, server, x + 14.5, FLAT_FEET + 4, z + 14.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 40);
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            server.runCommand("execute as @a run voidheart invasion mass " + InvasionBalance.RIB_MASS[InvasionBalance.RIBS - 1]);
            for (int round = 0; round < 60; round++)
            {
                server.runCommand("execute as @a run voidheart invasion grow");
                context.waitTicks(20);
                if (server.computeOnServer(minecraft ->
                {
                    var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                    return breach != null && breach.ribs() == InvasionBalance.RIBS && breach.isStageDone();
                }))
                    break;
            }
            expect(server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).breach(node.id()).isStageDone()), "The pools should be full");
            server.runCommand("kill @e[type=voidheart:gorger]");
            hideGui(context, true);

            server.runCommand("execute as @a run voidheart invasion tentacles");
            context.waitTicks(20);
            var pool = checkRisen(server, node);
            aimFrom(context, server, pool.getX() + 5.5, pool.getY() + 2.5, pool.getZ() + 5.5, pool.getX() + 0.5, pool.getY() + 1, pool.getZ() + 0.5, 30);
            context.takeScreenshot("bile-tentacles");

            checkGrab(context, server, node, pool);
            checkItemsFeed(context, server, node, pool);
            checkCutDown(context, server, node, pool);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * Every pool has its tentacles, no two side by side; returns where one stands.
     */
    private static BlockPos checkRisen(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var breach = BreachState.get(level).breach(node.id());
            var all = level.getEntitiesOfClass(BileTentacle.class, new AABB(breach.core()).inflate(64), BileTentacle::isAlive);
            for (int pool = 0; pool < breach.tentacles().size(); pool++)
            {
                int index = pool;
                expect(all.stream().anyMatch(tentacle -> tentacle.pool() == index), "Pool " + pool + " should have a tentacle");
            }
            for (int i = 0; i < all.size(); i++)
                for (int j = i + 1; j < all.size(); j++)
                {
                    var a = all.get(i).blockPosition();
                    var b = all.get(j).blockPosition();
                    expect(Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) >= 2 || Math.abs(a.getY() - b.getY()) >= 2,
                            "Tentacles at " + a + " and " + b + " stand side by side");
                }
            for (var tentacle : all)
                expect(level.getBlockState(tentacle.blockPosition()).is(InvasionContent.BREACH_ACID), "A tentacle should stand in acid, at " + tentacle.blockPosition());
            return all.getFirst().blockPosition();
        });
    }

    /**
     * A pig that strays near is grabbed, dragged into the bile and held under till it dies, its mass going to the breach.
     */
    private static void checkGrab(ClientGameTestContext context, TestServerContext server, LeyNode node, BlockPos root)
    {
        // On the flesh beside the pool, in reach, able to be dragged but not to walk off
        var spot = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int radius = 2; radius <= 4; radius++)
                for (int dx = -radius; dx <= radius; dx++)
                    for (int dz = -radius; dz <= radius; dz++)
                    {
                        var at = root.offset(dx, 0, dz);
                        var ground = level.getBlockState(at.below());
                        if (level.getBlockState(at).isAir() && !ground.isAir() && !ground.is(InvasionContent.BREACH_ACID) && ground.isSolid())
                            return at;
                        var up = at.above();
                        if (level.getBlockState(up).isAir() && level.getBlockState(at).isSolid() && !level.getBlockState(at).is(InvasionContent.BREACH_ACID))
                            return up;
                    }
            return null;
        });
        expect(spot != null, "There should be ground beside the pool to stand a pig on");
        server.runCommand("summon pig " + (spot.getX() + 0.5) + " " + spot.getY() + " " + (spot.getZ() + 0.5) + " {PersistenceRequired:1b}");
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(LivingEntity.class, new AABB(spot).inflate(1), living -> living.getType() == EntityTypes.PIG)
                .forEach(pig -> pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0)));
        float massBefore = server.computeOnServer(minecraft -> (float) BreachState.get(minecraft.overworld()).breach(node.id()).mass());

        waitFor(context, server, 80, "A tentacle should grab the pig", minecraft -> minecraft.overworld().getEntitiesOfClass(BileTentacle.class,
                new AABB(root).inflate(8), tentacle -> tentacle.mood() == BileTentacle.Mood.HOLDING).size() > 0);
        context.takeScreenshot("bile-tentacle-grab");
        waitFor(context, server, 100, "The pig should be dragged into the bile", minecraft -> minecraft.overworld().getEntitiesOfClass(LivingEntity.class,
                new AABB(root).inflate(8), living -> living.getType() == EntityTypes.PIG
                        && minecraft.overworld().getBlockState(living.blockPosition()).is(InvasionContent.BREACH_ACID)).size() > 0);
        context.waitTicks(5);
        context.takeScreenshot("bile-tentacle-plunge");
        waitFor(context, server, 400, "The pig should die held under", minecraft -> minecraft.overworld().getEntitiesOfClass(LivingEntity.class,
                new AABB(root).inflate(10), living -> living.getType() == EntityTypes.PIG && living.isAlive()).isEmpty());
        float massAfter = server.computeOnServer(minecraft -> (float) BreachState.get(minecraft.overworld()).breach(node.id()).mass());
        expect(massAfter >= massBefore + 10 * InvasionBalance.ACID_LIFE_MASS - 0.01F, "The pig's mass should go to the breach, from " + massBefore + " to " + massAfter);
    }

    /**
     * Items dissolved in the bile feed the breach too.
     */
    private static void checkItemsFeed(ClientGameTestContext context, TestServerContext server, LeyNode node, BlockPos root)
    {
        context.waitTicks(10);
        float massBefore = server.computeOnServer(minecraft -> (float) BreachState.get(minecraft.overworld()).breach(node.id()).mass());
        server.runCommand("summon item " + (root.getX() + 0.5) + " " + (root.getY() + 0.6) + " " + (root.getZ() + 0.5) + " {Item:{id:\"minecraft:bone\",count:16}}");
        waitFor(context, server, 200, "The bones should dissolve", minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class,
                new AABB(root).inflate(4), item -> item.getItem().is(net.minecraft.world.item.Items.BONE)).isEmpty());
        float massAfter = server.computeOnServer(minecraft -> (float) BreachState.get(minecraft.overworld()).breach(node.id()).mass());
        expect(massAfter >= massBefore + 16 * InvasionBalance.ACID_ITEM_MASS - 0.01F, "Dissolved bones should feed the breach, from " + massBefore + " to " + massAfter);
    }

    /**
     * A tentacle cut down by the player's own swings sinks back, and its pool waits before growing another.
     */
    private static void checkCutDown(ClientGameTestContext context, TestServerContext server, LeyNode node, BlockPos root)
    {
        int pool = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(BileTentacle.class, new AABB(root).inflate(1)).getFirst().pool());
        int before = count(server, node, pool);
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword");
        // Close beside it, looking at its middle, swinging as a player does until it sinks
        aimFrom(context, server, root.getX() + 2.5, root.getY() + 1.2, root.getZ() + 0.5, root.getX() + 0.5, root.getY() + 1.8, root.getZ() + 0.5, 10);
        for (int swing = 0; swing < CUT_SWINGS && !sinking(server, root); swing++)
        {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(SWING_TICKS);
        }
        expect(sinking(server, root), "The tentacle should sink once the player's swings cut it down");
        context.waitTicks(4);
        context.takeScreenshot("bile-tentacle-cut");
        context.waitTicks(BileTentacle.SINK_TICKS + InvasionBalance.BILE_TENTACLE_CHECK * 3);
        int after = count(server, node, pool);
        expect(after < before, "A pool should wait before growing back its cut tentacle, had " + before + " now " + after);
        server.runCommand("execute as @a run voidheart invasion tentacles");
        context.waitTicks(5);
        expect(count(server, node, pool) > after, "Raising tentacles for review should grow it back at once");
    }

    private static boolean sinking(TestServerContext server, BlockPos root)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(BileTentacle.class, new AABB(root).inflate(1),
                tentacle -> tentacle.mood() == BileTentacle.Mood.SINKING).size() > 0);
    }

    private static int count(TestServerContext server, LeyNode node, int pool)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(BileTentacle.class,
                new AABB(BreachState.get(minecraft.overworld()).breach(node.id()).core()).inflate(64),
                tentacle -> tentacle.isAlive() && tentacle.pool() == pool && tentacle.mood() != BileTentacle.Mood.SINKING).size());
    }
}
