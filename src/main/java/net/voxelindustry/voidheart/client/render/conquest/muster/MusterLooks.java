package net.voxelindustry.voidheart.client.render.conquest.muster;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;

/** Hands the game what draws a muster, once at startup. */
public final class MusterLooks
{
    private MusterLooks()
    {
    }

    public static void register()
    {
        BlockEntityRenderers.register(MusterContent.PERCH_TILE, PerchRender::new);
        EntityRenderers.register(MusterContent.COMMANDING_SKULL, CommandingSkullRender::new);
        RoadRender.register();
        SkullReading.register();
    }
}
