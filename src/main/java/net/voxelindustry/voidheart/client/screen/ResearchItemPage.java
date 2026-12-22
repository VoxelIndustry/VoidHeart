package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litany;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.client.render.rune.SlateTextures;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * What the repository knows about one thing: what it is for, how it is made, and what it goes into. Whatever else has a page is one click away from here.
 * A litany has a page too, with a slate graved as it is laid out and the glyphs it asks, which touch which.
 */
final class ResearchItemPage
{
    private static final int HEADER      = 24;
    private static final int PAD         = 8;
    private static final int LINE        = 10;
    private static final int ICON        = 9;
    static final int ICON_V      = 141;
    private static final int CLOSE_U     = 50;
    static final int PIN_U       = 96;
    static final int SHARE_U     = 106;
    private static final int CLOSE_SIZE  = 16;
    private static final int SLOT        = 18;
    private static final int LABEL       = 12;
    private static final int SECTION_GAP = 7;
    private static final int COLUMN_GAP  = 10;
    private static final int MAX_WIDTH   = 440;
    private static final int BUTTON_H    = 18;
    private static final int BUTTON_W    = 120;
    private static final int MARGIN      = 6;
    private static final int LINK_TINT   = 0x90;
    private static final int GRID        = 3;
    private static final int LITANY_SIDE = 112;
    private static final int BARE_CELL   = 0xFF241E2C;
    static final int NOT_FOUND_SHADE = 0xC8050308;
    private static final long ALTAR_TURN     = 1000;

    // The card a pinned page leaves on the screen: wide enough for an altar rite with four pillars a row
    static final int         CARD_WIDTH       = 134;
    private static final int CARD_PAD         = 5;
    private static final int CARD_HEADER      = 20;
    private static final int CARD_TEXT_LINES  = 8;
    private static final int CARD_INNER       = CARD_WIDTH - CARD_PAD * 2;
    private static final int CARD_COLOR       = 0xE00B0810;

    private static final int ALTAR_U       = 70;
    private static final int ALTAR_WIDTH   = 13;
    private static final int PILLAR_U      = 84;
    private static final int PILLAR_WIDTH  = 9;
    private static final int RITE_ICON_V   = 141;
    private static final int RITE_ICON_H   = 13;
    private static final int RITE_ICON_GAP = 2;
    private static final int RITE_RULE_GAP = 4;
    private static final int CATALYST_X    = ALTAR_WIDTH + RITE_ICON_GAP;
    /** Where each crucible's reagent sits from the base, in cells, in the order the recipe names them, as the athanor's REI view lays them. */
    private static final int[][] ATHANOR_REAGENTS = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
    private static final int     ATHANOR_NOTES_X  = GRID * SLOT + 4;
    private static final int RITE_RULE_X   = CATALYST_X + SLOT - 1 + RITE_RULE_GAP;
    private static final int PILLAR_ICON_X = RITE_RULE_X + 1 + RITE_RULE_GAP;
    private static final int PILLARS_X     = PILLAR_ICON_X + PILLAR_WIDTH + RITE_ICON_GAP;

    private static final int  TABLET_COLOR = 0xFF0B0810;
    private static final int  RULE_COLOR   = 0xFF4A3860;
    private static final int  TEXT_COLOR   = 0xFFEDE6FF;
    private static final int  MUTED_COLOR  = 0xFFA899BC;
    private static final int  ICON_COLOR   = 0xFFA899BC;
    private static final int  ICON_HOVER   = 0xFFEDE6FF;
    /** A pinned card's mark under what the player carries enough of, and under what the container they opened makes up. */
    private static final int  CARRIED_COLOR   = ResearchScreen.FRONTIER_COLOR;
    private static final int  REACHABLE_COLOR = 0xFF6AA6FF;
    // Behind every icon, so that the darkest items in the mod keep an outline against the tablet
    static final int          SLOT_PLATE   = 0xFF6A6178;

