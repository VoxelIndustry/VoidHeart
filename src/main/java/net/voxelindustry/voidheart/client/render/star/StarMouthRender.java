package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.star.FeedingThread.Girth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.star.KindlingBeam;
import net.voxelindustry.voidheart.common.content.star.StarIgnition;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;

/**
 * What a nursery's mouth shows, empty, over a seed or over a star: one quad over the mouth's glass, the hole, the dark and what hangs in it all worked out on it by
 * {@code star_mouth.fsh}. Opaque and writing depth, it lies a hair over the blocks' own glass, which stays for shader packs, and the steps of the mouth's
 * corners stand over both.
 */
final class StarMouthRender
{
    /** How far over the glass it lies, in blocks. */
    private static final float OVER        = 1 / 64F;
    /** How long what changes takes to show, in ticks. */
    private static final float EASE        = 25;
    private static final int   PLACE_UNITS = 64;
    private static final int   SIZE_UNITS  = 1024;
    /** How brightly a seed about to light shines on what is round it, and how much a trembling star's light drops. */
    private static final float SEED_SHINES  = 0.35F;
    private static final float TREMBLE_DIMS = 0.4F;
    /** How white and how much larger a flare makes it. */
    private static final float SURGE_WHITE  = 0.55F;
    private static final float SURGE_SWELLS = 0.12F;

    /** What the vertices tell the shader past the star's sins: that it is a seed, and that it hangs where a seed does whatever its size. */
    private static final int SEED = 1 << 12;
    private static final int HUNG = 1 << 13;
    private static final double LONG_AGO = -1.0E6;

    /** How far under the glass a star's top hangs, and the middle of one hung where a seed is: star_mouth.fsh's GAP and HUNG. */
    private static final float GAP       = 0.7F;
    private static final float HUNG_DEEP = 1;
    /** The widest a hole torn in the air is told of, star_mouth.fsh's TORN_WIDEST, and how far past its radius its ragged edge may run. */
    private static final float WIDEST    = 1.25F;
    private static final float RAGGED    = 1.4F;

    /** What is shown of one sluice's thread: one of another essence only follows once the last has let go. */
    private static final class Pour
    {
        private EssenceType type = EssenceRegistry.EMPTY;
        private boolean     fed;
        private float       reached;
        private double      since = LONG_AGO;
        private int         width = 1;
        private int         widthBefore = 1;
        private double      widthSince  = LONG_AGO;

        void follow(EssenceType wanted, int wide, boolean followed, double time)
        {
            if (fed && wanted != type)
            {
                reached = thread(time).to();
                fed = false;
                since = followed ? time : LONG_AGO;
            }
            if (!fed && wanted != EssenceRegistry.EMPTY && !thread(time).stands())
            {
                type = wanted;
                fed = true;
                since = followed ? time : LONG_AGO;
                width = widthBefore = Math.max(1, wide);
            }
            // One change of width runs down to the star before the next leaves the sluice
            if (fed && wide > 0 && wide != width && (!followed || !girth(time).changing()))
            {
                widthBefore = width;
                width = wide;
                widthSince = followed ? time : LONG_AGO;
            }
        }

        Girth girth(double time)
        {
            return Girth.changing(widthBefore, width, time - widthSince);
        }

        FeedingThread thread(double time)
        {
            return fed ? FeedingThread.growing(time - since) : FeedingThread.lettingGo(time - since, reached);
        }
    }

    /** What is shown of a star, following what it is and playing out what befalls it from when it is seen to. */
    static final class Shown
    {
        private float   heat;
        private float   weight;
        private float   voice;
        private float   brightness;
        private float   tremble;
        private float   radius;
        private float   kindled;
        private boolean lit;
        private boolean beaming;
        private boolean starved;
        private float   beamReached;
        private double  beamSince  = LONG_AGO;
        private double  ignitedAt  = LONG_AGO;
        private double  at         = Double.NaN;
        private final Pour[] pours = new Pour[NurseryLayout.CORNERS];

        Shown()
        {
            Arrays.setAll(pours, corner -> new Pour());
        }

