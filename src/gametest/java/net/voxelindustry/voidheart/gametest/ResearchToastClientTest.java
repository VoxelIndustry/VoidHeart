package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.screen.ReadKey;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.client.screen.ResearchToast;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryBlock;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A research finishing beside the repository shows on the repository alone, one finishing away from it brings a toast, taken through its moments.
 */
public class ResearchToastClientTest implements FabricClientGameTest
{
    private static final int      GROUND     = -61;
    private static final BlockPos REPOSITORY = new BlockPos(0, GROUND + 1, 4);

    private static final Identifier NEAR = Identifier.fromNamespaceAndPath("voidheart", "patient_study");
    private static final Identifier AWAY = Identifier.fromNamespaceAndPath("voidheart", "vast_archive");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // All tests share one client, so the HUD and camera are put back as they were
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.gui.toastManager().clear();
            });
            // Toasts are drawn with the HUD, so a hidden one would leave them out of every frame
            hideGui(context, false);

            server.runOnServer(minecraft ->
            {
                var level = player(minecraft).level();
                level.setBlockAndUpdate(REPOSITORY, VoidHeartBlocks.KNOWLEDGE_REPOSITORY.defaultBlockState().setValue(KnowledgeRepositoryBlock.FACING, Direction.NORTH));
                ((KnowledgeRepositoryTile) level.getBlockEntity(REPOSITORY)).setOwner(player(minecraft).getUUID());
                Knowledge.bind(minecraft, player(minecraft).getUUID(), GlobalPos.of(level.dimension(), REPOSITORY));
            });

            // Beside the repository its own flare tells it
            aimFrom(context, server, 0.5, GROUND + 1, 0.5, 0.5, GROUND + 2.3, 4.5, 3);
            finishSoon(server, NEAR);
            for (int tick = 0; !finished(server, NEAR); tick++)
            {
                if (tick > 200)
                    throw new AssertionError("The research beside the repository should finish");
                context.waitTicks(1);
            }
            context.waitTicks(20);
            if (context.computeOnClient(client -> client.gui.toastManager().getToast(ResearchToast.class, Toast.NO_TOKEN) != null))
                throw new AssertionError("No toast should come up beside the repository");
            context.takeScreenshot("research-toast-near-none");

            // Out of sight of it, a toast comes
            aimFrom(context, server, 0.5, GROUND + 1, -40.5, 0.5, GROUND + 1.5, -50, 3);
            finishSoon(server, AWAY);
            context.waitFor(client -> client.gui.toastManager().getToast(ResearchToast.class, Toast.NO_TOKEN) != null, 200);
            if (!context.computeOnClient(client -> client.gui.toastManager().getToast(ResearchToast.class, Toast.NO_TOKEN).showsIdle()))
                throw new AssertionError("With research left to start, the toast should tell the repository stands idle");
            context.waitTicks(6);
            context.takeScreenshot("research-toast-slide");
            context.waitTicks(12);
            context.takeScreenshot("research-toast-filling");
            context.waitTicks(10);
            context.takeScreenshot("research-toast-flare-0");
            context.waitTicks(4);
            context.takeScreenshot("research-toast-flare-1");
            context.waitTicks(10);
            context.takeScreenshot("research-toast-flare-2");
            context.waitTicks(40);
            context.takeScreenshot("research-toast-hold");
            context.waitFor(client -> client.gui.toastManager().getToast(ResearchToast.class, Toast.NO_TOKEN) == null, 400);
            context.takeScreenshot("research-toast-gone");

            // The last research of the tree leaves nothing to start, so the idle line stays out
            server.runOnServer(minecraft ->
            {
                var data = Knowledge.of(minecraft, player(minecraft).getUUID());
                Knowledge.tree(minecraft.registryAccess()).keySet().forEach(data::grant);
                data.getCompleted().remove(NEAR);
            });
            finishSoon(server, NEAR);
            context.waitFor(client -> client.gui.toastManager().getToast(ResearchToast.class, Toast.NO_TOKEN) != null, 200);
            if (context.computeOnClient(client -> client.gui.toastManager().getToast(ResearchToast.class, Toast.NO_TOKEN).showsIdle()))
                throw new AssertionError("With nothing left to start, the toast should not tell the repository stands idle");
            context.waitTicks(60);
            context.takeScreenshot("research-toast-last");

            // While it shows, the read key opens the research it announces
            if (!NEAR.equals(context.computeOnClient(client -> ResearchToast.showingResearch())))
                throw new AssertionError("The toast showing should be the one the key reads, not " + context.computeOnClient(client -> ResearchToast.showingResearch()));
            context.getInput().holdKey(options -> ReadKey.READ);
            try
            {
                context.waitFor(client -> client.gui.screen() instanceof ResearchScreen, 40);
            }
            finally
            {
                context.getInput().releaseKey(options -> ReadKey.READ);
            }
            for (int tick = 0; tick < 40 && !context.computeOnClient(client -> NEAR.equals(((ResearchScreen) client.gui.screen()).selected())); tick++)
                context.waitTicks(1);
            if (!context.computeOnClient(client -> NEAR.equals(((ResearchScreen) client.gui.screen()).selected())))
                throw new AssertionError("The read key should open the finished research from its toast, selected " + context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).selected()) + ", page " + context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).pageItem()));
            context.takeScreenshot("research-toast-read");
            for (int press = 0; press < 4 && context.computeOnClient(client -> client.gui.screen() != null); press++)
            {
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitTicks(3);
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    private static void finishSoon(TestServerContext server, Identifier id)
    {
        server.runOnServer(minecraft ->
        {
            var data = Knowledge.of(minecraft, player(minecraft).getUUID());
            var research = Knowledge.tree(minecraft.registryAccess()).get(id);
            data.addKnowledge(10_000);
            data.getRevealed().add(id);
            data.getProgress().put(id, data.knowledgeCostOf(id, research) - 0.2);
            if (data.getActive().filter(id::equals).isEmpty())
                data.toggleActive(id);
        });
    }

    private static boolean finished(TestServerContext server, Identifier id)
    {
        return server.computeOnServer(minecraft -> KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).getCompleted().contains(id));
    }
}
