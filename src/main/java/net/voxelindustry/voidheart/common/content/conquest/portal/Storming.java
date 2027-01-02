package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/** Who has come for a landing, as is seen through its portal: whether they are enough to take it, and on it already rather than on their way. */
public record Storming(boolean dire, boolean here, List<Foe> foes)
{
    public record Foe(String kind, int width, int count)
    {
        private static final Codec<Foe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("kind").forGetter(Foe::kind),
                Codec.INT.fieldOf("width").forGetter(Foe::width),
                Codec.INT.fieldOf("count").forGetter(Foe::count)
        ).apply(instance, Foe::new));
    }

    public static final Storming NONE = new Storming(false, false, List.of());

    static final Codec<Storming> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("dire").forGetter(Storming::dire),
            Codec.BOOL.fieldOf("here").forGetter(Storming::here),
            Foe.CODEC.listOf().fieldOf("foes").forGetter(Storming::foes)
    ).apply(instance, Storming::new));

    private static final int    A_FLICKER = 20;
    private static final double SINKS     = 0.65;

    /** The share of its light a portal has left, dipping at no steady time while its landing may fall. */
    double light(long now)
    {
        if (!dire)
            return 1;
        double drawn = (now / A_FLICKER * 0.6180339887) % 1;
        return 1 - SINKS * drawn * drawn;
    }
}
