package net.voxelindustry.voidheart.common.world.underway;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.world.OldRegions;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.io.IOException;
import java.util.Set;
import java.util.logging.Level;

/**
 * Which forts are armed: given refits, fuller garrisons, lockers and supply crates. Every fort is, except in a world made before them, where a fort
 * under a region file the Daedalus already had keeps the fort it had. Its units are named by their place in the fort's list, so a fort half
 * generated must never gain units its written chunks will never post.
 * <p>
 * The region files are listed once, the first time a world starts with armed forts, and kept beside the world.
 */
public final class ArmedForts
{
    private static final String FILE = VoidHeart.MODID + "_armed_forts.dat";

    private static volatile Set<Long> oldRegions = Set.of();
    /** Whether the list of old regions couldn't be read, so no fort is armed at all. */
    private static volatile boolean noneArmed;
    /** Set by tests that plan the fort a world made before armed forts keeps. */
    private static final ThreadLocal<Boolean> UNARMED = ThreadLocal.withInitial(() -> false);

    private ArmedForts()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STARTING.register(ArmedForts::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> use(Set.of(), false));
    }

    public static boolean isArmed(DistrictPos pos)
    {
        return !UNARMED.get() && !noneArmed && isArmed(pos, oldRegions);
    }

    static boolean isArmed(DistrictPos pos, Set<Long> regions)
    {
        return !OldRegions.touches(regions, pos.originX(), pos.originZ(), pos.originX() + DistrictPos.SIZE - 1, pos.originZ() + DistrictPos.SIZE - 1);
    }

    /** Plans as a world made before armed forts would, for tests. Nothing it plans is kept. */
    static <T> T unarmed(java.util.function.Supplier<T> plan)
    {
        UNARMED.set(true);
        try
        {
            return plan.get();
        } finally
        {
            UNARMED.set(false);
        }
    }

    private static void load(MinecraftServer server)
    {
        try
        {
            use(OldRegions.load(server, FILE), false);
        } catch (IOException e)
        {
            // Without the list nothing is known of what was there before, so no fort risks posting units its written chunks lack
            VoidHeart.LOGGER.log(Level.SEVERE, "Could not read which regions of the Daedalus came before armed forts, so none will be armed", e);
            use(Set.of(), true);
        }
    }

    private static void use(Set<Long> regions, boolean none)
    {
        oldRegions = Set.copyOf(regions);
        noneArmed = none;
        UnderwayPlans.clear();
    }
}
