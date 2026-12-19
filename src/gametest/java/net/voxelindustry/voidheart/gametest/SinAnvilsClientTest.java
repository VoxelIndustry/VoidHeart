package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Arrogant Iron and Seething Steel anvils: their recipes, drops, tags and translations, that they wear into their own stages rather than vanilla's
 * and more slowly than an iron one, through a real anvil menu and a fall, and how they look placed, in hand and in the inventory.
 */
public class SinAnvilsClientTest implements FabricClientGameTest
{
    private static final List<String> METALS = List.of("arrogant_iron", "seething_steel");
    private static final List<String> STAGES = List.of("", "chipped_", "damaged_");
    private static final int GROUND_Y = -60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");

            server.runOnServer(SinAnvilsClientTest::assertBlocks);
            server.runOnServer(SinAnvilsClientTest::assertWearRates);
            context.runOnClient(minecraft -> assertTranslations());

            // Every stage in a row, a vanilla anvil at the end to compare
            for (int metal = 0; metal < METALS.size(); metal++)
                for (int stage = 0; stage < STAGES.size(); stage++)
                    server.runCommand("setblock " + (stage * 2 - 2) + " " + GROUND_Y + " " + (metal * 3) + " " + MODID + ":" + STAGES.get(stage) + METALS.get(metal) + "_anvil[facing=east]");
            server.runCommand("setblock 4 " + GROUND_Y + " 0 minecraft:anvil[facing=east]");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);
            aimFrom(context, server, 1, GROUND_Y + 2, -4, 1, GROUND_Y, 1.5, 10);
            context.takeScreenshot(TestScreenshotOptions.of("sin-anvils-row").withSize(1280, 720));
            aimFrom(context, server, -2.5, GROUND_Y + 1, 5.5, -1.5, GROUND_Y, 3.5, 10);
            context.takeScreenshot(TestScreenshotOptions.of("sin-anvils-close").withSize(1280, 720));

            // The steel's veins move a few moments apart, and it glows at night beside the unlit iron
            aimFrom(context, server, -1.5, GROUND_Y + 1, 1.8, -1.5, GROUND_Y + 0.6, 3.5, 5);
            for (int moment = 0; moment < 3; moment++)
            {
                context.takeScreenshot(TestScreenshotOptions.of("sin-anvil-steel-moment-" + moment).withSize(1280, 720));
                context.waitTicks(16);
            }
            server.runCommand("time set midnight");
            aimFrom(context, server, 1, GROUND_Y + 2, -4, 1, GROUND_Y, 1.5, 20);
            context.takeScreenshot(TestScreenshotOptions.of("sin-anvils-night").withSize(1280, 720));
            server.runCommand("time set noon");
            context.waitTicks(5);
            context.getInput().pressKey(InputConstants.KEY_F1);

            // A real click opens the anvil's menu, which holds while the block is a sin anvil
            server.runCommand("gamemode survival @a");
            aimFrom(context, server, -1.5, GROUND_Y, -2, -1.5, GROUND_Y + 0.8, 0.5, 10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitFor(minecraft -> minecraft.player.containerMenu instanceof AnvilMenu, 40);
            server.runOnServer(minecraft ->
            {
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                if (!(player.containerMenu instanceof AnvilMenu menu) || !menu.stillValid(player))
                    throw new AssertionError("Expected an open, valid anvil menu, got " + player.containerMenu);
            });
            context.takeScreenshot("sin-anvil-menu");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);

            server.runOnServer(minecraft -> wearThroughMenu(minecraft, "arrogant_iron"));
            server.runOnServer(minecraft -> wearThroughMenu(minecraft, "seething_steel"));
            assertFallWear(context, server);

            // The hand and the inventory
            server.runCommand("clear @a");
            server.runCommand("tp @a 0.5 " + GROUND_Y + " -8 0 0");
            for (var metal : METALS)
                server.runCommand("give @a " + MODID + ":" + metal + "_anvil");
            context.waitTicks(20);
            context.takeScreenshot(TestScreenshotOptions.of("sin-anvil-in-hand").withSize(1280, 720));
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(5);
            context.takeScreenshot(TestScreenshotOptions.of("sin-anvils-in-inventory").withSize(1280, 720));
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            server.runCommand("gamemode creative @a");
        }
    }

    private static void assertBlocks(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var pos = new BlockPos(0, GROUND_Y + 40, 0);
        for (var metal : METALS)
        {
            for (var stage : STAGES)
            {
                var block = block(stage + metal + "_anvil");
                var light = metal.equals("seething_steel") ? 4 : 0;
                if (block.defaultBlockState().getLightEmission() != light)
                    throw new AssertionError("Expected " + stage + metal + "_anvil to emit light " + light + ", got " + block.defaultBlockState().getLightEmission());
                if (!block.defaultBlockState().is(BlockTags.ANVIL))
                    throw new AssertionError(stage + metal + "_anvil is missing from #anvil");
                var drops = Block.getDrops(block.defaultBlockState(), level, pos, null);
                if (drops.size() != 1 || !drops.getFirst().is(block.asItem()))
                    throw new AssertionError("Expected " + stage + metal + "_anvil to drop itself, got " + drops);
            }
            var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(MODID, metal + "_anvil"));
            if (minecraft.getRecipeManager().byKey(key).isEmpty())
                throw new AssertionError("Missing recipe " + key);
        }
    }

    /** Asks vanilla's wear many times of each stage: the share worn should match the metal's resilience, and land on its own next stage. */
    private static void assertWearRates(MinecraftServer minecraft)
    {
        var expected = List.of(0.5, 0.25);
        for (int metal = 0; metal < METALS.size(); metal++)
        {
            for (int stage = 0; stage < STAGES.size(); stage++)
            {
                var state = block(STAGES.get(stage) + METALS.get(metal) + "_anvil").defaultBlockState().setValue(AnvilBlock.FACING, Direction.WEST);
                var next = stage + 1 < STAGES.size() ? block(STAGES.get(stage + 1) + METALS.get(metal) + "_anvil") : null;
                int worn = 0, trials = 4000;
                for (int i = 0; i < trials; i++)
                {
                    var after = AnvilBlock.damage(state);
                    if (after == state)
                        continue;
                    worn++;
                    if (next == null ? after != null : after == null || !after.is(next) || after.getValue(AnvilBlock.FACING) != Direction.WEST)
                        throw new AssertionError(state + " wore into " + after + ", expected " + next);
                }
                double share = worn / (double) trials;
                if (Math.abs(share - expected.get(metal)) > 0.04)
                    throw new AssertionError(state + " wore on " + share + " of blows, expected about " + expected.get(metal));
            }
        }
        if (!AnvilBlock.damage(Blocks.ANVIL.defaultBlockState()).is(Blocks.CHIPPED_ANVIL))
            throw new AssertionError("A vanilla anvil should still chip on every wearing blow");
    }

    /** Renames an item over and over on a real anvil menu until the anvil wears, which must be into its own chipped stage. */
    private static void wearThroughMenu(MinecraftServer minecraft, String metal)
    {
        var level = minecraft.overworld();
        var player = minecraft.getPlayerList().getPlayers().getFirst();
        var pos = new BlockPos(10, GROUND_Y, 10);
        var anvil = block(metal + "_anvil");
        level.setBlockAndUpdate(pos, anvil.defaultBlockState());
        for (int use = 0; use < 3000; use++)
        {
            player.experienceLevel = 100;
            var menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.create(level, pos));
            menu.getSlot(AnvilMenu.INPUT_SLOT).set(new ItemStack(Items.STICK));
            menu.setItemName("stick " + use);
            var result = menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
            if (result.isEmpty() || !menu.getSlot(AnvilMenu.RESULT_SLOT).mayPickup(player))
                throw new AssertionError("The " + metal + " anvil gave no rename result");
            menu.getSlot(AnvilMenu.RESULT_SLOT).onTake(player, result);
            BlockState now = level.getBlockState(pos);
            if (!now.is(anvil))
            {
                if (!now.is(block("chipped_" + metal + "_anvil")))
                    throw new AssertionError("The " + metal + " anvil wore into " + now);
                level.removeBlock(pos, false);
                return;
            }
        }
        throw new AssertionError("The " + metal + " anvil never wore in 3000 uses");
    }

    /** Drops each metal's anvil from high up; it lands as itself or its own chipped stage, never a vanilla one. */
    private static void assertFallWear(ClientGameTestContext context, TestServerContext server)
    {
        for (int metal = 0; metal < METALS.size(); metal++)
        {
            int x = 20 + metal * 2;
            server.runCommand("setblock " + x + " " + (GROUND_Y + 30) + " 20 " + MODID + ":" + METALS.get(metal) + "_anvil");
        }
        context.waitTicks(80);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int metal = 0; metal < METALS.size(); metal++)
            {
                var landed = level.getBlockState(new BlockPos(20 + metal * 2, GROUND_Y, 20));
                var own = METALS.get(metal);
                if (!landed.is(block(own + "_anvil")) && !landed.is(block("chipped_" + own + "_anvil")))
                    throw new AssertionError("The fallen " + own + " anvil landed as " + landed);
            }
        });
    }

    private static void assertTranslations()
    {
        for (var metal : METALS)
            for (var stage : STAGES)
                if (!Language.getInstance().has("block." + MODID + "." + stage + metal + "_anvil"))
                    throw new AssertionError("Missing translation for " + stage + metal + "_anvil");
    }

    private static Block block(String id)
    {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(MODID, id));
    }
}
