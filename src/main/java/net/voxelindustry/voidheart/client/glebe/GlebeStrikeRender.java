package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStrikePayload;
import net.voxelindustry.voidheart.common.content.glebe.HeadStrike;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static net.voxelindustry.voidheart.client.glebe.GlebeBrush.*;

/**
 * The strikes of an Armed glebe's heads. A carpet's runs one long spined leaf along the ground under its foe and folds its lobes shut on them, then lets
 * them wilt; a stalk's flings a thorn that stays in whoever it hits a moment, its burr gone to down that drifts off; a creeper's whips its runner out and
 * coils it back; a canopy's falls and bursts into thorns that lie round it; a root's shows only where its thicket pricks someone, the thicket being drawn by
 * {@link GlebeThicketRender}. A Nourishing strain's strikes in petals and down, never thorns, and a great plant's are the same, larger.
 * <p>
 * Spines are a second sheet a hair off their leaf, in the temper's colour. At most eight strikes start a tick and each lasts under a second and a half: a
 * carpet's is about 100 quads, a stalk's 40, a creeper's 140, a canopy's 190 and the greatest 450.
 */
public final class GlebeStrikeRender
{
    // A carpet's trap: how far past its foe it runs, the pixels between its pairs of lobes, and how near its foe they are the long ones that close
    private static final int   TRAP_PAST       = 7;
    private static final int   LOBE_GAP        = 6;
    private static final int   LOBE_LONG       = 10;
    /** Pixels off the ground its rib lies. */
    private static final float TRAP_LIFT       = 1;
    // Its lobes' angles off the ground, their inner and outer half, open, shut and wilted, and a petal's open
    private static final float OPEN_ANGLE      = 6;
    private static final float SHUT_INNER      = 28;
    private static final float SHUT_OUTER      = 112;
    private static final float SHORT_SHUT      = 58;
    private static final float WILT_ANGLE      = 5;
    private static final float PETAL_INNER     = 34;
    private static final float PETAL_OUTER     = 62;
    // Ticks it takes to run out, holds shut, wilts, and sinks into the ground at the end of that
    private static final float TRAP_RUN        = 1;
    private static final float TRAP_HOLD       = 6;
    private static final float TRAP_WILT       = 8;
    private static final float TRAP_SINK       = 3;
    private static final float SINK_DEPTH      = 3;
    /** How unevenly lobes shut, in degrees, and wilt, in ticks. */
    private static final float LOBE_JITTER     = 9;
    private static final float WILT_JITTER     = 3;
    static final int           WILTED          = 0xFF7A6248;
    // A great one's runs further, more of its lobes closing, and each three leaves' lengths longer, at an angle a stretch
    private static final int     GREAT_PAST       = 11;
    private static final int     GREAT_LOBE_LONG  = 15;
    private static final float[] GREAT_SHUT       = { 24, 60, 92, 126 };

    // A stalk's thorn: where it leaves over its cell's floor, at its stalk's top or from a node lower down, how long it stays in its foe, and how much of it sinks in
    private static final double BURR_HEIGHT    = 1.15;
    private static final double NODE_HEIGHT    = 0.6;
    private static final float  THORN_STAYS    = 12;
    private static final double THORN_SUNK     = 5 * PIXEL;
    // Its burr's down: how many flecks, how long they drift, how fast they burst out, how the air slows them and how they fall
    private static final int    DOWN_FLECKS    = 14;
    private static final int    MEND_FLECKS    = 10;
    private static final float  DOWN_TICKS     = 15;
    private static final double DOWN_BURST     = 0.13;
    private static final double DOWN_DRAG      = 0.8;
    private static final double DOWN_FALL      = 0.018;
    private static final double DOWN_SWAY      = 0.05;

    /** How much further a great burr's down bursts, and how much more of it there is. */
    private static final double GREAT_BURST    = 1.7;
    private static final int    GREAT_DOWN     = 2;
    /** How high over its floor a great stalk's thorn leaves. */
    private static final double GREAT_HEIGHT   = 1.35;

    // A creeper's lash: how long it takes to draw back, how many stretches its runner bends in, how many times it winds about its way, how wide it coils
    // drawn in and stretched out, and how far off its wall its burr hangs
    private static final float  LASH_BACK      = 6;
    private static final int    LASH_STRETCHES = 14;
    private static final double LASH_TURNS     = 2.25;
    private static final double LASH_COILED    = 5.5 * PIXEL;
    private static final double LASH_STRETCHED = 0.8 * PIXEL;
    private static final double LASH_REST      = 7 * PIXEL;
    /** A great one's: three runners wound about each other, this far apart. */
    private static final int    GREAT_RUNNERS  = 3;
    private static final double GREAT_WOUND    = 2.2 * PIXEL;

