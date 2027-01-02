package net.voxelindustry.voidheart.client.body.unfinished;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Bone;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Box;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Host;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Root;
import net.voxelindustry.voidheart.client.body.unfinished.OrganShape.Stir;
import net.voxelindustry.voidheart.common.content.body.unfinished.Growth;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What shows of Unfinished Flesh: the raw place at the nape that never closes, the organ grown last and the one it made wither. */
public class OrganLayer extends RenderLayer<AvatarRenderState, PlayerModel>
{
    public static final RenderStateDataKey<OrganLook> KEY = RenderStateDataKey.create(() -> MODID + ":organ");

    private static final RenderType SOLID = RenderTypes.entityCutout(texture("unfinished_flesh"));
    private static final RenderType LIT   = RenderTypes.eyes(texture("unfinished_flesh_lit"));

    private static final float PIXEL = 1 / 16F;
    /** What keeps a rim as wide as an arm inside that arm's own faces, in pixels. */
    private static final float DRAWN_IN = -0.04F;
    private static final float SWELLS_FROM = 0.25F;
    private static final int   WITHERED = 0x4A3B36;
    private static final float GLOWS = 0.72F, GLOW_PULSES = 0.2F, PULSE_PACE = 0.09F;

    private static final Map<Box, ModelPart.Cube> CUBES = new IdentityHashMap<>();

    /** A box where it stands this frame, as the game draws it only once everything is laid out. */
    private record Laid(PoseStack.Pose pose, ModelPart.Cube cube, int tint, float glow)
    {
    }

