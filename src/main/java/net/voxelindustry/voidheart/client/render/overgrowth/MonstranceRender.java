package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.invasion.overgrowth.KindTally;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.MonstranceOpening;
import net.voxelindustry.voidheart.common.invasion.overgrowth.MonstrancePosture;
import net.voxelindustry.voidheart.common.invasion.overgrowth.MonstranceWithering;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.client.render.overgrowth.LumpRender.PX;

/**
 * A Monstrance: one lidded eye in rings of filaments that turn against each other, the three torn sepals of its bud behind it, and round it a petal for
 * each kind taken, in that kind's own hide. The room left in the wheel is what it still lacks. It is all drawn in the flower's own frame, Y ahead of it
 * and -Z up.
 */
public class MonstranceRender extends EntityRenderer<Monstrance, MonstranceRender.State>
{
    private static final RenderType HUSK  = GreatStemRender.SHEET;
    static final RenderType         HEART = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/monstrance"));
    /** Both with their colour gone, its own in steps, its eye clouded further over at each. */
    private static final RenderType   HUSK_DULL  = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/garden_bud_dull"));
    private static final RenderType[] HEART_DULL = new RenderType[Dulling.STAGES + 1];

    static
    {
        HEART_DULL[0] = HEART;
        for (int stage = 1; stage <= Dulling.STAGES; stage++)
            HEART_DULL[stage] = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/monstrance_dull_" + stage));
    }

    /** The middles of its sheet's patches: its iris, the white and the dark of its eye, the dark its rings stand in. */
    static final int         IRIS_U = 16, WHITE_U = 48, DARK_U = 80, EYE_V = 16, THROAT_U = 24, THROAT_V = 56, LID_U = 72, LASH_U = 16, LASH_V = 96;
    /** Where the two filaments lie on it, down the sheet, how wide and how long they are there, and the bead on their ends. */
    static final int         THREAD_U = 96, THREAD_WIDE = 4, THREAD_LONG = 32, BEAD_U = 112;

    /** How bright its iris, what rims it and the beads on its filaments are of themselves. */
    static final int           IRIS_LIGHT = 9, RIM_LIGHT = 3, BEAD_LIGHT = 8;
    /** What of a husk's green its cup keeps, and how dark the inside of its sepals and what rims its iris are. */
    private static final float CUP_SHADE = 0.86F;
    private static final int   INNER_TINT = 0xFF94808A, RIM_TINT = 0xFF8A7A66;
    private static final float RIM_SHADE = 0.8F;

    /** How far each stretch of a torn sepal bends back from the last, in degrees. */
    private static final float[] PEELS = { 62, 34, 26, 20 };
    /** How far its lids go open, in degrees, and how far ahead of its dark the middle of its eye is, for how wide it is. */
    private static final float UPPER = 58, LOWER = 48, PROUD = 0.3F;

    /** How many rings it has as it opens; it grows another at each size. */
    private static final int   RINGS = 2;
    /** How many filaments its first ring has and how many more each next, how long they are and how much longer each next, in pixels. */
    private static final int   THREADS = 14, THREADS_MORE = 7;
    private static final float LONG = 9, LONGER = 2.6F, APART = 1.5F;
    /** How far forward the filaments of its first and its last ring stand, how far their ends bend back out, and crushed ones stand, in radians. */
    private static final float STANDS = 0.95F, LIES = 0.24F, BENDS = 0.5F, CRUSHED = 1.45F;
    private static final float CRUSHED_LONG = 0.4F, SPREAD = 0.62F;
    /** How fast its rings turn, each against the last, in degrees a tick. */
    private static final float TURNS = 0.22F;

    /** Half as wide as its petals are and how far round its heart their feet are inside its dark, in pixels. */
    private static final int[] HALVES = { 5, 6, 7, 8, 9 };
    private static final int   ROOTED = 4, AHEAD = 5;
    /** How uneven they are in length, and how far their edges stand up from the middle, for their width. */
    private static final float UNEVEN = 0.32F, GUTTER = 0.22F;
    /** How far they sway, in radians, and how dark one still wet is. */
    private static final float SWAYS = 0.05F;
    private static final int   WET = 0xFFB06070;

    /** How soon a flinch draws it in, how long that holds and how long all of it takes, in ticks. */
    private static final float DRAWN_BY = 4, HOLDS = 18;
    /** How often it blinks, roughly, and how long a blink takes, in ticks. */
    private static final int   BLINKS = 131, BLINK = 9;
    /** How much of the way a clouded eye's lids sink, and how far a petal with no colour left is drawn in. */
    private static final float HEAVY = 0.42F, LIMP = 0.16F;

