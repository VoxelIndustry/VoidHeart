package net.voxelindustry.voidheart.testmod;

import net.voxelindustry.voidheart.api.VoidHeartClientAddon;
import net.voxelindustry.voidheart.api.VoidHeartClientRegistrar;

/**
 * The test addon's client side.
 */
public class TestClientAddon implements VoidHeartClientAddon
{
    /** The id the client registrar named, once VoidHeart has called this addon. */
    public static volatile String registeredAs;

    @Override
    public void registerClient(VoidHeartClientRegistrar registrar)
    {
        registeredAs = registrar.addonId();
    }
}
