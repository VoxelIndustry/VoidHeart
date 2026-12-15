package net.voxelindustry.voidheart.api.essence;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;
import java.util.Optional;

/**
 * The essences there are, VoidHeart's and every addon's. They are fixed once the game has started, and the same on a server and its clients.
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface EssenceAccess
{
    Optional<Essence> get(Identifier id);

    /** Every essence, in the order they were registered, VoidHeart's first. The unattuned placeholder isn't one. */
    List<Essence> all();
}
