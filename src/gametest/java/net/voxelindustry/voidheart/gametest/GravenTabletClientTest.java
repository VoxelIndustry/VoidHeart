package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravenTabletItem;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.ComplexInscribing;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A rune complex made by a player. Two graved slates are set into a Graven Tablet at the Graving Table, each for a memoriam shard and ink, the second refused
 * until the research that joins runes is done, and a shift click draws the edge between them. The tablet shows a ghost on its first use and lays the complex
 * on the second, refused in survival with nothing to pay. Signalled, the Suffering rune lifts raw iron off its face and carries it down the edge to the Fiery
 * rune, which smelts it when the message arrives and, having no edge out, sends a redstone pulse from its face. A lone Tide rune breaks what stands before it
 * on every beat.
 */
public class GravenTabletClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final int      G          = FLAT_GROUND;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 2);
    private static final int      WORK_SLOT  = 0;
    /** The menu slots of the first two hotbar slots. */
    private static final int      FIRST_SLOT = 28;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // The window, scale, camera and HUD this test changes, handed back to the tests after it however it ends
        int[] window = context.computeOnClient(minecraft -> new int[] { minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                minecraft.options.guiScale().get() });
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("fill -4 " + G + " -6 130 " + G + " 10 stone");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));

                var tablet = compose(context, server);
                held(context, server, tablet);
                hideGui(context, true);
                carry(context, server, tablet);
                tide(context, server);
                pinned(context, server);
                relaid(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
                resize(context, window[0], window[1], window[2]);
            }
        }
    }

    /** The composed tablet as an item, in hand and in the inventory. */
    private static void held(ClientGameTestContext context, TestServerContext server, ItemStack tablet)
    {
        tp(server, 0.5, Y, 0.5);
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, tablet.copy()));
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        waitForClient(context, 40, "The client should hold the composed tablet, design and all",
                minecraft -> ItemStack.isSameItemSameComponents(minecraft.player.getMainHandItem(), tablet)
                             && GravenTabletItem.design(minecraft.player.getMainHandItem()).size() == 2);
        context.waitTicks(5);
        context.takeScreenshot("graven-tablet-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        // The first hotbar slot is slot 36 of the inventory menu
        expectClient(context, "The inventory screen should show the composed tablet",
                minecraft -> minecraft.gui.screen() instanceof InventoryScreen screen
                             && ItemStack.isSameItemSameComponents(screen.getMenu().getSlot(36).getItem(), tablet));
        context.takeScreenshot("graven-tablet-inventory");
        context.setScreen(() -> null);
        context.waitTicks(2);
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, ItemStack.EMPTY));
    }

    private static Rune carrier()
    {
        return GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.SIGNAL);
    }

    private static Rune smelter()
    {
        return GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.FIERY, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
    }

    private static ItemStack compose(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 0.5, Y, 0.5);
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            table(minecraft).setFacing(Direction.SOUTH);
            table(minecraft).work().setItem(0, new ItemStack(RuneContent.GRAVEN_TABLET));
            var inventory = player(minecraft).getInventory();
            inventory.setItem(0, slate(carrier()));
            inventory.setItem(1, slate(smelter()));
            inventory.setItem(2, new ItemStack(VoidHeartItems.MEMORIAM_SHARD, 2));
            inventory.setItem(3, new ItemStack(RuneContent.GRAVING_INK, 2));
        });
        context.waitTicks(5);

        resize(context, 1600, 1000, 4);
        server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
        waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(5, 5);
        context.waitTicks(2);
        context.takeScreenshot("graven-tablet-empty");

        click(context, scale, screen -> screen.slotCenter(FIRST_SLOT));
        click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
        context.waitTicks(3);
        expect(design(server).nodes().equals(List.of(carrier())), "The Suffering slate should be set in as the first rune, got " + design(server));
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            expect(inventory.getItem(2).getCount() == 1, "Setting a rune should take a memoriam shard, left " + inventory.getItem(2));
            expect(inventory.getItem(3).getCount() == 1, "Setting a rune should take ink, left " + inventory.getItem(3));
            expect(player(minecraft).containerMenu.getCarried().isEmpty(), "The slate should leave the cursor");
        });

        // One rune is all a player holds before the research that joins them
        click(context, scale, screen -> screen.slotCenter(FIRST_SLOT + 1));
        click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
        context.waitTicks(3);
        expect(design(server).size() == 1, "A second rune should be refused before Woven Runes, got " + design(server));
        click(context, scale, screen -> screen.slotCenter(FIRST_SLOT + 1));
        expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().getItem(1).is(RuneContent.LESSER_SLATE)), "The refused slate should go back");

        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).grant(id("woven_runes"));
            // Graven Faces teaches it, whose lack this test checks later
            knowledge(minecraft).learnGlyph(Glyph.ITEM);
        });
        context.waitTicks(5);
        click(context, scale, screen -> screen.slotCenter(FIRST_SLOT + 1));
        click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
        context.waitTicks(3);
        expect(design(server).nodes().equals(List.of(carrier(), smelter())), "The Fiery slate should be set in as the second rune, got " + design(server));
        expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().getItem(2).isEmpty() && player(minecraft).getInventory().getItem(3).isEmpty()),
                "The second rune should take the last shard and ink");

        click(context, scale, screen -> screen.nodeCenter(0));
        shiftClick(context, scale, screen -> screen.nodeCenter(1));
        expect(design(server).edges().equals(List.of(new ComplexGraph.Edge(0, 1))), "A shift click should draw an edge from rune 1 to rune 2, got " + design(server));
        aim(context, scale, screen -> screen.nodeCenter(1));
        context.takeScreenshot("graven-tablet-graph");
        narrow(context, server);

        var tablet = server.computeOnServer(minecraft ->
        {
            var stack = menu(minecraft).workStack().copy();
            player(minecraft).closeContainer();
            return stack;
        });
        resize(context, 854, 480, 2);
        context.waitTicks(5);
        return tablet;
    }

    /**
     * Under 355 GUI pixels the table and the graph take turns under two tabs: the table first, then the graph, each wholly on screen. The hidden table's
     * slots take no click while the graph shows, and answer again once the table is back.
     */
    private static void narrow(ClientGameTestContext context, TestServerContext server)
    {
        int held = 4;
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(held, new ItemStack(Items.STONE)));
        resize(context, 1040, 840, 3);
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        int[] gui = context.computeOnClient(minecraft -> new int[] { minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight() });
        expect(gui[0] < 355, "The window should be under 355 GUI pixels wide, got " + gui[0]);
        expect(context.computeOnClient(minecraft -> screen(minecraft).tabbed() && screen(minecraft).tableShown() && !screen(minecraft).graphShown()),
                "A narrow screen should show the table alone first, under tabs");
        onScreen(context, gui, GravingScreen::tableSlab, "The table's slab");
        onScreen(context, gui, screen -> screen.tab(false), "The table's tab");
        onScreen(context, gui, screen -> screen.tab(true), "The graph's tab");
        context.getInput().setCursorPos(5, 5);
        context.waitTicks(2);
        context.takeScreenshot("graven-tablet-narrow-table");

        // The rune's reading runs past the table: cut short under the slate, it is read whole by hovering it
        expect(context.computeOnClient(minecraft -> screen(minecraft).whisperCut()), "A long reading should be cut short under the slate");
        aim(context, scale, GravingScreen::whisperCenter);
        context.takeScreenshot("graven-tablet-whisper-whole");
        // A glyph the player can't pay for still names what is lacking
        expect(context.computeOnClient(minecraft -> !screen(minecraft).getMenu().canAfford(Glyph.ITEM)), "The test player should lack the target's price");
        aim(context, scale, screen -> screen.chipCenter(Glyph.ITEM));
        context.takeScreenshot("graven-tablet-chip-lacking");

        click(context, scale, screen -> middle(screen.tab(true)));
        expect(context.computeOnClient(minecraft -> screen(minecraft).graphShown() && !screen(minecraft).tableShown()), "The graph's tab should show the graph alone");
        onScreen(context, gui, GravingScreen::graphSlab, "The graph's slab");
        click(context, scale, screen -> screen.nodeCenter(1));
        expect(context.computeOnClient(minecraft -> screen(minecraft).getMenu().selected() == 1), "A click on rune 2 in the graph should pick it");
        click(context, scale, screen -> screen.slotCenter(FIRST_SLOT + held));
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).containerMenu.getCarried().isEmpty(), "A slot hidden under the graph should not be picked up from");
            expect(player(minecraft).getInventory().getItem(held).is(Items.STONE), "The hidden slot should keep its stone");
        });
        // A recipe toast would cover the tabs
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        aim(context, scale, screen -> screen.slotCenter(FIRST_SLOT + held));
        context.takeScreenshot("graven-tablet-narrow-graph");

        click(context, scale, screen -> middle(screen.tab(false)));
        expect(context.computeOnClient(minecraft -> screen(minecraft).tableShown() && !screen(minecraft).graphShown()), "The table's tab should bring the table back");
        click(context, scale, screen -> screen.slotCenter(FIRST_SLOT + held));
        expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu.getCarried().is(Items.STONE)), "The table's slots should answer again");
        click(context, scale, screen -> screen.slotCenter(FIRST_SLOT + held));
        expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().getItem(held).is(Items.STONE)), "The stone should go back in its slot");
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(held, ItemStack.EMPTY));
        resize(context, 1600, 1000, 4);
    }

    private static GravingScreen screen(Minecraft minecraft)
    {
        return (GravingScreen) minecraft.gui.screen();
    }

    private static int[] middle(int[] bounds)
    {
        return new int[] { bounds[0] + bounds[2] / 2, bounds[1] + bounds[3] / 2 };
    }

    private static void onScreen(ClientGameTestContext context, int[] gui, Function<GravingScreen, int[]> bounds, String what)
    {
        int[] at = context.computeOnClient(minecraft -> bounds.apply(screen(minecraft)));
        expect(at[0] >= 0 && at[1] >= 0 && at[0] + at[2] <= gui[0] && at[1] + at[3] <= gui[1],
                what + " should lie wholly on the " + gui[0] + "x" + gui[1] + " screen, at " + at[0] + "," + at[1] + " sized " + at[2] + "x" + at[3]);
    }

    private static void carry(ClientGameTestContext context, TestServerContext server, ItemStack tablet)
    {
        var start = new BlockPos(110, G, 0);
        tp(server, 110.5, Y, 3.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, tablet.copy());
            player.getInventory().setSelectedSlot(0);
            useOn(player, start);
            expect(laid(minecraft).complexes().isEmpty(), "A complex should be refused before Graven Faces");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("Graven Faces"), "A complex refused for research should name it, got " + overlay(context));
        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).grant(RuneGates.GRAVEN_FACES);
            useOn(player(minecraft), start);
            expect(laid(minecraft).complexes().isEmpty(), "The first use should only show where the complex would lie");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("again"), "The first use should ask to use it again, got " + overlay(context));
        server.runOnServer(minecraft ->
        {
            useOn(player(minecraft), start);
            expect(laid(minecraft).complexes().isEmpty(), "Laying with nothing to pay should be refused");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("lack"), "A refused laying should say what is lacking, got " + overlay(context));

        creative(server, true);
        server.runOnServer(minecraft ->
        {
            useOn(player(minecraft), start);
            useOn(player(minecraft), start);
            expect(laid(minecraft).complexes().size() == 1, "The second use should lay the complex");
            var complex = laid(minecraft).complexes().getFirst();
            expect(complex.nodes().getFirst().faces().getFirst().equals(new RuneFace(start, Direction.UP)), "The first rune should lie on the face used");
            expect(complex.nodes().size() == 2, "Both runes should be laid");
        });
        creative(server, false);

        var complex = server.computeOnServer(minecraft -> laid(minecraft).complexes().getFirst());
        var source = complex.nodes().get(0).faces().getFirst();
        var smelter = complex.nodes().get(1).faces().getFirst();
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var item = new ItemEntity(level, source.block().getX() + 0.5, Y + 0.1, source.block().getZ() + 0.5, new ItemStack(Items.RAW_IRON, 3));
            item.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(item);
        });
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> !items(minecraft, source, Items.RAW_IRON).isEmpty()), "Nothing should move before the signal");
        expect(signal(server, smelter) == 0, "The last rune should send no signal before it fires");

        var pulsed = new AtomicBoolean();
        server.runCommand("setblock " + source.block().getX() + " " + (G - 1) + " " + source.block().getZ() + " redstone_block");
        waitFor(context, server, 60, "The Suffering rune should carry the raw iron to the Fiery rune, which smelts it", minecraft ->
        {
            if (signal(minecraft, smelter) > 0)
                pulsed.set(true);
            return items(minecraft, source, Items.RAW_IRON).isEmpty() && items(minecraft, smelter, Items.IRON_INGOT).stream().mapToInt(item -> item.getItem().getCount()).sum() == 3;
        });
        // The pulse lasts a few ticks from the smelting, so it is caught while waiting or just after
        for (int tick = 0; tick < 4 && !pulsed.get(); tick++)
        {
            context.waitTicks(1);
            if (signal(server, smelter) > 0)
                pulsed.set(true);
        }
        expect(pulsed.get(), "The last rune, with no edge out, should send a redstone pulse when it fires");
        aimFrom(context, server, smelter.block().getX() + 0.5, Y + 1, smelter.block().getZ() + 3.5, smelter.block().getX() + 0.5, G + 1, smelter.block().getZ() + 0.5, 5);
        context.takeScreenshot("graven-tablet-carried");
        context.waitTicks(20);
        expect(signal(server, smelter) == 0, "The pulse should end");
        reset(server);
    }

    private static void tide(ClientGameTestContext context, TestServerContext server)
    {
        var wall = new BlockPos(120, Y, 0);
        var before = wall.east();
        server.runCommand("setblock " + wall.getX() + " " + Y + " 0 stone");
        tp(server, 123.5, Y, 3.5);
        var tide = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE);
        var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
        tablet.set(VoidHeartDataComponents.RUNE_COMPLEX, new ComplexDesign(List.of(tide), List.of()));
        creative(server, true);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(ComplexInscribing.use(player, tablet, wall, Direction.EAST) == InteractionResult.SUCCESS, "The ghost should show");
            expect(ComplexInscribing.use(player, tablet, wall, Direction.EAST) == InteractionResult.SUCCESS, "The Tide rune should be laid");
        });
        creative(server, false);

        server.runCommand("setblock " + before.getX() + " " + Y + " 0 cobblestone");
        waitFor(context, server, 80, "A Tide rune should break the cobblestone on its beat", minecraft -> minecraft.overworld().getBlockState(before).isAir());
        server.runCommand("setblock " + before.getX() + " " + Y + " 0 cobblestone");
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(before).is(Blocks.COBBLESTONE)), "The next beat should wait");
        waitFor(context, server, 80, "The next beat should break it again", minecraft -> minecraft.overworld().getBlockState(before).isAir());
        reset(server);
    }

    /**
     * While the ghost shows, sneak-using the tablet on another face pins the second rune there, and the complex is laid with it there; sneaking on the first
     * rune's face lets the pin go.
     */
    private static void pinned(ClientGameTestContext context, TestServerContext server)
    {
        var start = new BlockPos(100, G, -4);
        var pin = new BlockPos(105, G, 2);
        var startFace = new RuneFace(start, Direction.UP);
        var signalled = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.BLOCK, Glyph.SIGNAL);
        var answering = GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, Glyph.CONTRAVOID, Glyph.TOUCH, Glyph.BLOCK, Glyph.ANSWER);
        var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
        tablet.set(VoidHeartDataComponents.RUNE_COMPLEX, new ComplexDesign(List.of(signalled, answering), List.of(new ComplexGraph.Edge(0, 1))));
        creative(server, true);
        tp(server, 103, Y, -0.5);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, tablet.copy()));
        waitForClient(context, 20, "The client should hold the tablet", minecraft -> minecraft.player.getMainHandItem().is(RuneContent.GRAVEN_TABLET));

        // The first rune goes on a barrel, which a plain use would open, so every use here sneaks: on the barrel it shows the ghost, then lays it
        server.runCommand("setblock " + start.getX() + " " + start.getY() + " " + start.getZ() + " barrel[facing=up]");
        useWithTablet(context, server, start, true);
        expect(server.computeOnServer(minecraft -> laid(minecraft).complexes().isEmpty()), "The first use should only show the ghost");
        useWithTablet(context, server, start, true);
        expect(server.computeOnServer(minecraft -> laid(minecraft).complexes().size()) == 1,
                "Sneaking on the first rune's face with nothing pinned should lay the complex, as a plain use does");
        server.runOnServer(minecraft -> laid(minecraft).lift(minecraft.overworld(), start, 16));

        useWithTablet(context, server, start, true);
        useWithTablet(context, server, pin, true);
        expect(overlay(context).contains("pinned to this face"), "Sneaking on another face should pin the second rune, got " + overlay(context));
        useWithTablet(context, server, pin, true);
        expect(overlay(context).contains("let go"), "Sneaking on the pinned face again should let it go, got " + overlay(context));
        useWithTablet(context, server, pin, true);
        expect(server.computeOnServer(minecraft -> laid(minecraft).complexes().isEmpty()), "Pinning should lay nothing yet");
        useWithTablet(context, server, start, true);
        expectClient(context, "Sneaking on the barrel should lay the complex without opening the barrel", minecraft -> minecraft.gui.screen() == null);
        server.runOnServer(minecraft ->
        {
            expect(laid(minecraft).complexes().size() == 1, "Sneaking on the first rune's face should lay it, pins and all");
            var complex = laid(minecraft).complexes().getFirst();
            expect(complex.nodes().getFirst().faces().contains(startFace), "The first rune should lie on the barrel, where the tablet was first used");
            expect(complex.nodes().get(1).faces().contains(new RuneFace(pin, Direction.UP)), "The second rune should lie on the face it was pinned to, lies on "
                                                                                              + complex.nodes().get(1).faces());
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        creative(server, false);
        aimFrom(context, server, 102.5, Y + 2, 6.5, 102.5, G + 1, -1, 5);
        context.takeScreenshot("graven-tablet-pinned");
        reset(server);
        server.runCommand("setblock " + start.getX() + " " + start.getY() + " " + start.getZ() + " grass_block");
    }

    /**
     * Right-clicks the top of a block with what the player holds, sneaking or not, from where the pinning scenario stands. A sneaking player's eyes are lower,
     * so the aim is lifted by as much to land on the same point.
     */
    private static void useWithTablet(ClientGameTestContext context, TestServerContext server, BlockPos block, boolean sneak)
    {
        if (sneak)
        {
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(3);
        }
        try
        {
            aimCamera(server, 103, Y, -0.5, block.getX() + 0.5, G + 1 + (sneak ? 1.62 - 1.27 : 0), block.getZ() + 0.5);
            context.waitTicks(3);
            rightClick(context);
        }
        finally
        {
            // Let go of sneak however it ends, so the tests after this one walk upright
            if (sneak)
                context.getInput().releaseKey(options -> options.keyShift);
        }
        context.waitTicks(3);
    }

    private static int signal(TestServerContext server, RuneFace face)
    {
        return server.computeOnServer(minecraft -> signal(minecraft, face));
    }

    /**
     * What the block a rune lies on sends into the block before the rune.
     */
    private static int signal(MinecraftServer minecraft, RuneFace face)
    {
        return minecraft.overworld().getSignal(face.block(), face.facing().getOpposite());
    }

    private static List<ItemEntity> items(MinecraftServer minecraft, RuneFace face, net.minecraft.world.item.Item item)
    {
        var front = face.block().relative(face.facing());
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(front).inflate(0.4), entity -> entity.getItem().is(item));
    }

    /**
     * A glyph edit queued for a tablet's only node, which is lifted and another slate of its size set in its place before the edit arrives: the new slate
     * takes a serial the tablet never gave before, so the edit is refused and costs nothing, while one aimed at the new slate goes through.
     */
    private static void relaid(ClientGameTestContext context, TestServerContext server)
    {
        creative(server, false);
        tp(server, 0.5, Y, 0.5);
        server.runOnServer(minecraft ->
        {
            var tablet = new ItemStack(RuneContent.GRAVEN_TABLET);
            tablet.set(VoidHeartDataComponents.RUNE_COMPLEX, ComplexDesign.EMPTY.withNode(Rune.blank(SlateSize.LESSER)));
            table(minecraft).work().setItem(0, tablet);
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.MEMORIAM_SHARD, 4));
            player.getInventory().setItem(1, new ItemStack(RuneContent.GRAVING_INK, 32));
            player.setExperienceLevels(30);
            GravingTableBlock.open(player, TABLE);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var menu = menu(minecraft);
            var seen = menu.design();
            var glyph = Arrays.stream(Glyph.values()).filter(candidate -> menu.refusal(candidate, 0, 0, 0) == null).findFirst().orElse(null);
            expect(glyph != null, "Some known glyph should fit the blank slate");
            var stale = GravingMenu.placeOnNode(glyph, 0, 0, 0, 0, seen);

            expect(menu.press(player, GravingMenu.takeNode(0, seen)), "The only node should lift");
            expect(menu.design().isEmpty(), "The tablet should be empty, got " + menu.design());
            expect(player.getInventory().countItem(VoidHeartItems.MEMORIAM_SHARD) == 4 + RuneBalance.TABLET_NODE_MEMORIAM,
                    "Lifting the node should give back its memoriam, left " + player.getInventory().countItem(VoidHeartItems.MEMORIAM_SHARD));
            expect(menu.workStack().has(VoidHeartDataComponents.RUNE_COMPLEX), "The emptied tablet should keep its serials");
            expect(menu.clickMenuButton(player, GravingMenu.setSlateButton()), "A slate of the same size should set in its place");
            expect(menu.design().nodes().equals(seen.nodes()), "The new node should match the lifted one, got " + menu.design());
            expect(menu.design().serial(0) != seen.serial(0), "The new node should take a serial of its own, got " + menu.design());

            var before = menu.design();
            int levels = player.experienceLevel;
            int ink = player.getInventory().countItem(RuneContent.GRAVING_INK);
            expect(!menu.press(player, stale), "An edit aimed at the lifted node should be refused");
            expect(menu.design().equals(before), "A refused edit should leave the tablet, got " + menu.design());
            expect(player.experienceLevel == levels && player.getInventory().countItem(RuneContent.GRAVING_INK) == ink, "A refused edit should cost nothing");
            expect(menu.press(player, GravingMenu.placeOnNode(glyph, 0, 0, 0, 0, before)), "An edit aimed at the new node should go through");

            // A lift names the glyph it saw by its corner and turn, so one aimed at another glyph of that kind lifts nothing
            var placed = menu.design();
            var laid = placed.nodes().getFirst().at(0, 0);
            expect(laid != null, "The glyph should lie at the corner, got " + placed);
            var other = new Rune.Placement(laid.glyph(), laid.x(), laid.y(), (laid.rotation() + 1) & 3);
            expect(!menu.press(player, GravingMenu.takeFromNode(other, 0, 0, 0, placed)), "A lift aimed at a glyph turned otherwise should be refused");
            expect(menu.design().equals(placed), "A refused lift should leave the glyph, got " + menu.design());
            expect(menu.press(player, GravingMenu.takeFromNode(laid, 0, 0, 0, placed)), "A lift aimed at the glyph seen should go through");
            player.closeContainer();
        });
    }

    private static void creative(TestServerContext server, boolean creative)
    {
        server.runCommand("gamemode " + (creative ? "creative" : "survival") + " @a");
    }

    private static void reset(TestServerContext server)
    {
        clearScene(server);
        server.runOnServer(minecraft -> laid(minecraft).lift(minecraft.overworld(), new BlockPos(115, G, 0), 64));
    }

    private static ComplexDesign design(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> GravenTabletItem.design(menu(minecraft).workStack()));
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }

    private static GravingMenu menu(MinecraftServer minecraft)
    {
        return (GravingMenu) player(minecraft).containerMenu;
    }

    private static LaidComplexes laid(MinecraftServer minecraft)
    {
        return LaidComplexes.get(minecraft.overworld());
    }

    private static ItemStack slate(Rune rune)
    {
        var slate = new ItemStack(RuneContent.slate(rune.slate()));
        slate.set(VoidHeartDataComponents.RUNE, rune);
        return slate;
    }

    /**
     * The test input sends mouse buttons without modifier keys, so the press goes to the screen itself with shift in its modifiers.
     */
    private static void shiftClick(ClientGameTestContext context, double scale, Function<GravingScreen, int[]> point)
    {
        aim(context, scale, point);
        context.runOnClient(minecraft ->
        {
            var screen = (GravingScreen) minecraft.gui.screen();
            int[] at = point.apply(screen);
            var event = new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT));
            screen.mouseClicked(event, false);
            screen.mouseReleased(event);
        });
        context.waitTicks(5);
    }

    private static void aim(ClientGameTestContext context, double scale, Function<GravingScreen, int[]> point)
    {
        int[] at = context.computeOnClient(minecraft -> point.apply((GravingScreen) minecraft.gui.screen()));
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(2);
    }

    private static void click(ClientGameTestContext context, double scale, Function<GravingScreen, int[]> point)
    {
        aim(context, scale, point);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }
}