    public OrganLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer)
    {
        super(renderer);
    }

    private static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/body/" + name + ".png");
    }

    private static ModelPart.Cube cube(Box box)
    {
        Set<Direction> faces = box.wide() == 0 ? EnumSet.of(Direction.WEST) : EnumSet.allOf(Direction.class);
        float grown = box.skin() == OrganShape.Skin.RAW ? DRAWN_IN : 0;
        return new ModelPart.Cube(box.u(), box.v(), box.x(), box.y(), box.z(), box.wide(), box.high(), box.deep(), grown, grown, grown, false,
                OrganShape.SHEET, OrganShape.SHEET, faces);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot)
    {
        var look = state.getData(KEY);
        if (look == null || state.isInvisible)
            return;
        var laid = new ArrayList<Laid>();
        for (var root : OrganShape.NAPE)
            hang(pose, root, look, 0, 1, 0, 0, laid);
        if (look.old() != null)
        {
            float off = Math.max(0, look.since() - Growth.WITHERED);
            for (var root : OrganShape.of(look.old()))
                hang(pose, root, look, OrganShape.stages(look.old()), 1, Growth.withered(look.since()), OrganMotion.fallen(off), laid);
        }
        if (look.organ() != null && look.out() > 0)
            for (var root : OrganShape.of(look.organ()))
                hang(pose, root, look, OrganShape.stages(look.organ()), look.out(), 0, 0, laid);
        draw(pose, collector, light, laid);
    }

    private void hang(PoseStack pose, Root root, OrganLook look, int stages, float out, float withered, float fallen, List<Laid> laid)
    {
        var model = getParentModel();
        pose.pushPose();
        model.root().translateAndRotate(pose);
        pose.translate(0, fallen, 0);
        part(model, root.host()).translateAndRotate(pose);
        lay(pose, root, look, stages, out, withered, laid);
        pose.popPose();
    }

    private static ModelPart part(PlayerModel model, Host host)
    {
        return switch (host)
        {
            case HEAD -> model.head;
            case BODY -> model.body;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
        };
    }

    /** What grows on one of the player's own arms, in first person, where the pose is that arm's already. */
    public static void onOwnArm(PoseStack pose, SubmitNodeCollector collector, int light, OrganLook look, boolean right)
    {
        var laid = new ArrayList<Laid>();
        var host = right ? Host.RIGHT_ARM : Host.LEFT_ARM;
        if (look.old() != null && look.since() < Growth.WITHERED)
            for (var root : OrganShape.of(look.old()))
                if (root.host() == host)
                    lay(pose, root, look, OrganShape.stages(look.old()), 1, Growth.withered(look.since()), laid);
        if (look.organ() != null && look.out() > 0)
            for (var root : OrganShape.of(look.organ()))
                if (root.host() == host)
                    lay(pose, root, look, OrganShape.stages(look.organ()), look.out(), 0, laid);
        draw(pose, collector, light, laid);
    }

    private static void lay(PoseStack pose, Root root, OrganLook look, int stages, float out, float withered, List<Laid> laid)
    {
        pose.pushPose();
        if (look.slim() && root.host().isArm())
            pose.translate((root.host() == Host.RIGHT_ARM ? 1 : -1) * PIXEL, 0, 0);
        lay(pose, root.bone(), look, stages, out, withered, laid);
        pose.popPose();
    }

    private static void lay(PoseStack pose, Bone bone, OrganLook look, int stages, float share, float withered, List<Laid> laid)
    {
        float out = OrganMotion.out(bone.stage(), stages, share);
        if (out <= 0 || bone.stir() == Stir.LID && !OrganMotion.shut(bone.seed(), look.age()) && share >= 1)
            return;
        float age = look.age(), droop = bone.stage() > 0 ? OrganMotion.droop(withered) : 0;
        float xRot = bone.xRot() + droop, yRot = bone.yRot(), aside = 0;
        switch (bone.stir())
        {
            case EAR -> yRot += OrganMotion.twitch(bone.seed(), age) * bone.seed();
            case QUILL -> xRot += OrganMotion.bristle(look.hurt());
            case SAIL -> yRot *= OrganMotion.spread(bone.seed(), look.open(), age);
            case IRIS -> aside = OrganMotion.glance(bone.seed(), age);
            case NONE, LID, SAC -> {}
        }
        pose.pushPose();
        pose.translate((bone.x() + aside) * PIXEL, bone.y() * PIXEL, bone.z() * PIXEL);
        pose.rotate(Axis.ZP.rotation(bone.zRot()));
        pose.rotate(Axis.YP.rotation(yRot));
        pose.rotate(Axis.XP.rotation(xRot));
        pose.translate(0, bone.sinkY() * (1 - out) * PIXEL, bone.sinkZ() * (1 - out) * PIXEL);
        if (bone.swells())
        {
            float size = Mth.lerp(out, SWELLS_FROM, 1);
            pose.scale(size, size, size);
        }
        int tint = withered > 0 ? ARGB.srgbLerp(withered, -1, ARGB.opaque(WITHERED)) : -1;
        for (var box : bone.boxes())
            laid.add(new Laid(pose.last().copy(), CUBES.computeIfAbsent(box, OrganLayer::cube), tint, box.lit() ? glow(box, look) * (1 - withered) : 0));
        for (var next : bone.next())
            lay(pose, next, look, stages, share, withered, laid);
        pose.popPose();
    }

    private static float glow(Box box, OrganLook look)
    {
        if (box.skin() != OrganShape.Skin.ACID && box.skin() != OrganShape.Skin.ACID_LOW)
            return 1;
        return look.full() * look.full() * (GLOWS + GLOW_PULSES * Mth.sin(look.age() * PULSE_PACE));
    }

    private static void draw(PoseStack pose, SubmitNodeCollector collector, int light, List<Laid> laid)
    {
        if (laid.isEmpty())
            return;
        collector.submitCustomGeometry(pose, SOLID, (last, buffer) ->
        {
            for (var box : laid)
                box.cube().compile(box.pose(), buffer, light, OverlayTexture.NO_OVERLAY, box.tint());
        });
        if (laid.stream().noneMatch(box -> box.glow() > 0))
            return;
        collector.submitCustomGeometry(pose, LIT, (last, buffer) ->
        {
            for (var box : laid)
                if (box.glow() > 0)
                    box.cube().compile(box.pose(), buffer, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.white(box.glow()));
        });
    }
}
