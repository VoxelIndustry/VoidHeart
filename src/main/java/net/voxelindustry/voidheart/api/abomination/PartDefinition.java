package net.voxelindustry.voidheart.api.abomination;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.ApiStatus;

/**
 * What an addon gives to register an abomination part, see {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#abominationPart}. A maker who
 * finished {@code research} lays one of {@code reagents} in the Amalgamation Organ beside a frame to build it into the body, within the frame's slots and the
 * blood's budget as VoidHeart's own parts are.
 * <p>
 * Its name is the translation key {@code <namespace>.abomination.part.<path>}. Its look is a {@link BodyContributor} registered on the client; without one
 * it adds nothing to the body's look.
 *
 * @param weight    what it weighs on the blood's budget and how many more draughts of blood it takes: VoidHeart's own weigh 1 or 2
 * @param research  the research that teaches it
 * @param reagents  the items that pay for it
 * @param stats     how it tunes the body's numbers
 * @param abilities what it lets the body do
 */
@ApiStatus.Experimental
public record PartDefinition(int weight, Identifier research, TagKey<Item> reagents, PartStats stats, PartAbilities abilities)
{
    public PartDefinition
    {
        if (weight < 1)
            throw new IllegalArgumentException("A part weighs at least 1");
    }

    /** A part with no ability beyond its numbers. */
    public static PartDefinition of(int weight, Identifier research, TagKey<Item> reagents, PartStats stats)
    {
        return new PartDefinition(weight, research, reagents, stats, PartAbilities.NONE);
    }

    public PartDefinition withAbilities(PartAbilities abilities)
    {
        return new PartDefinition(weight, research, reagents, stats, abilities);
    }
}
