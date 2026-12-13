package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.invasion.BreachSkiesClient;
import net.voxelindustry.voidheart.client.render.invasion.OvercastClient;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachCapillaryBlock;
import net.voxelindustry.voidheart.common.invasion.BreachRewards;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.OvercastReach;
import net.voxelindustry.voidheart.common.invasion.SeveredTissueBlock;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A harvesting breach cleared from first to last on a flat world: its tentacle severed, which its fighters discover and whose fallen lumps rot into
 * Tentacle Tissue under a hoe; its ground tear sutured, which waits while the sky tear hangs open; the sky tear beamed shut, which they discover too and
 * which gives Gilded Clots to who knows Ichor; and then the breach closes: its flesh and spire die back, its capillary towers dry away, the overcast lifts,
 * and the harvested ground stays. Run it alone with -PgameTest=BreachClear.
 */
public class BreachClearClientTest implements FabricClientGameTest
{
    private static final int OUT = 60;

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
            server.runCommand("forceload add " + (x - 100) + " " + (z - 100) + " " + (x + 100) + " " + (z + 100));
            server.runCommand("tp @a " + (x + OUT + 0.5) + " " + (FLAT_FEET + 2) + " " + (z + 12.5));
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart research grant voidheart:tooth_and_talon");
            server.runCommand("execute as @a run voidheart research grant voidheart:ichor");
            server.runCommand("execute as @a run voidheart invasion break");
            waitFor(context, server, 200, "Expected the breach to form", minecraft -> breach(minecraft, node) != null && breach(minecraft, node).isFormed());