        /**
         * Follows a star up to this time, or is it at once when first seen or not looked at for a while.
         *
         * @param look    what it is, or null for a mouth with nothing in it
         * @param pouring what each sluice pours into it
         * @param widths  how wide each of those runs
         */
        void follow(@Nullable StarLook look, boolean beam, IntFunction<EssenceType> pouring, IntUnaryOperator widths, double time)
        {
            double passed = time - at;
            boolean followed = passed >= 0 && passed < EASE * 8;
            float share = followed ? 1 - (float) Math.exp(-passed / EASE) : 1;
            boolean lights = look != null && look.lit() && !lit;
            if (lights)
                ignitedAt = followed && kindled > 0 ? time : LONG_AGO;
            lit = look != null && look.lit();
            if (beam != beaming)
            {
                beamReached = beam(followed ? time : at).to();
                beaming = beam;
                starved = !lit;
                beamSince = followed ? time : LONG_AGO;
            }
            heat = Mth.lerp(share, heat, look == null ? 0 : look.heat());
            weight = Mth.lerp(share, weight, look == null ? 0 : look.weight());
            voice = Mth.lerp(share, voice, look == null ? 0 : look.voice());
            brightness = lights ? 1 : Mth.lerp(share, brightness, look == null ? 0 : look.brightness());
            tremble = Mth.lerp(share, tremble, look == null ? 0 : look.tremble());
            radius = lights ? look.radius() : Mth.lerp(share, radius, look == null ? 0 : look.radius());
            kindled = Mth.lerp(share, kindled, look == null ? 0 : look.kindled());
            for (int corner = 0; corner < pours.length; corner++)
                pours[corner].follow(pouring.apply(corner), widths.applyAsInt(corner), followed, time);
            at = time;
        }

        List<FeedingThreadRender.Drawn> threads()
        {
            var threads = new ArrayList<FeedingThreadRender.Drawn>();
            for (int corner = 0; corner < pours.length; corner++)
            {
                var thread = pours[corner].thread(at);
                if (open() && thread.stands())
                    threads.add(new FeedingThreadRender.Drawn(corner, pours[corner].type.colour(), thread, pours[corner].girth(at)));
            }
            return threads;
        }

        double sinceIgnited()
        {
            return at - ignitedAt;
        }

        boolean igniting()
        {
            return lit && !StarIgnition.over(sinceIgnited());
        }

        /** Whether it is still, or already, a star rather than a seed. */
        boolean open()
        {
            return lit && sinceIgnited() >= StarIgnition.SHRUNK;
        }

        KindlingBeam beam()
        {
            return beam(at);
        }

        private KindlingBeam beam(double time)
        {
            double age = time - beamSince;
            if (Double.isNaN(age))
                return KindlingBeam.NONE;
            return beaming ? KindlingBeam.up(age) : KindlingBeam.cut(age, beamReached, starved);
        }

        float heat()
        {
            return heat;
        }

        float kindled()
        {
            return kindled;
        }

        /** How brightly it lights what is round its mouth, 0 to 1. */
        float shines()
        {
            if (!open())
                return kindled * kindled * SEED_SHINES;
            float trembles = tremble * TREMBLE_DIMS * (Mth.sin((float) (at % 1000) * 1.9F) > 0 ? 1 : 0);
            return Math.max(0.12F, brightness) * (1 - trembles);
        }
    }

    /** One star as it is drawn this frame. */
    record Drawn(int color, float stainA, float stainB, int marks, int radius, float seed, float kindled, float white)
    {
        /** In blocks. */
        float across()
        {
            return radius / (float) SIZE_UNITS;
        }

        /** How high its middle hangs from the glass. */
        float middle()
        {
            return -GAP - ((marks & HUNG) != 0 ? HUNG_DEEP : across());
        }

        /** @param surge how strongly a flare has hold of it, 0 to 1 */
        static Drawn of(Shown shown, @Nullable StarLook look, @Nullable UUID owner, float surge)
        {
            float seed = owner == null ? 0 : (owner.hashCode() & 127) / 127F;
            float radius = shown.radius;
            float white = surge * SURGE_WHITE;
            if (shown.igniting())
            {
                radius = StarIgnition.radius(shown.sinceIgnited(), look.bead(), shown.radius);
                white = StarIgnition.white(shown.sinceIgnited());
            }
            else
                radius *= 1 + surge * SURGE_SWELLS;
            int size = Math.round(Math.max(0, radius) * SIZE_UNITS);
            if (!shown.open())
            {
                var beam = shown.beam();
                float from = NurseryFxRender.under(beam.from()), to = NurseryFxRender.under(beam.to());
                float wide = beam.stands() && to > from ? KindlingBeam.width(shown.kindled) : 0;
                return new Drawn(ARGB.color(255, channel(from), channel(to), Math.round(wide)), 0, 0, SEED | HUNG, size, seed, shown.kindled, white);
            }

            int marks = channel(shown.tremble) | (shown.igniting() ? HUNG : 0);
            return lit(look, traits(shown.brightness, shown.heat, shown.weight, shown.voice), marks, size, seed, 1, white);
        }

