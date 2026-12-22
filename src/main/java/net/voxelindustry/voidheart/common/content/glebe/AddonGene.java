package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.voxelindustry.voidheart.api.glebe.TemperEffect;
import net.voxelindustry.voidheart.api.glebe.YieldAbilities;
import org.jspecify.annotations.Nullable;

/**
 * What an addon's allele brings with it.
 *
 * @param research the research its strain's scion waits on
 * @param mutagens the items that force it at the Grafting Bench
 * @param colour   what its strain is marked with in sketches and spore clouds, as 0xRRGGBB
 * @param effect   what a temper does to a creature, null for a yield
 * @param gives    what a yield gives, null for a temper
 */
public record AddonGene(Identifier research, TagKey<Item> mutagens, int colour, @Nullable TemperEffect effect, @Nullable YieldAbilities gives)
{
    /** The colour, opaque. */
    public int opaque()
    {
        return 0xFF000000 | colour;
    }
}
