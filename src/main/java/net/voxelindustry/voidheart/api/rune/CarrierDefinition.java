package net.voxelindustry.voidheart.api.rune;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What an addon gives to register a new kind of rune carrier, see {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#runeCarrier}. A slate is set
 * into any item of {@code items} at the Graving Table, and its rune answers whenever the addon fires one of its triggers through
 * {@link RuneAccess#fire}. VoidHeart never fires an addon's carrier on its own.
 * <p>
 * A variant of one of VoidHeart's own carriers needs no definition: put the item in {@link VoidHeartCarriers#RUNE_WEAPONS} or
 * {@link VoidHeartCarriers#RUNE_ARMOR}, and it answers as a weapon or an armor piece does.
 *
 * @param largest        the largest slate it takes
 * @param triggers       the trigger glyphs a rune on it may name, an addon's own or another's; never VoidHeart's, whose hooks only its own carriers answer
 * @param defaultTrigger the trigger a rune with none answers on, among {@code triggers}; null when a rune must name one
 * @param charge         how much of its element it holds, refilled as a weapon's is; 0 for a carrier whose addon pays each answer another way
 * @param items          the items it is
 */
@ApiStatus.Experimental
public record CarrierDefinition(SlateSize largest, List<Identifier> triggers, @Nullable Identifier defaultTrigger, int charge, TagKey<Item> items)
{
    public CarrierDefinition
    {
        triggers = List.copyOf(triggers);
        if (triggers.isEmpty())
            throw new IllegalArgumentException("A carrier offers at least one trigger");
        if (defaultTrigger != null && !triggers.contains(defaultTrigger))
            throw new IllegalArgumentException("A carrier's default trigger is among those it offers");
        if (charge < 0)
            throw new IllegalArgumentException("A carrier's charge is never below 0");
    }

    /** A carrier holding {@code charge} of its element, whose runes must each name one of {@code triggers}. */
    public static CarrierDefinition of(SlateSize largest, int charge, TagKey<Item> items, Identifier... triggers)
    {
        return new CarrierDefinition(largest, List.of(triggers), null, charge, items);
    }

    /** The same carrier, where a rune naming no trigger answers on {@code trigger}. */
    public CarrierDefinition withDefault(Identifier trigger)
    {
        return new CarrierDefinition(largest, triggers, trigger, charge, items);
    }
}