    /** What the hole its eye leaves is tinted, how far back in it that sinks, and under what size nothing of it is drawn, in pixels. */
    private static final int   HOLE_TINT = 0xFF2A2430;
    private static final float SINKS = 9;
    private static final int   GONE = 3;
    /** What its stem browns to as it dries, and how much of its size its shrivelled head keeps. */
    private static final int   DRIED = 0xFF94704C;
    private static final float SHRIVELS = 0.62F;
    /** How high its head still is as it breaks on the ground and how far out it is thrown, in blocks, and how far over it tips, in radians. */
    private static final float LANDS = 0.4F, TUMBLES = 0.7F, TIPS = 0.6F;
    /** How far a falling petal is carried out and swings, in blocks, how far it rocks, in radians, and how flat it lies in the end. */
    private static final float CARRIED = 0.9F, SWINGS = 0.55F, ROCKS = 0.5F, FLAT = 0.16F;
    /** How far under its heart it looks for ground, how far off that a petal lies, in blocks, and how long the last of them take to go, in ticks. */
    private static final int   DOWN = 14;
    private static final float OFF = 0.03F, GOES = 26;
    /** How far over what grows round its foot one lies while that stands, in blocks, and when that has fallen from under it, in ticks. */
    private static final float OVER = 0.34F, SETTLES = 110, SETTLED = 60;

    private static final Map<Integer, List<Lumps.Face<BudShape.Kind>>>   ROOTS = new HashMap<>();
    private static final Map<Integer, List<Lumps.Face<HeartLumps.Kind>>> CUPS = new HashMap<>(), BALLS = new HashMap<>(), UPPERS = new HashMap<>(), LOWERS = new HashMap<>();
    private static final List<List<List<Lumps.Face<BudShape.Kind>>>>     SEPALS = new ArrayList<>();

    /** @param falls where it is once it has let go, or null */
    record Petal(RenderType type, PetalSpine.Row[] rows, float half, int length, int tint, @Nullable Fall falls)
    {
    }

    /** Where the middle of a petal that has let go is, {@code of} that being where it is along its rows, and how it is turned. */
    record Fall(Vector3f at, Quaternionf turned, Vector3f of)
    {
    }

    public static class State extends EntityRenderState
    {
        MonstrancePosture posture = MonstrancePosture.at(0, 0, 0);
        float             yaw, age, time, drawn, lids, eyeYaw, eyeUp, dull, open, knit, fed, spun, dried, crumbled, dropped;
        int               seed;
        final Allele[]    feeds  = new Allele[3];
        List<Petal>       petals = List.of();
    }

