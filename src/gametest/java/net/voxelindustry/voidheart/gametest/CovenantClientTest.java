package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The covenant plate of the repository, worked by real clicks and typing. The player owns a covenant with a mate who is away, and someone else has invited
 * them: they name the covenant, let the mate invite, eject them, dissolve it with a confirming second press, then accept the other invitation and see the
 * plate as a member does. The others are not online, so the server's own rules are what stand behind each press.
 */
public class CovenantClientTest implements FabricClientGameTest
{
    private static final int      GROUND     = -60;
    private static final BlockPos REPOSITORY = new BlockPos(3, GROUND, 0);
    private static final UUID     MATE       = UUID.fromString("a1a1a1a1-0000-4000-8000-0000000000a1");
    private static final UUID     INVITER    = UUID.fromString("b2b2b2b2-0000-4000-8000-0000000000b2");
    private static final net.minecraft.resources.Identifier ALTAR_RITE = net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "altar_rite");
    /** Enough mates that the plate has to scroll. */
    private static final int      CROWD      = 16;
    private static final UUID     THIRD      = UUID.fromString("c3c3c3c3-0000-4000-8000-0000000000c3");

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
                        "The player should found a covenant with their mate");
                // The inviter owns a covenant of their own, which the player will join
                expect(covenants.change(book -> book.invite(INVITER, THIRD)).done() && covenants.change(book -> book.accept(THIRD, INVITER)).done(),
                        "The inviter should found a covenant of their own");
                covenants.change(book -> book.rename(INVITER, "Lantern Court"));
                expect(covenants.change(book -> book.invite(INVITER, self)).done(), "The inviter should invite the player");
                // The mate already finished the Altar Rite, which the player has yet to study
                net.voxelindustry.voidheart.common.content.research.KnowledgeState.get(minecraft).of(MATE).grant(ALTAR_RITE);
            });

            openRepository(context, server);
            context.waitFor(client -> ResearchScreen.covenant.members().size() == 2 && ResearchScreen.covenant.received().size() == 1, 100);

            // What the mate knows costs the player a fifth less to study, and the research says so
            var cost = server.computeOnServer(minecraft -> net.voxelindustry.voidheart.common.content.research.Knowledge.of(minecraft, player(minecraft).getUUID())
                    .knowledgeCostOf(ALTAR_RITE, net.voxelindustry.voidheart.common.content.research.Knowledge.tree(minecraft.registryAccess()).get(ALTAR_RITE)));
            expect(Math.abs(cost - 12) < 1e-6, "The Altar Rite should take 12 knowledge with a mate who knows it, takes " + cost);
            context.waitFor(client -> ResearchScreen.snapshot.mateKnows(ALTAR_RITE), 60);
            click(context, context.computeOnClient(client -> screen(client).nodePosition(ALTAR_RITE)));
            context.waitTicks(5);
            context.takeScreenshot("covenant-mate-knows");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);

            click(context, context.computeOnClient(client -> screen(client).covenantGlyphPosition()));
            context.waitTicks(5);
            expectClient(context, "A click on the heart glyph should open the covenant", client -> screen(client).covenantOpen());
            context.takeScreenshot("covenant-plate-owner");

            // Named by typing over the title
            pressWord(context, "rename");
            context.getInput().typeChars("Hollow Choir");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            waitFor(context, server, 40, "Typing a name and pressing Enter should name the covenant",
                    minecraft -> covenantOf(minecraft).flatMap(CovenantBook.Covenant::name).equals(Optional.of("Hollow Choir")));
            context.waitFor(client -> ResearchScreen.covenant.name().isPresent(), 40);
            context.takeScreenshot("covenant-plate-named");

            pressWord(context, "allow_invites");
            waitFor(context, server, 40, "The owner should let the mate invite", minecraft -> covenantOf(minecraft).orElseThrow().inviters().contains(MATE));
            context.waitFor(client -> ResearchScreen.covenantResult != null && ResearchScreen.covenantResult.key().equals("allowed"), 40);
            expectClient(context, "The screen should say what came of the press", client -> whisperShown(client, "Invites are open"));

            // Ejecting asks for a second press, as dissolving does
            pressWord(context, "eject");
            expect(server.computeOnServer(minecraft -> covenantOf(minecraft).orElseThrow().members().contains(MATE)), "A single press should only ask to confirm the ejection");
            context.takeScreenshot("covenant-plate-eject-confirm");
            pressWord(context, "eject");
            waitFor(context, server, 40, "The second press should eject the mate", minecraft -> !covenantOf(minecraft).orElseThrow().members().contains(MATE));
            context.waitFor(client -> !ResearchScreen.snapshot.mateKnows(ALTAR_RITE), 60);

            // A refusal is told on the screen too: someone who logged out can't be invited
            server.runOnServer(minecraft -> net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player(minecraft),
                    new net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.Result(false, "offline", java.util.List.of("Ben"))));
            context.waitFor(client -> ResearchScreen.covenantResult != null && ResearchScreen.covenantResult.key().equals("offline"), 40);
            context.waitTicks(2);
            context.takeScreenshot("covenant-plate-refused");


            pressWord(context, "dissolve");
            context.waitTicks(5);
            expect(server.computeOnServer(minecraft -> covenantOf(minecraft).isPresent()), "A single press should only ask to confirm the dissolving");
            context.takeScreenshot("covenant-plate-confirm");
            pressWord(context, "dissolve");
            waitFor(context, server, 40, "A second press should dissolve the covenant", minecraft -> covenantOf(minecraft).isEmpty());

            // Alone again, the plate says what a covenant is for; the keyboard lights the first word, accept, and Enter presses it
            context.waitFor(client -> !ResearchScreen.covenant.inCovenant(), 40);
            context.waitTicks(3);
            context.takeScreenshot("covenant-plate-alone");
            context.getInput().pressKey(InputConstants.KEY_DOWN);
            context.waitTicks(2);
            context.takeScreenshot("covenant-plate-keyboard");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(5);
            waitFor(context, server, 40, "Accepting should join the inviter's covenant",
                    minecraft -> covenantOf(minecraft).map(covenant -> covenant.owner().equals(INVITER)).orElse(false));
            context.waitFor(client -> ResearchScreen.covenant.inCovenant() && !ResearchScreen.covenant.owner(), 40);
            context.waitTicks(3);
            expectClient(context, "A member who may not invite should be offered no one to invite", client -> screen(client).covenantActionPosition("invite") == null);
            expectClient(context, "A member should be offered to leave", client -> screen(client).covenantActionPosition("leave") != null);
            context.takeScreenshot("covenant-plate-member");

            // A covenant too long for the plate: Down walks every word, the list scrolling under it, and never stays on one word twice
            server.runOnServer(minecraft ->
            {
                var self = player(minecraft).getUUID();
                var covenants = Covenants.get(minecraft);
                covenants.change(book -> book.leave(self));
                for (int index = 0; index < CROWD; index++)
                {
                    var member = new UUID(0xC0C0C0C0L, index + 1);
                    covenants.change(book -> book.invite(self, member));
                    covenants.change(book -> book.accept(member, self));
                }
                net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.sendToEveryoneAtARepository(minecraft);
            });
            context.waitFor(client -> ResearchScreen.covenant.owner() && ResearchScreen.covenant.members().size() == CROWD + 1, 60);
            context.waitTicks(3);
            var visited = new java.util.ArrayList<String>();
            for (int press = 0; press < CROWD * 3 + 8; press++)
            {
                context.getInput().pressKey(InputConstants.KEY_DOWN);
                context.waitTicks(2);
                visited.add(context.computeOnClient(client -> String.valueOf(screen(client).covenantFocusedId())));
            }
            for (int index = 1; index < visited.size(); index++)
                expect(!visited.get(index).equals(visited.get(index - 1)), "Down should always light another word, it stayed on " + visited.get(index) + " at press " + index);
            expect(new java.util.HashSet<>(visited).size() >= CROWD * 3, "Down should reach the words scrolled into view, it lit " + new java.util.HashSet<>(visited).size());
            // Past the last word it comes round to the first, and goes on in the same order as the first time
            int wrapped = visited.subList(1, visited.size()).indexOf(visited.get(0)) + 1;
            expect(wrapped > 0 && wrapped + 1 < visited.size(), "Down should come round to the first word, it lit " + visited);
            expect(visited.get(wrapped + 1).equals(visited.get(1)), "After coming round, Down should light the second word again, it lit " + visited.get(wrapped + 1));
            context.takeScreenshot("covenant-plate-scrolled");

            // Up walks the same words back in reverse, never jumping to the pinned title's word from a member scrolled into view
            var cycle = visited.subList(0, wrapped);
            var back = new java.util.ArrayList<String>();
            for (int press = 0; press < cycle.size(); press++)
            {
                context.getInput().pressKey(InputConstants.KEY_UP);
                context.waitTicks(2);
                back.add(context.computeOnClient(client -> String.valueOf(screen(client).covenantFocusedId())));
            }
            int at = cycle.indexOf(visited.getLast());
            for (int press = 0; press < back.size(); press++)
            {
                var expected = cycle.get(Math.floorMod(at - 1 - press, cycle.size()));
                expect(back.get(press).equals(expected), "Up should retrace Down's words, press " + press + " lit " + back.get(press) + " not " + expected);
            }

            // A click on the bare map puts the plate away, as it does the other tablets
            click(context, context.computeOnClient(client -> screen(client).bareMapPosition()));
            context.waitTicks(3);
            expectClient(context, "A click outside the covenant plate should close it", client -> !screen(client).covenantOpen());

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        }
    }

    private static void openRepository(ClientGameTestContext context, TestServerContext server)
    {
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
        context.waitTicks(20);
    }

    /** Clicks a word on the plate, once it shows. */
    private static void pressWord(ClientGameTestContext context, String key)
    {
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen screen && screen.covenantActionPosition(key) != null, 40);
        click(context, context.computeOnClient(client -> screen(client).covenantActionPosition(key)));
        context.waitTicks(5);
    }

    /** Whether the research screen's whisper line, its one sentence at the bottom, is telling the given text. */
    private static boolean whisperShown(net.minecraft.client.Minecraft client, String text)
    {
        return ResearchScreen.covenantResult != null
               && net.minecraft.network.chat.Component.translatable("voidheart.covenant.result." + ResearchScreen.covenantResult.key(),
                ResearchScreen.covenantResult.args().toArray()).getString().contains(text);
    }

    private static Optional<CovenantBook.Covenant> covenantOf(MinecraftServer minecraft)
    {
        return Covenants.of(minecraft, player(minecraft).getUUID());
    }

    private static ResearchScreen screen(net.minecraft.client.Minecraft client)
    {
        return (ResearchScreen) client.gui.screen();
    }
}
