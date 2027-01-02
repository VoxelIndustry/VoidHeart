package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.rune.FoughtLitanies;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The designs a blessed contraption can teach. A blueprint is only an id: whatever research names it in its {@code blueprint} field stays out of sight
 * until it is learned, so the pool is whatever the research tree asks for, less the designs learned by studying something else.
 */
public final class Blueprints
{
    /** How many designs one contraption shows. */
    public static final int OFFERED = 3;

    /** Learned by studying a Kernacian Core, never from a contraption. */
    public static final Identifier VOID_ARMOR = Identifier.fromNamespaceAndPath(MODID, "void_armor");
    /** Learned on first holding a Kernacian Core, never from a contraption. */
    public static final Identifier UNDERWAY_KEY = Identifier.fromNamespaceAndPath(MODID, "underway_key");
    /** Learned on first setting foot in the Underway, never from a contraption. */
    public static final Identifier WIDE_COFFERS = Identifier.fromNamespaceAndPath(MODID, "broad_hoard");
    /** Found in the Underway, never from a contraption. */
    public static final Identifier LOYAL_TOOLS = Identifier.fromNamespaceAndPath(MODID, "loyal_tools");
    /** Learned on first standing in the Underway, never from a contraption. */
    public static final Identifier HOARD_BAG    = Identifier.fromNamespaceAndPath(MODID, "hoard_bag");
    /** Learned on first holding a Portolan, never from a contraption. */
    public static final Identifier WORLD_TRAWLER = Identifier.fromNamespaceAndPath(MODID, "world_trawler");
    /** Learned on first meeting the Armored Convoy, never from a contraption. */
    public static final Identifier CONTRAVOID_PYLON = Identifier.fromNamespaceAndPath(MODID, "contravoid_pylon");
    /** Learned on first standing near an opened breach, never from a contraption. */
    public static final Identifier CONTRAVOID_CANNON = Identifier.fromNamespaceAndPath(MODID, "contravoid_cannon");
    /** Learned on first setting foot in the Daedalus, never from a contraption. */
    public static final Identifier HUNGER_BENEATH = Identifier.fromNamespaceAndPath(MODID, "hunger_beneath");
    /** Learned on first setting foot in the Underway, never from a contraption. */
    public static final Identifier IMPURE_REINCARNATION = Identifier.fromNamespaceAndPath(MODID, "impure_reincarnation");
    /** Learned on first setting foot in the Underway, never from a contraption. */
    public static final Identifier REVERSE_FIELD_FOLD = Identifier.fromNamespaceAndPath(MODID, "reverse_field_fold");
    /** Learned on first holding a Strand of Creation, never from a contraption. */
    public static final Identifier SIC_MUNDUS = Identifier.fromNamespaceAndPath(MODID, "sic_mundus_creatus_est");
    /** Learned on first holding a Strand of Creation, never from a contraption. */
    public static final Identifier STASIS_FIELD = Identifier.fromNamespaceAndPath(MODID, "stasis_field");
    /** Learned on first setting foot in the Underway, never from a contraption. */
    public static final Identifier CHTHONIAN_ARMOR = Identifier.fromNamespaceAndPath(MODID, "chthonian_armor");
    /** Learned on first setting foot in the Underway, never from a contraption. */
    public static final Identifier EMERGENCY_BACK_PORTAL = Identifier.fromNamespaceAndPath(MODID, "emergency_back_portal");
    /** Learned on first setting foot on the Shores, never from a contraption. */
    public static final Identifier RUBICON = Identifier.fromNamespaceAndPath(MODID, "rubicon");
    /** Learned by seeing the last of the pilgrims fall, never from a contraption. */
    public static final Identifier ABYSS_WELL = Identifier.fromNamespaceAndPath(MODID, "abyss_well");
    /** Learned on first putting out one of the pylons in the palatine halls, never from a contraption. */
    public static final Identifier DISRUPTION_SPIKE = Identifier.fromNamespaceAndPath(MODID, "disruption_spike");
    /** Learned by whoever fought what grew at the Seat's foot, once it falls, never from a contraption. */
    public static final Identifier EMPTY_SEAT = Identifier.fromNamespaceAndPath(MODID, "empty_seat");
    /** Learned on first looking at a creature of the palatine halls, never from a contraption. */
    public static final Identifier WRAITH_FRAME = Identifier.fromNamespaceAndPath(MODID, "wraith_frame");
    /** Learned on first setting foot in the palatine halls, never from a contraption. */
    public static final Identifier KERNACIAN_SCORPION = Identifier.fromNamespaceAndPath(MODID, "kernacian_scorpion");
    /** Learned as a first world is hauled in, never from a contraption. */
    public static final Identifier SHADOW_FLESH = Identifier.fromNamespaceAndPath(MODID, "shadow_flesh");
    /** Learned by seeing the last of the pilgrims fall, never from a contraption. */
    public static final Identifier WORLDS_ADRIFT = Identifier.fromNamespaceAndPath(MODID, "worlds_adrift");
    /** What may be made of a body with Firstlight, learned as a first world is hauled in, never from a contraption. */
    public static final Identifier FIRSTLIGHT_FLESH = Identifier.fromNamespaceAndPath(MODID, "firstlight_flesh");
    /** Learned by seeing any of the pilgrims fall, never from a contraption. */
    public static final Identifier AD_ASTRA = Identifier.fromNamespaceAndPath(MODID, "ad_astra");
    /** Learned on first standing near an opened Monstrance, never from a contraption. */
    public static final Identifier FALLOW_GROUND = Identifier.fromNamespaceAndPath(MODID, "fallow_ground");
    /** Learned by hearing out the last scene of a conquest, never from a contraption. */
    public static final Identifier PANTHEON = Identifier.fromNamespaceAndPath(MODID, "pantheon");
    public static final Set<Identifier> STUDIED = Set.of(VOID_ARMOR, UNDERWAY_KEY, HOARD_BAG, LOYAL_TOOLS, WORLD_TRAWLER, WIDE_COFFERS, CONTRAVOID_PYLON, HUNGER_BENEATH,
            IMPURE_REINCARNATION, REVERSE_FIELD_FOLD, CONTRAVOID_CANNON, SIC_MUNDUS, STASIS_FIELD, CHTHONIAN_ARMOR, EMERGENCY_BACK_PORTAL, RUBICON, ABYSS_WELL, DISRUPTION_SPIKE, EMPTY_SEAT,
            WRAITH_FRAME, KERNACIAN_SCORPION, SHADOW_FLESH, WORLDS_ADRIFT, FIRSTLIGHT_FLESH, AD_ASTRA, FALLOW_GROUND, PANTHEON);

