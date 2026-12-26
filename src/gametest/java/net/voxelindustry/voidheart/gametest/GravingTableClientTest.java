package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A slate graved at the Graving Table through its screen: known glyphs are picked and laid, each paid for in essence from the table, ink or a habit shard, a
 * glyph heavier than the player bears is refused, one lifted off gives nothing back, and the slate is then set into a Rune Staff's core and lifted out again.
 */
public class GravingTableClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y   = -60;
    private static final BlockPos TABLE      = new BlockPos(0, GROUND_Y, 2);
    private static final int      SLATE_SLOT = 28;
    private static final int      STAFF_SLOT = 29;
    private static final int      WORK_SLOT  = 0;
    private static final int      ESSENCE    = 600;

    private static final Rune GRAVED = new Rune(SlateSize.LESSER, List.of(
            new Placement(Glyph.FIERY, 0, 0, 0), new Placement(Glyph.TOUCH, 2, 0, 0), new Placement(Glyph.SEARING, 0, 1, 0)));

    /** The menu's slot for the last of the hotbar: the work slot, the inventory's 27, then the hotbar's 9. */
    private static final int HOTBAR_END = 1 + 27 + 8;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // The window, scale and camera this test changes, handed back to the tests after it however it ends
        int[] window = context.computeOnClient(minecraft -> new int[] { minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                minecraft.options.guiScale().get() });
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runCommand("tp @a 0.5 " + (GROUND_Y + 1) + " 0.5 0 30");
            for (var glyph : List.of("fiery", "touch", "searing", "still"))
                server.runCommand("execute as @p run voidheart rune learn " + glyph);
            server.runOnServer(minecraft ->
            {
                // A heart's attunement, so the player bears a strain of ten
                knowledge(minecraft).attune(1);
                minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
                // As if placed by this player, who faces south toward it, so the slate's top points away from them
                table(minecraft).setFacing(net.minecraft.core.Direction.SOUTH);
                table(minecraft).receive(EssenceRegistry.FIERY, ESSENCE);
                var inventory = player(minecraft).getInventory();
                inventory.setItem(0, new ItemStack(RuneContent.LESSER_SLATE));
                inventory.setItem(1, new ItemStack(RuneContent.RUNE_STAFF));
                inventory.setItem(2, new ItemStack(RuneContent.GRAVING_INK, 2));
                inventory.setItem(3, CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.SEARING));
                inventory.setItem(4, CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.STILL));
            });
            context.waitTicks(10);
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(TABLE).is(RuneContent.GRAVING_TABLE)), "The table should stand");

            // A large window at a large scale, so the carving and the light can be judged pixel by pixel
            resize(context, 1600, 1000, 4);
            server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
            waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
            double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
            context.getInput().setCursorPos(5, 5);
            context.waitTicks(2);
            shot(context, "graving-empty");

            click(context, scale, screen -> screen.slotCenter(SLATE_SLOT));
            click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
            context.waitTicks(3);

            for (var placement : GRAVED.placements())
            {
                lay(context, scale, placement.glyph(), placement.x(), placement.y());
                context.waitTicks(3);
                expect(workRune(server).has(placement.glyph()), placement.glyph() + " should be laid, got " + workRune(server));
            }
            expect(workRune(server).equals(GRAVED), "Fiery, Touch and Searing should lie where they were laid, got " + workRune(server));
            server.runOnServer(minecraft ->
            {
                expect(table(minecraft).held(EssenceRegistry.FIERY) == ESSENCE - RuneBalance.ELEMENT_ESSENCE, "The Fiery glyph should be paid from the table");
                var inventory = player(minecraft).getInventory();
                expect(inventory.getItem(2).getCount() == 1, "The Touch glyph should take one ink, left " + inventory.getItem(2));
                expect(inventory.getItem(3).isEmpty(), "The Searing glyph should take the Searing shard");
            });

            // Fiery, Touch and Searing weigh all ten a fresh heart bears, so Still is refused and costs nothing
            pick(context, scale, Glyph.STILL);
            aim(context, scale, screen -> screen.cellCenter(2, 3));
            // A held glyph over the grid shows in the Foresight as if it were laid, strain or not
            expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseesWhatIf()), "A held glyph over the grid should be foreseen as laid");
            shot(context, "graving-strained");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            expect(workRune(server).equals(GRAVED), "A glyph past the bearable strain should be refused");
            expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().getItem(4).getCount() == 1), "A refused glyph should cost nothing");
            // Esc puts the picked glyph down and leaves the table open
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            expect(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof GravingScreen screen && screen.picked() == null),
                    "Esc should drop the picked glyph rather than close the table");

            click(context, scale, screen -> screen.cellCenter(0, 1));
            context.waitTicks(5);
            expect(workRune(server).has(Glyph.SEARING), "A plain click should never lift a glyph");
            aim(context, scale, screen -> screen.cellCenter(2, 2));
            shot(context, "graving-light");
            shiftClick(context, scale, screen -> screen.cellCenter(0, 1));
            expect(!workRune(server).has(Glyph.SEARING), "A shift click should lift the glyph off");
            expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().getItem(3).isEmpty()), "A lifted glyph should give nothing back");
            lay(context, scale, Glyph.STILL, 0, 2);
            context.waitTicks(5);
            aim(context, scale, screen -> screen.cellCenter(3, 3));
            shot(context, "graving-slate");
            // A temper's chip says what it gives and what it takes, in words
            aim(context, scale, screen -> screen.chipCenter(Glyph.STILL));
            shot(context, "graving-temper-tooltip");
            // Once Block and Item are known an element also says what it does to them, and triggers and targets say when and on what they act
            aim(context, scale, screen -> screen.chipCenter(Glyph.FIERY));
            shot(context, "graving-element-tooltip-before");
            for (var glyph : List.of("signal", "block", "item"))
                server.runCommand("execute as @p run voidheart rune learn " + glyph);
            waitForClient(context, 40, "The table should show the glyphs just learned", minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().knows(Glyph.ITEM));
            for (var glyph : List.of(Glyph.FIERY, Glyph.SIGNAL, Glyph.BLOCK))
            {
                aim(context, scale, screen -> screen.chipCenter(glyph));
                shot(context, "graving-" + glyph.getSerializedName() + "-tooltip");
            }

            // The Foresight plays the rune at work, and hovering its stage foretells it, here a Fiery Touch cast from a staff
            expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseen() != null), "A reading rune should be foreseen at work");
            aim(context, scale, GravingScreen::foresightStageCenter);
            var foretold = context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foretold().stream().map(Component::getString).toList());
            expect(foretold.size() >= 4, "A reading rune should be foretold, got " + foretold);
            expect(foretold.stream().anyMatch(line -> line.contains("burning")), "A Fiery Touch should be foretold to burn, got " + foretold);
            expect(foretold.stream().anyMatch(line -> line.startsWith("Still: ") && line.contains("×")), "Its Still temper should be named on the card with its factors, got " + foretold);
            shot(context, "graving-foretold");
            context.waitTicks(40);
            shot(context, "graving-foresight-late");

            // The expand button opens the film wide over the table, and Escape folds it back without closing the table
            click(context, scale, GravingScreen::foresightExpandCenter);
            expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foresightWide()), "The expand button should open the Foresight wide");
            context.waitTicks(20);
            shot(context, "graving-foresight-wide");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            expect(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof GravingScreen screen && !screen.foresightWide()),
                    "Escape should fold the wide Foresight back and leave the table open");
            // F opens it wide and folds it back, as the research scenes' F does
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitTicks(3);
            expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foresightWide()), "F should open the Foresight wide");
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitTicks(3);
            expect(context.computeOnClient(minecraft -> !((GravingScreen) minecraft.gui.screen()).foresightWide()), "F again should fold it back");
            // Over a slot, F stays the game's swap with the offhand and leaves the Foresight be
            server.runCommand("item replace entity @p hotbar.8 with minecraft:stick");
            context.waitTicks(3);
            aim(context, scale, screen -> screen.slotCenter(HOTBAR_END));
            context.getInput().pressKey(InputConstants.KEY_F);
            context.waitTicks(5);
            expect(context.computeOnClient(minecraft -> !((GravingScreen) minecraft.gui.screen()).foresightWide()), "F over a slot should not open the Foresight");
            expect(server.computeOnServer(minecraft -> player(minecraft).getOffhandItem().is(Items.STICK)),
                    "F over a slot should swap its stack to the offhand");
            server.runCommand("item replace entity @p weapon.offhand with minecraft:air");

            // The slate onto the cursor, swapped for the staff, the staff into the slot, then the slate set into its core
            click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
            click(context, scale, screen -> screen.slotCenter(STAFF_SLOT));
            click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
            click(context, scale, screen -> screen.slotCenter(STAFF_SLOT));
            click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
            context.waitTicks(5);
            var staffRune = server.computeOnServer(minecraft -> RuneStaffItem.rune(menu(minecraft).workStack()));
            expect(staffRune != null && staffRune.has(Glyph.FIERY) && staffRune.has(Glyph.STILL), "The graved slate should be set in the staff's core, got " + staffRune);
            expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu.getCarried().isEmpty()), "The slate should leave the cursor");
            shot(context, "graving-staff");

            // Lifted out by the tablet's button onto the cursor, glyphs and all, then set back
            click(context, scale, GravingScreen::liftCenter);
            expect(server.computeOnServer(minecraft -> RuneStaffItem.rune(menu(minecraft).workStack()) == null
                    && player(minecraft).containerMenu.getCarried().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER)).has(Glyph.STILL)),
                    "The lift button should bring the graved slate out onto the cursor");
            click(context, scale, screen -> screen.slotCenter(WORK_SLOT));
            expect(server.computeOnServer(minecraft -> RuneStaffItem.rune(menu(minecraft).workStack()) != null), "The slate should go back into the staff");

            server.runOnServer(minecraft -> player(minecraft).closeContainer());
            resize(context, window[0], window[1], window[2]);
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                expect(RuneStaffItem.rune(table(minecraft).laid()) != null, "Closing the table should leave the staff lying on it");
                var inventory = player(minecraft).getInventory();
                for (int i = 0; i < inventory.getContainerSize(); i++)
                    expect(!(inventory.getItem(i).getItem() instanceof RuneStaffItem), "Closing the table should not hand the staff back");
            });

            // What lies on the table shows above it: the staff with its slate hovering, then a graved slate resting on the top
            server.runCommand("tp @a 0.5 " + (GROUND_Y + 1) + " 0.9");
            aimCamera(server, 0.5, GROUND_Y + 1, 0.9, 0.5, GROUND_Y + 1.05, 2.5);
            context.waitTicks(10);
            shot(context, "graving-world-staff");
            server.runOnServer(minecraft ->
            {
                var slate = new ItemStack(RuneContent.LESSER_SLATE);
                slate.set(VoidHeartDataComponents.RUNE, GRAVED);
                table(minecraft).work().setItem(0, slate);
            });
            context.waitTicks(10);
            shot(context, "graving-world-slate");

            // The table keeps it through a reload of what it saved
            server.runOnServer(minecraft ->
            {
                var table = table(minecraft);
                var saved = table.saveWithFullMetadata(minecraft.registryAccess());
                expect(BlockEntity.loadStatic(TABLE, table.getBlockState(), saved, minecraft.registryAccess()) instanceof GravingTableTile loaded
                        && loaded.laid().is(RuneContent.LESSER_SLATE) && GRAVED.equals(loaded.laid().get(VoidHeartDataComponents.RUNE)),
                        "A table loaded from what it saved should hold the graved slate, saved " + saved);
            });

            // A sword lies on the top inside the table's edges, seen from above and from its side
            server.runOnServer(minecraft ->
            {
                var sword = new ItemStack(Items.IRON_SWORD);
                sword.set(VoidHeartDataComponents.RUNE, GRAVED);
                table(minecraft).work().setItem(0, sword);
            });
            aimCamera(server, 0.5, GROUND_Y + 2, 2.4, 0.5, GROUND_Y + 1, 2.5);
            context.waitTicks(10);
            shot(context, "graving-world-sword");
            aimCamera(server, 2.5, GROUND_Y + 1, 2.5, 0.5, GROUND_Y + 1, 2.5);
            context.waitTicks(10);
            shot(context, "graving-world-sword-side");
            server.runOnServer(minecraft ->
            {
                var slate = new ItemStack(RuneContent.LESSER_SLATE);
                slate.set(VoidHeartDataComponents.RUNE, GRAVED);
                table(minecraft).work().setItem(0, slate);
            });

            // Out of reach, so the player doesn't pick up the drop before it is looked for
            server.runCommand("tp @a 0.5 " + (GROUND_Y + 1) + " 12.5");
            context.waitTicks(5);
            server.runCommand("setblock 0 " + GROUND_Y + " 2 air destroy");
            context.waitTicks(10);
            expect(server.computeOnServer(minecraft -> !minecraft.overworld().getEntitiesOfClass(ItemEntity.class,
                    new AABB(TABLE).inflate(2), item -> item.getItem().is(RuneContent.GRAVING_TABLE.asItem())).isEmpty()),
                    "A broken table should drop itself");
            expect(server.computeOnServer(minecraft -> !minecraft.overworld().getEntitiesOfClass(ItemEntity.class,
                    new AABB(TABLE).inflate(2), item -> item.getItem().is(RuneContent.LESSER_SLATE)
                            && GRAVED.equals(item.getItem().get(VoidHeartDataComponents.RUNE))).isEmpty()),
                    "A broken table should drop the graved slate that lay on it, glyphs and all");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            resize(context, window[0], window[1], window[2]);
        }
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }

    private static GravingMenu menu(MinecraftServer minecraft)
    {
        return (GravingMenu) player(minecraft).containerMenu;
    }

    private static Rune workRune(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> menu(minecraft).workStack().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER)));
    }

    private static void pick(ClientGameTestContext context, double scale, Glyph glyph)
    {
        click(context, scale, screen -> screen.chipCenter(glyph));
    }

    private static void lay(ClientGameTestContext context, double scale, Glyph glyph, int x, int y)
    {
        pick(context, scale, glyph);
        // The screen holds a picked glyph by the cell nearest its middle, so aim there to lay its corner on the cell given
        var shape = glyph.shape();
        click(context, scale, screen -> screen.cellCenter(x + (shape.width() - 1) / 2, y + (shape.height() - 1) / 2));
        pick(context, scale, glyph);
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

    private static void shot(ClientGameTestContext context, String name)
    {
        // A recipe unlocked along the way would cover the Foresight's corner
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.waitTick();
        context.takeScreenshot(name);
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
