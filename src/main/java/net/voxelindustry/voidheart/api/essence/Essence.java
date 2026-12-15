package net.voxelindustry.voidheart.api.essence;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * An essence, VoidHeart's own or an addon's. Collectors gather it, relays carry it, Ravenous Storages and the Hoard's reserve keep it, all with no code of
 * the addon's own; what it does is up to the machines that ask for it.
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface Essence
{
    Identifier id();

    /** The translation key of its name. */
    String translationKey();

    /** Its colour in the world, as 0xRRGGBB: beams, streams and fill. */
    int colour();

    /** Its colour on screens, as 0xRRGGBB, lighter where its world colour is too dark to read. */
    int textColour();

    /** The glyph drawn before its name, or null for none. */
    @Nullable EssenceIcon icon();
}
