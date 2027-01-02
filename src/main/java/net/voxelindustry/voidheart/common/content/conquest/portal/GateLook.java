package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.haul.Haul;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a portal shows of the world beyond it, as every client near it is told: how far its landing and all of it are steeped, in {@link #STEPS}, who last
 * went through, and the seconds its haul has pulled. Shut at a game time rather than {@link #OPEN}, the world is told of a while longer as it falls away.
 */
public record GateLook(Optional<WorldSpec> world, int landing, int taken, Storming storming, long openedAt, long shutAt, boolean fell,
                       List<Crosser> garrison, int pulled)
{
    public static final int  STEPS  = 16, SEEN = 6;
    public static final long OPEN   = Long.MAX_VALUE;
    private static final int DAY = 15, NIGHT = 5, EMPTIED = 3;
    public static final int  OPENS = 40;

    public static final GateLook DARK = new GateLook(Optional.empty(), 0, 0, Storming.NONE, 0, 0, false, List.of(), Haul.NOT_BEGUN);

    public static final Codec<GateLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WorldSpec.CODEC.optionalFieldOf("world").forGetter(GateLook::world),
            Codec.INT.fieldOf("landing").forGetter(GateLook::landing),
            Codec.INT.fieldOf("taken").forGetter(GateLook::taken),
            Storming.CODEC.optionalFieldOf("storming", Storming.NONE).forGetter(GateLook::storming),
            Codec.LONG.fieldOf("opened").forGetter(GateLook::openedAt),
            Codec.LONG.fieldOf("shut").forGetter(GateLook::shutAt),
            Codec.BOOL.fieldOf("fell").forGetter(GateLook::fell),
            Crosser.CODEC.listOf().fieldOf("garrison").forGetter(GateLook::garrison),
            Codec.INT.optionalFieldOf("pulled", Haul.NOT_BEGUN).forGetter(GateLook::pulled)
    ).apply(instance, GateLook::new));

    static GateLook onto(WorldSpec world, long now)
    {
        return new GateLook(Optional.of(world), 0, 0, Storming.NONE, now, OPEN, false, List.of(), Haul.NOT_BEGUN);
    }

    public boolean open()
    {
        return shutAt == OPEN;
    }

    GateLook shut(long now, boolean fell)
    {
        return new GateLook(world, landing, taken, Storming.NONE, openedAt, now, fell, garrison, pulled);
    }

    /** @param garrison whoever still stands on the landing, those who went through last first */
    GateLook at(double landing, double taken, Storming storming, List<Crosser> garrison)
    {
        return new GateLook(world, step(landing), step(taken), storming, openedAt, shutAt, fell, garrison, pulled);
    }

    public GateLook storming(Storming storming)
    {
        return new GateLook(world, landing, taken, storming, openedAt, shutAt, fell, garrison, pulled);
    }

    public GateLook hauled(int pulled)
    {
        return new GateLook(world, landing, taken, storming, openedAt, shutAt, fell, garrison, pulled);
    }

    /** Whether the world it was open onto is gone from it, while it still stands open. */
    public boolean emptied()
    {
        return open() && pulled >= HaulBalance.SECONDS;
    }

    private static int step(double share)
    {
        return (int) Math.floor(Math.clamp(share, 0, 1) * STEPS);
    }

    GateLook with(Crosser crosser)
    {
        var seen = new ArrayList<>(garrison);
        seen.addFirst(crosser);
        return new GateLook(world, landing, taken, storming, openedAt, shutAt, fell, List.copyOf(seen.subList(0, Math.min(SEEN, seen.size()))), pulled);
    }

    public double gloom()
    {
        return (landing * 0.55 + taken * 0.45) / STEPS;
    }

    public int light(long now)
    {
        if (emptied())
            return EMPTIED;
        double come = Math.clamp((now - openedAt) / (double) OPENS, 0, 1);
        return (int) Math.round((DAY + (NIGHT - DAY) * gloom()) * come * storming.light(now));
    }
}
