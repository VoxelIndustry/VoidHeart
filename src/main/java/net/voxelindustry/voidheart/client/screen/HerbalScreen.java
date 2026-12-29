package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.glebe.StrainAtlas;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.herbal.StrainNames;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.BAR_BACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.READOUT_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.SCROLL_BAR_W;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;

/**
 * The Herbal, in the research slab's hole: on one page every strain its gardener has grown, on the other every gene there is, met ones drawn and the rest
 * dark. A tablet beside them tells of the one picked: a strain's name, which its gardener may write, where it came from and what is known of its genes, or
 * what a gene does and where it was met, or where it might be. To one who has studied how strains hide genes, a third page keeps the harmonies their strains
 * ripened with, those not found yet in the dark, and to one who studied bowers a fourth names them all, those that never stood with only a hint. Opened from the bench, it goes back to it.
 * <p>
 * Per frame: a blit for the slab, one for each sketch in view, at most a hundred or so, and their text. The rows out of view are skipped.
 */
public class HerbalScreen extends Screen
{
    private enum Page
    {
        STRAINS, GENES, HARMONIES, BOWERS
    }

    private static final Identifier SLAB = Identifier.fromNamespaceAndPath(MODID, "dynamic/herbal_slab");

    private static final int DEEP_COLOR  = 0xFF07050B;
    private static final int PLATE_COLOR = 0xD00B0810;
    private static final int HOVER_COLOR = 0xD01B1426;
    private static final int LIT         = 0xFFFFFFFF;

    private static final int RIM_MIN = 20, RIM_MAX = 40;
    private static final int PAD        = 10;
    /** How far in from the torn rim the list starts, which wanders into the slab. */
    private static final int LIST_IN    = 16;
    private static final int TOP        = 28;
    private static final int BOTTOM     = 20;
    private static final int TAB_Y      = 8;
    /** Round a tab's word, and between two tabs. */
    private static final int TAB_PAD    = 8, TAB_PAD_MIN = 3;
    private static final int TAB_GAP    = 4;
    private static final int TAB_H      = 15;
    private static final int BACK_W     = 44;
    private static final int TABLET_MIN = 138, TABLET_MAX = 210;
    private static final int LINE       = 10;

    private static final int SKETCH     = 16;
    private static final int ROW        = 24;
    private static final int ROW_WIDTH  = 116;
    private static final int LARGE      = 3;
    private static final int NAME_X     = SKETCH * LARGE + 8;
    /** How many lines of where a strain came from fit beside its sketch. */
    private static final int ORIGIN_LINES = 4;
    /** From a gene, or a parent, to the next one along or under it. */
    private static final int GENE_PITCH = 20;
    /** From one locus's genes to the next one's, wider than between a locus's own lines so that each reads as one group. */
    private static final int LOCUS_GAP  = 6;
    /** Over a note nobody owned up to, and between it and the tablet's foot. */
    private static final int MARGIN_GAP = 6, MARGIN_FOOT = 4;
    /** How many pixels of a row's corner are turned down where there is one. */
    private static final int DOG_EAR    = 5;
    private static final int THUMB_MIN  = 10;
    private static final int WHEEL      = 12;

    // What was open last, to come back to
    private static Page              page = Page.STRAINS;
    private static @Nullable Genome  strain;
    private static @Nullable Allele  gene;
    private static @Nullable Harmony harmony;
    /** Which pairing of the harmony picked is told of. */
    private static Harmony.@Nullable Chord chord;
    private static @Nullable Bower   bower;

    /** A sketch on the tablet that can be clicked for its strain. */
    private record Link(Bounds at, Genome strain)
    {
    }

    /** A gene on the tablet that can be clicked for what a harmony does by it. */
    private record Way(Bounds at, Harmony.Chord chord)
    {
    }

    private final @Nullable Screen back;
    private final List<Link>       links = new ArrayList<>();
    private final List<Way>        ways  = new ArrayList<>();
    private List<Genome>           strains = List.of();
    private int                    laidAt = -1;
    private int                    left, right;
    private Bounds                 list, tablet;
    /** How wide the loci's names stand before their genes. */
    private int                    labels;
    private int                    scroll;
    private ResearchButton         strainsTab, genesTab;
    private @Nullable ResearchButton harmoniesTab, bowersTab;
    private int                    tabsEnd;
    private int                    tabPad;
    private EditBox                name;
    private boolean                edited;
    /** The strain whose note the tablet had room for, which its row then leaves out. */
    private @Nullable Genome       noted;

    public HerbalScreen(@Nullable Screen back)
    {
        super(Component.translatable("item." + MODID + ".herbal"));
        this.back = back;
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        left = rim;
        right = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height, false, 0x4E7BA1);

        int inner = right - left - LIST_IN - 2 * PAD;
        int tabletWidth = Math.clamp((int) (inner * 0.46F), TABLET_MIN, TABLET_MAX);
        tablet = new Bounds(right - PAD - tabletWidth, TOP, tabletWidth, height - TOP - BOTTOM);
        list = new Bounds(left + LIST_IN, TOP, tablet.x() - left - LIST_IN - PAD, tablet.height());

        labels = 0;
        for (var locus : Locus.values())
            labels = Math.max(labels, font.width(HerbalWords.locus(locus)) + 5);

