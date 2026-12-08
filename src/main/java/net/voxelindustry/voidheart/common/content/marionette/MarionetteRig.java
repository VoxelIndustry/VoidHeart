package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * Where a Marionette's strings run. Each rises from a limb toward a control bar above the puppet, leaning after it as it glides, and fades into the dark
 * {@link MarionetteBalance#STRING_LENGTH} up, or ends sooner at a ceiling it vanishes into. The server lays its strings' hit targets along these lines and the
 * client draws them from the model's own limbs, so both agree on where a blow must land.
 * <p>
 * Offsets are in blocks in the puppet's own frame, from its feet: to its right, up, and forward.
 */
public final class MarionetteRig
{
    public enum Limb
    {
        HEAD,
        BACK,
        RIGHT_HAND,
        LEFT_HAND
    }

    public record Anchor(Limb limb, double right, double up, double forward)
    {
    }

    public enum Kind
    {
        // A head string from the top of its shako and one to each wrist, its arms held out before it with the sabre in the right hand
        SOLDIER(List.of(new Anchor(Limb.HEAD, 0, 2.297, 0),
                new Anchor(Limb.RIGHT_HAND, 0.35, 0.947, 0.335),
                new Anchor(Limb.LEFT_HAND, -0.35, 0.947, 0.335))),
        // Arms raised over its head, a string to each hand
        DANCER(List.of(new Anchor(Limb.RIGHT_HAND, 0.146, 2.027, 0),
                new Anchor(Limb.LEFT_HAND, -0.146, 2.027, 0))),
        // Arms out wide with a knife in each hand, strung at the crown, between the shoulders and at both wrists
        JESTER(List.of(new Anchor(Limb.HEAD, 0, 2.075, 0),
                new Anchor(Limb.BACK, 0, 1.35, -0.125),
                new Anchor(Limb.RIGHT_HAND, 0.903, 1.222, 0),
                new Anchor(Limb.LEFT_HAND, -0.903, 1.222, 0)));

        private final List<Anchor> anchors;

        Kind(List<Anchor> anchors)
        {
            this.anchors = anchors;
        }

        public List<Anchor> anchors()
        {
            return anchors;
        }

        public int strings()
        {
            return anchors.size();
        }

        public int allCut()
        {
            return (1 << anchors.size()) - 1;
        }
    }

    /**
     * @param bottom  where it leaves the limb
     * @param top     where it ends, at its full length or at a ceiling
     * @param fullTop where it would fade out with nothing above, which sets how faded it is at {@code top}
     */
    public record StringLine(Vec3 bottom, Vec3 top, Vec3 fullTop)
    {
        /** How opaque the string is a share {@code along} of the way from the limb to its end. */
        public float alphaAt(double along)
        {
            double full = fullTop.y - bottom.y;
            if (full <= 0)
                return 0;
            double height = Mth.lerp(along, bottom.y, top.y) - bottom.y;
            return (float) Mth.clamp(1 - height / full, 0, 1);
        }

        public double length()
        {
            return top.distanceTo(bottom);
        }
    }

    /**
     * How the body hangs once strings are gone: rolled toward the side whose string is cut, in radians, positive toward its right, and pitched forward
     * when its head or back hangs free.
     */
    public record Sag(float roll, float pitch)
    {
        public static final Sag NONE = new Sag(0, 0);
    }

    private MarionetteRig()
    {
    }

    public static boolean isCut(int cutMask, int index)
    {
        return (cutMask & 1 << index) != 0;
    }

    public static int cutCount(int cutMask)
    {
        return Integer.bitCount(cutMask);
    }

    public static Sag sag(Kind kind, int cutMask)
    {
        float roll = 0;
        float pitch = 0;
        var anchors = kind.anchors();
        for (int i = 0; i < anchors.size(); i++)
        {
            if (!isCut(cutMask, i))
                continue;
            var anchor = anchors.get(i);
            switch (anchor.limb())
            {
                case RIGHT_HAND -> roll += MarionetteBalance.SAG_ROLL;
                case LEFT_HAND -> roll -= MarionetteBalance.SAG_ROLL;
                case HEAD, BACK -> pitch += MarionetteBalance.SAG_PITCH;
            }
        }
        // Both hands cut leave it level but slumped
        if (roll == 0 && pitch == 0 && cutMask != 0)
            pitch = MarionetteBalance.SAG_PITCH / 2;
        return new Sag(Mth.clamp(roll, -MarionetteBalance.MAX_SAG, MarionetteBalance.MAX_SAG), Math.min(pitch, MarionetteBalance.MAX_SAG));
    }

    /**
     * An offset in the puppet's frame turned into the world's, after the body has sagged about its feet.
     */
    public static Vec3 toWorld(double right, double up, double forward, float yawDegrees, Sag sag)
    {
        // Rolled about the forward axis and pitched about the right one, both through the feet
        double cosR = Mth.cos(sag.roll());
        double sinR = Mth.sin(sag.roll());
        double rolledRight = right * cosR + up * sinR;
        double rolledUp = up * cosR - right * sinR;
        double cosP = Mth.cos(sag.pitch());
        double sinP = Mth.sin(sag.pitch());
        double pitchedForward = forward * cosP + rolledUp * sinP;
        double pitchedUp = rolledUp * cosP - forward * sinP;

        float yaw = yawDegrees * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw);
        double cos = Mth.cos(yaw);
        // Minecraft faces +z at yaw 0, with its right toward -x
        double x = -sin * pitchedForward - cos * rolledRight;
        double z = cos * pitchedForward - sin * rolledRight;
        return new Vec3(x, pitchedUp, z);
    }

    /**
     * @param feet    where the puppet stands
     * @param sway    how far the control bar leads the body, in blocks, as it is drawn along
     * @param ceiling the world height of the first solid surface over the string, or positive infinity
     */
    public static StringLine line(Kind kind, int index, Vec3 feet, float yawDegrees, Sag sag, Vec3 sway, double ceiling)
    {
        var anchor = kind.anchors().get(index);
        var bottom = feet.add(toWorld(anchor.right(), anchor.up(), anchor.forward(), yawDegrees, sag));
        // The control bar sits over the middle of the body: each string leans in toward it
        double barX = feet.x + sway.x;
        double barZ = feet.z + sway.z;
        double converge = MarionetteBalance.STRING_CONVERGE;
        var fullTop = new Vec3(Mth.lerp(converge, bottom.x, barX) + sway.x * (1 - converge),
                bottom.y + MarionetteBalance.STRING_LENGTH,
                Mth.lerp(converge, bottom.z, barZ) + sway.z * (1 - converge));
        return new StringLine(bottom, clip(bottom, fullTop, ceiling), fullTop);
    }

    static Vec3 clip(Vec3 bottom, Vec3 fullTop, double ceiling)
    {
        if (fullTop.y <= ceiling)
            return fullTop;
        if (ceiling <= bottom.y)
            return bottom;
        double t = (ceiling - bottom.y) / (fullTop.y - bottom.y);
        return bottom.lerp(fullTop, t);
    }

    /**
     * Whether a stretch of string passes through a box, as a sweep's reach.
     */
    public static boolean crosses(StringLine line, AABB box)
    {
        return box.contains(line.bottom()) || box.contains(line.top()) || box.clip(line.bottom(), line.top()).isPresent();
    }

    /**
     * Which of the strings a sweep crosses it cuts: the nearest, unless the blow itself already cut a string, and each of the others by the chance its
     * Sweeping Edge gives.
     *
     * @param crossed      the strings it crosses, nearest first
     * @param blowCutOne   whether the blow the sweep came from landed on a string and cut it
     * @param sweepingEdge the level of Sweeping Edge on the weapon
     */
    public static <T> List<T> sweepCuts(List<T> crossed, boolean blowCutOne, int sweepingEdge, DoubleSupplier roll)
    {
        double extra = Math.min(1, sweepingEdge * MarionetteBalance.SWEEP_EXTRA_CHANCE_PER_LEVEL);
        var cuts = new ArrayList<T>();
        for (int index = 0; index < crossed.size(); index++)
        {
            if (index == 0 && !blowCutOne || extra > 0 && roll.getAsDouble() < extra)
                cuts.add(crossed.get(index));
        }
        return cuts;
    }

    /**
     * The box a string's hit target fills: its line, thickened so a blow aimed at the thread lands.
     */
    public static AABB hitBox(StringLine line)
    {
        double half = MarionetteBalance.STRING_HIT_WIDTH / 2;
        return new AABB(line.bottom(), line.top()).inflate(half, 0, half);
    }

    /**
     * How far the control bar leads a body moving at {@code motion} blocks a tick, never so far its strings lie down.
     */
    public static Vec3 sway(Vec3 motion)
    {
        var lead = new Vec3(motion.x, 0, motion.z).scale(MarionetteBalance.SWAY_LEAD);
        double length = lead.length();
        return length > MarionetteBalance.MAX_SWAY ? lead.scale(MarionetteBalance.MAX_SWAY / length) : lead;
    }

    /**
     * How fast a puppet goes with some of its strings cut, as a share of its full speed.
     */
    public static double speedShare(Kind kind, int cutMask)
    {
        return 1 - MarionetteBalance.CUT_SLOWDOWN * cutCount(cutMask) / kind.strings();
    }

    /**
     * Its jerky glide: a lurch forward for part of each step, then near stillness. Zero to one over {@link MarionetteBalance#STEP_TICKS}.
     */
    public static double stepPulse(long tick)
    {
        double phase = Math.floorMod(tick, MarionetteBalance.STEP_TICKS) / (double) MarionetteBalance.STEP_TICKS;
        return phase < MarionetteBalance.LURCH_SHARE ? MarionetteBalance.LURCH_SPEED : MarionetteBalance.REST_SPEED;
    }
}
