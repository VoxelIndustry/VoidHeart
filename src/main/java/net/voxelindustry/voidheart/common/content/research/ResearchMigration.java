package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Research put in front of research that worlds already had. Whoever owns one of the research that now hangs from a newer one is granted the newer one
 * too, so what they built keeps working: the Armillary, Athanor and portal cores draw void energy, and the Beholder draws ley. Whoever had finished the
 * research a recipe was moved from is granted the one it moved to, once.
 */
public final class ResearchMigration
{
    public static final Identifier VOID_ENERGY = id("void_energy");
    public static final Identifier LEY_SENSE   = id("ley_sense");

    /** Each research added in front of others, with the research that came before it and now hang from it. */
    public static final Map<Identifier, List<Identifier>> ADDED_PARENTS = Map.of(
            VOID_ENERGY, List.of(id("armillary"), id("tria_prima"), id("portal_flexion")),
            LEY_SENSE, List.of(id("beholder")));

    /**
     * A recipe moved from one research to another, with what it was taught by before and what teaches it now.
     */
    public record Moved(Identifier from, Identifier to)
    {
    }

    /**
     * Recipes moved to another research, each by the name of its migration. Unlike a parent put in front, the move is granted only once, to those who
     * had finished the old research by then: finishing it later teaches nothing more.
     */
    public static final Map<Identifier, Moved> MOVED = Map.of(
            id("sin_cleansing_to_salt_rite"), new Moved(id("sin_infusion"), id("salt_rite")));

    private ResearchMigration()
    {
    }

    /**
     * @param tree what the research registry holds, since a data pack may have taken a parent out
     * @return what was granted, sorted
     */
    public static List<Identifier> grantAddedParents(PlayerKnowledge knowledge, Set<Identifier> tree)
    {
        return grantAddedParents(knowledge, ADDED_PARENTS, tree);
    }

    static List<Identifier> grantAddedParents(PlayerKnowledge knowledge, Map<Identifier, List<Identifier>> added, Set<Identifier> tree)
    {
        var granted = new ArrayList<Identifier>();
        added.forEach((parent, children) ->
        {
            if (tree.contains(parent) && !knowledge.getCompleted().contains(parent) && children.stream().anyMatch(knowledge.getCompleted()::contains))
            {
                knowledge.grant(parent);
                granted.add(parent);
            }
        });
        granted.sort(null);
        return granted;
    }

    /**
     * @param tree what the research registry holds, since a data pack may have taken a research out
     * @return what was granted, sorted
     */
    public static List<Identifier> grantMoved(PlayerKnowledge knowledge, Set<Identifier> tree)
    {
        return grantMoved(knowledge, MOVED, tree);
    }

    static List<Identifier> grantMoved(PlayerKnowledge knowledge, Map<Identifier, Moved> moved, Set<Identifier> tree)
    {
        var granted = new ArrayList<Identifier>();
        moved.forEach((migration, move) ->
        {
            if (knowledge.hasMigrated(migration))
                return;
            boolean owed = knowledge.getCompleted().contains(move.from()) && !knowledge.getCompleted().contains(move.to());
            // Owed while a data pack has taken the research out, the grant waits for it to come back
            if (owed && !tree.contains(move.to()))
                return;
            knowledge.migrate(migration);
            if (owed)
            {
                knowledge.grant(move.to());
                granted.add(move.to());
            }
        });
        granted.sort(null);
        return granted;
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
