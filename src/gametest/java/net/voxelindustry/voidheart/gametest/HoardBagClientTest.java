package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.screen.HoardScreen;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardMenu;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Hoard Bag: used in hand it opens its holder's hoard with no Fold near, the view closes once the bag leaves them, worn in its slot the bag key opens
 * it, standing in the Underway teaches its blueprint, and a Reckoning Bag opens the hoard as a Reckoning, in hand or worn, closing once only a plain bag
 * is left.
 */
public class HoardBagClientTest implements FabricClientGameTest
{
    private static final String SLOT = "legs/hoard_bag";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            server.runOnServer(minecraft ->
            {
                VoidPocketState.getVoidPocketState(minecraft.overworld())
                        .createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player(minecraft).getUUID());
                var hoard = PocketHoard.get(minecraft).of(player(minecraft).getUUID());
                hoard.setCoffer(player(minecraft).blockPosition(), 1000);
                hoard.insert(ItemVariant.of(Items.COBBLESTONE), 40);
            });

            checkUsedInHand(context, server);
            checkClosesWithoutBag(context, server);
            checkKeyWhenWorn(context, server);
            checkReckoningBag(context, server);
            checkUnderwayTeaches(context, server);
        }
    }

    private static void checkUsedInHand(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HoardContent.HOARD_BAG)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(HoardContent.HOARD_BAG), 40);
        context.takeScreenshot("hoard-bag-in-hand");
        context.getInput().pressKey(options -> options.keyUse);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen screen && screen.getMenu().getTotal() > 0, 40);
        expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu instanceof HoardMenu), "Using the bag should open the hoard on the server");
        context.takeScreenshot("hoard-bag-view");
    }

    private static void checkClosesWithoutBag(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        waitFor(context, server, 20, "The view should close once the bag leaves the player",
                minecraft -> !(player(minecraft).containerMenu instanceof HoardMenu));
        context.waitFor(minecraft -> !(minecraft.gui.screen() instanceof HoardScreen), 20);
    }

    private static void checkKeyWhenWorn(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitTicks(10);
        expect(context.computeOnClient(minecraft -> !(minecraft.gui.screen() instanceof HoardScreen)), "The bag key should do nothing without a worn bag");

        server.runOnServer(minecraft -> TrinketsApi.getAttachment(player(minecraft)).getInventory(SLOT).setItem(0, new ItemStack(HoardContent.HOARD_BAG)));
        context.waitFor(minecraft -> TrinketsApi.getAttachment(minecraft.player).getInventory(SLOT).getItem(0).is(HoardContent.HOARD_BAG), 40);

        // Creative swaps the inventory for its tabs, where trinket slots are not shown
        server.runCommand("gamemode survival @a");
        context.waitTicks(5);
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(3);
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        int legsX = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScaledWidth() / 2 - 88 + 16);
        int legsY = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScaledHeight() / 2 - 83 + 16 + 36);
        context.getInput().setCursorPos(legsX * scale, legsY * scale);
        context.waitTicks(3);
        context.takeScreenshot("hoard-bag-slot");
        context.setScreen(() -> null);
        server.runCommand("gamemode creative @a");
        context.waitTicks(5);

        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen, 40);
        expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu instanceof HoardMenu), "The bag key should open the hoard on the server");
        context.setScreen(() -> null);
        context.waitTicks(5);
    }

    private static void checkReckoningBag(ClientGameTestContext context, TestServerContext server)
    {
        // In hand, with the plain bag still worn, it opens as a Reckoning
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HoardContent.RECKONING_BAG)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(HoardContent.RECKONING_BAG), 40);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen screen && screen.getMenu().isWorks(), 40);
        expect(server.computeOnServer(minecraft -> player(minecraft).containerMenu instanceof HoardMenu menu && menu.session() != null),
                "The Reckoning Bag should open a Reckoning on the server");
        context.waitTicks(10);
        context.takeScreenshot("reckoning-bag-view");

        // Only the plain bag left, the Reckoning closes
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        waitFor(context, server, 20, "The Reckoning should close once only a plain bag is on the player",
                minecraft -> !(player(minecraft).containerMenu instanceof HoardMenu));
        context.waitFor(minecraft -> !(minecraft.gui.screen() instanceof HoardScreen), 20);

        // Worn in the bag's slot, the key opens it as a Reckoning
        server.runOnServer(minecraft -> TrinketsApi.getAttachment(player(minecraft)).getInventory(SLOT).setItem(0, new ItemStack(HoardContent.RECKONING_BAG)));
        context.waitFor(minecraft -> TrinketsApi.getAttachment(minecraft.player).getInventory(SLOT).getItem(0).is(HoardContent.RECKONING_BAG), 40);
        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof HoardScreen screen && screen.getMenu().isWorks(), 40);
        context.setScreen(() -> null);
        context.waitTicks(5);
    }

    private static void checkUnderwayTeaches(ClientGameTestContext context, TestServerContext server)
    {
        expect(!server.computeOnServer(minecraft -> KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).knowsBlueprint(Blueprints.HOARD_BAG)),
                "The bag's blueprint should be unknown before the Underway");
        server.runCommand("execute as @a run voidheart underway enter");
        waitFor(context, server, 400, "Standing in the Underway should teach the bag's blueprint",
                minecraft -> KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).knowsBlueprint(Blueprints.HOARD_BAG));

        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitTicks(10);
        expect(context.computeOnClient(minecraft -> !(minecraft.gui.screen() instanceof HoardScreen)), "The bag should not open the hoard in the Daedalus");
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " 0.5");
        context.waitTicks(20);
    }
}
