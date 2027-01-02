package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

import java.util.ArrayList;
import java.util.List;

/** What of a world's fighters has no body of the game's own to wear: its guns, a saint's halo and whatever is shot. Built of blocks' textures, facing south. */
final class FoeBoxes
{
    private static final int BRASS = 0xE8C98A, SOOT = 0x8A8480, PALE = 0xFFFFFF, WOOD = 0xD8C0A0;
    private static final float RECOILS = 0.35F;

    /** One box from corner to corner, in blocks, and whether a shot throws it back. */
    private record Box(float x0, float y0, float z0, float x1, float y1, float z1, String texture, int tint, boolean kicks)
    {
    }

    private static final List<Box> GUN = gun(), ENGINE = engine(), HALO = halo();
    /** Each face by the way it looks, then the way its texture runs along and up it. */
    private static final int[][][] FACES = { { { 0, 0, 1 }, { 1, 0, 0 }, { 0, 1, 0 } }, { { 0, 0, -1 }, { -1, 0, 0 }, { 0, 1, 0 } }, { { 1, 0, 0 }, { 0, 0, -1 }, { 0, 1, 0 } },
            { { -1, 0, 0 }, { 0, 0, 1 }, { 0, 1, 0 } }, { { 0, 1, 0 }, { 1, 0, 0 }, { 0, 0, -1 } }, { { 0, -1, 0 }, { 1, 0, 0 }, { 0, 0, 1 } } };

    private FoeBoxes()
    {
    }

    private static void both(List<Box> boxes, float x0, float y0, float z0, float x1, float y1, float z1, String texture, int tint)
    {
        boxes.add(new Box(x0, y0, z0, x1, y1, z1, texture, tint, false));
        boxes.add(new Box(-x1, y0, z0, -x0, y1, z1, texture, tint, false));
    }

    /** A wheel to either side, stepped round. */
    private static void wheels(List<Box> boxes, float x, float z, float radius, float thick)
    {
        float in = radius * 0.5F, mid = radius * 0.8125F;
        both(boxes, x, radius - in, z - radius, x + thick, radius + in, z + radius, "dark_oak_planks", WOOD);
        both(boxes, x + 0.01F, 0, z - in, x + thick - 0.01F, radius * 2, z + in, "dark_oak_planks", WOOD);
        both(boxes, x + 0.02F, radius - mid, z - mid, x + thick - 0.02F, radius + mid, z + mid, "dark_oak_planks", WOOD);
        both(boxes, x - 0.03F, radius - 0.125F, z - 0.125F, x + thick + 0.05F, radius + 0.125F, z + 0.125F, "iron_block", BRASS);
    }

    private static List<Box> gun()
    {
        var boxes = new ArrayList<Box>();
        wheels(boxes, 0.5F, 0.1F, 0.6F, 0.1875F);
        boxes.add(new Box(-0.47F, 0.5F, -0.05F, 0.47F, 0.7F, 0.25F, "polished_deepslate", SOOT, false));
        both(boxes, 0.2F, 0.45F, -0.9F, 0.36F, 0.95F, 0.45F, "spruce_planks", WOOD);
        boxes.add(new Box(-0.15F, 0, -1.7F, 0.15F, 0.35F, -0.8F, "spruce_planks", WOOD, false));
        boxes.add(new Box(-0.19F, 0.72F, -0.75F, 0.19F, 1.1F, 1.25F, "copper_block", BRASS, true));
        boxes.add(new Box(-0.25F, 0.66F, -0.6F, 0.25F, 1.16F, -0.1F, "iron_block", BRASS, true));
        boxes.add(new Box(-0.25F, 0.66F, 1.1F, 0.25F, 1.16F, 1.35F, "iron_block", BRASS, true));
        boxes.add(new Box(-0.125F, 0.785F, 1.36F, 0.125F, 1.035F, 1.361F, "black_concrete", PALE, true));
        boxes.add(new Box(-0.75F, 0.55F, 0.62F, -0.27F, 1.55F, 0.7F, "iron_block", SOOT, false));
        boxes.add(new Box(0.27F, 0.55F, 0.62F, 0.75F, 1.55F, 0.7F, "iron_block", SOOT, false));
        return List.copyOf(boxes);
    }

