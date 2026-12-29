package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BudFall;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BudPosture;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBud;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A garden's bud: a stem broken out of the ground with a head bowed on the end of it, a sepal of its husk in each of its garden's three greens, dull amber
 * showing between them. Its head is built of whole lumps ({@link BudShape}), one shape for each size it swells through, and the stem is one run of rings, so
 * it bends without a gap.
 */
public class GardenBudRender extends EntityRenderer<GardenBud, GardenBudRender.State>
{
    private static final RenderType TYPE = GreatStemRender.SHEET;

    /** Where the husk, the seams and the split lie on its sheet. */
    static final int PATCH = 48, SEAM_U = 48, SPLIT_V = 48;

    /** How far its head swells, in pixels. */
    private static final float SWELLS = 1.3F;
    /** How bright its seams and its split are of themselves. */
    static final int           SEAM_LIGHT = 6, SPLIT_LIGHT = 9;
    /** How each sepal's green is shaded, so that three of one feed still tell apart, in percent. */
    static final int[]         SHADES = { 100, 88, 94 };
    /** How far its head sways, in degrees. */
    private static final float SWAYS = 1.6F;
    /** How thick its stem is as it breaks the ground, for a full grown one's. */
    private static final float THINNEST = 0.45F;
    /** What a husk and a stem brown to once cut, and what their seams dull to. */
    static final int           DEAD = 0xFFA07A48, DULL = 0xFF6A5030;
    /** How far a cut stem springs back up, how far it then hangs, in degrees, and how long each takes, in ticks. */
    private static final float SPRINGS = 28, WILTS = 150;
    private static final int   SPRINGING = 7, WILTING = 60;

    /** The shapes made so far, forgotten once there are too many. */
    private static final int                       KEPT   = 160;
    private static final Map<Shape, List<Lumps.Face<BudShape.Kind>>> SHAPES = new HashMap<>();

    /** @param size how wide it is, in quarters of a pixel from its middle */
    private record Shape(int size, int roll, int parted)
    {
    }

    public static class State extends EntityRenderState
    {
        BudPosture          posture = BudPosture.at(0, 0);
        List<Lumps.Face<BudShape.Kind>> shape   = List.of();
        float               yaw, cut, sway, twist, out;
        int                 seed;
        final Allele[]      feeds   = new Allele[3];
    }

    public GardenBudRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(GardenBud bud, State state, float partialTicks)
    {
        super.extractRenderState(bud, state, partialTicks);
        float grown = bud.grown(partialTicks), beat = bud.beat(partialTicks), age = bud.tickCount + partialTicks;
        state.posture = bud.posture(partialTicks);
        state.cut = bud.fallen(partialTicks);
        state.yaw = bud.yaw(partialTicks);
        state.seed = bud.seed();
        state.out = Math.clamp(grown / (BudPosture.GROWS * 0.1F), 0, 1);
        for (int i = 0; i < 3; i++)
            state.feeds[i] = bud.feed(i);
        boolean whole = state.cut < 0;
        state.sway = whole ? Mth.sin(age * 0.045F) * SWAYS : 0;
        state.twist = whole ? Mth.sin(age * 0.031F + 1) * SWAYS : 0;
        float swells = whole ? BudPosture.swell(grown, beat) * SWELLS * Math.min(1, state.posture.radius() / 10) : 0;
        float rolling = whole ? BudPosture.rolling(grown, beat) : -1;
        state.shape = shape(new Shape(Math.round((state.posture.radius() + swells) * 4), rolling < 0 ? -1 : Math.min(BudShape.ROLLS - 1, (int) (rolling * BudShape.ROLLS)),
                Mth.ceil(state.posture.parted() * BudShape.PARTS)));
    }

    private static List<Lumps.Face<BudShape.Kind>> shape(Shape shape)
    {
        if (SHAPES.size() > KEPT)
            SHAPES.clear();
        return SHAPES.computeIfAbsent(shape, missing -> BudShape.faces(missing.size / 4F, missing.roll, missing.parted));
    }

    /** Everything of it stands further out than its box, which is its stem's alone. */
    @Override
    protected AABB getBoundingBoxForCulling(GardenBud bud, float partialTicks)
    {
        return super.getBoundingBoxForCulling(bud, partialTicks).inflate(4, 2, 4);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        var stem = state.cut < 0 ? state.posture.bent(state.posture.bend() + state.sway) : wilted(state);
        float dead = state.cut < 0 ? 0 : Math.clamp(state.cut / WILTING, 0, 1);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> GreatStemRender.stem(pose, buffer, stem.stem(),
                Mth.lerp(state.posture.radius() / 16, THINNEST, 1), ARGB.linearLerp(dead, GlebeTints.feed(state.feeds[0]), DEAD), state.lightCoords));
        head(state, stem, poseStack, collector);
        poseStack.popPose();
        GreatStemRender.foot(poseStack, collector, state.feeds, state.seed, state.out, 1, dead, 0, state.lightCoords);
    }

    private static BudPosture wilted(State state)
    {
        float springs = Mth.smoothstep(Math.min(1, state.cut / SPRINGING)), wilts = Mth.smoothstep(Math.clamp((state.cut - SPRINGING) / WILTING, 0, 1));
        return state.posture.bent(Mth.lerp(wilts, Mth.lerp(springs, state.posture.bend(), state.posture.bend() * SPRINGS / 90), WILTS));
    }

    private static void head(State state, BudPosture stem, PoseStack poseStack, SubmitNodeCollector collector)
    {
        poseStack.pushPose();
        float dead = 0;
        if (state.cut < 0)
        {
            poseStack.translate(0, stem.up(1), stem.out(1));
            poseStack.rotate(Axis.XP.rotation(stem.over(1)));
            poseStack.rotate(Axis.YP.rotationDegrees(state.twist));
        }
        else
        {
            var fall = BudFall.at(state.cut, state.posture);
            dead = fall.dead();
            poseStack.translate(-fall.aside(), fall.up(), state.posture.headOut());
            poseStack.rotate(Axis.XP.rotationDegrees(fall.tipped()));
            poseStack.rotate(Axis.YP.rotationDegrees(-fall.rolled()));
            poseStack.translate(0, -state.posture.head() / 2, 0);
        }
        float browned = dead;
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            for (var face : state.shape)
                face(pose, buffer, state, face, browned);
        });
        poseStack.popPose();
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, State state, Lumps.Face<BudShape.Kind> face, float dead)
    {
        int color, light = state.lightCoords, u = PATCH / 2, v = 0;
        switch (face.kind())
        {
            case SEAM ->
            {
                color = ARGB.linearLerp(dead, -1, DULL);
                light = LightCoordsUtil.lightCoordsWithEmission(light, Math.round(SEAM_LIGHT * (1 - dead)));
                u += SEAM_U;
            }
            case SPLIT ->
            {
                color = ARGB.linearLerp(dead, -1, DULL);
                light = LightCoordsUtil.lightCoordsWithEmission(light, Math.round(SPLIT_LIGHT * (1 - dead)));
                v = SPLIT_V;
            }
            default -> color = ARGB.linearLerp(dead, ARGB.scaleRGB(GlebeTints.feed(state.feeds[face.kind().ordinal()]), SHADES[face.kind().ordinal()] / 100F), DEAD);
        }
        LumpRender.face(pose, buffer, face, u, v, color, light);
    }
}
