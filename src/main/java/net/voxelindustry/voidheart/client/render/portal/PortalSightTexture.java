package net.voxelindustry.voidheart.client.render.portal;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.portalframe.PortalPayloads;

import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The far side of one portal, as sent by the server, uploaded for {@code portal_surface.fsh} to march through: its layers side by side, one texel a
 * cell. Kept by the surface it belongs to and released with it.
 */
final class PortalSightTexture
{
    private final Identifier id;
    private final Function<Identifier, RenderType> types;
    private @org.jspecify.annotations.Nullable GridTexture texture;
    private @org.jspecify.annotations.Nullable RenderType renderType;

    PortalSightTexture(BlockPos core)
    {
        this("portal_sight/" + core.getX() + "_" + core.getY() + "_" + core.getZ(), PortalSurfaceRender::surfaceType);
    }

    /**
     * @param path  unique among every sight shown at once
     * @param types the render type drawing a surface with this sight
     */
    PortalSightTexture(String path, Function<Identifier, RenderType> types)
    {
        id = Identifier.fromNamespaceAndPath(MODID, path);
        this.types = types;
    }

    void upload(PortalPayloads.Sight sight)
    {
        upload(sight.width(), sight.height(), sight.depth(), sight.cells());
    }

    void upload(int width, int height, int depth, int[] cells)
    {
        int texWidth = width * depth;
        if (texWidth <= 0 || height <= 0 || cells.length != texWidth * height)
            return;
        var textures = Minecraft.getInstance().getTextureManager();
        if (texture == null || texture.width != texWidth || texture.height != height)
        {
            if (texture != null)
                textures.release(id);
            texture = new GridTexture(id.toString(), texWidth, height);
            textures.register(id, texture);
            renderType = null;
        }
        var pixels = texture.getPixels();
        for (int z = 0; z < depth; z++)
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++)
                    pixels.setPixel(z * width + x, y, cells[(z * height + y) * width + x]);
        texture.upload();
    }

    boolean ready()
    {
        return texture != null;
    }

    RenderType renderType()
    {
        if (renderType == null)
            renderType = types.apply(id);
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
