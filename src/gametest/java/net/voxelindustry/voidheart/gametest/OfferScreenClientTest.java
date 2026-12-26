package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.InteractionHand;
import net.voxelindustry.voidheart.client.screen.BlueprintScreen;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The screen a blessed contraption unfolds into: every design told in full at every window size, reached by the cursor and the keyboard, and never kept by a
 * double click or a held key that only meant to pick it.
 */
public class OfferScreenClientTest implements FabricClientGameTest
{
    private static final int[][] SIZES = { { 960, 720, 3 }, { 1280, 720, 3 }, { 1280, 720, 2 }, { 1920, 1080, 2 } };
    /** Past the end of the plates' unfolding. */
    private static final int     OPEN  = 10;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                var pool = server.computeOnServer(minecraft ->
                {
                    var tree = Knowledge.tree(minecraft.registryAccess());
                    return Blueprints.pool(tree).stream()
                            .map(blueprint ->
                            {
                                var research = Blueprints.researchOf(blueprint, tree).orElseThrow().getValue();
                                return new BlueprintPayloads.Design(blueprint, research.icon(), research.constellation());
                            })
                            .toList();
                });
                expect(pool.size() >= Blueprints.OFFERED, "Expected enough designs to offer, got " + pool);
                for (var size : SIZES)
                    looks(context, pool, size);

                resize(context, 1280, 720, 2);
                mouse(context, pool);
                keyboard(context, pool);
                moments(context, pool);
            }
            finally
            {
                context.setScreen(() -> null);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void looks(ClientGameTestContext context, List<BlueprintPayloads.Design> pool, int[] size)
    {
        resize(context, size[0], size[1], size[2]);
        String name = "offer-" + size[0] / size[2] + "x" + size[1] / size[2];
        for (int from = 0; from < pool.size(); from += Blueprints.OFFERED)
        {
            int first = Math.min(from, pool.size() - Blueprints.OFFERED);
            var shown = pool.subList(first, first + Blueprints.OFFERED);
            open(context, shown);
            context.getInput().setCursorPos(2, 2);
            context.waitTicks(OPEN);
            for (int i = 0; i < shown.size(); i++)
            {
                int index = i;
                expect(!context.computeOnClient(minecraft -> screen(minecraft).isCut(index)), "Expected all of " + shown.get(i).blueprint() + " told at " + name);
            }
            context.takeScreenshot(name + "-" + first);
        }
        context.getInput().pressKey(InputConstants.KEY_2);
        context.waitTicks(3);
        context.takeScreenshot(name + "-picked");
        hover(context, plate(context, 0));
        context.takeScreenshot(name + "-hover");
    }

    private static void mouse(ClientGameTestContext context, List<BlueprintPayloads.Design> pool)
    {
        open(context, pool.subList(0, 3));
        context.waitTicks(OPEN);
        click(context, keep(context));
        expect(open(context), "Expected the button dead until something is picked");
        doubleClick(context, plate(context, 1));
        expect(open(context) && picked(context) == 1, "Expected a double click on a plate not picked yet only to pick it");
        context.waitTicks(OPEN);
        doubleClick(context, plate(context, 1));
        expect(!open(context), "Expected a double click on the plate picked to keep it");

        open(context, pool.subList(0, 3));
        click(context, plate(context, 2));
        click(context, keep(context));
        context.waitTicks(5);
        expect(!open(context), "Expected the button to keep what is picked");
    }

    private static void keyboard(ClientGameTestContext context, List<BlueprintPayloads.Design> pool)
    {
        open(context, pool.subList(0, 3));
        context.waitTicks(OPEN);
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(2);
        context.takeScreenshot("offer-focused");
        expect(picked(context) == -1, "Expected moving onto a plate not to pick it");
        context.getInput().holdKey(InputConstants.KEY_RETURN);
        context.waitTicks(4);
        expect(open(context) && picked(context) == 0, "Expected Enter to pick the plate the keyboard is on, picked " + picked(context));
        context.getInput().releaseKey(InputConstants.KEY_RETURN);
        context.getInput().pressKey(InputConstants.KEY_RIGHT);
        context.waitTicks(1);
        expect(picked(context) == 1, "Expected the arrow to move the pick, picked " + picked(context));
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(5);
        expect(!open(context), "Expected Enter to keep the plate picked");
    }

    /** The plates part way through opening and shutting. */
    private static void moments(ClientGameTestContext context, List<BlueprintPayloads.Design> pool)
    {
        open(context, pool.subList(0, 3));
        context.waitTicks(1);
        context.takeScreenshot("offer-unfolding");
        context.waitTicks(OPEN);
        context.getInput().pressKey(InputConstants.KEY_1);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.takeScreenshot("offer-folding");
        context.waitTicks(5);
        open(context, pool.subList(0, 1));
        context.waitTicks(OPEN);
        context.takeScreenshot("offer-single");
    }

    private static void doubleClick(ClientGameTestContext context, int[] at)
    {
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(1);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    private static void open(ClientGameTestContext context, List<BlueprintPayloads.Design> designs)
    {
        context.setScreen(() -> new BlueprintScreen(InteractionHand.MAIN_HAND, designs, designs.getFirst().blueprint()));
    }

    private static BlueprintScreen screen(net.minecraft.client.Minecraft minecraft)
    {
        return (BlueprintScreen) minecraft.gui.screen();
    }

    private static boolean open(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof BlueprintScreen);
    }

    private static int picked(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).picked());
    }

    private static int[] plate(ClientGameTestContext context, int index)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).plateCenter(index));
    }

    private static int[] keep(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).keepCenter());
    }
}