    /** The warp blights, taken from the palatine halls' reliquaries: no contraption offers them. */
    public static final Identifier WARP_BLIGHT_RAPIER = Identifier.fromNamespaceAndPath(MODID, "warp_blight_rapier");
    public static final Identifier WARP_BLIGHT_SCYTHE = Identifier.fromNamespaceAndPath(MODID, "warp_blight_scythe");
    public static final Identifier WARP_BLIGHT_SPEAR = Identifier.fromNamespaceAndPath(MODID, "warp_blight_spear");
    public static final Identifier WARP_BLIGHT_CROSSBOW = Identifier.fromNamespaceAndPath(MODID, "warp_blight_crossbow");
    public static final Set<Identifier> WARP_BLIGHTS = Set.of(WARP_BLIGHT_RAPIER, WARP_BLIGHT_SCYTHE, WARP_BLIGHT_SPEAR, WARP_BLIGHT_CROSSBOW);

    /** The litany a mausoleum's sarcophagus favours. */
    public static final Identifier FUNERARY_FLAME = Identifier.fromNamespaceAndPath(MODID, "funerary_flame");
    /** The litany a sanctum's cradle favours. */
    public static final Identifier BILE = Identifier.fromNamespaceAndPath(MODID, "bile");
    /** The litany an atelier's vault favours. */
    public static final Identifier DRAGOON_BEAM = Identifier.fromNamespaceAndPath(MODID, "dragoon_beam");

