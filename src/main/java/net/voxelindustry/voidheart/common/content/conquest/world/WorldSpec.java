package net.voxelindustry.voidheart.common.content.conquest.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Everything that makes a world: the rest of it, its map, settlements and defenders, follows from these.
 */
public record WorldSpec(long seed, WorldSize size, Land land, People people, Set<Strength> strengths)
{
    public static final Codec<Land>      LAND  = named(Land.values());
    public static final Codec<WorldSpec> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("seed").forGetter(WorldSpec::seed),
            named(WorldSize.values()).fieldOf("size").forGetter(WorldSpec::size),
            LAND.fieldOf("land").forGetter(WorldSpec::land),
            named(People.values()).fieldOf("people").forGetter(WorldSpec::people),
            named(Strength.values()).listOf().<Set<Strength>>xmap(Set::copyOf, List::copyOf).fieldOf("strengths").forGetter(WorldSpec::strengths)
    ).apply(instance, WorldSpec::new));

    public WorldSpec
    {
        strengths = Set.copyOf(strengths);
    }

    public static WorldSpec of(long seed, WorldSize size)
    {
        var random = new SplittableRandom(seed);
        return of(seed, size, Land.values()[random.nextInt(Land.values().length)], People.values()[random.nextInt(People.values().length)]);
    }

    public static WorldSpec of(long seed, WorldSize size, Land land, People people)
    {
        var random = new SplittableRandom(seed ^ 0x57A7E5L);
        var open = new ArrayList<Strength>();
        for (var strength : Strength.values())
            if (people.mayHave(strength))
                open.add(strength);
        var drawn = EnumSet.noneOf(Strength.class);
        while (drawn.size() < size.strengths)
            drawn.add(open.remove(random.nextInt(open.size())));
        return new WorldSpec(seed, size, land, people, drawn);
    }

    public boolean has(Strength strength)
    {
        return strengths.contains(strength);
    }

    private static <T extends Enum<T>> Codec<T> named(T[] values)
    {
        return Codec.STRING.comapFlatMap(name -> Arrays.stream(values).filter(value -> nameOf(value).equals(name)).findFirst()
                .map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown " + name)), WorldSpec::nameOf);
    }

    private static String nameOf(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
