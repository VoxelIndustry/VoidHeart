package net.voxelindustry.voidheart.api;

import org.jetbrains.annotations.ApiStatus;

/**
 * An addon's client side, listed under the {@code voidheart-client} entrypoint of its fabric.mod.json. VoidHeart calls it once from its client initializer,
 * after its own client setup.
 */
@ApiStatus.Experimental
@FunctionalInterface
public interface VoidHeartClientAddon
{
    void registerClient(VoidHeartClientRegistrar registrar);
}
