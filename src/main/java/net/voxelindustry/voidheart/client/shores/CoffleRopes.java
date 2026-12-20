package net.voxelindustry.voidheart.client.shores;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.army.Captive;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The tarred ropes tying a coffle's captives wrist to wrist, as each client sees them: where each rope runs and how it sags, and what is left of one once
 * it is cut, by a captive freed, killed or let into the pens. A cut rope drops from the wrists it still hangs from to lie on the ground, then crumbles back
 * to the knot as ash. Ropes are drawn by each captive's renderer, the one behind drawing the rope to the one ahead.
 */
public final class CoffleRopes
{
    /** Where the cord binds a captive's wrists: how high, and how far before it. */
    static final double WRIST_Y       = 1.035;
    static final double WRIST_FORWARD = 0.28;
    /** Where the rope from behind is knotted on the cord, to the captive's right of its wrists, so the rope runs past its side. */
    static final double KNOT_SIDE     = 0.3;
    /** How long a rope is between two captives: it sags while they walk closer than this, and is drawn taut further apart. */
    static final double LENGTH        = 2.4;
    /** The deepest a rope sags, so it never drags on the ground. */
    static final double MOST_SAG      = 0.7;
    /** How many pieces a rope is drawn in. */
    public static final int PIECES    = 12;
    /** How long a cut rope takes to drop to the ground, and how long it then takes to crumble back to the knot. */
    static final int    FALL          = 8;
    static final int    CRUMBLE       = 40;
    /** How far from the knot a cut rope lies on the ground at most. */
    static final double SLACK_REACH   = 1.6;
    /** Just over the ground, so the rope lying there doesn't sink into it. */
    static final double ON_GROUND     = 0.03;
    /** How often a crumbling rope sheds a fleck of ash. */
    static final int    ASH_EVERY     = 3;

    /** A rope seen last tick: who it runs to and where its two ends were. */
    private record Link(int ahead, Vec3 from, Vec3 to)
    {
    }

    /**
     * What is left of a cut rope: the captive it still hangs from, whether from its wrists, as the one behind, or from the knot on its cord, as the one
     * ahead, where its loose end was when it was cut, and when.
     */
    public record Loose(int anchor, boolean fromWrists, Vec3 end, long cutAt)
    {
        /** Where it hangs from on its captive. */
        public Vec3 hangsFrom(Captive captive, float partialTicks)
        {
            return fromWrists ? wrist(captive, partialTicks) : knot(captive, partialTicks);
        }
    }

    private static Map<Integer, Link> links = new HashMap<>();
    private static final List<Loose>  LOOSE = new ArrayList<>();

