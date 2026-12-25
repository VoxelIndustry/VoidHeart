package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Astra;
import net.voxelindustry.voidheart.common.content.research.AstraBalance;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.ResearchPage;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * On the star's face insights are fed to each constellation's astra by clicking it, ten at a time or all the next breakthrough lacks with shift, and it
 * works them into breakthroughs of that constellation alone, which reveal its researches.
 */
public class ResearchAstraClientTest implements FabricClientGameTest
{
    private static final int        GROUND      = -60;
    private static final BlockPos   REPOSITORY  = new BlockPos(3, GROUND, 0);
    private static final Identifier WAYFARING           = id("wayfaring");
    private static final Identifier HOST                = id("host");
    private static final Identifier ASCENSION           = id("ascension");
    private static final Identifier TRAVEL_ANCHOR       = id("travel_anchor");
    private static final Identifier ABOMINATION_FACTORY = id("abomination_factory");
    private static final Identifier WRAITH_FRAME        = id("wraith_frame");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            ResearchScreen.resetFace();
            ResearchScreen.resetPan();
        }
    }

    private static void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 0 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            server.runCommand("execute as @a run voidheart research grant voidheart:the_shores");
            server.runCommand("execute as @a run voidheart research grant voidheart:rubicon");
            // What the Abomination Factory hangs from, so only its breakthrough is lacking
            for (var research : List.of("third_rank", "twin_giants"))
                server.runCommand("execute as @a run voidheart research grant voidheart:" + research);
            server.runCommand("execute as @a run voidheart research insights 400");
            int insights = server.computeOnServer(minecraft -> knowledge(minecraft).getInsights());

            openRepository(context, server);
            context.waitFor(client -> screen(client).starOpen(), 100);
            // The Rubicon's toasts would hide the corner of the map
            context.runOnClient(client -> client.gui.toastManager().clear());
            context.waitTicks(30);
            click(context, context.computeOnClient(client -> screen(client).eyePosition()));
            context.waitFor(client -> screen(client).face() == ResearchPage.STAR, 40);
            context.waitTicks(30);
            expectClient(context, "Each constellation of the star's face should stand an astra", client -> screen(client).astraPosition(WAYFARING) != null
                    && screen(client).astraPosition(HOST) != null);
            expectClient(context, "A research of the star's face should show once the Rubicon is crossed", client -> screen(client).showsOnFace(TRAVEL_ANCHOR));
            hover(context, new int[] { 4, 4 });
            context.waitTicks(5);
            context.takeScreenshot("astra-cold");

            int[] wayfaring = context.computeOnClient(client -> screen(client).astraPosition(WAYFARING));
            hover(context, wayfaring);
            context.waitTicks(5);
            context.takeScreenshot("astra-cold-tooltip");
            int handful = AstraBalance.PRESS_FEED;

            // One click feeds a handful
            click(context, wayfaring);
            waitFor(context, server, 40, "A click on an astra should feed it ten insights", minecraft -> knowledge(minecraft).getInsights() == insights - handful);
            expect(server.computeOnServer(minecraft -> taken(knowledge(minecraft).astraOf(WAYFARING))) == handful, "The insights should go to the astra clicked");
            expect(server.computeOnServer(minecraft -> knowledge(minecraft).astraOf(HOST)).equals(Astra.COLD), "The other astra should stay cold");

            // Until the server answers, an insight sent is no longer there to send again
            context.runOnClient(client ->
            {
                int before = screen(client).insightsLeft();
                var press = new MouseButtonEvent(wayfaring[0], wayfaring[1], new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
                screen(client).mouseClicked(press, false);
                expect(screen(client).insightsLeft() == before - handful, "Insights just sent should no longer count as held, " + screen(client).insightsLeft() + " are");
                expect(ResearchScreen.snapshot.insights() == before, "The server should not have answered within the same frame");
            });
            waitFor(context, server, 40, "The insights sent should be fed", minecraft -> knowledge(minecraft).getInsights() == insights - 2 * handful);
            waitForClient(context, 40, "Once answered, what the screen counts should be what the server holds",
                    client -> ResearchScreen.snapshot.insights() == insights - 2 * handful && screen(client).insightsLeft() == insights - 2 * handful);
            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).withdrawAstra(WAYFARING, handful);
                Knowledge.sendSnapshot(player(minecraft));
            });
            context.waitTicks(3);

            // Shift feeds what the next breakthrough still lacks
            int lacking = context.computeOnClient(client -> screen(client).shownAstra(WAYFARING).lacking());
            expect(lacking == Astra.costOf(0) - handful, "With ten insights fed the first breakthrough should lack " + (Astra.costOf(0) - handful) + ", not " + lacking);
            context.getInput().holdShift();
            click(context, wayfaring);
            context.getInput().releaseShift();
            waitFor(context, server, 40, "A shift-click on an astra should feed what the next breakthrough lacks", minecraft -> knowledge(minecraft).getInsights() == insights - handful - lacking);

            // With the next breakthrough paid, a click still feeds a handful toward the one after
            click(context, wayfaring);
            int fedSoFar = 2 * handful + lacking;
            waitFor(context, server, 40, "A click on an astra already fed enough should feed it ten insights", minecraft -> knowledge(minecraft).getInsights() == insights - fedSoFar);
            context.waitTicks(4);
            context.takeScreenshot("astra-fed");

            // A right-click takes a handful waiting on the orbit back
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            waitFor(context, server, 40, "A right-click on an astra should take ten insights back", minecraft -> knowledge(minecraft).getInsights() == insights - fedSoFar + handful);
            expect(server.computeOnServer(minecraft -> taken(knowledge(minecraft).astraOf(WAYFARING))) == fedSoFar - handful, "The insights taken back should leave the astra");

            // Played forward, it works the pile into breakthroughs, faster the more it has worked lately
            server.runCommand("execute as @a run voidheart research astra " + WAYFARING + " work 150");
            waitForClient(context, 40, "The astra should make a breakthrough as it works", client -> screen(client).shownAstra(WAYFARING).held() >= 1);
            var worked = server.computeOnServer(minecraft -> knowledge(minecraft).astraOf(WAYFARING));
            expect(worked.burn() != Astra.Burn.COLD, "An astra that worked a pile should burn, it is " + worked);
            context.waitTicks(2);
            context.takeScreenshot("astra-flare");
            hover(context, wayfaring);
            context.waitTicks(12);
            context.takeScreenshot("astra-kindled-tooltip");

            // A breakthrough reveals only its own constellation's researches, and costs no insight
            int insightsBefore = server.computeOnServer(minecraft -> knowledge(minecraft).getInsights());
            int heldBefore = worked.held();
            context.runOnClient(client -> screen(client).show(ABOMINATION_FACTORY));
            context.waitTicks(5);
            expectClient(context, "Another constellation's breakthroughs should not reveal a research of The Host", client -> !screen(client).actionActive());
            context.takeScreenshot("astra-reveal-lacking");
            context.runOnClient(client -> screen(client).show(TRAVEL_ANCHOR));
            context.waitTicks(5);
            expectClient(context, "Wayfaring's breakthrough should reveal the Travel Anchor", client -> screen(client).actionActive());
            expectClient(context, "The reveal plate should name the constellation it is paid from", client -> screen(client).actionMessage().getString().contains("Wayfaring"));
            hover(context, context.computeOnClient(client -> screen(client).actionPosition()));
            context.waitTicks(3);
            context.takeScreenshot("astra-reveal-ready");
            expectClient(context, "The tablet should leave Wayfaring's astra in sight", client -> !screen(client).coversAstra(WAYFARING));
            click(context, context.computeOnClient(client -> screen(client).actionPosition()));
            waitFor(context, server, 40, "Revealing the Travel Anchor should take", minecraft -> knowledge(minecraft).getRevealed().contains(TRAVEL_ANCHOR));
            expect(server.computeOnServer(minecraft -> knowledge(minecraft).astraOf(WAYFARING).held()) == heldBefore - 1, "Revealing should spend one breakthrough");
            expect(server.computeOnServer(minecraft -> knowledge(minecraft).getInsights()) == insightsBefore, "Revealing a research of the star's face should cost no insight");
            context.runOnClient(client -> screen(client).deselect());

            // Fed hard, it burns ablaze
            server.runOnServer(minecraft -> knowledge(minecraft).feedAstra(WAYFARING, 280));
            server.runCommand("execute as @a run voidheart research astra " + WAYFARING + " work 250");
            waitFor(context, server, 40, "Fed hard, the astra should burn ablaze", minecraft -> knowledge(minecraft).astraOf(WAYFARING).burn() == Astra.Burn.ABLAZE);
            server.runCommand("execute as @a run voidheart research astra " + HOST + " hold 5");
            // Held back until its maker has laid eyes on what serves in the palatine halls
            expectClient(context, "The Wraith Frame should stay off the page until its blueprint is known", client -> screen(client).hides(WRAITH_FRAME));
            server.runOnServer(minecraft -> BlessedContraptionItem.learn(player(minecraft), Blueprints.WRAITH_FRAME));
            context.waitFor(client -> !screen(client).hides(WRAITH_FRAME), 100);
            context.runOnClient(client -> client.gui.toastManager().clear());
            context.runOnClient(client -> screen(client).show(WRAITH_FRAME));
            context.waitTicks(30);
            expectClient(context, "The Host's breakthroughs should reveal the Wraith Frame", client -> screen(client).actionActive());
            context.takeScreenshot("astra-wraith-frame");
            context.runOnClient(client -> screen(client).deselect());
            context.waitTicks(20);
            // The other two worked as hard, to see how each constellation's burns
            server.runCommand("execute as @a run voidheart research insights 600");
            server.runOnServer(minecraft ->
            {
                for (var other : List.of(HOST, ASCENSION))
                    knowledge(minecraft).feedAstra(other, 260);
            });
            for (var other : List.of(HOST, ASCENSION))
                server.runCommand("execute as @a run voidheart research astra " + other + " work 260");
            context.waitTicks(10);
            hover(context, new int[] { 4, 4 });
            context.waitTicks(3);
            context.takeScreenshot("astra-ablaze");

            // With no insight left a click feeds nothing
            int left = server.computeOnServer(minecraft -> knowledge(minecraft).getInsights());
            server.runCommand("execute as @a run voidheart research insights " + -left);
            context.waitTicks(30);
            int[] host = context.computeOnClient(client -> screen(client).astraPosition(HOST));
            int hostTook = server.computeOnServer(minecraft -> taken(knowledge(minecraft).astraOf(HOST)));
            click(context, host);
            context.waitTicks(10);
            expect(server.computeOnServer(minecraft -> taken(knowledge(minecraft).astraOf(HOST))) == hostTook, "With no insight a click should feed nothing");
            hover(context, host);
            context.waitTicks(5);
            context.takeScreenshot("astra-no-insights-tooltip");

            // Worked dry, it needs insights again while it is still hot
            server.runCommand("execute as @a run voidheart research astra " + WAYFARING + " work 160");
            var dry = server.computeOnServer(minecraft -> knowledge(minecraft).astraOf(WAYFARING));
            expect(!dry.working() && dry.burn() != Astra.Burn.COLD, "The astra should have worked all it was fed and still be hot, it is " + dry);
            hover(context, wayfaring);
            context.waitTicks(10);
            context.takeScreenshot("astra-hot-no-insights-tooltip");
            server.runCommand("execute as @a run voidheart research insights 300");
            context.waitTicks(30);
            context.takeScreenshot("astra-hot-tooltip");

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
        }
    }

    /** Every insight an astra has taken, worked or not. */
    private static int taken(Astra astra)
    {
        double worked = astra.poured();
        for (int made = 0; made < astra.made(); made++)
            worked += Astra.costOf(made);
        return (int) Math.round(astra.fed() + worked);
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }

    private static ResearchScreen screen(Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }

    /** Opens a repository standing in front of the player, setting it up the first time. */
    private static void openRepository(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (player.level().getBlockState(REPOSITORY).isAir())
            {
                player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
                useOn(player, REPOSITORY);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            useOn(player, REPOSITORY);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(20);
    }
}
