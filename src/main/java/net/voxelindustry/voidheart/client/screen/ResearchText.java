package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.research.Research;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Text of the repository that can name things: [[far_sight]] in a translation reads as a link to that research, and {{void_heart}} as a link to that item's page, as much as the player is allowed to know of them.
 * <<crystal_habits>> reads as a link to that guide page of the repository, one gathering what several researches teach.
 * ((column_radius)) reads as a number the server decides, which a plain translation could only state once and for all.
 * A hidden research is only placed in its constellation, an item it would unlock is only the constellation's sigil and the word Unknown, and a research still to be finished carries a lock beside its name.
 */
final class ResearchText
{
    /** The lock of the controls font, added to the game's default font by assets/minecraft/font/default.json. */
    private static final String LOCK = "";
    /** The first sigil of the same font, in the order of the sigils in the research atlas. */
    private static final int FIRST_SIGIL = 0xE104;
    private static final int SIGIL_PITCH = 10;
    /** The first six sigils sit in one font sheet, the rest from the seventh on in another, laid by {@code star_sigils.lua}. */
    private static final int SIGILS_IN_FIRST_SHEET = 6;
    private static final int FIRST_MORE_SIGIL = 0xE111;

    private static final String ITEM_PREFIX     = "item|";
    private static final String RESEARCH_PREFIX = "research|";
    private static final String GUIDE_PREFIX    = "guide|";

    private static final Pattern MENTION = Pattern.compile("\\[\\[([a-z0-9_]+)]]|\\{\\{([a-z0-9_]+)}}|\\(\\(([a-z0-9_]+)\\)\\)|<<([a-z0-9_]+)>>");

    /**
     * @param research the research named by this piece, null otherwise
     * @param item     the item named by this piece, null otherwise
     * @param value    the number named by this piece, null otherwise
     * @param guide    the guide page named by this piece, null otherwise
     */
    record Segment(String text, String research, String item, String value, String guide)
    {
        Segment(String text, String research, String item)
        {
            this(text, research, item, null, null);
        }

        Segment(String text, String research, String item, String value)
        {
            this(text, research, item, value, null);
        }

        static Segment plain(String text)
        {
            return new Segment(text, null, null);
        }
    }

    /**
     * A line as it was drawn, kept to find what is under the cursor.
     */
    record Placed(FormattedCharSequence line, int x, int y)
    {
    }

    enum LinkKind
    {
        RESEARCH(RESEARCH_PREFIX),
        ITEM(ITEM_PREFIX),
        GUIDE(GUIDE_PREFIX);

        private final String prefix;

        LinkKind(String prefix)
        {
            this.prefix = prefix;
        }
    }

    /**
     * Something a click on the text leads to: an item's page, a guide page, or a research on the map.
     */
    record Link(LinkKind kind, Identifier id)
    {
        Link(boolean item, Identifier id)
        {
            this(item ? LinkKind.ITEM : LinkKind.RESEARCH, id);
        }

        boolean item()
        {
            return kind == LinkKind.ITEM;
        }

        private String encoded()
        {
            return kind.prefix + id;
        }

        private static Link decoded(String insertion)
        {
            for (var kind : LinkKind.values())
            {
                if (insertion.startsWith(kind.prefix))
                    return new Link(kind, Identifier.parse(insertion.substring(kind.prefix.length())));
            }
            throw new IllegalArgumentException("Not a link: " + insertion);
        }

        Component tooltip()
        {
            return Component.translatable(kind == LinkKind.RESEARCH ? "voidheart.research.link.show" : "voidheart.page.read");
        }
    }

    /**
     * What a text needs to be told about the tree.
     *
     * @param ownerOf the research that unlocks an item
     * @param valueOf the number a text refers to by name
     */
    record Knowing(Map<Identifier, Research> tree, Function<Identifier, ResearchScreen.NodeState> stateOf, Function<Identifier, Optional<Identifier>> ownerOf, Function<String, String> valueOf)
    {
    }

    private ResearchText()
    {
    }

