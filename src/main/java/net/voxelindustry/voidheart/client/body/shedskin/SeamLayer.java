package net.voxelindustry.voidheart.client.body.shedskin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shedding;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The seam down the back of whoever has a Shed Skin on: a welt a pixel wide from their crown to their waist, standing as far off the body as a skin's outer
 * layer does, so that it shows over that and any armour covers it.
 */
public class SeamLayer extends RenderLayer<AvatarRenderState, PlayerModel>
{
    public static final RenderStateDataKey<Boolean> KEY = RenderStateDataKey.create(() -> MODID + ":seam");

    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/body/seam.png"));
    private static final int        SHEET = 16;
    /** How far past the body each welt stands, and sinks into it. */
    private static final float HEAD_OFF = 0.56F, BODY_OFF = 0.31F, SUNK = 0.2F;
    private static final float HEAD_BACK = 4, BODY_BACK = 2, WIDTH = 1;
    /** How far aside of the middle each row of it runs, down the head and then the body, in pixels. */
    private static final float[] HEAD_ROWS = {0, 0, 0.5F, 0.5F, 0, 0, -0.5F, 0}, BODY_ROWS = {0, 0, 0.5F, 0.5F, 0, -0.5F, -0.5F, 0, 0, 0.5F, 0};
    private static final int     CROWN_ROWS = 3;

    private static final List<ModelPart.Cube> HEAD = head(), BODY = rows(BODY_ROWS, 0, BODY_BACK, BODY_OFF);

    public SeamLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer)
    {
        super(renderer);
    }

    public static boolean shows(Player player, float partialTicks)
    {
        return Body.bears(player, BodyExtension.SHED_SKIN) && !Shedding.isOut(player) && !VoidArmorLook.of(player, partialTicks).shown();
    }

    private static List<ModelPart.Cube> head()
    {
        var cubes = rows(HEAD_ROWS, -8, HEAD_BACK, HEAD_OFF);
        cubes.add(welt(0, 9, -WIDTH / 2, -8 - HEAD_OFF, HEAD_BACK - CROWN_ROWS, WIDTH, HEAD_OFF + SUNK, CROWN_ROWS + HEAD_OFF));
        return cubes;
    }

    /** One box for each run of rows that keeps to the same side. */
    private static List<ModelPart.Cube> rows(float[] aside, int top, float back, float off)
    {
        var cubes = new ArrayList<ModelPart.Cube>();
        for (int from = 0, to; from < aside.length; from = to)
        {
            to = from + 1;
            while (to < aside.length && aside[to] == aside[from])
                to++;
            cubes.add(welt(from % 4 * 3, from, aside[from] - WIDTH / 2, top + from, back - SUNK, WIDTH, to - from, off + SUNK));
        }
        return cubes;
    }

    private static ModelPart.Cube welt(int u, int v, float x, float y, float z, float width, float height, float depth)
    {
        return new ModelPart.Cube(u, v, x, y, z, width, height, depth, 0, 0, 0, false, SHEET, SHEET, EnumSet.allOf(Direction.class));
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot)
    {
        if (!state.getDataOrDefault(KEY, false) || state.isInvisible)
            return;
        lay(pose, collector, light, getParentModel().head, HEAD);
        lay(pose, collector, light, getParentModel().body, BODY);
    }

    private void lay(PoseStack pose, SubmitNodeCollector collector, int light, ModelPart part, List<ModelPart.Cube> cubes)
    {
        pose.pushPose();
        getParentModel().root().translateAndRotate(pose);
        part.translateAndRotate(pose);
        collector.submitCustomGeometry(pose, TYPE, (last, buffer) ->
        {
            for (var cube : cubes)
                cube.compile(last, buffer, light, OverlayTexture.NO_OVERLAY, -1);
        });
        pose.popPose();
    }
}
