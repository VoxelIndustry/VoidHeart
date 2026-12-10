package net.voxelindustry.voidheart.common.content.works;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Whether a player knows of an item: one no recipe makes is known to all, as are those a recipe they researched makes. What only recipes they have
 * yet to research make stays veiled to them, as a covenant's log shows it.
 */
public final class ItemKnowing
{
    /** How long the kinds every recipe makes, and each player's, are kept before being worked out again, in ticks. */
    private static final long MAX_AGE = 20 * 60;

    /** What a player knew when it was worked out, by the research they had finished then. */
    private record Known(Set<Item> made, long builtAt, int revision)
    {
    }

    private static Known everything;
    private static final Map<UUID, Known> BY_PLAYER = new HashMap<>();

    private ItemKnowing()
    {
    }

    /** Forgets what was worked out, which belongs to the world it was worked out in. */
    public static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            everything = null;
            BY_PLAYER.clear();
        });
    }

    /**
     * @return what tells whether what a player knows changed: it changes as they finish or lose a research
     */
    public static int revision(MinecraftServer server, UUID player)
    {
        return Knowledge.of(server, player).getCompleted().hashCode();
    }

    public static boolean knows(MinecraftServer server, UUID player, Item item)
    {
        if (!made(server, null).contains(item))
            return true;
        return made(server, player).contains(item);
    }

    /**
     * @return every kind a recipe makes that the player may use, every recipe when there is no player
     */
    private static Set<Item> made(MinecraftServer server, UUID player)
    {
        var now = server.overworld().getGameTime();
        var revision = player == null ? 0 : revision(server, player);
        var cached = player == null ? everything : BY_PLAYER.get(player);
        if (cached != null && cached.revision() == revision && now - cached.builtAt() >= 0 && now - cached.builtAt() < MAX_AGE)
            return cached.made();

        var forge = new HashSet<ShatterForgeRecipe>();
        for (var recipe : VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipes())
            if (player == null || Knowledge.canUse(server, player, recipe.getId()))
                forge.add(recipe);
        var catalogue = WorksCatalogue.of(server, player, EnumSet.allOf(StationKind.class), forge, Map.of());
        var known = new Known(Set.copyOf(catalogue.made()), now, revision);
        if (player == null)
            everything = known;
        else
            BY_PLAYER.put(player, known);
        return known.made();
    }
}