    // A canopy's pod: how many thorns it bursts into, a great one's, how long they fly and lie and take to sink at the end, how high they are thrown and
    // how much of each is in the ground
    private static final int    POD_THORNS     = 14;
    private static final int    GREAT_THORNS   = 26;
    private static final float  POD_THROW      = 2;
    private static final float  POD_LIES       = 10;
    private static final float  POD_SINK       = 3;
    private static final double POD_ARC        = 0.5;
    private static final double POD_SUNK       = 3 * PIXEL;
    // How far out from its trunk a potted one's pod lets go, and how far from it lands, clear of its pot, toward whoever it strikes
    private static final double POTTED_POD_OUT  = 5 * PIXEL;
    private static final double POTTED_POD_FAR  = 15 * PIXEL;

    /** Flecks where a root's thicket pricks someone. */
    private static final int    PRICK_FLECKS   = 7;

    private static final class Strike
    {
        final GlebeStrikePayload payload;
        final HeadStrike strike;
        final long start;
        @Nullable Vec3 feet;
        @Nullable Vec3 middle;
        double width;
        /** Where a pod comes down, and where each of its thorns ends up, null for one with no ground to land on; found once. */
        @Nullable Vec3 ground;
        @Nullable List<Vec3> landings;

        Strike(GlebeStrikePayload payload, long start)
        {
            this.payload = payload;
            strike = payload.strike();
            this.start = start;
        }

        float lasts()
        {
            return payload.lands() + switch (strike.habit().kind())
            {
                case CARPET -> TRAP_HOLD + TRAP_WILT;
                case CREEPER, CANOPY -> Math.max(DOWN_TICKS, POD_LIES);
                case ROOT -> DOWN_TICKS;
                default -> Math.max(THORN_STAYS, DOWN_TICKS);
            };
        }
    }

    private static final List<Strike> STRIKES = new ArrayList<>();
    /** The age every strike is held at for a game test's capture, or below zero to let them run. */
    private static int held = -1;