        var shown = new ArrayList<>(List.of("strains", "genes"));
        if (ClientHerbal.seesHidden())
            shown.add("harmonies");
        if (ClientHerbal.knowsBowers())
            shown.add("bowers");
        // On a narrow screen they draw in to leave the way back its place
        int words = shown.stream().mapToInt(key -> font.width(Component.translatable(MODID + ".herbal." + key))).sum();
        int spare = right - PAD - (back == null ? 0 : BACK_W + TAB_GAP) - list.x() - words - (shown.size() - 1) * TAB_GAP;
        tabPad = Math.clamp(spare / (2L * shown.size()), TAB_PAD_MIN, TAB_PAD);
        tabsEnd = list.x() - TAB_GAP;
        strainsTab = tab("strains", Page.STRAINS);
        genesTab = tab("genes", Page.GENES);
        harmoniesTab = shown.contains("harmonies") ? tab("harmonies", Page.HARMONIES) : null;
        bowersTab = shown.contains("bowers") ? tab("bowers", Page.BOWERS) : null;
        if (harmoniesTab == null && page == Page.HARMONIES || bowersTab == null && page == Page.BOWERS)
            page = Page.STRAINS;
        if (back != null)
        {
            var leave = addRenderableWidget(new ResearchButton(right - PAD - BACK_W, TAB_Y, BACK_W, TAB_H, true, pressed -> onClose()));
            leave.setMessage(Component.translatable(MODID + ".herbal.back"));
        }