    public MonstranceRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    public static void register()
    {
        PetalTextures.register();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(Monstrance monstrance, State state, float partialTicks)
    {
        super.extractRenderState(monstrance, state, partialTicks);
        state.posture = monstrance.posture(partialTicks);
        state.yaw = monstrance.yaw(partialTicks);
        state.age = monstrance.age(partialTicks);
        state.time = monstrance.tickCount + partialTicks;
        state.seed = monstrance.seed();
        state.eyeYaw = monstrance.eyeYaw(partialTicks);
        state.eyeUp = monstrance.eyeUp(partialTicks);
        for (int i = 0; i < 3; i++)
            state.feeds[i] = monstrance.feed(i);
        state.drawn = drawn(monstrance.flinch(partialTicks));
        state.dull = monstrance.dull(partialTicks);
        state.open = monstrance.open(partialTicks);
        state.knit = monstrance.knit(partialTicks);
        state.fed = monstrance.fed(partialTicks);
        state.spun = monstrance.spun(partialTicks);
        float withers = monstrance.withers(partialTicks);
        state.dried = withers < 0 ? 0 : MonstranceWithering.dried(monstrance.petals().size(), withers);
        state.dropped = withers < 0 ? 0 : MonstranceWithering.dropped(monstrance.petals().size(), withers);
        state.crumbled = withers < 0 ? 0 : MonstranceWithering.crumbled(monstrance.petals().size(), withers);
        state.lids = MonstranceOpening.lids(state.age) * (1 - blink(state.time)) * Math.max(0, 1 - state.drawn * 1.6F) * (1 - HEAVY * Dulling.eye(state.dull) / Dulling.STAGES);
        petals(monstrance, state, partialTicks);
    }

    private static float drawn(float flinch)
    {
        if (flinch >= Monstrance.FLINCHES)
            return 0;
        return flinch < HOLDS ? Mth.smoothstep(Math.min(1, flinch / DRAWN_BY)) : 1 - Mth.smoothstep(Math.min(1, (flinch - HOLDS) / (Monstrance.FLINCHES - HOLDS)));
    }

    /** Now and then its lids shut for a moment, not always as long after the last. */
    private static float blink(float time)
    {
        float at = (time + Mth.sin(time / BLINKS) * BLINKS * 0.3F) % BLINKS;
        return at < BLINK ? Mth.sin(Mth.PI * at / BLINK) : 0;
    }

    private static void petals(Monstrance monstrance, State state, float partialTicks)
    {
        var kinds = monstrance.petals();
        state.petals = new ArrayList<>(kinds.size());
        float size = state.posture.size();
        // Painted for the size it has or is growing to, so its pixels stay the world's
        int stage = Mth.ceil(size - 1.0E-3F), half = HALVES[stage];
        float throat = MonstrancePosture.throat(size), across = MonstrancePosture.reach(size) / MonstrancePosture.reach(stage);
        for (int i = 0; i < kinds.size(); i++)
        {
            int seed = state.seed * 31 + i * 7919;
            float odd = (Math.floorMod(seed / 13, 201) - 100) / 100F, root = throat - ROOTED;
            int length = Math.round((MonstrancePosture.reach(stage) * 16 - MonstrancePosture.throat(stage) + ROOTED) * (1 - UNEVEN * Math.floorMod(seed / 5, 101) / 100F));
            float unrolled = Mth.smoothstep(monstrance.unrolled(i, partialTicks));
            float sway = Mth.sin(state.time * 0.04F + i * 1.9F) * SWAYS * (1 - state.drawn);
            float angle = i * Mth.TWO_PI / KindTally.PETALS;
            float drawn = Math.max(state.drawn, Mth.smoothstep(Dulling.petal(state.dull, angle)) * LIMP);
            int gone = Math.round(Dulling.petal(state.dull, angle) * PetalPaint.DULLED);
            var rows = PetalSpine.rows(angle, root / across, AHEAD / across, length, odd, unrolled, drawn, sway);
            float fallen = MonstranceWithering.fallen(i, kinds.size(), monstrance.withers(partialTicks));
            var falls = fallen <= 0 ? null : falls(monstrance, state, rows, angle, odd, fallen, across, partialTicks);
            if (falls != null)
                for (int row = 0; row < rows.length; row++)
                    rows[row] = rows[row].flat(falls.of.y * 16, Mth.lerp(fallen, 1, FLAT));
            state.petals.add(new Petal(PetalTextures.of(monstrance.level(), kinds.get(i), half, length, seed, gone), rows, half, length, ARGB.linearLerp(unrolled * unrolled, WET, -1), falls));
        }
    }

    /** Rocks down to the ground, out from under where it hung, and lies there until the last of its stem goes. */
    private static Fall falls(Monstrance monstrance, State state, PetalSpine.Row[] rows, float angle, float odd, float fallen, float across, float partialTicks)
    {
        var stem = state.posture.stem();
        var middle = rows[rows.length / 2];
        var of = new Vector3f(middle.x(), middle.y(), middle.z()).div(16);
        var hung = new Quaternionf().rotationX(stem.over(1));
        var from = hung.transform(new Vector3f(of).mul(across)).add(0, stem.up(1), stem.out(1));
        var out = hung.transform(new Vector3f(Mth.sin(angle), 0.6F, -Mth.cos(angle)));
        out.y = 0;
        if (out.lengthSquared() > 1.0E-4F)
            out.normalize();
        var to = new Vector3f(from).fma(CARRIED * (1 + odd * 0.5F), out);
        var turned = new Vector3f(to).rotateY(-state.yaw * Mth.DEG_TO_RAD);
        var foot = monstrance.getPosition(partialTicks);
        double ground = monstrance.staged() ? foot.y : ground(monstrance.level(), foot.x + turned.x, foot.y + turned.y, foot.z + turned.z);
        to.y = (float) (ground - foot.y) + OFF + (Math.floorMod(Math.round(odd * 100), 7)) * 0.004F;
        if (!monstrance.staged() && monstrance.level().getBlockState(BlockPos.containing(foot.x + turned.x, ground + 0.1, foot.z + turned.z)).getBlock() instanceof VerdureBlock)
            to.y += OVER * (1 - Mth.smoothstep(Math.clamp((monstrance.withers(partialTicks) - SETTLES) / SETTLED, 0, 1)));
        float swings = Mth.sin(fallen * Mth.PI * 2.5F) * SWINGS * (1 - fallen), drops = (float) Math.pow(fallen, 1.7);
        var at = new Vector3f(Mth.lerp(fallen, from.x, to.x) - out.z * swings, Mth.lerp(drops, from.y, to.y), Mth.lerp(fallen, from.z, to.z) + out.x * swings);
        float left = monstrance.withersFor(partialTicks);
        if (left < GOES)
            at.y -= Mth.smoothstep(1 - Math.max(0, left) / GOES) * 0.5F;
        var lies = new Quaternionf().rotationY(odd * 0.8F);
        return new Fall(at, hung.slerp(lies, Mth.smoothstep(Math.min(1, fallen * 1.15F))).rotateX(Mth.sin(fallen * Mth.PI * 3) * ROCKS * (1 - fallen)), of);
    }

    private static double ground(Level level, double x, double y, double z)
    {
        var at = BlockPos.containing(x, y, z).mutable();
        for (int i = 0; i < DOWN; i++, at.move(Direction.DOWN))
        {
            var shape = level.getBlockState(at).getCollisionShape(level, at);
            if (!shape.isEmpty())
                return at.getY() + shape.max(Direction.Axis.Y);
        }
        return at.getY();
    }

    /** Its flower stands far out from its box, which is its stem's alone. */
    @Override
    protected AABB getBoundingBoxForCulling(Monstrance monstrance, float partialTicks)
    {
        return super.getBoundingBoxForCulling(monstrance, partialTicks).inflate(8, 8, 8);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        var stem = state.posture.stem();
        float thick = state.posture.thick();
        int light = state.lightCoords;
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        collector.submitCustomGeometry(poseStack, HUSK, (pose, buffer) -> GreatStemRender.stem(pose, buffer, stem, thick, stemTint(state, false), light));
        if (state.dull > 0)
            collector.submitCustomGeometry(poseStack, HUSK_DULL, (pose, buffer) -> GreatStemRender.stem(pose, buffer, stem, thick, stemTint(state, true), light));
        if (state.fed > 0.5F)
            WoundRender.climbs(poseStack, collector, stem, thick, state.time);
        for (var petal : state.petals)
            if (petal.falls != null)
                fallen(poseStack, collector, state, petal);
        poseStack.pushPose();
        // Its neck gives way first, and its head drops, tipping forward, and breaks on the ground
        poseStack.translate(0, Mth.lerp(state.dropped * state.dropped, stem.up(1), LANDS), stem.out(1) + state.dropped * TUMBLES);
        poseStack.rotate(Axis.XP.rotation(stem.over(1) + state.dropped * TIPS));
        float keeps = Mth.lerp(Mth.smoothstep(state.dried), 1, SHRIVELS);
        poseStack.scale(keeps, keeps, keeps);
        if (state.dropped < 1)
            flower(state, poseStack, collector, light);
        poseStack.popPose();
        poseStack.popPose();
        GreatStemRender.foot(poseStack, collector, state.feeds, state.seed, 1 - state.crumbled, 1 + (thick - 1) * 0.7F, state.dried, state.dull, light);
    }

    private static void flower(State state, PoseStack poseStack, SubmitNodeCollector collector, int light)
    {
        sepals(state, poseStack, collector);
        heart(state, poseStack, collector);
        collector.submitCustomGeometry(poseStack, HEART, (pose, buffer) -> filaments(pose, buffer, state, false));
        if (state.dull > 0)
            collector.submitCustomGeometry(poseStack, HEART_DULL[Dulling.STAGES], (pose, buffer) -> filaments(pose, buffer, state, true));
        if (state.open > 0 && state.knit > 0)
            collector.submitCustomGeometry(poseStack, WoundRender.LIT, (pose, buffer) -> knit(pose, buffer, state));
        float grown = MonstrancePosture.reach(state.posture.size()) / MonstrancePosture.reach(Mth.ceil(state.posture.size() - 1.0E-3F));
        poseStack.scale(grown, grown, grown);
        for (var petal : state.petals)
            if (petal.falls == null)
                collector.submitCustomGeometry(poseStack, petal.type, (pose, buffer) -> petal(pose, buffer, petal, light));
    }

    private static void fallen(PoseStack poseStack, SubmitNodeCollector collector, State state, Petal petal)
    {
        float grown = MonstrancePosture.reach(state.posture.size()) / MonstrancePosture.reach(Mth.ceil(state.posture.size() - 1.0E-3F));
        poseStack.pushPose();
        poseStack.translate(petal.falls.at.x, petal.falls.at.y, petal.falls.at.z);
        poseStack.rotate(petal.falls.turned);
        poseStack.scale(grown, grown, grown);
        poseStack.translate(-petal.falls.of.x, -petal.falls.of.y, -petal.falls.of.z);
        collector.submitCustomGeometry(poseStack, petal.type, (pose, buffer) -> petal(pose, buffer, petal, state.lightCoords));
        poseStack.popPose();
    }

    /** Its founder's green, gone from the cut in it outward. */
    private static GreatStemRender.Tint stemTint(State state, boolean dull)
    {
        int green = GlebeTints.feed(state.feeds[0]);
        if (state.dull <= 0)
            return (ring, side) -> green;
        var stem = state.posture.stem();
        float farthest = stem.length() - BarrenGraftRender.CUT;
        int brown = ARGB.linearLerp(state.dried, -1, DRIED), left = Mth.ceil((1 - state.crumbled) * GreatStemRender.RINGS);
        if (state.dried > 0)
            return new GreatStemRender.Tint()
            {
                @Override
                public int at(int ring, int side)
                {
                    return dull && ring < left ? brown : 0;
                }

                @Override
                public int ends()
                {
                    return left;
                }

                @Override
                public int end()
                {
                    return brown;
                }
            };
        return (ring, side) ->
        {
            float along = (ring + 0.5F) / GreatStemRender.RINGS;
            float gone = Dulling.stem(state.dull, Math.abs(along * stem.length() - BarrenGraftRender.CUT), farthest, ring * 4 + side);
            if (gone >= 1 != dull)
                return 0;
            return dull ? -1 : ARGB.linearLerp(gone, green, Dulling.GREY);
        };
    }

    // What its bud leaves

    private static void sepals(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (SEPALS.isEmpty())
            for (int sepal = 0; sepal < 3; sepal++)
            {
                var bands = new ArrayList<List<Lumps.Face<BudShape.Kind>>>();
                for (int band = 0; band < BudShape.BANDS; band++)
                    bands.add(BudShape.torn(sepal, band));
                SEPALS.add(bands);
            }
        for (int sepal = 0; sepal < 3; sepal++)
        {
            float torn = MonstranceOpening.sepal(sepal, state.age) * (1 - state.drawn * 0.3F) + Mth.sin(state.time * 0.05F + sepal * 2) * 0.012F * MonstranceOpening.lids(state.age);
            float way = BudShape.way(sepal), outX = Mth.sin(way), outZ = -Mth.cos(way);
            // Across the way it peels, turning what is ahead outward
            var hinge = Axis.of(new Vector3f(outZ, 0, -outX));
            poseStack.pushPose();
            for (int band = 0; band < BudShape.BANDS; band++)
            {
                float far = BudShape.hinge(band) * PX, up = BudShape.CUTS[band] * PX;
                poseStack.translate(outX * far, up, outZ * far);
                poseStack.rotate(hinge.rotationDegrees(PEELS[band] * torn));
                poseStack.translate(-outX * far, -up, -outZ * far);
                // Its root lies in the cup, where only the eye hid it
                int hole = band == 0 && state.open > 0 ? MonstrancePosture.eye(state.posture.size()) : 0, of = sepal;
                var faces = hole > 0 ? ROOTS.computeIfAbsent(hole << 2 | sepal, missing -> BudShape.rooted(of, PEELS[0], hole)) : SEPALS.get(sepal).get(band);
                collector.submitCustomGeometry(poseStack, HUSK, (pose, buffer) ->
                {
                    for (var face : faces)
                        husk(pose, buffer, state, face, false);
                });
                if (state.dull > 0)
                    collector.submitCustomGeometry(poseStack, HUSK_DULL, (pose, buffer) ->
                    {
                        for (var face : faces)
                            husk(pose, buffer, state, face, true);
                    });
            }
            poseStack.popPose();
        }
    }

    private static void husk(PoseStack.Pose pose, VertexConsumer buffer, State state, Lumps.Face<BudShape.Kind> face, boolean dull)
    {
        if (dull != Dulling.sepal(state.dull, face.hashCode()))
            return;
        int middle = GardenBudRender.PATCH / 2, light = state.lightCoords;
        switch (face.kind())
        {
            case SEAM -> LumpRender.face(pose, buffer, face, middle + GardenBudRender.SEAM_U, 0, -1, dull ? light : LightCoordsUtil.lightCoordsWithEmission(light, GardenBudRender.SEAM_LIGHT));
            case SPLIT -> LumpRender.face(pose, buffer, face, middle, GardenBudRender.SPLIT_V, -1, light);
            case INNER -> LumpRender.face(pose, buffer, face, middle, GardenBudRender.SPLIT_V, INNER_TINT, light);
            default -> LumpRender.face(pose, buffer, face, middle, 0, dull ? ARGB.scaleRGB(-1, GardenBudRender.SHADES[face.kind().ordinal()] / 100F) : green(state, face.kind().ordinal(), 1), light);
        }
    }

    private static int green(State state, int strain, float shade)
    {
        return ARGB.scaleRGB(GlebeTints.feed(state.feeds[strain]), GardenBudRender.SHADES[strain] / 100F * shade);
    }

    // Its eye

    private static void heart(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        int radius = MonstrancePosture.eye(state.posture.size()), light = state.lightCoords;
        int throat = Math.round(MonstrancePosture.throat(state.posture.size())), hollow = state.open > 0 ? radius : 0;
        var cup = CUPS.computeIfAbsent(throat << 8 | hollow, missing -> HeartLumps.cup(throat, hollow));
        collector.submitCustomGeometry(poseStack, Dulling.sepal(state.dull, 0) ? HUSK_DULL : HUSK, (pose, buffer) -> lumps(pose, buffer, state, cup, true, light));
        collector.submitCustomGeometry(poseStack, HEART_DULL[Dulling.rings(state.dull)], (pose, buffer) -> lumps(pose, buffer, state, cup, false, light));

        if (state.open > 0.7F && state.knit < 1)
        {
            int right = Mth.sign(Math.round(state.eyeYaw / 10)), up = Mth.sign(Math.round(state.eyeUp / 10));
            collector.submitCustomGeometry(poseStack, WoundRender.LIT, (pose, buffer) -> WoundRender.eyes(pose, buffer, hollow, state.open, state.knit, state.time, right, up));
        }
        // It draws back into the dark of its cup, smaller by whole pixels
        float sinks = Mth.smoothstep(state.open);
        int kept = Math.round(radius * (1 - sinks));
        if (kept < GONE)
            return;
        poseStack.pushPose();
        poseStack.translate(0, (HeartLumps.THROAT + kept * PROUD - sinks * SINKS) * PX, 0);
        ball(state, poseStack, collector, kept);
        poseStack.popPose();
    }

    private static void ball(State state, PoseStack poseStack, SubmitNodeCollector collector, int radius)
    {
        int light = state.lightCoords;
        lid(state, poseStack, collector, UPPERS.computeIfAbsent(radius, missing -> HeartLumps.lid(missing, true)), -UPPER * state.lids);
        lid(state, poseStack, collector, LOWERS.computeIfAbsent(radius, missing -> HeartLumps.lid(missing, false)), LOWER * state.lids);
        poseStack.rotate(Axis.ZP.rotationDegrees(state.eyeYaw));
        poseStack.rotate(Axis.XP.rotationDegrees(-state.eyeUp));
        var ball = BALLS.computeIfAbsent(radius, HeartLumps::ball);
        collector.submitCustomGeometry(poseStack, HEART_DULL[Dulling.eye(state.dull)], (pose, buffer) -> lumps(pose, buffer, state, ball, false, light));
    }

    private static void lid(State state, PoseStack poseStack, SubmitNodeCollector collector, List<Lumps.Face<HeartLumps.Kind>> lid, float turned)
    {
        poseStack.pushPose();
        poseStack.rotate(Axis.XP.rotationDegrees(turned));
        collector.submitCustomGeometry(poseStack, HEART_DULL[Dulling.rings(state.dull)], (pose, buffer) -> lumps(pose, buffer, state, lid, false, state.lightCoords));
        poseStack.popPose();
    }

    /** An eye like its own, for whatever else of it looks about. */
    static void eye(PoseStack.Pose pose, VertexConsumer buffer, List<Lumps.Face<HeartLumps.Kind>> ball, int light)
    {
        lumps(pose, buffer, null, ball, false, light);
    }

    /** Those of its lumps that are drawn off one of the two sheets: its husk's greens or its own. */
    private static void lumps(PoseStack.Pose pose, VertexConsumer buffer, @Nullable State state, List<Lumps.Face<HeartLumps.Kind>> faces, boolean husk, int light)
    {
        // What glows in it goes out as it clouds over
        float glows = state == null ? 1 : 1 - (float) Dulling.eye(state.dull) / Dulling.STAGES;
        for (var face : faces)
            switch (face.kind())
            {
                case CUP ->
                {
                    if (husk)
                        LumpRender.face(pose, buffer, face, GardenBudRender.PATCH / 2F, GardenBudRender.PATCH / 2F, 0, Dulling.sepal(state.dull, 0) ? -1 : green(state, 0, CUP_SHADE), light);
                }
                case LID -> own(pose, buffer, face, LID_U, THROAT_V, light, husk);
                case THROAT -> own(pose, buffer, face, THROAT_U, THROAT_V, light, husk);
                case LASH -> own(pose, buffer, face, LASH_U, LASH_V, light, husk);
                case HOLE -> own(pose, buffer, face, DARK_U, EYE_V, light, husk, HOLE_TINT);
                case PUPIL -> own(pose, buffer, face, DARK_U, EYE_V, light, husk);
                case WHITE -> own(pose, buffer, face, WHITE_U, EYE_V, light, husk);
                case RIM -> own(pose, buffer, face, IRIS_U, EYE_V, LightCoordsUtil.lightCoordsWithEmission(light, Math.round(RIM_LIGHT * glows)), husk, glows > 0 ? RIM_TINT : ARGB.scaleRGB(-1, RIM_SHADE));
                case IRIS -> own(pose, buffer, face, IRIS_U, EYE_V, LightCoordsUtil.lightCoordsWithEmission(light, Math.round(IRIS_LIGHT * glows)), husk);
            }
    }

    private static void own(PoseStack.Pose pose, VertexConsumer buffer, Lumps.Face<HeartLumps.Kind> face, int u, int v, int light, boolean husk)
    {
        own(pose, buffer, face, u, v, light, husk, -1);
    }

    private static void own(PoseStack.Pose pose, VertexConsumer buffer, Lumps.Face<HeartLumps.Kind> face, int u, int v, int light, boolean husk, int tint)
    {
        if (!husk)
            LumpRender.face(pose, buffer, face, u, v, 0, tint, light);
    }

    // Its rings

    private static void filaments(PoseStack.Pose pose, VertexConsumer buffer, State state, boolean dull)
    {
        int lit = dull ? state.lightCoords : LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, BEAD_LIGHT);
        threads(state, (ring, rings, i, way, foot, length, lift, bends, bent) ->
        {
            if (bent <= 0 && Dulling.thread(state.dull, (float) ring / rings, i + ring * 101) == dull)
                thread(pose, buffer, way, foot, length, lift, bends, ring % 2, state.lightCoords, lit);
        });
    }

