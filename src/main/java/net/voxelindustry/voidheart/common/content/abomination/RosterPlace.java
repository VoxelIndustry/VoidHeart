package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A place on a maker's roster, holding one body: one of each size for any calling, and those research opens beside them, a second Large for any calling and
 * the watch for Medium guardians alone. One of each size is saved under their size's name, as rosters were before the watch.
 */
public enum RosterPlace implements StringRepresentable
{
    SMALL(FrameSize.SMALL, false, null),
    MEDIUM(FrameSize.MEDIUM, false, null),
    LARGE(FrameSize.LARGE, false, null),
    LARGE_2(FrameSize.LARGE, false, "twin_giants"),
    WATCH_1(FrameSize.MEDIUM, true, "standing_watch"),
    WATCH_2(FrameSize.MEDIUM, true, "standing_watch"),
    WATCH_3(FrameSize.MEDIUM, true, "full_watch"),
    WATCH_4(FrameSize.MEDIUM, true, "full_watch");

    public static final Codec<RosterPlace> CODEC = StringRepresentable.fromEnum(RosterPlace::values);

    private final FrameSize            size;
    private final boolean              watch;
    private final @Nullable Identifier research;

    RosterPlace(FrameSize size, boolean watch, @Nullable String research)
    {
        this.size = size;
        this.watch = watch;
        this.research = research == null ? null : Identifier.fromNamespaceAndPath(MODID, research);
    }

    /** The research that opens it, or null for one every maker has. */
    public @Nullable Identifier research()
    {
        return research;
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
