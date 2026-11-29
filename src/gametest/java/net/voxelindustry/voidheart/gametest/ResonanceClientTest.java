package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Finished research makes the rest of its constellation cheaper to reveal: the repository screen shows the lowered price beside the struck base one, and a real
 * click on it spends only the lowered price.
 */
public class ResonanceClientTest implements FabricClientGameTest
{
    private static final int      GROUND     = -61;
    private static final BlockPos REPOSITORY = new BlockPos(0, GROUND + 1, 3);

    /** Rites, 7 insights, next to Void Flesh. */
    private static final Identifier VOID_VEIN = id("void_vein");
    /** Ten Rites researches, which take 40% off the rest of Rites at the default 4% each. */
    private static final List<String> FINISHED_RITES = List.of("altar_rite", "void_flesh", "shatter_forge", "void_energy", "void_furnace", "gnawer",
            "void_husbandry", "avenging_reach", "tria_prima", "sulfur_rite");
    private static final int BASE_PRICE = 7;
    private static final int PRICE      = 4;
    private static final int HELD       = 5;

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

                var data = knowledge(minecraft);
                FINISHED_RITES.forEach(path -> data.grant(id(path)));
                data.addInsights(HELD - data.getInsights());
                useOn(player, REPOSITORY);
            });
            context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
            context.waitFor(client -> ResearchScreen.snapshot.completed().size() == FINISHED_RITES.size() && ResearchScreen.snapshot.insights() == HELD, 100);
            context.waitTicks(30);

            int serverPrice = server.computeOnServer(minecraft ->
            {
                var tree = Knowledge.tree(minecraft.registryAccess());
                return knowledge(minecraft).insightPriceOf(tree.get(VOID_VEIN), Knowledge.rules(), tree);
            });
            expect(serverPrice == PRICE, "The server should price Void Vein at " + PRICE + " after ten Rites, got " + serverPrice);
            int clientPrice = context.computeOnClient(client ->
            {
                var tree = Knowledge.tree(client.level.registryAccess());
                return ResearchScreen.snapshot.insightPrice(tree.get(VOID_VEIN), tree);
            });
            expect(clientPrice == serverPrice, "The screen should show the price the server charges, got " + clientPrice + " against " + serverPrice);

            var node = context.computeOnClient(client -> screen(client).nodePosition(VOID_VEIN));
            var window = context.computeOnClient(client -> new int[] { client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight() });
            expect(node[0] > 0 && node[0] < window[0] && node[1] > 0 && node[1] < window[1],
                    "Void Vein should be on screen to click, it is at " + node[0] + "," + node[1]);
            click(context, node);
            context.waitTicks(5);
            expectClient(context, "A click on Void Vein should select it", client -> VOID_VEIN.equals(screen(client).selected()));

            var label = context.computeOnClient(client -> screen(client).actionMessage());
            String text = label.getString();
            expect(text.contains(String.valueOf(BASE_PRICE)) && text.contains(PRICE + " insights"), "The button should show the struck base price and the price, got: " + text);
            expect(struck(label, String.valueOf(BASE_PRICE)), "The base price on the button should be struck through: " + text);
            context.takeScreenshot("resonance-lowered-price");

            click(context, context.computeOnClient(client -> screen(client).actionPosition()));
            context.waitFor(client -> ResearchScreen.snapshot.revealed().contains(VOID_VEIN), 100);
            int left = server.computeOnServer(minecraft -> knowledge(minecraft).getInsights());
            expect(left == HELD - PRICE, "Revealing should spend " + PRICE + " insights, " + left + " are left of " + HELD);
            context.waitTicks(10);
            context.takeScreenshot("resonance-revealed");
        }
    }

    /** Whether the label holds this text in a struck-through part. */
    private static boolean struck(Component label, String text)
    {
        var found = new AtomicBoolean();
        label.visit((Style style, String part) ->
        {
            if (part.contains(text) && style.isStrikethrough())
                found.set(true);
            return Optional.empty();
        }, Style.EMPTY);
        return found.get();
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
