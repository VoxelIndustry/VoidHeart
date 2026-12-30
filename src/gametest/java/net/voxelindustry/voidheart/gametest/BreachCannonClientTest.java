package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.Gorger;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.cannon.CannonBalance;
import net.voxelindustry.voidheart.common.invasion.cannon.CannonContent;
import net.voxelindustry.voidheart.common.invasion.cannon.CannonTarget;
import net.voxelindustry.voidheart.common.invasion.cannon.ContravoidCannonTile;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.useOn;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * The Contravoid Cannon against a breach on a flat world: standing near the opened breach teaches its blueprint; set down by hand it lays its frame;
 * fed Contravoid and void energy and powered, it fires on a docked tentacle's valves and bursts one, on the ribs and harms one, and once the tentacle is
 * torn loose, on the sky tear, which answers with gorgers and closes for good after a minute of beam, so no tentacle lowers again; and sneaking with an
 * empty hand folds it back up. Run it alone with -PgameTest=BreachCannon.
 */
public class BreachCannonClientTest implements FabricClientGameTest
{
    private static final int OUT = 70;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule spawn_mobs false");

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + OUT + 16) + " " + (z + 64));
            server.runCommand("tp @a " + (x + OUT + 0.5) + " " + FLAT_FEET + " " + (z + 6.5));
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());

            // Standing near it teaches the blueprint
            waitFor(context, server, 200, "Expected the cannon's blueprint learned near the breach", minecraft ->
                    Knowledge.of(minecraft, GameTestKit.player(minecraft).getUUID()).knowsBlueprint(Blueprints.CONTRAVOID_CANNON));

            // Set down by hand, it lays its frame round it
            var master = new BlockPos(x + OUT, FLAT_FEET, z);
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().setItem(0, new ItemStack(CannonContent.CONTRAVOID_CANNON));
                player.getInventory().setSelectedSlot(0);
                useOn(player, master.below());
            });
            context.waitTicks(2);
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(master).is(CannonContent.CONTRAVOID_CANNON)), "Expected the cannon set down");
            long frames = server.computeOnServer(minecraft -> BlockPos.betweenClosedStream(master.offset(-1, 0, -1), master.offset(1, 0, 1))
                    .filter(pos -> minecraft.overworld().getBlockState(pos).is(CannonContent.CANNON_FRAME)).count());
            expect(frames == 8, "Expected its frame laid round it, found " + frames);
            for (var relay : new BlockPos[] { master.south(4), master.offset(5, 0, 4), master.offset(4, 3, -4), master.above(5), master.west(2) })
                checkRelay(context, server, master, relay);
            server.runCommand("setblock " + (x + OUT + 4) + " " + FLAT_FEET + " " + z + " " + CreativeEnergyContent.CREATIVE_VOID_WELL.builtInRegistryHolder().key().identifier());
            // A daylight detector, a block entity the flesh grows round but never takes, so the spores the tear answers with can't cut its power
            server.runCommand("setblock " + (x + OUT + 2) + " " + FLAT_FEET + " " + z + " daylight_detector");

            // The valves: docked, a valve hangs; the cannon set on valves bursts one
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion stage harvest");
            waitFor(context, server, 1200, "Expected the tentacle docked with its valves", minecraft -> breach(minecraft, node).stage() == HarvestStage.HARVEST
                    && !minecraft.overworld().getEntities(net.voxelindustry.voidheart.common.invasion.InvasionContent.TENTACLE_VALVE, valve -> true).isEmpty());
            setTarget(context, server, master, CannonTarget.VALVES);
            waitFor(context, server, 600, () -> "Expected the cannon to burst a valve, " + state(server, master), minecraft ->
            {
                feed(minecraft, master);
                return Integer.bitCount(breach(minecraft, node).valvesBurst()) >= 1;
            });
            hideGui(context, true);
            aimFrom(context, server, x + OUT + 6.5, FLAT_FEET + 3, z + 12.5, x + OUT / 2D, FLAT_FEET + 30, z, 5);
            context.takeScreenshot("breach-cannon-valves");

            // The ribs: it harms one
            setTarget(context, server, master, CannonTarget.RIBS);
            waitFor(context, server, 400, "Expected the cannon to harm a rib", minecraft ->
            {
                feed(minecraft, master);
                var siege = breach(minecraft, node).siege();
                for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
                    if (siege.harm(rib) > 0 || siege.isBroken(rib))
                        return true;
                return false;
            });

            aimFrom(context, server, x + OUT + 5.5, FLAT_FEET + 2, z + 4.5, x + OUT + 0.5, FLAT_FEET + 1, z + 0.5, 3);
            context.takeScreenshot("breach-cannon-close");

            // Torn loose, the sky tear is open to the beam: it answers, and closes for good
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion valve burst all");
            waitFor(context, server, 100, "Expected the tentacle torn loose", minecraft -> breach(minecraft, node).isSevered());
            setTarget(context, server, master, CannonTarget.TEAR);
            waitFor(context, server, 200, "Expected the cannon firing on the sky tear", minecraft ->
            {
                feed(minecraft, master);
                return cannon(minecraft, master).isFiring() && breach(minecraft, node).tearBeam() > 0;
            });
            context.waitTicks(40);
            aimFrom(context, server, x + OUT + 8.5, FLAT_FEET + 2, z + 10.5, x + 0.5, InvasionBalance.SKY_TEAR_HEIGHT - 60, z + 0.5, 3);
            context.takeScreenshot("breach-cannon-tear");
            waitFor(context, server, InvasionBalance.TEAR_CLOSE_TICKS + 400, () -> "Expected the sky tear closed, beam " + server.computeOnServer(
                    minecraft -> breach(minecraft, node).tearBeam() + ", descent " + breach(minecraft, node).descentFrom()) + ", " + state(server, master), minecraft ->
            {
                feed(minecraft, master);
                return breach(minecraft, node).isTearClosed();
            });
            expect(server.computeOnServer(minecraft -> !minecraft.overworld().getEntitiesOfClass(Gorger.class,
                    new AABB(master).inflate(CannonBalance.ANSWER_SPREAD + 4, CannonBalance.ANSWER_HEIGHT + 4, CannonBalance.ANSWER_SPREAD + 4)).isEmpty()),
                    "Expected the tear to answer with gorgers dropped on the cannon");
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion descent skip "
                    + (InvasionBalance.REDESCENT_TICKS / 20 + 1));
            context.waitTicks(40);
            expect(server.computeOnServer(minecraft -> breach(minecraft, node).descentFrom()) == Long.MIN_VALUE, "Expected no tentacle to lower from a closed tear");
            hideGui(context, false);

            // Sneaking with an empty hand folds it up whole
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().setItem(0, ItemStack.EMPTY);
                player.setShiftKeyDown(true);
                useOn(player, master.east());
                player.setShiftKeyDown(false);
            });
            context.waitTicks(2);
            expect(server.computeOnServer(minecraft -> BlockPos.betweenClosedStream(master.offset(-1, 0, -1), master.offset(1, 0, 1))
                    .noneMatch(pos -> minecraft.overworld().getBlockState(pos).is(CannonContent.CANNON_FRAME)
                                      || minecraft.overworld().getBlockState(pos).is(CannonContent.CONTRAVOID_CANNON))), "Expected the cannon folded away");
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(master).inflate(2),
                    item -> item.getItem().is(CannonContent.CONTRAVOID_CANNON.asItem())).size() == 1), "Expected the folded cannon given back");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * A relay beside, about or above it links to it past its own frame and brings it Contravoid from a collector.
     */
    private static void checkRelay(ClientGameTestContext context, TestServerContext server, BlockPos master, BlockPos relay)
    {
        var collector = relay.above(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            var tile = (RavenousCollectorTile) level.getBlockEntity(collector);
            tile.storage().attune(EssenceRegistry.CONTRAVOID);
            tile.storage().fill(EssenceRegistry.CONTRAVOID, 200);
            level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        });
        int held = server.computeOnServer(minecraft -> cannon(minecraft, master).contravoid());
        waitFor(context, server, 200, "Expected a relay at " + relay.subtract(master) + " from the cannon to feed it", minecraft -> cannon(minecraft, master).contravoid() > held);
        if (relay.getY() == master.getY() && relay.getX() == master.getX())
        {
            aimFrom(context, server, master.getX() + 7.5, FLAT_FEET + 2, master.getZ() + 7.5, master.getX() + 0.5, FLAT_FEET + 0.5, master.getZ() + 2, 5);
            context.takeScreenshot("breach-cannon-relay");
        }
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().removeBlock(relay, false);
            minecraft.overworld().removeBlock(collector, false);
        });
        context.waitTicks(2);
    }

    private static String state(TestServerContext server, BlockPos master)
    {
        return server.computeOnServer(minecraft ->
        {
            var cannon = cannon(minecraft, master);
            var level = minecraft.overworld();
            return "signal east " + level.hasNeighborSignal(master.east()) + " block " + level.getBlockState(master.east(2)) + ", firing " + cannon.isFiring() + ", power " + cannon.power() + ", contravoid " + cannon.contravoid() + ", target " + cannon.target()
                   + ", aiming " + java.util.Arrays.toString(cannon.aiming()) + ", valves " + minecraft.overworld().getEntities(
                    net.voxelindustry.voidheart.common.invasion.InvasionContent.TENTACLE_VALVE, valve -> true).stream().map(valve -> valve.position().toString()).toList();
        });
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }

    private static ContravoidCannonTile cannon(MinecraftServer minecraft, BlockPos master)
    {
        return (ContravoidCannonTile) minecraft.overworld().getBlockEntity(master);
    }

    /**
     * Keeps its tank topped up, as relays would.
     */
    private static void feed(MinecraftServer minecraft, BlockPos master)
    {
        var cannon = cannon(minecraft, master);
        cannon.receive(EssenceRegistry.CONTRAVOID, CannonBalance.CONTRAVOID_TANK);
    }

    /**
     * Cycles it with an empty hand until it is set on a target.
     */
    private static void setTarget(ClientGameTestContext context, TestServerContext server, BlockPos master, CannonTarget target)
    {
        for (int tries = 0; tries < CannonTarget.values().length && server.computeOnServer(minecraft -> cannon(minecraft, master).target()) != target; tries++)
        {
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().setItem(0, ItemStack.EMPTY);
                useOn(player, master);
            });
            context.waitTicks(1);
        }
        expect(server.computeOnServer(minecraft -> cannon(minecraft, master).target()) == target, "Expected the cannon set on " + target);
    }
}