    /** Those of them bent over the hole its eye left. */
    private static void knit(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        float shut = Mth.smoothstep(Math.max(0, state.knit - 1)), hole = MonstrancePosture.eye(state.posture.size());
        threads(state, (ring, rings, i, way, foot, length, lift, bends, bent) ->
        {
            if (bent > 0)
                WoundRender.thread(pose, buffer, stood(way, foot, length, lift, bends), WoundKnit.laid(way, foot, hole, ring, rings, i, shut), bent, shut, ring % 2, state.lightCoords);
        });
    }

    private interface Thread
    {
        void at(int ring, int rings, int thread, float way, float foot, float length, float lift, float bends, float bent);
    }

    private static void threads(State state, Thread each)
    {
        float size = state.posture.size();
        int rings = Mth.ceil(RINGS + size - 1.0E-3F);
        for (int ring = 0; ring < rings; ring++)
        {
            // Those it opens with spring out as it does, each later one as it grows to the size that has it
            float sprung = ring < RINGS ? MonstranceOpening.ring(ring, state.age) : MonstranceOpening.sprung(RINGS + size - ring);
            int threads = THREADS + ring * THREADS_MORE;
            float stands = Mth.lerp(ring / Math.max(1, RINGS + size - 1), STANDS, LIES);
            float foot = MonstrancePosture.eye(size) + 1 + ring * APART, length = LONG + ring * LONGER;
            float turned = state.spun * TURNS * (ring % 2 == 0 ? 1 : -1) / (1 + ring * 0.35F) * Mth.DEG_TO_RAD;
            for (int i = 0; i < threads; i++)
            {
                float odd = Mth.sin(i * 12.9898F + ring * 78.233F), way = turned + (i + odd * 0.25F * (1 - sprung * 0.6F)) * Mth.TWO_PI / threads;
                float lift = Mth.lerp(sprung, CRUSHED + odd * 0.3F, stands + odd * 0.07F) + state.drawn * 0.7F + Mth.sin(state.time * 0.07F + i * 0.8F + ring) * 0.03F;
                float bent = state.open <= 0 || state.knit <= 0 ? 0 : WoundKnit.bent(ring, rings, i, threads, Math.min(1, state.knit));
                each.at(ring, rings, i, way, foot, length * Mth.lerp(sprung, CRUSHED_LONG, 1) * (1 + odd * 0.08F), lift, BENDS * sprung * (1 - state.drawn), bent);
            }
        }
    }