    private GlebeStrikeRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(GlebeStrikePayload.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level != null)
                STRIKES.add(new Strike(payload, level.getGameTime()));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(GlebeStrikeRender::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            var level = client.level;
            if (level == null)
                STRIKES.clear();
            else if (held < 0)
                STRIKES.removeIf(strike -> level.getGameTime() - strike.start > strike.lasts());
        });
    }

    public static void clear()
    {
        STRIKES.clear();
    }

    /** How many strikes are being drawn, for game tests. */
    public static int active()
    {
        return STRIKES.size();
    }

    /** How far into the oldest strike being drawn it is, in ticks, for game tests; -1 with none, or held past its end. */
    public static long age(ClientLevel level)
    {
        if (STRIKES.isEmpty())
            return -1;
        return held < 0 ? level.getGameTime() - STRIKES.getFirst().start : held <= STRIKES.getFirst().lasts() ? held : -1;
    }

    /** Holds every strike at an age, for game tests to picture that very tick; below zero lets them run again. */
    public static void hold(int age)
    {
        held = age;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || STRIKES.isEmpty())
            return;
        var state = context.levelState();
        float partial = state.worldPartialTicks;
        var brush = new GlebeBrush(state.cameraRenderState.pos, state.cameraRenderState.pos);
        var world = StrikeGround.of(level);
        for (var strike : STRIKES)
        {
            float age = held < 0 ? level.getGameTime() - strike.start + partial : held;
            if (age < 0 || age > strike.lasts() || !follow(level, strike, age, partial))
                continue;
            draw(world, brush, strike, age);
        }
        if (!brush.quads().isEmpty())
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), GlebeBrush.TYPE, brush::draw);
    }

    private static void draw(StrikeGround world, GlebeBrush brush, Strike strike, float age)
    {
        switch (strike.strike.habit().kind())
        {
            case CARPET -> trap(world, brush, strike, age);
            case CREEPER -> lash(world, brush, strike, age);
            case CANOPY -> pod(world, brush, strike, age);
            case ROOT -> flecks(world, brush, strike.middle, age, PRICK_FLECKS, strike.payload.seed(), StrainSketch.temperColour(strike.strike.temper()), 0.7);
            default -> thorn(world, brush, strike, age);
        }
    }

    /** Draws a research scene's strike, on a foe who stands where the script says, as the level's are drawn. */
    static void stage(StrikeGround world, GlebeBrush brush, SceneFrame.ShownStrike shown)
    {
        var script = shown.strike();
        var strike = new Strike(new GlebeStrikePayload(script.head(), Optional.ofNullable(script.potted()), -1, script.strike(), script.feed(), script.lands(), script.head().hashCode()), 0);
        if (shown.age() > strike.lasts())
            return;
        strike.feet = script.feet();
        strike.width = script.width();
        strike.middle = script.middle();
        draw(world, brush, strike, shown.age());
    }

    /**
     * Where the target stands: a trap or a lash stays where it landed, a thorn goes with whoever it is in. False until it has been seen; a pod only falls, a potted one's
     * toward where the target stood as it let go.
     */
    private static boolean follow(ClientLevel level, Strike strike, float age, float partial)
    {
        var habit = strike.strike.habit();
        if (habit == Allele.CANOPY)
        {
            if (strike.feet == null && level.getEntity(strike.payload.targetId()) instanceof Entity target)
                strike.feet = target.position();
            return true;
        }
        boolean shut = (habit == Allele.CARPET || habit == Allele.CREEPER) && age > strike.payload.lands() && strike.feet != null;
        var target = level.getEntity(strike.payload.targetId());
        if (!shut && target != null)
        {
            strike.feet = target.getPosition(partial);
            strike.width = target.getBbWidth();
            strike.middle = strike.feet.add(0, target.getBbHeight() * 0.6, 0);
        }
        return strike.feet != null;
    }

    // The carpet's trap

    private static void trap(StrikeGround world, GlebeBrush brush, Strike strike, float age)
    {
        boolean mends = strike.strike.mends();
        boolean great = strike.strike.great();
        var random = new Random(strike.payload.seed());
        var from = Vec3.atBottomCenterOf(strike.payload.head()).add(0, TRAP_LIFT * PIXEL, 0);
        var under = strike.feet;
        // On the ground a step up or down from the head; a foe in the air is closed on from its own height
        double rise = Mth.clamp(under.y + TRAP_LIFT * PIXEL - from.y, -1, 1);
        var flat = new Vec3(under.x - from.x, 0, under.z - from.z);
        double away = Math.max(flat.length(), 2 * PIXEL);
        var way = flat.lengthSqr() < 1E-6 ? new Vec3(1, 0, 0) : flat.normalize();
        var along = way.scale(away).add(0, rise, 0).normalize();
        var side = way.cross(new Vec3(0, 1, 0)).normalize();
        var up = side.cross(along).normalize();

        float landed = strike.payload.lands();
        float ending = age - landed - TRAP_HOLD;
        double sunk = Math.clamp((ending - (TRAP_WILT - TRAP_SINK)) / TRAP_SINK, 0, 1) * SINK_DEPTH * PIXEL;
        var base = from.subtract(0, Math.round(sunk / PIXEL) * PIXEL, 0);
        int light = world.light(under.add(0, 0.5, 0));
        int feed = GlebeTints.feed(strike.payload.feed());
        int temper = StrainSketch.temperColour(strike.strike.temper());
        int leaf = ARGB.linearLerp(Mth.clamp(ending / TRAP_WILT, 0, 1), feed, WILTED);

        int reach = (int) Math.round(Math.sqrt(away * away + rise * rise) / PIXEL);
        int whole = reach + (great ? GREAT_PAST : TRAP_PAST);
        int run = Math.round(whole * Mth.clamp(age / TRAP_RUN, 0.25F, 1));
        // The rib narrows to a point only in that the last lobe closes over it
        for (int at = 0; at < run; at += RIB[3])
        {
            int length = Math.min(RIB[3], run - at);
            brush.sheet(base.add(along.scale(at * PIXEL)), along, side, RIB, 0, length, leaf, light, up);
        }

        // Shutting quickens as it goes, and is done as the strike lands
        float shut = Mth.clamp((age - TRAP_RUN) / Math.max(landed - TRAP_RUN, 0.5F), 0, 1);
        shut *= shut;
        for (int at = LOBE_GAP; at <= whole - 1; at += LOBE_GAP)
        {
            boolean closing = Math.abs(at - reach) <= (great ? GREAT_LOBE_LONG : LOBE_LONG);
            for (int hand = -1; hand <= 1; hand += 2)
            {
                float jitter = (random.nextFloat() * 2 - 1) * LOBE_JITTER;
                float late = random.nextFloat() * WILT_JITTER;
                int stagger = random.nextInt(3) - 1;
                if (at > run)
                    continue;
                float wilt = Mth.clamp((ending - late) / (TRAP_WILT - TRAP_SINK), 0, 1);
                wilt = wilt * wilt * (3 - 2 * wilt);
                var out = side.scale(hand);
                var hinge = base.add(along.scale((at + stagger) * PIXEL)).add(out.scale(PIXEL));
                if (mends)
                {
                    float inner = Mth.lerp(wilt, Mth.lerp(shut, OPEN_ANGLE, PETAL_INNER + jitter), WILT_ANGLE);
                    float outer = Mth.lerp(wilt, Mth.lerp(shut, OPEN_ANGLE, PETAL_OUTER + jitter), WILT_ANGLE);
                    int petal = ARGB.linearLerp(wilt * 0.6F, temper, WILTED);
                    lobe(brush, hinge, out, up, along, PETAL, inner, outer, 6, petal, 0, light);
                }
                else if (closing && great)
                {
                    // Bent at every leaf's length, the last one its tip
                    var foot = hinge;
                    for (int part = 0; part < GREAT_SHUT.length; part++)
                    {
                        float angle = Mth.lerp(wilt, Mth.lerp(shut, OPEN_ANGLE, GREAT_SHUT[part] + jitter), WILT_ANGLE);
                        int row = part == GREAT_SHUT.length - 1 ? 0 : 4;
                        var lifted = turned(out, up, angle);
                        brush.spines(foot, lifted, along, row, LEAF[3], temper, light);
                        foot = brush.leaf(foot, lifted, along, LEAF, row, LEAF[3], leaf, light);
                    }
                }
                else if (closing)
                {
                    // The long ones grow a second leaf's length out of the first, so they reach round their foe before they rise
                    float inner = Mth.lerp(wilt, Mth.lerp(shut, OPEN_ANGLE, SHUT_INNER + jitter), WILT_ANGLE);
                    float outer = Mth.lerp(wilt, Mth.lerp(shut, OPEN_ANGLE, SHUT_OUTER + jitter), WILT_ANGLE);
                    var bend = brush.leaf(hinge, turned(out, up, inner), along, LEAF, 4, LEAF[3], leaf, light);
                    brush.spines(hinge, turned(out, up, inner), along, 4, LEAF[3], temper, light);
                    brush.leaf(bend, turned(out, up, outer), along, LEAF, 0, LEAF[3], leaf, light);
                    brush.spines(bend, turned(out, up, outer), along, 0, LEAF[3], temper, light);
                }
                else
                {
                    float angle = Mth.lerp(wilt, Mth.lerp(shut, OPEN_ANGLE, SHORT_SHUT + jitter), WILT_ANGLE);
                    brush.leaf(hinge, turned(out, up, angle), along, LEAF, 0, LEAF[3], leaf, light);
                    brush.spines(hinge, turned(out, up, angle), along, 0, LEAF[3], temper, light);
                }
            }
        }
    }

    /** One lobe bent once, its lower rows at one angle off the ground and the rest at another. */
    private static void lobe(GlebeBrush brush, Vec3 hinge, Vec3 out, Vec3 up, Vec3 across, int[] sprite, float inner, float outer, int split, int color, int row, int light)
    {
        var bend = brush.leaf(hinge, turned(out, up, inner), across, sprite, split, sprite[3], color, light);
        brush.leaf(bend, turned(out, up, outer), across, sprite, row, split, color, light);
    }

    /** A direction lifted from another toward up by an angle in degrees. */
    private static Vec3 turned(Vec3 out, Vec3 up, float degrees)
    {
        double angle = Math.toRadians(degrees);
        return out.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
    }

    // The stalk's thorn

    private static void thorn(StrikeGround world, GlebeBrush brush, Strike strike, float age)
    {
        boolean mends = strike.strike.mends();
        boolean great = strike.strike.great();
        int temper = StrainSketch.temperColour(strike.strike.temper());
        double top = great ? GREAT_HEIGHT : BURR_HEIGHT;
        var head = strike.payload.head();
        var burr = strike.payload.potted().map(against -> GlebePotLook.over(head, against, Allele.STALK, top))
                .orElseGet(() -> Vec3.atBottomCenterOf(head).add(0, topped(world, head) ? top : NODE_HEIGHT, 0));
        var middle = strike.middle;
        var way = middle.subtract(burr);
        double distance = Math.max(way.length(), 0.01);
        way = way.scale(1 / distance);

        flecks(world, brush, burr, age, great ? DOWN_FLECKS * GREAT_DOWN : DOWN_FLECKS, strike.payload.seed(), temper, great ? GREAT_BURST : 1);

        float landed = strike.payload.lands();
        // Its tip stops just inside its foe
        double stop = Math.max(distance - strike.width / 2 + THORN_SUNK, 0);
        double tip = stop * Mth.clamp(age / landed, 0, 1);
        var at = burr.add(way.scale(tip));
        int light = world.light(at);
        if (mends)
        {
            if (age < landed)
                brush.facing(at, DOWN[0], temper, light);
            else
                flecks(world, brush, middle, age - landed, great ? MEND_FLECKS * GREAT_DOWN : MEND_FLECKS, strike.payload.seed() + 1, temper, 1);
            return;
        }
        if (age > landed + THORN_STAYS)
            return;
        int[] point = great ? GREAT_TIP : TIP;
        var foot = at.subtract(way.scale(point[3] * PIXEL));
        brush.rod(foot, way, point, light);
        for (var stem : great ? GREAT_SHAFT : new int[][] { SHAFT })
        {
            foot = foot.subtract(way.scale(stem[3] * PIXEL));
            brush.rod(foot, way, stem, light);
        }
        // A tuft of its burr's down flies at its foot, and is left behind as it strikes
        if (age < landed + 1)
            brush.facing(foot, DOWN[0], temper, light);
    }

    private static boolean topped(StrikeGround world, BlockPos head)
    {
        var state = world.block(head);
        return !state.hasProperty(GlebeStalkBlock.TOP) || state.getValue(GlebeStalkBlock.TOP);
    }

    // The creeper's lash

    private static void lash(StrikeGround world, GlebeBrush brush, Strike strike, float age)
    {
        boolean mends = strike.strike.mends();
        boolean great = strike.strike.great();
        float landed = strike.payload.lands();
        int temper = StrainSketch.temperColour(strike.strike.temper());
        int feed = GlebeTints.feed(strike.payload.feed());
        var head = strike.payload.head();
        var state = world.block(head);
        var potted = strike.payload.potted();
        var clung = potted.orElse(Direction.UP);
        for (var face : GlebeCreeperBlock.CLINGS)
        {
            if (state.hasProperty(GlebeCreeperBlock.FACES.get(face)) && state.getValue(GlebeCreeperBlock.FACES.get(face)))
            {
                clung = face;
                break;
            }
        }
        var out = new Vec3(-clung.getStepX(), -clung.getStepY(), -clung.getStepZ());
        var root = potted.isPresent() ? GlebePotLook.over(head, clung, Allele.CREEPER, 0) : Vec3.atCenterOf(head).subtract(out.scale(0.5 - PIXEL));

        flecks(world, brush, strike.middle, age - landed, great ? DOWN_FLECKS : MEND_FLECKS, strike.payload.seed() + 1, temper, great ? 1.3 : 0.8);
        if (age > landed + LASH_BACK)
            return;
        // Out it quickens then stops dead on its foe; back it starts slowly and coils up as it goes
        float gone = Mth.clamp(age / landed, 0, 1);
        float back = Mth.clamp((age - landed) / LASH_BACK, 0, 1);
        double reach = age < landed ? 1 - (1 - gone) * (1 - gone) : 1 - back * back * (3 - 2 * back);
        double coiled = age < landed ? 1 - gone : back;
        var rest = root.add(out.scale(LASH_REST));
        var tip = rest.lerp(strike.middle, reach);
        if (back > 0)
            tip = tip.lerp(root, back * 0.6);

        var way = tip.subtract(root);
        if (way.lengthSqr() < 1E-4)
            return;
        way = way.normalize();
        var first = GlebeBrush.square(way);
        var second = way.cross(first);
        var random = new Random(strike.payload.seed());
        double phase = random.nextDouble() * Math.PI * 2;
        double wide = Mth.lerp(coiled, LASH_STRETCHED, LASH_COILED);
        int runners = great ? GREAT_RUNNERS : 1;
        for (int r = 0; r < runners; r++)
        {
            double turn = phase + r * Math.PI * 2 / runners;
            var last = root;
            for (int i = 1; i <= LASH_STRETCHES; i++)
            {
                double along = i / (double) LASH_STRETCHES;
                double angle = turn + along * LASH_TURNS * Math.PI * 2 * (great ? 1.4 : 1);
                // Narrow where it is rooted and where it strikes
                double off = Math.sin(Math.PI * Math.min(along * 1.1, 1)) * (wide + (great ? GREAT_WOUND : 0));
                var at = root.lerp(tip, along).add(first.scale(Math.cos(angle) * off)).add(second.scale(Math.sin(angle) * off));
                int light = world.light(at);
                brush.cane(last, at, RUNNER[2], 1, i * 1.3, i * 5, feed, mends ? null : temper, light);
                if (mends && i % 3 == 0)
                    brush.facing(at, DOWN[1 + i % 2], temper, light);
                last = at;
            }
        }
        // Its burr goes with the tip and is spent on whoever it strikes
        if (age < landed)
        {
            int light = world.light(tip);
            brush.burr(tip.subtract(way.scale(3 * PIXEL)), way, great, feed, GlebeTints.yield(Allele.ARMED), light);
        }
        else if (mends && back < 0.5F)
            flower(brush, tip, way, first, second, temper, world.light(tip));
    }

    /** Five petals open round the end of a runner. */
    private static void flower(GlebeBrush brush, Vec3 at, Vec3 way, Vec3 first, Vec3 second, int color, int light)
    {
        for (int i = 0; i < 5; i++)
        {
            double angle = i * Math.PI * 2 / 5;
            var out = first.scale(Math.cos(angle)).add(second.scale(Math.sin(angle)));
            var along = out.scale(0.8).add(way.scale(0.6)).normalize();
            brush.leaf(at, along, way.cross(out).normalize(), PETAL, 0, PETAL[3], color, light);
        }
    }

    // The canopy's pod

    private static void pod(StrikeGround world, GlebeBrush brush, Strike strike, float age)
    {
        boolean mends = strike.strike.mends();
        boolean great = strike.strike.great();
        float landed = strike.payload.lands();
        int temper = StrainSketch.temperColour(strike.strike.temper());
        double in = (great ? GlebeFoliage.GREAT_CANOPY_HANG : GlebeFoliage.CANOPY_HANG) * PIXEL;
        double foothold = (great ? GlebeFoliage.GREAT_CANOPY_FOOT : GlebeFoliage.CANOPY_FOOT) * PIXEL;
        // A potted one's crown is a block of its own over its trunk
        var hung = strike.payload.potted().map(against -> GlebePotLook.over(strike.payload.head(), against, Allele.CANOPY, 1 + foothold))
                .orElseGet(() -> Vec3.atLowerCornerOf(strike.payload.head()).add(in, foothold, in));
        var lands = hung;
        if (strike.payload.potted().isPresent())
        {
            var way = strike.feet == null ? Vec3.ZERO : new Vec3(strike.feet.x - hung.x, 0, strike.feet.z - hung.z);
            way = way.lengthSqr() < 1E-6 ? new Vec3(1, 0, 0) : way.normalize();
            lands = hung.add(way.scale(POTTED_POD_FAR));
            hung = hung.add(way.scale(POTTED_POD_OUT));
        }
        if (strike.ground == null)
        {
            strike.ground = world.under(lands, strike.strike.drop() + 1.5);
            if (strike.ground == null)
                strike.ground = lands.add(0, -strike.strike.drop(), 0);
        }
        var ground = strike.ground;
        double size = (great ? 14 : 9) * PIXEL;
        if (age < landed)
        {
            // It hangs head down, so its tuft meets the ground first
            double fallen = age / landed;
            var foot = new Vec3(Mth.lerp(fallen, hung.x, ground.x), Mth.lerp(fallen * fallen, hung.y, ground.y + size), Mth.lerp(fallen, hung.z, ground.z));
            brush.burr(foot, new Vec3(0, -1, 0), great, GlebeTints.feed(strike.payload.feed()), GlebeTints.yield(Allele.ARMED),
                    world.light(foot));
            return;
        }
        float since = age - landed;
        flecks(world, brush, ground.add(0, size / 2, 0), since, great ? DOWN_FLECKS * GREAT_DOWN : DOWN_FLECKS, strike.payload.seed(), temper, great ? 2.2 : 1.5);
        if (since > POD_LIES)
            return;

        int count = great ? GREAT_THORNS : POD_THORNS;
        double reach = strike.strike.reach() + 0.5;
        var random = new Random(strike.payload.seed() + 1);
        boolean found = strike.landings != null;
        if (!found)
            strike.landings = new ArrayList<>();
        var middle = Vec3.atCenterOf(strike.payload.head());
        float thrown = Mth.clamp(since / (mends ? POD_THROW * 2 : POD_THROW), 0, 1);
        double sunk = Math.clamp((since - (POD_LIES - POD_SINK)) / POD_SINK, 0, 1);
        for (int i = 0; i < count; i++)
        {
            double angle = (i + random.nextDouble() * 0.7) / count * Math.PI * 2;
            double far = reach * (0.3 + 0.7 * Math.sqrt(random.nextDouble()));
            double steep = Math.toRadians(35 + random.nextDouble() * 35);
            double turn = angle + (random.nextDouble() - 0.5) * 0.8;
            var over = new Vec3(middle.x + Math.cos(angle) * far, ground.y + 1.2, middle.z + Math.sin(angle) * far);
            if (!found)
                strike.landings.add(world.under(over, 2.6));
            var landing = strike.landings.get(i);
            if (landing == null)
                continue;
            var start = ground.add(0, size / 2, 0);
            var at = start.lerp(landing, thrown).add(0, Math.sin(thrown * Math.PI) * POD_ARC, 0);
            int light = world.light(at.add(0, 0.1, 0));
            var out = new Vec3(Math.cos(turn), 0, Math.sin(turn));
            if (mends)
            {
                // Petals settle flat on the ground, a pixel over it
                double tilt = (1 - thrown) * 0.9 + 0.12;
                var along = out.scale(Math.cos(tilt)).add(0, Math.sin(tilt), 0);
                var across = new Vec3(-out.z, 0, out.x);
                brush.leaf(at.add(0, (1 - 2 * sunk) * PIXEL, 0), along, across, PETAL, 0, PETAL[3], temper, light);
                continue;
            }
            // Thrown points first, each ends stuck in the ground leaning back the way it came
            var down = out.scale(Math.cos(steep)).subtract(0, Math.sin(steep), 0);
            var tip = at.add(down.scale(thrown * POD_SUNK + sunk * (TIP[3] + SHAFT[3]) * PIXEL));
            var neck = tip.subtract(down.scale(TIP[3] * PIXEL));
            brush.rod(neck, down, TIP, light);
            brush.rod(neck.subtract(down.scale(SHAFT[3] * PIXEL)), down, SHAFT, light);
        }
    }

    /** Down burst from a point, each fleck thrown out, slowed by the air and falling, a size smaller as it goes. */
    private static void flecks(StrikeGround world, GlebeBrush brush, Vec3 from, float age, int count, long seed, int color, double far)
    {
        if (age < 0 || age > DOWN_TICKS)
            return;
        var random = new Random(seed);
        int light = world.light(from);
        // How far a throw of one block a tick has carried once the air has slowed it
        double carried = (1 - Math.pow(DOWN_DRAG, age)) / (1 - DOWN_DRAG);
        for (int i = 0; i < count; i++)
        {
            double around = random.nextDouble() * Math.PI * 2;
            double lift = random.nextDouble() * 1.4 - 0.4;
            double speed = far * DOWN_BURST * (0.15 + random.nextDouble() * 1.05);
            double sway = random.nextDouble() * Math.PI * 2;
            float ends = DOWN_TICKS * (0.6F + random.nextFloat() * 0.4F);
            int shape = random.nextInt(3);
            if (age > ends)
                continue;
            double fall = DOWN_FALL * Math.max(0, age - 3) * (0.6 + 0.4 * Math.sin(sway));
            var at = from.add(Math.cos(around) * speed * carried + Math.sin(sway + age * 0.35) * DOWN_SWAY, lift * speed * carried - fall,
                    Math.sin(around) * speed * carried + Math.cos(sway + age * 0.3) * DOWN_SWAY);
            float spent = age / ends;
            brush.facing(at, DOWN[spent > 0.75F ? 3 : spent > 0.4F ? Math.max(shape, 1) : shape == 2 ? 2 : 0], color, light);
        }
    }
}