    private static List<Box> engine()
    {
        var boxes = new ArrayList<Box>();
        both(boxes, 1.15F, 0.12F, -2.1F, 1.95F, 1.05F, 2.1F, "polished_deepslate", SOOT);
        both(boxes, 1.1F, 0.001F, -1.7F, 1.9F, 1.2F, 1.7F, "deepslate_tiles", SOOT);
        both(boxes, 1.94F, 0.35F, -1.5F, 2.02F, 0.85F, 1.5F, "iron_block", BRASS);
        boxes.add(new Box(-1.2F, 0.5F, -2, 1.2F, 2.3F, 1.75F, "iron_block", SOOT, false));
        boxes.add(new Box(-1.26F, 2.1F, -2.06F, 1.26F, 2.36F, 1.81F, "cut_copper", BRASS, false));
        boxes.add(new Box(-1.26F, 0.98F, -2.06F, 1.26F, 1.2F, 1.81F, "cut_copper", BRASS, false));
        boxes.add(new Box(-0.5F, 1.25F, 1.76F, 0.5F, 2.05F, 1.86F, "blast_furnace_front_on", PALE, false));
        boxes.add(new Box(-0.95F, 2.36F, -0.9F, 0.95F, 3.3F, 1, "copper_block", BRASS, false));
        boxes.add(new Box(-0.7F, 3.3F, -0.65F, 0.7F, 3.5F, 0.7F, "cut_copper", BRASS, false));
        boxes.add(new Box(-0.28F, 2.55F, 0.6F, 0.28F, 3.11F, 3.3F, "polished_deepslate", SOOT, true));
        boxes.add(new Box(-0.38F, 2.45F, 2.9F, 0.38F, 3.21F, 3.35F, "iron_block", BRASS, true));
        boxes.add(new Box(-0.19F, 2.64F, 3.36F, 0.19F, 3.02F, 3.361F, "black_concrete", PALE, true));
        both(boxes, 0.5F, 2.36F, -1.75F, 0.95F, 4.1F, -1.3F, "deepslate_tiles", SOOT);
        both(boxes, 0.44F, 3.9F, -1.81F, 1.01F, 4.12F, -1.24F, "iron_block", BRASS);
        return List.copyOf(boxes);
    }

    private static List<Box> halo()
    {
        var boxes = new ArrayList<Box>();
        float wide = 0.44F, thick = 0.11F, in = 0.27F;
        for (int side = -1; side <= 1; side += 2)
        {
            float z = side * wide, x = side * wide, corner = side * (wide - 0.11F);
            boxes.add(new Box(-in, 0, Math.min(z, z - side * thick), in, 0.09F, Math.max(z, z - side * thick), "gold_block", PALE, false));
            boxes.add(new Box(Math.min(x, x - side * thick), 0, -in, Math.max(x, x - side * thick), 0.09F, in, "gold_block", PALE, false));
            both(boxes, in - 0.01F, 0.005F, corner - thick / 2, wide - 0.05F, 0.085F, corner + thick / 2, "gold_block", PALE);
        }
        return List.copyOf(boxes);
    }

    // Drawing ---------------------------------------------------------------------------------------------------------

    /** @param kick how far through the kick of a shot it is, from 0 to 1 */
    static void machine(boolean great, float kick, boolean hurt, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float back = kick <= 0 ? 0 : RECOILS * (great ? 2 : 1) * (kick < 0.2F ? kick / 0.2F : 1 - (kick - 0.2F) / 0.8F);
        submit(great ? ENGINE : GUN, back, hurt, poseStack, collector);
    }

    static void halo(boolean hurt, PoseStack poseStack, SubmitNodeCollector collector)
    {
        submit(HALO, 0, hurt, poseStack, collector);
    }

    static void shot(Breed.Shot shot, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float thick = shot.thick / 2, length = shot.length / 2;
        submit(List.of(new Box(-thick, -thick, -length, thick, thick, length, "white_concrete", shot.color, false)), 0, false, poseStack, collector);
    }

    private static void submit(List<Box> boxes, float back, boolean hurt, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        int overlay = OverlayTexture.pack(0F, hurt);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS), (pose, buffer) ->
        {
            for (var box : boxes)
            {
                var sprite = atlas.getSprite(Identifier.withDefaultNamespace("block/" + box.texture));
                for (var face : FACES)
                    face(box, box.kicks ? back : 0, face, sprite, overlay, pose, buffer);
            }
        });
    }

    /** Cuts a face where its texture ends, so that none is stretched. */
    private static void face(Box box, float back, int[][] face, TextureAtlasSprite sprite, int overlay, PoseStack.Pose pose, VertexConsumer buffer)
    {
        float[] low = { box.x0, box.y0, box.z0 - back }, high = { box.x1, box.y1, box.z1 - back };
        float across = Math.abs(along(face[1], high) - along(face[1], low)), up = Math.abs(along(face[2], high) - along(face[2], low));
        for (float left = 0; left < across; left++)
            for (float down = 0; down < up; down++)
            {
                float right = Math.min(across, left + 1), under = Math.min(up, down + 1);
                float[][] corners = { { left, under }, { right, under }, { right, down }, { left, down } };
                for (var corner : corners)
                {
                    var at = new float[3];
                    for (int axis = 0; axis < 3; axis++)
                        at[axis] = (face[0][axis] + face[1][axis] + face[2][axis] > 0 ? low[axis] : high[axis])
                                + (face[0][axis] == 0 ? 0 : (high[axis] - low[axis]) * face[0][axis]) + face[1][axis] * corner[0] + face[2][axis] * (up - corner[1]);
                    buffer.addVertex(pose, at[0], at[1], at[2]).setColor(0xFF000000 | box.tint).setUv(sprite.getU(corner[0] - left), sprite.getV(corner[1] - down))
                            .setOverlay(overlay).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, face[0][0], face[0][1], face[0][2]);
                }
            }
    }

    private static float along(int[] way, float[] at)
    {
        return way[0] * at[0] + way[1] * at[1] + way[2] * at[2];
    }
}
