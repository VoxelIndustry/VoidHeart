package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What every walking machine of the Underway shows: how far it has woken, whether its section has power, and the line and streak of its bolts. */
public class SecurityMobRenderState extends LivingEntityRenderState
{
    /** How far it has woken, from cold at 0 to under pressure at 1. */
    public float wake;
    /** Whether it is refitted, and wears the band that tells it. */
    public boolean refitted;
    /** Whether its section has power. */
    public boolean live;
    public float attack;
    /** How far its leg swings in a kick, from -1 drawn back to 1 straight out in front. */
    public float kick;
    /** Where its bolts leave from, from its position. */
    public Vec3 muzzle = Vec3.ZERO;
    public @Nullable Vec3 aimTo;
    public boolean locked;
    public @Nullable Vec3 tracerTo;
    public float tracerFade;
    /** How far it has swollen and whitened, as a sapper does while its fuse burns, from 0 to 1. */
    public float swell;

    public static class Mantlet extends SecurityMobRenderState
    {
        /** How far the slit in its shield is open, from 0 to 1. */
        public float slit;
    }

    public static class RamCart extends SecurityMobRenderState
    {
        /** How far its wheels have turned, in radians. */
        public float roll;
        /** Whether it builds steam for a charge, which makes it shake. */
        public boolean windingUp;
    }

    public static class Fitter extends SecurityMobRenderState
    {
        /** How far its arm is raised to its work, from 0 to 1. */
        public float reach;
    }

    public static class Stoker extends SecurityMobRenderState
    {
        /** How far its firebox door hangs open, from 0 to 1. */
        public float door;
        /** How far it has drawn back for a ram, below 0, or lunged, above 0. */
        public float ram;
        /** How full its section's cell is, from 0 to 1. */
        public float fill;
    }

    public static class Marshal extends SecurityMobRenderState
    {
        /** How far its shutters stand open, from 0 to 1. */
        public float shutters;
        /** Whether its shutters clatter at whom it signals. */
        public boolean signalling;
        /** How long its lamp has swept the ceiling as it calls its reserve, in ticks, or 0. */
        public float sweep;
        /** Where whom it marked stands, from its own feet, or null; and how wide and tall they are. */
        public @Nullable Vec3 marked;
        public float markedWidth;
        public float markedHeight;
    }

    public static class Gunlayer extends SecurityMobRenderState
    {
        /** How far its rifle is shouldered along its aim, from 0 to 1, and how far its rangefinder's lenses have turned, in radians. */
        public float shoulder;
        public float lenses;
        /** How far through a swing of its rifle's butt it is, from 0 to 1, or 0 when it does not club. */
        public float club;
        /** Where the way it shows glances, from its own feet: its aiming line while it lays, its round's streak just after. */
        public final java.util.List<Vec3> bends = new java.util.ArrayList<>();
        /** For each glance of its aiming line, the axis its face lies across and whether it looks the positive way. */
        public final int[] bendAxes = new int[2];
        public final boolean[] bendsPositive = new boolean[2];
        /** Where its aiming line ends, at whom it lays, and where its round stopped, or null. */
        public @Nullable Vec3 aimEnd;
        public @Nullable Vec3 tracerEnd;
    }
}
