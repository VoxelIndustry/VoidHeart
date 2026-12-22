package net.voxelindustry.voidheart.api.glebe;

import org.jetbrains.annotations.ApiStatus;

/** What an addon's temper does to a creature it touches, called on the server. */
@FunctionalInterface
@ApiStatus.Experimental
public interface TemperEffect
{
    void touch(TemperContact contact);
}
