package net.voxelindustry.voidheart.client.render.invasion;

import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Client side of the first invasion's stage: the acid's still and flowing faces, and the swarm over infested ground. Its textures carry their own colour and a little see-through, so it
 * draws untinted in the translucent layer.
 */
public final class InvasionClient
{
    private static final int UNTINTED = 0xFFFFFFFF;

    private InvasionClient()
    {
    }

    public static void register()
    {
        var still = new Material(Identifier.fromNamespaceAndPath(MODID, "block/breach_acid_still"));
        var flow = new Material(Identifier.fromNamespaceAndPath(MODID, "block/breach_acid_flow"));
        FluidRenderingRegistry.register(InvasionContent.ACID, InvasionContent.ACID_FLOWING, new FluidModel.Unbaked(still, flow, flow, state -> UNTINTED));
        SwarmClient.register();
        BreachSkiesClient.register();
        ArteryPulseRender.register();
        OvercastClient.register();
        SporeRainClient.register();
        SkyTentacleRender.register();
        SkyTearRender.register();
    }
}
