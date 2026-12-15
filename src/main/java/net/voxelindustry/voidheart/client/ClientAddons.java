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
        @Override
        public void abominationBody(net.minecraft.resources.Identifier part, net.voxelindustry.voidheart.api.abomination.BodyContributor contributor)
        {
            var found = net.voxelindustry.voidheart.common.content.abomination.AbominationPart.byId(part);
            if (found == null)
                throw new IllegalArgumentException("No abomination part " + part + " is registered");
            net.voxelindustry.voidheart.client.model.abomination.BodyContributors.register(found, contributor);
        }

        @Override
        public void abominationForm(net.minecraft.resources.Identifier form, net.voxelindustry.voidheart.api.abomination.BodyContributor contributor)
        {
            var found = net.voxelindustry.voidheart.common.content.abomination.FrameForm.byId(form);
            if (found == null)
                throw new IllegalArgumentException("No frame form " + form + " is registered");
            net.voxelindustry.voidheart.client.model.abomination.BodyContributors.register(found, contributor);
        }
    }
}
