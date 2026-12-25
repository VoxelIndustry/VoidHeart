package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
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
 * The second Large place: without Twin Giants a second Large creature takes the first one's place, and with it both are kept whatever their calling, a third
 * refused. The organ lists both, their maker's death takes only one, and both come out of their jars in a dungeon.
 */
public class AbominationTwinGiantsClientTest implements FabricClientGameTest
{
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);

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

        giants(context, server);
        listing(context, server);
        descending(context, server);
    }

    private static void giants(ClientGameTestContext context, TestServerContext server)
    {
        giant(context, server, "");
        giant(context, server, "");
        expectPlaces(server, Set.of(RosterPlace.LARGE), 1, "Without the research a second Large creature should take the first one's place");

        server.runOnServer(minecraft -> knowledge(minecraft).grant(id("twin_giants")));
        giant(context, server, " guardian");
        expectPlaces(server, Set.of(RosterPlace.LARGE, RosterPlace.LARGE_2), 2, "Twin Giants should keep two Large creatures");

        int taken = 1 << MakingRules.Refusal.PLACE_TAKEN.ordinal();
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.LARGE, FrameForm.EARTH)));
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            organ.survey();
            expect((organ.refusalsFor(player(minecraft)) & taken) != 0, "Expected a third Large creature refused");

            var roster = roster(minecraft);
            var maker = player(minecraft).getUUID();
            var second = roster.keptBy(maker, RosterPlace.LARGE_2).orElseThrow();
            roster.free(maker, RosterPlace.LARGE_2);
            expect((organ.refusalsFor(player(minecraft)) & taken) == 0, "Expected a Large creature allowed with the second place free");
            roster.keep(maker, RosterPlace.LARGE_2, second);
        });
    }

    private static void listing(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            int index = 0;
            for (var body : larges(minecraft))
                body.snapTo(4.5 + 5 * index++, FLAT_FEET, -5.5, 0, 0);
        });
        aimFrom(context, server, 6, FLAT_FEET, 3.5, 7, FLAT_FEET + 1, -5.5, 5);
        context.takeScreenshot("abomination-twin-giants");
        // The roster hears of a body every few seconds
        waitFor(context, server, 200, "Expected the roster to have seen both", minecraft ->
                larges(minecraft).stream().allMatch(body -> roster(minecraft).lastSeen(body.getUUID()).isPresent()));
        aimFrom(context, server, 0.5, FLAT_FEET, -1.5, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 3);
        rightClick(context);
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
        press(context, 223, 11);
        waitForClient(context, 20, "Expected the Kept list to hold both", minecraft ->
                minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().rosterShown() && screen.getMenu().getKept().size() == 2);
        hover(context, panelPoint(context, 124, 60));
        for (int notch = 0; notch < 2; notch++)
        {
            context.getInput().scroll(-1);
            context.waitTicks(2);
        }
        hover(context, panelPoint(context, -38, 2));
        context.waitTicks(3);
        context.takeScreenshot("abomination-twin-giants-kept");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private static void descending(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            int slot = 0;
            for (var body : larges(minecraft))
            {
                player.getInventory().setItem(slot++, GlassJarItem.holding(body));
                body.enterJar();
            }
        });
        server.runCommand("execute as @a run voidheart dungeon open medium_cathedral 5");
        waitFor(context, server, 1200, "Expected the player in the dungeon", minecraft ->
                TravelAnchors.inDepths(player(minecraft).level().dimension()) && floor(minecraft) != null);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int slot = 0; slot < 2; slot++)
            {
                player.getInventory().setSelectedSlot(slot);
                useOn(player, floor(minecraft));
                expect(GlassJarItem.jarred(player.getMainHandItem()) == null, "Expected Large creature " + (slot + 1) + " let out in a dungeon");
            }
            expect(roster(minecraft).placesOf(player.getUUID()).keySet().equals(Set.of(RosterPlace.LARGE, RosterPlace.LARGE_2)), "Expected both to keep their places");
            var host = ImpureReincarnation.host(player);
            expect(host != null && host.design().size() == FrameSize.LARGE, "Expected a Large creature to take its maker's death, got " + host);
            host.kill(player.level());
        });
        // Its place frees once it has finished dying
        waitFor(context, server, 60, "Expected one's death to free its place", minecraft -> roster(minecraft).placesOf(player(minecraft).getUUID()).size() < 2);
        server.runOnServer(minecraft -> expect(roster(minecraft).placesOf(player(minecraft).getUUID()).size() == 1, "Expected the other to keep its own"));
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

    private static void giant(ClientGameTestContext context, TestServerContext server, String stops)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn large flesh claws" + stops);
        context.waitTicks(2);
    }

    private static void expectPlaces(TestServerContext server, Set<RosterPlace> places, int bodies, String message)
    {
        server.runOnServer(minecraft ->
        {
            var held = roster(minecraft).placesOf(player(minecraft).getUUID()).keySet();
            expect(held.equals(places), message + ", holds " + held);
            expect(larges(minecraft).size() == bodies, message + ", found " + larges(minecraft).size() + " in the world");
        });
    }

    private static AbominationRoster roster(MinecraftServer minecraft)
    {
        return AbominationRoster.get(minecraft);
    }

    private static List<Abomination> larges(MinecraftServer minecraft)
    {
        return List.copyOf(minecraft.overworld().getEntities(Abomination.typeOf(FrameSize.LARGE), Abomination::isAlive));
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

    /** A point on the organ's panel, in GUI units, from its place on the 248 by 232 panel centred on the screen. */
    private static int[] panelPoint(ClientGameTestContext context, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 248) / 2 + x,
                (minecraft.getWindow().getGuiScaledHeight() - 232) / 2 + y });
    }
}
