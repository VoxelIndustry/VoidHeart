package net.voxelindustry.voidheart.common.curse;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.dimension.DimensionType;

import java.util.function.IntFunction;

/**
 * What the server needs to know about each curse. What the afflicted player perceives lives on their client,
 * see {@code client.curse.CurseDirector}, and nobody else notices it, except for a curse {@link #seenByOthers}.
 */
public enum CurseKind
{
    ECHO("echo", 20, Needs.NOTHING, false),
    PSALM("psalm", 30, Needs.PLOT, false),
    OMEN("omen", 40, Needs.NIGHT_SKY, false),
    HYMN("hymn", 50, Needs.NOTHING, false),
    VIGIL("vigil", 60, Needs.NOTHING, false),
    TITHE("tithe", 70, Needs.LIGHT, true),
    RAPTURE("rapture", 80, Needs.NIGHT_SKY, false);

    private static final int LIGHT_TO_STRIKE = 9;

    private static final CurseKind[] VALUES = values();

    public static final StreamCodec<ByteBuf, CurseKind> STREAM_CODEC = ByteBufCodecs.idMapper((IntFunction<CurseKind>) id -> VALUES[id], Enum::ordinal);

    private final String  id;
    private final int     threshold;
    private final Needs   needs;
    private final boolean seenByOthers;

    CurseKind(String id, int threshold, Needs needs, boolean seenByOthers)
    {
        this.id = id;
        this.threshold = threshold;
        this.needs = needs;
        this.seenByOthers = seenByOthers;
    }

    public String id()
    {
        return id;
    }

    /**
     * The corruption at which this curse starts striking.
     */
    public int threshold()
    {
        return threshold;
    }

    public boolean seenByOthers()
    {
        return seenByOthers;
    }

    public boolean canStrike(ServerPlayer player)
    {
        return switch (needs)
        {
            case NOTHING -> true;
            case NIGHT_SKY -> underNightSky(player);
            case LIGHT -> lit(player);
            case PLOT -> PsalmSite.find(PsalmSite.terrainOf(player.level()), player.getX(), player.getY(), player.getZ(), player.getYRot(), false, 0) != null;
        };
    }

    public String requirement()
    {
        return switch (needs)
        {
            case NOTHING -> "nothing";
            case NIGHT_SKY -> "to be outside at night";
            case LIGHT -> "to stand in light";
            case PLOT -> "level ground a few blocks away";
        };
    }

    private static boolean lit(ServerPlayer player)
    {
        var level = player.level();
        var eyes = BlockPos.containing(player.getEyePosition());
        return Math.max(level.getMaxLocalRawBrightness(player.blockPosition()), level.getMaxLocalRawBrightness(eyes)) >= LIGHT_TO_STRIKE;
    }

    private static boolean underNightSky(ServerPlayer player)
    {
        var level = player.level();
        return level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD
                && level.isDarkOutside()
                && level.canSeeSky(player.blockPosition());
    }

    private enum Needs
    {
        NOTHING,
        NIGHT_SKY,
        LIGHT,
        PLOT
    }
}