            // A nexus out past the core, for capillary towers, then the harvest
            server.runCommand("execute positioned " + (x + 80.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion stage call");
            server.runCommand("execute positioned " + (x + 80.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion nexus");
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion stage harvest");
            waitFor(context, server, 1200, "Expected the breach docked and harvesting", minecraft -> breach(minecraft, node).stage() == HarvestStage.HARVEST
                    && breach(minecraft, node).harvestRadius() > 0);
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion harvest jump 50");
            var harvested = new BlockPos(x + 45, FLAT_FEET - 1, z + 3);
            waitFor(context, server, 2400, "Expected harvested ground", minecraft -> minecraft.overworld().getBlockState(harvested).is(InvasionContent.HARVESTED_GROUND));
            waitFor(context, server, 2400, "Expected a capillary tower", minecraft -> !capillaries(minecraft.overworld(), x, z).isEmpty());
            waitForClient(context, OvercastReach.CLOSE_TICKS + 200, "Expected the overcast over the player", minecraft -> OvercastClient.thickness(0) > 0.5F);

            // Severed: its fighters discover it and its lumps fall by the spire
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion valve burst all");
            waitFor(context, server, 100, "Expected the tentacle torn loose", minecraft -> breach(minecraft, node).isSevered());
            expect(server.computeOnServer(minecraft -> Knowledge.of(minecraft, player(minecraft).getUUID()).hasDiscovered(BreachRewards.SEVERED_TENTACLE)),
                    "Expected severing the tentacle discovered");
            waitFor(context, server, 400, "Expected severed tissue landed by the spire", minecraft -> tissue(minecraft.overworld(), x, z).size() >= 2);
            hideGui(context, true);
            aimFrom(context, server, x + 14.5, FLAT_FEET + 6, z + 14.5, x + 0.5, FLAT_FEET + 4, z + 0.5, 10);
            context.takeScreenshot("breach-clear-tissue");
            hideGui(context, false);

            // Fresh, a lump is only meat; rotted through, a hoe cuts tissue from it
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a resistance infinite 4 true");
            var lumps = server.computeOnServer(minecraft -> tissue(minecraft.overworld(), x, z));
            var fresh = lumps.get(0);
            var rotted = lumps.get(1);
            int freshDrops = cut(server, fresh);
            expect(freshDrops == 0, "Expected a fresh lump to give no tissue, gave " + freshDrops);
            server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(rotted, InvasionContent.SEVERED_TISSUE.defaultBlockState()
                    .setValue(SeveredTissueBlock.ROT, SeveredTissueBlock.ROTTED)));
            int rottedDrops = cut(server, rotted);
            expect(rottedDrops >= 1 && rottedDrops <= 2, "Expected a rotted lump to give one or two tissue, gave " + rottedDrops);
            server.runCommand("gamemode creative @a");

            // The ground tear sutured waits while the sky tear hangs open
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion ribs break all");
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion suture");
            context.waitTicks(100);
            expect(server.computeOnServer(minecraft -> breach(minecraft, node) != null && !breach(minecraft, node).siege().isClosing()),
                    "Expected the sutured breach held open by its sky tear");

            // The sky tear beamed shut: discovered, and Gilded Clots for who knows Ichor; then the paid suture draws the breach shut
            int clotsBefore = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(AbominationContent.GILDED_CLOT));
            server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " run voidheart invasion tear close");
            context.waitTicks(2);
            expect(server.computeOnServer(minecraft -> Knowledge.of(minecraft, player(minecraft).getUUID()).hasDiscovered(BreachRewards.CLOSED_SKY_TEAR)),
                    "Expected closing the sky tear discovered");
            expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(AbominationContent.GILDED_CLOT)) > clotsBefore,
                    "Expected Gilded Clots for closing the sky tear");
            waitFor(context, server, 600, "Expected the breach closed once its sky tear was", minecraft -> breach(minecraft, node) == null);

            // Cleared: the flesh and spire die back, the towers dry away, the sky clears, and the harvested ground stays
            server.runCommand("gamerule random_tick_speed 400");
            waitFor(context, server, 40000, () -> "Expected the flesh to finish dying back, " + server.computeOnServer(minecraft -> BreachState.get(minecraft.overworld()).withering().stream()
                    .map(dying -> dying.done() + " of radius " + dying.radius()).toList()), minecraft -> BreachState.get(minecraft.overworld()).withering().isEmpty());
            waitFor(context, server, 1200, () -> "Expected the spire gone, left " + server.computeOnServer(minecraft -> spire(minecraft.overworld(), x, z)),
                    minecraft -> spire(minecraft.overworld(), x, z).isEmpty());
            waitFor(context, server, 1200, () -> "Expected the capillary towers dried, left " + server.computeOnServer(minecraft -> capillaries(minecraft.overworld(), x, z)),
                    minecraft -> capillaries(minecraft.overworld(), x, z).isEmpty());
            server.runCommand("gamerule random_tick_speed 3");
            waitForClient(context, OvercastReach.CLEAR_TICKS + 200, "Expected the sky cleared", minecraft -> BreachSkiesClient.skies().isEmpty() && OvercastClient.thickness(0) < 0.05F);
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(harvested).is(InvasionContent.HARVESTED_GROUND)),
                    "Expected the harvested ground to stay");
            hideGui(context, true);
            aimFrom(context, server, x + 0.5, FLAT_FEET + 30, z + 60.5, x + 0.5, FLAT_FEET, z + 0.5, 40);
            context.takeScreenshot("breach-clear-cleared");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * Cuts a block with a netherite hoe as the player would, and counts the tissue it gives.
     */
    private static int cut(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)))
                item.discard();
            player.getInventory().setItem(0, new ItemStack(Items.NETHERITE_HOE));
            player.getInventory().setSelectedSlot(0);
            player.gameMode.destroyBlock(pos);
            int count = 0;
            for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), item -> item.getItem().is(AbominationContent.TENTACLE_TISSUE)))
                count += item.getItem().getCount();
            return count;
        });
    }

    private static List<BlockPos> tissue(ServerLevel level, int x, int z)
    {
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(x - 12, FLAT_FEET - 2, z - 12, x + 12, FLAT_FEET + 40, z + 12))
            if (level.getBlockState(pos).is(InvasionContent.SEVERED_TISSUE))
                found.add(pos.immutable());
        return found;
    }

    /** The breach's own blocks standing over its core's column, where its spire rose. */
    private static List<String> spire(ServerLevel level, int x, int z)
    {
        var found = new ArrayList<String>();
        for (var pos : BlockPos.betweenClosed(x - 3, FLAT_FEET + 4, z - 3, x + 3, FLAT_FEET + 48, z + 3))
            if (InvasionContent.isFlesh(level.getBlockState(pos).getBlock()))
                found.add(pos.toShortString() + " " + level.getBlockState(pos).getBlock().getName().getString());
        return found;
    }

    private static List<BlockPos> capillaries(ServerLevel level, int x, int z)
    {
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(x - 20, FLAT_FEET, z - 30, x + 110, FLAT_FEET + 30, z + 30))
            if (level.getBlockState(pos).getBlock() instanceof BreachCapillaryBlock)
                found.add(pos.immutable());
        return found;
    }

    private static Breach breach(MinecraftServer minecraft, LeyNode node)
    {
        return BreachState.get(minecraft.overworld()).breach(node.id());
    }
}
