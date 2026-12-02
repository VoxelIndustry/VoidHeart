package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.essenceForAltar;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.knowledge;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * How the Underway key is reached. Its research stays out of sight until the player holds a Kernacian Core, however it came into their inventory, which
 * teaches its blueprint without spending the Core, and a blessed contraption never offers it. The key is cut on the altar only once the research is done.
 */
public class UnderwayKeyResearchClientTest implements FabricClientGameTest
{
    private static final Identifier UNDERWAY_KEY = Identifier.fromNamespaceAndPath("voidheart", "underway_key");

    private static final BlockPos       ALTAR   = new BlockPos(40, FLAT_FEET, 0);
    private static final BlockPos       SKULL   = ALTAR.offset(2, 0, 2);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    // A pack slot, so that nothing but holding it can teach the blueprint
    private static final int PACK_SLOT = 20;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            try (var world = context.worldBuilder().create())
            {
                var server = world.getServer();
                world.getConnection().waitForChunksRender();
                server.runCommand("time set noon");
                server.runCommand("gamerule advance_time false");
                server.runCommand("gamemode survival @a");
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 -60");
                server.runCommand("execute as @a run voidheart research grant voidheart:daedalus");
                context.waitTicks(10);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                holdTheCore(context, server);
                cutTheKey(context, server);
            }
        }
        finally
        {
            // All tests share one client, so it gets back the camera it came with
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static boolean discoverable(MinecraftServer minecraft)
    {
        return knowledge(minecraft).isDiscoverable(Knowledge.tree(minecraft.registryAccess()).get(UNDERWAY_KEY));
    }

    private static void holdTheCore(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> !discoverable(minecraft)), "Expected the Underway key's research hidden before a Core is held");
        boolean offered = server.computeOnServer(minecraft -> Blueprints.pool(Knowledge.tree(minecraft.registryAccess())).contains(Blueprints.UNDERWAY_KEY));
        expect(!offered, "Expected a blessed contraption never to offer the Underway key");

        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(PACK_SLOT, new ItemStack(VoidHeartItems.KERNACIAN_CORE)));
        context.waitTicks(5);
        boolean known = server.computeOnServer(minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.UNDERWAY_KEY));
        boolean kept = server.computeOnServer(minecraft -> player(minecraft).getInventory().getItem(PACK_SLOT).is(VoidHeartItems.KERNACIAN_CORE));
        expect(known && kept, "Expected holding a Core to teach the key and keep the Core, known " + known + ", kept " + kept);
        expect(server.computeOnServer(minecraft -> !knowledge(minecraft).knowsBlueprint(Blueprints.VOID_ARMOR)),
                "Expected only holding a Core not to teach the Void Armor, which wants it studied");
        expect(server.computeOnServer(UnderwayKeyResearchClientTest::discoverable), "Expected the Underway key's research in sight once a Core is held");
        context.takeScreenshot("underway-key-core-held");
    }

    private static void cutTheKey(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            for (var offset : PILLARS)
                level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            level.setBlockAndUpdate(SKULL, VoidHeartBlocks.EXPERIENCE_SKULL.defaultBlockState());
            ((ExperienceSkullTile) level.getBlockEntity(SKULL)).setExperience(1000);
            essenceForAltar(level, ALTAR, EssenceRegistry.STILLNESS);
        });
        context.waitTicks(3);

        server.runOnServer(minecraft ->
        {
            lay(minecraft);
            altar(minecraft).setStack(player(minecraft), new ItemStack(VoidHeartItems.SEETHING_STEEL_INGOT));
        });
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> !altar(minecraft).isCrafting()), "Expected the altar to refuse the key before its research is done");

        server.runCommand("execute as @a run voidheart research grant voidheart:underway_key");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            altar(minecraft).setStack(player(minecraft), ItemStack.EMPTY);
            altar(minecraft).setStack(player(minecraft), new ItemStack(VoidHeartItems.SEETHING_STEEL_INGOT));
        });
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> altar(minecraft).isCrafting()), "Expected the altar to start the key once its research is done");
        waitFor(context, server, 2000, "Expected the altar to give an Underway key", minecraft ->
                !altar(minecraft).isCrafting() && altar(minecraft).getStack().is(VoidHeartItems.UNDERWAY_KEY));
    }

    private static void lay(MinecraftServer minecraft)
    {
        Item[] items = { VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.ARROGANT_IRON_INGOT };
        var level = minecraft.overworld();
        for (int index = 0; index < PILLARS.size(); index++)
            ((VoidPillarTile) level.getBlockEntity(ALTAR.offset(PILLARS.get(index)))).setStack(new ItemStack(items[index]));
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }
}
