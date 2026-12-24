package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.ImpureReincarnation;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.RosterPlace;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The watch: without its research a second Medium guardian takes the first one's place; Standing Watch keeps two more and Full Watch two more again, the
 * guardian made before it moving over for a companion, and a sixth Medium making is refused. The organ's Kept list scrolls to them all and releases one
 * alone. They all fight at once, take no death of their maker's, and in a dungeon their jars stay shut where a companion's opens.
 */
public class AbominationWatchClientTest implements FabricClientGameTest
{
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);
    private static final int      ROW     = 26;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("time set noon");
        server.runCommand("gamerule advance_time false");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode creative @a");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        tp(server, 0.5, FLAT_FEET, 0.5);
        server.runCommand("execute as @a at @a run tp @s 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            for (var research : List.of("maker_of_life", "second_rank", "third_rank", "quickened_blood", "impure_reincarnation"))
                knowledge(minecraft).grant(id(research));
        });
        server.runCommand("execute as @a at @a run voidheart abomination organ 3");
        context.waitTicks(5);

        filling(context, server);
        refusing(context, server);
        fighting(context, server);
        listing(context, server);
        barring(context, server);
    }

    private static void filling(ClientGameTestContext context, TestServerContext server)
    {
        guardian(context, server);
        guardian(context, server);
        expectPlaces(server, Set.of(RosterPlace.MEDIUM), 1, "Without the research a second guardian should take the first one's place");

        server.runOnServer(minecraft -> knowledge(minecraft).grant(id("standing_watch")));
        // Its design is known to the roster once it has been seen
        waitFor(context, server, 200, "Expected the roster to see the guardian", minecraft ->
        {
            var roster = roster(minecraft);
            return roster.keptBy(player(minecraft).getUUID(), RosterPlace.MEDIUM).flatMap(roster::lastSeen).isPresent();
        });
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh claws");
        context.waitTicks(2);
        expectPlaces(server, Set.of(RosterPlace.MEDIUM, RosterPlace.WATCH_1), 2, "The older guardian should move to the watch for a companion");
        guardian(context, server);
        expectPlaces(server, Set.of(RosterPlace.MEDIUM, RosterPlace.WATCH_1, RosterPlace.WATCH_2), 3, "Standing Watch should keep two guardians");

        server.runOnServer(minecraft -> knowledge(minecraft).grant(id("full_watch")));
        guardian(context, server);
        guardian(context, server);
        expectPlaces(server, Set.of(RosterPlace.MEDIUM, RosterPlace.WATCH_1, RosterPlace.WATCH_2, RosterPlace.WATCH_3, RosterPlace.WATCH_4), 5,
                "Full Watch should keep four guardians beside the companion");
    }

    /** With every place held the organ refuses another Medium guardian, and with one of the watch's free it doesn't. */
    private static void refusing(ClientGameTestContext context, TestServerContext server)
    {
        int taken = 1 << MakingRules.Refusal.PLACE_TAKEN.ordinal();
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.MEDIUM, FrameForm.EARTH)));
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            organ.survey();
            for (int turns = 0; organ.laidDesign().calling() != Calling.GUARDIAN && turns < Calling.values().length; turns++)
                organ.press(player(minecraft), AmalgamationOrganTile.BUTTON_CALLING);
            expect(organ.laidDesign().calling() == Calling.GUARDIAN, "Expected the organ turned to a guardian");
            expect((organ.refusalsFor(player(minecraft)) & taken) != 0, "Expected a sixth Medium creature refused with every place held");

            var roster = roster(minecraft);
            var maker = player(minecraft).getUUID();
            var last = roster.keptBy(maker, RosterPlace.WATCH_4).orElseThrow();
            roster.free(maker, RosterPlace.WATCH_4);
            expect((organ.refusalsFor(player(minecraft)) & taken) == 0, "Expected a guardian allowed with a place of the watch free");
            organ.press(player(minecraft), AmalgamationOrganTile.BUTTON_CALLING);
            expect((organ.refusalsFor(player(minecraft)) & taken) != 0, "Expected any other calling refused while a companion holds the Medium place");
            roster.keep(maker, RosterPlace.WATCH_4, last);
        });
    }

    private static void fighting(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var maker = player(minecraft);
            var host = ImpureReincarnation.host(maker);
            expect(host != null && host.design().calling() == Calling.COMPANION, "Expected only the companion to take its maker's death, got " + host);

            int index = 0;
            for (var body : mediums(minecraft))
                if (body.design().calling() == Calling.GUARDIAN)
                    body.snapTo(3.5 + 3 * (index % 2), FLAT_FEET, 1.5 + 3 * (index++ / 2), 0, 0);
            // Inside the ring round the spot they were let out at
            for (int foe = 0; foe < 4; foe++)
            {
                Husk husk = spawn(minecraft, EntityTypes.HUSK, 4 + foe % 2, FLAT_FEET, 3 + foe / 2);
                husk.setNoAi(true);
                husk.setPersistenceRequired();
            }
        });
        aimFrom(context, server, 0.5, FLAT_FEET + 3, 8.5, 5, FLAT_FEET + 1, 3, 5);
        waitFor(context, server, 100, "Expected every guardian of the watch to fight at once", minecraft ->
                mediums(minecraft).stream().filter(body -> body.design().calling() == Calling.GUARDIAN && body.getTarget() != null).count() == 4);
        context.takeScreenshot("abomination-watch-fighting");
        waitFor(context, server, 600, "Expected the watch to kill its foes", minecraft ->
                minecraft.overworld().getEntities(EntityTypes.HUSK, Husk::isAlive).isEmpty());
    }

    private static void listing(ClientGameTestContext context, TestServerContext server)
    {
        // Out of the way of the click on the console
        server.runOnServer(minecraft ->
        {
            int index = 0;
            for (var body : mediums(minecraft))
                body.snapTo(12.5 + 3 * index++, FLAT_FEET, 8.5, 0, 0);
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        aimFrom(context, server, 0.5, FLAT_FEET, -1.5, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 3);
        rightClick(context);
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
        press(context, 223, 11);
        waitForClient(context, 20, "Expected the Kept list to hold all five creatures", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().rosterShown() && screen.getMenu().getKept().size() == 5);
        point(context, 60, 20 + ROW + 13);
        context.takeScreenshot("abomination-watch-kept-top");
        scroll(context, 4);
        context.takeScreenshot("abomination-watch-kept-bottom");
        point(context, 2 - 40, 2);
        context.takeScreenshot("abomination-watch-kept-plain");

        // The middle of the three last rows is the watch's third
        var third = server.computeOnServer(minecraft -> roster(minecraft).keptBy(player(minecraft).getUUID(), RosterPlace.WATCH_3).orElseThrow());
        press(context, 211, 20 + ROW + 8);
        press(context, 211, 20 + ROW + 8);
        waitFor(context, server, 40, "Expected the release to end the third guardian alone", minecraft ->
                minecraft.overworld().getEntity(third) == null && mediums(minecraft).size() == 4);
        expectPlaces(server, Set.of(RosterPlace.MEDIUM, RosterPlace.WATCH_1, RosterPlace.WATCH_2, RosterPlace.WATCH_4), 4, "Only its own place should free");
        point(context, 2 - 40, 2);
        context.takeScreenshot("abomination-watch-kept-released");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private static void barring(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var roster = roster(minecraft);
            for (var place : List.of(RosterPlace.WATCH_1, RosterPlace.MEDIUM))
            {
                var body = (Abomination) minecraft.overworld().getEntity(roster.keptBy(player.getUUID(), place).orElseThrow());
                player.getInventory().setItem(place == RosterPlace.MEDIUM ? 1 : 0, GlassJarItem.holding(body));
                body.enterJar();
            }
            player.getInventory().setSelectedSlot(0);
        });
        server.runCommand("execute as @a run voidheart dungeon open medium_cathedral 5");
        waitFor(context, server, 1200, "Expected the player in the dungeon", minecraft ->
                TravelAnchors.inDepths(player(minecraft).level().dimension()) && floor(minecraft) != null);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setSelectedSlot(0);
            useOn(player, floor(minecraft));
            expect(GlassJarItem.jarred(player.getMainHandItem()) != null, "Expected the guardian of the watch to stay in its jar in a dungeon");
        });
        context.waitTicks(3);
        var told = overlay(context);
        expect(told.contains("stands in the watch"), "Expected to be told why the jar stays shut, was told: " + told);
        context.takeScreenshot("abomination-watch-barred");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setSelectedSlot(1);
            useOn(player, floor(minecraft));
            expect(GlassJarItem.jarred(player.getMainHandItem()) == null, "Expected the companion let out in a dungeon as before");
        });

        // Holding the Medium place instead, it comes out, and isn't moved to the watch for another while down here
        var guardian = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var roster = roster(minecraft);
            player.getInventory().setSelectedSlot(0);
            var id = GlassJarItem.jarred(player.getMainHandItem()).body();
            roster.free(player.getUUID(), RosterPlace.WATCH_1);
            roster.keep(player.getUUID(), RosterPlace.MEDIUM, id);
            useOn(player, floor(minecraft));
            expect(GlassJarItem.jarred(player.getMainHandItem()) == null, "Expected a guardian in the Medium place let out in a dungeon");
            return id;
        });
        waitFor(context, server, 40, "Expected the roster to see the guardian in the dungeon", minecraft ->
                roster(minecraft).lastSeen(guardian).filter(seen -> !seen.jarred() && TravelAnchors.inDepths(seen.dimension())).isPresent());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var roster = roster(minecraft);
            var open = AbominationRoster.openTo(minecraft, player.getUUID());
            expect(roster.placeFor(player.getUUID(), FrameSize.MEDIUM, Calling.COMPANION, open).isEmpty(), "Expected the guardian in the dungeon to keep its place");
            var body = (Abomination) player.level().getEntity(guardian);
            player.getInventory().setItem(0, GlassJarItem.holding(body));
            body.enterJar();
            roster.free(player.getUUID(), RosterPlace.MEDIUM);
            roster.keep(player.getUUID(), RosterPlace.WATCH_1, guardian);
        });

        // Home again, the same jar opens
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " 0.5");
        waitFor(context, server, 600, "Expected the player home", minecraft -> player(minecraft).level() == minecraft.overworld());
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setSelectedSlot(0);
            useOn(player, new BlockPos(4, FLAT_GROUND, 4));
            expect(GlassJarItem.jarred(player.getMainHandItem()) == null, "Expected the guardian let out at home");
            expect(roster(minecraft).placesOf(player.getUUID()).containsKey(RosterPlace.WATCH_1), "Expected it to keep its place in the watch");
        });
    }

    /** The ground under the player, who may arrive flying; null with none near. */
    private static @Nullable BlockPos floor(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        for (int down = 0; down < 8; down++)
        {
            var pos = player.blockPosition().below(down);
            if (!player.level().getBlockState(pos).getCollisionShape(player.level(), pos).isEmpty())
                return pos;
        }
        return null;
    }

    private static void guardian(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh claws guardian");
        context.waitTicks(2);
    }

    private static void expectPlaces(TestServerContext server, Set<RosterPlace> places, int bodies, String message)
    {
        server.runOnServer(minecraft ->
        {
            var held = roster(minecraft).placesOf(player(minecraft).getUUID()).keySet();
            expect(held.equals(places), message + ", holds " + held);
            expect(mediums(minecraft).size() == bodies, message + ", found " + mediums(minecraft).size() + " in the world");
        });
    }

    private static AbominationRoster roster(MinecraftServer minecraft)
    {
        return AbominationRoster.get(minecraft);
    }

    private static List<Abomination> mediums(MinecraftServer minecraft)
    {
        return List.copyOf(minecraft.overworld().getEntities(Abomination.typeOf(FrameSize.MEDIUM), Abomination::isAlive));
    }

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }

    private static void press(ClientGameTestContext context, int x, int y)
    {
        var at = panelPoint(context, x, y);
        click(context, at[0], at[1], 4);
    }

    private static void point(ClientGameTestContext context, int x, int y)
    {
        hover(context, panelPoint(context, x, y));
        context.waitTicks(3);
    }

    /** Turns the wheel down over the Kept list this many notches. */
    private static void scroll(ClientGameTestContext context, int notches)
    {
        for (int notch = 0; notch < notches; notch++)
        {
            context.getInput().scroll(-1);
            context.waitTicks(2);
        }
    }

    /** A point on the organ's panel, in GUI units, from its place on the 248 by 232 panel centred on the screen. */
    private static int[] panelPoint(ClientGameTestContext context, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 248) / 2 + x,
                (minecraft.getWindow().getGuiScaledHeight() - 232) / 2 + y });
    }
}
