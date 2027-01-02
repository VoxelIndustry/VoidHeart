package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.render.conquest.LastDescent;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.last.LastStanding;
import net.voxelindustry.voidheart.client.render.conquest.last.LastWay;
import net.voxelindustry.voidheart.client.screen.LastScreen;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;
import static net.voxelindustry.voidheart.gametest.LastSceneKit.*;

/**
 * The fifth world hauled in, with a grand one among them, puts out the lights of a player's table. Leaned over, it waits again if they leave early by a key,
 * sneaking or a blow, over a relog too; seen through, it is never there again and gives what it is for.
 */
public class LastSceneClientTest implements FabricClientGameTest
{
    private static final int SHUTS_IN = 10;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = saveClient(context);
            try
            {
                world.getConnection().waitForChunksRender();
                build(context, server);
                callsAtTheFifth(context, server);
                onlyWithAnEmptyHand(context, server);
                leftEarly(context, "Escape", input -> input.getInput().pressKey(InputConstants.KEY_ESCAPE));
                leftEarly(context, "sneaking", input -> input.getInput().pressKey(InputConstants.KEY_LSHIFT));
                leftEarly(context, "a blow", input ->
                {
                    server.runOnServer(minecraft -> player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().magic(), 1));
                    input.waitTicks(4);
                });
                expect(!server.computeOnServer(LastSceneClientTest::answered), "Left early it should still wait");
                save = world.getWorldSave();
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            var saved = saveClient(context);
            try
            {
                world.getConnection().waitForChunksRender();
                stand(context, server);
                waitUntilDark(context);
                seenThrough(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        // Told from the network's thread, in its own time
        waitForClient(context, 400, "Whoever leaves a world keeps nothing of its hauls", minecraft -> LastStanding.get().last().isEmpty());
    }

    private static void callsAtTheFifth(ClientGameTestContext context, TestServerContext server)
    {
        last(server, "hauls 4");
        context.waitTicks(80);
        expectClient(context, "Four worlds should leave the table as it is", minecraft -> WarTables.dark(ANCHOR) == 0 && LastStanding.get().nearness() == 2);
        last(server, "haul verdant small");
        context.waitTicks(80);
        expectClient(context, "Five without a grand one should leave the table as it is", minecraft -> WarTables.dark(ANCHOR) == 0);
        try (var heard = HeardSounds.listen(context, List.of(VoidHeartSounds.CONQUEST_LAST_DIMS)))
        {
            last(server, "haul frozen grand");
            waitUntilDark(context);
            heard.waitFor(VoidHeartSounds.CONQUEST_LAST_DIMS, 1, "A table went dark unheard");
        }
        expectClient(context, "Its player should be told of every land and the last", minecraft ->
                LastStanding.get().seat().size() == 6 && LastStanding.get().last().orElseThrow() == Land.FROZEN);
        expectClient(context, "Jade should say it can be leaned over", minecraft -> WarTables.told(TABLE).size() == 2);
    }

    private static void onlyWithAnEmptyHand(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, new ItemStack(Items.STICK)));
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        expectClient(context, "With something in hand nobody leans over it", minecraft -> !LastDescent.leaning());
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, ItemStack.EMPTY));
        context.waitTicks(6);
    }

    private static void lean(ClientGameTestContext context)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        expectClient(context, "Using a dark table with an empty hand should begin it", minecraft -> minecraft.gui.screen() instanceof LastScreen && LastDescent.leaning());
    }

    private static void leftEarly(ClientGameTestContext context, String how, Consumer<ClientGameTestContext> leaves)
    {
        lean(context);
        context.waitFor(minecraft -> screen(minecraft).ready(), 20 * 600);
        context.runOnClient(minecraft -> screen(minecraft).holdAt(LastWay.SAYS_MORE, true));
        context.waitTicks(5);
        leaves.accept(context);
        waitForClient(context, SHUTS_IN, "It should be left by " + how, minecraft -> minecraft.gui.screen() == null && !LastDescent.leaning());
        context.waitTicks(20);
        expectClient(context, "Left by " + how + " the table should still be dark", minecraft -> WarTables.dark(ANCHOR) >= 1);
    }

    private static void seenThrough(ClientGameTestContext context, TestServerContext server)
    {
        expect(!server.computeOnServer(minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.PANTHEON)), "What it gives should not be known before");
        try (var heard = HeardSounds.listen(context, List.of(VoidHeartSounds.CONQUEST_LAST_SINKS, VoidHeartSounds.CONQUEST_LAST_CHORD, VoidHeartSounds.CONQUEST_LAST_BELL)))
        {
            lean(context);
            waitForClient(context, 20 * 600, "It should get to its hall", minecraft -> screen(minecraft).ticks(0) > 20);
            context.runOnClient(minecraft -> screen(minecraft).holdAt(LastWay.SAYS - 30, true));
            waitForClient(context, LastWay.ENDS, "It should end by itself", minecraft -> minecraft.gui.screen() == null);
            heard.waitFor(VoidHeartSounds.CONQUEST_LAST_SINKS, 1, "Its player sank unheard");
            heard.waitFor(VoidHeartSounds.CONQUEST_LAST_CHORD, 1, "Its chord was never heard");
            heard.waitFor(VoidHeartSounds.CONQUEST_LAST_BELL, 1, "Its bell was never heard");
        }
        waitForClient(context, LastWay.RISES + SHUTS_IN, "The view should come back up from the table", minecraft -> !LastDescent.leaning());
        waitFor(context, server, 40, "It should count as heard", LastSceneClientTest::answered);
        expect(server.computeOnServer(minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.PANTHEON)), "It should teach what it is for");
        expect(server.computeOnServer(minecraft -> advanced(minecraft, "conquest_last")), "It should be an advancement");
        waitForClient(context, 200, "The table should light up again", minecraft -> WarTables.dark(ANCHOR) == 0);
        last(server, "haul arid grand");
        context.waitTicks(80);
        expectClient(context, "Heard once it should never call again", minecraft -> WarTables.dark(ANCHOR) == 0 && !LastStanding.get().waits());
    }

    private static boolean answered(MinecraftServer minecraft)
    {
        return AdriftWorlds.hauls(minecraft, player(minecraft).getUUID()).answered();
    }
}
