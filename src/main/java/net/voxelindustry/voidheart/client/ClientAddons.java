package net.voxelindustry.voidheart.client;

import net.voxelindustry.voidheart.api.VoidHeartClientAddon;
import net.voxelindustry.voidheart.api.VoidHeartClientRegistrar;
import net.voxelindustry.voidheart.common.addon.Addons;

/**
 * Calls every addon's {@link VoidHeartClientAddon}, at the end of the mod's client initializer.
 */
public final class ClientAddons
{
    private ClientAddons()
    {
    }

    public static void register()
    {
        Addons.callEach(Addons.CLIENT_ENTRYPOINT, VoidHeartClientAddon.class, (addon, id) -> addon.registerClient(new Registrar(id)));
    }

    private record Registrar(String addonId) implements VoidHeartClientRegistrar
    {
    }
}
