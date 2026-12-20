package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.StationKind;
import net.voxelindustry.voidheart.common.content.works.WorksCatalogues;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Officiant under a smithing table raises netherite to Chthonian from the hoard. The Reckoning offers the plain upgrade and one for the enchanted,
 * named chestplate the hoard holds; ordered, the chestplate comes back Chthonian keeping its enchantment and name, the template and plate spent.
 */
public class OfficiantSmithingClientTest implements FabricClientGameTest
{
    private static final int      GROUND_Y = -60;
    private static final BlockPos HAND     = new BlockPos(0, GROUND_Y, 0);
    private static final BlockPos TABLE    = HAND.above();
    private static final String   NAME     = "Ward of the Deep";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamemode creative @a");
            server.runOnServer(OfficiantSmithingClientTest::build);
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            var chthonian = ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.CHESTPLATE);
            server.runOnServer(minecraft ->
            {
                var owner = player(minecraft).getUUID();
                var officiant = (OfficiantTile) minecraft.overworld().getBlockEntity(HAND);
                expect(officiant.stationKind() == StationKind.SMITHING, "An Officiant under a smithing table should serve it, serves " + officiant.stationKind());

                var hoard = hoard(minecraft);
                expect(WorksCatalogues.of(minecraft, owner, hoard).outputs().stream().noneMatch(item -> item.getItem() == chthonian),
                        "Before its research the upgrade should not be offered");
                knowledge(minecraft).grant(id("chthonian_armor"));

                hoard.insert(ItemVariant.of(ChthonianContent.CHTHONIAN_UPGRADE_SMITHING_TEMPLATE), 2);
                hoard.insert(ItemVariant.of(ChthonianContent.CHTHONIAN_PLATE), 2);
                hoard.insert(ItemVariant.of(dressed(minecraft)), 1);

                var outputs = WorksCatalogues.of(minecraft, owner, hoard).outputs();
                expect(outputs.contains(ItemVariant.of(chthonian)), "The plain upgrade should be offered, offered " + outputs);
                var raised = outputs.stream().filter(item -> item.getItem() == chthonian && item.getComponents().get(DataComponents.CUSTOM_NAME) != null)
                        .findFirst().orElseThrow(() -> new AssertionError("The held chestplate's upgrade should be offered, offered " + outputs));

                var ordered = WorksContent.order(minecraft, owner, raised, 1).plan();
                expect(ordered.isComplete(), "The upgrade planned " + ordered.tasks() + ", lacking " + ordered.lacking());
            });

            aimFrom(context, server, 0.5, GROUND_Y + 1, -2.5, 0.5, TABLE.getY() + 0.6, 0.5, 4);
            waitFor(context, server, 600, "The Officiant never raised the chestplate", minecraft -> raised(minecraft) != null);
            context.takeScreenshot("officiant-smithing");
            waitFor(context, server, 100, "The order is still queued", minecraft -> WorksState.get(minecraft).of(player(minecraft).getUUID()).jobs().isEmpty());

            server.runOnServer(minecraft ->
            {
                var made = raised(minecraft);
                var protection = made.getEnchantments().keySet().stream().filter(enchantment -> enchantment.is(Enchantments.PROTECTION)).findFirst();
                expect(protection.isPresent() && made.getEnchantments().getLevel(protection.get()) == 4, "The upgrade should keep Protection IV, has "
                        + made.getEnchantments());
                var hoard = hoard(minecraft);
                expect(hoard.view().keySet().stream().noneMatch(item -> item.getItem() == Items.NETHERITE_CHESTPLATE), "The netherite chestplate should be spent");
                expect(hoard.count(ItemVariant.of(ChthonianContent.CHTHONIAN_UPGRADE_SMITHING_TEMPLATE)) == 1, "One template should be spent, the hoard holds "
                        + hoard.count(ItemVariant.of(ChthonianContent.CHTHONIAN_UPGRADE_SMITHING_TEMPLATE)));
                expect(hoard.count(ItemVariant.of(ChthonianContent.CHTHONIAN_PLATE)) == 1, "One plate should be spent, the hoard holds "
                        + hoard.count(ItemVariant.of(ChthonianContent.CHTHONIAN_PLATE)));
            });
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    private static ItemStack dressed(MinecraftServer minecraft)
    {
        var stack = new ItemStack(Items.NETHERITE_CHESTPLATE);
        stack.enchant(minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION), 4);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(NAME));
        return stack;
    }

    /**
     * @return the named Chthonian chestplate the hoard holds, or null
     */
    private static ItemStack raised(MinecraftServer minecraft)
    {
        var chthonian = ChthonianContent.CHTHONIAN_ARMOR.get(ArmorType.CHESTPLATE);
        return hoard(minecraft).view().keySet().stream().map(ItemVariant::toStack)
                .filter(stack -> stack.is(chthonian) && NAME.equals(stack.getHoverName().getString())).findFirst().orElse(null);
    }

    private static void build(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var owner = player(minecraft).getUUID();
        level.setBlockAndUpdate(HAND.below(), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(HAND, WorksContent.OFFICIANT.defaultBlockState());
        ((OfficiantTile) level.getBlockEntity(HAND)).setOwner(owner);
        level.setBlockAndUpdate(TABLE, Blocks.SMITHING_TABLE.defaultBlockState());

        var pockets = VoidPocketState.getVoidPocketState(level);
        var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
        pockets.createPocket(voidLevel, owner);
        var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
        voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
        ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.RUBRUM, BundleSize.LARGE)));
    }

    private static PocketHoard.Hoard hoard(MinecraftServer minecraft)
    {
        return PocketHoard.get(minecraft).of(player(minecraft).getUUID());
    }
}
