package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.GoldenPath;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The way down shows on the research map: the armillary as a shadow from the start with the golden seam leading to it, walked as the path is taken, a glint
 * running along it, and research needing what is found below waiting as a shadow until that is held.
 */
public class ResearchReachClientTest implements FabricClientGameTest
{
    private static final int      GROUND     = -61;
    private static final BlockPos REPOSITORY = new BlockPos(0, GROUND + 1, 3);

    private static final Identifier ARMILLARY  = id("armillary");
    private static final Identifier DAEDALUS   = id("daedalus");
    private static final Identifier COGITATION = id("cogitation");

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
            });
            context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
            context.waitTicks(30);

            expectClient(context, "The armillary should show as a shadow from the start", client -> screen(client).isShadow(ARMILLARY));
            expectClient(context, "The Daedalus should wait for the armillary before it shows", client -> !screen(client).isShadow(DAEDALUS));
            context.takeScreenshot("reach-fresh-map");
            context.runOnClient(client -> screen(client).show(ARMILLARY));
            context.waitTicks(20);
            context.takeScreenshot("reach-fresh-armillary");
            context.runOnClient(client -> screen(client).deselect());

            // Halfway down: the seam is walked to the forge, and Cogitation, next to Patient Study, waits on a brain from below
            grant(server, "altar_rite", "void_flesh", "shatter_forge", "archive_expansion", "patient_study");
            context.waitFor(client -> ResearchScreen.snapshot.completed().contains(id("shatter_forge")), 100);
            // Let the finishing blooms and the advancement toast pass, and leave the map bare
            context.waitTicks(140);
            context.runOnClient(client -> screen(client).deselect());
            context.waitTicks(5);
            expectClient(context, "Cogitation should show as a shadow until a brain is held", client -> screen(client).isShadow(COGITATION));
            boolean offered = server.computeOnServer(minecraft -> knowledge(minecraft).isDiscoverable(Knowledge.tree(minecraft.registryAccess()).get(COGITATION)));
            expect(!offered, "The server should not offer Cogitation before a brain is held");
            context.takeScreenshot("reach-walked");

            // Short of insights, the reveal button says what is held against the price, the held count in red
            server.runOnServer(minecraft -> knowledge(minecraft).addInsights(1 - knowledge(minecraft).getInsights()));
            context.waitFor(client -> ResearchScreen.snapshot.insights() == 1, 100);
            context.runOnClient(client -> screen(client).show(id("void_energy")));
            context.waitTicks(10);
            var label = context.computeOnClient(client -> screen(client).actionMessage());
            expect(label.getString().equals("1 of 4 insights"), "Short of insights, the button should read 1 of 4 insights, got " + label.getString());
            var held = new java.util.concurrent.atomic.AtomicInteger();
            label.visit((style, part) ->
            {
                if (part.equals("1") && style.getColor() != null)
                    held.set(style.getColor().getValue());
                return java.util.Optional.empty();
            }, net.minecraft.network.chat.Style.EMPTY);
            expect(held.get() == 0xEF8A98, "The held count should be red, its colour is " + Integer.toHexString(held.get()));
            context.takeScreenshot("reach-short-of-insights");
            context.runOnClient(client -> screen(client).deselect());
            for (int frame = 0; frame < 14; frame++)
            {
                context.waitTicks(15);
                context.takeScreenshot("reach-glint-" + frame);
            }

            context.runOnClient(client -> screen(client).show(COGITATION));
            context.waitTicks(10);
            int[] node = context.computeOnClient(client -> screen(client).nodePosition(COGITATION));
            context.runOnClient(client -> screen(client).deselect());
            hover(context, node);
            context.waitTicks(5);
            context.takeScreenshot("reach-clue-shadow");

            server.runOnServer(minecraft -> player(minecraft).getInventory().add(new ItemStack(VoidHeartItems.WRIGGLING_BRAIN)));
            context.waitFor(client -> ResearchScreen.snapshot.noticed().contains(id("wriggling_brain")), 100);
            context.waitTicks(10);
            expectClient(context, "Holding a brain should bring Cogitation into reach", client -> screen(client).isShown(COGITATION) && !screen(client).isShadow(COGITATION));
            offered = server.computeOnServer(minecraft -> knowledge(minecraft).isDiscoverable(Knowledge.tree(minecraft.registryAccess()).get(COGITATION)));
            expect(offered, "The server should offer Cogitation once a brain was held");
            context.takeScreenshot("reach-clue-found");

            // The whole path walked: the glint stops and the Daedalus is known
            var steps = server.computeOnServer(minecraft -> GoldenPath.steps(Knowledge.tree(minecraft.registryAccess())));
            grant(server, steps.stream().map(Identifier::getPath).toArray(String[]::new));
            context.waitFor(client -> ResearchScreen.snapshot.completed().containsAll(steps), 100);
            context.waitTicks(20);
            context.runOnClient(client -> screen(client).show(DAEDALUS));
            context.waitTicks(20);
            context.runOnClient(client -> screen(client).deselect());
            context.takeScreenshot("reach-path-walked");
            context.runOnClient(client -> client.player.closeContainer());
        }
    }

    private static void grant(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, String... research)
    {
        server.runOnServer(minecraft -> List.of(research).forEach(path -> knowledge(minecraft).grant(id(path))));
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
