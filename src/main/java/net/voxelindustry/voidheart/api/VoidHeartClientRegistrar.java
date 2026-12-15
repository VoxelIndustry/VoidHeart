package net.voxelindustry.voidheart.api;

import org.jetbrains.annotations.ApiStatus;

/**
 * What an addon registers its looks through, handed to {@link VoidHeartClientAddon#registerClient}. It is only good during that call.
 */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface VoidHeartClientRegistrar
{
    /**
     * The mod id of the addon being registered.
     */
    String addonId();
}
