package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;

import java.util.Optional;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the Scorpion Dock and the folded scorpion, called through EnergyDatagen. The plate's nine tops are one picture, drawn and cut by
 * {@code .claude/tools/kernacian_scorpion_dock.lua} with its front to the north, and turned whole with the plate.
 */
public final class ScorpionDatagen
{
    private static final TextureSlot   GLOW  = TextureSlot.create("glow");
    private static final ModelTemplate PLATE = new ModelTemplate(Optional.of(id("block/template_scorpion_dock")), Optional.empty(), TextureSlot.TOP);
    private static final ModelTemplate LIT   = new ModelTemplate(Optional.of(id("block/template_scorpion_dock_lit")), Optional.empty(), TextureSlot.TOP, GLOW);

    private ScorpionDatagen()
    {
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        for (int tile = 0; tile < 9; tile++)
        {
            var top = TextureMapping.getBlockTexture(ScorpionContent.DOCK, "_" + tile);
            PLATE.create(id("block/scorpion_dock_" + tile), new TextureMapping().put(TextureSlot.TOP, top), generators.modelOutput);
            LIT.create(id("block/scorpion_dock_" + tile + "_lit"), new TextureMapping().put(TextureSlot.TOP, top)
                    .put(GLOW, TextureMapping.getBlockTexture(ScorpionContent.DOCK, "_glow_" + tile)), generators.modelOutput);
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(ScorpionContent.DOCK).with(
                PropertyDispatch.initial(ScorpionDockBlock.X, ScorpionDockBlock.Z, ScorpionDockBlock.FACING, ScorpionDockBlock.LIT).generate((x, z, facing, lit) ->
                {
                    int quarters = switch (facing)
                    {
                        case EAST -> 1;
                        case SOUTH -> 2;
                        case WEST -> 3;
                        default -> 0;
                    };
                    var variant = plainVariant(id("block/scorpion_dock_" + tile(x, z, quarters) + (lit ? "_lit" : "")));
                    return switch (quarters)
                    {
                        case 1 -> variant.with(BlockModelGenerators.Y_ROT_90);
                        case 2 -> variant.with(BlockModelGenerators.Y_ROT_180);
                        case 3 -> variant.with(BlockModelGenerators.Y_ROT_270);
                        default -> variant;
                    };
                })));
    }

    /** Which tile of the picture, by rows from its northwest, lies at a place on a plate turned so many quarters clockwise. */
    static int tile(int x, int z, int quarters)
    {
        int column = x - 1, row = z - 1;
        for (int quarter = 0; quarter < quarters; quarter++)
        {
            int before = column;
            column = row;
            row = -before;
        }
        return (row + 1) * 3 + column + 1;
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        generators.itemModelOutput.accept(ScorpionContent.DOCK.asItem(), ItemModelUtils.plainModel(id("block/scorpion_dock_whole")));
        generators.generateFlatItem(ScorpionContent.SCORPION_CHASSIS, ModelTemplates.FLAT_ITEM);
        generators.generateFlatItem(ScorpionContent.FOLDED_SCORPION, ModelTemplates.FLAT_ITEM);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(ScorpionContent.DOCK);
    }
}
