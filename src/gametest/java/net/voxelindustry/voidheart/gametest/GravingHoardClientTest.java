package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.PocketReserve;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Graving Table bound to its placer's hoard: with empty tanks and nothing carried, the owner's glyphs are paid from the pocket's essence reserve and the
 * hoard's ink and shards, while at a table someone else placed the same glyph is refused.
 */
public class GravingHoardClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y = -60;
    private static final BlockPos TABLE    = new BlockPos(0, GROUND_Y, 2);
    private static final int      RESERVE  = 600;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("tp @a 0.5 " + (GROUND_Y + 1) + " 0.5 0 30");
                for (var glyph : new String[] { "fiery", "touch", "searing" })
                    server.runCommand("execute as @p run voidheart rune learn " + glyph);
                server.runOnServer(minecraft ->
                {
                    knowledge(minecraft).attune(1);
                    VoidPocketState.getVoidPocketState(minecraft.overworld()).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player(minecraft).getUUID());
                    var hoard = hoard(minecraft);
                    hoard.setCoffer(BlockPos.ZERO, 64);
                    hoard.insert(ItemVariant.of(RuneContent.GRAVING_INK), 3);
                    hoard.insert(ItemVariant.of(CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.SEARING)), 2);
                    hoard.reserve().addSlot(new PocketReserve.SlotId(0, 0), EssenceRegistry.FIERY, 1_000, 0);
                    hoard.insertEssence(EssenceRegistry.FIERY, RESERVE);

                    minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
                    table(minecraft).setOwner(player(minecraft).getUUID());
                    table(minecraft).work().setItem(0, new ItemStack(RuneContent.LESSER_SLATE));
                });
                context.waitTicks(10);

                server.runOnServer(minecraft -> GravingTableBlock.open(player(minecraft), TABLE));
                waitForClient(context, 40, "The Graving Table's screen should open", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
                context.waitTicks(5);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().linked()), "The owner's screen should show the hoard");

                press(server, Glyph.FIERY, 0, 0);
                press(server, Glyph.TOUCH, 2, 0);
                press(server, Glyph.SEARING, 0, 1);
                server.runOnServer(minecraft ->
                {
                    var rune = menu(minecraft).workStack().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER));
                    expect(rune.has(Glyph.FIERY) && rune.has(Glyph.TOUCH) && rune.has(Glyph.SEARING), "All three glyphs should be paid from the hoard, got " + rune);
                    var hoard = hoard(minecraft);
                    expect(hoard.reserve().amountOf(EssenceRegistry.FIERY) == RESERVE - RuneBalance.ELEMENT_ESSENCE, "Fiery should come from the pocket's reserve");
                    expect(hoard.count(ItemVariant.of(RuneContent.GRAVING_INK)) == 2, "Touch should take one ink from the hoard");
                    expect(hoard.count(ItemVariant.of(CrystalBundles.shards(CrystalKind.AZURIUM, 1, CrystalHabit.SEARING))) == 1,
                            "Searing should take one Searing shard from the hoard");
                });
                waitForClient(context, 40, "The client should see the glyphs paid from the hoard",
                        minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().rune().placements().size() == 3);
                context.takeScreenshot("graving-hoard");

                // With room, the hoard's slab stands beside the table: its ink, a plate for each crystal-backed temper, three to a row of four, and the reserve
                resize(context, 1600, 900, 2);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).hoardShown()), "This window should leave room for the hoard's slab");
                context.takeScreenshot("graving-hoard-slab");
                resize(context, 854, 480, 2);

                // Without room for the hoard's slab, its label lists what the hoard holds
                expect(context.computeOnClient(minecraft -> !((GravingScreen) minecraft.gui.screen()).hoardShown()), "This window should leave no room for the hoard's slab");
                double guiScale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
                int[] label = context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).hoardLabelCenter());
                context.getInput().setCursorPos(label[0] * guiScale, label[1] * guiScale);
                context.waitTicks(2);
                context.takeScreenshot("graving-hoard-card");
                context.getInput().setCursorPos(0, 0);
                context.waitTicks(2);

                // Under the hoard the Foresight has less room, and a bare Lesser slate that an armor piece or the body may take shows as either
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseen() != null), "The rune should be foreseen under the hoard");
                server.runOnServer(minecraft ->
                {
                    var slate = new ItemStack(RuneContent.LESSER_SLATE);
                    slate.set(VoidHeartDataComponents.RUNE, RunePacking.pack(List.of(Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND), RuneCarrier.ARMOR, SlateSize.LESSER,
                            RuneCarrier.ARMOR.largest()));
                    table(minecraft).work().setItem(0, slate);
                });
                waitForClient(context, 40, "The client should see the slate woken by a wound", minecraft ->
                {
                    var rune = ((GravingScreen) minecraft.gui.screen()).getMenu().rune();
                    return rune != null && rune.has(Glyph.WOUND);
                });
                context.waitTicks(3);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseenCarrier() == RuneCarrier.ARMOR),
                        "A bare slate woken by a wound should first be foreseen on armor");
                expect(context.computeOnClient(minecraft -> userWearsChest((GravingScreen) minecraft.gui.screen())), "The film's player should wear the armor piece");
                context.takeScreenshot("graving-hoard-armor");
                click(context, context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foresightToggleCenter(1)));
                context.waitTicks(3);
                expect(context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).foreseenCarrier() == RuneCarrier.BODY),
                        "The toggle should show the slate as a Graven Mark");
                expect(context.computeOnClient(minecraft -> !userWearsChest((GravingScreen) minecraft.gui.screen())),
                        "The film's player should wear no armor once the slate is shown as a mark");
                context.takeScreenshot("graving-hoard-mark");

                // At a table someone else placed, the hoard is out of reach
                server.runOnServer(minecraft ->
                {
                    player(minecraft).closeContainer();
                    table(minecraft).setOwner(UUID.randomUUID());
                    table(minecraft).work().setItem(0, new ItemStack(RuneContent.LESSER_SLATE));
                    GravingTableBlock.open(player(minecraft), TABLE);
                });
                context.waitTicks(5);
                press(server, Glyph.FIERY, 0, 0);
                server.runOnServer(minecraft ->
                {
                    expect(!menu(minecraft).linked(), "Someone else's table should not reach this player's hoard");
                    expect(menu(minecraft).workStack().getOrDefault(VoidHeartDataComponents.RUNE, Rune.blank(SlateSize.LESSER)).isEmpty(),
                            "Without the hoard, a glyph nothing pays for should be refused");
                    expect(hoard(minecraft).reserve().amountOf(EssenceRegistry.FIERY) == RESERVE - RuneBalance.ELEMENT_ESSENCE, "The reserve should be untouched");
                });

                // At the player's own table, a pocket with no coffer, nothing kept and no vessel shows no hoard panel
                server.runOnServer(minecraft ->
                {
                    player(minecraft).closeContainer();
                    var hoard = hoard(minecraft);
                    hoard.clear();
                    hoard.setCoffer(BlockPos.ZERO, 0);
                    hoard.removeVessel(new PocketReserve.SlotId(0, 0));
                    table(minecraft).setOwner(player(minecraft).getUUID());
                    GravingTableBlock.open(player(minecraft), TABLE);
                });
                waitForClient(context, 40, "The Graving Table's screen should open again", minecraft -> minecraft.gui.screen() instanceof GravingScreen);
                context.waitTicks(5);
                expect(!context.computeOnClient(minecraft -> ((GravingScreen) minecraft.gui.screen()).getMenu().linked()),
                        "A pocket without a hoard should show no hoard panel");
                context.takeScreenshot("graving-hoard-none");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void press(TestServerContext server, Glyph glyph, int x, int y)
    {
        server.runOnServer(minecraft -> menu(minecraft).clickMenuButton(player(minecraft), GravingMenu.placeButton(glyph, x, y, 0)));
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }

    private static GravingTableTile table(MinecraftServer minecraft)
    {
        return (GravingTableTile) minecraft.overworld().getBlockEntity(TABLE);
    }

    private static GravingMenu menu(MinecraftServer minecraft)
    {
        return (GravingMenu) player(minecraft).containerMenu;
    }

    /** Whether the film's player stand-in wears something on its chest, as the armor reading dresses it and the mark's does not. */
    private static boolean userWearsChest(GravingScreen screen)
    {
        var scene = screen.foreseen();
        expect(scene != null, "The slate should be foreseen");
        return scene.cues().stream().anyMatch(cue -> cue instanceof Scene.Creature creature && creature.type() == EntityTypes.PLAYER
                                                     && !creature.gear().getOrDefault(EquipmentSlot.CHEST, ItemStack.EMPTY).isEmpty());
    }
}