        /**
         * One seen through a hole torn in the air.
         *
         * @param hole   the hole's radius, in blocks
         * @param opened how far it has opened, from a slit, 0, to round, 1
         * @param fire   how far the star's fire has come up to it, 0 to 1
         */
        static Drawn torn(StarLook look, float seed, float hole, float opened, float fire, float white)
        {
            int stands = Math.round(Mth.clamp(fire, 0, 1) * 15) | Math.round(Mth.clamp(opened, 0, 1) * 15) << 4;
            return lit(look, traits(look.brightness(), look.heat(), look.weight(), look.voice()), stands, Math.round(look.radius() * SIZE_UNITS), seed,
                    Math.min(1, hole / WIDEST), white);
        }

        private static int traits(float brightness, float heat, float weight, float voice)
        {
            return ARGB.color(channel(brightness), channel(heat / 2 + 0.5F), channel(weight / 2 + 0.5F), channel(voice / 2 + 0.5F));
        }

        private static Drawn lit(StarLook look, int color, int marks, int size, float seed, float kindled, float white)
        {
            var stains = new float[2];
            for (int index = 0; index < Math.min(stains.length, look.stains().size()); index++)
            {
                var stain = look.stains().get(index);
                stains[index] = stain.sin().color() & 0xFFFFFF;
                marks |= stain.step() << 8 + 2 * index;
            }
            return new Drawn(color, stains[0], stains[1], marks, size, seed, kindled, white);
        }
    }

    private StarMouthRender()
    {
    }

    /** Draws a mouth, the pose standing at the middle of its glass, see {@link MouthView#under}. */
    static void submit(PoseStack poseStack, SubmitNodeCollector collector, Drawn star, float halfX, float halfZ, boolean staged)
    {
        collector.submitCustomGeometry(poseStack, staged ? VoidHeartRenderTypes.STAR_MOUTH_STAGED : VoidHeartRenderTypes.STAR_MOUTH, (pose, buffer) ->
        {
            for (int corner = 0; corner < 4; corner++)
            {
                float x = corner >= 2 ? halfX : -halfX;
                float z = corner == 1 || corner == 2 ? halfZ : -halfZ;
                buffer.addVertex(pose, x, OVER, z)
                        .setColor(star.color())
                        .setUv(star.stainA(), star.stainB())
                        .setUv1(Math.round(x * PLACE_UNITS), Math.round(z * PLACE_UNITS))
                        .setUv2(star.marks(), star.radius())
                        .setNormal(star.seed(), star.kindled(), star.white());
            }
        });
    }

    /**
     * Draws a hole torn in the air, on its frame's right and up.
     *
     * @param scale how large all of it is drawn, the star beyond it included
     */
    static void submitTorn(PoseStack poseStack, SubmitNodeCollector collector, Drawn star, Vec3 at, StarBrush.Frame frame, float hole, float scale)
    {
        // On a whole unit of what tells the shader where each corner is
        int half = Math.max(2, Mth.ceil(hole * RAGGED * PLACE_UNITS));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.STAR_MOUTH_TORN, (pose, buffer) ->
        {
            for (int corner = 0; corner < 4; corner++)
            {
                int x = corner >= 2 ? half : -half;
                int y = corner == 1 || corner == 2 ? half : -half;
                var place = at.add(frame.at(x * scale / PLACE_UNITS, y * scale / PLACE_UNITS, 0));
                buffer.addVertex(pose, (float) place.x, (float) place.y, (float) place.z)
                        .setColor(star.color())
                        .setUv(star.stainA(), star.stainB())
                        .setUv1(x, -y)
                        .setUv2(star.marks(), star.radius())
                        .setNormal(star.seed(), star.kindled(), star.white());
            }
        });
    }

    private static int channel(float value)
    {
        return Mth.clamp(Math.round(value * 255), 0, 255);
    }
}