        // A window resized lays the page out again, and keeps what was being written
        var writing = edited ? name.getValue() : null;
        name = addRenderableWidget(new EditBox(font, tablet.x() + PAD + NAME_X, tablet.y() + PAD + 1, tablet.width() - 2 * PAD - NAME_X, font.lineHeight + 1,
                Component.translatable(MODID + ".herbal.name")));
        name.setBordered(false);
        name.setTextShadow(false);
        name.setMaxLength(StrainNames.LONGEST);
        name.setTextColor(TEXT_COLOR);
        name.setHint(Component.translatable(MODID + ".herbal.name").withColor(READOUT_COLOR).withoutShadow());
        laidAt = -1;
        layOut();
        pick(strain);
        show(page);
        if (writing != null)
            name.setValue(writing);
    }

    /** A page's tab, after the last one laid. */
    private ResearchButton tab(String key, Page of)
    {
        var word = Component.translatable(MODID + ".herbal." + key);
        int x = tabsEnd + TAB_GAP;
        int wide = font.width(word) + 2 * tabPad;
        tabsEnd = x + wide;
        var tab = addRenderableWidget(new ResearchButton(x, TAB_Y, wide, TAB_H, true, pressed ->
        {
            writeName();
            show(of);
        }));
        tab.setMessage(word);
        return tab;
    }

    private void show(Page shown)
    {
        if (page != shown)
            scroll = 0;
        page = shown;
        strainsTab.selected = page == Page.STRAINS;
        genesTab.selected = page == Page.GENES;
        if (harmoniesTab != null)
            harmoniesTab.selected = page == Page.HARMONIES;
        if (bowersTab != null)
            bowersTab.selected = page == Page.BOWERS;
        name.setVisible(page == Page.STRAINS && strain != null && ClientHerbal.get().grown().containsKey(strain));
        if (!name.isVisible())
            setFocused(null);
    }

    /**
     * Lists the strains grown again if the Herbal was written in: those with a name by it, then the rest, the newest first and the player's own before
     * their mates'.
     */
    private void layOut()
    {
        if (laidAt == ClientHerbal.revision())
            return;
        laidAt = ClientHerbal.revision();
        var grown = new ArrayList<>(ClientHerbal.get().grown().keySet()).reversed();
        var listed = new ArrayList<Genome>();
        grown.stream().filter(one -> ClientHerbal.nameOf(one) != null).sorted(Comparator.comparing(ClientHerbal::nameOf, String.CASE_INSENSITIVE_ORDER))
                .forEach(listed::add);
        grown.stream().filter(one -> ClientHerbal.nameOf(one) == null).forEach(listed::add);
        strains = listed;
        // A gene only a mate had come upon goes with them
        if (gene != null && !ClientHerbal.genes(gene.locus).contains(gene))
            gene = null;
        if (strain == null && !strains.isEmpty())
            pick(strains.getFirst());
        else if (!edited && strain != null)
            pick(strain);
    }

    private void pick(@Nullable Genome picked)
    {
        strain = picked;
        var called = picked == null ? null : ClientHerbal.nameOf(picked);
        name.setResponder(value ->
        {
        });
        if (!name.getValue().equals(called == null ? "" : called))
            name.setValue(called == null ? "" : called);
        name.setResponder(value -> edited = true);
        edited = false;
        show(page);
    }

    /** Forgets where the book was left open, as another world's player has a book of their own. */
    public static void close()
    {
        page = Page.STRAINS;
        strain = null;
        gene = null;
        harmony = null;
        chord = null;
        bower = null;
    }

    /** Picks a harmony, and of its pairings the first one found. */
    private static void pick(Harmony picked)
    {
        if (picked != harmony)
            chord = null;
        harmony = picked;
    }

    /** Which pairing of the harmony picked is told of: the one clicked, or the first found, or null while none is. */
    private static Harmony.@Nullable Chord told()
    {
        var found = ClientHerbal.get().found();
        return chord != null ? chord : harmony.chords().stream().filter(found::contains).findFirst().orElse(null);
    }

    /** Sends the name written, if one was. */
    private void writeName()
    {
        if (edited && strain != null)
            ClientHerbal.rename(strain, StrainNames.clean(name.getValue()));
        edited = false;
    }

    // Input

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (name.isFocused())
        {
            if (event.isConfirmation())
            {
                writeName();
                setFocused(null);
                return true;
            }
            if (!event.isEscape())
            {
                name.keyPressed(event);
                return true;
            }
        }
        else if (minecraft.options.keyInventory.matches(event))
        {
            onClose();
            return true;
        }
        else if (event.isLeft() || event.isRight())
            return step(event.isLeft() ? -1 : 1, 0);
        else if (event.isUp() || event.isDown())
            return step(0, event.isUp() ? -1 : 1);
        return super.keyPressed(event);
    }

    /** Moves the pick along the page or to the row above or below, staying where it is past either end, and brings it into view. */
    private boolean step(int along, int down)
    {
        if (page == Page.STRAINS)
        {
            int at = strains.indexOf(strain);
            int to = at < 0 ? 0 : along != 0 ? at + along : rowBeside(at, down, columns(), strains.size());
            if (to < 0 || to >= strains.size())
                return true;
            if (to != at)
            {
                writeName();
                pick(strains.get(to));
            }
            bringIntoView(to / columns() * ROW, ROW);
            return true;
        }

        if (page == Page.HARMONIES || page == Page.BOWERS)
        {
            boolean bowers = page == Page.BOWERS;
            int size = bowers ? Bower.values().length : Harmony.values().length;
            int at = bowers ? bower == null ? -1 : bower.ordinal() : harmony == null ? -1 : harmony.ordinal();
            int to = at < 0 ? 0 : along != 0 ? at + along : rowBeside(at, down, columns(), size);
            if (to < 0 || to >= size)
                return true;
            if (bowers)
                bower = Bower.values()[to];
            else
                pick(Harmony.values()[to]);
            bringIntoView(to / columns() * ROW, ROW);
            return true;
        }

        gene = gene == null ? ClientHerbal.genes(Locus.values()[0]).getFirst() : along != 0 ? geneAlong(gene, along) : geneBelow(gene, down);
        int row = ClientHerbal.genes(gene.locus).indexOf(gene) / genesPerRow();
        bringIntoView(genesTop(gene.locus.ordinal()) + row * GENE_PITCH, SKETCH + 2);
        return true;
    }

    /** The place a row up or down from this one, the last if that row is too short, or this one if there is no such row. */
    private static int rowBeside(int at, int down, int perRow, int size)
    {
        int row = at / perRow + down;
        return row < 0 || row > (size - 1) / perRow ? at : Math.min(at + down * perRow, size - 1);
    }

    /** The next gene, or the one before, going on into the locus beside. */
    private static Allele geneAlong(Allele from, int along)
    {
        var genes = ClientHerbal.genes(from.locus);
        int to = genes.indexOf(from) + along;
        if (to >= 0 && to < genes.size())
            return genes.get(to);
        int beside = from.locus.ordinal() + along;
        if (beside < 0 || beside >= Locus.values().length)
            return from;
        var others = ClientHerbal.genes(Locus.values()[beside]);
        return along > 0 ? others.getFirst() : others.getLast();
    }

    /** The gene a row down or up, in the locus beside once this one has no more rows. */
    private Allele geneBelow(Allele from, int down)
    {
        var genes = ClientHerbal.genes(from.locus);
        int at = genes.indexOf(from);
        int to = rowBeside(at, down, genesPerRow(), genes.size());
        if (to != at)
            return genes.get(to);
        int beside = from.locus.ordinal() + down;
        if (beside < 0 || beside >= Locus.values().length)
            return from;
        var locus = Locus.values()[beside];
        var others = ClientHerbal.genes(locus);
        int row = down > 0 ? 0 : geneRows(locus) - 1;
        return others.get(Math.min(row * genesPerRow() + at % genesPerRow(), others.size() - 1));
    }

    private void bringIntoView(int top, int tall)
    {
        scroll = Math.clamp(Math.clamp(scroll, Math.min(top + tall - list.height(), top), top), 0, mostScroll());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY)
    {
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY) * WHEEL, 0, mostScroll());
        return true;
    }

    private int mostScroll()
    {
        return Math.max(0, contentHeight() - list.height());
    }

    private int contentHeight()
    {
        if (page == Page.STRAINS)
            return Math.ceilDiv(strains.size(), columns()) * ROW;
        if (page == Page.HARMONIES)
            return Math.ceilDiv(Harmony.values().length, columns()) * ROW;
        if (page == Page.BOWERS)
            return Math.ceilDiv(Bower.values().length, columns()) * ROW;
        return genesTop(Locus.values().length) - LOCUS_GAP;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (super.mouseClicked(event, doubleClick))
            return true;
        if (name.isFocused())
        {
            writeName();
            setFocused(null);
        }
        for (var link : links)
            if (link.at.contains(event.x(), event.y()))
            {
                click();
                page = Page.STRAINS;
                pick(link.strain);
                return true;
            }
        for (var way : ways)
            if (way.at.contains(event.x(), event.y()))
            {
                click();
                chord = way.chord;
                return true;
            }
        if (page == Page.HARMONIES)
        {
            int at = placeAt(event.x(), event.y());
            if (at < 0 || at >= Harmony.values().length)
                return false;
            click();
            pick(Harmony.values()[at]);
            return true;
        }
        if (page == Page.BOWERS)
        {
            int at = placeAt(event.x(), event.y());
            if (at < 0 || at >= Bower.values().length)
                return false;
            click();
            bower = Bower.values()[at];
            return true;
        }
        if (page == Page.STRAINS)
        {
            var over = strainAt(event.x(), event.y());
            if (over == null)
                return false;
            click();
            writeName();
            pick(over);
            return true;
        }
        var over = geneAt(event.x(), event.y());
        if (over == null)
            return false;
        click();
        gene = over;
        return true;
    }

    private void click()
    {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    private @Nullable Genome strainAt(double x, double y)
    {
        int at = placeAt(x, y);
        return at >= 0 && at < strains.size() ? strains.get(at) : null;
    }

    /** Which row of a page of them lies under a point, counted along and then down, or -1 off the list. */
    private int placeAt(double x, double y)
    {
        if (!list.contains(x, y))
            return -1;
        int column = (int) (x - list.x()) / (list.width() / columns());
        return (int) (y - list.y() + scroll) / ROW * columns() + Math.min(column, columns() - 1);
    }

    private @Nullable Allele geneAt(double x, double y)
    {
        if (!list.contains(x, y))
            return null;
        for (var locus : Locus.values())
        {
            var genes = ClientHerbal.genes(locus);
            for (int i = 0; i < genes.size(); i++)
                if (geneCell(locus, i).contains(x, y))
                    return genes.get(i);
        }
        return null;
    }

    private int columns()
    {
        return Math.max(1, list.width() / ROW_WIDTH);
    }

    private int genesPerRow()
    {
        return Math.max(1, (list.width() - labels) / GENE_PITCH);
    }

    private int geneRows(Locus locus)
    {
        return Math.ceilDiv(ClientHerbal.genes(locus).size(), genesPerRow());
    }

    /** How far down the page a locus's genes start, or the page's end past the last one. */
    private int genesTop(int locus)
    {
        int top = 0;
        for (int above = 0; above < locus; above++)
            top += geneRows(Locus.values()[above]) * GENE_PITCH + LOCUS_GAP;
        return top;
    }

    private Bounds geneCell(Locus locus, int index)
    {
        return new Bounds(list.x() + labels + index % genesPerRow() * GENE_PITCH, list.y() + genesTop(locus.ordinal()) + index / genesPerRow() * GENE_PITCH - scroll,
                SKETCH + 2, SKETCH + 2);
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        layOut();
        scroll = Math.clamp(scroll, 0, mostScroll());
        links.clear();
        ways.clear();
        graphics.fill(left, 0, right, height, DEEP_COLOR);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);
        // On a narrow screen the tabs take its place
        int titleAt = tablet.x() + tablet.width() / 2 - (back == null ? 0 : BACK_W / 2);
        if (titleAt - font.width(title) / 2 > tabsEnd + TAB_GAP)
            graphics.centeredText(font, title, titleAt, TAB_Y + 4, KNOWN_COLOR);
        ResearchScreen.tablet(graphics, tablet);

        graphics.enableScissor(list.x(), list.y(), list.x() + list.width(), list.y() + list.height());
        if (page == Page.STRAINS)
            extractStrains(graphics, mouseX, mouseY);
        else if (page == Page.GENES)
            extractGenes(graphics, mouseX, mouseY);
        else if (page == Page.HARMONIES)
            extractHarmonies(graphics, mouseX, mouseY);
        else
            extractBowers(graphics, mouseX, mouseY);
        graphics.disableScissor();
        extractScrollBar(graphics);

        if (page == Page.STRAINS && strain != null)
            extractStrain(graphics, strain, mouseX, mouseY);
        else if (page == Page.GENES && gene != null)
            extractGene(graphics, gene, mouseX, mouseY);
        else if (page == Page.HARMONIES && harmony != null)
            extractHarmony(graphics, harmony, mouseX, mouseY);
        else if (page == Page.BOWERS && bower != null)
            extractBower(graphics, bower, mouseX, mouseY);
        else
            graphics.textWithWordWrap(font, Component.translatable(MODID + ".herbal.pick_" + switch (page)
            {
                case STRAINS -> "strain";
                case GENES -> "gene";
                case HARMONIES -> "harmony";
                case BOWERS -> "bower";
            }), tablet.x() + PAD, tablet.y() + PAD, tablet.width() - 2 * PAD, MUTED_COLOR, false);

        String whisper = switch (page)
        {
            case STRAINS -> strains.isEmpty() ? "none_grown" : null;
            case GENES -> "genes_order";
            case HARMONIES -> "harmonies_order";
            case BOWERS -> "bowers_order";
        };
        if (whisper != null)
            ResearchScreen.whisper(graphics, font, Component.translatable(MODID + ".herbal." + whisper), MUTED_COLOR, width / 2, height);
    }

    private void extractScrollBar(GuiGraphicsExtractor graphics)
    {
        int most = mostScroll();
        if (most == 0)
            return;
        int x = list.x() + list.width() + 2;
        int thumb = Math.max(THUMB_MIN, list.height() * list.height() / contentHeight());
        int y = list.y() + (list.height() - thumb) * scroll / most;
        graphics.fill(x, list.y(), x + SCROLL_BAR_W, list.y() + list.height(), BAR_BACK_COLOR);
        graphics.fill(x, y, x + SCROLL_BAR_W, y + thumb, MUTED_COLOR);
    }

    private void extractStrains(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        int columnWidth = list.width() / columns();
        var over = strainAt(mouseX, mouseY);
        for (int i = scroll / ROW * columns(); i < strains.size(); i++)
        {
            int x = list.x() + i % columns() * columnWidth;
            int y = list.y() + i / columns() * ROW - scroll;
            if (y >= list.y() + list.height())
                break;
            var shown = strains.get(i);
            boolean picked = shown.equals(strain);
            graphics.fill(x, y, x + columnWidth - 4, y + ROW - 2, shown == over ? HOVER_COLOR : PLATE_COLOR);
            graphics.outline(x, y, columnWidth - 4, ROW - 2, picked ? FRONTIER_COLOR : RULE_COLOR);
            StrainAtlas.strain(shown).blit(graphics, x + 3, y + 3, 1, LIT);
            int textX = x + SKETCH + 7;
            int room = columnWidth - 4 - SKETCH - 10;
            boolean named = ClientHerbal.nameOf(shown) != null;
            text(graphics, HerbalWords.strain(shown), textX, y + 3, room, named ? TEXT_COLOR : MUTED_COLOR);
            var under = named ? HerbalWords.kind(shown) : HerbalWords.marks(shown);
            text(graphics, under, textX, y + 12, room, READOUT_COLOR);
            var margin = HerbalWords.margin(shown);
            if (margin != null)
                dogEar(graphics, x + columnWidth - 5, y + 1);
            if (shown.equals(noted))
                margin = null;
            if (shown == over && (margin != null || font.width(HerbalWords.strain(shown)) > room || font.width(under) > room))
            {
                var lines = new ArrayList<>(List.of(HerbalWords.strain(shown), under.copy().withColor(MUTED_COLOR)));
                if (margin != null)
                    lines.add(margin);
                ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
            }
        }
    }

    /** The harmonies, each found one drawn as a strain of the first pairing of it found, the rest as the dark shape of a gene they ask for. */
    private void extractHarmonies(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        int columnWidth = list.width() / columns();
        int over = placeAt(mouseX, mouseY);
        var all = Harmony.values();
        var found = ClientHerbal.get().found();
        for (int i = scroll / ROW * columns(); i < all.length; i++)
        {
            int x = list.x() + i % columns() * columnWidth;
            int y = list.y() + i / columns() * ROW - scroll;
            if (y >= list.y() + list.height())
                break;
            var shown = all[i];
            graphics.fill(x, y, x + columnWidth - 4, y + ROW - 2, i == over ? HOVER_COLOR : PLATE_COLOR);
            graphics.outline(x, y, columnWidth - 4, ROW - 2, shown == harmony ? FRONTIER_COLOR : RULE_COLOR);
            var first = shown.chords().stream().filter(found::contains).findFirst().orElse(null);
            sketch(shown, first).blit(graphics, x + 3, y + 3, 1, LIT);
            int textX = x + SKETCH + 7;
            int room = columnWidth - 4 - SKETCH - 10;
            if (first == null)
            {
                text(graphics, Component.translatable(MODID + ".herbal.harmony.unfound"), textX, y + 7, room, READOUT_COLOR);
                continue;
            }
            text(graphics, Component.translatable(shown.nameKey()), textX, y + 3, room, TEXT_COLOR);
            var asks = HerbalWords.asks(shown);
            text(graphics, asks, textX, y + 12, room, READOUT_COLOR);
            if (i == over && font.width(asks) > room)
                ResearchScreen.wrappedTooltip(graphics, font, List.of(Component.translatable(shown.nameKey()), asks.copy().withColor(MUTED_COLOR)), mouseX, mouseY);
        }
    }

    private static StrainAtlas.Cell sketch(Harmony harmony, Harmony.@Nullable Chord found)
    {
        return found == null ? StrainAtlas.veiled(harmony.places().getFirst().getFirst()) : StrainAtlas.strain(found.strain());
    }

    /** A harmony's page: what it is made of, what each gene it goes by makes of it, those found lit, and the strains of the gardener's that show it. */
    private void extractHarmony(GuiGraphicsExtractor graphics, Harmony shown, int mouseX, int mouseY)
    {
        int x = tablet.x() + PAD;
        int y = tablet.y() + PAD;
        int room = tablet.width() - 2 * PAD;
        var found = ClientHerbal.get().found();
        var told = told();
        boolean any = shown.chords().stream().anyMatch(found::contains);
        boolean known = told != null && found.contains(told);
        frame(graphics, x, y);
        sketch(shown, known ? told : null).blit(graphics, x, y, LARGE, LIT);
        int besideX = x + NAME_X;
        int beside = room - NAME_X;
        int under = paragraph(graphics, Component.translatable(any ? shown.nameKey() : MODID + ".herbal.harmony.unfound"), besideX, y + 1, beside, any ? TEXT_COLOR : MUTED_COLOR);
        if (any)
            paragraph(graphics, known ? HerbalWords.genes(told) : HerbalWords.asks(shown), besideX, under + 3, beside, READOUT_COLOR);

        y += SKETCH * LARGE + 8;
        if (!any)
        {
            paragraph(graphics, Component.translatable(shown.hintKey()), x, y, room, MUTED_COLOR);
            return;
        }
        if (shown.chords().size() > 1)
        {
            int places = room / GENE_PITCH;
            for (int i = 0; i < shown.chords().size(); i++)
            {
                var way = shown.chords().get(i);
                boolean lit = found.contains(way);
                var at = new Bounds(x + i % places * GENE_PITCH, y + i / places * GENE_PITCH, SKETCH + 2, SKETCH + 2);
                boolean over = at.contains(mouseX, mouseY);
                graphics.fill(at.x(), at.y(), at.x() + at.width(), at.y() + at.height(), over ? HOVER_COLOR : PLATE_COLOR);
                graphics.outline(at.x(), at.y(), at.width(), at.height(), way == told ? FRONTIER_COLOR : RULE_COLOR);
                (lit ? StrainAtlas.gene(way.by()) : StrainAtlas.veiled(way.by())).blit(graphics, at.x() + 1, at.y() + 1, 1, LIT);
                ways.add(new Way(at, way));
                if (over)
                    ResearchScreen.wrappedTooltip(graphics, font, lit ? HerbalWords.gene(way.by()) : Component.translatable(MODID + ".herbal.harmony.other"), mouseX, mouseY);
            }
            y += Math.ceilDiv(shown.chords().size(), places) * GENE_PITCH + 4;
        }
        if (!known)
        {
            paragraph(graphics, Component.translatable(MODID + ".herbal.harmony.other"), x, y, room, MUTED_COLOR);
            return;
        }
        y = paragraph(graphics, Component.translatable(told.lineKey()), x, y, room, TEXT_COLOR) + 4;
        graphics.fill(x, y, x + room, y + 1, RULE_COLOR);
        stock(graphics, "shown_by", strains.stream().filter(one -> told.equals(shown.in(one))).toList(), x, y + 5, room, mouseX, mouseY);
    }

    /** The bowers, all named, those that stood drawn by their leaves and the rest as the dark shape of the temper they ask for. */
    private void extractBowers(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        int columnWidth = list.width() / columns();
        int over = placeAt(mouseX, mouseY);
        for (var shown : Bower.values())
        {
            int i = shown.ordinal();
            int x = list.x() + i % columns() * columnWidth;
            int y = list.y() + i / columns() * ROW - scroll;
            boolean stood = ClientHerbal.get().bowers().contains(shown);
            graphics.fill(x, y, x + columnWidth - 4, y + ROW - 2, i == over ? HOVER_COLOR : PLATE_COLOR);
            graphics.outline(x, y, columnWidth - 4, ROW - 2, shown == bower ? FRONTIER_COLOR : RULE_COLOR);
            sketch(shown, stood).blit(graphics, x + 3, y + 3, 1, LIT);
            int textX = x + SKETCH + 7;
            int room = columnWidth - 4 - SKETCH - 10;
            text(graphics, Component.translatable(shown.nameKey()), textX, y + 3, room, stood ? TEXT_COLOR : MUTED_COLOR);
            text(graphics, stood ? HerbalWords.storeys(shown) : Component.translatable(MODID + ".herbal.bower.unraised"), textX, y + 12, room, READOUT_COLOR);
        }
    }

    private static StrainAtlas.Cell sketch(Bower bower, boolean stood)
    {
        return stood ? StrainAtlas.strain(Genome.pure(Allele.CANOPY, bower.temper)) : StrainAtlas.veiled(bower.temper);
    }

    /** A bower's page: what it does and of what, once it stood, or a hint of it, and the strains of the gardener's that could make its leaves and stalks. */
    private void extractBower(GuiGraphicsExtractor graphics, Bower shown, int mouseX, int mouseY)
    {
        int x = tablet.x() + PAD;
        int y = tablet.y() + PAD;
        int room = tablet.width() - 2 * PAD;
        boolean stood = ClientHerbal.get().bowers().contains(shown);
        frame(graphics, x, y);
        sketch(shown, stood).blit(graphics, x, y, LARGE, LIT);
        int besideX = x + NAME_X;
        int beside = room - NAME_X;
        int under = paragraph(graphics, Component.translatable(shown.nameKey()), besideX, y + 1, beside, stood ? TEXT_COLOR : MUTED_COLOR);
        paragraph(graphics, stood ? HerbalWords.storeys(shown) : Component.translatable(MODID + ".herbal.bower.unraised"), besideX, under + 3, beside, READOUT_COLOR);

        y += SKETCH * LARGE + 8;
        if (!stood)
        {
            paragraph(graphics, Component.translatable(shown.hintKey()), x, y, room, MUTED_COLOR);
            return;
        }
        y = paragraph(graphics, Component.translatable(shown.lineKey()), x, y, room, TEXT_COLOR) + 4;
        var leaves = having(Allele.CANOPY, shown.temper);
        var stalks = having(Allele.STALK, shown.yield);
        var creepers = having(Allele.CREEPER, shown.temper);
        if (leaves.isEmpty() && stalks.isEmpty() && creepers.isEmpty())
            return;
        graphics.fill(x, y, x + room, y + 1, RULE_COLOR);
        y = stock(graphics, "bower.leaves", leaves, x, y + 5, room, mouseX, mouseY);
        y = stock(graphics, "bower.stalks", stalks, x, y, room, mouseX, mouseY);
        stock(graphics, "bower.creepers", creepers, x, y, room, mouseX, mouseY);
    }

    /** The strains grown of a habit that show a gene. */
    private List<Genome> having(Allele habit, Allele gene)
    {
        return strains.stream().filter(one -> one.expressed(Locus.HABIT) == habit && one.expressed(gene.locus) == gene).toList();
    }

    private void extractGenes(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var over = geneAt(mouseX, mouseY);
        var met = ClientHerbal.get().met();
        for (var locus : Locus.values())
        {
            graphics.text(font, HerbalWords.locus(locus), list.x(), list.y() + genesTop(locus.ordinal()) - scroll + 5, MUTED_COLOR, false);
            var genes = ClientHerbal.genes(locus);
            for (int i = 0; i < genes.size(); i++)
            {
                var cell = geneCell(locus, i);
                var shown = genes.get(i);
                graphics.fill(cell.x(), cell.y(), cell.x() + cell.width(), cell.y() + cell.height(), shown == over ? HOVER_COLOR : PLATE_COLOR);
                graphics.outline(cell.x(), cell.y(), cell.width(), cell.height(), shown == gene ? FRONTIER_COLOR : RULE_COLOR);
                (met.containsKey(shown) ? StrainAtlas.gene(shown) : StrainAtlas.veiled(shown)).blit(graphics, cell.x() + 1, cell.y() + 1, 1, LIT);
            }
        }
        // The tablet already names the one picked
        if (over != null && over != gene)
            ResearchScreen.wrappedTooltip(graphics, font, met.containsKey(over) ? HerbalWords.gene(over) : Component.translatable(MODID + ".herbal.unmet"), mouseX, mouseY);
    }

    private void extractStrain(GuiGraphicsExtractor graphics, Genome shown, int mouseX, int mouseY)
    {
        int x = tablet.x() + PAD;
        int y = tablet.y() + PAD;
        int room = tablet.width() - 2 * PAD;
        frame(graphics, x, y);
        StrainAtlas.strain(shown).blit(graphics, x, y, LARGE, LIT);

        int besideX = x + NAME_X;
        int beside = room - NAME_X;
        var origin = ClientHerbal.get().grown().get(shown);
        if (name.isVisible())
            graphics.fill(besideX, y + 11, besideX + beside, y + 12, name.isFocused() ? FRONTIER_COLOR : RULE_COLOR);
        else
            text(graphics, HerbalWords.strain(shown), besideX, y + 1, beside, TEXT_COLOR);
        var grower = ClientHerbal.grower(shown);
        var from = origin == null ? Component.translatable(MODID + ".herbal.never_grown") : HerbalWords.origin(origin);
        extractOrigin(graphics, grower == null ? from : Component.translatable(MODID + ".herbal.grown_by", grower, from), besideX, y + 15, beside, mouseX, mouseY);

        y += SKETCH * LARGE + 6;
        if (origin != null && origin.mother() != null)
        {
            link(graphics, origin.mother(), x, y, room, mouseX, mouseY);
            y += GENE_PITCH;
            if (origin.father() != null)
            {
                link(graphics, origin.father(), x, y, room, mouseX, mouseY);
                y += GENE_PITCH;
            }
        }
        graphics.fill(x, y + 1, x + room, y + 2, RULE_COLOR);
        y += 6;

        for (var locus : Locus.values())
        {
            var expressed = shown.expressed(locus);
            var hidden = ClientHerbal.get().hidden(shown, locus, ClientHerbal.seesHidden());
            graphics.text(font, HerbalWords.locus(locus), x, y, READOUT_COLOR, false);
            var gene = HerbalWords.gene(expressed);
            graphics.text(font, gene, x + labels, y, TEXT_COLOR, false);
            int behindX = x + labels + font.width(gene);
            int behindRoom = room - labels - font.width(gene);
            // Only what is known, as at the bench: that a gene may hide one is so of nearly all, and told on hovering it
            if (hidden.gene() == null && hidden.sure())
                text(graphics, Component.literal(" / ?"), behindX, y, behindRoom, ACTIVE_COLOR);
            else if (hidden.gene() == expressed)
                HerbalWords.stud(graphics, behindX + HerbalWords.STUD_GAP, y);
            else if (hidden.gene() != null)
                text(graphics, Component.literal(" / ").append(HerbalWords.gene(hidden.gene())), behindX, y, behindRoom, MUTED_COLOR);
            if (mouseX >= x && mouseX < x + room && mouseY >= y - 1 && mouseY < y + LINE - 1)
            {
                var behind = HerbalWords.hidden(shown, locus);
                ResearchScreen.wrappedTooltip(graphics, font, HerbalWords.lines(Component.translatable(expressed.traitKey()),
                        (behind != null ? behind : Component.translatable(MODID + ".herbal.unknown")).copy().withColor(MUTED_COLOR)), mouseX, mouseY);
            }
            y += LINE;
        }

        // Under all the gardener keeps, where somebody else found room. Where there is none the strain's own row tells it
        noted = null;
        var margin = HerbalWords.margin(shown);
        if (margin == null)
            return;
        y += MARGIN_GAP;
        if (y + font.split(margin, room).size() * LINE <= tablet.y() + tablet.height() - MARGIN_FOOT)
        {
            paragraph(graphics, margin, x, y, room, 0xFF000000 | VoidVoice.COLOR);
            noted = shown;
        }
    }

    /** The turned down corner of a row by which something was written, its right end and top given. */
    private static void dogEar(GuiGraphicsExtractor graphics, int right, int top)
    {
        for (int i = 0; i < DOG_EAR; i++)
            graphics.fill(right - DOG_EAR + i, top + i, right, top + i + 1, 0xFF000000 | VoidVoice.COLOR);
    }

    /** Where a strain came from, in what lines fit beside its sketch, and whole on hovering it if they don't take it all. */
    private void extractOrigin(GuiGraphicsExtractor graphics, Component origin, int x, int y, int room, int mouseX, int mouseY)
    {
        var lines = font.getSplitter().splitLines(origin, room, Style.EMPTY);
        int fitting = Math.min(lines.size(), ORIGIN_LINES);
        for (int i = 0; i < fitting; i++)
        {
            var line = lines.get(i).getString();
            // The last that fits runs on into the next, to be cut with an ellipsis
            if (i == ORIGIN_LINES - 1 && lines.size() > ORIGIN_LINES)
                line += " " + lines.get(i + 1).getString();
            text(graphics, Component.literal(line), x, y + i * font.lineHeight, room, MUTED_COLOR);
        }
        if (lines.size() <= ORIGIN_LINES)
            return;
        if (new Bounds(x, y, room, fitting * font.lineHeight).contains(mouseX, mouseY))
            ResearchScreen.wrappedTooltip(graphics, font, origin, mouseX, mouseY);
    }

    private void extractGene(GuiGraphicsExtractor graphics, Allele shown, int mouseX, int mouseY)
    {
        int x = tablet.x() + PAD;
        int y = tablet.y() + PAD;
        int room = tablet.width() - 2 * PAD;
        var met = ClientHerbal.get().met().get(shown);
        frame(graphics, x, y);
        (met != null ? StrainAtlas.gene(shown) : StrainAtlas.veiled(shown)).blit(graphics, x, y, LARGE, LIT);
        int besideX = x + NAME_X;
        text(graphics, met != null ? HerbalWords.gene(shown) : Component.translatable(MODID + ".herbal.unmet"), besideX, y + 1, room - NAME_X, met != null ? TEXT_COLOR : MUTED_COLOR);
        graphics.text(font, HerbalWords.locus(shown.locus), besideX, y + 13, READOUT_COLOR, false);

        y += SKETCH * LARGE + 8;
        if (met == null)
        {
            paragraph(graphics, HerbalWords.hint(shown), x, y, room, MUTED_COLOR);
            return;
        }
        y = paragraph(graphics, Component.translatable(shown.traitKey()), x, y, room, TEXT_COLOR) + 4;
        var meeter = ClientHerbal.meeter(shown);
        y = paragraph(graphics, meeter == null ? Component.translatable(MODID + ".herbal.met", HerbalWords.origin(met))
                : Component.translatable(MODID + ".herbal.met_by", meeter, HerbalWords.origin(met)), x, y, room, READOUT_COLOR) + 4;
        graphics.fill(x, y, x + room, y + 1, RULE_COLOR);
        y += 5;

        // The strains to breed it from: those showing it, then those known to hide it
        var showing = strains.stream().filter(one -> one.expressed(shown.locus) == shown).toList();
        var hiding = strains.stream().filter(one -> one.expressed(shown.locus) != shown
                && ClientHerbal.get().hidden(one, shown.locus, ClientHerbal.seesHidden()).gene() == shown).toList();
        y = stock(graphics, "shown_by", showing, x, y, room, mouseX, mouseY);
        stock(graphics, "hidden_in", hiding, x, y, room, mouseX, mouseY);
    }

    /** A line of strains' sketches under a heading, as many as one row takes, its last place counting those left over; returns where the next goes. */
    private int stock(GuiGraphicsExtractor graphics, String heading, List<Genome> of, int x, int y, int room, int mouseX, int mouseY)
    {
        if (of.isEmpty() || y + LINE + SKETCH > tablet.y() + tablet.height() - 4)
            return y;
        graphics.text(font, Component.translatable(MODID + ".herbal." + heading), x, y, READOUT_COLOR, false);
        y += LINE;
        int places = room / GENE_PITCH;
        int drawn = of.size() <= places ? of.size() : places - 1;
        if (drawn < of.size())
            graphics.text(font, "+" + (of.size() - drawn), x + drawn * GENE_PITCH + 2, y + 5, MUTED_COLOR, false);
        for (int i = 0; i < drawn; i++)
        {
            var at = new Bounds(x + i * GENE_PITCH, y, SKETCH + 2, SKETCH + 2);
            boolean over = at.contains(mouseX, mouseY);
            graphics.fill(at.x(), at.y(), at.x() + at.width(), at.y() + at.height(), over ? HOVER_COLOR : PLATE_COLOR);
            graphics.outline(at.x(), at.y(), at.width(), at.height(), RULE_COLOR);
            StrainAtlas.strain(of.get(i)).blit(graphics, at.x() + 1, at.y() + 1, 1, LIT);
            links.add(new Link(at, of.get(i)));
            if (over)
                ResearchScreen.wrappedTooltip(graphics, font, HerbalWords.strain(of.get(i)), mouseX, mouseY);
        }
        return y + SKETCH + 6;
    }

    /** A parent's sketch and name on a plate as the list's are, to click for its own page. */
    private void link(GuiGraphicsExtractor graphics, Genome to, int x, int y, int room, int mouseX, int mouseY)
    {
        var at = new Bounds(x, y, room, SKETCH + 2);
        boolean over = at.contains(mouseX, mouseY);
        graphics.fill(x, y, x + room, y + SKETCH + 2, over ? HOVER_COLOR : PLATE_COLOR);
        graphics.outline(x, y, room, SKETCH + 2, RULE_COLOR);
        StrainAtlas.strain(to).blit(graphics, x + 1, y + 1, 1, LIT);
        int textRoom = room - SKETCH - 8;
        text(graphics, HerbalWords.strain(to), x + SKETCH + 5, y + 5, textRoom, over ? TEXT_COLOR : MUTED_COLOR);
        links.add(new Link(at, to));
        if (over && font.width(HerbalWords.strain(to)) > textRoom)
            ResearchScreen.wrappedTooltip(graphics, font, HerbalWords.strain(to), mouseX, mouseY);
    }

    private static void frame(GuiGraphicsExtractor graphics, int x, int y)
    {
        graphics.fill(x - 1, y - 1, x + SKETCH * LARGE + 1, y + SKETCH * LARGE + 1, PLATE_COLOR);
        graphics.outline(x - 2, y - 2, SKETCH * LARGE + 4, SKETCH * LARGE + 4, RULE_COLOR);
    }

    /** Text cut to the room it has, ending on an ellipsis where it was. */
    private void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int room, int color)
    {
        graphics.text(font, CovenantPlate.fit(font, text, room), x, y, color, false);
    }

    private int paragraph(GuiGraphicsExtractor graphics, Component text, int x, int y, int room, int color)
    {
        for (var line : font.split(text, room))
        {
            graphics.text(font, line, x, y, color, false);
            y += LINE;
        }
        return y;
    }

    // Leaving

    @Override
    public void onClose()
    {
        writeName();
        minecraft.gui.setScreen(back);
    }

    @Override
    public void removed()
    {
        super.removed();
        minecraft.getTextureManager().release(SLAB);
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    /** Where things are on the page shown, for game tests. */
    public int[] strainMiddle(Genome of)
    {
        int at = strains.indexOf(of);
        int columnWidth = list.width() / columns();
        return at < 0 ? null : new int[] { list.x() + at % columns() * columnWidth + columnWidth / 2, list.y() + at / columns() * ROW - scroll + ROW / 2 };
    }

    public int[] geneMiddle(Allele of)
    {
        var cell = geneCell(of.locus, ClientHerbal.genes(of.locus).indexOf(of));
        return new int[] { cell.x() + cell.width() / 2, cell.y() + cell.height() / 2 };
    }

    public @Nullable Genome pickedStrain()
    {
        return strain;
    }

    public @Nullable Allele pickedGene()
    {
        return gene;
    }

    /** Whether this place on the screen lies in the list shown. */
    public boolean inList(int[] place)
    {
        return list.contains(place[0], place[1]);
    }

    public int[] tabMiddle(boolean genes)
    {
        return middle(genes ? genesTab : strainsTab);
    }

    /** The harmonies' tab, or null while the page is kept from its reader. */
    public int @Nullable [] harmoniesTabMiddle()
    {
        return harmoniesTab == null ? null : middle(harmoniesTab);
    }

    /** The bowers' tab, or null while the page is kept from its reader. */
    public int @Nullable [] bowersTabMiddle()
    {
        return bowersTab == null ? null : middle(bowersTab);
    }

    private static int[] middle(ResearchButton tab)
    {
        return new int[] { tab.getX() + tab.getWidth() / 2, tab.getY() + tab.getHeight() / 2 };
    }

    public int[] harmonyMiddle(Harmony of)
    {
        return placeMiddle(of.ordinal());
    }

    public int[] bowerMiddle(Bower of)
    {
        return placeMiddle(of.ordinal());
    }

    private int[] placeMiddle(int at)
    {
        int columnWidth = list.width() / columns();
        return new int[] { list.x() + at % columns() * columnWidth + columnWidth / 2, list.y() + at / columns() * ROW - scroll + ROW / 2 };
    }

    public @Nullable Bower pickedBower()
    {
        return bower;
    }

    public @Nullable Harmony pickedHarmony()
    {
        return harmony;
    }

    public int[] nameMiddle()
    {
        return new int[] { name.getX() + name.getWidth() / 2, name.getY() + 4 };
    }
}
