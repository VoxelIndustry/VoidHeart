package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors;
import net.voxelindustry.voidheart.client.screen.GateScreen;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.WarPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateLook;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateMenu;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateSight;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.mixin.client.ChatComponentAccessor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A mate's war fought through two portals: a player's own, which waits, is opened onto it from its screen, and from then on both pass essence into one store,
 * land squads on one landing, open onto one hold and show the war on the player's table, where they pour its rites. Whoever's squads fought its champion has
 * a share kept, the world is left and come back to, hauled in once for both, and one portal at a time is closed by a broken ring or by leaving the covenant.
 */
public class ConquestCovenantClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final UUID     MATE   = UUID.nameUUIDFromBytes("Mate".getBytes());
    private static final BlockPos THEIRS = new BlockPos(3, Y + 2, 6), OURS = new BlockPos(13, Y + 2, 6), THIRD = new BlockPos(23, Y + 2, 6);
    private static final BlockPos TABLE  = new BlockPos(5, Y, -8), ANCHOR = TABLE.offset(-1, 0, -1);
    private static final int      WIDE   = 1280, HIGH = 720, PANEL_W = 290, PANEL_H = 236, PLATE_X = 232, PLATE_Y = 161;
    private static final int      SENT   = 60, WAIT = 1200, LEAVE = 320, SQUADS = 4;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, false);

                raised(context, server);
                joined(context, server);
                feedsAndLands(context, server);
                sharesOneHold(context, server);
                onTheTable(context, server);
                championFalls(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                resize(context, WIDE, HIGH, 2);
                comesBack(context, server);
                hauledOnce(context, server);
                oneWayBroken(context, server);
                covenantLeft(context, server);
                secondOfOurs(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    // Joined ----------------------------------------------------------------------------------------------------------

    /** A mate's portal onto their war, and the player's beside it, which has known a war before and keeps what it brought. */
    private static void raised(ClientGameTestContext context, TestServerContext server)
    {
        portal(context, server, 0.5, "mate");
        portal(context, server, 10.5, "build");
        context.waitTicks(20);
        portal(context, server, 10.5, "give arid wilds");
        server.runOnServer(minecraft ->
        {
            expect(Covenants.allied(minecraft, player(minecraft).getUUID(), MATE), "The two should be of one covenant");
            expect(core(minecraft, THEIRS).fought() && Wars.allOf(MATE).size() == 1, "The mate's war should be on");
            core(minecraft, OURS).setItem(0, new ItemStack(Items.EMERALD, 3));
            Wars.lose(minecraft, core(minecraft, OURS).waged());
        });
        waitFor(context, server, SENT, "The player's own should be lost, its hold kept", minecraft -> !core(minecraft, OURS).look().open() && core(minecraft, OURS).getItem(0).is(Items.EMERALD));
        server.runOnServer(minecraft -> Wars.stop(player(minecraft).getUUID()));
    }

    private static void joined(ClientGameTestContext context, TestServerContext server)
    {
        open(context, server, OURS, sight -> sight.joins().size() == 1);
        expectClient(context, "It should name whose war it could open onto", minecraft -> sight(minecraft).joins().getFirst().whose().equals("Mate") && sight(minecraft).world().isEmpty());
        screenShot(context, "waits");
        press(context);
        waitFor(context, server, SENT, "Its plate should open it onto the mate's war", minecraft -> MATE.equals(core(minecraft, OURS).wager()) && core(minecraft, OURS).look().open());
        waitForClient(context, SENT, "And its screen tell of both", minecraft -> sight(minecraft).portals() == 2 && sight(minecraft).world().isPresent() && sight(minecraft).joins().isEmpty());
        context.waitTicks(10);
        shot(context, "joined-screen");
        close(context);
        waitForClient(context, SENT, "Everybody should be told who joined", minecraft -> heard(minecraft, "has opened another portal onto your war") == 1);
        server.runOnServer(minecraft ->
        {
            var waged = waged(minecraft);
            expect(waged.gates().size() == 2 && waged.owner().equals(MATE) && Wars.allOf(player(minecraft).getUUID()).isEmpty(), "It should be one war, still the mate's");
            expect(core(minecraft, OURS).hold() == core(minecraft, THEIRS).hold(), "With one hold");
            expect(core(minecraft, THEIRS).getItem(0).is(Items.EMERALD) && core(minecraft, THEIRS).getItem(0).getCount() == 3, "And what lay in the other's brought into it");
        });
    }

    // Shared ----------------------------------------------------------------------------------------------------------

    private static void feedsAndLands(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var ours = core(minecraft, OURS);
            var theirs = core(minecraft, THEIRS);
            var waged = waged(minecraft);
            expect(waged.pours() == 2 * GateBalance.pour(ours.shape().blocks()), "Two portals should pass twice what one does, not " + waged.pours());
            int room = ours.spaceFor(EssenceRegistry.VOID);
            expect(theirs.receive(EssenceRegistry.VOID, room / 2) == room / 2, "Either should take essence");
            expect(ours.spaceFor(EssenceRegistry.VOID) == room - room / 2, "Into one store, not leaving " + ours.spaceFor(EssenceRegistry.VOID) + " of " + room);
        });
        portal(context, server, 0.5, "fill");
        for (int squad = 0; squad < 2; squad++)
        {
            portal(context, server, 0.5, "cross 12 large flesh claws+horns biped Ash Choir");
            portal(context, server, 10.5, "cross 12 large metal claws+horns beast Long Tooth");
        }
        waitFor(context, server, SENT, "All of them should be on one landing", minecraft -> waged(minecraft).war().bodies() == SQUADS * 12 && waged(minecraft).names().containsAll(List.of("Ash Choir", "Long Tooth")));
        waitFor(context, server, SENT, "And be seen through either portal", minecraft -> core(minecraft, OURS).look().garrison().size() == GateLook.SEEN
                && core(minecraft, OURS).look().garrison().equals(core(minecraft, THEIRS).look().garrison()));
        waitForClient(context, WAIT, "Both should show that world", minecraft -> GateDoors.describe(OURS).contains("quads") && GateDoors.describe(THEIRS).contains("quads"));
        seenThroughBoth(context, OURS, THEIRS, GateLook.SEEN);
        context.waitTicks(LEAVE);
        hideGui(context, true);
        aimFrom(context, server, 5.5, Y + 2, -5.5, 5.5, Y + 2, 6, 60);
        shot(context, "both-open");
        aimFrom(context, server, 9.5, Y, -1, 10, Y + 1.8, 6, 20);
        shot(context, "ours-open");
        hideGui(context, false);
    }

    /** @param of how many of them went through last as beasts */
    private static void seenThroughBoth(ClientGameTestContext context, BlockPos one, BlockPos other, int of)
    {
        for (var core : List.of(one, other))
            waitForClient(context, SENT, "Whoever last went through either should stand beyond the one at " + core, minecraft ->
            {
                var standing = GateDoors.standing(core);
                return standing.size() == GateLook.SEEN && standing.stream().filter(crosser -> crosser.design().shape() == BodyShape.BEAST).count() == of;
            });
    }

    private static void sharesOneHold(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (int minute = 0; minute < 40 && waged(minecraft).fought() && held(minecraft, THEIRS) < 6; minute++)
            {
                waged(minecraft).store().take(true, Integer.MAX_VALUE);
                waged(minecraft).store().take(false, Integer.MAX_VALUE);
                Wars.run(minecraft, waged(minecraft), 60);
            }
            expect(waged(minecraft).fought(), "The war should still be fought");
        });
        waitFor(context, server, SENT, "Land steeped should pay into it", minecraft -> held(minecraft, THEIRS) > 1);
        server.runOnServer(minecraft -> IntStream.range(0, GateBalance.HOLD).forEach(slot ->
                expect(core(minecraft, OURS).getItem(slot) == core(minecraft, THEIRS).getItem(slot), "What lies in slot " + slot + " should be one thing seen from two portals")));
        open(context, server, OURS, sight -> sight.portals() == 2);
        int before = server.computeOnServer(minecraft -> held(minecraft, THEIRS));
        context.runOnClient(minecraft -> minecraft.gameMode.handleContainerInput(minecraft.player.containerMenu.containerId, 0, 0, ContainerInput.QUICK_MOVE, minecraft.player));
        waitFor(context, server, SENT, "Taken by hand at one, it should be gone from the other", minecraft -> held(minecraft, THEIRS) == before - 1);
        shot(context, "one-hold");
        close(context);
    }

    /** The mate's war, shown on the player's own table, whose own store pays for what they pour there. */
    private static void onTheTable(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 4 " + Y + " -9 6 " + Y + " -7 voidheart:oculus_table");
        server.runCommand("execute as @a run voidheart research grant voidheart:poured_rites");
        aimFrom(context, server, 5.5, Y, -4.9, 5.5, Y + 0.7, -7.2, 6);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            holding(minecraft, new ItemStack(ConquestContent.DOMINION_LENS));
            useOn(player, TABLE);
            holding(minecraft, ItemStack.EMPTY);
            expect(OculusTableStructure.getTile(minecraft.overworld(), TABLE).receive(EssenceRegistry.FIERY, Aid.FIERY.price) == Aid.FIERY.price, "The table should keep essence for a rite");
        });
        waitForClient(context, WAIT, "The player's table should show their mate's war", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        context.waitTicks(40);
        int on = server.computeOnServer(minecraft ->
        {
            var war = waged(minecraft).war();
            return IntStream.range(0, war.plan().size()).filter(at -> at != war.plan().landing() && war.taking(at) == Aid.Taking.TAKES).findFirst().orElseThrow();
        });
        long war = server.computeOnServer(minecraft -> waged(minecraft).id());
        context.runOnClient(minecraft -> ClientPlayNetworking.send(new WarPayloads.Cast(ANCHOR, war, Aid.FIERY, on)));
        waitForClient(context, SENT, "A rite poured there should fall on it", minecraft -> WarTables.poured(ANCHOR, on) == Aid.FIERY);
        server.runOnServer(minecraft ->
        {
            expect(WarSight.of(waged(minecraft).war()).fields().get(on).rite().isPresent(), "And be the war's");
            expect(AdriftWorlds.of(minecraft, player(minecraft).getUUID()).aid().amount(Aid.FIERY) == 0, "Paid by the table it was poured at");
        });
        context.waitTicks(20);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, WAIT, "It can be leaned over as their own is", minecraft -> minecraft.gui.screen() instanceof WarLeanScreen screen && screen.lean().over() && screen.lean().sight() != null);
        context.waitTicks(30);
        shot(context, "on-our-table");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, SENT, "The view should go back", minecraft -> !WarLean.leaning());
    }

    private static void championFalls(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var waged = waged(minecraft);
            expect(Wars.champion(minecraft, waged, false, true), "Its champion should come out");
            for (int second = 0; second < 1200 && waged.war().championFoes().size() < 2 && waged.fought(); second++)
                Wars.run(minecraft, waged, 1);
            expect(waged.slayers().containsAll(List.of(MATE, player(minecraft).getUUID())), "Both players' squads should have met it, not only " + waged.slayers());
            expect(Wars.champion(minecraft, waged, true, true), "And bring it down");
        });
        waitFor(context, server, SENT, "Each should have a share kept", minecraft -> shares(minecraft, MATE) == 1 && shares(minecraft, player(minecraft).getUUID()) == 1);
        aimFrom(context, server, OURS.getX() + 0.9, Y, OURS.getZ() - 2.5, OURS.getX() + 0.5, OURS.getY() + 0.5, OURS.getZ(), 60);
        shot(context, "share-waits");
        int carried = carried(server);
        open(context, server, OURS, sight -> sight.portals() == 2);
        waitFor(context, server, SENT, "The player should be handed theirs, the mate's kept", minecraft -> shares(minecraft, MATE) == 1 && shares(minecraft, player(minecraft).getUUID()) == 0);
        expect(carried(server) == carried + 2, "A champion's two Firstlight should be in their hands, not " + carried(server));
        close(context);
    }

    // Left and ended --------------------------------------------------------------------------------------------------

    private static void comesBack(ClientGameTestContext context, TestServerContext server)
    {
        int second = server.computeOnServer(minecraft -> waged(minecraft).war().second());
        server.runOnServer(minecraft ->
        {
            expect(waged(minecraft).gates().size() == 2 && core(minecraft, OURS).waged() == waged(minecraft), "Both portals should come back onto one war");
            expect(core(minecraft, OURS).hold() == core(minecraft, THEIRS).hold() && held(minecraft, OURS) > 0, "And one hold");
            expect(shares(minecraft, MATE) == 1, "With the mate's share in it");
        });
        waitFor(context, server, WAIT, "The war should go on with only the player there", minecraft -> waged(minecraft).war().second() > second + 2);
    }

    private static void hauledOnce(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            core(minecraft, OURS).clearContent();
            Wars.overrun(minecraft, waged(minecraft), 1);
            Wars.run(minecraft, waged(minecraft), 1);
            expect(waged(minecraft).war().outcome() == War.Outcome.WON, "Steeped, the world should be won");
            expect(core(minecraft, OURS).receive(EssenceRegistry.CONTRAVOID, Integer.MAX_VALUE) > 0 && core(minecraft, THEIRS).spaceFor(EssenceRegistry.CONTRAVOID) == 0,
                    "Either should be fed what its chains ask for, for both");
        });
        open(context, server, OURS, sight -> sight.haul().isPresent());
        context.waitTicks(20);
        press(context);
        press(context);
        waitFor(context, server, SENT, "A mate may call it in", minecraft -> waged(minecraft).haul().called());
        close(context);
        for (int tries = 0; !server.computeOnServer(minecraft -> waged(minecraft).haul().begun()); tries++)
        {
            expect(tries < 60, "Its chains should go out once the hold has room");
            server.runOnServer(minecraft -> core(minecraft, OURS).clearContent());
            context.waitTicks(4);
        }
        server.runOnServer(minecraft -> core(minecraft, OURS).clearContent());
        context.waitTicks(60);
        server.runOnServer(minecraft -> Wars.run(minecraft, waged(minecraft), HaulBalance.SECONDS));
        waitFor(context, server, SENT, "Both portals should be left open on nothing", minecraft -> core(minecraft, OURS).look().emptied() && core(minecraft, THEIRS).look().emptied());
        server.runOnServer(minecraft ->
        {
            int left = IntStream.range(0, GateBalance.HOLD).mapToObj(core(minecraft, THEIRS)::getItem).filter(stack -> stack.is(HaulContent.FIRSTLIGHT)).mapToInt(ItemStack::getCount).sum();
            expect(left == HaulBalance.gives(WorldSize.SMALL), "One world's Firstlight should lie in the one hold, not " + left);
            expect(discovered(minecraft, "hauled_world"), "The player should have made the discovery too");
            expect(AdriftWorlds.of(minecraft, MATE).conquests() == 1 && AdriftWorlds.of(minecraft, player(minecraft).getUUID()).conquests() == 0, "But the world was the mate's to count");
        });
        hideGui(context, true);
        aimFrom(context, server, 5.5, Y + 2, -5.5, 5.5, Y + 2, 6, 40);
        shot(context, "both-emptied");
        hideGui(context, false);
    }

    /** Another of the mate's wars, the player's portal broken with a squad of theirs partway through it. */
    private static void oneWayBroken(ClientGameTestContext context, TestServerContext server)
    {
        onto(context, server);
        command(context, server, 10.5, -8.5, 180, "muster raise 8 medium flesh claws+horns biped");
        command(context, server, 10.5, -9.5, 0, "muster road 12");
        waitFor(context, server, WAIT, "A squad should be going through", minecraft -> soldiers(minecraft) > 0 && soldiers(minecraft) < 7);
        int beyond = 8 - server.computeOnServer(ConquestCovenantClientTest::soldiers);
        server.runCommand("gamemode survival @a");
        var brick = OURS.above();
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            expect(!player(minecraft).gameMode.destroyBlock(brick), "The first blow should break nothing");
        });
        context.waitTicks(3);
        expect(overlay(context).startsWith("Break it and this way to the war is closed"), "But say what is lost, not " + overlay(context));
        server.runOnServer(minecraft -> expect(player(minecraft).gameMode.destroyBlock(brick), "The second should"));
        waitFor(context, server, SENT, "Only that portal should close", minecraft -> !core(minecraft, OURS).look().open() && !core(minecraft, OURS).look().fell());
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            var waged = core(minecraft, THEIRS).waged();
            expect(waged != null && waged.fought() && waged.gates().size() == 1, "The war should go on through the other");
            expect(waged.war().bodies() >= beyond && waged.war().bodies() < 8, "Whoever was through should be on the landing, not " + waged.war().bodies() + " of at least " + beyond);
            expect(core(minecraft, OURS).hold() == null && core(minecraft, THEIRS).hold() != null, "And the hold stay with the portal left");
            holding(minecraft, ItemStack.EMPTY);
            minecraft.overworld().setBlockAndUpdate(brick, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
        });
        waitForClient(context, SENT, "Everybody should be told", minecraft -> heard(minecraft, "One of the portals onto your war has closed") == 1);
        server.runCommand("execute as @a at @s run voidheart conquest muster disband");
        waitFor(context, server, SENT, "Mended, it should wait again", minecraft -> core(minecraft, OURS).trouble() == GateShape.Trouble.NONE);
    }

    /** Opens the mate's portal onto another world of theirs, and the player's onto the same by its plate. */
    private static void onto(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            if (core(minecraft, THEIRS).fought())
                return;
            Adrift.Drifting world = AdriftWorlds.change(minecraft, MATE, (adrift, now) ->
            {
                adrift.put(1, WorldSpec.of(7, WorldSize.SMALL, Land.VOLCANIC, People.HOLY));
                return adrift.worlds().get(1).orElseThrow();
            });
            core(minecraft, THEIRS).open(minecraft.overworld(), MATE, world);
        });
        open(context, server, OURS, sight -> !sight.joins().isEmpty());
        press(context);
        waitFor(context, server, SENT, "It should be joined again", minecraft -> core(minecraft, OURS).fought() && core(minecraft, OURS).waged() == core(minecraft, THEIRS).waged());
        close(context);
    }

    private static void covenantLeft(ClientGameTestContext context, TestServerContext server)
    {
        onto(context, server);
        server.runOnServer(minecraft -> expect(Covenants.get(minecraft).change(book -> book.eject(player(minecraft).getUUID(), MATE)).done(), "The two should part"));
        waitFor(context, server, SENT, "The player's portal should close", minecraft -> !core(minecraft, OURS).look().open());
        waitForClient(context, SENT, "And they be told why", minecraft -> heard(minecraft, "You are no longer of their covenant") == 1);
        server.runOnServer(minecraft ->
        {
            expect(core(minecraft, THEIRS).fought() && core(minecraft, THEIRS).waged().gates().size() == 1, "The mate's war should be left as it was");
            expect(core(minecraft, OURS).hold() == null, "And its hold no longer be the player's");
        });
        open(context, server, OURS, sight -> true);
        context.waitTicks(20);
        expectClient(context, "Nor should it be offered any more", minecraft -> sight(minecraft).joins().isEmpty());
        close(context);
    }

    /** Alone, a player opens a second portal of their own onto their war just so. */
    private static void secondOfOurs(ClientGameTestContext context, TestServerContext server)
    {
        portal(context, server, 20.5, "build");
        context.waitTicks(20);
        portal(context, server, 20.5, "give verdant feudal");
        portal(context, server, 20.5, "cross 6 large flesh claws+horns biped Ash Choir");
        open(context, server, OURS, sight -> sight.joins().size() == 1);
        expectClient(context, "A war of their own needs no name", minecraft -> sight(minecraft).joins().getFirst().whose().isEmpty());
        screenShot(context, "waits-for-ours");
        press(context);
        waitFor(context, server, SENT, "Both portals should be onto it", minecraft -> core(minecraft, THIRD).waged() != null && core(minecraft, THIRD).waged().gates().size() == 2
                && core(minecraft, OURS).waged() == core(minecraft, THIRD).waged());
        close(context);
        seenThroughBoth(context, OURS, THIRD, 0);
        portal(context, server, 20.5, "cross 3 large metal claws+horns beast Long Tooth");
        hideGui(context, true);
        aimFrom(context, server, 10.5, Y, -3, 10.5, Y + 1.8, 6, 5);
        for (int moment = 0; moment < 4; moment++)
        {
            shot(context, "come-beside-" + moment);
            context.waitTicks(20);
        }
        hideGui(context, false);
        seenThroughBoth(context, OURS, THIRD, 3);
        server.runOnServer(minecraft -> Wars.lose(minecraft, core(minecraft, OURS).waged()));
        waitFor(context, server, SENT, "Lost, it should fall through both", minecraft -> core(minecraft, OURS).look().fell() && core(minecraft, THIRD).look().fell());
    }

    // Working it ------------------------------------------------------------------------------------------------------

    private static void command(ClientGameTestContext context, TestServerContext server, double x, double z, int yaw, String what)
    {
        server.runCommand("tp @a " + x + " " + Y + " " + z + " " + yaw + " 0");
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest " + what);
        context.waitTicks(3);
    }

    /** Six blocks before a portal, looking at it. */
    private static void portal(ClientGameTestContext context, TestServerContext server, double x, String what)
    {
        command(context, server, x, 0.5, 0, "portal " + what);
    }

    private static void open(ClientGameTestContext context, TestServerContext server, BlockPos core, Predicate<GateSight> told)
    {
        server.runOnServer(minecraft -> holding(minecraft, ItemStack.EMPTY));
        aimFrom(context, server, core.getX() + 0.9, Y, core.getZ() - 2.5, core.getX() + 0.5, core.getY() + 0.5, core.getZ(), 6);
        rightClick(context);
        waitForClient(context, SENT, "The portal's screen should open and tell of it", minecraft -> minecraft.gui.screen() instanceof GateScreen && sight(minecraft) != GateSight.NONE
                && told.test(sight(minecraft)));
        context.waitTicks(4);
    }

    private static GateSight sight(Minecraft minecraft)
    {
        return minecraft.player.containerMenu instanceof GateMenu menu ? menu.sight() : GateSight.NONE;
    }

    private static void close(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(4);
    }

    /** The first plate of a portal's screen. */
    private static int[] plate(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> new int[] { (minecraft.getWindow().getGuiScaledWidth() - PANEL_W) / 2 + PLATE_X,
                (minecraft.getWindow().getGuiScaledHeight() - PANEL_H) / 2 + PLATE_Y });
    }

    private static void press(ClientGameTestContext context)
    {
        click(context, plate(context));
        context.waitTicks(2);
    }

    private static void screenShot(ClientGameTestContext context, String name)
    {
        hover(context, plate(context));
        context.waitTicks(4);
        shot(context, name);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("covenant-" + name).withSize(WIDE, HIGH));
    }

    private static long heard(Minecraft minecraft, String line)
    {
        return ((ChatComponentAccessor) minecraft.gui.hud.getChat()).voidheart$allMessages().stream().filter(message -> message.content().getString().contains(line)).count();
    }

    private static void holding(MinecraftServer minecraft, ItemStack held)
    {
        player(minecraft).getInventory().setSelectedSlot(0);
        player(minecraft).getInventory().setItem(0, held);
    }

    private static int carried(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(HaulContent.FIRSTLIGHT))
                .mapToInt(ItemStack::getCount).sum());
    }

    private static ConquestCoreTile core(MinecraftServer minecraft, BlockPos core)
    {
        return (ConquestCoreTile) minecraft.overworld().getBlockEntity(core);
    }

    private static Waged waged(MinecraftServer minecraft)
    {
        return core(minecraft, THEIRS).waged();
    }

    private static int shares(MinecraftServer minecraft, UUID player)
    {
        return core(minecraft, THEIRS).hold().sharesOf(player);
    }

    private static int held(MinecraftServer minecraft, BlockPos core)
    {
        return (int) IntStream.range(0, GateBalance.HOLD).filter(slot -> !core(minecraft, core).getItem(slot).isEmpty()).count();
    }

    private static int soldiers(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(FactoryContent.SOLDIER, Entity::isAlive).size();
    }
}
