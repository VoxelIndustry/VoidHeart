package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.essenceForAltar;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.id;
import static net.voxelindustry.voidheart.gametest.GameTestKit.knowledge;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * Orichalcum. The forge's recipe fuses one ingot of each sin metal and a tide glass into Vicious Orichalcum, its six items on six pillars. The altar
 * raises a Vicious ingot into Ascended Orichalcum around one of each coalesced essence, and leaves each pillar that held one with an empty Boundless
 * Vessel. Captures show the vessels left on the pillars with the ingot on the altar, and both ingots in hand and in the inventory.
 */
public class OrichalcumClientTest implements FabricClientGameTest
{
    private static final int            FEET    = -60;
    private static final BlockPos       ALTAR   = new BlockPos(0, FEET, 30);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    private static final List<VesselFill> ESSENCES = List.of(VesselFill.STILLNESS, VesselFill.FIERY, VesselFill.SUFFERING, VesselFill.CONTRAVOID,
            VesselFill.VOID, VesselFill.OFFERING);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("tp @a " + ALTAR.getX() + ".5 " + FEET + " " + (ALTAR.getZ() - 6) + ".5");
            context.waitTicks(5);

            forgeRecipe(server);
            altarRite(context, server);
            showItems(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    private static void forgeRecipe(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var recipe = VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipe(id("shatterforge/vicious_orichalcum_ingot")).orElseThrow(
                    () -> new AssertionError("No forge recipe makes Vicious Orichalcum"));
            var inputs = recipe.ingredients().stream().map(stack -> stack.getItem()).toList();
            var expected = List.of(VoidHeartItems.ARROGANT_IRON_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                    VoidHeartItems.LISTLESS_LEAD_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, ShoresContent.TIDE_GLASS.asItem());
            expect(inputs.size() == 6 && inputs.containsAll(expected), "The forge should fuse the five sin ingots and a tide glass, takes " + inputs);
            expect(recipe.ingredients().stream().allMatch(stack -> stack.getCount() == 1), "The forge should take one of each");
            expect(recipe.getAspects().equals(Map.of(EssenceRegistry.FIERY, 6, EssenceRegistry.STILLNESS, 6, EssenceRegistry.VOID, 4)),
                    "The forge's beam should carry six Fiery, six Stillness and four Void, carries " + recipe.getAspects());
        });
    }

    private static void altarRite(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            for (var offset : PILLARS)
                level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
            Knowledge.lockOf(minecraft.registryAccess(), id("altar/ascended_orichalcum_ingot")).ifPresent(knowledge(minecraft)::grant);
            var rite = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/ascended_orichalcum_ingot")).orElseThrow();
            expect(rite.getAspects().equals(Map.of(EssenceRegistry.OFFERING, 8_000)), "The rite should drink 8000 Offering, drinks " + rite.getAspects());
            essenceForAltar(level, ALTAR, EssenceRegistry.OFFERING);
        });
        // Relays look for what to link every two seconds
        context.waitTicks(50);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (int index = 0; index < ESSENCES.size(); index++)
                pillar(level, index).setStack(new ItemStack(CoalescenceContent.coalesced(ESSENCES.get(index))));
            altar(minecraft).setStack(player(minecraft), new ItemStack(VoidHeartItems.VICIOUS_ORICHALCUM_INGOT));
            expect(altar(minecraft).isCrafting(), "The altar did not start Ascended Orichalcum around a Vicious ingot");
        });
        waitFor(context, server, 3000, "The rite never finished", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(altar(minecraft).getStack().is(VoidHeartItems.ASCENDED_ORICHALCUM_INGOT), "The altar made " + altar(minecraft).getStack());
            for (int index = 0; index < PILLARS.size(); index++)
            {
                var left = pillar(level, index).getStack();
                if (index < ESSENCES.size())
                    expect(left.is(CoalescenceContent.BOUNDLESS_VESSEL.asItem()) && left.getCount() == 1,
                            "The pillar that held " + ESSENCES.get(index).getSerializedName() + " should hold an empty vessel, holds " + left);
                else
                    expect(left.isEmpty(), "A pillar that held nothing should hold nothing, holds " + left);
            }
        });

        hideGui(context, true);
        aimFrom(context, server, ALTAR.getX() + 0.5, FEET + 2.5, ALTAR.getZ() - 5.5, ALTAR.getX() + 0.5, FEET + 1, ALTAR.getZ() + 0.5, 3);
        context.takeScreenshot("orichalcum-ascended-on-altar");
        hideGui(context, false);
    }

    private static void showItems(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.clearContent();
            inventory.setItem(0, new ItemStack(VoidHeartItems.VICIOUS_ORICHALCUM_INGOT));
            inventory.setItem(1, new ItemStack(VoidHeartItems.ASCENDED_ORICHALCUM_INGOT));
            inventory.setSelectedSlot(0);
        });
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        aimFrom(context, server, ALTAR.getX() + 0.5, FEET, ALTAR.getZ() - 8, ALTAR.getX() + 0.5, FEET + 1, ALTAR.getZ() - 12, 3);
        context.waitTicks(10);
        context.takeScreenshot("orichalcum-vicious-in-hand");
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(1));
        context.waitTicks(10);
        context.takeScreenshot("orichalcum-ascended-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("orichalcum-inventory");
        context.setScreen(() -> null);
    }

    private static VoidPillarTile pillar(ServerLevel level, int index)
    {
        return (VoidPillarTile) level.getBlockEntity(ALTAR.offset(PILLARS.get(index)));
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }
}
