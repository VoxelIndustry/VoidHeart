package net.voxelindustry.voidheart.client.render.energy.reactor;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorPulsePayload;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorTile;

/**
 * Client startup registrar for W10 Contravoid reactor, called once by EnergyClientSetup: the core's renderer, its warning sounds and the scars failures leave and the arcs and sparks of their pulse.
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
        ClientPlayNetworking.registerGlobalReceiver(ReactorPulsePayload.TYPE, (payload, context) -> PulseArcsRender.receive(payload));
        LevelRenderEvents.COLLECT_SUBMITS.register(PulseArcsRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(StallSparks::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(DeadZoneEdgeRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(StillAirClient::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(StillAirClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(StallSparks::tick);
        ClientTickEvents.END_CLIENT_TICK.register(ShownReactorScars::tick);
    }
}
