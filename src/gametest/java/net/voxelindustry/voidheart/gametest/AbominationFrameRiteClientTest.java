package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Every frame rite at a Void Altar: its pillars laid as the loaded recipe asks and its catalyst set, the altar drinks the form's essence and gives the
 * frame. None asks for a drop of a mob that is scarce, out of the way or only found in another dimension.
 */
public class AbominationFrameRiteClientTest implements FabricClientGameTest
{
    private static final BlockPos       ALTAR   = new BlockPos(0, FLAT_FEET, 8);
    private static final List<BlockPos> PILLARS = List.of(
            new BlockPos(-1, 0, 3), new BlockPos(1, 0, 3), new BlockPos(1, 0, -3), new BlockPos(-1, 0, -3),
            new BlockPos(3, 0, -1), new BlockPos(3, 0, 1), new BlockPos(-3, 0, -1), new BlockPos(-3, 0, 1));
    private static final Set<Item>      SCARCE  = Set.of(Items.RABBIT_HIDE, Items.RABBIT_FOOT, Items.ARMADILLO_SCUTE, Items.TURTLE_SCUTE,
            Items.SHULKER_SHELL, Items.PHANTOM_MEMBRANE, Items.GHAST_TEAR, Items.MAGMA_CREAM, Items.SLIME_BALL, Items.INK_SAC, Items.GLOW_INK_SAC,
            Items.COD, Items.SALMON, Items.PRISMARINE_SHARD, Items.PRISMARINE_CRYSTALS, Items.BLAZE_ROD, Items.NAUTILUS_SHELL, Items.BREEZE_ROD);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                level.setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
                for (var offset : PILLARS)
                    level.setBlockAndUpdate(ALTAR.offset(offset), VoidHeartBlocks.VOID_PILLAR.defaultBlockState());
                essenceForAltar(level, ALTAR, EssenceRegistry.SUFFERING, EssenceRegistry.STILLNESS, EssenceRegistry.FIERY, EssenceRegistry.VOID);
            });
            // Relays look for what to link every two seconds
            context.waitTicks(50);

            for (var size : FrameSize.values())
                for (var form : ownForms())
                    craft(context, server, size, form);
        }
    }

    private static void craft(ClientGameTestContext context, TestServerContext server, FrameSize size, FrameForm form)
    {
        var name = size.name().toLowerCase() + "_" + form.id().getPath() + "_frame";
        var frame = AbominationContent.frameItem(size, form);
        server.runOnServer(minecraft ->
        {
            var recipe = recipe(name);
            Knowledge.lockOf(minecraft.registryAccess(), recipe.getId()).ifPresent(knowledge(minecraft)::grant);
            var inputs = recipe.getRecipeInputs(ItemStack.class);
            expect(inputs.size() == PILLARS.size() + 1, name + " lays " + (inputs.size() - 1) + " pillars, expected " + PILLARS.size());
            for (int pillar = 0; pillar < PILLARS.size(); pillar++)
            {
                var laid = inputs.get(pillar + 1).getRaw().copy();
                expect(!SCARCE.contains(laid.getItem()), name + " asks for " + laid.getItem() + ", a scarce mob drop");
                ((VoidPillarTile) minecraft.overworld().getBlockEntity(ALTAR.offset(PILLARS.get(pillar)))).setStack(laid);
            }
            altar(minecraft).setStack(player(minecraft), inputs.getFirst().getRaw().copy());
            expect(altar(minecraft).isCrafting(), name + " did not start with its ingredients laid");
        });
        if (size == FrameSize.LARGE && form == FrameForm.FLESH)
        {
            aimFrom(context, server, ALTAR.getX() - 4.5, FLAT_FEET + 2.2, ALTAR.getZ() + 4.5, ALTAR.getX() + 0.5, FLAT_FEET + 0.8, ALTAR.getZ() + 0.5, 5);
            context.takeScreenshot("frame-rite-large-flesh");
        }

        waitFor(context, server, 3000, name + " never finished", minecraft -> !altar(minecraft).isCrafting());
        server.runOnServer(minecraft ->
        {
            var made = altar(minecraft).takeResult();
            expect(made.is(frame), name + " made " + made + ", expected " + frame);
        });
    }

    private static AltarRecipe recipe(String name)
    {
        return VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(id("altar/" + name)).orElseThrow(() -> new AssertionError("No rite " + name));
    }

    private static VoidAltarTile altar(MinecraftServer minecraft)
    {
        return (VoidAltarTile) minecraft.overworld().getBlockEntity(ALTAR);
    }
}