    private CoffleRopes()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(CoffleRopes::tick);
    }

    /** Where the cord binds a captive's wrists, standing at a place and facing a way. */
    public static Vec3 wrist(Vec3 at, float bodyYaw)
    {
        float yaw = bodyYaw * Mth.DEG_TO_RAD;
        return at.add(-Mth.sin(yaw) * WRIST_FORWARD, WRIST_Y, Mth.cos(yaw) * WRIST_FORWARD);
    }

    /** Where the rope from behind is knotted on a captive's cord. */
    public static Vec3 knot(Vec3 at, float bodyYaw)
    {
        float yaw = bodyYaw * Mth.DEG_TO_RAD;
        return wrist(at, bodyYaw).add(-Mth.cos(yaw) * KNOT_SIDE, 0, -Mth.sin(yaw) * KNOT_SIDE);
    }

    public static Vec3 wrist(Captive captive, float partialTicks)
    {
        return wrist(captive.getPosition(partialTicks), Mth.rotLerp(partialTicks, captive.yBodyRotO, captive.yBodyRot));
    }

    public static Vec3 knot(Captive captive, float partialTicks)
    {
        return knot(captive.getPosition(partialTicks), Mth.rotLerp(partialTicks, captive.yBodyRotO, captive.yBodyRot));
    }

    /** The captive ahead a captive's rope runs to, if it is roped and that captive is about. */
    public static @Nullable Captive ahead(ClientLevel level, Captive captive)
    {
        int id = captive.ropedTo();
        return id >= 0 && level.getEntity(id) instanceof Captive ahead ? ahead : null;
    }

    /** A rope's points from one end to the other, sagging as a rope of {@link #LENGTH} would between them. */
    public static Vec3[] hanging(Vec3 from, Vec3 to)
    {
        double span = from.distanceTo(to);
        double sag = span < LENGTH ? Math.min(MOST_SAG, Math.sqrt(3 * span * (LENGTH - span) / 8)) : 0;
        var points = new Vec3[PIECES + 1];
        for (int piece = 0; piece <= PIECES; piece++)
        {
            double t = piece / (double) PIECES;
            var at = from.lerp(to, t);
            points[piece] = at.add(0, -sag * 4 * t * (1 - t), 0);
        }
        return points;
    }

    /**
     * A cut rope's points from the knot it hangs from, a number of ticks after it was cut: its loose end drops from where it was to the ground beside the
     * knot, the rope falling steeply from the knot and lying along the ground; then it crumbles back toward the knot, fewer of its points left.
     */
    public static Vec3[] loose(Vec3 knot, double ground, Vec3 end, float age)
    {
        var flat = new Vec3(end.x - knot.x, 0, end.z - knot.z);
        double reach = flat.length();
        var lying = new Vec3(knot.x, ground + ON_GROUND, knot.z).add(reach > SLACK_REACH ? flat.scale(SLACK_REACH / reach) : flat);
        float fall = Math.min(1, age / FALL);
        fall = fall * fall;
        var tip = end.lerp(lying, fall);
        double left = 1 - Mth.clamp((age - FALL) / CRUMBLE, 0, 1);
        int pieces = (int) Math.ceil(PIECES * left);
        var points = new Vec3[Math.max(0, pieces) + 1];
        double dy = tip.y - knot.y;
        for (int piece = 0; piece < points.length; piece++)
        {
            double t = Math.min(left, piece / (double) PIECES);
            // Taut as it was while it falls, then down from the knot steeply and along the ground
            double hangingY = knot.y + dy * t;
            double slackY = knot.y + dy - dy * (1 - t) * (1 - t);
            points[piece] = new Vec3(Mth.lerp(t, knot.x, tip.x), Mth.lerp(fall, hangingY, slackY), Mth.lerp(t, knot.z, tip.z));
        }
        return points;
    }

    /** What is left of the ropes cut from a captive. */
    public static List<Loose> looseFrom(int anchor)
    {
        List<Loose> found = null;
        for (var loose : LOOSE)
        {
            if (loose.anchor() == anchor)
            {
                if (found == null)
                    found = new ArrayList<>();
                found.add(loose);
            }
        }
        return found == null ? List.of() : found;
    }

    public static boolean gone(Loose loose, long now)
    {
        return now - loose.cutAt() > FALL + CRUMBLE;
    }

    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null)
        {
            links.clear();
            LOOSE.clear();
            return;
        }
        if (minecraft.isPaused())
            return;
        long now = level.getGameTime();
        var seen = new HashMap<Integer, Link>();
        for (var entity : level.entitiesForRendering())
        {
            if (!(entity instanceof Captive captive) || !captive.isAlive())
                continue;
            var ahead = ahead(level, captive);
            if (ahead != null)
                seen.put(captive.getId(), new Link(ahead.getId(), wrist(captive, 1), knot(ahead, 1)));
        }
        for (var cut : links.entrySet())
        {
            var still = seen.get(cut.getKey());
            if (still != null && still.ahead() == cut.getValue().ahead())
                continue;
            // The rope stays hanging from the one behind if it is still about, else from the one ahead
            var link = cut.getValue();
            if (level.getEntity(cut.getKey()) instanceof Captive behind && behind.isAlive())
                LOOSE.add(new Loose(behind.getId(), true, link.to(), now));
            else if (level.getEntity(link.ahead()) instanceof Captive ahead && ahead.isAlive())
                LOOSE.add(new Loose(ahead.getId(), false, link.from(), now));
        }
        links = seen;
        LOOSE.removeIf(loose -> gone(loose, now) || !(level.getEntity(loose.anchor()) instanceof Captive));
        // A crumbling rope sheds ash where it is crumbling
        if (now % ASH_EVERY == 0)
        {
            for (var loose : LOOSE)
            {
                float age = now - loose.cutAt();
                if (age <= FALL || !(level.getEntity(loose.anchor()) instanceof Captive anchor))
                    continue;
                var points = loose(loose.hangsFrom(anchor, 1), anchor.getY(), loose.end(), age);
                var tip = points[points.length - 1];
                level.addParticle(ParticleTypes.WHITE_ASH, tip.x, tip.y + 0.05, tip.z, 0, 0.01, 0);
            }
        }
    }
}
