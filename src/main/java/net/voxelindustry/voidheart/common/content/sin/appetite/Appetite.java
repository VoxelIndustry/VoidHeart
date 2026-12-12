package net.voxelindustry.voidheart.common.content.sin.appetite;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * What a Ravenous tool has eaten, as hardness, and the upgrades it took from it, in the order taken. The prices it pays follow from the rings it has
 * entered, so they are never stored. Pure, so the rules are unit tested.
 */
public record Appetite(float eaten, List<AppetiteUpgrade> taken)
{
    public static final Appetite EMPTY = new Appetite(0, List.of());

    public static final Codec<Appetite> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("eaten", 0F).forGetter(Appetite::eaten),
            AppetiteUpgrade.CODEC.listOf().optionalFieldOf("taken", List.of()).forGetter(Appetite::taken)
    ).apply(instance, Appetite::new));

    public Appetite
    {
        taken = List.copyOf(taken);
    }

    public Appetite fed(float hardness)
    {
        return hardness <= 0 ? this : new Appetite(eaten + hardness, taken);
    }

    public Appetite with(AppetiteUpgrade upgrade)
    {
        var more = new ArrayList<>(taken);
        more.add(upgrade);
        return new Appetite(eaten, more);
    }

    public boolean has(AppetiteUpgrade upgrade)
    {
        return taken.contains(upgrade);
    }

    /** How many upgrades what it has eaten has earned, taken or not. */
    public int earned()
    {
        int earned = 0;
        for (var needed : AppetiteBalance.UPGRADE_HARDNESS)
        {
            if (eaten >= needed)
                earned++;
        }
        return earned;
    }

    /** Whether it has earned an upgrade it hasn't taken. */
    public boolean hungry()
    {
        return earned() > taken.size();
    }

    /** Whether a ring is open: the first always is, each other once enough of the ring inside it are taken. */
    public boolean ringOpen(int ring)
    {
        return ring <= 1 || taken.stream().filter(upgrade -> upgrade.ring() == ring - 1).count() >= AppetiteBalance.RING_GATE;
    }

    /**
     * @param known whether the player taking it has finished a research
     */
    public boolean canTake(AppetiteUpgrade upgrade, Predicate<Identifier> known)
    {
        return upgrade.built() && !has(upgrade) && hungry() && ringOpen(upgrade.ring()) && known.test(upgrade.research());
    }

    /** Whether there is an upgrade it may take now, which is when it throws sparks. */
    public boolean upgradeable(Predicate<Identifier> known)
    {
        return Arrays.stream(AppetiteUpgrade.values()).anyMatch(upgrade -> canTake(upgrade, known));
    }

    /** The prices it pays: one for each ring it has taken an upgrade of. */
    public List<AppetitePrice> prices()
    {
        return Arrays.stream(AppetitePrice.values()).filter(price -> taken.stream().anyMatch(upgrade -> upgrade.ring() == price.ring())).toList();
    }

    public boolean pays(AppetitePrice price)
    {
        return taken.stream().anyMatch(upgrade -> upgrade.ring() == price.ring());
    }

    /** The price taking this upgrade would add, when it is the first of its ring. */
    public Optional<AppetitePrice> priceOf(AppetiteUpgrade upgrade)
    {
        return taken.stream().anyMatch(other -> other.ring() == upgrade.ring()) ? Optional.empty() : AppetitePrice.ofRing(upgrade.ring());
    }
}
