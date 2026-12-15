package net.voxelindustry.voidheart.api;

import net.voxelindustry.voidheart.api.essence.EssenceAccess;
import org.jetbrains.annotations.ApiStatus;

import java.util.Objects;

/**
 * The way into VoidHeart for other mods. Everything an addon may rely on is in this package and those under it; nothing outside them is kept stable.
 */
@ApiStatus.Experimental
public final class VoidHeartApi
{
    /**
     * The version of this API, kept apart from the mod's own and following semver: a minor version adds, a major one breaks.
     */
    public static final String VERSION = "0.3.0";

    private static ResearchAccess research;
    private static EssenceAccess  essences;

    private VoidHeartApi()
    {
    }

    /**
     * Players' research. Ready once VoidHeart has initialized, which is before any {@link VoidHeartAddon} is called.
     */
    public static ResearchAccess research()
    {
        return Objects.requireNonNull(research, "VoidHeart has not initialized yet");
    }

    /**
     * The essences there are. Ready once VoidHeart has initialized; an addon's own are there once its {@link VoidHeartAddon} has registered them.
     */
    public static EssenceAccess essences()
    {
        return Objects.requireNonNull(essences, "VoidHeart has not initialized yet");
    }

    /**
     * Called by VoidHeart once on initializing.
     */
    @ApiStatus.Internal
    public static void install(ResearchAccess research, EssenceAccess essences)
    {
        VoidHeartApi.research = research;
        VoidHeartApi.essences = essences;
    }
}
