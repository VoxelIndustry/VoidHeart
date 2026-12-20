package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.world.shores.CenserCourt;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * The smoke lying in the Thurifer's censer courts ({@link CenserCourt}). Whoever stands in it is hidden from the throne's light, and the army sees them,
 * or anyone from inside it, only within {@link #SIGHT}. The server reads the courts from the plan; each client keeps those its urns told it of
 * ({@link PaleUrnTile#smoke}), which the smoke's drawing and its own fog read. Nothing is saved.
 */
public final class CenserSmokes
{
    /** How far the army sees whoever stands in a court's smoke, or out of it from inside. */
    public static final double SIGHT = 4;
    /** How far from a court's middle a place may lie and still be in its smoke. */
    private static final double NEAR = CenserCourt.HALF_MOST * Math.sqrt(2) + 1;

    /** One court's smoke as a client knows it: its middle, half its floor, the height those in it stand at, and the land's top round it. */
    public record Smoke(Level level, BlockPos urn, int half, int floor, int feet)
    {
        public boolean holds(double x, double y, double z)
        {
            return CenserCourt.inSmoke(urn.getX(), urn.getZ(), half, floor, feet, x, y, z);
        }

        /** The height its smoke stands to. */
        public double top()
        {
            return CenserCourt.smokeTop(feet);
        }

        public AABB box()
        {
            return new AABB(urn.getX() - half, floor - 0.5, urn.getZ() - half, urn.getX() + half + 1, top(), urn.getZ() + half + 1);
        }
    }

    private static final Map<BlockPos, Smoke> SEEN = new HashMap<>();

    private CenserSmokes()
    {
    }

    /** Whether a place lies in a court's smoke: from the plan on the server, from what its urns told it on a client. */
    public static boolean hides(Level level, double x, double y, double z)
    {
        if (level.dimension() != VoidShores.WORLD_KEY)
            return false;
        if (!(level instanceof ServerLevel server))
        {
            for (var smoke : seen(level))
                if (smoke.holds(x, y, z))
                    return true;
            return false;
        }
        int dominion = ShoresTerrain.dominionNear((int) Math.floor(x));
        var plan = ShoresPlan.of(server.getSeed());
        if (plan.pilgrim(dominion) != ShoresPilgrim.THURIFER)
            return false;
        return plan.marks(dominion).near(x, z, NEAR) instanceof CenserCourt court && court.inSmoke(x, y, z);
    }

    /** Whether someone's eyes lie in a court's smoke. */
    public static boolean hides(Entity entity)
    {
        return hides(entity.level(), entity.getX(), entity.getEyeY(), entity.getZ());
    }

    /** Whether a court's smoke leaves someone in sight of a looker: near enough, or with neither of them in it. */
    public static boolean seenThrough(Entity looker, Entity target)
    {
        return looker.distanceToSqr(target) <= SIGHT * SIGHT || !hides(target) && !hides(looker);
    }

    // ---- The client's

    /** Keeps a court's smoke an urn told the client of. */
    public static void seen(Smoke smoke)
    {
        SEEN.put(smoke.urn(), smoke);
    }

    public static void gone(BlockPos urn)
    {
        SEEN.remove(urn);
    }

    /** The smoke the client knows of in a level, forgetting that of any other. */
    public static Collection<Smoke> seen(Level level)
    {
        SEEN.values().removeIf(smoke -> smoke.level() != level);
        return SEEN.values();
    }

    public static void forget()
    {
        SEEN.clear();
    }
}
