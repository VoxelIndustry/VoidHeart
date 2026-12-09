package net.voxelindustry.voidheart.compat.rei;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every component a Shielding Apparatus takes in its grid, one slot each. Every tier takes them all, since the largest piece fits the smallest grid.
 */
public class ApparatusComponentsDisplay extends BasicDisplay
{
    public static final CategoryIdentifier<ApparatusComponentsDisplay> CATEGORY = CategoryIdentifier.of(MODID, "apparatus_components");

    public static final DisplaySerializer<ApparatusComponentsDisplay> SERIALIZER = DisplaySerializer.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(ApparatusComponentsDisplay::getInputEntries)
            ).apply(instance, ApparatusComponentsDisplay::new)),
            StreamCodec.composite(
                    EntryIngredient.streamCodec().apply(ByteBufCodecs.list()), ApparatusComponentsDisplay::getInputEntries,
                    ApparatusComponentsDisplay::new));

    public ApparatusComponentsDisplay(List<EntryIngredient> inputs)
    {
        super(inputs, List.of());
    }

    public static ApparatusComponentsDisplay all()
    {
        return new ApparatusComponentsDisplay(VoidHeartItems.APPARATUS_COMPONENTS.values().stream().map(EntryIngredients::of).toList());
    }

    @Override
    public CategoryIdentifier<?> getCategoryIdentifier()
    {
        return CATEGORY;
    }

    @Override
    public DisplaySerializer<? extends ApparatusComponentsDisplay> getSerializer()
    {
        return SERIALIZER;
    }
}