    /** Where the foot, the bend and the end of one standing up are, three numbers each. */
    private static float[] stood(float way, float foot, float length, float lift, float bends)
    {
        float sin = Mth.sin(way), cos = Mth.cos(way), x = sin * foot, y = HeartLumps.THROAT - 1, z = -cos * foot;
        var at = new float[9];
        for (int stretch = 0; ; stretch++)
        {
            at[stretch * 3] = x;
            at[stretch * 3 + 1] = y;
            at[stretch * 3 + 2] = z;
            if (stretch == 2)
                return at;
            float to = lift - stretch * bends, long_ = length * (stretch == 0 ? SPREAD : 1 - SPREAD), out = Mth.cos(to);
            x += sin * out * long_;
            y += Mth.sin(to) * long_;
            z -= cos * out * long_;
        }
    }

    /** One filament out of the dark round its eye: a straight stretch, one bent back out, and a bead on the end. */
    static void thread(PoseStack.Pose pose, VertexConsumer buffer, float way, float foot, float length, float lift, float bends, int kind, int light, int lit)
    {
        float sin = Mth.sin(way), cos = Mth.cos(way), x = sin * foot, y = HeartLumps.THROAT - 1, z = -cos * foot;
        float u = THREAD_U + kind * THREAD_WIDE;
        for (int stretch = 0; stretch < 2; stretch++)
        {
            float at = lift - stretch * bends, long_ = length * (stretch == 0 ? SPREAD : 1 - SPREAD), out = Mth.cos(at), up = Mth.sin(at);
            float toX = x + sin * out * long_, toY = y + up * long_, toZ = z - cos * out * long_;
            float v0 = stretch == 0 ? 0 : THREAD_LONG * SPREAD, v1 = stretch == 0 ? THREAD_LONG * SPREAD : THREAD_LONG;
            rod(pose, buffer, x, y, z, toX, toY, toZ, cos, 0, sin, -up * sin, out, up * cos, 0.5F, u, v0, v1, light, false);
            x = toX;
            y = toY;
            z = toZ;
            if (stretch == 1)
                rod(pose, buffer, x - sin * out * 0.6F, y - up * 0.6F, z + cos * out * 0.6F, x + sin * out * 1.4F, y + up * 1.4F, z - cos * out * 1.4F, cos, 0, sin, -up * sin, out, up * cos,
                        1, BEAD_U, 0, 2, lit, true);
        }
    }

