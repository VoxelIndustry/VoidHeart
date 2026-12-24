package net.voxelindustry.voidheart.api.glebe;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.ApiStatus;

/**
 * What an addon gives to register a temper, a gene for how a Glebe strain treats creatures, see
 * {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#glebeTemper}. It is recessive to every temper of VoidHeart's own, so a strain shows it only
 * when it carries nothing else there.
 * <p>
 * Its name is the translation key {@code <namespace>.glebe.allele.<path>}, and what it does, as a scion's tooltip says it,
 * {@code <namespace>.glebe.trait.<path>}.
 *
 * @param weight   what it weighs against its strain's vigour while it shows: VoidHeart's own weigh 1 to 3
 * @param research the research a player needs before a strain showing it takes for them
 * @param mutagens the items that force it at the Grafting Bench; VoidHeart's own mutagens keep their meaning
 * @param colour   what marks it in a strain's sketch, in its spore clouds and on its plants' stems, as 0xRRGGBB
 * @param effect   what it does to a creature
 */
@ApiStatus.Experimental
public record TemperDefinition(int weight, Identifier research, TagKey<Item> mutagens, int colour, TemperEffect effect)
{
    public TemperDefinition
    {
        if (weight < 1)
            throw new IllegalArgumentException("A temper weighs at least 1");
    }
}
