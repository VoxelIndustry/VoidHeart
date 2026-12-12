package net.voxelindustry.voidheart.client.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The stops drawn for each voice, more with each rank that stands: one rank sounds the foundation, a second the octave above it, a third a mixture
 * over the hands and a reed under the pedal.
 */
final class Registration
{
    /** A stop sounding {@code ratio} times the written pitch, as a 4' stop sounds twice an 8' one's. */
    record Stop(PipeFamily family, double ratio, float gain)
    {
    }

    private Registration()
    {
    }

    static List<Stop> of(Voice voice, int ranks)
    {
        var stops = new ArrayList<Stop>();
        switch (voice)
        {
            case PEDAL ->
            {
                stops.add(new Stop(PipeFamily.STOPPED_FLUTE, 1, 0.85F));
                stops.add(new Stop(PipeFamily.PRINCIPAL, 2, 0.45F));
                if (ranks >= 2)
                    stops.add(new Stop(PipeFamily.PRINCIPAL, 4, 0.22F));
                if (ranks >= 3)
                    stops.add(new Stop(PipeFamily.REED, 1, 0.3F));
            }
            case BASS ->
            {
                stops.add(new Stop(PipeFamily.PRINCIPAL, 1, 0.8F));
                if (ranks >= 2)
                    stops.add(new Stop(PipeFamily.PRINCIPAL, 2, 0.35F));
                if (ranks >= 3)
                {
                    stops.add(new Stop(PipeFamily.PRINCIPAL, 3, 0.16F));
                    stops.add(new Stop(PipeFamily.PRINCIPAL, 4, 0.14F));
                }
            }
            case FLUTE ->
            {
                stops.add(new Stop(PipeFamily.OPEN_FLUTE, 1, 0.7F));
                stops.add(new Stop(PipeFamily.PRINCIPAL, 1, 0.3F));
                if (ranks >= 2)
                    stops.add(new Stop(PipeFamily.OPEN_FLUTE, 2, 0.28F));
                if (ranks >= 3)
                {
                    stops.add(new Stop(PipeFamily.PRINCIPAL, 3, 0.14F));
                    stops.add(new Stop(PipeFamily.OPEN_FLUTE, 5, 0.1F));
                }
            }
        }
        return stops;
    }

    /** How loud a voice's pipes sound against the others, the pedal and the tune over the inner voices. */
    static float level(Voice voice)
    {
        return switch (voice)
        {
            case PEDAL -> 0.36F;
            case BASS -> 0.2F;
            case FLUTE -> 0.26F;
        };
    }

    /** Seconds a voice's pipes take to fall silent once their key is let go, the pedal's larger ones longer. */
    static double release(Voice voice)
    {
        return voice == Voice.PEDAL ? 0.16 : 0.07;
    }
}
