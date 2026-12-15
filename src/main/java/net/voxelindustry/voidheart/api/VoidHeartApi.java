package net.voxelindustry.voidheart.api;

import net.voxelindustry.voidheart.api.essence.EssenceAccess;
import net.voxelindustry.voidheart.api.rune.RuneAccess;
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
    public static final String VERSION = "0.4.0";

    private static ResearchAccess research;
    private static EssenceAccess  essences;
    private static RuneAccess     runes;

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
     * Runes on items, and setting off an addon's carriers. Ready once VoidHeart has initialized.
     */
    public static RuneAccess runes()
    {
        return Objects.requireNonNull(runes, "VoidHeart has not initialized yet");
    }

    /**
     * Called by VoidHeart once on initializing.
     */
    @ApiStatus.Internal
    public static void install(ResearchAccess research, EssenceAccess essences, RuneAccess runes)
    {
        VoidHeartApi.research = research;
        VoidHeartApi.essences = essences;
        VoidHeartApi.runes = runes;
    }
}
