package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreck;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreckBlocks;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A dominion's wrecks as the generator writes them: a dungeon hall, a Daedalus corner and a piece of overworld land half sunk in the strand, and a wreck of
 * the tide zone. Checks every block of each against {@link ShoresWreck}, rolls a tide chest's loot, and takes a picture of each.
 */
public class ShoresWreckClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;

    private static final Set<String> INSIGHTS   = Set.of("spark_of_understanding", "idea_about_the_void");
    private static final Set<String> SIN_METALS = Set.of("ravenous_gold_nugget", "covetous_copper_nugget", "ravenous_gold_ingot", "covetous_copper_ingot",
            "seething_steel_ingot", "listless_lead_ingot", "arrogant_iron_ingot");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            // The Weeping's clock would bring rain and fog into the pictures on the sped-up clock
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runCommand("execute as @a run voidheart shores wreck dungeon " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var wrecks = plan.wrecks(DOMINION).wrecks();
                // Off the Shores, the command takes a dominion's first wreck of the kind
                var hall = wrecks.stream().filter(wreck -> wreck.kind() == ShoresWreck.Kind.DUNGEON).findFirst().orElseThrow();
                server.runOnServer(minecraft -> checkStand(minecraft, plan, hall));
                server.runOnServer(minecraft -> checkWritten(minecraft, hall));
                shootWreck(context, world, server, plan, "shores-wreck-hall", hall);
                shootChest(context, world, server, "shores-wreck-hall-chest", hall, hall.chests().getFirst());

                for (var kind : List.of(ShoresWreck.Kind.DAEDALUS, ShoresWreck.Kind.OVERWORLD))
                {
                    var wreck = wrecks.stream().filter(each -> each.kind() == kind && !each.tide()).findFirst()
                            .orElseGet(() -> wrecks.stream().filter(each -> each.kind() == kind).findFirst().orElseThrow());
                    shootWreck(context, world, server, plan, "shores-wreck-" + kind.name().toLowerCase(), wreck);
                    server.runOnServer(minecraft -> checkWritten(minecraft, wreck));
                    if (kind == ShoresWreck.Kind.OVERWORLD)
                        shootChest(context, world, server, "shores-wreck-overworld-chest", wreck, wreck.chests().getFirst());
                }

                var tide = wrecks.stream().filter(wreck -> wreck.tide() && wreck != hall).findFirst()
                        .orElseGet(() -> wrecks.stream().filter(ShoresWreck::tide).findFirst().orElseThrow());
                if (tide != hall)
                {
                    shootWreck(context, world, server, plan, "shores-wreck-tide", tide);
                    server.runOnServer(minecraft -> checkWritten(minecraft, tide));
                }
                server.runOnServer(minecraft -> checkTideLoot(minecraft, tide));
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The wreck command stands the player on the sand seaward of the wreck, in the open. */
    private static void checkStand(MinecraftServer minecraft, ShoresPlan plan, ShoresWreck wreck)
    {
        var level = VoidShores.level(minecraft);
        int x = (wreck.minX() + wreck.maxX()) / 2;
        int z = wreck.maxZ() + 1;
        var feet = new BlockPos(x, ShoresTerrain.writtenTop(plan, x, z) + 1, z);
        var player = player(minecraft);
        expect(player.blockPosition().equals(feet), "The wreck command should stand the player at " + feet + ", not " + player.blockPosition());
        expect(level.getBlockState(feet).isAir(), "The sand before a wreck should be open at " + feet);
    }

    /**
     * Every block of the wreck is written as {@link ShoresWreckBlocks} lays it, joins aside, and its chests are chests holding the strand's loot, the tide's
     * where the tide reaches.
     */
    private static void checkWritten(MinecraftServer minecraft, ShoresWreck wreck)
    {
        var level = VoidShores.level(minecraft);
        var wrong = new ArrayList<String>();
        int blocks = 0;
        for (int x = wreck.minX(); x <= wreck.maxX(); x++)
        {
            for (int z = wreck.minZ(); z <= wreck.maxZ(); z++)
            {
                var span = wreck.span(x, z);
                if (span == null)
                    continue;
                for (int y = span[0]; y <= span[1]; y++)
                {
                    if (wreck.code(x, y, z) == 0)
                        continue;
                    var expected = ShoresWreckBlocks.stateAt(wreck, x, y, z);
                    var written = level.getBlockState(new BlockPos(x, y, z));
                    blocks++;
                    if (!written.is(expected.getBlock()) && wrong.size() < 8)
                        wrong.add(x + " " + y + " " + z + " holds " + written + ", not " + expected);
                }
            }
        }
        expect(blocks > 0, "A " + wreck.kind() + " wreck should hold blocks");
        expect(wrong.isEmpty(), "A " + wreck.kind() + " wreck should be written as planned: " + String.join("; ", wrong));

        var loot = wreck.tide() ? ShoresWreckBlocks.TIDE_LOOT : ShoresWreckBlocks.LOOT;
        for (var chest : wreck.chests())
        {
            var pos = new BlockPos(chest[0], chest[1], chest[2]);
            expect(level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container && loot.equals(container.getLootTable()),
                    "A wreck's chest at " + pos + " should hold " + loot.identifier() + ", not " + level.getBlockState(pos));
        }
    }

    /** A tide chest always gives an insight and a little sin metal, so its table is read whole. */
    private static void checkTideLoot(MinecraftServer minecraft, ShoresWreck wreck)
    {
        var level = VoidShores.level(minecraft);
        var chest = wreck.chests().getFirst();
        var pos = new BlockPos(chest[0], chest[1], chest[2]);
        var container = (RandomizableContainerBlockEntity) level.getBlockEntity(pos);
        container.unpackLootTable(player(minecraft));
        var held = new ArrayList<String>();
        for (int slot = 0; slot < container.getContainerSize(); slot++)
        {
            var stack = container.getItem(slot);
            if (!stack.isEmpty())
                held.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        }
        expect(held.stream().anyMatch(INSIGHTS::contains), "A tide chest should hold an insight, not " + held);
        expect(held.stream().anyMatch(SIN_METALS::contains), "A tide chest should hold sin metal, not " + held);
        expect(held.size() >= 5, "A tide chest should hold the strand's finds besides, not " + held);
    }

    /** The wreck from high over the sand seaward of it, looking down onto it. */
    private static void shootWreck(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresPlan plan, String name,
                                   ShoresWreck wreck)
    {
        int x = (wreck.minX() + wreck.maxX()) / 2;
        int z = (wreck.minZ() + wreck.maxZ()) / 2;
        int land = wreck.land(x, z);
        int seaward = wreck.maxZ() + 8;
        int top = ShoresTerrain.writtenTop(plan, x + 6, seaward);
        shoot(context, world, server, name, x + 6.5, (top == ShoresTerrain.NONE ? land : top) + 9, seaward + 0.5, x + 0.5, land + 1, z + 0.5);
    }

    /** A wreck's chest from the side it opens toward. */
    private static void shootChest(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name, ShoresWreck wreck,
                                   int[] chest)
    {
        var facing = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getBlockState(new BlockPos(chest[0], chest[1], chest[2]))
                .getValue(ChestBlock.FACING));
        shoot(context, world, server, name, chest[0] + facing.getStepX() * 3 + 0.5, chest[1] + 0.4, chest[2] + facing.getStepZ() * 3 + 0.5,
                chest[0] + 0.5, chest[1] + 0.5, chest[2] + 0.5);
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot(name);
    }
}
