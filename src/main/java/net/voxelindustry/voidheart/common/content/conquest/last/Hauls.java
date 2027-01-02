package net.voxelindustry.voidheart.common.content.conquest.last;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** The worlds one player or their covenant hauled in, and the lands the last scene's seat shows them, none until it has called them. Pure and unit tested. */
public record Hauls(List<Land> lands, boolean grand, List<Land> seat, boolean answered)
{
    public static final int   CALLS_AFTER = 5;
    public static final int   NEARS_AFTER = 3;
    public static final Hauls NONE        = new Hauls(List.of(), false, List.of(), false);

    public static final Codec<Hauls> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WorldSpec.LAND.listOf().fieldOf("lands").forGetter(Hauls::lands),
            Codec.BOOL.fieldOf("grand").forGetter(Hauls::grand),
            WorldSpec.LAND.listOf().optionalFieldOf("seat", List.of()).forGetter(Hauls::seat),
            Codec.BOOL.optionalFieldOf("answered", false).forGetter(Hauls::answered)
    ).apply(instance, Hauls::new));

    public Hauls
    {
        lands = List.copyOf(lands);
        seat = List.copyOf(seat);
    }

    public Hauls with(Land land, WorldSize size)
    {
        return new Hauls(Stream.concat(lands.stream(), Stream.of(land)).toList(), grand || size == WorldSize.GRAND, seat, answered);
    }

    /** The lands that call a whole covenant, those of whoever hauled the most among the ones who hauled enough, or none yet. */
    public static List<Land> call(Collection<Hauls> covenant)
    {
        return covenant.stream().filter(hauls -> hauls.grand && hauls.lands.size() >= CALLS_AFTER).max(Comparator.comparingInt(hauls -> hauls.lands.size()))
                .map(Hauls::lands).orElse(List.of());
    }

    public Hauls called(List<Land> by)
    {
        return answered || by.isEmpty() ? this : new Hauls(lands, grand, by, false);
    }

    public Hauls heard()
    {
        return new Hauls(lands, grand, seat, true);
    }

    public boolean waits()
    {
        return !seat.isEmpty() && !answered;
    }

    /** How many steps nearer whatever lies under their tables has come, 0 while nothing is to be seen there. */
    public int nearness()
    {
        return answered || waits() ? 0 : Math.max(0, lands.size() - NEARS_AFTER + 1);
    }
}