    record Rect(int x, int y, int width, int height)
    {
        boolean contains(double px, double py)
        {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    private record Slot(RecipeSheet.Part part, Rect bounds)
    {
        Identifier item()
        {
            return part.item();
        }
    }

    /** What the player has of each item for a pinned card: on them, and on them together with the container they opened. */
    interface Stock
    {
        int carried(Identifier item);

        /** What the player carries and the open container holds, the same as carried with no container open. */
        int reachable(Identifier item);
    }

    /**
     * One way the item is made, as a pinned card can act on it: how many of each part it takes, and whether a crafting table lays it out.
     */
    record Need(Map<Identifier, Integer> wanted, boolean crafting)
    {
        boolean carried(Stock stock)
        {
            return wanted.entrySet().stream().allMatch(entry -> stock.carried(entry.getKey()) >= entry.getValue());
        }

        boolean reachable(Stock stock)
        {
            return wanted.entrySet().stream().allMatch(entry -> stock.reachable(entry.getKey()) >= entry.getValue());
        }

        /** Whether the open container holds any of what the player carries too little of, though perhaps not all of it. */
        boolean helped(Stock stock)
        {
            return wanted.entrySet().stream().anyMatch(entry -> stock.carried(entry.getKey()) < entry.getValue() && stock.reachable(entry.getKey()) > stock.carried(entry.getKey()));
        }
    }

    private record RiteIcon(Component tooltip, Rect bounds)
    {
    }

    private enum Shape
    {
        FLOW,
        RITE,
        /** The base in the middle and the reagents around it, as the crucibles stand around the core: above, right, below, left. */
        ATHANOR
    }

    /**
     * One titled group of things, with lines beneath it when there is more to say.
     *
     * @param cells   an empty one is a place left bare, as in a crafting pattern
     * @param columns how many cells make a row, 0 to fill the column's width
     * @param altarTakes for a rite taking any of several items on the altar, each of them in turn in the altar's cell
     */
    private record Section(Component label, List<Optional<RecipeSheet.Part>> cells, List<Component> notes, int columns, Shape shape, boolean crafting,
                           boolean choice, List<Identifier> altarTakes)
    {
        Section(Component label, List<Optional<RecipeSheet.Part>> cells, List<Component> notes, int columns, Shape shape)
        {
            this(label, cells, notes, columns, shape, false, false, List.of());
        }

        Section(Component label, List<Optional<RecipeSheet.Part>> cells, List<Component> notes, int columns, Shape shape, boolean crafting)
        {
            this(label, cells, notes, columns, shape, crafting, false, List.of());
        }

        static Section flow(Component label, List<RecipeSheet.Part> parts, Optional<Component> note)
        {
            return new Section(label, parts.stream().map(Optional::of).toList(), note.stream().toList(), 0, Shape.FLOW);
        }

        /** The forge's alternatives: each part is a way of its own, never all of them together. */
        static Section choice(Component label, List<RecipeSheet.Part> parts, Optional<Component> note)
        {
            return new Section(label, parts.stream().map(Optional::of).toList(), note.stream().toList(), 0, Shape.FLOW, false, true, List.of());
        }

        /** A recipe of the crafting table with no shape, which the table can lay out from the inventory. */
        static Section crafting(Component label, List<RecipeSheet.Part> parts, Optional<Component> note)
        {
            // One cell per item, since each takes a slot of its own, and a stacked count reads as a single slot holding several
            var slots = parts.stream()
                    .flatMap(part -> IntStream.range(0, part.count()).mapToObj(slot -> Optional.of(new RecipeSheet.Part(part.item(), 1))))
                    .toList();
            return new Section(label, slots, note.stream().toList(), 0, Shape.FLOW, true);
        }

        static Section grid(Component label, List<Optional<Identifier>> cells)
        {
            return new Section(label, cells.stream().map(cell -> cell.map(item -> new RecipeSheet.Part(item, 1))).toList(), List.of(), GRID, Shape.FLOW, true);
        }

        /**
         * @param parts what goes on the altar first, then what goes on the pillars
         */
        static Section rite(Component label, List<RecipeSheet.Part> parts, Optional<Component> note)
        {
            return new Section(label, parts.stream().map(Optional::of).toList(), note.stream().toList(), 0, Shape.RITE);
        }

        /** A rite that changes what is laid on the altar, which takes any of these items there. */
        static Section rite(Component label, List<RecipeSheet.Part> parts, List<Component> notes, List<Identifier> altarTakes)
        {
            return new Section(label, parts.stream().map(Optional::of).toList(), notes, 0, Shape.RITE, false, false, altarTakes);
        }

        /** The cell's part as shown now: a rite's altar cell turns through everything it takes, a second each. */
        Optional<RecipeSheet.Part> shown(int index)
        {
            if (index > 0 || altarTakes.isEmpty())
                return cells.get(index);
            return Optional.of(new RecipeSheet.Part(altarTakes.get((int) (Util.getMillis() / ALTAR_TURN % altarTakes.size())), 1));
        }

        /**
         * @param parts the base first, then a reagent for each crucible, no more than four
         * @param notes the aspects the intake gathers, a line each, drawn beside the crucibles
         */
        static Section athanor(Component label, List<RecipeSheet.Part> parts, List<Component> notes)
        {
            return new Section(label, parts.stream().limit(1 + ATHANOR_REAGENTS.length).map(Optional::of).toList(), notes, 0, Shape.ATHANOR);
        }

        boolean rite()
        {
            return shape == Shape.RITE;
        }

        /** How much the lines beneath add: the athanor's stand beside its crucibles instead, and only add what runs past them, so a pinned card keeps room for them. */
        int notesHeight()
        {
            if (shape == Shape.ATHANOR)
                return Math.max(0, notes.size() * LINE - athanorRows() * SLOT);
            return notes.size() * LINE;
        }

        int rows(int width)
        {
            if (shape == Shape.ATHANOR)
                return athanorRows();
            int perRow = columnsIn(width);
            int flowing = rite() ? cells.size() - 1 : cells.size();
            return Math.max(rite() ? 1 : 0, (flowing + perRow - 1) / perRow);
        }

        int columnsIn(int width)
        {
            if (rite())
                return Math.max(1, (width - PILLARS_X) / SLOT);
            return columns > 0 ? columns : Math.max(1, width / SLOT);
        }

        /** The row below the core is only needed for a third reagent, and the core's row is the first when it has none. */
        private int athanorRows()
        {
            int reagents = cells.size() - 1;
            return reagents >= 3 ? 3 : reagents >= 1 ? 2 : 1;
        }

        Rect cellBounds(int index, int x, int y, int width)
        {
            if (shape == Shape.ATHANOR)
            {
                int coreRow = athanorRows() > 1 ? 1 : 0;
                int[] offset = index == 0 ? new int[] { 0, 0 } : ATHANOR_REAGENTS[index - 1];
                return new Rect(x + (1 + offset[0]) * SLOT, y + (coreRow + offset[1]) * SLOT, SLOT - 1, SLOT - 1);
            }
            if (rite() && index == 0)
                return new Rect(x + CATALYST_X, y, SLOT - 1, SLOT - 1);

            int perRow = columnsIn(width);
            int flowing = rite() ? index - 1 : index;
            return new Rect(x + (rite() ? PILLARS_X : 0) + flowing % perRow * SLOT, y + flowing / perRow * SLOT, SLOT - 1, SLOT - 1);
        }
    }

    private final Font              font;
    private final Identifier        item;
    private final ItemStack         stack;
    private final Constellation     constellation;
    private final Predicate<Identifier> hasPage;
    /** Ingredients found only below that the player has never held, drawn dark. */
    private Predicate<Identifier>       notYetFound = item -> false;
    private final Supplier<Component> description;
    private final Function<Identifier, Optional<Constellation>> concealedIn;
    private final Predicate<Constellation> constellationShown;
    private final List<ResearchText.Placed> placed = new ArrayList<>();
    private final List<Section>     sections = new ArrayList<>();
    /** The first section the side column shows, scrolled on from the top on a window too short for all of them. */
    private int                     firstSection;
    /** Whether the side column left sections off its foot when last drawn. */
    private boolean                 sideCut;
    /** Where the side column was last drawn, or null with none. */
    private @Nullable Rect          side;
    private final List<Slot>        slots    = new ArrayList<>();
    private final List<RiteIcon>    riteIcons = new ArrayList<>();
    private final Component         lockedNote;
    private final Component         title;
    private final boolean           litany;
    private final boolean           rites;
    private final @Nullable Rune    example;
    private final List<Component>   shapeNotes;
    /** A litany's temper shards, a slot each under its touches. */
    private final List<LitanyCard.Crystal> crystals;
    private final List<CrystalSlot>        crystalSlots = new ArrayList<>();

    private record CrystalSlot(LitanyCard.Crystal crystal, Rect bounds)
    {
    }

    private Rect tablet = new Rect(0, 0, 0, 0);
    private Rect close  = new Rect(0, 0, 0, 0);
    private Rect button = new Rect(0, 0, 0, 0);
    private Rect pin    = new Rect(0, 0, 0, 0);
    private Rect share  = new Rect(0, 0, 0, 0);
    /** The pin's mark on the card as last drawn, which unpins it beside a screen. */
    private Rect cardPin = new Rect(0, 0, 0, 0);
    private boolean pinnable;
    /** How many of the sections tell how the item is made, ahead of what it goes into. */
    private int making;

    /**
     * @param owner   the research this page belongs to
     * @param hasPage     whether another item can be opened from here
     * @param concealedIn the constellation hiding an item the player is not to see yet
     */
    ResearchItemPage(Font font, Identifier item, Identifier owner, Constellation constellation, List<RecipeSheet> sheets, List<Identifier> completed, Predicate<Identifier> hasPage, Supplier<Component> description,
                     Function<Identifier, Optional<Constellation>> concealedIn, Predicate<Constellation> constellationShown, Predicate<Identifier> notYetFound)
    {
        this.notYetFound = notYetFound;
        this.description = description;
        this.concealedIn = concealedIn;
        this.constellationShown = constellationShown;
        this.font = font;
        this.item = item;
        this.constellation = constellation;
        this.hasPage = hasPage;
        stack = new ItemStack(BuiltInRegistries.ITEM.getValue(item));
        title = stack.getHoverName();
        litany = false;
        rites = false;
        example = null;
        shapeNotes = List.of();
        crystals = List.of();

        addMaking(RecipeSheet.making(sheets, item, completed));
        making = sections.size();

        var used = RecipeSheet.usedFor(sheets, item, completed);
        if (!used.isEmpty())
            sections.add(Section.flow(Component.translatable("voidheart.page.used"), used.stream().map(output -> new RecipeSheet.Part(output, 1)).toList(), Optional.empty()));

        lockedNote = RecipeSheet.hasLockedMaking(sheets, item, completed)
                ? Component.translatable("voidheart.page.locked", Component.translatable(Research.nameKey(owner)))
                : null;
    }

    private ResearchItemPage(Font font, Identifier litanyId, Component title, Constellation constellation, Litany shape, @Nullable Rune example, Supplier<Component> description)
    {
        this.font = font;
        this.item = litanyId;
        this.title = title;
        this.constellation = constellation;
        this.description = description;
        this.example = example;
        hasPage = id -> false;
        concealedIn = id -> Optional.empty();
        constellationShown = shown -> true;
        stack = new ItemStack(RuneContent.RUNE_STAFF);
        litany = true;
        rites = false;
        lockedNote = null;
        shapeNotes = shapeNotes(shape);
        crystals = LitanyCard.crystalsOf(shape);
    }

    private ResearchItemPage(Font font, Identifier research, Component title, ItemStack icon, Constellation constellation, List<RecipeSheet> rites, boolean known,
                             Supplier<Component> description, Predicate<Identifier> hasPage, Function<Identifier, Optional<Constellation>> concealedIn,
                             Predicate<Constellation> constellationShown, Predicate<Identifier> notYetFound)
    {
        this.font = font;
        this.item = research;
        this.title = title;
        this.constellation = constellation;
        this.description = description;
        this.hasPage = hasPage;
        this.concealedIn = concealedIn;
        this.constellationShown = constellationShown;
        this.notYetFound = notYetFound;
        stack = icon;
        litany = false;
        this.rites = true;
        example = null;
        shapeNotes = List.of();
        crystals = List.of();
        if (known)
        {
            // Rites that all drink the same say so once, under the last, so a page of several still fits a small window
            boolean sameDrink = rites.stream().map(RecipeSheet::aspects).distinct().count() == 1;
            for (int index = 0; index < rites.size(); index++)
            {
                var sheet = rites.get(index);
                var rite = sheet.rite().orElseThrow();
                var path = rite.recipe().getPath();
                var label = rites.size() > 1 ? Component.translatable("voidheart.altar.rite." + path.substring(path.lastIndexOf('/') + 1)) : Component.translatable("voidheart.page.made.altar");
                var notes = sameDrink && index < rites.size() - 1 ? List.<Component>of() : drinkLines(sheet);
                sections.add(Section.rite(label, sheet.inputs(), notes, rite.catalysts()));
            }
        }
        making = sections.size();
        lockedNote = known ? null : Component.translatable("voidheart.page.locked_rite", title);
    }

    /**
     * The page of the rites a research teaches that change what is laid on the altar, which no item's page shows, opened from that research.
     *
     * @param known whether the research is done, which shows the rites
     */
    static ResearchItemPage rites(Font font, Identifier research, Component title, ItemStack icon, Constellation constellation, List<RecipeSheet> rites, boolean known,
                                  Supplier<Component> description, Predicate<Identifier> hasPage, Function<Identifier, Optional<Constellation>> concealedIn,
                                  Predicate<Constellation> constellationShown, Predicate<Identifier> notYetFound)
    {
        return new ResearchItemPage(font, research, title, icon, constellation, rites, known, description, hasPage, concealedIn, constellationShown, notYetFound);
    }

    /**
     * The page of a litany a research teaches, opened from that research.
     *
     * @param example a slate graved with it, to show one way it is laid out
     */
    static ResearchItemPage litany(Font font, Identifier litany, Component title, Constellation constellation, Litany shape, @Nullable Rune example, Supplier<Component> description)
    {
        return new ResearchItemPage(font, litany, title, constellation, shape, example, description);
    }

    private static List<Component> shapeNotes(Litany shape)
    {
        var glyphs = shape.glyphs().stream().sorted().map(ResearchItemPage::glyphName).toList();
        var touches = shape.touches().stream()
                .sorted(Comparator.comparing(Litany.Touch::first).thenComparing(Litany.Touch::second))
                .map(touch -> (Component) Component.translatable("voidheart.page.litany.touch", glyphName(touch.first()), glyphName(touch.second())))
                .toList();
        // Every glyph of a litany touches another, so naming the touches names them all
        return List.of(touches.isEmpty()
                ? Component.translatable("voidheart.page.litany.glyphs", joined(glyphs))
                : Component.translatable("voidheart.page.litany.touches", joined(touches)));
    }

    private static Component glyphName(Glyph glyph)
    {
        return Component.translatable(glyph.translationKey());
    }

    private static Component joined(List<Component> parts)
    {
        var joined = Component.empty();
        for (int index = 0; index < parts.size(); index++)
        {
            if (index > 0)
                joined.append(", ");
            joined.append(parts.get(index));
        }
        return joined;
    }

    boolean isLitany()
    {
        return litany;
    }

    boolean isRites()
    {
        return rites;
    }

    /** Whether the page is about an item, rather than a litany or a research's rites. */
    boolean isItem()
    {
        return !litany && !rites;
    }

    /**
     * A forge recipe of one item reads with the others of its size as one choice rather than several recipes; one of several items, each on a pillar of
     * its own, stands alone.
     */
    private void addMaking(List<RecipeSheet> making)
    {
        var alternatives = new LinkedHashMap<Integer, List<RecipeSheet>>();
        for (var sheet : making)
        {
            if (sheet.kind() == RecipeSheet.Kind.FORGE && sheet.inputs().size() > 1)
                sections.add(Section.flow(Component.translatable("voidheart.page.made.forge_all"), sheet.inputs(), noteOf(sheet)));
            else if (sheet.kind() == RecipeSheet.Kind.FORGE)
                alternatives.computeIfAbsent(sheet.monoliths(), monoliths -> new ArrayList<>()).add(sheet);
            else if (!sheet.gridCells().isEmpty())
                sections.add(Section.grid(Component.translatable("voidheart.page.made.crafting"), sheet.gridCells()));
            else if (sheet.kind() == RecipeSheet.Kind.ATHANOR)
                sections.add(Section.athanor(Component.translatable("voidheart.page.made.athanor"), sheet.inputs(), aspectNotes(sheet)));
            else if (sheet.kind() == RecipeSheet.Kind.SMITHING)
                sections.add(Section.flow(Component.translatable("voidheart.page.made.smithing"), sheet.inputs(), Optional.empty()));
            else if (sheet.kind() == RecipeSheet.Kind.CRAFTING)
                sections.add(Section.crafting(Component.translatable("voidheart.page.made.crafting_any"), sheet.inputs(), noteOf(sheet)));
            else
                sections.add(Section.rite(Component.translatable("voidheart.page.made.altar"), sheet.inputs(), noteOf(sheet)));
        }

        alternatives.values().forEach(group -> sections.add(Section.choice(
                Component.translatable(group.size() > 1 ? "voidheart.page.made.forge_any" : "voidheart.page.made.forge"),
                group.stream().flatMap(sheet -> sheet.inputs().stream()).toList(),
                noteOf(group.getFirst()))));
    }

    /**
     * A line for each aspect the brew gathers, in that aspect's colour.
     */
    private static List<Component> aspectNotes(RecipeSheet sheet)
    {
        var notes = new ArrayList<Component>();
        sheet.aspects().forEach((id, amount) ->
        {
            if (!EssenceRegistry.ESSENCE_REGISTRY.containsKey(id))
                return;
            var aspect = EssenceRegistry.ESSENCE_REGISTRY.getValue(id);
            notes.add(Component.translatable("voidheart.page.athanor.aspect", amount, aspect.named())
                    .withColor(VoidBeamRender.aspectColor(aspect)));
        });
        return notes;
    }

    /** What an altar rite drinks, a line for each aspect, so none is cut short beside the pillars. */
    private static List<Component> drinkLines(RecipeSheet sheet)
    {
        return aspectNotes(sheet).stream().map(aspect -> (Component) Component.translatable("voidheart.page.drinks", aspect)).toList();
    }

    private static Optional<Component> noteOf(RecipeSheet sheet)
    {
        if (sheet.monoliths() > 0)
            return Optional.of(Component.translatable("voidheart.page.monoliths", sheet.monoliths()));
        // What an altar rite drinks through its relays, each aspect in its colour
        var drunk = aspectNotes(sheet);
        if (sheet.kind() == RecipeSheet.Kind.ALTAR && !drunk.isEmpty())
        {
            var line = Component.empty();
            for (int index = 0; index < drunk.size(); index++)
                line.append(index == 0 ? Component.empty() : Component.literal(", ")).append(drunk.get(index));
            return Optional.of(Component.translatable("voidheart.page.drinks", line));
        }
        return Optional.empty();
    }

    Identifier item()
    {
        return item;
    }

    private int sectionsHeight(int width)
    {
        int total = lockedNote == null ? 0 : font.split(lockedNote, width).size() * LINE + SECTION_GAP;
        if (example != null)
            total += LABEL + Math.min(SlateImage.size(example), width) + SECTION_GAP;
        for (var note : shapeNotes)
            total += font.split(note, width).size() * LINE;
        if (!shapeNotes.isEmpty())
            total += SECTION_GAP;
        if (!crystals.isEmpty())
        {
            int perRow = Math.max(1, width / SLOT);
            total += LABEL + (crystals.size() + perRow - 1) / perRow * SLOT + SECTION_GAP;
        }
        for (var section : sections)
        {
            total += LABEL + section.rows(width) * SLOT + SECTION_GAP;
            total += section.notesHeight();
        }
        return total;
    }

    /**
     * Sized to what it has to say, between the top of the screen and the bottom of the map.
     */
    private void layout(int left, int right, int windowBottom, boolean hasButton, int textHeight, int sideHeight)
    {
        int width = tablet.width();
        int body = Math.max(textHeight + (hasButton ? BUTTON_H + SECTION_GAP : 0), sideHeight);
        int height = Math.min(HEADER + body + PAD * 2, windowBottom - MARGIN);
        tablet = new Rect((left + right - width) / 2, MARGIN + (windowBottom - MARGIN - height) / 2, width, height);
        close = new Rect(tablet.x() + width - CLOSE_SIZE - 2, tablet.y() + 2, CLOSE_SIZE, CLOSE_SIZE);
    }

    /**
     * @return where the button to the scene should go, when there is one
     */
    Rect extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int screenWidth, int left, int right, int windowBottom, boolean hasButton)
    {
        int width = Math.min(Math.min((int) (screenWidth * 0.86F), right - left), MAX_WIDTH);
        boolean twoColumns = !sections.isEmpty() || lockedNote != null || !shapeNotes.isEmpty() || !crystals.isEmpty();
        int sideWidth = twoColumns ? (width - PAD * 2 - COLUMN_GAP) * 9 / 20 : 0;
        // A litany's side holds only its slate and touches, so its text takes the rest
        if (litany)
            sideWidth = Math.min(sideWidth, LITANY_SIDE);
        int textWidth = width - PAD * 2 - (twoColumns ? sideWidth + COLUMN_GAP : 0);

        var text = font.split(description.get(), textWidth);
        int textHeight = LINE + 4 + text.size() * LINE;

        tablet = new Rect(0, 0, width, 0);
        layout(left, right, windowBottom, hasButton, textHeight, sectionsHeight(sideWidth));

        graphics.fill(tablet.x(), tablet.y(), tablet.x() + tablet.width(), tablet.y() + tablet.height(), TABLET_COLOR);
        graphics.outline(tablet.x(), tablet.y(), tablet.width(), tablet.height(), RULE_COLOR);

        graphics.fill(tablet.x() + PAD - 3, tablet.y() + 3, tablet.x() + PAD + 15, tablet.y() + 21, SLOT_PLATE);
        graphics.item(stack, tablet.x() + PAD - 2, tablet.y() + 4);
        graphics.text(font, title, tablet.x() + PAD + 18, tablet.y() + 8, TEXT_COLOR);
        int tint = close.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, close.x() + (CLOSE_SIZE - ICON) / 2, close.y() + (CLOSE_SIZE - ICON) / 2, CLOSE_U, ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, tint);
        pin = pinnable ? new Rect(close.x() - CLOSE_SIZE, close.y(), CLOSE_SIZE, CLOSE_SIZE) : new Rect(0, 0, 0, 0);
        if (pinnable)
        {
            int pinTint = pinnedNow() ? ResearchScreen.FRONTIER_COLOR : pin.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, pin.x() + (CLOSE_SIZE - ICON) / 2, pin.y() + (CLOSE_SIZE - ICON) / 2, PIN_U, ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, pinTint);
        }
        // A page that pins may be sent to chat too, for what pins is what the reader may hold up to others
        share = pinnable ? new Rect(pin.x() - CLOSE_SIZE, close.y(), CLOSE_SIZE, CLOSE_SIZE) : new Rect(0, 0, 0, 0);
        if (pinnable)
        {
            int shareTint = share.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, share.x() + (CLOSE_SIZE - ICON) / 2, share.y() + (CLOSE_SIZE - ICON) / 2, SHARE_U, ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, shareTint);
        }
        graphics.fill(tablet.x() + 1, tablet.y() + HEADER - 1, tablet.x() + tablet.width() - 1, tablet.y() + HEADER, RULE_COLOR);

        int x = tablet.x() + PAD;
        int y = tablet.y() + HEADER + PAD;
        int look = 0xFF000000 | ConstellationLook.of(constellation).rgb();
        ResearchMapView.sigil(graphics, constellation, x, y - 1, 255);
        graphics.text(font, Component.translatable(constellation.nameKey()), x + ResearchMapView.SIGIL_SIZE + ResearchMapView.SIGIL_GAP, y, look);
        y += LINE + 4;
        placed.clear();
        int textBottom = tablet.y() + tablet.height() - PAD - (hasButton ? BUTTON_H + SECTION_GAP : 0);
        for (var line : text)
        {
            // On a window too short for all of it, the rest stays off rather than spilling past the tablet
            if (y + LINE > textBottom)
                break;
            graphics.text(font, line, x, y, TEXT_COLOR, false);
            placed.add(new ResearchText.Placed(line, x, y));
            y += LINE;
        }

        slots.clear();
        riteIcons.clear();
        crystalSlots.clear();
        side = null;
        sideCut = false;
        if (twoColumns)
            extractSide(graphics, mouseX, mouseY, tablet.x() + width - PAD - sideWidth, tablet.y() + HEADER + PAD, sideWidth, look);

        button = new Rect(x, tablet.y() + tablet.height() - PAD - BUTTON_H, Math.min(BUTTON_W, textWidth), BUTTON_H);
        return button;
    }

    private void extractSide(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x, int top, int width, int look)
    {
        int bottom = tablet.y() + tablet.height() - PAD;
        int y = top;
        side = new Rect(x, top, width, bottom - top);

        if (lockedNote != null)
        {
            for (var line : font.split(lockedNote, width))
            {
                graphics.text(font, line, x, y, MUTED_COLOR, false);
                y += LINE;
            }
            y += SECTION_GAP;
        }

        if (example != null)
        {
            graphics.text(font, Component.translatable("voidheart.page.litany.graven"), x, y, MUTED_COLOR);
            y += LABEL;
            int size = SlateImage.size(example);
            int shown = Math.min(size, width);
            var slate = SlateTextures.of(example);
            graphics.blit(RenderPipelines.GUI_TEXTURED, slate.stone(), x, y, 0, 0, shown, shown, size, size, size, size);
            graphics.blit(RenderPipelines.GUI_TEXTURED, slate.glow(), x, y, 0, 0, shown, shown, size, size, size, size);
            y += shown + SECTION_GAP;
        }
        for (var note : shapeNotes)
        {
            for (var line : font.split(note, width))
            {
                graphics.text(font, line, x, y, MUTED_COLOR, false);
                y += LINE;
            }
        }
        if (!shapeNotes.isEmpty())
            y += SECTION_GAP;
        if (!crystals.isEmpty())
        {
            graphics.text(font, fitted(Component.translatable("voidheart.page.litany.crystals"), width), x, y, MUTED_COLOR, true);
            y += LABEL;
            int perRow = Math.max(1, width / SLOT);
            for (int index = 0; index < crystals.size(); index++)
            {
                var bounds = new Rect(x + index % perRow * SLOT, y + index / perRow * SLOT, SLOT - 1, SLOT - 1);
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), SLOT_PLATE);
                graphics.item(crystals.get(index).icon(), bounds.x(), bounds.y());
                crystalSlots.add(new CrystalSlot(crystals.get(index), bounds));
            }
            y += (crystals.size() + perRow - 1) / perRow * SLOT + SECTION_GAP;
        }

        firstSection = Math.min(firstSection, Math.max(0, sections.size() - 1));
        if (firstSection > 0)
        {
            graphics.text(font, Component.translatable("voidheart.page.scroll"), x, y, MUTED_COLOR, false);
            y += LINE + SECTION_GAP;
        }
        for (int index = firstSection; index < sections.size(); index++)
        {
            var section = sections.get(index);
            int rows = section.rows(width);
            int needed = LABEL + rows * SLOT + section.notesHeight();
            if (y + needed > bottom)
            {
                sideCut = true;
                graphics.text(font, Component.translatable("voidheart.page.scroll"), x, Math.min(y, bottom - LINE), MUTED_COLOR, false);
                return;
            }
            y = extractSection(graphics, section, x, y, width, mouseX, mouseY, look, null) + SECTION_GAP;
        }
    }

    /**
     * Scrolls the side column a section at a time, on a window too short for all of them.
     *
     * @return whether the scroll was over the column and moved it
     */
    boolean scrollSide(double mouseX, double mouseY, double scrollY)
    {
        if (side == null || !side.contains(mouseX, mouseY))
            return false;
        if (scrollY < 0 && sideCut)
            firstSection++;
        else if (scrollY > 0 && firstSection > 0)
            firstSection--;
        else
            return false;
        return true;
    }

    /**
     * @param held what the player has of each item, to mark what they carry, what the open container makes up and what is short, or null on the page itself
     * @return the height just below the section
     */
    private int extractSection(GuiGraphicsExtractor graphics, Section section, int x, int y, int width, int mouseX, int mouseY, int look, @Nullable Stock held)
    {
        int rows = section.rows(width);
        var wanted = new LinkedHashMap<Identifier, Integer>();
        if (held != null)
            section.cells().forEach(cell -> cell.ifPresent(part -> wanted.merge(part.item(), part.count(), Integer::sum)));

        graphics.text(font, fitted(section.label(), width), x, y, MUTED_COLOR, true);
        y += LABEL;
        if (section.rite())
            extractRiteFrame(graphics, x, y, rows, section.cells().size() > 1, mouseX, mouseY);
        for (int index = 0; index < section.cells().size(); index++)
        {
            var bounds = section.cellBounds(index, x, y, width);
            var cell = section.shown(index);
            if (cell.isEmpty())
            {
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), BARE_CELL);
                continue;
            }

            var part = cell.get();
            var shown = part.stack();
            boolean hovered = bounds.contains(mouseX, mouseY);
            graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), SLOT_PLATE);
            if (hovered && hasPage.test(part.item()))
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), (LINK_TINT << 24) | (look & 0xFFFFFF));
            var concealed = concealedIn.apply(part.item());
            // A constellation not yet named on the map leaves its slot blank, giving nothing away
            if (concealed.isPresent() && constellationShown.test(concealed.get()))
                ResearchMapView.sigil(graphics, concealed.get(), bounds.x() + (bounds.width() - ResearchMapView.SIGIL_SIZE) / 2, bounds.y() + (bounds.height() - ResearchMapView.SIGIL_SIZE) / 2, 255);
            else if (concealed.isEmpty())
            {
                graphics.item(shown, bounds.x(), bounds.y());
                if (part.count() > 1)
                    graphics.itemDecorations(font, shown, bounds.x(), bounds.y());
                if (notYetFound.test(part.item()))
                    graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), NOT_FOUND_SHADE);
            }
            // What is held is counted by item alone, which says nothing of one kind of it
            if (held != null && concealed.isEmpty() && part.components().isEmpty() && wanted.containsKey(part.item()))
            {
                int needed = wanted.get(part.item());
                int mark = held.carried(part.item()) >= needed ? CARRIED_COLOR : held.reachable(part.item()) >= needed ? REACHABLE_COLOR : ResearchScreen.LACK_COLOR;
                graphics.fill(bounds.x(), bounds.y() + bounds.height() - 1, bounds.x() + bounds.width(), bounds.y() + bounds.height(), mark);
            }
            slots.add(new Slot(part, bounds));
        }
        if (section.shape() == Shape.ATHANOR)
        {
            int noteX = x + ATHANOR_NOTES_X;
            int noteY = y + Math.max(0, (rows * SLOT - section.notes().size() * LINE) / 2) + 1;
            for (var note : section.notes())
            {
                graphics.text(font, fitted(note, width - ATHANOR_NOTES_X), noteX, noteY, MUTED_COLOR, false);
                noteY += LINE;
            }
            return y + rows * SLOT + section.notesHeight();
        }
        y += rows * SLOT;

        for (var note : section.notes())
        {
            graphics.text(font, fitted(note, width), x, y, MUTED_COLOR, false);
            y += LINE;
        }
        return y;
    }

    /**
     * The altar's icon before what goes on it, and past a rule the pillar's icon before what goes on them.
     */
    private void extractRiteFrame(GuiGraphicsExtractor graphics, int x, int y, int rows, boolean hasPillars, int mouseX, int mouseY)
    {
        extractRiteIcon(graphics, x, y, ALTAR_U, ALTAR_WIDTH, "voidheart.page.rite.altar", mouseX, mouseY);
        if (!hasPillars)
            return;

        graphics.fill(x + RITE_RULE_X, y, x + RITE_RULE_X + 1, y + rows * SLOT - 1, RULE_COLOR);
        extractRiteIcon(graphics, x + PILLAR_ICON_X, y, PILLAR_U, PILLAR_WIDTH, "voidheart.page.rite.pillars", mouseX, mouseY);
    }

    private void extractRiteIcon(GuiGraphicsExtractor graphics, int x, int y, int u, int width, String tooltipKey, int mouseX, int mouseY)
    {
        var bounds = new Rect(x, y + (SLOT - 1 - RITE_ICON_H) / 2, width, RITE_ICON_H);
        int tint = bounds.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, bounds.x(), bounds.y(), u, RITE_ICON_V, width, RITE_ICON_H, ResearchMapView.ATLAS, ResearchMapView.ATLAS, tint);
        riteIcons.add(new RiteIcon(Component.translatable(tooltipKey), bounds));
    }

    /**
     * Whether the page offers to pin itself to the screen.
     */
    void pinnable(boolean pinnable)
    {
        this.pinnable = pinnable;
    }

    /** Whether this very page is the one pinned: a litany's as a litany, so an item of the same name is never taken for it. */
    boolean pinnedNow()
    {
        return litany ? PinnedPage.isLitanyPinned(item) : PinnedPage.isPinned(item);
    }

    /** Pins this page, or unpins it if it was pinned. */
    void togglePin()
    {
        if (litany)
            PinnedPage.toggleLitany(item);
        else
            PinnedPage.toggle(item);
    }

    boolean overPin(double mouseX, double mouseY)
    {
        return pinnable && pin.contains(mouseX, mouseY);
    }

    boolean overShare(double mouseX, double mouseY)
    {
        return pinnable && share.contains(mouseX, mouseY);
    }

    /** Sends this page to chat, for others to open in their own research. */
    void share()
    {
        SharedPageLinks.share(litany ? net.voxelindustry.voidheart.common.content.research.SharedPages.Kind.LITANY
                : net.voxelindustry.voidheart.common.content.research.SharedPages.Kind.ITEM, item);
    }

    int[] sharePosition()
    {
        return new int[] { share.x() + share.width() / 2, share.y() + share.height() / 2 };
    }

    /** Whether the cursor stands on the pin's mark of the card as last drawn. */
    boolean overCardPin(double mouseX, double mouseY)
    {
        return cardPin.contains(mouseX, mouseY);
    }

    int[] cardPinPosition()
    {
        return new int[] { cardPin.x() + cardPin.width() / 2, cardPin.y() + cardPin.height() / 2 };
    }

    /** The middle of the first temper shard on a litany's page, for tests. */
    Optional<int[]> crystalPosition()
    {
        return crystalSlots.stream().findFirst().map(slot -> new int[] { slot.bounds().x() + 8, slot.bounds().y() + 8 });
    }

    int[] pinPosition()
    {
        return new int[] { pin.x() + pin.width() / 2, pin.y() + pin.height() / 2 };
    }

    /**
     * How tall the card is: how the item is made, or with nothing to make, what the page says of it, both cut short to fit.
     */
    int cardHeight(int maxHeight, @Nullable Component footer)
    {
        int height = CARD_HEADER + CARD_PAD + cardBody(maxHeight - CARD_HEADER - CARD_PAD * 2 - footerHeight(footer)) + footerHeight(footer) + CARD_PAD;
        return Math.min(height, maxHeight);
    }

    private int footerHeight(@Nullable Component footer)
    {
        return footer == null ? 0 : LINE + 2;
    }

    /** The height of the sections that fit in the room, or of the lines of text that stand in for them. */
    private int cardBody(int room)
    {
        int height = 0;
        if (making == 0)
        {
            int lines = Math.min(CARD_TEXT_LINES, font.split(cardText(), CARD_INNER).size());
            return Math.max(0, Math.min(lines, room / LINE)) * LINE;
        }
        for (int index = 0; index < making; index++)
        {
            var section = sections.get(index);
            int gap = index > 0 ? SECTION_GAP : 0;
            int needed = LABEL + section.rows(CARD_INNER) * SLOT + section.notesHeight() + gap;
            // The "more" line is drawn after the gap that follows the last section shown, as extractCard draws it
            if (height + needed > room)
                return height + (height + gap + LINE <= room ? gap + LINE : 0);
            height += needed;
        }
        return height;
    }

    private Component cardText()
    {
        return lockedNote != null && making == 0 ? lockedNote : description.get();
    }

    /**
     * A compact card of the page, read at a glance while building: its title, then how it is made, marking in green what the player carries enough of, in
     * blue what the open container makes up and in rose what is short.
     *
     * @param held   how many of each item the player carries
     * @param footer a quiet line at its foot, if any
     */
    void extractCard(GuiGraphicsExtractor graphics, int x, int y, int maxHeight, Stock held, @Nullable Component footer)
    {
        extractCard(graphics, x, y, maxHeight, held, footer, -1, -1);
    }

    /**
     * @param mouseX where the cursor stands, to light the pin's mark under it, or -1 where nothing can press it
     */
    void extractCard(GuiGraphicsExtractor graphics, int x, int y, int maxHeight, Stock held, @Nullable Component footer, int mouseX, int mouseY)
    {
        int height = cardHeight(maxHeight, footer);
        int right = x + CARD_WIDTH;
        graphics.fill(x, y, right, y + height, CARD_COLOR);
        graphics.outline(x, y, CARD_WIDTH, height, RULE_COLOR);

        graphics.fill(x + CARD_PAD - 2, y + 2, x + CARD_PAD + 14, y + 18, SLOT_PLATE);
        graphics.item(stack, x + CARD_PAD - 2, y + 2);
        int titleX = x + CARD_PAD + 18;
        int pinX = right - CARD_PAD - ICON;
        graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(title, pinX - 3 - titleX)), titleX, y + 6, TEXT_COLOR, false);
        cardPin = new Rect(pinX - 2, y + 3, ICON + 4, ICON + 4);
        int pinTint = cardPin.contains(mouseX, mouseY) ? ICON_HOVER : ResearchScreen.FRONTIER_COLOR;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, pinX, y + 5, PIN_U, ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, pinTint);
        graphics.fill(x + 1, y + CARD_HEADER - 1, right - 1, y + CARD_HEADER, RULE_COLOR);

        int inner = x + CARD_PAD;
        int top = y + CARD_HEADER + CARD_PAD;
        int bottom = y + height - CARD_PAD - footerHeight(footer);
        int look = 0xFF000000 | ConstellationLook.of(constellation).rgb();
        slots.clear();
        riteIcons.clear();
        if (making == 0)
        {
            int lines = 0;
            for (var line : font.split(cardText(), CARD_INNER))
            {
                if (lines++ >= CARD_TEXT_LINES || top + LINE > bottom)
                    break;
                graphics.text(font, line, inner, top, MUTED_COLOR, false);
                top += LINE;
            }
        }
        for (int index = 0; index < making; index++)
        {
            var section = sections.get(index);
            int needed = LABEL + section.rows(CARD_INNER) * SLOT + section.notesHeight();
            if (top + needed > bottom)
            {
                if (top + LINE <= bottom)
                    graphics.text(font, Component.translatable("voidheart.page.more"), inner, top, MUTED_COLOR, false);
                break;
            }
            top = extractSection(graphics, section, inner, top, CARD_INNER, -1, -1, look, held) + SECTION_GAP;
        }
        if (footer != null)
            graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(footer, CARD_INNER)), inner, y + height - CARD_PAD - LINE + 1, MUTED_COLOR, false);
    }

    /**
     * Each way the item is made that a card this tall shows whole, nothing hidden in it and nothing cut off its foot. Each of the forge's alternatives is a way
     * of its own.
     */
    List<Need> needs(int maxHeight)
    {
        var needs = new ArrayList<Need>();
        int room = maxHeight - CARD_HEADER - CARD_PAD * 2;
        int height = 0;
        for (int index = 0; index < making; index++)
        {
            var section = sections.get(index);
            // As extractCard lays the sections out, so that a section it leaves off is never offered
            height += (index > 0 ? SECTION_GAP : 0) + LABEL + section.rows(CARD_INNER) * SLOT + section.notesHeight();
            if (height > room)
                break;
            if (section.shape() == Shape.ATHANOR || section.cells().stream().anyMatch(cell -> cell.isPresent() && concealedIn.apply(cell.get().item()).isPresent()))
                continue;
            if (section.choice())
            {
                section.cells().forEach(cell -> cell.ifPresent(part -> needs.add(new Need(Map.of(part.item(), part.count()), false))));
                continue;
            }
            var wanted = new LinkedHashMap<Identifier, Integer>();
            section.cells().forEach(cell -> cell.ifPresent(part -> wanted.merge(part.item(), part.count(), Integer::sum)));
            if (!wanted.isEmpty())
                needs.add(new Need(wanted, section.crafting()));
        }
        return needs;
    }

    /** The middle of the first item drawn on the card, for tests. */
    Optional<int[]> firstSlotCenter()
    {
        return slots.stream().findFirst().map(slot -> new int[] { slot.bounds().x() + slot.bounds().width() / 2, slot.bounds().y() + slot.bounds().height() / 2 });
    }

    /** The item drawn under this point of the card as last drawn, unless it is hidden. */
    Optional<ItemStack> cardStackAt(double mouseX, double mouseY)
    {
        for (var slot : slots)
        {
            if (slot.bounds().contains(mouseX, mouseY) && concealedIn.apply(slot.item()).isEmpty())
                return Optional.of(slot.part().stack().copyWithCount(1));
        }
        return Optional.empty();
    }

    /** The text cut to the width, ending on an ellipsis if it had to be cut. */
    private net.minecraft.util.FormattedCharSequence fitted(Component text, int width)
    {
        if (font.width(text) <= width)
            return text.getVisualOrderText();
        var ellipsis = Component.literal("…");
        return Language.getInstance().getVisualOrder(net.minecraft.network.chat.FormattedText.composite(font.substrByWidth(text, width - font.width(ellipsis)), ellipsis));
    }

    static String pageKey(Identifier item)
    {
        return "voidheart.page." + item.getPath();
    }

    Optional<ResearchText.Link> mentionAt(double mouseX, double mouseY)
    {
        return ResearchText.linkAt(font, placed, mouseX, mouseY);
    }

    boolean overClose(double mouseX, double mouseY)
    {
        return close.contains(mouseX, mouseY);
    }

    /**
     * The thing under the cursor that has a page of its own.
     */
    Optional<Identifier> linkAt(double mouseX, double mouseY)
    {
        return slots.stream().filter(slot -> slot.bounds().contains(mouseX, mouseY)).map(Slot::item).filter(hasPage).findFirst();
    }

    List<Component> tooltip(double mouseX, double mouseY)
    {
        if (close.contains(mouseX, mouseY))
            return List.of(Component.translatable("voidheart.page.back"));
        if (overPin(mouseX, mouseY))
            return List.of(Component.translatable(pinnedNow() ? "voidheart.page.unpin" : "voidheart.page.pin"));
        if (overShare(mouseX, mouseY))
            return List.of(Component.translatable("voidheart.page.share"));
        var mention = mentionAt(mouseX, mouseY);
        if (mention.isPresent())
            return List.of(mention.get().tooltip().copy().withColor(MUTED_COLOR));

        for (var icon : riteIcons)
        {
            if (icon.bounds().contains(mouseX, mouseY))
                return List.of(icon.tooltip());
        }
        for (var slot : crystalSlots)
        {
            if (slot.bounds().contains(mouseX, mouseY))
                return LitanyCard.crystalTooltip(slot.crystal());
        }

        for (var slot : slots)
        {
            if (!slot.bounds().contains(mouseX, mouseY))
                continue;

            if (concealedIn.apply(slot.item()).isPresent())
                return List.of(Component.translatable("voidheart.research.link.unknown"));

            var name = slot.part().stack().getHoverName();
            if (notYetFound.test(slot.item()))
                return List.of(name, Component.translatable("voidheart.research.not_found").withColor(MUTED_COLOR));
            return hasPage.test(slot.item()) ? List.of(name, Component.translatable("voidheart.page.read").withColor(MUTED_COLOR)) : List.of(name);
        }
        return List.of();
    }

    Optional<int[]> mentionPosition(ResearchText.Link link)
    {
        for (var line : placed)
        {
            for (int x = 0; x < MAX_WIDTH; x++)
            {
                if (ResearchText.linkAt(font, List.of(line), line.x() + x, line.y() + 1).filter(link::equals).isPresent())
                    return Optional.of(new int[] { line.x() + x + 1, line.y() + 4 });
            }
        }
        return Optional.empty();
    }

    /**
     * @return the centers of the icons of the altar rites on this page, in the order they are drawn
     */
    /** Whether the side column left sections off its foot when last drawn. */
    boolean sideCut()
    {
        return sideCut;
    }

    List<int[]> riteIconPositions()
    {
        return riteIcons.stream().map(icon -> new int[] { icon.bounds().x() + icon.bounds().width() / 2, icon.bounds().y() + icon.bounds().height() / 2 }).toList();
    }

    int[] closePosition()
    {
        return new int[] { close.x() + close.width() / 2, close.y() + close.height() / 2 };
    }

    int[] slotPosition(Identifier target)
    {
        return slots.stream().filter(slot -> slot.item().equals(target)).findFirst()
                .map(slot -> new int[] { slot.bounds().x() + 8, slot.bounds().y() + 8 })
                .orElseThrow(() -> new IllegalStateException(target + " is not on the page of " + item));
    }
}
