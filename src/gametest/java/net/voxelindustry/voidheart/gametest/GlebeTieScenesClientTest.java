package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The scenes of the researches where the Glebe meets the other constellations, each step captured: Verdant Growth, Living Sod and Perennial; and those of
 * Climbing Things, whose strains lend each other their feeds.
 */
public class GlebeTieScenesClientTest implements FabricClientGameTest
{
    private static final BlockPos REPOSITORY = new BlockPos(0, FLAT_FEET, 3);
    private static final List<String> RESEARCHES = List.of("climbing_things", "verdant_growth", "living_sod", "perennial");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode survival @a");
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 10");
                context.waitTicks(5);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                    useOn(player, REPOSITORY);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    useOn(player, REPOSITORY);
                    var data = knowledge(minecraft);
                    ResearchScenes.researches().forEach(data::grant);
                });
                context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
                context.waitTicks(30);
                resize(context, 854, 480, 2);
                for (var name : RESEARCHES)
                {
                    var research = id(name);
                    context.runOnClient(client -> screen(client).showScene(research));
                    context.waitTicks(3);
                    if (!context.computeOnClient(client -> screen(client).sceneOpen()))
                        throw new AssertionError("The research " + research + " should have a scene to open");
                    hover(context, new int[] { 2, 2 });
                    int tabs = context.computeOnClient(client -> screen(client).sceneTabs());
                    for (int tab = 0; tab < tabs; tab++)
                    {
                        if (tab > 0)
                        {
                            context.getInput().pressKey(InputConstants.KEY_TAB);
                            context.waitTicks(3);
                        }
                        int steps = context.computeOnClient(client -> screen(client).sceneSteps());
                        for (int step = 0; step < steps; step++)
                        {
                            int held = step;
                            context.runOnClient(client -> screen(client).holdScene(held));
                            context.waitTicks(2);
                            context.takeScreenshot("glebe-tie-scene-" + name + (tab > 0 ? "-tab" + tab : "") + "-step" + step);
                        }
                    }
                }
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
