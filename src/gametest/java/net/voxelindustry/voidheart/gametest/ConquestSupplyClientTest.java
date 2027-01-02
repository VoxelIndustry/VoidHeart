package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen;
import net.voxelindustry.voidheart.client.screen.LineScreen;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.KilnTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineMenu;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineSight;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.factory.SoldierScoreItem;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A soldier from its score to the ranks, for nothing free: the score written at the organ, off the slots and off both lists of creatures, then a bare line
 * telling what it lacks in its screen until relays, a hopper, an Officiant and hands bring it, one soldier's worth of stuff making one soldier and no more.
 */
public class ConquestSupplyClientTest implements FabricClientGameTest
{
    private static final int      Y       = FLAT_FEET;
    private static final BlockPos CONSOLE = new BlockPos(0, Y, -3);
    private static final BlockPos DRUM    = new BlockPos(35, Y, -5);
    private static final BlockPos PRESS   = DRUM.east(5), VAT = DRUM.east(10), ARMS = DRUM.east(15), SECOND = DRUM.east(20), KILN = DRUM.east(25);
    private static final int      ORGAN_H = 232, LINE_H = 236;
    private static final int      SENT    = 40;
    private static final int      MADE    = 6000;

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
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("tp @a 0.5 " + Y + " 0.5 180 0");
                hideGui(context, false);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                recipes(server);
                written(context, server);
                writtenOff(context, server);
                bare(context, server);
                fed(context, server);
                givenBack(context, server);
                pages(context);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void recipes(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var name : List.of("altar/score_drum", "altar/frame_press", "altar/blood_vat", "altar/armoury", "altar/grafting_arms", "altar/quickening_kiln", "hook_rail"))
                expect(minecraft.getRecipeManager().getRecipes().stream().anyMatch(recipe -> recipe.id().identifier().equals(id(name))), "There should be a recipe " + name);
        });
    }

    // The score -------------------------------------------------------------------------------------------------------

    private static void written(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var research : List.of("maker_of_life", "sinew_and_joint", "tooth_and_talon"))
                knowledge(minecraft).grant(id(research));
        });
        server.runCommand("execute as @a at @a run voidheart abomination organ 1");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            var bare = new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.GUARDIAN, 7, null, BodyShape.BEAST);
            organ.setItem(AmalgamationOrganTile.FRAME, MakingIngredients.frame(bare));
            organ.setItem(AmalgamationOrganTile.REAGENT, MakingIngredients.reagent(bare, AbominationPart.CLAWS));
        });
        openOrgan(context, server);
        for (int turn = 0; turn < Calling.values().length; turn++)
        {
            expect(context.computeOnClient(minecraft -> organMenu(minecraft).laidDesign().calling()) != Calling.SOLDIER, "Nobody should be offered a soldier before studying its making");
            organButton(context, AmalgamationOrganTile.BUTTON_CALLING);
        }

        server.runOnServer(minecraft -> knowledge(minecraft).grant(id("abomination_factory")));
        context.waitTicks(5);
        for (int turn = 0; turn < Calling.values().length && !context.computeOnClient(minecraft -> organMenu(minecraft).writing()); turn++)
            organButton(context, AmalgamationOrganTile.BUTTON_CALLING);
        expectClient(context, "The calling should come round to Soldier", minecraft -> organMenu(minecraft).writing());
        expectClient(context, "With no leather it should refuse for that alone", minecraft -> organMenu(minecraft).refusals() == AmalgamationOrganTile.REFUSE_NO_LEATHER);
        hover(context, onPanel(context, ORGAN_H, 214, 127));
        context.takeScreenshot("supply-organ-no-leather");

        server.runOnServer(minecraft -> player(minecraft).getInventory().add(new ItemStack(Items.LEATHER, 3)));
        waitForClient(context, SENT, "Leather in hand, it should be ready", minecraft -> organMenu(minecraft).refusals() == 0);
        hover(context, onPanel(context, ORGAN_H, 214, 127));
        context.takeScreenshot("supply-organ-write");
        click(context, onPanel(context, ORGAN_H, 214, 127));
        waitFor(context, server, SENT, "A score should be written", minecraft -> scores(minecraft) == 1);
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            var score = design(minecraft);
            expect(score.calling() == Calling.SOLDIER && score.size() == FrameSize.SMALL && score.parts().equals(List.of(AbominationPart.CLAWS)), "It should be the body laid: " + score);
            expect(player(minecraft).getInventory().countItem(Items.LEATHER) == 2, "One leather should be spent");
            expect(!organ.getItem(AmalgamationOrganTile.FRAME).isEmpty() && !organ.getItem(AmalgamationOrganTile.REAGENT).isEmpty(), "What was laid should only be read");
            expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "Writing should draw no blood");
        });
        closeScreen(context);
    }

    /** Off the Kept list, then off the Legacy one once it has died. */
    private static void writtenOff(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        server.runCommand("execute as @a at @a positioned 0.5 " + Y + " 6.5 run voidheart abomination spawn medium flesh horns guardian");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var body = minecraft.overworld().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.voxelindustry.voidheart.common.content.abomination.Abomination.class),
                    found -> true).getFirst();
            body.setCustomName(Component.literal("Mote"));
            player(minecraft).getInventory().add(new ItemStack(Items.LEATHER, 2));
        });
        context.waitTicks(110);
        openOrgan(context, server);
        click(context, onPanel(context, ORGAN_H, 223, 11));
        waitForClient(context, SENT, "The Kept list should be shown", minecraft -> organMenu(minecraft).rosterShown());
        hover(context, onPanel(context, ORGAN_H, 139, 54));
        context.takeScreenshot("supply-organ-kept");
        click(context, onPanel(context, ORGAN_H, 139, 54));
        waitFor(context, server, SENT, "The one kept should be written out", minecraft -> scores(minecraft) == 1);
        server.runOnServer(minecraft ->
        {
            var stack = score(minecraft);
            expect(stack.getHoverName().getString().equals("Mote"), "Its score should keep its name, not " + stack.getHoverName().getString());
            expect(design(minecraft).parts().equals(List.of(AbominationPart.HORNS)) && design(minecraft).calling() == Calling.SOLDIER, "And its body");
            stack.shrink(1);
        });
        closeScreen(context);
        server.runCommand("kill @e[type=!player,type=!item]");
        context.waitTicks(30);
        openOrgan(context, server);
        click(context, onPanel(context, ORGAN_H, 181, 11));
        waitForClient(context, SENT, "The Legacy list should hold the one lost", minecraft -> organMenu(minecraft).legacyShown() && organMenu(minecraft).getLegacy().size() == 1);
        hover(context, onPanel(context, ORGAN_H, 165, 28));
        context.takeScreenshot("supply-organ-legacy");
        click(context, onPanel(context, ORGAN_H, 165, 28));
        waitFor(context, server, SENT, "The one lost should be written out", minecraft -> scores(minecraft) == 1);
        server.runOnServer(minecraft -> expect(player(minecraft).getInventory().countItem(Items.LEATHER) == 0, "Each should have cost its leather"));
        closeScreen(context);
    }

    // The line --------------------------------------------------------------------------------------------------------

    /** A line with nothing in it, then with its mould hung through its screen, says at each step what is missing. */
    private static void bare(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        server.runCommand("fill 28 " + FLAT_GROUND + " -14 70 " + FLAT_GROUND + " 6 minecraft:polished_deepslate");
        server.runCommand("tp @a 47.5 " + Y + " 0.5 180 0");
        context.waitTicks(20);
        server.runCommand("execute as @a at @s run voidheart conquest line lay small flesh claws beast supplied");
        waitFor(context, server, 100, "The line should be walked", minecraft -> drum(minecraft).path().stops().size() == 5);
        openLine(context, server, ARMS);
        expectClient(context, "The station used should be the one shown", minecraft -> lineMenu(minecraft).station() == Station.ARMS && lineMenu(minecraft).chosen() == 3);
        expectClient(context, "The score should say it has no culture", minecraft -> trouble(minecraft).equals("No Void Clot in a vat to grow its blood from"));
        lineShot(context, "supply-line-bare", 14 + 9, 22 + 8);
        server.runOnServer(minecraft -> station(minecraft, VAT).give(new ItemStack(AbominationContent.VOID_CLOT), null));
        waitForClient(context, SENT, "And with one, that it has no mould", minecraft -> trouble(minecraft).equals("No Severed Chela on a rack after the vat"));

        server.runOnServer(minecraft ->
        {
            var pack = player(minecraft).getInventory();
            pack.setItem(9, MakingIngredients.reagent(design(minecraft, DRUM), AbominationPart.CLAWS).copyWithCount(2));
            pack.setItem(10, new ItemStack(Items.STICK));
        });
        context.waitTicks(5);
        hover(context, onPanel(context, LINE_H, 43 + 8, 153 + 8));
        context.takeScreenshot("supply-line-trouble");
        context.runOnClient(minecraft -> minecraft.gameMode.handleContainerInput(minecraft.player.containerMenu.containerId, minecraft.player.containerMenu.slots.stream()
                .filter(slot -> slot.getItem().is(AbominationContent.SEVERED_CHELA)).findFirst().orElseThrow().index, 0, ContainerInput.QUICK_MOVE, minecraft.player));
        waitFor(context, server, SENT, "Its mould should hang on the rack", minecraft -> station(minecraft, ARMS).countItem(AbominationContent.SEVERED_CHELA) == 1);
        server.runOnServer(minecraft -> expect(player(minecraft).getInventory().getItem(9).getCount() == 1, "And no second of it"));
        waitForClient(context, SENT, "The score should have no trouble left", minecraft -> trouble(minecraft).isEmpty());
        lineShot(context, "supply-line-moulded", 14 + 8, 101 + 8);
        choose(context, 1);
        expectClient(context, "The press should be shown", minecraft -> lineMenu(minecraft).station() == Station.PRESS);
        expectClient(context, "And want its flesh", minecraft -> stop(minecraft, 1).lack().orElseThrow().getString().equals("Lacks 4 Rotten Flesh"));
        lineShot(context, "supply-line-press", 14 + 8, 101 + 8);
        choose(context, 5);
        waitForClient(context, SENT, "The kiln should want energy or essence", minecraft -> lineMenu(minecraft).station() == Station.KILN && stop(minecraft, 5).lack().isPresent());
        lineShot(context, "supply-line-kiln", 0, 0);
        for (int[] size : new int[][] { { 854, 480, 2 }, { 1920, 1080, 4 }, { 1920, 1080, 3 } })
        {
            resize(context, size[0], size[1], size[2]);
            choose(context, 3);
            lineShot(context, "supply-line-" + size[0] + "-" + size[2], 0, 0);
        }
        resize(context, 1280, 720, 2);
        closeScreen(context);
        // Its culture is to come by the Officiant, as the rest will
        server.runOnServer(minecraft -> station(minecraft, VAT).clearContent());
    }

    /** Everything one soldier takes, each thing brought another way, and not a scrap for a second. */
    private static void fed(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            var design = design(minecraft, DRUM);
            for (var foot : new BlockPos[] { PRESS, VAT, ARMS, KILN })
            {
                var type = StationStock.essence(station(minecraft, foot).station(), design);
                var relay = foot.north(2);
                level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
                level.setBlockAndUpdate(relay.north(2), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
                ((RavenousStorageTile) level.getBlockEntity(relay.north(2))).receive(type, 4_000);
            }
            level.setBlockAndUpdate(PRESS.offset(0, 1, 2), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH));
            var hopper = (HopperBlockEntity) level.getBlockEntity(PRESS.offset(0, 1, 2));
            hopper.setItem(0, new ItemStack(Items.STICK, 2));
            hopper.setItem(1, new ItemStack(Items.ROTTEN_FLESH, 4));

            level.setBlockAndUpdate(KILN.below(), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(VAT.below(2), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(VAT.below(), WorksContent.OFFICIANT.defaultBlockState());
            var pockets = VoidPocketState.getVoidPocketState(level);
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            pockets.createPocket(voidLevel, owner);
            var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
            voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
            ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE)));
            ((OfficiantTile) level.getBlockEntity(VAT.below())).setOwner(owner);
            PocketHoard.get(minecraft).of(owner).insert(ItemVariant.of(Items.ROTTEN_FLESH), 2);
            PocketHoard.get(minecraft).of(owner).insert(ItemVariant.of(AbominationContent.VOID_CLOT), 3);
        });
        aimFrom(context, server, VAT.getX() + 0.5, Y + 4, VAT.getZ() - 7.5, VAT.getX() + 0.5, Y + 1, VAT.getZ() + 0.5);
        context.waitTicks(40);
        context.takeScreenshot("supply-feeding");

        waitFor(context, server, 400, "The Officiant should lay a culture and flesh in the vat", minecraft -> station(minecraft, VAT).countItem(AbominationContent.VOID_CLOT) == 1);
        openLine(context, server, PRESS);
        waitForClient(context, MADE, "The press should work", minecraft -> stop(minecraft, 1).worked() > 8);
        lineShot(context, "supply-line-pressing", 0, 0);
        waitForClient(context, MADE, "The arms should work", minecraft -> stop(minecraft, 3).worked() > 6);
        choose(context, 3);
        lineShot(context, "supply-line-sewing", 0, 0);
        waitForClient(context, MADE, "The kiln should fire", minecraft -> stop(minecraft, 5).worked() > 12);
        choose(context, 5);
        lineShot(context, "supply-line-firing", 0, 0);
        closeScreen(context);
        waitFor(context, server, MADE, "A soldier should come out and stand in its place", minecraft -> soldiers(minecraft).stream()
                .anyMatch(soldier -> soldier.phase() == Soldier.Phase.RANKED));
        context.waitTicks(400);
        server.runOnServer(minecraft ->
        {
            expect(soldiers(minecraft).size() == 1, "One soldier's worth should make one, not " + soldiers(minecraft).size());
            expect(station(minecraft, PRESS).isEmpty() && station(minecraft, VAT).countItem(Items.ROTTEN_FLESH) == 0, "All the flesh should be used up");
            expect(station(minecraft, VAT).countItem(AbominationContent.VOID_CLOT) == 1 && PocketHoard.get(minecraft).of(player(minecraft).getUUID())
                    .count(ItemVariant.of(AbominationContent.VOID_CLOT)) == 2, "One clot should be kept for good, and no second taken");
            expect(((HopperBlockEntity) minecraft.overworld().getBlockEntity(PRESS.offset(0, 1, 2))).countItem(Items.STICK) == 2, "The hopper should keep what the line has no use for");
            expect(station(minecraft, ARMS).countItem(AbominationContent.SEVERED_CHELA) == 1, "The mould should still hang");
            expect(drum(minecraft).run().bodies().size() == 2, "The next should wait in the press and one behind it, not " + drum(minecraft).run().bodies());
            expect(((KilnTile) station(minecraft, KILN)).charge() == ((KilnTile) station(minecraft, KILN)).room(), "The kiln should be full again");
        });
        hideGui(context, false);
        aimFrom(context, server, PRESS.getX() + 0.5, Y, PRESS.getZ() + 4.5, PRESS.getX() - 0.5, Y + 0.5, PRESS.getZ() + 1.4);
        context.waitTicks(60);
        context.takeScreenshot("supply-jade-press");
        aimFrom(context, server, KILN.getX() + 0.5, Y, KILN.getZ() + 4.5, KILN.getX() + 0.5, Y + 0.5, KILN.getZ() + 1.4);
        context.waitTicks(60);
        context.takeScreenshot("supply-jade-kiln");
    }

    /** A station broken gives back whatever lay in it, and the drum its scores. */
    private static void givenBack(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            for (var foot : new BlockPos[] { DRUM, VAT, ARMS })
                minecraft.overworld().destroyBlock(foot.above(), false);
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(VAT).inflate(16)).stream().map(ItemEntity::getItem).toList();
            for (var item : List.of(ConquestContent.SOLDIER_SCORE, AbominationContent.VOID_CLOT, AbominationContent.SEVERED_CHELA))
                expect(dropped.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum() == 1, "One " + item + " should be given back, of " + dropped);
        });
    }

    /** Every station's page as the research gives it, from the key that reads a thing. */
    private static void pages(ClientGameTestContext context)
    {
        waitForClient(context, SENT * 2, "The item pages' recipes should come with joining", client -> !ResearchScreen.recipeSheets.isEmpty());
        for (var name : List.of("score_drum", "frame_press", "blood_vat", "armoury", "grafting_arms", "quickening_kiln", "hook_rail"))
        {
            context.runOnClient(client -> ResearchScreen.read(id(name)));
            waitForClient(context, SENT, "The page of " + name + " should open", client -> client.gui.screen() instanceof ResearchScreen screen && id(name).equals(screen.pageItem()));
            context.waitTicks(4);
            context.takeScreenshot("supply-page-" + name);
            // A page is only opened from the world
            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
            context.waitTicks(2);
        }
    }

    // Screens ---------------------------------------------------------------------------------------------------------

    private static void openOrgan(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 0.5, Y, -1.5, 0.5, Y + 0.5, CONSOLE.getZ() + 0.5, 3);
        rightClick(context);
        waitForClient(context, SENT, "The organ's screen should open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
    }

    private static void openLine(ClientGameTestContext context, TestServerContext server, BlockPos foot)
    {
        aimFrom(context, server, foot.getX() + 0.5, Y, foot.getZ() + 4, foot.getX() - 0.6, Y + 0.4, foot.getZ() + 1.4, 3);
        rightClick(context);
        waitForClient(context, SENT, "The line's screen should open", minecraft -> minecraft.gui.screen() instanceof LineScreen && !lineMenu(minecraft).sight().stops().isEmpty());
        context.waitTicks(4);
    }

    private static void closeScreen(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(4);
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
    }

    private static void lineShot(ClientGameTestContext context, String name, int x, int y)
    {
        hover(context, onPanel(context, LINE_H, x, y));
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(name);
    }

    /** Presses the plate of a line's stop, the ones of a line of six all being in sight. */
    private static void choose(ClientGameTestContext context, int stop)
    {
        int stops = 6, apart = (220 - 20) / (stops - 1);
        apart = Math.min(38, apart);
        click(context, onPanel(context, LINE_H, 14 + (200 - apart * (stops - 1)) / 2 + stop * apart + 10, 77));
        waitForClient(context, SENT, "Stop " + stop + " should be chosen", minecraft -> lineMenu(minecraft).chosen() == stop);
        context.waitTicks(4);
    }

    private static int[] onPanel(ClientGameTestContext context, int height, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 248) / 2 + x,
                (minecraft.getWindow().getGuiScaledHeight() - height) / 2 + y });
    }

    private static void organButton(ClientGameTestContext context, int button)
    {
        context.runOnClient(minecraft -> minecraft.gameMode.handleInventoryButtonClick(minecraft.player.containerMenu.containerId, button));
        context.waitTicks(4);
    }

    private static AmalgamationOrganMenu organMenu(Minecraft minecraft)
    {
        return (AmalgamationOrganMenu) minecraft.player.containerMenu;
    }

    private static LineMenu lineMenu(Minecraft minecraft)
    {
        return (LineMenu) minecraft.player.containerMenu;
    }

    private static String trouble(Minecraft minecraft)
    {
        return lineMenu(minecraft).sight().troubles().getFirst().getString();
    }

    private static LineSight.Stop stop(Minecraft minecraft, int stop)
    {
        return lineMenu(minecraft).sight().stops().get(stop);
    }

    // World -----------------------------------------------------------------------------------------------------------

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        return (AmalgamationOrganTile) minecraft.overworld().getBlockEntity(CONSOLE);
    }

    private static ScoreDrumTile drum(MinecraftServer minecraft)
    {
        return (ScoreDrumTile) minecraft.overworld().getBlockEntity(DRUM);
    }

    private static StationTile station(MinecraftServer minecraft, BlockPos foot)
    {
        return (StationTile) minecraft.overworld().getBlockEntity(foot);
    }

    private static AbominationDesign design(MinecraftServer minecraft, BlockPos drum)
    {
        return ((ScoreDrumTile) minecraft.overworld().getBlockEntity(drum)).scores().getFirst();
    }

    private static List<? extends Soldier> soldiers(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(FactoryContent.SOLDIER, soldier -> true);
    }

    private static ItemStack score(MinecraftServer minecraft)
    {
        var pack = player(minecraft).getInventory();
        for (int slot = 0; slot < pack.getContainerSize(); slot++)
            if (pack.getItem(slot).is(ConquestContent.SOLDIER_SCORE))
                return pack.getItem(slot);
        return ItemStack.EMPTY;
    }

    private static AbominationDesign design(MinecraftServer minecraft)
    {
        return SoldierScoreItem.written(score(minecraft));
    }

    private static int scores(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().countItem(ConquestContent.SOLDIER_SCORE);
    }
}
