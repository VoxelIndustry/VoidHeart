package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * A place on a maker's roster, holding one body: one of each size for any calling, and those of the watch, which research opens for Medium guardians alone.
 * The first three are saved under their size's name, as rosters were before the watch.
 */
public enum RosterPlace implements StringRepresentable
{
    SMALL(FrameSize.SMALL, false),
    MEDIUM(FrameSize.MEDIUM, false),
    LARGE(FrameSize.LARGE, false),
    WATCH_1(FrameSize.MEDIUM, true),
    WATCH_2(FrameSize.MEDIUM, true),
    WATCH_3(FrameSize.MEDIUM, true),
    WATCH_4(FrameSize.MEDIUM, true);

    public static final Codec<RosterPlace> CODEC = StringRepresentable.fromEnum(RosterPlace::values);
    /** The watch's places, in the order they open and fill. */
    public static final List<RosterPlace>  WATCH = Arrays.stream(values()).filter(RosterPlace::watch).toList();

    private final FrameSize size;
    private final boolean   watch;

    RosterPlace(FrameSize size, boolean watch)
    {
        this.size = size;
        this.watch = watch;
    }

    /** The size of body it holds. */
    public FrameSize size()
    {
        return size;
    }

    /** Whether it is one of the watch's, whose bodies stay out of the depths. */
    public boolean watch()
    {
        return watch;
    }

    /** The place every maker has for a body of this size, whatever its calling. */
    public static RosterPlace of(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> SMALL;
            case MEDIUM -> MEDIUM;
            case LARGE -> LARGE;
        };
    }

    /** Whether a body of this size and calling may stand in the watch. */
    public static boolean mayWatch(FrameSize size, Calling calling)
    {
        return size == FrameSize.MEDIUM && calling == Calling.GUARDIAN;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