    /** A square rod from one place to another. {@code q} is to its right and {@code n} the way it faces, seen with its far end up. */
    static void rod(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, float qx, float qy, float qz, float nx, float ny,
            float nz, float half, float u, float v0, float v1, int light, boolean ended)
    {
        rod(pose, buffer, x0, y0, z0, x1, y1, z1, qx, qy, qz, nx, ny, nz, half, u, v0, v1, -1, light, ended);
    }

    static void rod(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, float qx, float qy, float qz, float nx, float ny,
            float nz, float half, float u, float v0, float v1, int color, int light, boolean ended)
    {
        for (int side = 0; side < 4; side++)
        {
            // Each side's own way out, and what is to the right of it
            float ox = side == 0 ? nx : side == 1 ? qx : side == 2 ? -nx : -qx, oy = side == 0 ? ny : side == 1 ? qy : side == 2 ? -ny : -qy, oz = side == 0 ? nz : side == 1 ? qz : side == 2 ? -nz : -qz;
            float rx = side == 0 ? qx : side == 1 ? -nx : side == 2 ? -qx : nx, ry = side == 0 ? qy : side == 1 ? -ny : side == 2 ? -qy : ny, rz = side == 0 ? qz : side == 1 ? -nz : side == 2 ? -qz : nz;
            float wide = half * 2;
            vertex(pose, buffer, x0 + (ox - rx) * half, y0 + (oy - ry) * half, z0 + (oz - rz) * half, u, v0, color, light, ox, oy, oz);
            vertex(pose, buffer, x0 + (ox + rx) * half, y0 + (oy + ry) * half, z0 + (oz + rz) * half, u + wide, v0, color, light, ox, oy, oz);
            vertex(pose, buffer, x1 + (ox + rx) * half, y1 + (oy + ry) * half, z1 + (oz + rz) * half, u + wide, v1, color, light, ox, oy, oz);
            vertex(pose, buffer, x1 + (ox - rx) * half, y1 + (oy - ry) * half, z1 + (oz - rz) * half, u, v1, color, light, ox, oy, oz);
        }
        if (!ended)
            return;
        float dx = (x1 - x0) / 2, dy = (y1 - y0) / 2, dz = (z1 - z0) / 2;
        vertex(pose, buffer, x1 + (nx - qx) * half, y1 + (ny - qy) * half, z1 + (nz - qz) * half, u, v0, color, light, dx, dy, dz);
        vertex(pose, buffer, x1 + (nx + qx) * half, y1 + (ny + qy) * half, z1 + (nz + qz) * half, u + 2, v0, color, light, dx, dy, dz);
        vertex(pose, buffer, x1 + (qx - nx) * half, y1 + (qy - ny) * half, z1 + (qz - nz) * half, u + 2, v0 + 2, color, light, dx, dy, dz);
        vertex(pose, buffer, x1 - (qx + nx) * half, y1 - (qy + ny) * half, z1 - (qz + nz) * half, u, v0 + 2, color, light, dx, dy, dz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x * PX, y * PX, z * PX).setColor(color).setUv(u / LumpRender.SHEET, v / LumpRender.SHEET).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    // Its petals

    /** Two strips meeting in a gutter along its middle, each row shared by the stretch before it and the one after. */
    static void petal(PoseStack.Pose pose, VertexConsumer buffer, Petal petal, int light)
    {
        float tilted = Mth.sqrt(1 + GUTTER * GUTTER);
        for (int i = 0; i + 1 < petal.rows.length; i++)
        {
            var from = petal.rows[i];
            var to = petal.rows[i + 1];
            float v0 = Math.min(1, (float) i * PetalSpine.STEP / petal.length), v1 = Math.min(1, (i + 1F) * PetalSpine.STEP / petal.length);
            for (int side = -1; side <= 1; side += 2)
            {
                float nx = (from.faceX() - side * GUTTER * from.acrossX()) / tilted, ny = from.faceY() / tilted, nz = (from.faceZ() - side * GUTTER * from.acrossZ()) / tilted;
                float edge = side < 0 ? 0 : 1;
                if (side < 0)
                {
                    leaf(pose, buffer, petal, from, side, edge, v0, light, nx, ny, nz);
                    leaf(pose, buffer, petal, from, 0, 0.5F, v0, light, nx, ny, nz);
                    leaf(pose, buffer, petal, to, 0, 0.5F, v1, light, nx, ny, nz);
                    leaf(pose, buffer, petal, to, side, edge, v1, light, nx, ny, nz);
                }
                else
                {
                    leaf(pose, buffer, petal, from, 0, 0.5F, v0, light, nx, ny, nz);
                    leaf(pose, buffer, petal, from, side, edge, v0, light, nx, ny, nz);
                    leaf(pose, buffer, petal, to, side, edge, v1, light, nx, ny, nz);
                    leaf(pose, buffer, petal, to, 0, 0.5F, v1, light, nx, ny, nz);
                }
            }
        }
    }

    private static void leaf(PoseStack.Pose pose, VertexConsumer buffer, Petal petal, PetalSpine.Row row, int side, float u, float v, int light, float nx, float ny, float nz)
    {
        float out = side * petal.half, up = Math.abs(side) * petal.half * GUTTER;
        buffer.addVertex(pose, (row.x() + row.acrossX() * out + row.faceX() * up) * PX, (row.y() + row.faceY() * up) * PX, (row.z() + row.acrossZ() * out + row.faceZ() * up) * PX)
                .setColor(petal.tint).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
