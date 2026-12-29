package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * The kinds an overgrowth has taken, in the order it took them: a creature's counts one, a plant's a third, and none counts twice. Each whole one is a petal
 * of its wheel, until the wheel is full. Pure.
 */
public final class KindTally
{
    /** How many petals its wheel holds, and how many kinds of plant make one. */
    public static final int PETALS = 12, PLANTS = 3;
    /** How long an overgrowth nobody is near takes over a kind, in ticks: 45 minutes. */
    public static final int UNWATCHED = 54000;

    /** @param id the creature's or the block's own id */
    public record Kind(String id, boolean plant)
    {
        static final Codec<Kind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("id").forGetter(Kind::id),
                Codec.BOOL.optionalFieldOf("plant", false).forGetter(Kind::plant)
        ).apply(instance, Kind::new));
    }

    /** One creature's kind, or three plants'. */
    public record Petal(List<String> kinds, boolean plant)
    {
    }

    private final List<Kind> taken = new ArrayList<>();
    /** The furthest stage it makes, however many it has. */
    private final OvergrowthStage most;

    KindTally(List<Kind> taken)
    {
        this(taken, OvergrowthStage.EDEN);
    }

    KindTally(List<Kind> taken, OvergrowthStage most)
    {
        this.most = most;
        taken.forEach(this::take);
    }

    /** False for one it has already. */
    boolean take(Kind kind)
    {
        return !taken.contains(kind) && taken.add(kind);
    }

    boolean has(Kind kind)
    {
        return taken.contains(kind);
    }

    List<Kind> taken()
    {
        return List.copyOf(taken);
    }

    /** How many whole kinds it has. */
    int kinds()
    {
        int plants = (int) taken.stream().filter(Kind::plant).count();
        return taken.size() - plants + plants / PLANTS;
    }

    OvergrowthStage stage()
    {
        var stage = OvergrowthStage.of(kinds());
        return stage.ordinal() < most.ordinal() ? stage : most;
    }

    /** Its petals, the first at the top of the wheel, each where the kind that made it whole was taken. */
    List<Petal> petals()
    {
        var petals = new ArrayList<Petal>();
        var plants = new ArrayList<String>();
        for (var kind : taken)
        {
            if (petals.size() == PETALS)
                break;
            if (!kind.plant())
                petals.add(new Petal(List.of(kind.id()), false));
            else if (plants.add(kind.id()) && plants.size() == PLANTS)
            {
                petals.add(new Petal(List.copyOf(plants), true));
                plants.clear();
            }
        }
        return petals;
    }

    /** How many kinds it takes over so many ticks with nobody near: up to the Choir, never past it. */
    int unwatched(long ticks)
    {
        return (int) Math.clamp(ticks / UNWATCHED, 0, Math.max(0, OvergrowthStage.CHOIR.kinds - kinds()));
    }

    private static final String BETWEEN = ",", WITHIN = "+";

    /** Petals as one line, for their clients. */
    static String write(List<Petal> petals)
    {
        return String.join(BETWEEN, petals.stream().map(petal -> String.join(WITHIN, petal.kinds())).toList());
    }

    static List<Petal> read(String line)
    {
        if (line.isEmpty())
            return List.of();
        return java.util.Arrays.stream(line.split(BETWEEN)).map(petal -> List.of(petal.split("\\+"))).map(kinds -> new Petal(kinds, kinds.size() > 1)).toList();
    }
}
