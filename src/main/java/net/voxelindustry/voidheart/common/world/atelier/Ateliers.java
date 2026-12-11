package net.voxelindustry.voidheart.common.world.atelier;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.world.OldRegions;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import java.util.logging.Level;

/**
 * Which ateliers are built. A world made before ateliers keeps the Underway it already generated: an atelier whose hub, district or the
 * chasms between them lie in a region file the Daedalus had then is never built, and that post keeps its fort.
 * <p>
 * The region files are listed once, the first time a world starts with ateliers, and kept beside the world so the answer never changes.
 */
public final class Ateliers
{
    private static final String FILE = VoidHeart.MODID + "_ateliers.dat";

    private static volatile Set<Long> oldRegions = Set.of();
    /** Whether the list of old regions couldn't be read, so no atelier is built at all. */
    private static volatile boolean noneBuilt;

    private Ateliers()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STARTING.register(Ateliers::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> use(Set.of(), false));
    }

    /** @return the atelier built under a district, or null when it has none */
    public static AtelierSite at(long seed, DistrictPos pos)
    {
        var site = AtelierSite.at(seed, pos);
        return site != null && isBuilt(site) ? site : null;
    }

    /** @return the atelier a hub leads to, or null when it is not built */
    public static AtelierSite ofHub(long seed, DistrictPos hub)
    {
        if (!UnderwayNetwork.isLineColumn(seed, hub.x()) || !UnderwayNetwork.isLineRow(seed, hub.z()))
            return null;
        var site = AtelierSite.ofHub(seed, hub);
        return isBuilt(site) ? site : null;
    }

    public static boolean isBuilt(AtelierSite site)
    {
        return !noneBuilt && isBuilt(site, oldRegions);
    }

    static boolean isBuilt(AtelierSite site, Set<Long> regions)
    {
        int minX = Math.min(site.hub().originX(), site.district().originX());
        int minZ = Math.min(site.hub().originZ(), site.district().originZ());
        int maxX = Math.max(site.hub().originX(), site.district().originX()) + DistrictPos.SIZE - 1;
        int maxZ = Math.max(site.hub().originZ(), site.district().originZ()) + DistrictPos.SIZE - 1;
        return !OldRegions.touches(regions, minX, minZ, maxX, maxZ);
    }

    private static void load(MinecraftServer server)
    {
        try
        {
            use(OldRegions.load(server, FILE), false);
        } catch (IOException e)
        {
            // Without the list nothing is known of what was there before, so no atelier is risked over an old fort
            VoidHeart.LOGGER.log(Level.SEVERE, "Could not read which regions of the Daedalus came before ateliers, so none will be built", e);
            use(Set.of(), true);
        }
    }

    private static void use(Set<Long> regions, boolean none)
    {
        oldRegions = Set.copyOf(regions);
        noneBuilt = none;
        UnderwayPlans.clear();
        DistrictPlans.clear();
        ShoresPlan.clear();
    }

    static Set<Long> list(Path folder) throws IOException
    {
        return OldRegions.list(folder);
    }

    static long key(int x, int z)
    {
        return OldRegions.key(x, z);
    }
}
