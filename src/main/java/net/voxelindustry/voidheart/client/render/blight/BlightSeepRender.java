package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Night seeping off a warp blight: now and then a wisp of black ink lifts off its edge and frays away as it rises, and a swing leaves a black ribbon along
 * the arc its edge swept, fraying from its tail. Drawn in the hand, lying about and on racks, never in screens, where its sprite seeps instead.
 * Each holder's seep is kept apart, in a space that follows them: the view in first person, so the ink stays with the hand as the camera turns, and the
 * world offset by where the holder stands otherwise, so walking leaves no ribbon. The ink is blended over the scene without writing depth and still hidden
 * behind what stands in front of it, and its texels are the weapon's own pixels.
 */
public final class BlightSeepRender implements SpecialModelRenderer<BlightSeepRender.Seep>
{
    private static final RenderType WISP   = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/seep_wisp.png"));
    private static final RenderType RIBBON = VoidHeartRenderTypes.tint(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/seep_ribbon.png"));

    /** Ticks between wisps, the shortest and longest, and before the first once a holder is first seen. */
    private static final float WISP_GAP_MIN   = 20;
    private static final float WISP_GAP_MAX   = 40;
    private static final float FIRST_WISP     = 4;
    /** Ticks a wisp lasts, the shortest and longest. */
    private static final float WISP_LIFE_MIN  = 20;
    private static final float WISP_LIFE_MAX  = 30;
    /** A wisp's size, how far it rises and how far it sways either way, in the weapon's pixels. */
    private static final float WISP_WIDTH_PX  = 4;
    private static final float WISP_HEIGHT_PX = 6;
    private static final float WISP_RISE_PX   = 6;
    private static final float WISP_SWAY_PX   = 0.75F;
    /** Sways over a wisp's life. */
    private static final float WISP_SWAYS     = 0.8F;
    /** In first person the blade's outer part is off screen, so wisps lift from the edge up to this far along it, from 0 at the hilt to 1 at the tip. */
    private static final float WISP_VIEW_REACH = 0.6F;
    /** Frames of a wisp fraying, side by side in its sheet. */
    private static final int   WISP_FRAMES    = 4;

    /** Ticks a ribbon takes to fray away. */
    private static final float RIBBON_TICKS   = 8;
    /**
     * How wide the ribbon is, in the weapon's pixels: only the edge's tip leaves one, along the arc it swept. The weapon is drawn so large in first person
     * that a pixel of it is already a broad band there.
     */
    private static final float RIBBON_WIDTH_PX      = 3;
    private static final float RIBBON_VIEW_WIDTH_PX = 1;
    /** Pieces each stretch between two points is bent into, so a swing seen at few frames a tick still curves. */
    private static final int   RIBBON_BENDS   = 4;
    /** Where along the edge the blade's line is taken from, to lay the ribbon's width along it, from 0 at the hilt to 1 at the tip. */
    private static final float LINE_FROM      = 0.45F;
    /** How opaque the ribbon is at its darkest, so the world shows through it. */
    private static final float RIBBON_ALPHA   = 0.5F;
    /** Steps the ribbon fades in as it ages, so it changes by whole steps like the blocks around it. */
    private static final int   RIBBON_STEPS   = 4;
    /** Ticks between the points a ribbon is laid along. */
    private static final float SAMPLE_GAP     = 0.25F;
    /**
     * How fast the tip must move for a ribbon to show at all and to show whole, in blocks a tick. The hand in first person is drawn nearer and smaller,
     * so it moves less for the same swing.
     */
    private static final float VIEW_SLOW      = 0.16F;
    private static final float VIEW_FAST      = 0.35F;
    private static final float WORLD_SLOW     = 0.2F;
    private static final float WORLD_FAST     = 0.4F;

    /** Ticks a holder may go unseen before its seep is let go. */
    private static final float FORGET_TICKS   = 40;
    /** Weapons never swung, whose pose jumps as they are loaded and raised again, so a ribbon would only smear ink across the view: they seep wisps alone. */
    private static final Set<String> UNSWUNG  = Set.of("crossbow");

    private final BlightEdgeRender.Blade blade;
    private final boolean                swung;
    /** The edge near its middle and at its tip, on the sprite. */
    private final Vector3fc              inner;
    private final Vector3fc              outer;
    private final Map<Long, Seep>        seeps = new HashMap<>();

    /** Asked of every seep to lift a wisp at once, for reviewing its look. */
    private static int lifts;
    /**
     * The client's own ticks, which only ever run forward. The level's game time is set back now and then when the server's catches up, which would
     * make every seep start over.
     */
    private static long ticks;

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft ->
        {
            if (minecraft.level != null && !minecraft.isPaused())
                ticks++;
        });
    }

    /** The client's own forward-only clock in ticks, shared with the other blight looks that outlive a resync. */
    static double clock(float partial)
    {
        return ticks + (double) partial;
    }

    private BlightSeepRender(BlightEdgeRender.Blade blade, boolean swung)
    {
        this.blade = blade;
        this.swung = swung;
        this.inner = mean(blade, LINE_FROM, LINE_FROM + 0.15F);
        this.outer = mean(blade, 0.95F, 1);
    }

    private static Vector3f mean(BlightEdgeRender.Blade blade, float from, float to)
    {
        var sum = new Vector3f();
        var count = 0;
        for (var pixel : blade.pixels())
        {
            if (pixel.along() < from || pixel.along() > to)
                continue;
            sum.add(local(blade, pixel));
            count++;
        }
        return count == 0 ? sum : sum.div(count);
    }

    /** A pixel's middle on the flat model, halfway through its thickness. */
    private static Vector3f local(BlightEdgeRender.Blade blade, BlightEdgeRender.Pixel pixel)
    {
        float size = blade.size();
        return new Vector3f((pixel.x() + 0.5F) / size, 1 - (pixel.y() + 0.5F) / size, 0.5F);
    }

    /** One holder's ink, in their seep's space: the view, or the world less where they stand. */
    public static final class Seep
    {
        private final boolean            view;
        private final RandomSource       random  = RandomSource.create();
        private final List<Wisp>         wisps   = new ArrayList<>();
        private final ArrayDeque<Sample> samples = new ArrayDeque<>();
        private       double             now;
        private       double             submitted = Double.NaN;
        private       double             nextWisp;
        private       int                lifted  = lifts;
        /** Where its holder stands this frame. */
        private       Vec3               holder  = Vec3.ZERO;

        private Seep(boolean view, double now)
        {
            this.view = view;
            this.now = now;
            this.nextWisp = now + FIRST_WISP;
        }
    }

    private record Wisp(double born, float life, Vector3f at, float pixel, float sway)
    {
    }

    private record Sample(double time, Vector3f inner, Vector3f outer)
    {
    }

    /** Has every seep lift a wisp on its next frame, so a capture can catch one. */
    public static void liftNow()
    {
        lifts++;
    }

    /** This frame's seep for a holder, or none where nothing seeps. */
    private @Nullable Seep seepOf(@Nullable ItemOwner owner, ItemDisplayContext context, @Nullable ClientLevel level)
    {
        if (level == null || owner == null || context == ItemDisplayContext.GUI || context == ItemDisplayContext.NONE)
            return null;
        Entity entity = owner instanceof Entity own ? own : owner.asLivingEntity();
        if (entity == null)
            return null;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double now = ticks + (double) partial;
        seeps.values().removeIf(seep -> now - seep.now > FORGET_TICKS);
        var seep = seeps.computeIfAbsent(((long) entity.getId() << 8) | context.ordinal(), key -> new Seep(context.firstPerson(), now));
        seep.now = now;
        seep.holder = entity.getPosition(partial);
        return seep;
    }

    @Override
    public void submit(@Nullable Seep seep, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor)
    {
        if (seep == null)
            return;
        Vector3f base;
        if (seep.view)
            base = new Vector3f();
        else
        {
            // A held weapon drawn outside the world, such as on the inventory's figure, doesn't seep
            if (!RenderSystem.isRenderingLevel)
                return;
            var offset = seep.holder.subtract(Minecraft.getInstance().gameRenderer.mainCamera().position());
            base = new Vector3f((float) offset.x, (float) offset.y, (float) offset.z);
        }

        var pose = poseStack.last().pose();
        var now = seep.now;
        // Drawn more than once in a frame, it lays nothing new
        if (seep.submitted != now)
        {
            seep.submitted = now;
            lay(seep, pose, base, now);
        }

        var outerNow = pose.transformPosition(outer, new Vector3f());
        var innerNow = tail(pose, outerNow, seep.view);
        var right = seep.view ? new Vector3f(1, 0, 0) : new Vector3f(Minecraft.getInstance().gameRenderer.mainCamera().leftVector()).negate();
        var up = seep.view ? new Vector3f(0, 1, 0) : new Vector3f(Minecraft.getInstance().gameRenderer.mainCamera().upVector());
        var root = new PoseStack();

        if (swung)
            collector.submitCustomGeometry(root, RIBBON, (rootPose, buffer) -> ribbon(rootPose, buffer, seep, base, innerNow, outerNow, now));
        collector.submitCustomGeometry(root, WISP, (rootPose, buffer) -> wisps(rootPose, buffer, seep, base, right, up, now));
    }

    /** Takes this frame's edge into the ribbon and lifts a wisp off it when one is due. */
    private void lay(Seep seep, Matrix4fc pose, Vector3f base, double now)
    {
        while (!seep.samples.isEmpty() && now - seep.samples.peekFirst().time() > RIBBON_TICKS)
            seep.samples.removeFirst();
        if (seep.samples.isEmpty() || now - seep.samples.peekLast().time() >= SAMPLE_GAP)
        {
            var tip = pose.transformPosition(outer, new Vector3f());
            seep.samples.addLast(new Sample(now, tail(pose, tip, seep.view).sub(base), tip.sub(base)));
        }

        seep.wisps.removeIf(wisp -> now - wisp.born() >= wisp.life());
        if (seep.lifted != lifts)
        {
            seep.lifted = lifts;
            seep.nextWisp = now;
        }
        if (now < seep.nextWisp || blade.pixels().isEmpty())
            return;
        var random = seep.random;
        seep.nextWisp = now + Mth.lerp(random.nextFloat(), WISP_GAP_MIN, WISP_GAP_MAX);
        var from = seep.view ? blade.pixels().stream().filter(edge -> edge.along() <= WISP_VIEW_REACH).toList() : blade.pixels();
        if (from.isEmpty())
            from = blade.pixels();
        var pixel = from.get(random.nextInt(from.size()));
        var at = pose.transformPosition(local(blade, pixel), new Vector3f()).sub(base);
        var size = pose.transformDirection(1F / blade.size(), 0, 0, new Vector3f()).length();
        seep.wisps.add(new Wisp(now, Mth.lerp(random.nextFloat(), WISP_LIFE_MIN, WISP_LIFE_MAX), at, size, random.nextFloat() * Mth.TWO_PI));
    }

    /** The ribbon's inner side behind the tip, back along the blade's line by the ribbon's width. */
    private Vector3f tail(Matrix4fc pose, Vector3f tip, boolean view)
    {
        var along = pose.transformDirection(new Vector3f(outer).sub(inner), new Vector3f());
        var pixel = pose.transformDirection(1F / blade.size(), 0, 0, new Vector3f()).length();
        if (along.lengthSquared() < 1e-12F)
            return new Vector3f(tip);
        return along.normalize().mul(-(view ? RIBBON_VIEW_WIDTH_PX : RIBBON_WIDTH_PX) * pixel).add(tip);
    }

    /**
     * The ribbon from its oldest point to the edge as it is now, each stretch as dark as the tip was fast across it and fading in steps as it ages. The
     * sheet frays along its age, so its tail comes apart first.
     */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Seep seep, Vector3f base, Vector3f innerNow, Vector3f outerNow, double now)
    {
        float slow = seep.view ? VIEW_SLOW : WORLD_SLOW;
        float fast = seep.view ? VIEW_FAST : WORLD_FAST;
        var points = new ArrayList<Sample>(seep.samples.size() + 1);
        for (var sample : seep.samples)
            points.add(new Sample(sample.time(), new Vector3f(sample.inner()).add(base), new Vector3f(sample.outer()).add(base)));
        points.add(new Sample(now, innerNow, outerNow));

        for (var i = 1; i < points.size(); i++)
        {
            var older = points.get(i - 1);
            var newer = points.get(i);
            var span = (float) (newer.time() - older.time());
            if (span < 1e-3F)
                continue;
            float speed = newer.outer().distance(older.outer()) / span;
            float shown = Mth.clamp((speed - slow) / (fast - slow), 0, 1);
            if (shown <= 0)
                continue;
            var before = points.get(Math.max(i - 2, 0));
            var after = points.get(Math.min(i + 1, points.size() - 1));
            for (var bend = 0; bend < RIBBON_BENDS; bend++)
            {
                float from = bend / (float) RIBBON_BENDS, to = (bend + 1) / (float) RIBBON_BENDS;
                float oldAge = (float) Mth.clamp((now - Mth.lerp(from, older.time(), newer.time())) / RIBBON_TICKS, 0, 1);
                float newAge = (float) Mth.clamp((now - Mth.lerp(to, older.time(), newer.time())) / RIBBON_TICKS, 0, 1);
                int color = ARGB.color((int) (RIBBON_ALPHA * stepped(shown * stepped(1 - newAge) / 255F)), 0xFFFFFF);
                vertex(pose, buffer, curve(before.outer(), older.outer(), newer.outer(), after.outer(), from), oldAge, 0, color);
                vertex(pose, buffer, curve(before.inner(), older.inner(), newer.inner(), after.inner(), from), oldAge, 1, color);
                vertex(pose, buffer, curve(before.inner(), older.inner(), newer.inner(), after.inner(), to), newAge, 1, color);
                vertex(pose, buffer, curve(before.outer(), older.outer(), newer.outer(), after.outer(), to), newAge, 0, color);
            }
        }
    }

    /** A point on the Catmull-Rom curve through four points, between the middle two. */
    private static Vector3f curve(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t)
    {
        float t2 = t * t, t3 = t2 * t;
        return new Vector3f(p1).mul(2)
                .add(new Vector3f(p2).sub(p0).mul(t))
                .add(new Vector3f(p0).mul(2).sub(new Vector3f(p1).mul(5)).add(new Vector3f(p2).mul(4)).sub(p3).mul(t2))
                .add(new Vector3f(p1).mul(3).sub(p0).sub(new Vector3f(p2).mul(3)).add(p3).mul(t3))
                .mul(0.5F);
    }

    /** A share of full alpha, rounded up to the ribbon's steps. */
    private static int stepped(float share)
    {
        return (int) (255 * Mth.ceil(Mth.clamp(share, 0, 1) * RIBBON_STEPS) / (float) RIBBON_STEPS);
    }

    /** Each wisp facing the camera, rising and swaying as it frays through its sheet's frames. */
    private static void wisps(PoseStack.Pose pose, VertexConsumer buffer, Seep seep, Vector3f base, Vector3f right, Vector3f up, double now)
    {
        for (var wisp : seep.wisps)
        {
            float t = (float) Mth.clamp((now - wisp.born()) / wisp.life(), 0, 0.999);
            int frame = (int) (t * WISP_FRAMES);
            // Quick off the blade, slowing as it thins
            float rise = (1 - (1 - t) * (1 - t)) * WISP_RISE_PX * wisp.pixel();
            float sway = Mth.sin(wisp.sway() + t * WISP_SWAYS * Mth.TWO_PI) * WISP_SWAY_PX * wisp.pixel();
            var foot = new Vector3f(wisp.at()).add(base)
                    .add(new Vector3f(up).mul(rise))
                    .add(new Vector3f(right).mul(sway));
            var halfWidth = new Vector3f(right).mul(WISP_WIDTH_PX * wisp.pixel() / 2);
            var height = new Vector3f(up).mul(WISP_HEIGHT_PX * wisp.pixel());
            float u0 = frame / (float) WISP_FRAMES, u1 = (frame + 1) / (float) WISP_FRAMES;
            vertex(pose, buffer, new Vector3f(foot).sub(halfWidth), u0, 1, 0xFFFFFFFF);
            vertex(pose, buffer, new Vector3f(foot).add(halfWidth), u1, 1, 0xFFFFFFFF);
            vertex(pose, buffer, new Vector3f(foot).add(halfWidth).add(height), u1, 0, 0xFFFFFFFF);
            vertex(pose, buffer, new Vector3f(foot).sub(halfWidth).add(height), u0, 0, 0xFFFFFFFF);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color)
    {
        buffer.addVertex(pose, at.x(), at.y(), at.z())
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 0, 1);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output)
    {
        for (var x = 0; x < 2; x++)
            for (var y = 0; y < 2; y++)
                for (var z = 0; z < 2; z++)
                    output.accept(new Vector3f(x, y, z));
    }

    @Override
    public @Nullable Seep extractArgument(ItemStack stack)
    {
        return null;
    }

    /**
     * The item model laying the seep over a blight, which unlike a plain special model knows who holds it and how, so each holder keeps its own ink.
     */
    public static final class Model implements ItemModel
    {
        private final BlightSeepRender      renderer;
        private final ModelRenderProperties properties;
        private final Matrix4fc             transformation;

        private Model(BlightSeepRender renderer, ModelRenderProperties properties, Matrix4fc transformation)
        {
            this.renderer = renderer;
            this.properties = properties;
            this.transformation = transformation;
        }

        @Override
        public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext, @Nullable ClientLevel level,
                           @Nullable ItemOwner owner, int seed)
        {
            var seep = renderer.seepOf(owner, displayContext, level);
            if (seep == null)
                return;
            output.appendModelIdentityElement(this);
            var layer = output.newLayer();
            layer.setLocalTransform(transformation);
            layer.setupSpecialModel(renderer, seep);
            properties.applyToLayer(layer, displayContext);
        }
    }

    /**
     * @param base  the model whose hand and display transforms the ink follows
     * @param blade which blade's edge it seeps from
     */
    public record Unbaked(Identifier base, String blade) implements ItemModel.Unbaked
    {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("base").forGetter(Unbaked::base),
                Codec.STRING.fieldOf("blade").forGetter(Unbaked::blade)
        ).apply(i, Unbaked::new));

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver)
        {
            resolver.markDependency(base);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation)
        {
            var baker = context.blockModelBaker();
            var model = baker.getModel(base);
            var properties = ModelRenderProperties.fromResolvedModel(baker, model, model.getTopTextureSlots());
            return new Model(new BlightSeepRender(BlightEdgeRender.blade(blade), !UNSWUNG.contains(blade)), properties, transformation);
        }

        @Override
        public MapCodec<Unbaked> type()
        {
            return MAP_CODEC;
        }
    }
}
