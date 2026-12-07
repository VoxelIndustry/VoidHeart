package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.divining.LeyDiviningRender;
import net.voxelindustry.voidheart.client.render.divining.LeySightPlan;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.overworld.LeyVeinFeature;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.id;
import static net.voxelindustry.voidheart.gametest.GameTestKit.knowledge;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * The ender shard sources besides Endermen, on generated terrain: ley-veined stone laid around a real node, laid again by DejaVuThisChunk once its chunks
 * are reset as if made before it, shown by the Ley Divining Rod, mined into ender shards or whole with silk touch, and the altar rite turning obsidian
 * shards around crying obsidian into ender shards. Run it alone with -PgameTest=LeyVein.
 */
public class LeyVeinClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;

    private record Plan(LeyNode node, List<BlockPos> veins)
    {
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var previousCamera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("leyveins"))
                .create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var plan = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var node = LeyLattice.get(level).orElseThrow().nearestNode(0, 0).orElseThrow(() -> new AssertionError("no ley node near spawn"));
                return new Plan(node, LeyVeinFeature.veinsOf(level, node));
            });
            int x = plan.node().x(), z = plan.node().z();
            server.runCommand("forceload add " + (x - 32) + " " + (z - 32) + " " + (x + 32) + " " + (z + 32));
            waitFor(context, server, 1200, "the chunks around the node never loaded",
                    minecraft -> plan.veins().stream().allMatch(vein -> minecraft.overworld().isLoaded(vein)));

            var placed = checkGenerated(server, plan);
            checkRetrogen(context, server, plan, placed);
            // All tests share one client, so the HUD goes back as it was even when a check fails
            boolean wasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            hideGui(context, true);
            try
            {
                checkRod(context, server, plan, placed);
                checkDrops(server, placed);
                checkRite(context, server, plan);
                checkItem(context, server);
            }
            finally
            {
                hideGui(context, wasHidden);
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(previousCamera));
        }
    }

    /**
     * Every planned block that was stone holds a vein, and none was laid in a cave or water.
     */
    private static List<BlockPos> checkGenerated(TestServerContext server, Plan plan)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var placed = new ArrayList<BlockPos>();
            for (var vein : plan.veins())
            {
                var state = level.getBlockState(vein);
                if (state.is(VoidHeartBlocks.LEY_VEINED_STONE))
                    placed.add(vein);
                else
                    expect(!state.is(BlockTags.STONE_ORE_REPLACEABLES), "the vein at " + vein + " was left as " + state);
            }
            expect(placed.size() >= 3, "only " + placed.size() + " of " + plan.veins().size() + " veins were laid around node " + plan.node());
            System.out.println("[LeyVein] node " + plan.node() + ": " + placed.size() + " of " + plan.veins().size() + " veins laid");
            return placed;
        });
    }

    /**
     * Turned back to stone and their chunks' stamps cleared, as in a world made before the veins, DejaVuThisChunk lays them again in the same places.
     */
    private static void checkRetrogen(ClientGameTestContext context, TestServerContext server, Plan plan, List<BlockPos> placed)
    {
        server.runOnServer(minecraft -> placed.forEach(vein -> minecraft.overworld().setBlockAndUpdate(vein, Blocks.STONE.defaultBlockState())));
        server.runCommand("execute in minecraft:overworld positioned " + plan.node().x() + " 64 " + plan.node().z()
                          + " run dejavuthischunk reset voidheart:ley_veins 2");
        waitFor(context, server, 1200, "DejaVuThisChunk never laid the veins again",
                minecraft -> placed.stream().allMatch(vein -> minecraft.overworld().getBlockState(vein).is(VoidHeartBlocks.LEY_VEINED_STONE)));
    }

    private static void checkRod(ClientGameTestContext context, TestServerContext server, Plan plan, List<BlockPos> placed)
    {
        var vein = placed.getFirst();
        int ground = server.computeOnServer(minecraft -> minecraft.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, vein.getX(), vein.getZ()));
        server.runCommand("clear @a");
        server.runCommand("item replace entity @a hotbar.0 with voidheart:ley_divining_rod");
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        aimFrom(context, server, vein.getX() + 6.5, ground + 4, vein.getZ() + 6.5, vein.getX() + 0.5, vein.getY(), vein.getZ() + 0.5, 20);

        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(LeySightPlan.SPREAD_TICKS + 10);
        int shown = context.computeOnClient(minecraft -> LeyDiviningRender.shownVeins());
        expect(shown >= placed.size(), "the rod showed " + shown + " veins of the " + placed.size() + " laid");
        server.runCommand("tick freeze");
        context.takeScreenshot(TestScreenshotOptions.of("ley-vein-rod-above").withSize(SHOT_WIDTH, SHOT_HEIGHT));

        // A small room dug beside the vein, so it shows both through the stone and on an open face
        var room = vein.relative(Direction.EAST, 3);
        server.runCommand(String.format("fill %d %d %d %d %d %d minecraft:air replace #minecraft:stone_ore_replaceables",
                room.getX() - 1, room.getY() - 1, room.getZ() - 1, room.getX() + 1, room.getY() + 1, room.getZ() + 1));
        server.runCommand(String.format("fill %d %d %d %d %d %d minecraft:air replace #minecraft:stone_ore_replaceables",
                vein.getX() + 1, vein.getY(), vein.getZ(), room.getX(), vein.getY(), vein.getZ()));
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, room.getX() + 0.5 + step * 0.04, room.getY() - 1, room.getZ() + 0.3 + step * 0.07,
                    vein.getX() + 0.5, vein.getY() + 0.5, vein.getZ() + 0.5, 2);
            context.takeScreenshot(TestScreenshotOptions.of("ley-vein-sweep-" + step).withSize(SHOT_WIDTH, SHOT_HEIGHT));
        }
        server.runCommand("tick unfreeze");
        context.waitTicks(LeySightPlan.LIFE_TICKS);
        aimFrom(context, server, room.getX() + 0.5, room.getY() - 1, room.getZ() + 0.5, vein.getX() + 0.5, vein.getY() + 0.5, vein.getZ() + 0.5, 5);
        context.takeScreenshot(TestScreenshotOptions.of("ley-vein-block").withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    /**
     * The block as an item, held and in the inventory, with the HUD showing so the hand is drawn.
     */
    private static void checkItem(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, false);
        server.runCommand("clear @a");
        server.runCommand("item replace entity @a hotbar.0 with voidheart:ley_veined_stone");
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("ley-vein-in-hand").withSize(SHOT_WIDTH, SHOT_HEIGHT));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player)));
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("ley-vein-inventory").withSize(SHOT_WIDTH, SHOT_HEIGHT));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
    }

    /**
     * Mined with a plain pickaxe a vein gives one or two ender shards; with silk touch, itself.
     */
    private static void checkDrops(TestServerContext server, List<BlockPos> placed)
    {
        expect(placed.size() >= 3, "too few veins left to mine");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            var plain = placed.get(1);
            player.gameMode.destroyBlock(plain);
            int shards = dropped(minecraft, plain, VoidHeartItems.ENDER_SHARD.getDefaultInstance());
            expect(shards >= 1 && shards <= 2, "a mined vein dropped " + shards + " ender shards");

            var silk = new ItemStack(Items.IRON_PICKAXE);
            silk.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, silk);
            var whole = placed.get(2);
            player.gameMode.destroyBlock(whole);
            int blocks = dropped(minecraft, whole, new ItemStack(VoidHeartBlocks.LEY_VEINED_STONE));
            expect(blocks == 1, "a vein mined with silk touch dropped " + blocks + " of itself");
        });
        server.runCommand("kill @e[type=item]");
        server.runCommand("gamemode creative @a");
    }

    private static int dropped(MinecraftServer minecraft, BlockPos pos, ItemStack what)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                .filter(item -> ItemStack.isSameItem(item.getItem(), what))
                .mapToInt(item -> item.getItem().getCount())
                .sum();
    }

    /**
     * Eight obsidian shards around crying obsidian give two ender shards.
     */
    private static void checkRite(ClientGameTestContext context, TestServerContext server, Plan plan)
    {
        var altar = new BlockPos(plan.node().x() + 20, 250, plan.node().z() + 20);
        var pillars = List.of(new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
                new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(altar, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            for (var offset : pillars)
                level.setBlockAndUpdate(altar.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/ender_shard")).ifPresent(knowledge(minecraft)::grant);
        });
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var offset : pillars)
                ((VoidPillarTile) level.getBlockEntity(altar.offset(offset))).setStack(new ItemStack(VoidHeartItems.OBSIDIAN_SHARD));
            var tile = (VoidAltarTile) level.getBlockEntity(altar);
            tile.setStack(player(minecraft), new ItemStack(Items.CRYING_OBSIDIAN));
            expect(tile.isCrafting(), "the ender shard rite did not start");
        });
        aimFrom(context, server, altar.getX() + 5.5, altar.getY() + 2, altar.getZ() + 0.5, altar.getX() + 0.5, altar.getY() + 1, altar.getZ() + 0.5, 5);
        waitFor(context, server, 3000, "the ender shard rite never finished", minecraft ->
        {
            var stack = ((VoidAltarTile) minecraft.overworld().getBlockEntity(altar)).getStack();
            return stack.is(VoidHeartItems.ENDER_SHARD);
        });
        var made = server.computeOnServer(minecraft -> ((VoidAltarTile) minecraft.overworld().getBlockEntity(altar)).getStack().copy());
        expect(made.getCount() == 2, "the rite made " + made);
        context.takeScreenshot(TestScreenshotOptions.of("ley-vein-rite-done").withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }
}
