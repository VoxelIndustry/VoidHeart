package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A covenant mate's repository, opened by the player: it reads, never works. The mate finished the Altar Rite, Void Flesh after it and the Shatter Forge
 * after that. Knowing nothing, the player sees the Altar Rite done and the two beyond it only as veiled shapes; once they finish the Altar Rite
 * themselves, Void Flesh comes into reach and only the Shatter Forge stays veiled. A reveal pressed anyway changes nothing, and once the mate is gone
 * from the covenant, the repository refuses the player.
 */
public class RepositoryVisitClientTest implements FabricClientGameTest
{
    private static final int        GROUND        = -60;
    private static final BlockPos   REPOSITORY    = new BlockPos(3, GROUND, 0);
    private static final UUID       MATE          = UUID.fromString("a1a1a1a1-0000-4000-8000-0000000000a1");
    private static final Identifier ALTAR_RITE    = id("altar_rite");
    private static final Identifier VOID_FLESH    = id("void_flesh");
    private static final Identifier SHATTER_FORGE = id("shatter_forge");
    private static final Identifier ARCHIVE       = id("archive_expansion");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // All tests share one client, so it gets back the camera it came with
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 -90 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            server.runOnServer(minecraft ->
            {
                var self = player(minecraft).getUUID();
                var covenants = Covenants.get(minecraft);
                expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(),
                        "The player and the mate should share a covenant");
                var mate = KnowledgeState.get(minecraft).of(MATE);
                mate.grant(ALTAR_RITE);
                mate.grant(VOID_FLESH);
                mate.grant(SHATTER_FORGE);

                // The repository stands in the world as the mate's own
                var player = player(minecraft);
                player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                useOn(player, REPOSITORY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                ((KnowledgeRepositoryTile) player.level().getBlockEntity(REPOSITORY)).setOwner(MATE);
            });

            open(context, server);
            context.waitFor(client -> ResearchScreen.visit.visiting() && ResearchScreen.snapshot.completed().contains(ALTAR_RITE), 60);
            expectClient(context, "Knowing nothing, the player should see Void Flesh and the Shatter Forge only veiled",
                    client -> ResearchScreen.visit.veiled().containsAll(java.util.List.of(VOID_FLESH, SHATTER_FORGE)));
            expectClient(context, "The veiled research should not be told as finished",
                    client -> !ResearchScreen.snapshot.completed().contains(VOID_FLESH) && !ResearchScreen.snapshot.completed().contains(SHATTER_FORGE));
            expectClient(context, "The screen should say whose repository it is", client -> ResearchScreen.visit.owner().isEmpty()
                    || !ResearchScreen.visit.owner().equals(client.player.getScoreboardName()));
            context.waitTicks(10);
            context.takeScreenshot("repository-visit-veiled");
            // The vapour moves: a second look a little later should differ there
            context.waitTicks(12);
            context.takeScreenshot("repository-visit-veiled-later");

            // A reveal pressed anyway is refused: the mate's tree and the player's own stay as they were
            var before = server.computeOnServer(minecraft -> knowledge(minecraft, player(minecraft).getUUID()).getRevealed().size()
                    + knowledge(minecraft, MATE).getRevealed().size());
            context.runOnClient(client -> ClientPlayNetworking.send(new KnowledgePayloads.Action(KnowledgePayloads.Action.Kind.REVEAL, Optional.of(ARCHIVE))));
            context.waitTicks(10);
            var after = server.computeOnServer(minecraft -> knowledge(minecraft, player(minecraft).getUUID()).getRevealed().size()
                    + knowledge(minecraft, MATE).getRevealed().size());
            expect(before.equals(after), "Nothing should be revealed from a mate's repository, revealed went from " + before + " to " + after);

            close(context);

            // One step further for the player, one step further into the mate's tree
            server.runOnServer(minecraft -> knowledge(minecraft, player(minecraft).getUUID()).grant(ALTAR_RITE));
            open(context, server);
            context.waitFor(client -> ResearchScreen.visit.visiting() && ResearchScreen.snapshot.completed().contains(VOID_FLESH), 60);
            expectClient(context, "With the Altar Rite done, Void Flesh should come into reach and only the Shatter Forge stay veiled",
                    client -> !ResearchScreen.visit.veiled().contains(VOID_FLESH) && ResearchScreen.visit.veiled().contains(SHATTER_FORGE));
            context.waitTicks(10);
            context.takeScreenshot("repository-visit-reach");
            close(context);

            // Out of the covenant, the mate's repository is closed to the player
            server.runOnServer(minecraft -> Covenants.get(minecraft).change(book -> book.leave(player(minecraft).getUUID())));
            server.runOnServer(minecraft -> useOn(player(minecraft), REPOSITORY));
            context.waitTicks(10);
            expectClient(context, "A former mate should not open the repository", client -> !(client.gui.screen() instanceof ResearchScreen));

            // Back at their own repository, the player reads their own tree again
            server.runOnServer(minecraft -> ((KnowledgeRepositoryTile) minecraft.overworld().getBlockEntity(REPOSITORY)).setOwner(player(minecraft).getUUID()));
            // Knowing what the mate's tree, as last read, does not show, so the swap back has something it could wrongly play as news
            server.runOnServer(minecraft -> knowledge(minecraft, player(minecraft).getUUID()).grant(SHATTER_FORGE));
            open(context, server);
            context.waitFor(client -> !ResearchScreen.visit.visiting(), 60);
            context.waitFor(client -> ResearchScreen.snapshot.completed().contains(SHATTER_FORGE), 60);
            expectClient(context, "Coming back from a mate's tree, the player's own research should not play as just learned",
                    client -> ((ResearchScreen) client.gui.screen()).bloomCount() == 0);
            expectClient(context, "At their own repository, nothing should be veiled", client -> ResearchScreen.visit.veiled().isEmpty());
            close(context);
        }
    }

    private static void open(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> useOn(player(minecraft), REPOSITORY));
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(10);
    }

    private static void close(ClientGameTestContext context)
    {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    private static PlayerKnowledge knowledge(MinecraftServer minecraft, UUID player)
    {
        return KnowledgeState.get(minecraft).of(player);
    }
}
