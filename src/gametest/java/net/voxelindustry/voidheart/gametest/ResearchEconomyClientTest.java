package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The repository's economy in play: a sneaking use feeds a whole stack, what was fed recovers in time, what the store cannot hold distils into the next
 * insight, an insight dearer than the store is poured in parts, and breaking off a research with momentum asks first.
 */
public class ResearchEconomyClientTest implements FabricClientGameTest
{
    private static final int      GROUND     = -61;
    private static final BlockPos REPOSITORY = new BlockPos(0, GROUND + 1, 3);

    private static final Identifier ARCHIVE_EXPANSION = id("archive_expansion");
    private static final Identifier ALTAR_RITE        = id("altar_rite");
    private static final Identifier AMETHYST          = BuiltInRegistries.ITEM.getKey(Items.AMETHYST_SHARD);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var config = VoidHeartConfig.get();
        float recovery = config.feedRecoveryMinutes;
        float momentumStep = config.momentumStepMinutes;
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
                knowledge(minecraft).addKnowledge(-knowledge(minecraft).getKnowledge());
            });

            feedsAStackAndRecovers(context, server, config);
            distilsAndPours(context, server);
            warnsBeforeBreakingOffMomentum(context, server, config);
        }
        finally
        {
            config.feedRecoveryMinutes = recovery;
            config.momentumStepMinutes = momentumStep;
        }
    }

    /** Amethyst gives 2 at first, then 0.6 four times and 0.2 three times, 5 in all before it is spent. */
    private static void feedsAStackAndRecovers(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, VoidHeartConfig config)
    {
        // Through the player's own input: sneaking, aimed at the repository, a right click
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD, 16)));
        aimFrom(context, server, 0.5, GROUND + 1, 0.5, 0.5, GROUND + 1.5, REPOSITORY.getZ());
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        rightClick(context);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
        int left = server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount());
        double gained = server.computeOnServer(minecraft -> knowledge(minecraft).getKnowledge());
        expect(left == 8, "A sneaking use should feed the eight amethyst that still give something, " + left + " of 16 are left");
        // Gathering at the base rate adds a little over the ticks the real click takes
        expect(gained >= 5 - 1E-6 && gained < 5.25, "The eight should give 5 knowledge, got " + gained);
        double spent = server.computeOnServer(minecraft -> knowledge(minecraft).yieldOf(AMETHYST, 2));
        expect(spent == 0, "Amethyst should be spent after eight, it still gives " + spent);

        // A step every 3 seconds, so the eight feeds fall back within half a minute of game time
        config.feedRecoveryMinutes = 0.05F;
        context.waitTicks(30 * 20);
        double recovered = server.computeOnServer(minecraft -> knowledge(minecraft).yieldOf(AMETHYST, 2));
        expect(recovered == 2, "Amethyst should give in full again once recovered, it gives " + recovered);

        // A block that feeds knowledge is still placed against the repository while sneaking, not fed
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.VOIDSTONE, 4)));
        double before = server.computeOnServer(minecraft -> knowledge(minecraft).getKnowledge());
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        rightClick(context);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
        // Placed against whichever face the aim struck, so it is found beside the repository and the hand holds one fewer
        var placedAt = server.computeOnServer(minecraft ->
        {
            var level = player(minecraft).level();
            for (var pos : BlockPos.betweenClosed(REPOSITORY.offset(-1, -1, -1), REPOSITORY.offset(1, 1, 1)))
                if (level.getBlockState(pos).is(net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.VOIDSTONE))
                    return pos.immutable();
            return null;
        });
        int held = server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount());
        double after = server.computeOnServer(minecraft -> knowledge(minecraft).getKnowledge());
        expect(placedAt != null && held == 3, "Sneaking with voidstone should place one against the repository, holds " + held);
        expect(after - before < 0.25, "Placing voidstone should feed nothing, knowledge went from " + before + " to " + after);
        server.runOnServer(minecraft ->
        {
            player(minecraft).level().setBlockAndUpdate(placedAt, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
    }

    private static void distilsAndPours(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server)
    {
        // Fill the store, so all that gathers from now on spills into the next insight
        server.runOnServer(minecraft ->
        {
            var data = knowledge(minecraft);
            var tree = Knowledge.tree(minecraft.registryAccess());
            data.addKnowledge(data.cap(Knowledge.rules(), tree) - data.getKnowledge());
        });
        double before = server.computeOnServer(minecraft -> knowledge(minecraft).getInsightProgress());
        context.waitTicks(10 * 20);
        double after = server.computeOnServer(minecraft -> knowledge(minecraft).getInsightProgress());
        expect(after > before + 0.5, "A full store should distil what gathers into the next insight, it went from " + before + " to " + after);

        // Buy until the next insight asks more than the store can hold, then pour twice
        server.runOnServer(minecraft ->
        {
            var data = knowledge(minecraft);
            var rules = Knowledge.rules();
            var tree = Knowledge.tree(minecraft.registryAccess());
            // Well past the store's size, since distilling keeps filling the next insight while the test waits
            while (data.insightCost(rules) <= data.cap(rules, tree) + 10)
            {
                data.addKnowledge(data.insightRemaining(rules));
                data.buyInsight(rules);
            }
            data.addKnowledge(data.cap(rules, tree) - data.getKnowledge());
            useOn(player(minecraft), REPOSITORY);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(20);
        int insights = server.computeOnServer(minecraft -> knowledge(minecraft).getInsights());
        send(context, KnowledgePayloads.Action.Kind.BUY_INSIGHT);
        context.waitTicks(10);
        double poured = server.computeOnServer(minecraft -> knowledge(minecraft).getInsightProgress());
        double held = server.computeOnServer(minecraft -> knowledge(minecraft).getKnowledge());
        expect(held < 1 && poured > 25, "Pouring an insight dearer than the store should pour all it holds, " + held + " held and " + poured + " poured");
        context.takeScreenshot("economy-poured-in-part");

        server.runOnServer(minecraft ->
        {
            var data = knowledge(minecraft);
            data.addKnowledge(data.insightRemaining(Knowledge.rules()));
        });
        send(context, KnowledgePayloads.Action.Kind.BUY_INSIGHT);
        context.waitTicks(10);
        int made = server.computeOnServer(minecraft -> knowledge(minecraft).getInsights());
        expect(made == insights + 1, "The second pour should finish the insight, " + made + " insights against " + insights + " before");
        context.runOnClient(client -> client.player.closeContainer());
        context.waitFor(client -> client.gui.screen() == null);
        // Let the close reach the server before the next open, or it closes the new menu instead
        context.waitTicks(10);
    }

    private static void warnsBeforeBreakingOffMomentum(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
                                                       VoidHeartConfig config)
    {
        // A step of momentum every 3 seconds
        config.momentumStepMinutes = 0.05F;
        server.runOnServer(minecraft ->
        {
            var data = knowledge(minecraft);
            data.grant(ALTAR_RITE);
            data.addInsights(20);
            var tree = Knowledge.tree(minecraft.registryAccess());
            data.reveal(ARCHIVE_EXPANSION, Knowledge.rules(), tree);
            data.reveal(id("void_flesh"), Knowledge.rules(), tree);
            data.addKnowledge(-data.getKnowledge());
            data.toggleActive(id("void_flesh"));
            useOn(player(minecraft), REPOSITORY);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        waitFor(context, server, 300, () -> server.computeOnServer(minecraft ->
                        "Momentum should build while Void Flesh runs: running " + knowledge(minecraft).getActive() + ", steps " + knowledge(minecraft).momentumSteps(Knowledge.rules())
                        + ", completed " + knowledge(minecraft).getCompleted()),
                minecraft -> knowledge(minecraft).momentumSteps(Knowledge.rules()) >= 1);
        waitForClient(context, 100, "The screen should be told of the momentum", client -> ResearchScreen.snapshot.upgrades().pace().momentum() >= 1);

        context.runOnClient(client -> screen(client).show(ARCHIVE_EXPANSION));
        context.waitTicks(10);
        click(context, context.computeOnClient(client -> screen(client).actionPosition()));
        context.waitTicks(10);
        var running = server.computeOnServer(minecraft -> knowledge(minecraft).getActive());
        expect(running.filter(id("void_flesh")::equals).isPresent(), "A first press should only warn, the running research is " + running);
        context.takeScreenshot("economy-momentum-warning");

        click(context, context.computeOnClient(client -> screen(client).actionPosition()));
        context.waitFor(client -> ResearchScreen.snapshot.active().filter(ARCHIVE_EXPANSION::equals).isPresent(), 100);
        int momentum = server.computeOnServer(minecraft -> knowledge(minecraft).momentumSteps(Knowledge.rules()));
        expect(momentum == 0, "Breaking off should lose the momentum, " + momentum + " steps are left");

        // Without the warning's second press, the server refuses to break off
        context.waitFor(client -> ResearchScreen.snapshot.upgrades().pace().momentum() >= 1, 200);
        context.runOnClient(client -> ClientPlayNetworking.send(new KnowledgePayloads.Action(KnowledgePayloads.Action.Kind.TOGGLE, Optional.of(id("void_flesh")))));
        context.waitTicks(10);
        var still = server.computeOnServer(minecraft -> knowledge(minecraft).getActive());
        expect(still.filter(ARCHIVE_EXPANSION::equals).isPresent(), "An unconfirmed switch should be refused, the running research is " + still);
        context.takeScreenshot("economy-momentum-card");
        context.runOnClient(client -> client.player.closeContainer());
    }

    private static void send(ClientGameTestContext context, KnowledgePayloads.Action.Kind kind)
    {
        context.runOnClient(client -> ClientPlayNetworking.send(new KnowledgePayloads.Action(kind, Optional.empty())));
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
