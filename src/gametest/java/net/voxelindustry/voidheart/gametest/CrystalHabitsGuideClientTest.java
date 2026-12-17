package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Opens the Chart of Habits from Cradled Growth's text with real clicks: the matrix of habits and crystals, a bundle's tooltip, scrolling, and closing.
 */
public class CrystalHabitsGuideClientTest implements FabricClientGameTest
{
    private static final int      GROUND     = -61;
    private static final BlockPos REPOSITORY = new BlockPos(0, GROUND + 1, 3);

    private static final Identifier CRYSTAL_CRADLE = id("crystal_cradle");
    private static final Identifier FED_GROWTH     = id("fed_growth");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + (GROUND + 1) + " 0.5 0 10");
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
                data.grant(CRYSTAL_CRADLE);
                data.grant(FED_GROWTH);
                data.grant(id("void_energy"));
                data.grant(id("armillary"));
            });
            context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
            context.waitTicks(30);
            resize(context, 854, 480, 2);

            click(context, new int[] { 5, 5 });
            click(context, context.computeOnClient(client -> screen(client).nodePosition(CRYSTAL_CRADLE)));
            hover(context, new int[] { 2, 2 });
            context.takeScreenshot("habits-guide-mention");
            var mention = context.computeOnClient(client -> screen(client).detailGuideMentionPosition());
            if (mention.isEmpty())
                throw new AssertionError("Cradled Growth's text should name the Chart of Habits");
            click(context, mention.get());
            if (!context.computeOnClient(client -> screen(client).guideOpen()))
                throw new AssertionError("A click on the guide's name should open it");
            hover(context, new int[] { 2, 2 });
            context.takeScreenshot("habits-guide-top");

            // The rows scroll under the crystals' heads until Searing comes into view
            for (int step = 0; step < 40 && context.computeOnClient(client -> screen(client).guideCellPosition(CrystalHabit.SEARING, CrystalKind.AZURIUM)).isEmpty(); step++)
            {
                context.runOnClient(client -> screen(client).mouseScrolled(427 / 2.0, 200, 0, -1));
                context.waitTicks(1);
            }
            context.waitTicks(2);
            var searing = context.computeOnClient(client -> screen(client).guideCellPosition(CrystalHabit.SEARING, CrystalKind.AZURIUM));
            if (searing.isEmpty())
                throw new AssertionError("Searing azurium should be drawn once Fed Growth is done");
            if (context.computeOnClient(client -> screen(client).guideCellPosition(CrystalHabit.SEARING, CrystalKind.MEMORIAM)).isPresent())
                throw new AssertionError("Memoriam never grows Searing, so its cell holds no bundle");
            hover(context, searing.get());
            context.takeScreenshot("habits-guide-tooltip");

            for (int step = 0; step < 30; step++)
                context.runOnClient(client -> screen(client).mouseScrolled(427 / 2.0, 140, 0, -1));
            context.waitTicks(2);
            hover(context, new int[] { 2, 2 });
            context.takeScreenshot("habits-guide-scrolled");

            resize(context, 1280, 720, 2);
            hover(context, new int[] { 2, 2 });
            context.takeScreenshot("habits-guide-large");
            resize(context, 854, 480, 2);

            click(context, context.computeOnClient(client -> screen(client).guideClosePosition()));
            if (context.computeOnClient(client -> screen(client).guideOpen()))
                throw new AssertionError("The close mark should close the guide");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
        }
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
