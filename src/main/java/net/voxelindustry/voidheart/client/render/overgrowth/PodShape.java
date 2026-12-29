package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.PodSize;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A pod as whole lumps two pixels a side, in two lids as they lie shut: the near one low, the far one over it, a slit between them that runs out toward both
 * ends. It lies along X, its slit toward +Z. Pure.
 */
final class PodShape
{
    enum Kind
    {
        HUSK, LIP, INNER
    }

    static final int LUMP = 2;
    /** How wide a stretch of a sheet's patch is, in pixels: no face is any larger, or it would run off its patch. */
    static final int TILE = 24;
    /** How far in from its edge a lid's lip runs, in pixels, and how thick a lid is, in lumps, its husk being the first. */
    private static final float LIP = 2.2F;
    private static final int   THICK = 2;
    /** How thick the bed under a sleeper is, in lumps, and how much narrower than its pod. */
    private static final int   BED = 1;
    private static final float BED_IN = 2;
    /** How high over the ground the slit lies, seen from the middle of a pod, and half how wide it is there, in radians. */
    private static final float SLIT = 0.74F, PARTED = 0.17F;
    /** How soon it draws in to its ends, along and across. */
    private static final float ALONG = 2.4F, ACROSS = 2.1F;

    private PodShape()
    {
    }

    /** @param far whether it is the lid over the slit, or the one under it */
    static List<Lumps.Face<Kind>> lid(PodSize size, boolean far)
    {
        int half = size.half() / LUMP + 1, tall = size.high() / LUMP + 1;
        var faces = new ArrayList<Lumps.Face<Kind>>();
        for (var face : Lumps.<Kind>faces(LUMP, -half, 0, half, tall, (x, y, z) -> at(size, far, x, y, z)))
            tiled(face, faces);
        return List.copyOf(faces);
    }

    /** What a sleeper lies on, which closes a pod from below. */
    static List<Lumps.Face<Kind>> bed(PodSize size)
    {
        int half = size.half() / LUMP + 1;
        var faces = new ArrayList<Lumps.Face<Kind>>();
        for (var face : Lumps.<Kind>faces(LUMP, -half, 0, half, BED, (x, y, z) -> over(size, x, 0, z, BED_IN) <= 1 ? Kind.INNER : null))
            tiled(face, faces);
        return List.copyOf(faces);
    }

    private static @Nullable Kind at(PodSize size, boolean far, float x, float y, float z)
    {
        if (!in(size, x, y, z))
            return null;
        // From the ground before it over its top to the ground behind it
        float round = (float) Math.atan2(y / size.high(), z / size.deep());
        float ends = Math.min(1, Math.abs(x) / size.half() * 1.12F), parted = PARTED * Mth.sqrt(1 - ends * ends);
        float slit = SLIT * (1 - 0.35F * ends * ends), past = far ? round - slit - parted : slit - parted - round;
        if (past < 0)
            return null;
        int deep = deep(size, x, y, z);
        if (deep > THICK)
            return null;
        float reach = Mth.sqrt(y * y + z * z);
        if (past * reach < LIP)
            return Kind.LIP;
        return deep == 1 ? Kind.HUSK : Kind.INNER;
    }

    private static boolean in(PodSize size, float x, float y, float z)
    {
        return over(size, x, Math.max(0, y), z, 0) <= 1;
    }

    /** How many lumps in from its outside one lies, edges and faces between lumps counting alike so that no hole is left where it curves. */
    private static int deep(PodSize size, float x, float y, float z)
    {
        for (int deep = 1; deep <= THICK; deep++)
        {
            float off = deep * LUMP;
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++)
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) < 3 && !in(size, x + dx * off, y + dy * off, z + dz * off))
                            return deep;
        }
        return THICK + 1;
    }

    /** Past 1 outside it, with so many pixels taken off all round. */
    private static float over(PodSize size, float x, float y, float z, float off)
    {
        return (float) (Math.pow(Math.abs(x) / (size.half() - off), ALONG) + Math.pow(Math.abs(z) / (size.deep() - off), ACROSS) + Math.pow(y / (size.high() - off), ACROSS));
    }

    private static void tiled(Lumps.Face<Kind> face, List<Lumps.Face<Kind>> into)
    {
        for (int a0 = face.a0(); a0 < face.a1(); )
        {
            int a1 = Math.min(face.a1(), (Math.floorDiv(a0, TILE) + 1) * TILE);
            for (int b0 = face.b0(); b0 < face.b1(); )
            {
                int b1 = Math.min(face.b1(), (Math.floorDiv(b0, TILE) + 1) * TILE);
                into.add(new Lumps.Face<>(face.kind(), face.axis(), face.positive(), face.plane(), a0, b0, a1, b1));
                b0 = b1;
            }
            a0 = a1;
        }
    }
}
