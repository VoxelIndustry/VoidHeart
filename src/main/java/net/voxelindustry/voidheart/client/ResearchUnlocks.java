package net.voxelindustry.voidheart.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * What the client knows of the player's finished research, for recipe viewers to hide the recipes a research still locks, as the server refuses them.
 */
public final class ResearchUnlocks
{
    /** Until the server says otherwise every recipe a research names stays hidden. */
    private static boolean          gating    = true;
    private static Set<Identifier>  completed = Set.of();

    private static RegistryAccess          locksOf;
    private static Map<Identifier, Identifier> locks = Map.of();

    private ResearchUnlocks()
    {
    }

    public static void accept(KnowledgePayloads.Unlocked payload)
    {
        gating = payload.gating();
        completed = Set.copyOf(payload.completed());
    }

    public static void clear()
    {
        gating = true;
        completed = Set.of();
        locksOf = null;
        locks = Map.of();
    }

    /** Whether the player has finished a research, always true while research gating is off. */
    public static boolean knows(Identifier research)
    {
        return !gating || completed.contains(research);
    }

    /**
     * Whether a recipe waits on a research the player hasn't finished. Recipes no research names are never locked.
     */
    public static boolean isLocked(Identifier recipe)
    {
        if (!gating)
            return false;
        var lock = locks().get(recipe);
        return lock != null && !completed.contains(lock);
    }

    /** The research each recipe waits for, the first by id when several name it, as {@link Knowledge#lockOf} picks. */
    private static Map<Identifier, Identifier> locks()
    {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null)
            return Map.of();
        var registries = connection.registryAccess();
        if (registries != locksOf)
        {
            var byRecipe = new HashMap<Identifier, Identifier>();
            Knowledge.tree(registries).forEach((id, research) -> research.recipes().forEach(recipe ->
                    byRecipe.merge(recipe, id, (first, other) -> first.compareTo(other) <= 0 ? first : other)));
            locks = Map.copyOf(byRecipe);
            locksOf = registries;
        }
        return locks;
    }
}
