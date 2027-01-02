package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.client.render.conquest.WarGround;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.CompletableFuture;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

/** One world's landing, worked out off the render thread, and what of it lies on the graphics card. */
final class FarGround implements AutoCloseable
{
    private static final FarStuff[] STUFF = FarStuff.values();
    private static final Identifier MARK  = Identifier.withDefaultNamespace("block/stone");

    private final CompletableFuture<FarLanding> building;
    private final WorldSpec                     world;
    /** All of it, whatever its opening shows while it lies flat, for when it folds up. */
    private @Nullable CompletableFuture<FarLanding> whole;

    private @Nullable GpuBuffer          mesh;
    private @Nullable TextureAtlasSprite laidBy;
    private int                          quads;
    private @Nullable FarLanding         laid;

    FarGround(Door.Beyond beyond)
    {
        world = beyond.world();
        building = CompletableFuture.supplyAsync(() -> new FarLanding(beyond.world(), beyond.wide() / 2F, beyond.tall()), Util.backgroundExecutor());
    }

    @Nullable FarLanding landing()
    {
        return building.isDone() ? building.join() : null;
    }

    /**
     * Lays it out by where its textures lie in the atlas, and again once they have moved. No render pass may be open.
     *
     * @param folding whether it is being hauled, and will show what its hills hide
     */
    void upload(TextureAtlas atlas, boolean folding)
    {
        if (folding && whole == null)
            whole = CompletableFuture.supplyAsync(() -> FarLanding.whole(world), Util.backgroundExecutor());
        var landing = whole != null && whole.isDone() ? whole.join() : landing();
        if (landing == null || landing == laid && atlas.getSprite(MARK) == laidBy)
            return;
        close();
        laid = landing;
        laidBy = atlas.getSprite(MARK);
        var sprites = new int[STUFF.length][2][2];
        for (var stuff : STUFF)
        {
            sprites[stuff.ordinal()][0] = corners(atlas, stuff.side);
            sprites[stuff.ordinal()][1] = corners(atlas, stuff.top);
        }
        var vertices = landing.mesh().clone();
        for (int at = FarMesh.SPRITE; at < vertices.length; at += FarMesh.INTS)
        {
            int[] corners = sprites[vertices[at]][vertices[at + 1]];
            vertices[at] = corners[0];
            vertices[at + 1] = corners[1];
        }
        mesh = WarGround.buffer(vertices, "Conquest landing");
        quads = vertices.length / FarMesh.PER_QUAD;
    }

    private static int[] corners(TextureAtlas atlas, String texture)
    {
        var sprite = atlas.getSprite(Identifier.withDefaultNamespace("block/" + texture));
        return new int[] { fixed(sprite.getU0()) | fixed(sprite.getV0()) << 16, fixed(sprite.getU1()) | fixed(sprite.getV1()) << 16 };
    }

    private static int fixed(float share)
    {
        return Math.round(share * 65535);
    }

    @Nullable GpuBuffer mesh()
    {
        return mesh;
    }

    int quads()
    {
        return quads;
    }

    @Override
    public void close()
    {
        if (mesh != null)
            mesh.close();
        mesh = null;
        laidBy = null;
    }
}
