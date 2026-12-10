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
    ECHO("echo", 10, Needs.NOTHING, false),
    KNELL("knell", 14, Needs.NOTHING, false),
    HOMILY("homily", 22, Needs.NOTHING, false),
    PSALM("psalm", 28, Needs.PLOT, false),
    TABERNACLE("tabernacle", 34, Needs.CHEST, false),
    NOCTURN("nocturn", 40, Needs.DARK, false),
    OMEN("omen", 46, Needs.NIGHT_SKY, false),
    ALMS("alms", 52, Needs.BAIT, false),
    REQUIEM("requiem", 58, Needs.NOTHING, false),
    HYMN("hymn", 64, Needs.NOTHING, false),
    MATINS("matins", 70, Needs.BED, false),
    VIGIL("vigil", 82, Needs.NOTHING, false),
    CREED("creed", 94, Needs.DOORWAY, false),
    TITHE("tithe", 100, Needs.LIGHT, true),
    STIGMA("stigma", 106, Needs.NOTHING, true),
    RAPTURE("rapture", 118, Needs.NIGHT_SKY, false);

    private static final int LIGHT_TO_STRIKE = 9;
    /** At most this light counts as dark: an unlit room or cave by day, any shade by night. */
    public static final int DARK = 4;
    private static final int DARK_REACH = 12;
    private static final int DARK_STEP  = 3;
    /** How far from the player a chest may stand for the curse that needs one. */
    public static final int CHEST_REACH = 12;

    private static final CurseKind[] VALUES = values();

    public static final StreamCodec<ByteBuf, CurseKind> STREAM_CODEC = ByteBufCodecs.idMapper((IntFunction<CurseKind>) id -> VALUES[id], Enum::ordinal);

    private final String  id;
    private final int     grade;
    private final Needs   needs;
    private final boolean seenByOthers;

    CurseKind(String id, int grade, Needs needs, boolean seenByOthers)
    {
        this.id = id;
        this.grade = grade;
        this.needs = needs;
        this.seenByOthers = seenByOthers;
    }

    public String id()
    {
        return id;
    }

    /**
     * The corruption this curse belongs to: it strikes most there, less a little above or below, and the worse it is, the higher it sits.
     */
    public int grade()
    {
        return grade;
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
            case DARK -> darkNear(player);
            case PLOT -> PsalmSite.find(PsalmSite.terrainOf(player.level()), player.getX(), player.getY(), player.getZ(), player.getYRot(), false, 0) != null;
            case CHEST -> LiddedChests.any(player.level(), player.getEyePosition(), CHEST_REACH);
            case DOORWAY -> CreedSite.find(CreedSite.terrainOf(player.level()), player.getX(), player.getY(), player.getZ(), 0) != null;
            case BED -> player.isSleeping();
            case BAIT -> !player.getInventory().isEmpty()
                    && AlmsSite.find(PsalmSite.terrainOf(player.level()), player.getX(), player.getY(), player.getZ(), player.getYRot(), 0) != null;
        };
    }

    public String requirement()
    {
        return switch (needs)
        {
            case NOTHING -> "nothing";
            case NIGHT_SKY -> "to be outside at night";
            case LIGHT -> "to stand in light";
            case DARK -> "darkness nearby";
            case PLOT -> "level ground a few blocks away";
            case CHEST -> "a chest nearby";
            case DOORWAY -> "a dark wall a few blocks away";
            case BAIT -> "something carried and open ground a few steps away";
            case BED -> "to lie in a bed";
        };
    }

    private static boolean lit(ServerPlayer player)
    {
        var level = player.level();
        var eyes = BlockPos.containing(player.getEyePosition());
        return Math.max(level.getMaxLocalRawBrightness(player.blockPosition()), level.getMaxLocalRawBrightness(eyes)) >= LIGHT_TO_STRIKE;
    }

    /**
     * Whether some open space a little way around the player lies dark, sampled on a coarse grid.
     */
    private static boolean darkNear(ServerPlayer player)
    {
        var level = player.level();
        var origin = player.blockPosition();
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -DARK_REACH; dx <= DARK_REACH; dx += DARK_STEP)
            for (int dy = -DARK_STEP; dy <= DARK_STEP * 2; dy += DARK_STEP)
                for (int dz = -DARK_REACH; dz <= DARK_REACH; dz += DARK_STEP)
                {
                    pos.setWithOffset(origin, dx, dy, dz);
                    if (level.isLoaded(pos) && level.isEmptyBlock(pos) && level.getMaxLocalRawBrightness(pos) <= DARK)
                        return true;
                }
        return false;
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
        DARK,
        PLOT,
        CHEST,
        DOORWAY,
        BAIT,
        BED
    }
}
