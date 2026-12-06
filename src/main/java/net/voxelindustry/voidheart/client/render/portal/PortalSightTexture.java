package net.voxelindustry.voidheart.client.render.portal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.portalframe.PortalPayloads;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The far side of one portal, as sent by the server, uploaded for {@code portal_surface.fsh} to march through: its layers side by side, one texel a
 * cell. Kept by the surface it belongs to and released with it.
 */
final class PortalSightTexture
{
    private final Identifier id;
    private @org.jspecify.annotations.Nullable GridTexture texture;
    private @org.jspecify.annotations.Nullable RenderType renderType;
    private int width;
    private int height;

    PortalSightTexture(BlockPos core)
    {
        id = Identifier.fromNamespaceAndPath(MODID, "portal_sight/" + core.getX() + "_" + core.getY() + "_" + core.getZ());
    }

    void upload(PortalPayloads.Sight sight)
    {
        int texWidth = sight.width() * sight.depth();
        if (texWidth <= 0 || sight.height() <= 0 || sight.cells().length != texWidth * sight.height())
            return;
        var textures = Minecraft.getInstance().getTextureManager();
        if (texture == null || texture.width != texWidth || texture.height != sight.height())
        {
            if (texture != null)
                textures.release(id);
            texture = new GridTexture(id.toString(), texWidth, sight.height());
            textures.register(id, texture);
            renderType = null;
        }
        var pixels = texture.getPixels();
        for (int z = 0; z < sight.depth(); z++)
            for (int y = 0; y < sight.height(); y++)
                for (int x = 0; x < sight.width(); x++)
                    pixels.setPixel(z * sight.width() + x, y, sight.cells()[(z * sight.height() + y) * sight.width() + x]);
        texture.upload();
        width = sight.width();
        height = sight.height();
    }

    boolean ready()
    {
        return texture != null;
    }

    int width()
    {
        return width;
    }

    int height()
    {
        return height;
    }

    RenderType renderType()
    {
        if (renderType == null)
            renderType = PortalSurfaceRender.surfaceType(id);
        return renderType;
    }

    void close()
    {
        if (texture != null)
            Minecraft.getInstance().getTextureManager().release(id);
        texture = null;
        renderType = null;
    }

    /**
     * Read cell by cell, never filtered or wrapped.
     */
    private static final class GridTexture extends DynamicTexture
    {
        private final int width;
        private final int height;

        GridTexture(String label, int width, int height)
        {
            super(() -> label, width, height, true);
            this.width = width;
            this.height = height;
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
    }
}