    private Blueprints()
    {
    }

    /** Every blueprint some research waits on, in a fixed order. */
    public static List<Identifier> all(Map<Identifier, Research> tree)
    {
        return tree.values().stream()
                .flatMap(research -> research.blueprint().stream())
                .distinct()
                .sorted()
                .toList();
    }

    /** The blueprints a contraption can teach: none learned by study, nor the litanies learned by fighting their creatures, nor the warp blights. */
    public static List<Identifier> pool(Map<Identifier, Research> tree)
    {
        return all(tree).stream()
                .filter(blueprint -> !STUDIED.contains(blueprint) && !FoughtLitanies.ALL.contains(blueprint) && !WARP_BLIGHTS.contains(blueprint))
                .toList();
    }

    public static List<Identifier> unknown(List<Identifier> pool, Collection<Identifier> known)
    {
        return pool.stream().filter(blueprint -> !known.contains(blueprint)).toList();
    }

    /** Up to {@link #OFFERED} designs the player does not know, at random. */
    public static List<Identifier> draw(List<Identifier> pool, Collection<Identifier> known, Random random)
    {
        return draw(pool, known, null, random);
    }

    /**
     * Up to {@link #OFFERED} designs the player does not know, at random. A favoured design, the litany of the boss whose hoard held the contraption, is always
     * among them while it is in the pool and still unknown, and comes first.
     */
    public static List<Identifier> draw(List<Identifier> pool, Collection<Identifier> known, @Nullable Identifier favoured, Random random)
    {
        var left = new ArrayList<>(unknown(pool, known));
        Collections.shuffle(left, random);
        if (favoured != null && left.remove(favoured))
            left.addFirst(favoured);
        return List.copyOf(left.subList(0, Math.min(OFFERED, left.size())));
    }

    /**
     * What a contraption shows now. The designs it already drew stay, so opening it again rerolls nothing, but those learned since or gone from the tree are
     * dropped. It draws afresh only once none of them is left. A favoured contraption makes one exception, see
     * {@link #offer(List, List, Collection, Identifier, Random)}.
     */
    public static List<Identifier> offer(List<Identifier> drawn, List<Identifier> pool, Collection<Identifier> known, Random random)
    {
        return offer(drawn, pool, known, null, random);
    }

    /**
     * As {@link #offer(List, List, Collection, Random)}, drawing afresh with the contraption's favoured design among the first. The one exception to drawn
     * designs staying: a draw that left out a favoured design this player can still learn, made by one who knew it before the contraption changed hands,
     * takes it first, and when that overfills the offer the last drawn design gives way, so the favoured contraption always offers its favourite.
     */
    public static List<Identifier> offer(List<Identifier> drawn, List<Identifier> pool, Collection<Identifier> known, @Nullable Identifier favoured,
                                         Random random)
    {
        var kept = new ArrayList<>(drawn.stream().filter(pool::contains).filter(blueprint -> !known.contains(blueprint)).toList());
        if (kept.isEmpty())
            return draw(pool, known, favoured, random);
        if (favoured != null && pool.contains(favoured) && !known.contains(favoured) && !kept.contains(favoured))
        {
            kept.addFirst(favoured);
            if (kept.size() > OFFERED)
                kept.removeLast();
        }
        return List.copyOf(kept);
    }

    /** The research a blueprint brings into sight. */
    public static Optional<Map.Entry<Identifier, Research>> researchOf(Identifier blueprint, Map<Identifier, Research> tree)
    {
        return tree.entrySet().stream()
                .filter(entry -> entry.getValue().blueprint().filter(blueprint::equals).isPresent())
                .min(Map.Entry.comparingByKey());
    }

    public static String nameKey(Identifier blueprint)
    {
        return "blueprint." + blueprint.getNamespace() + "." + blueprint.getPath();
    }

    public static String loreKey(Identifier blueprint)
    {
        return nameKey(blueprint) + ".lore";
    }
}