    static List<Segment> parse(String text)
    {
        var segments = new ArrayList<Segment>();
        var matcher = MENTION.matcher(text);
        int from = 0;
        while (matcher.find())
        {
            if (matcher.start() > from)
                segments.add(Segment.plain(text.substring(from, matcher.start())));
            segments.add(new Segment(null, matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4)));
            from = matcher.end();
        }
        if (from < text.length())
            segments.add(Segment.plain(text.substring(from)));
        return segments;
    }

    static Component of(String key, Knowing knowing)
    {
        MutableComponent built = Component.empty();
        for (var segment : parse(Language.getInstance().getOrDefault(key)))
        {
            if (segment.research() != null)
                built.append(mention(Identifier.fromNamespaceAndPath(MODID, segment.research()), knowing));
            else if (segment.item() != null)
                built.append(itemMention(Identifier.fromNamespaceAndPath(MODID, segment.item()), knowing));
            else if (segment.value() != null)
                built.append(Component.literal(knowing.valueOf().apply(segment.value())));
            else if (segment.guide() != null)
                built.append(guideMention(Identifier.fromNamespaceAndPath(MODID, segment.guide()), knowing));
            else
                built.append(Component.literal(segment.text()));
        }
        return built;
    }

    static Component mention(Identifier id, Knowing knowing)
    {
        var research = knowing.tree().get(id);
        if (research == null)
            return Component.translatable(Research.nameKey(id));

        int rgb = ConstellationLook.of(research.constellation()).rgb();
        var state = knowing.stateOf().apply(id);
        if (state == ResearchScreen.NodeState.HIDDEN)
            return Component.translatable("voidheart.research.link.hidden", Component.translatable(research.constellation().nameKey()).withColor(rgb));

        MutableComponent name = Component.translatable(Research.nameKey(id)).withStyle(style -> style.withColor(rgb).withUnderlined(true).withInsertion(new Link(false, id).encoded()));
        if (state != ResearchScreen.NodeState.DONE)
            name.append(Component.literal(" " + LOCK).withStyle(style -> style.withUnderlined(false)));
        return name;
    }

    private static Component itemMention(Identifier id, Knowing knowing)
    {
        var name = new ItemStack(BuiltInRegistries.ITEM.getValue(id)).getHoverName();
        var owner = knowing.ownerOf().apply(id);
        if (owner.isEmpty())
            return name;

        var research = knowing.tree().get(owner.get());
        int rgb = ConstellationLook.of(research.constellation()).rgb();
        if (knowing.stateOf().apply(owner.get()) == ResearchScreen.NodeState.HIDDEN)
            return unknown(research);

        return name.copy().withStyle(style -> style.withColor(rgb).withUnderlined(true).withInsertion(new Link(true, id).encoded()));
    }

    /**
     * A guide named by its title, in the colour of the research that opens it, or Unknown while that research is hidden.
     */
    private static Component guideMention(Identifier id, Knowing knowing)
    {
        var name = Component.translatable(ResearchGuides.titleKey(id));
        var owner = ResearchGuides.ownerOf(id).map(knowing.tree()::get);
        if (owner.isEmpty())
            return name;
        var research = owner.get();
        if (knowing.stateOf().apply(ResearchGuides.ownerOf(id).get()) == ResearchScreen.NodeState.HIDDEN)
            return unknown(research);
        int rgb = ConstellationLook.of(research.constellation()).rgb();
        return name.withStyle(style -> style.withColor(rgb).withUnderlined(true).withInsertion(new Link(LinkKind.GUIDE, id).encoded()));
    }

    static Component unknown(Research research)
    {
        var unknown = Component.translatable("voidheart.research.link.unknown");
        // What stands over the eye is in no constellation, so it has no sigil to show
        if (!research.constellation().isNamed())
            return unknown;
        var look = ConstellationLook.of(research.constellation());
        return Component.literal(Character.toString(sigilChar(look.sigilU())) + " ").withColor(look.rgb()).append(unknown);
    }

    /** The font glyph showing the sigil at this column of the research atlas. */
    static int sigilChar(int sigilU)
    {
        int index = sigilU / SIGIL_PITCH;
        return index < SIGILS_IN_FIRST_SHEET ? FIRST_SIGIL + index : FIRST_MORE_SIGIL + index - SIGILS_IN_FIRST_SHEET;
    }

    /** Where a link is drawn among these lines, for tests. */
    static Optional<int[]> positionOf(Font font, List<Placed> lines, Link link, int maxWidth)
    {
        for (var line : lines)
        {
            for (int x = 0; x < maxWidth; x++)
            {
                if (linkAt(font, List.of(line), line.x() + x, line.y() + 1).filter(link::equals).isPresent())
                    return Optional.of(new int[] { line.x() + x + 1, line.y() + 4 });
            }
        }
        return Optional.empty();
    }

    /**
     * What is named at this point of the drawn lines, if it can be followed.
     */
    static Optional<Link> linkAt(Font font, List<Placed> lines, double mouseX, double mouseY)
    {
        for (var placed : lines)
        {
            if (mouseY < placed.y() || mouseY >= placed.y() + font.lineHeight)
                continue;

            float target = (float) mouseX - placed.x();
            float[] at = { 0 };
            String[] found = { null };
            placed.line().accept((index, style, codepoint) ->
            {
                int width = font.width(Character.toString(codepoint));
                if (target >= at[0] && target < at[0] + width)
                {
                    found[0] = style.getInsertion();
                    return false;
                }
                at[0] += width;
                return true;
            });
            if (found[0] != null)
                return Optional.of(Link.decoded(found[0]));
        }
        return Optional.empty();
    }
}
