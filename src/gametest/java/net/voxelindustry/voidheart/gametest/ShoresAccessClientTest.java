package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.screen.ArmillaryScreen;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryChart;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryDepths;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryHubBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryLayout;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryPayloads;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryRiftTile;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.armillary.ShoresConnections;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The way to the Shores: light through the strata's gaps once studied, the chart scrolling down to the coast once the mosaic is read, the Portolan set in the
 * core by hand and taken back, a search and an opening like the Daedalus's, the stand-in strand with its rift back, and severing it.
 */
public class ShoresAccessClientTest implements FabricClientGameTest
{
    private static final BlockPos CORE = new BlockPos(0, 120, 0);
    private static final BlockPos HUB  = ArmillaryLayout.hub(CORE);

    private static final String SHORES    = VoidShores.WORLD_KEY.identifier().toString();
    private static final String OVERWORLD = Level.OVERWORLD.identifier().toString();

    private static final int FORMED_TICKS   = 30;
    private static final int VIEW_TICKS     = 25;
    private static final int SCROLL_TICKS   = 20;
    private static final int CROSSING_TICKS = 60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            // The Weeping's clock would bring rain and fog into the pictures on the sped-up clock
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule show_advancement_messages false");
            server.runCommand("gamerule spawn_monsters false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runOnServer(ShoresAccessClientTest::build);
                context.waitTicks(FORMED_TICKS);
                expect(onServer(server, minecraft -> armillary(minecraft).isFormed()), "The armillary should form");

                server.runCommand("execute as @a at @a run voidheart research grant voidheart:armillary");
                server.runCommand("execute as @a at @a run voidheart research grant voidheart:daedalus");
                server.runCommand("execute as @a at @a run voidheart daedalus carving read");
                server.runCommand("execute as @a at @a run voidheart armillary reach " + ArmillaryDepths.STRATA_REACH);

                checkCracks(context, server);
                checkCoast(context, server);
                checkPortolan(context, server);
                checkSearch(context, server);
                checkCrossing(context, server);
                checkSevering(context, server);
                checkBreakingDropsPortolan(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void build(MinecraftServer server)
    {
        var level = server.overworld();
        for (var pos : BlockPos.betweenClosed(CORE.offset(-12, -1, -12), CORE.offset(12, -1, 12)))
            level.setBlockAndUpdate(pos, Blocks.DEEPSLATE_TILES.defaultBlockState());
        level.setBlockAndUpdate(CORE, VoidHeartBlocks.ARMILLARY_CORE.defaultBlockState());
        for (var part : ArmillaryLayout.base(CORE))
            level.setBlockAndUpdate(part.pos(), part.block().defaultBlockState());
        level.setBlockAndUpdate(CORE.below(8), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
    }

    /**
     * Studied, the Shores only show as light rising through the gaps between the districts, and the chart does not scroll yet.
     */
    private static void checkCracks(ClientGameTestContext context, TestServerContext server)
    {
        openChart(context, server);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(VIEW_TICKS);
        context.takeScreenshot("shores-map-before");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(5);

        server.runCommand("execute as @a at @a run voidheart research grant voidheart:the_shores");
        openChart(context, server);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(VIEW_TICKS);
        expect(context.computeOnClient(minecraft -> screen(minecraft).scrollMax()) == 0, "The chart should not scroll before the mosaic is read");
        context.getInput().scroll(-3);
        context.waitTicks(SCROLL_TICKS);
        expect(context.computeOnClient(minecraft -> screen(minecraft).scrollOffset()) == 0, "The wheel should not move a chart with nothing under it");
        context.takeScreenshot("shores-map-cracks");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(5);
    }

    /**
     * Once the mosaic is read the chart scrolls down past the strata to the coast. Without a Portolan in the core the Shores can be looked at but not searched for,
     * even asked directly.
     */
    private static void checkCoast(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart shores mosaic read");
        openChart(context, server);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(VIEW_TICKS);
        int max = context.computeOnClient(minecraft -> screen(minecraft).scrollMax());
        expect(max > 0, "The chart should scroll once the mosaic is read");
        expect(context.computeOnClient(minecraft -> screen(minecraft).scrollOffset()) == 0, "The chart should open at its top");
        context.takeScreenshot("shores-map-top");

        for (int notch = 0; notch < 12; notch++)
            context.getInput().scroll(-1);
        context.waitTicks(SCROLL_TICKS);
        expect(context.computeOnClient(minecraft -> screen(minecraft).scrollOffset()) == max, "The wheel should take the chart down to the coast");
        context.takeScreenshot("shores-map-coast");

        var glint = context.computeOnClient(minecraft -> screen(minecraft).shoresGlint());
        click(context, glint[0], glint[1], 5);
        expect(context.computeOnClient(minecraft -> screen(minecraft).selected()) == ArmillaryChart.SHORES, "A click on the coast should select the Shores");
        var text = String.join(" ", tablet(context));
        expect(text.contains("The Shores"), "The tablet should name the Shores, it says " + text);
        expect(text.contains("Portolan set in their core"), "Without a Portolan the tablet should say what is missing, it says " + text);
        expect(!context.computeOnClient(minecraft -> screen(minecraft).primaryVisible()), "Nothing should be on offer without a Portolan");
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(2);
        context.takeScreenshot("shores-map-no-portolan");

        context.runOnClient(minecraft -> ClientPlayNetworking.send(new ArmillaryPayloads.Action(ArmillaryPayloads.ActionKind.TARGET, ArmillaryChart.SHORES)));
        context.waitTicks(10);
        expect(!onServer(server, minecraft -> armillary(minecraft).getChart().targetsShores()), "The server should refuse a search for the Shores without a Portolan");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(5);
    }

    /**
     * Used on the core, the Portolan lies on its top under the rings; sneaking with an empty hand takes it back, and the chart then offers a search.
     */
    private static void checkPortolan(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAbilities().invulnerable = true;
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.PORTOLAN));
        });
        aimAt(context, server, 3.5, CORE.getY(), 0.5, 0.5, CORE.getY() + 0.6, 0.5);
        rightClick(context);
        context.waitTicks(5);
        expect(onServer(server, minecraft -> !armillary(minecraft).getPortolan().isEmpty()), "Using a Portolan on the core should set it there");
        expect(onServer(server, minecraft -> player(minecraft).getMainHandItem().isEmpty()), "Setting the Portolan should take it from the hand");
        expect(!context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ArmillaryScreen), "Setting the Portolan should not open the chart");

        hideGui(context, true);
        aimAt(context, server, 2.2, CORE.getY() + 0.4, 1.4, 0.5, CORE.getY() + 0.7, 0.5);
        context.waitTicks(20);
        context.takeScreenshot("shores-portolan-core");
        aimAt(context, server, 4.5, CORE.getY() + 1, 3.5, 0.5, CORE.getY() + 1.6, 0.5);
        context.takeScreenshot("shores-portolan-under-rings");
        hideGui(context, false);

        // Taken back by sneaking with an empty hand, and set again
        aimAt(context, server, 3.5, CORE.getY(), 0.5, 0.5, CORE.getY() + 0.6, 0.5);
        sneakUse(context);
        expect(onServer(server, minecraft -> armillary(minecraft).getPortolan().isEmpty()), "Sneaking with an empty hand should take the Portolan out");
        expect(onServer(server, minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.PORTOLAN)) == 1, "The Portolan should come back to the player");
        server.runOnServer(minecraft ->
        {
            // Found by item alone: the Portolan comes back carrying the way it has found
            var inventory = player(minecraft).getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            {
                if (inventory.getItem(slot).is(VoidHeartItems.PORTOLAN))
                {
                    player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItemNoUpdate(slot));
                    break;
                }
            }
        });
        rightClick(context);
        context.waitTicks(5);
        expect(onServer(server, minecraft -> !armillary(minecraft).getPortolan().isEmpty()), "The Portolan should be set again");
        server.runCommand("gamemode creative @a");
        context.waitTicks(5);
    }

    /**
     * Chosen with the keyboard from the bubbles down, the chart scrolls to the coast; the search sends a root down through a gap in the strata to the landing.
     */
    private static void checkSearch(ClientGameTestContext context, TestServerContext server)
    {
        openChart(context, server);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(VIEW_TICKS);
        int max = context.computeOnClient(minecraft -> screen(minecraft).scrollMax());
        for (int press = 0; press < 40 && context.computeOnClient(minecraft -> screen(minecraft).selected()) != ArmillaryChart.SHORES; press++)
        {
            context.getInput().pressKey(InputConstants.KEY_DOWN);
            context.waitTicks(1);
        }
        expect(context.computeOnClient(minecraft -> screen(minecraft).selected()) == ArmillaryChart.SHORES, "The Shores should come last when walking down the chart");
        context.waitTicks(SCROLL_TICKS);
        expect(context.computeOnClient(minecraft -> screen(minecraft).scrollOffset()) == max, "Choosing the Shores should take the chart down to them");
        var text = String.join(" ", tablet(context));
        expect(text.contains("10m 00s to search"), "The search time should show before committing to it, the tablet says " + text);
        expect(primaryLabel(context).equals("Search for a path"), "The Shores should offer a search, not " + primaryLabel(context));
        context.takeScreenshot("shores-map-tablet");

        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(5);
        expect(onServer(server, minecraft -> armillary(minecraft).getChart().targetsShores()), "Enter should start a search for the Shores");
        expect(onServer(server, minecraft -> armillary(minecraft).getChart().getShores().dominion()) != ShoresLanding.SEALED, "The landing should never be the sealed dominion");

        // Seen from the top, and down at the coast
        for (int percent : new int[] { 30, 60, 85 })
        {
            act(server, armillary -> armillary.advanceSearch(percent / 100F));
            context.waitTicks(VIEW_TICKS);
            context.takeScreenshot("shores-map-search-" + percent);
        }
        for (int notch = 0; notch < 12; notch++)
            context.getInput().scroll(1);
        context.waitTicks(SCROLL_TICKS);
        context.takeScreenshot("shores-map-search-top");

        act(server, armillary -> armillary.advanceSearch(1));
        context.waitTicks(8);
        expect(onServer(server, minecraft -> armillary(minecraft).getChart().getPhase()) == ArmillaryChart.Phase.REACHED, "A finished search should reach the Shores");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(5);
        openChart(context, server);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(VIEW_TICKS);
        expect(context.computeOnClient(minecraft -> screen(minecraft).selected()) == ArmillaryChart.SHORES, "A chart opened on the reached Shores should have them chosen");
        expect(context.computeOnClient(minecraft -> screen(minecraft).scrollOffset()) == max, "A chart opened on the reached Shores should open down at them");
        context.takeScreenshot("shores-map-reached");

        waitForCharge(context, server);
        context.waitTicks(VIEW_TICKS);
        var plate = context.computeOnClient(minecraft -> screen(minecraft).primaryCenter());
        click(context, plate[0], plate[1], 5);
        context.waitTicks(10);
        expect(onServer(server, minecraft -> armillary(minecraft).getChart().getPhase()) == ArmillaryChart.Phase.CONNECTED, "Opening should connect to the Shores");
        expect(onServer(server, minecraft -> armillary(minecraft).getShoresConnection()) != ArmillaryRiftTile.NONE, "The armillary should hold a way to the Shores");
        expect(onServer(server, minecraft -> armillary(minecraft).getDaedalusConnection()) == ArmillaryRiftTile.NONE, "A way to the Shores is no way into the Daedalus");
        expect(onServer(server, minecraft -> minecraft.overworld().getBlockState(HUB).getValue(ArmillaryHubBlock.OPEN)), "The middle of the rings should show an open portal");
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "The chart should close once the way stands open");
        context.waitTicks(10);
        context.takeScreenshot("shores-opened-toast");
        openChart(context, server);
        context.waitTicks(VIEW_TICKS);
        var glint = context.computeOnClient(minecraft -> screen(minecraft).shoresGlint());
        click(context, glint[0], glint[1], 5);
        text = String.join(" ", tablet(context));
        expect(text.contains("Holds until it is severed"), "The way to the Shores should hold, the tablet says " + text);
        expect(context.computeOnClient(minecraft -> screen(minecraft).whisper()).equals("The way to the Shores stands open."), "The map should say the way stands open");
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(2);
        context.takeScreenshot("shores-map-connected");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(5);

        // The Portolan holds the way: it can't be taken out while it stands open
        aimAt(context, server, 3.5, CORE.getY(), 0.5, 0.5, CORE.getY() + 0.6, 0.5);
        sneakUse(context);
        expect(onServer(server, minecraft -> !armillary(minecraft).getPortolan().isEmpty()), "The Portolan should stay while the way it found is held");
        expect(overlay(context).contains("Sever it before"), "Whoever tries should be told why, the action bar says " + overlay(context));
    }

    /**
     * Through the portal onto the strand, standing on it with the rift back beside, and back through the rift.
     */
    private static void checkCrossing(ClientGameTestContext context, TestServerContext server)
    {
        enterThroughHub(context, server);
        expect(dimension(server).equals(SHORES), "The portal should lead to the Shores, the player is in " + dimension(server));
        var feet = onServer(server, minecraft -> player(minecraft).blockPosition());
        expect(feet.getY() == VoidShores.STRAND_Y, "The player should stand on the strand at " + VoidShores.STRAND_Y + ", not " + feet.getY());
        expect(onServer(server, minecraft -> !player(minecraft).level().getBlockState(feet.below()).isAir()), "The strand should be solid underfoot");
        int dominion = onServer(server, minecraft -> armillary(minecraft).getChart().getShores().dominion());
        expect(feet.equals(VoidShores.landing(dominion)), "The player should land on their dominion's landing, " + feet + " rather than " + VoidShores.landing(dominion));
        int id = onServer(server, minecraft -> armillary(minecraft).getShoresConnection());
        expect(onServer(server, minecraft -> ShoresConnections.get(minecraft).entryOf(player(minecraft).getUUID())) == id, "The player should be known to have come in by this way");

        var rift = onServer(server, ShoresAccessClientTest::findRift);
        expect(rift != null, "A rift should stand beside the landing");
        context.waitTicks(40);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.takeScreenshot("shores-arrival");
        aimAt(context, server, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, rift.getX() + 0.5, rift.getY() + 0.5, rift.getZ() + 0.5);
        context.takeScreenshot("shores-rift");
        context.getInput().pressKey(InputConstants.KEY_F1);

        rightClick(context);
        context.waitTicks(20);
        expect(dimension(server).equals(OVERWORLD), "The rift should lead back");
        double distance = onServer(server, minecraft -> Math.sqrt(player(minecraft).blockPosition().distSqr(CORE)));
        expect(distance <= 8, "The rift should land the player beside the armillary, " + distance + " blocks away");
    }

    /**
     * Severed by two presses, the way throws out whoever is on the strand when it closes, and then the Portolan may be taken out.
     */
    private static void checkSevering(ClientGameTestContext context, TestServerContext server)
    {
        openChart(context, server);
        context.waitTicks(VIEW_TICKS);
        var glint = context.computeOnClient(minecraft -> screen(minecraft).shoresGlint());
        click(context, glint[0], glint[1], 5);
        expect(context.computeOnClient(minecraft -> screen(minecraft).quietLabel()).equals("Sever the way"), "The Shores' tablet should offer to sever the way");
        var quiet = context.computeOnClient(minecraft -> screen(minecraft).quietCenter());
        click(context, quiet[0], quiet[1], 5);
        click(context, quiet[0], quiet[1], 5);
        context.waitTicks(10);
        int id = onServer(server, minecraft -> armillary(minecraft).getShoresConnection());
        expect(onServer(server, minecraft -> ShoresConnections.get(minecraft).get(id).isSevered()), "Two presses should sever the way");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(5);

        enterThroughHub(context, server);
        expect(dimension(server).equals(SHORES), "A severed way should still let players through until it closes");
        server.runCommand("execute as @a at @a run voidheart armillary decay 3");
        context.waitTicks(3 * 20 + 20);
        expect(dimension(server).equals(OVERWORLD), "The end of the way should throw the player out, they are in " + dimension(server));
        expect(onServer(server, minecraft -> ShoresConnections.get(minecraft).get(id)) == null, "The way should be gone");
        context.waitTicks(20);
        expect(onServer(server, minecraft -> armillary(minecraft).getChart().getPhase()) == ArmillaryChart.Phase.SCANNING, "The armillary should go back to scanning");

        aimAt(context, server, 3.5, CORE.getY(), 0.5, 0.5, CORE.getY() + 0.6, 0.5);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        sneakUse(context);
        expect(onServer(server, minecraft -> armillary(minecraft).getPortolan().isEmpty()), "Once the way is gone the Portolan should come out");
    }

    /**
     * A broken core gives back the Portolan it held.
     */
    private static void checkBreakingDropsPortolan(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart armillary portolan");
        expect(onServer(server, minecraft -> !armillary(minecraft).getPortolan().isEmpty()), "The command should set a Portolan");
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(CORE, true));
        context.waitTicks(5);
        int dropped = onServer(server, minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CORE).inflate(3)).stream()
                .filter(item -> item.getItem().is(VoidHeartItems.PORTOLAN)).mapToInt(item -> item.getItem().getCount()).sum());
        expect(dropped == 1, "Breaking the core should drop its Portolan, " + dropped + " dropped");
    }

    private static void waitForCharge(ClientGameTestContext context, TestServerContext server)
    {
        for (int wait = 0; wait < 80 && !onServer(server, minecraft -> armillary(minecraft).getCharge() >= armillary(minecraft).openingCost()); wait++)
            context.waitTicks(20);
        expect(onServer(server, minecraft -> armillary(minecraft).getCharge() >= armillary(minecraft).openingCost()), "The way should gather its void energy from the well");
    }

    private static void sneakUse(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        rightClick(context);
        context.waitTicks(5);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
    }

    private static BlockPos findRift(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var level = VoidShores.level(minecraft);
        for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-6, -3, -6), player.blockPosition().offset(6, 4, 6)))
        {
            if (level.getBlockState(pos).is(VoidHeartBlocks.ARMILLARY_RIFT))
                return pos.immutable();
        }
        return null;
    }

    private static void enterThroughHub(ClientGameTestContext context, TestServerContext server)
    {
        aimAt(context, server, 3.5, CORE.getY(), 0.5, 0.5, HUB.getY() + 0.5, 0.5);
        rightClick(context);
        context.waitTicks(CROSSING_TICKS);
    }

    private static void openChart(ClientGameTestContext context, TestServerContext server)
    {
        aimAt(context, server, 3.5, CORE.getY(), 0.5, 0.5, CORE.getY() + 0.6, 0.5);
        rightClick(context);
        context.waitTicks(5);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof ArmillaryScreen), "Using the core should open the map");
    }

    private static ArmillaryTile armillary(MinecraftServer server)
    {
        return (ArmillaryTile) server.overworld().getBlockEntity(CORE);
    }

    private static void act(TestServerContext server, java.util.function.Consumer<ArmillaryTile> action)
    {
        server.runOnServer(minecraft -> action.accept(armillary(minecraft)));
    }

    private static <T> T onServer(TestServerContext server, Function<MinecraftServer, T> function)
    {
        return server.computeOnServer(function::apply);
    }

    private static String dimension(TestServerContext server)
    {
        return onServer(server, minecraft -> player(minecraft).level().dimension().identifier().toString());
    }

    private static void aimAt(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + dimension(server) + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(10);
    }

    private static ArmillaryScreen screen(Minecraft minecraft)
    {
        return (ArmillaryScreen) minecraft.gui.screen();
    }

    private static List<String> tablet(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).tabletText());
    }

    private static String primaryLabel(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).primaryLabel());
    }
}
