package net.voxelindustry.voidheart.client.render.energy.reactor;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorTile;

/**
 * Client startup registrar for W10 Contravoid reactor, called once by EnergyClientSetup: the core's renderer, its warning sounds and the scars failures leave.
 */
public final class ContravoidReactorClient
{
    private ContravoidReactorClient()
    {
    }

    public static void register()
    {
        BlockEntityRenderers.register(ContravoidReactorContent.CONTRAVOID_REACTOR_TILE, ContravoidReactorRender::new);
        ContravoidReactorTile.clientSounds = ReactorWarningSound::follow;
        ClientPlayNetworking.registerGlobalReceiver(ReactorScars.Shown.TYPE, (payload, context) -> ShownReactorScars.receive(payload));
    }
}
