package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneText;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A complex known to work, which the Graving Table lays whole on a blank Graven Tablet for the price of graving it by hand. Once laid it is a tablet like any
 * other, edited rune by rune. One of a single rune is laid on a blank slate as well.
 *
 * @param research what it takes to know it: the research that teaches it, then any other that one doesn't build on but its runes need
 */
public record ComplexPattern(Identifier id, List<Identifier> research, ComplexDesign design)
{
    private static final Identifier RUBBING = Identifier.fromNamespaceAndPath(MODID, "rubbing");

    /** What a rubbing of a complex that is no known pattern offers, for whoever can join runes at all. */
    static ComplexPattern rubbing(ComplexDesign design)
    {
        return new ComplexPattern(RUBBING, List.of(Identifier.fromNamespaceAndPath(MODID, "woven_runes")), design);
    }

    /** The research that teaches it, where players find it. */
    public Identifier teacher()
    {
        return research.getFirst();
    }

    /** The item it is laid on, to picture it. */
    public ItemStack icon()
    {
        return new ItemStack(single() ? RuneContent.slate(design.nodes().getFirst().slate()) : RuneContent.GRAVEN_TABLET);
    }

    public Component name()
    {
        return Component.translatable(key());
    }

    /** What it does, in a line. */
    public Component does()
    {
        return Component.translatable(key() + ".does");
    }

    /** Where one of its runes goes in the world, or for a rubbing, which can't tell, the glyphs of that rune. */
    public Component place(int node)
    {
        if (id.equals(RUBBING))
            return ComponentUtils.formatList(design.nodes().get(node).placements().stream().map(Rune.Placement::glyph).sorted().map(RuneText::name).toList(),
                    Component.literal(", "));
        return Component.translatable(key() + ".rune." + (node + 1));
    }

    /** Which runes to key and with what once it is laid in the world, for a pattern that needs it. */
    public Optional<Component> keying()
    {
        var keying = key() + ".keying";
        return Language.getInstance().has(keying) ? Optional.of(Component.translatable(keying)) : Optional.empty();
    }

    private String key()
    {
        return id.getNamespace() + ".pattern." + id.getPath();
    }

    public boolean single()
    {
        return design.size() == 1;
    }

    public Set<Glyph> glyphs()
    {
        return design.nodes().stream().flatMap(rune -> rune.placements().stream()).map(Rune.Placement::glyph).collect(Collectors.toSet());
    }

    /** Whether a tablet holds just this complex, whatever serials its slates were given and whichever glyph of a rune was set first. */
    public boolean matches(ComplexDesign other)
    {
        if (design.size() != other.size() || !new HashSet<>(design.edges()).equals(new HashSet<>(other.edges())))
            return false;
        for (int node = 0; node < design.size(); node++)
        {
            var own = design.nodes().get(node);
            var held = other.nodes().get(node);
            if (own.slate() != held.slate() || !sameGlyphs(own, held))
                return false;
        }
        return true;
    }

    /** Whether a slate of any size holds its one rune. */
    public boolean matches(Rune rune)
    {
        return single() && sameGlyphs(design.nodes().getFirst(), rune);
    }

    private static boolean sameGlyphs(Rune one, Rune other)
    {
        return new HashSet<>(one.placements()).equals(new HashSet<>(other.placements()));
    }
}
