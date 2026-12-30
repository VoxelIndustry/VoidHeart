package net.voxelindustry.voidheart.common.content.abomination.jar;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDeaths;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;

/**
 * Filled jars dropped in the world: they never despawn, and one lost for good, killed or fallen out of the world, takes its creature with it and frees its
 * maker's place. Fire can't reach them, and a struck one is caught by {@link GlassJarItem#onDestroyed}.
 */
public final class LostJars
{
    /** How far under the world's floor an item falls before it is thrown away. */
    private static final int BELOW_WORLD = 64;

    private LostJars()
    {
    }

    public static void register()
    {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
        {
            if (entity instanceof ItemEntity item && GlassJarItem.jarred(item.getItem()) != null)
            {
                // A copy, so the entity is told its stack changed
                var stack = item.getItem().copy();
                if (GlassJarItem.emptyIfDismissed(level, stack))
                    item.setItem(stack);
                else
                {
                    if (GlassJarItem.renameIfNamed(level, stack))
                        item.setItem(stack);
                    item.setUnlimitedLifetime();
                }
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) ->
        {
            if (entity instanceof ItemEntity item && GlassJarItem.jarred(item.getItem()) != null && lostForGood(item, level))
                lose(level, item.getItem());
        });
    }

    /** Picked up, its stack empties or the entity is discarded where it lies; killed or fallen out of the world, it is gone. */
    private static boolean lostForGood(ItemEntity item, ServerLevel level)
    {
        var reason = item.getRemovalReason();
        if (reason == Entity.RemovalReason.KILLED)
            return true;
        return reason == Entity.RemovalReason.DISCARDED && item.getY() < level.getMinY() - BELOW_WORLD;
    }

    /**
     * The jar's creature dies with it: with a living Perennial Seed cut of it, it lies fallow as it was jarred, its place held to be grown back, as it
     * would dying out of the jar; otherwise its maker's place frees, if it still held it.
     */
    public static void lose(ServerLevel level, ItemStack stack)
    {
        var jarred = GlassJarItem.jarred(stack);
        if (jarred == null)
            return;
        var roster = AbominationRoster.get(level.getServer());
        // A copy of a jar whose creature is already gone tells nothing
        if (roster.placeOf(jarred.maker(), jarred.body()).isPresent() && !roster.isFallow(jarred.body()))
            AbominationDeaths.lost(level.getServer(), jarred.maker(), jarred.body(), jarred.design(), jarred.name(),
                    roster.lastSeen(jarred.body()).flatMap(AbominationRoster.Sighting::born),
                    AbominationDeaths.jarLost(AbominationDeaths.called(jarred.design().size(), jarred.name().orElse(""))));
        boolean fallow = !jarred.saved().isEmpty() && net.voxelindustry.voidheart.common.content.abomination.Perennials.regrows(jarred.design())
                         && roster.layFallow(jarred.maker(), jarred.design().size(), jarred.body(), jarred.saved());
        if (!fallow)
            roster.release(jarred.maker(), jarred.design().size(), jarred.body());
    }
}
