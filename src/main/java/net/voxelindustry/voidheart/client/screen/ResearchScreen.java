package net.voxelindustry.voidheart.client.screen;

import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.content.salt.SaltPatch;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.voxelindustry.voidheart.client.scene.ResearchScenes;
import net.voxelindustry.voidheart.client.AvengingReachTooltip;
import net.voxelindustry.voidheart.client.InsightMemory;
import net.voxelindustry.voidheart.common.content.avengingreach.AvengingReach;
import net.voxelindustry.voidheart.common.content.oil.Brew;
import net.voxelindustry.voidheart.common.content.oil.Clotting;
import net.voxelindustry.voidheart.common.content.oil.Elixirs;
import net.voxelindustry.voidheart.common.content.levitation.LevitationBalance;
import net.voxelindustry.voidheart.common.content.door.RiftKeys;
import net.voxelindustry.voidheart.common.ley.anchor.WroughtAnchorBalance;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.content.oil.OilType;
import net.voxelindustry.voidheart.common.content.oil.SinVessel;
import net.voxelindustry.voidheart.common.content.research.Astra;
import net.voxelindustry.voidheart.common.content.research.AstraBalance;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.GoldenPath;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.KnowledgeMath;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads.Action;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryMenu;
import net.voxelindustry.voidheart.common.content.research.Offering;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.research.ResearchPage;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPatterns;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.joml.Vector2i;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The map is the screen: the eye shows how much is held, the motes around it how many insights, the light what has been reached.
 * Everything more exact waits to be asked for: details beside a selected research, figures on the knowledge card, feed history behind its glyph.
 */
public class ResearchScreen extends AbstractContainerScreen<KnowledgeRepositoryMenu>
{
    public static KnowledgePayloads.Snapshot snapshot = KnowledgePayloads.Snapshot.EMPTY;
    public static Set<Glyph> learnedGlyphs = Set.of();

    private static final String LITANY_ABOUT = "voidheart.page.litany.about";
    private static final String GRAVEN_ABOUT = "voidheart.page.litany.about_graven";
    public static List<RecipeSheet> recipeSheets = List.of();
    public static CovenantPayloads.View covenant = CovenantPayloads.View.NONE;
    /** Whether the screen shows a covenant mate's repository, read but never worked, and how far the reader may see into it. */
    public static KnowledgePayloads.Visit visit = KnowledgePayloads.Visit.NONE;
    /** Pressing a research again within this long after the momentum warning breaks off the running one. */
    private static final long MOMENTUM_WARNING_MILLIS = 5000;
    private @org.jspecify.annotations.Nullable Identifier warnedFor;
    /** A press sent without the warning, waiting to see whether the server refused it for momentum the snapshot did not show yet. */
    private @org.jspecify.annotations.Nullable Identifier pendingToggle;
    private long                                          warnedAt;

    /** What came of the last press on the covenant plate, and when it came back, told on the whisper line for a few seconds. */
    public static CovenantPayloads.@org.jspecify.annotations.Nullable Result covenantResult;
    public static long covenantResultAt;

    static final int KNOWN_RGB    = 0xD6C9F5;
    static final int FRONTIER_RGB = 0x36C5B0;
    static final int ACTIVE_RGB   = 0xF4D670;
    static final int REVEALED_RGB = 0x8E6BE8;
    /** Old gold, darker and duller than the running research's yellow, so the two part by lightness for every eye and the golden path never reads as burning. */
    static final int GOLDEN_RGB   = 0xAB9E61;
    static final int GOLDEN_COLOR = 0xFF000000 | GOLDEN_RGB;

    public static final int KNOWN_COLOR    = 0xFF000000 | KNOWN_RGB;
    // A little toward mint, so it stays apart from the text around it where red and green blur
    static final int FRONTIER_COLOR = 0xFF7AF3BB;
    public static final int ACTIVE_COLOR   = 0xFF000000 | ACTIVE_RGB;
    public static final int TEXT_COLOR     = 0xFFEDE6FF;
    public static final int MUTED_COLOR    = 0xFFA899BC;
    public static final int LACK_COLOR     = 0xFFEF8A98;
    /** The warning mark of the default font (assets/minecraft/font/default.json), set before what is written in LACK_COLOR so a shortfall still reads without its red. */
    static final String WARN_MARK   = "\uE10A ";
    static final int    WARN_DASH     = 4;
    static final int    WARN_DASH_GAP = 2;
    /** A base price that what the constellation already knows has lowered, struck through beside the price. */
    private static final int STRUCK_PRICE_COLOR = 0xA899BC;
    static final int LID_COLOR      = 0xFF8E6BE8;
    static final int LID_LOW_COLOR  = 0xFF4A3860;

    static final int         RULE_COLOR     = 0xFF4A3860;
    static final int         BAR_BACK_COLOR = 0xFF08050C;
    private static final int TABLET_COLOR   = 0xF40B0810;
    private static final int SPENT_SHADE    = 0xB0100A18;
    /** Feeds after which an item gives nothing, past which its count falls back as it recovers. */
    private static final double SPENT_AFTER = 7;
    static final int         READOUT_COLOR  = 0xFF8A7A99;
    private static final int GLYPH_DIM      = 0x58040208;
    private static final int WHISPER_BACK   = 0xA0050308;

    private static final int RIM_MIN       = 20;
    private static final int RIM_MAX       = 40;
    private static final int PAD           = 8;
    private static final int LINE          = 10;
    private static final int BUTTON_H      = 18;
    private static final int FED_PITCH     = 18;
    private static final int FED_COLUMNS   = 6;
    private static final int FED_ROWS      = 5;
    private static final int DETAIL_MIN    = 136;
    private static final int DETAIL_MAX    = 190;
    private static final int DETAIL_GAP    = 18;
    /** How far a tablet kept clear of an astra stands from its research, past the node and the brackets round it. */
    private static final int ASTRA_DETAIL_GAP = 28;
    /** How wide the tablet may grow, a step at a time, when its text would otherwise run past the bottom of the window. */
    private static final int DETAIL_WIDE   = 320;
    private static final int DETAIL_STEP   = 24;
    /** How far one notch of the wheel scrolls a tablet still too tall once it is as wide as it may be, and its scroll bar. */
    private static final int DETAIL_SCROLL = LINE * 2;
    static final int         SCROLL_BAR_W  = 2;
    /** A cursor position off every screen, for what lies under the card. */
    private static final int NOWHERE       = -10000;
    private static final int GLYPH_SIZE    = 16;
    private static final int CARD_MIN      = 118;
    private static final int CARD_ROW      = 11;
    private static final int READOUT_HOVER = 3;
    private static final int CARD_HEADER   = 15;
    private static final int PARCHMENT_U   = 92;
    private static final int PARCHMENT_V   = 96;
    private static final int PARCHMENT_W   = 10;
    private static final int PARCHMENT_H   = 11;
    private static final int PARCHMENT_GAP = 3;
    private static final int PARCHMENT_DIM = 0xFFB4ABBE;
    private static final int GROOVE        = 5;
    private static final int TOOLTIP_GAP   = 7;
    private static final int TOOLTIP_EDGE  = 4;
    static final int         TOOLTIP_WRAP  = 200;
    private static final int UNLOCK_ROW    = 17;
    private static final int UNLOCK_PITCH  = 18;
    private static final int UNLOCK_HEAD   = 13;
    private static final int UNLOCK_GAP    = 4;
    private static final int UNLOCK_HOVER  = 0x40;

    private static final double EMPTY_WARNING_SECONDS = 60;

    private static final long LEARNED_MILLIS = 7000;
    private static final long COVENANT_RESULT_MILLIS = 4500;
    private static final long FADE_MILLIS    = 1200;
    private static final long CARD_GROW      = 230;
    private static final long CARD_SHRINK    = 110;
    private static final float CARD_FROM     = 0.35F;
    private static final long FLIGHT_MILLIS  = 850;
    // How far a flight between the lantern and an astra bends aside, and when another astra stands on its way
    private static final int  FLIGHT_BOW      = 18;
    private static final int  FLIGHT_BOW_WIDE = 27;
    /** How long an insight fed to an astra takes to fly from the lantern to it. */
    private static final long ASTRA_FLIGHT_MILLIS = 480;
    /** How long after one insight of a handful the next leaves. */
    private static final long ASTRA_FLIGHT_STAGGER = 45;
    /** The most insights of one press drawn flying, so a whole breakthrough's worth is over as soon as a handful. */
    private static final int ASTRA_FLIGHTS_SHOWN = 12;
    /** How many flights long one is kept, past its end so that its trail lands too. */
    private static final float ASTRA_FLIGHT_KEPT = 1.2F;
    /** How far along its flight each mote of the trail follows the one before. */
    private static final float ASTRA_TRAIL_SPACING = 0.05F;
    /** How far ahead the tooltip looks for when the next breakthrough is made, in seconds. */
    private static final double ASTRA_LOOKAHEAD = 3600;
    private static final int  FLIGHT_TRAIL   = 5;

    private static final Identifier VOID_A = Identifier.fromNamespaceAndPath(MODID, "dynamic/research_void");
    private static final Identifier VOID_B = Identifier.fromNamespaceAndPath(MODID, "dynamic/research_void_previous");
    private static final Identifier SLAB   = Identifier.fromNamespaceAndPath(MODID, "dynamic/research_slab");
    /** How far the cursor moves on the bare map before a press pans rather than lets go of the selection. */
    private static final int        PAN_SLOP = 3;
    /** How far one notch of the wheel pans the map. */
    private static final int        PAN_STEP = 24;
    /** How far the crown in the star has formed before anything on its face is finished. */
    private static final float      CROWN_START = 0.4F;
    /** How long the map takes to come up out of the dark after turning over to another face. */
    private static final long       TURN_MILLIS = 650;

    enum NodeState
    {
        HIDDEN,
        UNKNOWN,
        REVEALED,
        ACTIVE,
        DONE
    }

    private record Line(FormattedCharSequence text, int color)
    {
    }

    /** @param optional dropped, last first, when the card would otherwise rise past the top of the window */
    private record CardRow(Component label, String value, int valueColor, boolean optional)
    {
        CardRow
        {
            if (valueColor == LACK_COLOR)
                value = WARN_MARK + value;
        }

        CardRow(Component label, String value, int valueColor)
        {
            this(label, value, valueColor, false);
        }
    }

    private record Unlock(Identifier item, ItemStack stack, Component name, Bounds bounds, boolean named, GivenKind kind, boolean taken, boolean unfound)
    {
    }

    private enum GivenKind
    {
        ITEM,
        LITANY,
        /** The rites a research teaches that change what is laid on the altar, named by the research's id. */
        RITES,
        /** A rune pattern, which has no page: a click pins it. */
        PATTERN
    }

    /** What a research gives that has a page: an item, a litany it teaches, or its rites at the altar. */
    private record Given(Identifier id, ItemStack stack, Component name, GivenKind kind, boolean unfound)
    {
    }

    record Bounds(int x, int y, int width, int height)
    {
        boolean contains(double px, double py)
        {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    private Map<Identifier, Research> tree = Map.of();
    private ResearchMapView           map;
    private ResearchButton            actionButton;
    private ResearchInsightButton     insightButton;
    private List<Identifier>          frontier = List.of();

    /** The face the repository was last turned to, and where each face's map was panned to, kept for the next time the screen opens. */
    private static ResearchPage                    face = ResearchPage.EYE;
    private static final Map<ResearchPage, double[]> PANS = new EnumMap<>(ResearchPage.class);
    /** When the map last turned over to another face, which it comes up out of the dark from; -1 before it ever did. */
    private long                       turnedAt = -1;
    /** Which face each baked dark was painted for, so the old one only fades out over a map of the same face. */
    private final Map<Identifier, ResearchPage> bakedFor = new HashMap<>();

    private Identifier                 voidCurrent = VOID_A;
    private Identifier                 voidPrevious = VOID_B;
    private KnowledgePayloads.Snapshot seen;
    /** Whether the snapshot last seen was a mate's, so the swap between someone's tree and one's own plays none of its changes as news. */
    private boolean                    seenVisiting;
    private Identifier                 selected;
    private Identifier                 lastClicked;
    private Identifier                 learned;
    private Bounds                     detailBounds;
    private Bounds                     fedBounds;
    private Bounds                     cardBounds;
    /** Where the card is drawn this frame, smaller than its bounds while it grows or shrinks; what lies under it takes neither the cursor nor a click. */
    private Bounds                     cardShown;
    private float                      cardOpen;
    /** How far the detail tablet's text is scrolled, for the research it was scrolled on, and how far it can be. */
    private int                        detailScroll;
    private int                        detailScrollMax;
    private Identifier                 detailScrolledFor;
    private long                       cardTickedAt;
    private long                       flightAt = -1;
    /** Insights on their way from the lantern to an astra, each flying from when it was fed. */
    private final List<AstraFlight>    astraFlights   = new ArrayList<>();
    private final AstraOrders          astraOrders    = new AstraOrders();
    /** When each astra last made a breakthrough, was last fed, and the breakthroughs it had made when last drawn, so each new one flares once. */
    private final Map<Constellation, Long>    astraFlaredAt = new HashMap<>();
    private final Map<Constellation, Long>    astraFedAt    = new HashMap<>();
    private final Map<Constellation, Integer> astraMade     = new HashMap<>();

    /** @param home whether it flies back from the astra to the lantern, taken back */
    private record AstraFlight(Constellation constellation, long at, boolean home)
    {
    }
    private boolean                    fedOpen;
    private boolean                    discoveriesOpen;
    private Bounds                     discoveryBounds;
    private int                        discoveryScroll;
    private boolean                    covenantOpen;
    private Bounds                     covenantBounds;
    private int                        covenantShown;
    private final CovenantPlate        covenantPlate = new CovenantPlate();
    private EditBox                    covenantName;
    private long                       learnedAt;
    private long                       snapshotAt;
    private long                       bakedAt;
    private boolean                    hasPrevious;
    private int                        fedScroll;
    private int                        left;
    private int                        right;
    /** Where a press on the bare map started, until it is let go: a press that moves pans the map, and one that does not lets go of the selection. */
    private double                     pressX = Double.NaN;
    private double                     pressY;
    private boolean                    panning;
    private boolean                    crusted;
    private ResearchSceneView          sceneView;
    /** A guide page open over the pages, or null. */
    private @org.jspecify.annotations.Nullable CrystalHabitsGuide guide;
    private final List<Unlock>         unlockSlots = new ArrayList<>();
    private final List<ResearchText.Placed> detailLines = new ArrayList<>();
    private final ArrayDeque<ResearchItemPage> pages = new ArrayDeque<>();

    /** The id of the menu a screen read away from any repository stands on: the player never holds it, so nothing the server sends reaches it. */
    private static final int READING_CONTAINER = Integer.MIN_VALUE;
    /** Read away from any repository: everything is shown as at the repository, but nothing can be studied, revealed or refined. */
    private boolean reading;
    /** What showed before a screen read away from any repository, shown again as it closes. */
    private @org.jspecify.annotations.Nullable Screen parent;
    /** Set as it closes back onto its parent, which was never told it closed and so must not be told now. */
    private boolean returningToParent;
    /** The item whose page a screen read away from any repository opens on, once its tree is known. */
    private @org.jspecify.annotations.Nullable Identifier openingPage;
    /** The research a screen read away from any repository opens on, once its tree is known. */
    private @org.jspecify.annotations.Nullable Identifier openingResearch;
    private @org.jspecify.annotations.Nullable Identifier openingLitany;
    private @org.jspecify.annotations.Nullable Identifier openingGuide;
    private long                       openingSince;
    /** How long a screen read from afar waits for the snapshot to show what it was opened on. */
    private static final long          OPENING_WAIT_MILLIS = 2000;
    private ResearchSearchPlate        search;
    /** What the search's index was read from, so it is read again once either changes. */
    private KnowledgePayloads.Snapshot searchedSnapshot;
    private KnowledgePayloads.Visit    searchedVisit;

    public ResearchScreen(KnowledgeRepositoryMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, 176, 166);
    }

    /**
     * Opens the research away from any repository, over whatever screen is showing, and on an item's page when it has one the player may read. It only
     * reads: closing it shows that screen again. Refused while a stack rides the cursor, so nothing can fall out of a container left open beneath.
     */
    public static boolean read(@org.jspecify.annotations.Nullable Identifier item)
    {
        return openReading(screen -> screen.openingPage = item);
    }

    /**
     * Opens the research away from any repository on a research, shown on the map, if it is in sight.
     */
    public static boolean readResearch(Identifier research)
    {
        return openReading(screen -> screen.openingResearch = research);
    }

    /**
     * Opens the research away from any repository on a litany's page, as the read key does for the litany pinned to the screen.
     */
    public static boolean readLitany(Identifier litany)
    {
        return openReading(screen -> screen.openingLitany = litany);
    }

    /**
     * Opens the research away from any repository on a guide, as the read key does for the guide pinned to the screen.
     */
    public static boolean readGuide(Identifier guide)
    {
        return openReading(screen -> screen.openingGuide = guide);
    }

    /** Opens a screen read away from any repository, told before it is shown what to open on. */
    private static boolean openReading(java.util.function.Consumer<ResearchScreen> opening)
    {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null || !player.containerMenu.getCarried().isEmpty() || minecraft.gui.screen() instanceof ResearchScreen)
            return false;

        // The last repository read may have been a mate's, and the server only says otherwise once it answers
        visit = KnowledgePayloads.Visit.NONE;
        var screen = new ResearchScreen(new KnowledgeRepositoryMenu(READING_CONTAINER, player.getInventory(), player.blockPosition()), player.getInventory(),
                Component.translatable("voidheart.research.reading"));
        screen.reading = true;
        screen.parent = minecraft.gui.screen();
        opening.accept(screen);
        minecraft.gui.setScreen(screen);
        return true;
    }

    /** Whether this screen is read over that one, which stays open beneath it. */
    public boolean readsOver(@org.jspecify.annotations.Nullable Screen screen)
    {
        return reading && screen != null && screen == parent;
    }

    /** Whether this screen was opened away from any repository. */
    public boolean reading()
    {
        return reading;
    }

    /** Neither a mate's repository nor one read from afar can be worked. */
    private boolean mayAct()
    {
        return !reading && !visiting();
    }

    @Override
    protected void init()
    {
        super.init();

        tree = Knowledge.tree(minecraft.level.registryAccess());
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        left = rim;
        right = width - rim;
        // A face that can no longer be turned to, such as the star in a mate's repository who has not opened it, gives way to the eye. The face last turned
        // to is kept, since the tree read may only be a mate's or not yet answered, and the map turns back to it once it can
        map = mapOf(face == ResearchPage.STAR && !starOpen() ? ResearchPage.EYE : face);

        hasPrevious = false;
        bakeSlab();
        bake(voidCurrent);
        rebuildFrontier();
        if (seen == null)
        {
            seen = snapshot;
            // The screen opens before the server's answer, on whatever was read last, a mate's tree perhaps, so its swap to this one plays nothing
            seenVisiting = visiting();
            snapshotAt = Util.getMillis();
        }

        actionButton = addRenderableWidget(new ResearchButton(0, 0, DETAIL_MIN, BUTTON_H, pressed ->
        {
            setFocused(null);
            act();
        }));
        actionButton.visible = false;

        covenantName = addRenderableWidget(new EditBox(font, 0, 0, 100, 12, Component.translatable("voidheart.covenant.name")));
        covenantName.setMaxLength(CovenantBook.MAX_NAME_LENGTH);
        covenantName.setBordered(true);
        covenantName.visible = false;

        insightButton = addRenderableWidget(new ResearchInsightButton((left + right - ResearchInsightButton.WIDTH) / 2, height - PAD - LINE - 3 - ResearchInsightButton.HEIGHT,
                Component.translatable("voidheart.research.craft"),
                () -> snapshot.insights(),
                () -> snapshot.nextInsightCost() > 0 ? (shownKnowledge() + snapshot.insight().progress()) / snapshot.nextInsightCost() : 0,
                () -> snapshot.nextInsightCost() > 0 ? snapshot.insight().progress() / snapshot.nextInsightCost() : 0,
                () -> KnowledgeMath.affordableInsights(shownKnowledge(), snapshot.remainingInsightCost(), snapshot.nextInsightCost(), snapshot.insightIncrement(),
                        ResearchInsightButton.DASHES_MAX),
                pressed ->
                {
                    setFocused(null);
                    refine();
                }));

        search = new ResearchSearchPlate(font, this::searchIndex, new ResearchSearchPlate.Look()
        {
            @Override
            public void icon(GuiGraphicsExtractor graphics, ResearchSearch.Entry entry, int x, int y)
            {
                searchIcon(graphics, entry, x, y);
            }

            @Override
            public int nameColor(ResearchSearch.Entry entry)
            {
                return searchColor(entry);
            }
        }, this::openFound);
        search.place((left + right) / 2);
        addRenderableWidget(search.field);
        searchedSnapshot = snapshot;
        searchedVisit = visit;

        openingSince = Util.getMillis();
        open();
    }

    /**
     * Opens what a screen read from afar was opened on, once the snapshot shows it: a research just finished away from the repository is only known
     * once the server answers the opening, so it waits for a moment before giving up.
     */
    private void open()
    {
        if (openingResearch == null && openingPage == null && openingLitany == null && openingGuide == null)
            return;
        // The guide opens once the research it belongs to is in sight
        if (openingGuide != null)
        {
            var owner = ResearchGuides.ownerOf(openingGuide).filter(tree::containsKey);
            if (owner.isPresent() && stateOf(owner.get(), tree.get(owner.get())) != NodeState.HIDDEN)
            {
                openGuide(openingGuide);
                openingGuide = null;
            }
        }
        // Its page opens once the research teaching it is in sight
        if (openingLitany != null)
        {
            var litany = openingLitany;
            var owner = teacherOf(litany);
            if (owner.isPresent() && stateOf(owner.get(), tree.get(owner.get())) != NodeState.HIDDEN)
            {
                openLitanyPage(litany);
                openingLitany = null;
            }
        }
        if (openingResearch != null && tree.containsKey(openingResearch) && stateOf(openingResearch, tree.get(openingResearch)) != NodeState.HIDDEN)
        {
            showOnMap(openingResearch);
            openingResearch = null;
        }
        if (openingPage != null)
        {
            switch (ReadingDestination.of(openingPage, tree, recipeSheets, id -> stateOf(id, tree.get(id)) == NodeState.HIDDEN))
            {
                case ReadingDestination.Page page ->
                {
                    openPage(page.item());
                    openingPage = null;
                }
                case ReadingDestination.OnMap onMap ->
                {
                    showOnMap(onMap.research());
                    openingPage = null;
                }
                case ReadingDestination.None none ->
                {
                }
            }
        }
        if (Util.getMillis() - openingSince > OPENING_WAIT_MILLIS)
        {
            openingResearch = null;
            openingPage = null;
            openingLitany = null;
            openingGuide = null;
        }
    }

    @Override
    public void added()
    {
        super.added();
        if (reading && ClientPlayNetworking.canSend(KnowledgePayloads.Reading.TYPE))
            ClientPlayNetworking.send(new KnowledgePayloads.Reading(true));
    }

    @Override
    public void onClose()
    {
        if (!reading)
        {
            super.onClose();
            return;
        }
        // No container was opened on the server, and one left open beneath, a chest's, must stay open
        returningToParent = true;
        minecraft.gui.setScreen(parent);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput input)
    {
        // A click out on the map would be sent as one in the container, which a screen read from afar has none of
        if (!reading)
            super.slotClicked(slot, slotId, buttonNum, input);
    }

    private long seed()
    {
        return minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits();
    }

    /** Bakes the slab, crusted with flesh once Maw has come all the way through. */
    private void bakeSlab()
    {
        crusted = map.mawStage() == MawFlesh.STAGES - 1;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height - ResearchMapView.INSIGHT_TOP, crusted, seed());
    }

    private void bake(Identifier target)
    {
        var depths = map.depths();
        ResearchVoid.bakeDepths(minecraft, target, depths.minX(), depths.minY(), depths.width(), depths.height(), map.lights(), seed(), map.tone());
        bakedFor.put(target, map.page());
    }

    private ResearchMapView mapOf(ResearchPage page)
    {
        var pan = PANS.getOrDefault(page, new double[2]);
        return new ResearchMapView(font, tree, page, left, right, height, seed(), pan[0], pan[1]);
    }

    /** Whether the star's face can be turned to: whatever stands over the eye is finished, in the tree shown. */
    public boolean starOpen()
    {
        var thresholds = ResearchPage.thresholds(tree);
        return !thresholds.isEmpty() && thresholds.entrySet().stream().allMatch(entry -> stateOf(entry.getKey(), entry.getValue()) == NodeState.DONE);
    }

    /** The face a research is found on. */
    private ResearchPage faceOf(Identifier research)
    {
        var found = tree.get(research);
        return found == null ? ResearchPage.EYE : found.page().face();
    }

    /** Whether a research can be shown, turning the map over to its face first when it lies on the other one. */
    private boolean bringFace(Identifier research)
    {
        var target = faceOf(research);
        if (target == map.page())
            return true;
        if (target == ResearchPage.STAR && !starOpen())
            return false;
        turnTo(target, false);
        return true;
    }

    /**
     * Turns the map over onto another face: the eye's islands or the star's. What was chosen on the other face is let go, and the new face comes up out of
     * the dark, its own dark painted afresh.
     *
     * @param looked whether the player turned it, by looking into the eye or away from the star, which plays its sound
     */
    private void turnTo(ResearchPage page, boolean looked)
    {
        if (page == map.page())
            return;
        rememberPan();
        face = page;
        map = mapOf(page);
        hasPrevious = false;
        bake(voidCurrent);
        bakeSlab();
        if (selected != null && !map.shows(selected))
            selected = null;
        lastClicked = null;
        fedOpen = false;
        discoveriesOpen = false;
        turnedAt = Util.getMillis();
        map.startle(turnedAt);
        rebuildFrontier();
        if (looked)
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(page == ResearchPage.STAR ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.SCULK_CLICKING,
                    page == ResearchPage.STAR ? 0.6F : 1.4F));
    }

    /** How far the crown in the star has formed: a little from the start, the rest as the star's face is finished. */
    private float crownFormed()
    {
        var star = ResearchPage.laidOut(tree, ResearchPage.STAR);
        long done = star.keySet().stream().filter(snapshot.completed()::contains).count();
        return CROWN_START + (1 - CROWN_START) * (star.isEmpty() ? 0 : done / (float) star.size());
    }

    private void send(Action.Kind kind, Identifier research)
    {
        // Someone else's repository, or one away from here, is only read: the server would refuse anyway
        if (mayAct())
            ClientPlayNetworking.send(new Action(kind, Optional.ofNullable(research)));
    }

    static boolean visiting()
    {
        return visit.visiting();
    }

    /** Whether a mate's research lies past what the reader knows, so it shows only as a dark shape. */
    static boolean veiled(Identifier id)
    {
        return visit.visiting() && visit.veiled().contains(id);
    }

    static NodeState stateOf(Identifier id, Research research)
    {
        if (visit.visiting() && !visit.reach().contains(id))
            return NodeState.HIDDEN;
        return ownState(id, research);
    }

    /** How a research stands in the reader's own tree, as their snapshot tells it. */
    private static NodeState ownState(Identifier id, Research research)
    {
        if (snapshot.completed().contains(id))
            return NodeState.DONE;
        if (snapshot.active().filter(id::equals).isPresent())
            return NodeState.ACTIVE;
        if (snapshot.revealed().contains(id))
            return NodeState.REVEALED;
        if (research.isDiscoverable(snapshot.completed(), snapshot.blueprints(), snapshot.noticed()))
            return NodeState.UNKNOWN;
        return NodeState.HIDDEN;
    }

    /**
     * A research out of reach that still shows as a shadow: in sight but waiting for something found below, or a beacon on the way down. Never in a mate's
     * repository, which shows only as far as the reader reaches.
     */
    static boolean shadowed(Identifier id, Research research, Map<Identifier, Research> tree)
    {
        if (visit.visiting() || stateOf(id, research) != NodeState.HIDDEN)
            return false;
        return research.isInSight(snapshot.completed(), snapshot.blueprints()) && !research.cluesFound(snapshot.noticed())
               || GoldenPath.beaconShown(id, tree, snapshot.completed());
    }

    /**
     * Whether an unread research is still shown by name: a step of the golden path, which the whisper names anyway, or one that was shown as a shadow,
     * so finding what it waited on never makes it show less.
     */
    static boolean named(Research research)
    {
        return research.guide().isGolden() || research.guide().beacon() || !research.guide().clues().isEmpty();
    }

    /** Whether a shadow waits on something found below, rather than standing as a beacon not yet in reach. */
    static boolean waitsOnClue(Research research)
    {
        return research.isInSight(snapshot.completed(), snapshot.blueprints()) && !research.cluesFound(snapshot.noticed());
    }

    static boolean canReveal(Research research, Map<Identifier, Research> tree)
    {
        return affords(research, tree) && lackingOfferings(research).isEmpty();
    }

    /** Whether what revealing it costs is held: insights, or on the star's face its constellation's breakthroughs. */
    static boolean affords(Research research, Map<Identifier, Research> tree)
    {
        if (research.revealedByBreakthroughs())
            return snapshot.astra(research.constellation().id()).held() >= breakthroughPrice(research, tree);
        return snapshot.insights() >= snapshot.insightPrice(research, tree);
    }

    private static int breakthroughPrice(Research research, Map<Identifier, Research> tree)
    {
        var id = tree.entrySet().stream().filter(entry -> entry.getValue() == research).map(Map.Entry::getKey).findFirst();
        return id.map(found -> snapshot.breakthroughPrice(found, research)).orElse(research.breakthroughCost());
    }

    /** The astra of a constellation as it stands now: as the server last told it, played forward since. */
    private Astra astraNow(Constellation constellation)
    {
        return snapshot.astra(constellation.id()).advance(secondsSinceSnapshot());
    }

    /** What the map draws of each astra: as it stands now, its flare and feed, and how it answers the cursor. */
    private ResearchMapView.AstraShown astraShown(Constellation constellation, Constellation hovered)
    {
        long now = Util.getMillis();
        long flared = astraFlaredAt.getOrDefault(constellation, -1L);
        long fed = astraFedAt.getOrDefault(constellation, -1L);
        boolean canFeed = mayAct() && snapshot.insights() > 0;
        int bracket = 0;
        if (constellation == hovered)
            bracket = canFeed ? FRONTIER_COLOR : LACK_COLOR;
        else if (spentBy(constellation))
            bracket = canReveal(tree.get(selected), tree) ? FRONTIER_COLOR : LACK_COLOR;
        return new ResearchMapView.AstraShown(astraNow(constellation), flared < 0 ? -1 : now - flared, fed < 0 ? -1 : now - fed, bracket, canFeed);
    }

    /** Whether the cursor is on the plate revealing a research of the star's face paid in this constellation's breakthroughs. */
    private boolean spentBy(Constellation constellation)
    {
        if (selected == null || !actionButton.visible || !actionButton.isHovered())
            return false;
        var research = tree.get(selected);
        return research != null && research.revealedByBreakthroughs() && research.constellation() == constellation && stateOf(selected, research) == NodeState.UNKNOWN;
    }

    /** Each breakthrough made since the astras were last drawn flares once, as it is made on the client's own clock. */
    private void watchAstras()
    {
        for (var constellation : map.astras())
        {
            int made = astraNow(constellation).made();
            var seenMade = astraMade.get(constellation);
            if (seenMade != null && made > seenMade && !visiting())
            {
                astraFlaredAt.put(constellation, Util.getMillis());
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.5F, 0.9F));
            }
            astraMade.put(constellation, seenMade == null ? made : Math.max(seenMade, made));
        }
    }

    /** The astra under the cursor, when nothing lies over it. */
    private Optional<Constellation> hoveredAstra(double mouseX, double mouseY)
    {
        if (modal() || overTablet(mouseX, mouseY) || underCard(mouseX, mouseY) || overInsightButton(mouseX, mouseY))
            return Optional.empty();
        return map.astraAt(mouseX, mouseY);
    }

    /** The insights held, less those sent to an astra and not yet counted by the server. */
    public int insightsLeft()
    {
        return snapshot.insights() - astraOrders.feeding();
    }

    /** The server has dealt with one press feeding or taking back insights, and the snapshot before this shows it. */
    public void astraAnswered(KnowledgePayloads.AstraAnswered answer)
    {
        astraOrders.answered(answer.constellation(), answer.count(), answer.kind() == Action.Kind.WITHDRAW_ASTRA);
    }

    /**
     * Feeds an astra a handful of insights, or with shift all its next breakthrough lacks, flying to it from the lantern. A press stops at that breakthrough's
     * price, and once it is paid the next feeds a handful toward the one after. Refused with nothing to feed.
     */
    private void feedAstra(Constellation constellation)
    {
        if (!mayAct())
        {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F));
            return;
        }
        int lacking = astraNow(constellation).lacking() - astraOrders.feeding(constellation.id());
        int asked = lacking <= 0 ? AstraBalance.PRESS_FEED : minecraft.hasShiftDown() ? lacking : Math.min(lacking, AstraBalance.PRESS_FEED);
        int times = Math.min(asked, insightsLeft());
        if (times <= 0)
        {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F));
            return;
        }
        orderAstra(constellation, times, false);
        astraFedAt.put(constellation, Util.getMillis() + ASTRA_FLIGHT_MILLIS);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F + minecraft.level.getRandom().nextFloat() * 0.4F, 0.8F));
    }

    /** Takes back a handful of the insights waiting on an astra's orbit, or all of them with shift, flying home to the lantern. Refused with none waiting. */
    private void withdrawAstra(Constellation constellation)
    {
        if (!mayAct())
        {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F));
            return;
        }
        int waiting = astraNow(constellation).waiting() - astraOrders.withdrawing(constellation.id());
        int times = minecraft.hasShiftDown() ? waiting : Math.min(waiting, AstraBalance.PRESS_FEED);
        if (times <= 0)
        {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F));
            return;
        }
        orderAstra(constellation, times, true);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_STEP, 0.8F, 0.8F));
    }

    /** Sends insights to an astra or calls them home in one press, drawn as no more than a handful leaving one after another. */
    private void orderAstra(Constellation constellation, int insights, boolean home)
    {
        ClientPlayNetworking.send(new Action(home ? Action.Kind.WITHDRAW_ASTRA : Action.Kind.FEED_ASTRA, Optional.of(constellation.id()), false, insights));
        astraOrders.sent(constellation.id(), insights, home);
        long now = Util.getMillis();
        for (int i = 0; i < Math.min(insights, ASTRA_FLIGHTS_SHOWN); i++)
            astraFlights.add(new AstraFlight(constellation, now + i * ASTRA_FLIGHT_STAGGER, home));
    }

    /** Insights flying from the lantern to the astra they were fed to, along the same curve as one flying to the eye. */
    private void extractAstraFlights(GuiGraphicsExtractor graphics)
    {
        long now = Util.getMillis();
        astraFlights.removeIf(flight -> now - flight.at() > ASTRA_FLIGHT_MILLIS * ASTRA_FLIGHT_KEPT);
        for (var flight : astraFlights)
        {
            var target = map.astraCenter(flight.constellation());
            if (target.isEmpty())
                continue;
            float t = (now - flight.at()) / (float) ASTRA_FLIGHT_MILLIS;
            float bow = flightBow(flight.constellation(), target.get());
            for (int trail = 0; trail < FLIGHT_TRAIL; trail++)
            {
                float at = t - trail * ASTRA_TRAIL_SPACING;
                if (at <= 0 || at >= 1)
                    continue;
                float eased = flight.home() ? 1 - at * at * (3 - 2 * at) : at * at * (3 - 2 * at);
                float sway = (float) Math.sin(at * Math.PI) * bow;
                int x = (int) (insightButton.lanternX() + (target.get()[0] - insightButton.lanternX()) * eased + sway);
                int y = (int) (insightButton.lanternY() + (target.get()[1] - insightButton.lanternY()) * eased);
                int size = trail == 0 ? 3 : 2;
                graphics.fill(x, y, x + size, y + size, ARGB.color(240 - trail * 44, FRONTIER_RGB));
            }
        }
    }

    /** How far a flight between the lantern and an astra bends aside: wide of any other astra on its way, which would look fed by it. */
    private float flightBow(Constellation constellation, int[] target)
    {
        for (var other : map.astras())
        {
            var center = map.astraCenter(other);
            if (other == constellation || center.isEmpty() || center.get()[1] <= target[1] || center.get()[1] >= insightButton.lanternY())
                continue;
            float along = (insightButton.lanternY() - center.get()[1]) / (float) (insightButton.lanternY() - target[1]);
            float aside = insightButton.lanternX() + (target[0] - insightButton.lanternX()) * along - center.get()[0];
            if (Math.abs(aside) < AstraView.REACH + FLIGHT_BOW)
                return aside < 0 ? -FLIGHT_BOW_WIDE : FLIGHT_BOW_WIDE;
        }
        return FLIGHT_BOW;
    }

    /**
     * What the cursor on an astra tells: when its next breakthrough comes, or what it still needs, then what a press does about it. What it was fed, how far
     * it is, how it burns and what it holds are left to its look.
     */
    private List<Component> astraTooltip(Constellation constellation)
    {
        var astra = astraNow(constellation);
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("voidheart.research.astra", Component.translatable(constellation.nameKey())).withColor(0xFF000000 | ConstellationLook.of(constellation).rgb()));

        int lacking = astra.lacking();
        int insights = snapshot.insights();
        if (lacking == 0)
        {
            double wait = secondsToNextBreakthrough(astra);
            if (Double.isFinite(wait))
                lines.add(Component.translatable("voidheart.research.astra.ready", duration(wait)).withColor(ACTIVE_COLOR));
        }
        else
        {
            var needs = Component.translatable(lacking == 1 ? "voidheart.research.astra.needs_one" : "voidheart.research.astra.needs", lacking);
            lines.add(!mayAct() ? needs.withColor(MUTED_COLOR) : insights > 0 ? needs.withColor(FRONTIER_COLOR) : warned(needs));
            // The one time its burn weighs on the choice: fed before it cools, it works faster than it looks to
            if (!astra.working() && astra.burn() != Astra.Burn.COLD)
                lines.add(Component.translatable("voidheart.research.astra.still_hot").withColor(MUTED_COLOR));
            lines.add(astraHint(lacking, insights).withColor(READOUT_COLOR));
        }
        if (mayAct() && astra.waiting() > 0)
            lines.add(Component.translatable(astra.waiting() > AstraBalance.PRESS_FEED ? "voidheart.research.astra.take_back_all" : "voidheart.research.astra.take_back",
                    Math.min(astra.waiting(), AstraBalance.PRESS_FEED)).withColor(READOUT_COLOR));
        return lines;
    }

    /** How to give an astra what it needs, naming only the presses that would do something of their own now. */
    private MutableComponent astraHint(int lacking, int insights)
    {
        if (visiting())
            return Component.translatable("voidheart.research.astra.at_owner");
        if (!mayAct())
            return Component.translatable("voidheart.research.astra.at_repository");
        if (insights <= 0)
            return Component.translatable("voidheart.research.astra.craft");
        int toNext = Math.min(lacking, insights);
        if (toNext > AstraBalance.PRESS_FEED)
            return Component.translatable("voidheart.research.astra.key_all", AstraBalance.PRESS_FEED, toNext);
        return Component.translatable("voidheart.research.astra.key", toNext);
    }

    /**
     * Held beside the astra on the side away from the middle of the map rather than at the cursor, where it would cover the jewels and the name it is there
     * to explain; on the other side when there is no room.
     */
    private void extractAstraTooltip(GuiGraphicsExtractor graphics, Constellation constellation, int mouseX, int mouseY)
    {
        var center = map.astraCenter(constellation).orElse(new int[] { mouseX, mouseY });
        boolean outRight = center[0] >= (left + right) / 2;
        int reach = AstraView.REACH + TOOLTIP_GAP + 6;
        graphics.setTooltipForNextFrame(font, wrapped(font, astraTooltip(constellation)), Optional.empty(), (screenWidth, screenHeight, x, y, tooltipWidth, tooltipHeight) ->
        {
            int rightOf = center[0] + reach;
            int leftOf = center[0] - reach - tooltipWidth;
            boolean fitsRight = rightOf + tooltipWidth <= screenWidth - TOOLTIP_EDGE;
            boolean fitsLeft = leftOf >= TOOLTIP_EDGE;
            int tx = outRight ? fitsRight || !fitsLeft ? rightOf : leftOf : fitsLeft || !fitsRight ? leftOf : rightOf;
            int highest = ResearchSearchPlate.BOTTOM + TOOLTIP_EDGE;
            int ty = Math.clamp(center[1] - tooltipHeight / 2, highest, Math.max(highest, screenHeight - tooltipHeight - TOOLTIP_EDGE));
            return new Vector2i(Math.clamp(tx, TOOLTIP_EDGE, Math.max(TOOLTIP_EDGE, screenWidth - tooltipWidth - TOOLTIP_EDGE)), ty);
        }, mouseX, mouseY, false, null);
    }

    /** Seconds until the astra makes its next breakthrough from what it was fed, played forward as the server will. */
    private static double secondsToNextBreakthrough(Astra astra)
    {
        int made = astra.made();
        double seconds = 0;
        var ahead = astra;
        while (seconds < ASTRA_LOOKAHEAD && ahead.working())
        {
            ahead = ahead.advance(1);
            seconds += 1;
            if (ahead.made() > made)
                return seconds;
        }
        return Double.POSITIVE_INFINITY;
    }

    /** The offerings revealing it asks that the player does not carry yet. */
    static List<Offering> lackingOfferings(Research research)
    {
        if (research.offerings().isEmpty())
            return List.of();
        var player = Minecraft.getInstance().player;
        if (player == null)
            return research.offerings();
        return Offering.lacking(research.offerings(), item -> Offering.held(player.getInventory(), item));
    }

    /**
     * What changed since the last frame gets its moment, and the light is redrawn once the tree has grown.
     */
    private void syncSnapshot()
    {
        if (snapshot == seen)
            return;

        var before = seen;
        seen = snapshot;
        snapshotAt = Util.getMillis();
        if (pendingToggle != null)
        {
            if (snapshot.active().equals(before.active()) && before.active().filter(id -> !snapshot.completed().contains(id)).isPresent()
                && snapshot.upgrades().pace().momentum() > 0)
            {
                warnedFor = pendingToggle;
                warnedAt = Util.getMillis();
            }
            pendingToggle = null;
        }
        boolean quiet = visiting() || seenVisiting;
        seenVisiting = visiting();
        // A face that can no longer be turned to gives way to the eye, as a mate's tree swaps in for one's own, without forgetting the face last turned to,
        // which the map turns back to once the tree read can show it again
        if (map.page() == ResearchPage.STAR && !starOpen())
        {
            var kept = face;
            turnTo(ResearchPage.EYE, false);
            face = kept;
        }
        else if (face == ResearchPage.STAR && map.page() == ResearchPage.EYE && starOpen())
            turnTo(ResearchPage.STAR, false);
        if (quiet)
        {
            rebuildFrontier();
            swapVoids();
            return;
        }

        if (before.nextInsightCost() > 0 && snapshot.nextInsightCost() > before.nextInsightCost())
            onInsightCrafted();

        boolean grew = false;
        for (var id : snapshot.revealed())
        {
            if (!before.revealed().contains(id) && !before.completed().contains(id) && tree.containsKey(id))
            {
                map.bloom(id, false);
                choose(id);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SCULK_CLICKING, 1.4F));
                grew = true;
            }
        }
        for (var id : snapshot.completed())
        {
            if (!before.completed().contains(id) && tree.containsKey(id))
            {
                map.bloom(id, true);
                learned = id;
                learnedAt = snapshotAt;
                grew = true;
            }
        }

        if (!before.completed().equals(snapshot.completed()) && !pages.isEmpty())
            rebuildPages();

        // A blueprint learned elsewhere brings its research into sight, and so does a clue found below
        if (!snapshot.blueprints().containsAll(before.blueprints()) || !before.blueprints().containsAll(snapshot.blueprints()))
            grew = true;
        if (!before.noticed().containsAll(snapshot.noticed()))
            grew = true;

        if (grew)
        {
            tree.forEach((id, research) ->
            {
                if (stateOf(id, research) == NodeState.UNKNOWN && !research.isDiscoverable(before.completed(), before.blueprints(), before.noticed()))
                    map.appear(id);
            });
            map.refit();
            swapVoids();
            if (crusted != (map.mawStage() == MawFlesh.STAGES - 1))
                bakeSlab();
        }
        rebuildFrontier();
    }

    private void onInsightCrafted()
    {
        flightAt = snapshotAt;
        insightButton.crafted();
        map.startle(snapshotAt + FLIGHT_MILLIS);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8F));
    }

    /**
     * The new light goes into the other texture, and the old one stays around to fade out over it.
     */
    private void swapVoids()
    {
        var fresh = voidPrevious;
        voidPrevious = voidCurrent;
        voidCurrent = fresh;
        bake(voidCurrent);
        hasPrevious = true;
        bakedAt = snapshotAt;
    }

    private void rebuildFrontier()
    {
        frontier = tree.entrySet().stream()
                .filter(entry -> map.shows(entry.getKey()))
                .filter(entry -> stateOf(entry.getKey(), entry.getValue()) == NodeState.REVEALED || stateOf(entry.getKey(), entry.getValue()) == NodeState.UNKNOWN)
                .sorted(Comparator.<Map.Entry<Identifier, Research>>comparingInt(entry -> stateOf(entry.getKey(), entry.getValue()) == NodeState.REVEALED ? 0 : 1)
                        .thenComparingDouble(entry -> -snapshot.progress().getOrDefault(entry.getKey(), 0D) / snapshot.knowledgeCost(entry.getKey(), entry.getValue()))
                        .thenComparingInt(entry -> snapshot.insightPrice(entry.getValue(), tree))
                        .thenComparing(entry -> entry.getKey().toString()))
                .map(Map.Entry::getKey)
                .toList();

        if (selected != null && (!tree.containsKey(selected) || stateOf(selected, tree.get(selected)) == NodeState.HIDDEN || !map.shows(selected)))
            selected = null;
    }

    private double secondsSinceSnapshot()
    {
        return Math.min(1.5, (Util.getMillis() - snapshotAt) / 1000D);
    }

    private Optional<Research> activeResearch()
    {
        return snapshot.active().map(tree::get);
    }

    private double knowledgeChange()
    {
        var research = activeResearch();
        return research.isPresent() && !tooStrained(research.get()) ? -research.get().knowledgePerSecond() : snapshot.rate();
    }

    /** Whether a research weighs more than the player and their proxies bear, which stops it from starting or keeps it waiting. */
    private boolean tooStrained(Research research)
    {
        return research.strain() > snapshot.upgrades().bearable();
    }

    private boolean strained()
    {
        return activeResearch().filter(this::tooStrained).isPresent();
    }

    private boolean starving()
    {
        return activeResearch().isPresent() && !strained() && knowledgeChange() < 0 && shownKnowledge() <= 0.01;
    }

    private double shownKnowledge()
    {
        return Math.clamp(snapshot.knowledge() + knowledgeChange() * secondsSinceSnapshot(), 0, Math.max(snapshot.cap(), snapshot.knowledge()));
    }

    private double shownProgress(Identifier id, Research research)
    {
        double progress = snapshot.progress().getOrDefault(id, 0D);
        if (snapshot.active().filter(id::equals).isEmpty() || tooStrained(research))
            return progress;
        return Math.min(snapshot.knowledgeCost(id, research), progress + advancing(research) * secondsSinceSnapshot());
    }

    /** How fast the running research advances: its burn and what gathers, or only what gathers once the store is dry, sped by momentum. */
    private double advancing(Research research)
    {
        return (starving() ? snapshot.rate() : research.speed(snapshot.rate())) * snapshot.upgrades().pace().momentumFactor();
    }

    private double secondsToFinish(Identifier id, Research research)
    {
        if (tooStrained(research))
            return Double.POSITIVE_INFINITY;
        // Momentum speeds progress without drawing more from the store, so the research runs as if it had that much less left
        double momentum = snapshot.active().filter(id::equals).isPresent() ? snapshot.upgrades().pace().momentumFactor() : 1;
        return KnowledgeMath.secondsToFinish(shownKnowledge(), snapshot.rate(), (snapshot.knowledgeCost(id, research) - shownProgress(id, research)) / momentum,
                research.speed(snapshot.rate()));
    }

    /** Whether pressing pours into the next insight: when what is held pays it off, or when it asks more than the repository could ever hold. */
    private boolean canRefine()
    {
        return snapshot.nextInsightCost() > 0 && (paysOff() || pouringInParts());
    }

    private boolean paysOff()
    {
        return shownKnowledge() >= snapshot.remainingInsightCost();
    }

    private boolean pouringInParts()
    {
        return snapshot.remainingInsightCost() > snapshot.cap() && shownKnowledge() > 0;
    }

    /** A whole number, shortened to thousands from 10 000 and to millions from 10 000 000. Shortened, it is rounded down so it never shows more than there is. */
    static String wholeNumber(double value)
    {
        return compact(value, false);
    }

    /** A price, shortened as {@link #wholeNumber} but rounded up, so it never shows less than must be paid. */
    static String priceNumber(double value)
    {
        return compact(Math.ceil(value), true);
    }

    private static String compact(double value, boolean up)
    {
        double size = Math.abs(value);
        if (size >= 10_000_000)
            return shortened(value, 1_000_000, up) + "M";
        if (size >= 10_000)
            return shortened(value, 1_000, up) + "K";
        return String.format(Locale.ROOT, "%.0f", value);
    }

    /** In units of {@code unit}: one decimal below 100, none above, dropping a trailing ".0". Worked in whole numbers so no rounding error crosses a step. */
    private static String shortened(double value, long unit, boolean up)
    {
        long whole = (long) (up ? Math.ceil(value) : Math.floor(value));
        long tenths = up ? Math.ceilDiv(whole, unit / 10) : Math.floorDiv(whole, unit / 10);
        if (Math.abs(tenths) >= 1000)
            return Long.toString(up ? Math.ceilDiv(whole, unit) : Math.floorDiv(whole, unit));
        return tenths % 10 == 0 ? Long.toString(tenths / 10) : (tenths / 10) + "." + Math.abs(tenths % 10);
    }

    static String duration(double seconds)
    {
        long whole = (long) Math.ceil(seconds);
        if (whole < 60)
            return whole + "s";
        if (whole < 3600)
            return String.format("%dm %02ds", whole / 60, whole % 60);
        return String.format("%dh %02dm", whole / 3600, whole / 60 % 60);
    }

    private static Component insightCount(int count)
    {
        return Component.translatable(count == 1 ? "voidheart.research.insight_one" : "voidheart.research.insight_many", count);
    }

    /** What is held against the price, the held count in red since it falls short: "3 of 7 insights". */
    private static Component heldOf(int held, int base, int price)
    {
        return Component.translatable("voidheart.research.held_of", Component.literal(String.valueOf(held)).withColor(LACK_COLOR), priced(base, price));
    }

    /** The price, after the base price struck through when what the constellation already knows lowered it. */
    private static Component priced(int base, int price)
    {
        if (price >= base)
            return insightCount(price);
        return Component.empty()
                .append(Component.literal(String.valueOf(base)).withStyle(style -> style.withStrikethrough(true).withColor(STRUCK_PRICE_COLOR)))
                .append(" ")
                .append(insightCount(price));
    }

    /** Whether the cursor is on an eye that can be looked into, or a star that can be looked away from, with nothing over it. */
    private boolean eyeHovered(double mouseX, double mouseY)
    {
        return !modal() && starOpen() && map.overEye(mouseX, mouseY) && !overTablet(mouseX, mouseY) && !underCard(mouseX, mouseY);
    }

    /** Just after turning over, the hole is still dark, and the new face comes up out of it. */
    private void extractTurn(GuiGraphicsExtractor graphics)
    {
        if (turnedAt < 0)
            return;
        float t = (Util.getMillis() - turnedAt) / (float) TURN_MILLIS;
        if (t >= 1)
            return;
        graphics.fill(left, 0, right, height, ARGB.color((int) (255 * (1 - t) * (1 - t)), map.tone().deep()));
    }

    static void tablet(GuiGraphicsExtractor graphics, Bounds bounds)
    {
        graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), TABLET_COLOR);
        graphics.outline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), RULE_COLOR);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        syncSnapshot();
        open();

        map.extractDepths(graphics, voidCurrent, 0xFFFFFFFF);
        if (hasPrevious && bakedFor.get(voidPrevious) != map.page())
            hasPrevious = false;
        if (hasPrevious)
        {
            float fade = (Util.getMillis() - bakedAt) / (float) FADE_MILLIS;
            if (fade < 1)
                map.extractDepths(graphics, voidPrevious, ARGB.white(1 - fade));
            else
                hasPrevious = false;
        }

        float fullness = snapshot.cap() > 0 ? (float) Math.min(1, shownKnowledge() / snapshot.cap()) : 0;
        watchAstras();
        var astraHovered = hoveredAstra(mouseX, mouseY).orElse(null);
        map.extract(graphics, mouseX, mouseY, voidCurrent, height, fullness, !starving(), canRefine(), selected, modal() ? null : hoveredNode(mouseX, mouseY),
                starOpen(), eyeHovered(mouseX, mouseY), crownFormed(), constellation -> astraShown(constellation, astraHovered));
        extractTurn(graphics);
        // The card is drawn over all of this, after the widgets, so what it covers is not lit by a cursor that is on the card
        if (underCard(mouseX, mouseY))
        {
            mouseX = NOWHERE;
            mouseY = NOWHERE;
        }
        // The slab lies over the map, so what is panned past the hole's torn edge goes under the stone
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);

        insightButton.active = canRefine();
        insightButton.visible = !modal() && mayAct();

        extractFlight(graphics);
        extractAstraFlights(graphics);
        extractReadout(graphics, mouseX, mouseY);
        if (!modal())
            extractWhisper(graphics);
        extractFedGlyph(graphics, mouseX, mouseY);
        extractDiscoveryGlyph(graphics, mouseX, mouseY);
        extractCovenantGlyph(graphics, mouseX, mouseY);
        extractPinnedGlyph(graphics, mouseX, mouseY);
        extractDetail(graphics, mouseX, mouseY);
        extractFed(graphics);
        extractDiscoveries(graphics);
        extractCovenant(graphics, mouseX, mouseY);
        if (snapshot != searchedSnapshot || visit != searchedVisit)
        {
            searchedSnapshot = snapshot;
            searchedVisit = visit;
            search.forget();
        }
        search.field.visible = !modal();
        if (!modal())
            search.extract(graphics, mouseX, mouseY);

        int windowBottom = insightButton.getY() + ResearchInsightButton.HEIGHT;
        if (sceneView != null)
            sceneView.extract(graphics, mouseX, mouseY, width, height, left, right, windowBottom);
        else if (guide != null)
            guide.extract(graphics, mouseX, mouseY, width, left, right, windowBottom);
        else if (!pages.isEmpty())
            extractPage(graphics, mouseX, mouseY, windowBottom);
    }

    /**
     * The knowledge card stands over everything else on the map, the plates beneath it included, so it is drawn once they are.
     */
    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        extractCard(graphics, mouseX, mouseY);
    }

    private boolean modal()
    {
        return sceneView != null || guide != null || !pages.isEmpty();
    }

    private void extractPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int windowBottom)
    {
        var scene = sceneOfPage();
        var at = pages.peek().extract(graphics, mouseX, mouseY, width, left, right, windowBottom, scene.isPresent());
        if (scene.isEmpty())
            return;

        actionButton.setX(at.x());
        actionButton.setY(at.y());
        actionButton.setWidth(at.width());
        actionButton.visible = true;
        actionButton.active = true;
        actionButton.setMessage(Component.translatable("voidheart.research.see_scene"));
    }

    /**
     * A page offers its scene once the research that scene belongs to is done.
     */
    private Optional<Identifier> sceneOfPage()
    {
        if (!pages.peek().isItem())
            return Optional.empty();
        return ResearchScenes.forItem(pages.peek().item()).filter(snapshot.completed()::contains);
    }

    private Optional<Identifier> ownerOf(Identifier item)
    {
        return ReadingDestination.owner(item, tree, this::isHidden);
    }

    /** The research a litany's page belongs to. */
    private Optional<Identifier> teacherOf(Identifier litany)
    {
        return ReadingDestination.firstInSight(tree, research -> research.litanies().contains(litany), this::isHidden);
    }

    private boolean isHidden(Identifier research)
    {
        return stateOf(research, tree.get(research)) == NodeState.HIDDEN;
    }

    /**
     * Where reading an item leads, for the reader's own tree whatever repository was read last. Nothing when no world is loaded.
     */
    public static ReadingDestination destinationOf(Identifier item)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return ReadingDestination.NONE;
        var tree = Knowledge.tree(level.registryAccess());
        return ReadingDestination.of(item, tree, recipeSheets, id -> ownState(id, tree.get(id)) == NodeState.HIDDEN);
    }

    private boolean hasPage(Identifier item)
    {
        return ownerOf(item).filter(owner -> stateOf(owner, tree.get(owner)) != NodeState.HIDDEN).isPresent();
    }

    private Component described(String key)
    {
        return ResearchText.of(key, new ResearchText.Knowing(tree, id -> stateOf(id, tree.get(id)), item -> foundInWorld(item) ? Optional.empty() : ownerOf(item), ResearchScreen::textValue));
    }

    private static String textValue(String name)
    {
        var columns = snapshot.columns();
        return switch (name)
        {
            case "column_radius" -> wholeNumber(columns.radius());
            case "column_capacity" -> wholeNumber(columns.capacity());
            case "column_count" -> wholeNumber(columns.counted());
            case "column_limit" -> columns.limited() ? wholeNumber(columns.limit()) : wholeNumber(columns.count());
            case "column_total" -> wholeNumber(columns.total());
            case "recording_side" -> wholeNumber(net.voxelindustry.voidheart.common.content.recollection.BuildRecording.MAX_SIDE);
            case "press_amount" -> wholeNumber(net.voxelindustry.voidheart.common.energy.pearl.CoalescingPress.AMOUNT);
            case "plinth_held" -> wholeNumber(net.voxelindustry.voidheart.common.content.coalescence.CoalescingPlinthTile.HELD);
            case "boundless_limit" -> wholeNumber(columns.boundlessLimit());
            case "searing_charges" -> wholeNumber(OilType.SEARING.charges());
            case "concussive_charges" -> wholeNumber(OilType.CONCUSSIVE.charges());
            case "arcane_charges" -> wholeNumber(OilType.ARCANE.charges());
            case "rooting_charges" -> wholeNumber(OilType.ROOTING.charges());
            case "barbed_charges" -> wholeNumber(OilType.BARBED.charges());
            case "lulling_charges" -> wholeNumber(OilType.LULLING.charges());
            case "kernacian_charges" -> wholeNumber(OilType.KERNACIAN.charges());
            case "construct_percent" -> wholeNumber(Math.round(OilCoating.CONSTRUCT_BONUS * 100));
            case "arrows_per_flask" -> wholeNumber(OilCoating.ARROWS_PER_FLASK);
            case "belt_flight_cost" -> wholeNumber(LevitationBalance.FLIGHT_COST);
            case "wing_flight_cost" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.LEVITATION_DRAIN);
            case "anchor_hold_cost" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.ANCHOR_HOLD_DRAIN);
            case "guard_heart_cost" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.GUARD_DRAIN_PER_POINT * 2);
            case "plating_hearts" -> String.format(Locale.ROOT, "%.1f", net.voxelindustry.voidheart.common.content.armor.ArmorBalance.PLATING_THRESHOLD / 2);
            case "plating_heart_cost" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.PLATING_DRAIN_PER_POINT * 2);
            case "arc_cost" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.ARC_DRAIN);
            case "arc_reach" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.ARC_REACH);
            case "arc_leap" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.ARC_LEAP);
            case "arc_targets" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.ARC_TARGETS);
            case "pylon_radius" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.WALKING_PYLON_RADIUS);
            case "pylon_cost" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.WALKING_PYLON_DRAIN);
            case "intake_rate" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.INTAKE_PER_TICK);
            case "intake_depth" -> wholeNumber(1 + net.voxelindustry.voidheart.common.content.armor.ArmorBalance.INTAKE_DEPTH_BONUS);
            case "intake_limit" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.INTAKE_LIMIT);
            case "rune_mount_drain" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.RUNE_DRAIN_PER_CHARGE);
            case "assault_discount" -> wholeNumber(Math.round(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.ASSAULT_DISCOUNT * 100));
            case "assault_windup" -> wholeNumber(net.voxelindustry.voidheart.common.content.armor.ArmorBalance.ASSAULT_WINDUP);
            case "anchor_line_reach" -> wholeNumber(WroughtAnchorBalance.LINE_REACH);
            case "rift_key_cooldown" -> wholeNumber(RiftKeys.COOLDOWN_TICKS / 20D);
            case "hatch_minutes" -> wholeNumber(net.voxelindustry.voidheart.common.content.underway.HatchBalance.CHARGE_TICKS / 1200D);
            case "hatch_reach" -> wholeNumber(net.voxelindustry.voidheart.common.content.underway.HatchBalance.PLAYER_RANGE);
            case "shield_panes" -> wholeNumber(net.voxelindustry.voidheart.common.content.underway.KeyDefence.PANES);
            case "shield_lull" -> wholeNumber(net.voxelindustry.voidheart.common.content.underway.HatchBalance.SHIELD_LULL_TICKS / 20D);
            case "key_hits" -> wholeNumber(net.voxelindustry.voidheart.common.content.underway.HatchBalance.KEY_HITS);
            case "pour_reach" -> wholeNumber(SuperfluidBalance.REACH);
            case "pour_minutes" -> wholeNumber(SuperfluidBalance.SHARD_UNITS / (double) SuperfluidBalance.POUR_PER_TICK / 1200D);
            case "ring_shards" -> wholeNumber(SuperfluidBalance.RING_SHARDS);
            case "pearl_rings" -> wholeNumber(SuperfluidBalance.RINGS);
            case "tesseract_shards" -> wholeNumber(SuperfluidBalance.TESSERACT_CAPACITY / (double) SuperfluidBalance.SHARD_UNITS);
            case "anchor_trip_base" -> wholeNumber(WroughtAnchorBalance.TRAVEL_BASE);
            case "anchor_trip_per_block" -> wholeNumber(WroughtAnchorBalance.TRAVEL_PER_BLOCK);
            case "belt_fall_percent" -> wholeNumber(Math.round((1 - LevitationBalance.FALL_DAMAGE_KEPT) * 100));
            case "rubrum_percent" -> wholeNumber(Math.round((Brew.PROLONGED_SCALE - 1) * 100));
            case "memory_seconds" -> wholeNumber(InsightMemory.MEMORY_MILLIS / 1000D);
            case "copper_percent" -> wholeNumber(Math.round(SinVessel.COVETOUS_COPPER.durationScale() * 100));
            case "coffer_limit" -> wholeNumber(net.voxelindustry.voidheart.common.content.hoard.HoardBalance.COFFERS);
            case "coffer_limit_wide" -> wholeNumber(net.voxelindustry.voidheart.common.content.hoard.HoardBalance.WIDE_COFFERS);
            case "salt_cells" -> wholeNumber(SaltPatch.CELLS_PER_SALT);
            case "salt_size" -> wholeNumber(SaltPatch.MAX_SIZE);
            case "ember_minutes" -> wholeNumber(Elixirs.EMBER_DRAUGHT_TICKS / 1200D);
            case "stillwater_minutes" -> wholeNumber(Elixirs.STILLWATER_TICKS / 1200D);
            case "bulwark_seconds" -> wholeNumber(Elixirs.BULWARK_TICKS / 20D);
            case "bulwark_health" -> wholeNumber(4 * (Elixirs.BULWARK_AMPLIFIER + 1));
            case "clotting_minutes" -> wholeNumber(Clotting.DRAUGHT_TICKS / 1200D);
            case "clotting_percent" -> wholeNumber(Math.round(Clotting.SHARE[0] * 100));
            case "clotting_seconds" -> wholeNumber(Clotting.FLOW_TICKS / 20D);
            case "insight_minutes" -> wholeNumber(Elixirs.INSIGHT_TICKS / 1200D);
            case "clarity_minutes" -> wholeNumber(Elixirs.CLARITY_TICKS / 1200D);
            case "cogitant_count" -> wholeNumber(snapshot.upgrades().countedCogitants());
            case "cogitant_limit" -> wholeNumber(snapshot.upgrades().cogitantLimit());
            case "cogitant_rate" -> String.format(Locale.ROOT, "%.2f", snapshot.upgrades().cogitantRate());
            case "tolerance" -> wholeNumber(snapshot.upgrades().tolerance());
            case "proxy_strain" -> wholeNumber(snapshot.upgrades().proxyStrain());
            case "proxy_count" -> wholeNumber(snapshot.upgrades().proxies());
            case "proxy_limit" -> wholeNumber(snapshot.upgrades().proxyLimit());
            case "proxy_insights" -> new java.text.DecimalFormat("0.#", java.text.DecimalFormatSymbols.getInstance(Locale.ROOT)).format(snapshot.upgrades().proxyInsightsPerHour());
            default -> name;
        };
    }

    /** Something found only below that the player has never held. */
    private static boolean notYetFound(Identifier item)
    {
        return BuiltInRegistries.ITEM.getValue(item).builtInRegistryHolder().is(VoidHeartTags.FOUND_BELOW) && !snapshot.noticed().contains(item);
    }

    private static boolean foundInWorld(Identifier item)
    {
        return BuiltInRegistries.ITEM.getValue(item).builtInRegistryHolder().is(VoidHeartTags.FOUND_IN_WORLD);
    }

    private Optional<Constellation> concealedIn(Identifier item)
    {
        if (foundInWorld(item))
            return Optional.empty();
        return ownerOf(item).filter(owner -> stateOf(owner, tree.get(owner)) == NodeState.HIDDEN).map(owner -> tree.get(owner).constellation());
    }

    /** Whether a constellation is named on the map: while reading a mate's repository, only once one of its researches is within reach. */
    private boolean constellationShown(Constellation constellation)
    {
        return !visiting() || tree.entrySet().stream().anyMatch(entry -> entry.getValue().constellation() == constellation && stateOf(entry.getKey(), entry.getValue()) != NodeState.HIDDEN);
    }

    private void follow(ResearchText.Link link)
    {
        switch (link.kind())
        {
            case ITEM ->
            {
                // The guide names the page it was opened over too, which it only closes back onto rather than opening twice
                boolean under = guide != null && !pages.isEmpty() && link.id().equals(pages.peek().item());
                guide = null;
                if (!under)
                    openPage(link.id());
            }
            case GUIDE -> openGuide(link.id());
            case RESEARCH -> showOnMap(link.id());
        }
    }

    /**
     * A guide page, opened over whatever page it was named from, and closed back onto it.
     */
    private void openGuide(Identifier id)
    {
        if (!id.equals(ResearchGuides.CRYSTAL_HABITS) || !tree.containsKey(net.voxelindustry.voidheart.common.content.crystal.CradleResearch.CRYSTAL_CRADLE))
            return;
        var knowing = new ResearchText.Knowing(tree, found -> stateOf(found, tree.get(found)), item -> foundInWorld(item) ? Optional.empty() : ownerOf(item), ResearchScreen::textValue);
        guide = new CrystalHabitsGuide(font, tree, found -> stateOf(found, tree.get(found)), this::concealedIn, this::constellationShown, knowing);
        // As a mate's page, the card shows the chart as the reader knows it, so it only pins once the cradle is within the reader's own reach
        guide.pinnable(!visiting() || visit.reach().contains(net.voxelindustry.voidheart.common.content.crystal.CradleResearch.CRYSTAL_CRADLE));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1F));
    }

    /**
     * Back to the map, on the research that was named, with the same light it had when it was first found.
     */
    private void showOnMap(Identifier research)
    {
        sceneView = null;
        guide = null;
        pages.clear();
        fedOpen = false;
        discoveriesOpen = false;
        lastClicked = null;
        choose(research);
        map.bloom(research, stateOf(research, tree.get(research)) == NodeState.DONE);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SCULK_CLICKING, 1.4F));
    }

    /**
     * The card a pinned page leaves on the screen, built away from any repository from what the player knows, or nothing if the research has no
     * page for the item now.
     */
    static @org.jspecify.annotations.Nullable ResearchItemPage cardOf(Identifier item)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(destinationOf(item) instanceof ReadingDestination.Page))
            return null;
        var tree = Knowledge.tree(minecraft.level.registryAccess());
        java.util.function.Predicate<Identifier> hidden = id -> ownState(id, tree.get(id)) == NodeState.HIDDEN;
        var owner = ReadingDestination.owner(item, tree, hidden);
        if (owner.isEmpty())
            return null;
        java.util.function.Function<Identifier, Optional<Identifier>> ownerOf = id -> foundInWorld(id) ? Optional.empty() : ReadingDestination.owner(id, tree, hidden);
        var knowing = new ResearchText.Knowing(tree, id -> ownState(id, tree.get(id)), ownerOf, ResearchScreen::textValue);
        return new ResearchItemPage(minecraft.font, item, owner.get(), tree.get(owner.get()).constellation(), recipeSheets, snapshot.completed(), id -> false,
                () -> ResearchText.of(ResearchItemPage.pageKey(item), knowing),
                id -> ownerOf.apply(id).filter(found -> ownState(found, tree.get(found)) == NodeState.HIDDEN).map(found -> tree.get(found).constellation()),
                constellation -> true, ResearchScreen::notYetFound);
    }

    /** Whether the research a guide belongs to is in the reader's own sight, so a pinned guide shows nothing of one still hidden from them. */
    static boolean guideInSight(Identifier guide)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return false;
        var tree = Knowledge.tree(level.registryAccess());
        return ResearchGuides.ownerOf(guide).filter(tree::containsKey).filter(owner -> ownState(owner, tree.get(owner)) != NodeState.HIDDEN).isPresent();
    }

    /**
     * The card the pinned Chart of Habits leaves on the screen, built away from any repository from what the reader knows, or nothing while its research
     * is hidden from them.
     */
    static HabitsCard.@org.jspecify.annotations.Nullable Model habitsCardOf()
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !guideInSight(ResearchGuides.CRYSTAL_HABITS))
            return null;
        var tree = Knowledge.tree(minecraft.level.registryAccess());
        java.util.function.Function<Identifier, Optional<Identifier>> ownerOf = id -> foundInWorld(id) ? Optional.empty()
                : ReadingDestination.owner(id, tree, found -> ownState(found, tree.get(found)) == NodeState.HIDDEN);
        var knowing = new ResearchText.Knowing(tree, id -> ownState(id, tree.get(id)), ownerOf, ResearchScreen::textValue);
        java.util.function.Function<net.voxelindustry.voidheart.common.content.crystal.CrystalHabit, @org.jspecify.annotations.Nullable Identifier> research = habit ->
        {
            var found = net.voxelindustry.voidheart.common.content.crystal.CradleResearch.researchFor(habit);
            return found != null && tree.containsKey(found) ? found : null;
        };
        return HabitsCard.of(habit -> research.apply(habit) != null && ownState(research.apply(habit), tree.get(research.apply(habit))) != NodeState.HIDDEN,
                habit -> research.apply(habit) == null ? null : tree.get(research.apply(habit)).constellation(),
                kind -> ownerOf.apply(BuiltInRegistries.ITEM.getKey(net.voxelindustry.voidheart.common.content.crystal.CrystalBundles.shard(kind)))
                        .filter(found -> ownState(found, tree.get(found)) == NodeState.HIDDEN).map(found -> tree.get(found).constellation()).orElse(null),
                habit -> ResearchText.mention(research.apply(habit), knowing));
    }

    /** Whether a research is in the reader's own sight, so what is pinned of it shows nothing of one still hidden from them. */
    static boolean researchInSight(Identifier research)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return false;
        var tree = Knowledge.tree(level.registryAccess());
        return tree.containsKey(research) && ownState(research, tree.get(research)) != NodeState.HIDDEN;
    }

    /** Whether the reader can grave a glyph, learned from a carving or from a research they finished. */
    static boolean knowsGlyph(Glyph glyph)
    {
        if (learnedGlyphs.contains(glyph))
            return true;
        var level = Minecraft.getInstance().level;
        if (level == null)
            return false;
        var tree = Knowledge.tree(level.registryAccess());
        return snapshot.completed().stream().map(tree::get).anyMatch(research -> research != null && research.glyphs().contains(glyph));
    }

    /** Whether the reader finished a research. */
    static boolean researchDone(Identifier research)
    {
        var tree = Knowledge.tree(Minecraft.getInstance().level.registryAccess());
        return tree.containsKey(research) && ownState(research, tree.get(research)) == NodeState.DONE;
    }

    /** Whether a research teaching the litany is in the reader's own sight, so a pinned litany shows nothing of one still hidden from them. */
    static boolean litanyInSight(Identifier litany)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return false;
        var tree = Knowledge.tree(level.registryAccess());
        return tree.entrySet().stream().anyMatch(entry -> entry.getValue().litanies().contains(litany) && ownState(entry.getKey(), entry.getValue()) != NodeState.HIDDEN);
    }

    private void openPage(Identifier item)
    {
        itemPage(item).ifPresent(page ->
        {
            pages.push(page);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1F));
        });
    }

    private java.util.Optional<ResearchItemPage> itemPage(Identifier item)
    {
        return ownerOf(item).map(owner ->
        {
            var page = new ResearchItemPage(font, item, owner, tree.get(owner).constellation(), recipeSheets, snapshot.completed(), this::hasPage,
                    () -> described(ResearchItemPage.pageKey(item)), this::concealedIn, this::constellationShown, ResearchScreen::notYetFound);
            // A mate's page pins too, though the card shows it as the reader knows it, not as it was read, so only one within the reader's own reach.
            // The snapshot is the mate's while visiting, so the reach the server sent stands in for the reader's tree
            page.pinnable(!visiting() || visit.reach().contains(owner));
            return page;
        });
    }

    /** Open pages built before a research finished, rebuilt in place so their recipes show, the order of the stack kept. */
    private void rebuildPages()
    {
        var rebuilt = new ArrayDeque<ResearchItemPage>();
        for (var it = pages.descendingIterator(); it.hasNext(); )
        {
            var page = it.next();
            rebuilt.push(page.isLitany() ? page : page.isRites() ? ritesPage(page.item()).orElse(page) : itemPage(page.item()).orElse(page));
        }
        pages.clear();
        pages.addAll(rebuilt);
    }

    /**
     * The page of a research's rites that change what is laid on the altar: how each is laid out, once the research is done.
     */
    private void openRitesPage(Identifier research)
    {
        ritesPage(research).ifPresent(page ->
        {
            pages.push(page);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1F));
        });
    }

    private Optional<ResearchItemPage> ritesPage(Identifier id)
    {
        var research = tree.get(id);
        if (research == null)
            return Optional.empty();
        var rites = RecipeSheet.ritesOf(recipeSheets, id, research.recipes());
        if (rites.isEmpty())
            return Optional.empty();
        return Optional.of(ResearchItemPage.rites(font, id, Component.translatable(Research.nameKey(id)), new ItemStack(BuiltInRegistries.ITEM.getValue(research.icon())),
                research.constellation(), rites, snapshot.completed().contains(id), () -> described(ritesKey(id)), this::hasPage, this::concealedIn,
                this::constellationShown, ResearchScreen::notYetFound));
    }

    private static String ritesKey(Identifier research)
    {
        return "voidheart.page.rites." + research.getPath();
    }

    /**
     * A litany's page: what litanies are, what this one does, and a slate graved as it is laid out.
     */
    private void openLitanyPage(Identifier litany)
    {
        var owner = teacherOf(litany);
        var shape = minecraft.level.registryAccess().lookup(Litanies.REGISTRY).flatMap(lookup -> lookup.get(ResourceKey.create(Litanies.REGISTRY, litany)));
        if (owner.isEmpty() || shape.isEmpty())
            return;
        var cast = Litanies.castOf(litany);
        var page = ResearchItemPage.litany(font, litany, Litanies.name(litany), tree.get(owner.get()).constellation(), shape.get().value(),
                cast == null ? null : cast.example(), () -> litanyText(litany));
        page.pinnable(!visiting() || visit.reach().contains(owner.get()));
        pages.push(page);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1F));
    }

    /** Pins a rune pattern, or unpins the one pinned. As a mate's page, one only pins once its research is within the reader's own reach. */
    private void pinPattern(Identifier id)
    {
        boolean pinned = PinnedPage.isPatternPinned(id);
        if (pinned)
            PinnedPage.unpin();
        else if (visiting() && ComplexPatterns.byId(id).filter(pattern -> visit.reach().contains(pattern.teacher())).isEmpty())
            return;
        else
            PinnedPage.pinPattern(id);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pinned ? 0.8F : 1.2F));
    }

    private Component litanyText(Identifier litany)
    {
        return described(litanyKey(litany)).copy().append("\n\n").append(described(Litanies.isGraven(litany) ? GRAVEN_ABOUT : LITANY_ABOUT));
    }

    private static String litanyKey(Identifier litany)
    {
        return Litanies.pageKey(litany);
    }

    /**
     * The insight just crafted, rising from the lantern to join the motes around the eye.
     */
    private void extractFlight(GuiGraphicsExtractor graphics)
    {
        if (flightAt < 0)
            return;

        float t = (Util.getMillis() - flightAt) / (float) FLIGHT_MILLIS;
        if (t >= 1.2F)
        {
            flightAt = -1;
            return;
        }

        for (int trail = 0; trail < FLIGHT_TRAIL; trail++)
        {
            float at = t - trail * 0.035F;
            if (at <= 0 || at >= 1)
                continue;

            float eased = at * at * (3 - 2 * at);
            float sway = (float) Math.sin(at * Math.PI) * 26;
            int x = (int) (insightButton.lanternX() + ((left + right) / 2F - insightButton.lanternX()) * eased + sway);
            int y = (int) (insightButton.lanternY() + (map.orbitY() - insightButton.lanternY()) * eased);
            int size = trail == 0 ? 3 : 2;
            graphics.fill(x, y, x + size, y + size, ARGB.color(240 - trail * 44, FRONTIER_RGB));
        }
    }

    private boolean overTablet(double mouseX, double mouseY)
    {
        return detailBounds != null && detailBounds.contains(mouseX, mouseY) || fedOpen && fedBounds != null && fedBounds.contains(mouseX, mouseY)
               || discoveriesOpen && discoveryBounds != null && discoveryBounds.contains(mouseX, mouseY)
               || covenantOpen && covenantBounds != null && covenantBounds.contains(mouseX, mouseY)
               || !modal() && search.covers(mouseX, mouseY);
    }

    private Identifier hoveredNode(int mouseX, int mouseY)
    {
        return overTablet(mouseX, mouseY) || underCard(mouseX, mouseY) || overInsightButton(mouseX, mouseY) ? null : map.nodeAt(mouseX, mouseY).orElse(null);
    }

    /** The insight button lies over the map, so a research panned under it never takes its clicks or its hover. */
    private boolean overInsightButton(double mouseX, double mouseY)
    {
        // Greyed out, it still covers what lies under it and shows why it can't be pressed
        return insightButton.visible && mouseX >= insightButton.getX() && mouseX < insightButton.getX() + insightButton.getWidth()
               && mouseY >= insightButton.getY() && mouseY < insightButton.getY() + insightButton.getHeight();
    }

    /** Whether the card is over this point, so that nothing beneath it answers the cursor. */
    private boolean underCard(double mouseX, double mouseY)
    {
        return cardShown != null && cardShown.contains(mouseX, mouseY);
    }

    /**
     * The only figures on screen at rest, kept low in a corner and whole so that they do not tick.
     */
    private void extractReadout(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var bounds = readoutBounds();
        boolean lit = bounds.contains(mouseX, mouseY) || cardOpen > 0;
        extractParchment(graphics, bounds.x() + READOUT_HOVER, bounds.y() + 2, lit ? 0xFFFFFFFF : PARCHMENT_DIM);
        graphics.text(font, readoutText(), bounds.x() + READOUT_HOVER + PARCHMENT_W + PARCHMENT_GAP, bounds.y() + READOUT_HOVER, lit ? MUTED_COLOR : READOUT_COLOR, false);
    }

    private static void extractParchment(GuiGraphicsExtractor graphics, int x, int y, int tint)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, x, y, PARCHMENT_U, PARCHMENT_V, PARCHMENT_W, PARCHMENT_H, ResearchMapView.ATLAS, ResearchMapView.ATLAS, tint);
    }

    private String readoutText()
    {
        return wholeNumber(Math.floor(shownKnowledge())) + " / " + wholeNumber(snapshot.cap());
    }

    private Bounds readoutBounds()
    {
        return new Bounds(left + PAD + 3, height - PAD - font.lineHeight - READOUT_HOVER, PARCHMENT_W + PARCHMENT_GAP + font.width(readoutText()) + READOUT_HOVER * 2, font.lineHeight + READOUT_HOVER * 2);
    }

    /**
     * Grows out of the readout while the cursor is on either of them, and shrinks back into it afterwards.
     */
    private void extractCard(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        long now = Util.getMillis();
        boolean wanted = !modal() && (readoutBounds().contains(mouseX, mouseY) || cardOpen > 0.5F && cardBounds != null && cardBounds.contains(mouseX, mouseY));
        float step = (now - cardTickedAt) / (float) (wanted ? CARD_GROW : CARD_SHRINK);
        cardTickedAt = now;
        cardOpen = Math.clamp(cardOpen + (wanted ? step : -step), 0, 1);

        if (cardOpen <= 0 || modal())
        {
            cardOpen = modal() ? 0 : cardOpen;
            cardBounds = null;
            cardShown = null;
            return;
        }

        var title = Component.translatable("voidheart.research.card.title");
        int room = readoutBounds().y() - 2 - PAD;
        var rows = fitting(cardRows(), room);
        // Still too tall for a short window: the figures stand in two columns, split at the groove where it can be
        var columns = cardHeight(rows) > room ? split(rows) : List.of(rows);
        var feed = Component.translatable("voidheart.research.card.feed");
        int widest = rows.stream().filter(row -> row != null).mapToInt(row -> font.width(row.label()) + 10 + font.width(row.value())).max().orElse(0);
        int columnWidth = Math.max(widest, font.width(feed));
        int boxWidth = Math.max(CARD_MIN, Math.max(columnWidth * columns.size() + PAD * 2 * (columns.size() - 1), PARCHMENT_W + PARCHMENT_GAP + font.width(title)) + PAD * 2);
        boxWidth = Math.min(boxWidth, right - left - PAD * 2);
        int boxHeight = columns.stream().mapToInt(this::cardHeight).max().orElse(0);

        var readout = readoutBounds();
        int bottom = readout.y() - 2;
        int x = readout.x();
        cardBounds = new Bounds(x, bottom - boxHeight, boxWidth, boxHeight);

        float eased = 1 - (1 - cardOpen) * (1 - cardOpen) * (1 - cardOpen);
        float scale = CARD_FROM + (1 - CARD_FROM) * eased;
        int shownHeight = Math.round(boxHeight * scale);
        cardShown = new Bounds(x, bottom - shownHeight, Math.round(boxWidth * scale), shownHeight);

        var pose = graphics.pose();
        pose.pushMatrix();
        if (cardOpen < 1)
        {
            pose.translate(x, bottom);
            pose.scale(scale);
            pose.translate(-x, -bottom);
        }

        tablet(graphics, cardBounds);
        int top = cardBounds.y() + PAD;
        extractParchment(graphics, x + PAD, top, 0xFFFFFFFF);
        graphics.text(font, title, x + PAD + PARCHMENT_W + PARCHMENT_GAP, top + 2, TEXT_COLOR);
        top += CARD_HEADER;
        int pitch = boxWidth / columns.size();
        int y = top;
        for (int column = 0; column < columns.size(); column++)
        {
            int from = x + PAD + column * pitch;
            int to = from + pitch - PAD * 2;
            y = top;
            for (var row : columns.get(column))
            {
                if (row == null)
                {
                    graphics.fill(from, y + 1, to, y + 2, RULE_COLOR);
                    y += GROOVE;
                    continue;
                }
                graphics.text(font, row.label(), from, y, MUTED_COLOR);
                graphics.text(font, row.value(), to - font.width(row.value()), y, row.valueColor());
                y += CARD_ROW;
            }
        }
        y = cardBounds.y() + boxHeight - PAD - font.lineHeight - GROOVE;
        graphics.fill(x + PAD, y + 1, x + boxWidth - PAD, y + 2, RULE_COLOR);
        graphics.text(font, feed, x + PAD, y + GROOVE, READOUT_COLOR);
        pose.popMatrix();
    }

    /**
     * The figures are what the card is opened for, so they outshine their names, and what needs a response is colored. A null row is a groove between the two groups.
     */
    private List<CardRow> cardRows()
    {
        double knowledge = shownKnowledge();
        double change = knowledgeChange();
        double cost = snapshot.nextInsightCost();

        var rows = new ArrayList<CardRow>();
        rows.add(new CardRow(Component.translatable("voidheart.research.card.gathering"), String.format(Locale.ROOT, "%.2f/s", snapshot.rate()), TEXT_COLOR));
        var pace = snapshot.upgrades().pace();
        if (pace.varietyFactor() > 1)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.variety", pace.variety()), String.format(Locale.ROOT, "×%.2f", pace.varietyFactor()), KNOWN_COLOR, true));
        if (pace.steadyFactor() > 1)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.steady"), String.format(Locale.ROOT, "×%.2f", pace.steadyFactor()), KNOWN_COLOR, true));
        if (pace.outsideFactor() > 1)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.outside"), String.format(Locale.ROOT, "×%.2f", pace.outsideFactor()), KNOWN_COLOR, true));
        if (pace.momentum() > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.momentum"),
                    Component.translatable("voidheart.research.momentum." + Math.min(pace.momentum(), 3)).getString(), GOLDEN_COLOR, true));
        activeResearch().ifPresent(research ->
        {
            rows.add(new CardRow(Component.translatable("voidheart.research.card.burning"), String.format(Locale.ROOT, "%.2f/s", research.knowledgePerSecond()), TEXT_COLOR));
            rows.add(new CardRow(Component.translatable("voidheart.research.card.advancing"), String.format(Locale.ROOT, "%.2f/s", advancing(research)), TEXT_COLOR));
        });
        rows.add(new CardRow(Component.translatable("voidheart.research.card.holds"), wholeNumber(snapshot.cap()), TEXT_COLOR));
        var columnInfo = snapshot.columns();
        rows.add(new CardRow(Component.translatable("voidheart.research.card.columns"), columnInfo.limited() ? columnInfo.counted() + "/" + columnInfo.limit() : wholeNumber(columnInfo.count()),
                columnInfo.count() > columnInfo.limit() ? LACK_COLOR : TEXT_COLOR));
        if (snapshot.columns().boundless() > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.boundless"), wholeNumber(snapshot.columns().boundless()), KNOWN_COLOR));
        var upgrades = snapshot.upgrades();
        if (upgrades.cogitants() > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.cogitants"), upgrades.countedCogitants() + "/" + upgrades.cogitantLimit(),
                    upgrades.cogitants() > upgrades.cogitantLimit() ? LACK_COLOR : TEXT_COLOR));
        if (upgrades.insightsPerHour() > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.proxy_insights"), String.format(Locale.ROOT, "%.1f/h", upgrades.insightsPerHour()), TEXT_COLOR));
        if (upgrades.bearable() > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.bears"), upgrades.proxies() > 0
                    ? Component.translatable("voidheart.research.card.bears_proxies", upgrades.tolerance(), upgrades.proxies() * upgrades.proxyStrain()).getString()
                    : wholeNumber(upgrades.tolerance()), strained() ? LACK_COLOR : TEXT_COLOR));

        if (knowledge >= snapshot.cap() && change >= 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.full"), Component.translatable("voidheart.research.card.full_lost").getString(), LACK_COLOR));
        else if (change > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.full_in"), duration((snapshot.cap() - knowledge) / change), TEXT_COLOR));
        else if (change < 0 && knowledge > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.empty_in"), duration(knowledge / -change), knowledge / -change < EMPTY_WARNING_SECONDS ? LACK_COLOR : TEXT_COLOR));

        rows.add(null);
        double remaining = snapshot.remainingInsightCost();
        rows.add(new CardRow(Component.translatable("voidheart.research.card.next"), nextInsightText(knowledge, remaining, change), knowledge >= remaining ? FRONTIER_COLOR : TEXT_COLOR));
        rows.add(new CardRow(Component.translatable("voidheart.research.card.cost"), priceNumber(cost), TEXT_COLOR));
        if (snapshot.insight().progress() > 0)
            rows.add(new CardRow(Component.translatable("voidheart.research.card.poured"), wholeNumber(Math.floor(snapshot.insight().progress())), KNOWN_COLOR, true));
        rows.add(new CardRow(Component.translatable(upgrades.loom() ? "voidheart.research.card.woven" : "voidheart.research.card.growth"),
                String.format(Locale.ROOT, "+%.1f", snapshot.insightIncrement()), upgrades.loom() ? KNOWN_COLOR : TEXT_COLOR));
        return rows;
    }

    /** Whatever the repository cannot hold distils into the insight, so an insight dearer than the cap still comes in at the rate knowledge gathers. */
    /** Drops the optional rows, last first, until the card fits under the top of the window. */
    private List<CardRow> fitting(List<CardRow> rows, int room)
    {
        var kept = new ArrayList<>(rows);
        for (int index = kept.size() - 1; index >= 0 && cardHeight(kept) > room; index--)
        {
            if (kept.get(index) != null && kept.get(index).optional())
                kept.remove(index);
        }
        return kept;
    }

    /** The rows in two columns, split at the groove between the two groups when that leaves neither more than twice the other, otherwise in half. */
    private static List<List<CardRow>> split(List<CardRow> rows)
    {
        int at = rows.indexOf(null);
        if (at < 0 || at * 2 < rows.size() - at - 1 || (rows.size() - at - 1) * 2 < at)
            at = (rows.size() + 1) / 2;
        var first = new ArrayList<>(rows.subList(0, at));
        var second = new ArrayList<>(rows.subList(at, rows.size()));
        if (!second.isEmpty() && second.getFirst() == null)
            second.removeFirst();
        if (!first.isEmpty() && first.getLast() == null)
            first.removeLast();
        return List.of(first, second);
    }

    private int cardHeight(List<CardRow> rows)
    {
        return PAD * 2 + CARD_HEADER + rows.stream().mapToInt(row -> row == null ? GROOVE : CARD_ROW).sum() + GROOVE + font.lineHeight;
    }

    private String nextInsightText(double knowledge, double remaining, double change)
    {
        if (knowledge >= remaining)
            return Component.translatable("voidheart.research.card.next_now").getString();

        double wait = KnowledgeMath.secondsToReach(knowledge, remaining, change);
        if (Double.isFinite(wait))
            return duration(wait);
        return Component.translatable(activeResearch().isPresent() ? "voidheart.research.card.next_blocked" : "voidheart.research.card.next_stalled").getString();
    }

    /**
     * At most one quiet sentence, about the one thing worth knowing right now.
     */
    /**
     * The next step on the golden path: a place to go once its research is done and it has not been reached, else the next golden research by name when it
     * shows, and only that the way lies deeper while it is still out of sight.
     */
    private Component wayDown()
    {
        var place = GoldenPath.nextPlace(tree, snapshot.completed(), snapshot.discovered());
        if (place.isPresent())
            return Component.translatable("voidheart.research.way_down", Component.translatable(place.get().key()));
        var step = GoldenPath.nextStep(tree, snapshot.completed());
        if (step.isEmpty())
            return null;
        var id = step.get();
        if (stateOf(id, tree.get(id)) != NodeState.HIDDEN || shadowed(id, tree.get(id), tree))
            return Component.translatable("voidheart.research.way_down", Component.translatable(Research.nameKey(id)));
        return Component.translatable("voidheart.research.way_down.deeper");
    }

    private void extractWhisper(GuiGraphicsExtractor graphics)
    {
        Component text = null;
        int color = MUTED_COLOR;

        if (warningMomentum() && snapshot.active().isPresent())
        {
            text = Component.translatable("voidheart.research.momentum.warning");
            color = LACK_COLOR;
        }
        else if (covenantResult != null && Util.getMillis() - covenantResultAt < COVENANT_RESULT_MILLIS)
        {
            text = covenantResultText(covenantResult);
            color = covenantResult.done() ? FRONTIER_COLOR : LACK_COLOR;
        }
        else if (visiting())
        {
            var owner = visit.owner().isEmpty() ? Component.translatable("voidheart.covenant.unknown") : Component.literal(visit.owner());
            text = Component.translatable("voidheart.research.visiting", owner);
            color = KNOWN_COLOR;
        }
        else if (learned != null && Util.getMillis() - learnedAt < LEARNED_MILLIS)
        {
            text = Component.translatable("voidheart.research.learned", Component.translatable(Research.nameKey(learned)));
            color = KNOWN_COLOR;
        }
        else if (strained())
        {
            text = Component.translatable("voidheart.research.whisper.strained");
            color = LACK_COLOR;
        }
        else if (starving())
        {
            text = Component.translatable("voidheart.research.whisper.starving");
            color = LACK_COLOR;
        }
        else if (selected == null && map.page() == ResearchPage.STAR)
        {
            // Here insights become breakthroughs before anything is revealed, so the whisper points at the astras until one can pay
            boolean payable = frontier.stream().anyMatch(id -> stateOf(id, tree.get(id)) == NodeState.UNKNOWN && affords(tree.get(id), tree));
            boolean working = map.astras().stream().anyMatch(constellation -> astraNow(constellation).working());
            if (snapshot.active().isEmpty() && frontier.stream().anyMatch(id -> stateOf(id, tree.get(id)) == NodeState.REVEALED))
                text = Component.translatable("voidheart.research.whisper.begin");
            else if (payable)
                text = Component.translatable("voidheart.research.whisper.read");
            else if (!working && snapshot.insights() > 0 && !map.astras().isEmpty())
                text = Component.translatable("voidheart.research.whisper.astra");
            else if (map.astras().stream().map(this::astraNow).anyMatch(astra -> astra.working() && astra.burn() == Astra.Burn.COLD))
                text = Component.translatable("voidheart.research.whisper.astra_burn");
        }

        if (text == null && selected == null)
        {
            // What breakthroughs reveal is never bought with insights
            int cheapest = frontier.stream().filter(id -> stateOf(id, tree.get(id)) == NodeState.UNKNOWN && !tree.get(id).revealedByBreakthroughs()).mapToInt(id -> snapshot.insightPrice(tree.get(id), tree)).min().orElse(Integer.MAX_VALUE);
            boolean idle = snapshot.active().isEmpty();

            // The golden path lies on the eye's face alone
            var wayDown = idle && map.page() == ResearchPage.EYE ? wayDown() : null;
            if (shownKnowledge() >= snapshot.cap() && knowledgeChange() >= 0 && snapshot.cap() > 0)
                text = Component.translatable("voidheart.research.full");
            else if (idle && frontier.stream().anyMatch(id -> stateOf(id, tree.get(id)) == NodeState.REVEALED))
                text = Component.translatable("voidheart.research.whisper.begin");
            else if (wayDown != null)
            {
                text = wayDown;
                color = GOLDEN_COLOR;
            }
            else if (snapshot.insights() >= cheapest && idle)
                text = Component.translatable("voidheart.research.whisper.read");
            else if (canRefine() && snapshot.insights() < cheapest)
                text = Component.translatable("voidheart.research.whisper.refine");
            else if (snapshot.fed().isEmpty() && snapshot.insights() == 0)
                text = Component.translatable("voidheart.research.feed_hint");
            else if (frontier.isEmpty() && idle)
                text = Component.translatable("voidheart.research.none");
        }

        if (text == null)
            return;

        whisper(graphics, font, marked(text, color), color, (left + right) / 2, height);
    }

    /** What is written in LACK_COLOR carries the warning mark, so it reads as a warning to eyes that can't tell the red from the rest. */
    static Component marked(Component text, int color)
    {
        return color == LACK_COLOR ? warned(text) : text;
    }

    static List<FormattedCharSequence> wrapped(Font font, List<? extends Component> lines)
    {
        var wrapped = new ArrayList<FormattedCharSequence>();
        for (var line : lines)
        {
            var pieces = font.split(line, TOOLTIP_WRAP);
            if (pieces.isEmpty())
                wrapped.add(FormattedCharSequence.EMPTY);
            else
                wrapped.addAll(pieces);
        }
        return wrapped;
    }

    static void wrappedTooltip(GuiGraphicsExtractor graphics, Font font, List<? extends Component> lines, int mouseX, int mouseY)
    {
        graphics.setTooltipForNextFrame(font, wrapped(font, lines), mouseX, mouseY);
    }

    static void wrappedTooltip(GuiGraphicsExtractor graphics, Font font, Component line, int mouseX, int mouseY)
    {
        wrappedTooltip(graphics, font, List.of(line), mouseX, mouseY);
    }

    /** A warning line: the mark, then the text, all in LACK_COLOR. */
    static MutableComponent warned(Component text)
    {
        return Component.literal(WARN_MARK).append(text).withColor(LACK_COLOR);
    }

    /** An outline one pixel wide, dashed like {@link #warnedFill} when it is drawn in LACK_COLOR. */
    static void warnedOutline(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color)
    {
        warnedFill(graphics, x, y, x + width, y + 1, color);
        warnedFill(graphics, x, y + height - 1, x + width, y + height, color);
        warnedFill(graphics, x, y + 1, x + 1, y + height - 1, color);
        warnedFill(graphics, x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /**
     * A filled run of a bar or outline, cut into dashes when it is drawn in LACK_COLOR so it reads as wrong without its red. The dashes run along
     * its longer side, counted from its start, so neighbouring runs of the same outline keep in step.
     */
    static void warnedFill(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color)
    {
        if (color != LACK_COLOR)
        {
            graphics.fill(x0, y0, x1, y1, color);
            return;
        }
        boolean across = x1 - x0 >= y1 - y0;
        int length = across ? x1 - x0 : y1 - y0;
        for (int from = 0; from < length; from += WARN_DASH + WARN_DASH_GAP)
        {
            int to = Math.min(length, from + WARN_DASH);
            if (across)
                graphics.fill(x0 + from, y0, x0 + to, y1, color);
            else
                graphics.fill(x0, y0 + from, x1, y0 + to, color);
        }
    }

    static void whisper(GuiGraphicsExtractor graphics, Font font, Component text, int color, int center, int screenHeight)
    {
        int y = screenHeight - PAD - LINE + 1;
        int half = font.width(text) / 2 + 3;
        graphics.fill(center - half, y - 1, center + half, y + LINE - 1, WHISPER_BACK);
        graphics.centeredText(font, text, center, y, color);
    }

    private Bounds fedGlyph()
    {
        return new Bounds(right - PAD - 6 - GLYPH_SIZE, height - PAD - GLYPH_SIZE, GLYPH_SIZE, GLYPH_SIZE);
    }

    private void extractFedGlyph(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (snapshot.fed().isEmpty())
            return;

        var glyph = fedGlyph();
        graphics.item(new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET), glyph.x(), glyph.y());
        if (!fedOpen && !glyph.contains(mouseX, mouseY))
            graphics.fill(glyph.x(), glyph.y(), glyph.x() + GLYPH_SIZE, glyph.y() + GLYPH_SIZE, GLYPH_DIM);
    }

    /** Left of the fed glyph, where it stays whether or not anything was fed. */
    private Bounds discoveryGlyph()
    {
        return new Bounds(right - PAD - 6 - GLYPH_SIZE * 2 - 4, height - PAD - GLYPH_SIZE, GLYPH_SIZE, GLYPH_SIZE);
    }

    private void extractDiscoveryGlyph(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        // What the owner remembers is theirs; a reader is shown none of it
        if (visiting())
            return;
        var glyph = discoveryGlyph();
        graphics.item(new ItemStack(VoidHeartItems.MEMORIAM_SHARD), glyph.x(), glyph.y());
        if (!discoveriesOpen && !glyph.contains(mouseX, mouseY))
            graphics.fill(glyph.x(), glyph.y(), glyph.x() + GLYPH_SIZE, glyph.y() + GLYPH_SIZE, GLYPH_DIM);
    }

    private void extractDiscoveries(GuiGraphicsExtractor graphics)
    {
        discoveryBounds = null;
        if (!discoveriesOpen)
            return;

        var all = Discoveries.all(minecraft.level.registryAccess());
        int total = DiscoveryPlate.rowCount(font, all, snapshot.discovered());
        int x = right - PAD - DiscoveryPlate.WIDTH;
        // It stands on its glyph, or on the insight lantern where it would reach over it
        boolean overLantern = x < insightButton.getX() + insightButton.getWidth() + 4;
        int bottom = (overLantern ? Math.min(discoveryGlyph().y(), insightButton.getY()) : discoveryGlyph().y()) - 4;
        int shown = Math.min(Math.min(DiscoveryPlate.ROWS, total), DiscoveryPlate.rowsFitting(bottom - 6));
        discoveryScroll = Math.clamp(discoveryScroll, 0, Math.max(0, total - shown));

        int boxHeight = DiscoveryPlate.height(shown);
        discoveryBounds = new Bounds(x, bottom - boxHeight, DiscoveryPlate.WIDTH, boxHeight);
        tablet(graphics, discoveryBounds);
        DiscoveryPlate.extract(graphics, font, discoveryBounds, shown, discoveryScroll, all, snapshot.discovered());
    }

    private static Component covenantResultText(CovenantPayloads.Result result)
    {
        var args = result.args().stream()
                .map(arg -> arg.isEmpty() ? Component.translatable("voidheart.covenant.unknown") : Component.literal(arg))
                .toArray();
        return Component.translatable("voidheart.covenant.result." + result.key(), args);
    }

    /** Left of the discovery glyph: the heart given to the void, which mates share a covenant through. */
    private Bounds covenantGlyph()
    {
        return new Bounds(right - PAD - 6 - GLYPH_SIZE * 3 - 8, height - PAD - GLYPH_SIZE, GLYPH_SIZE, GLYPH_SIZE);
    }

    private void extractCovenantGlyph(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        // The covenant is kept at the repository
        if (reading)
            return;
        var glyph = covenantGlyph();
        graphics.item(new ItemStack(VoidHeartItems.VOID_HEART), glyph.x(), glyph.y());
        if (!covenantOpen && !glyph.contains(mouseX, mouseY))
            graphics.fill(glyph.x(), glyph.y(), glyph.x() + GLYPH_SIZE, glyph.y() + GLYPH_SIZE, GLYPH_DIM);
        // An invitation waiting lights a mark on the glyph, so it is seen without opening the plate
        if (!covenant.received().isEmpty())
            graphics.fill(glyph.x() + GLYPH_SIZE - 4, glyph.y(), glyph.x() + GLYPH_SIZE, glyph.y() + 4, FRONTIER_COLOR);
    }

    /** Left of the covenant glyph: the page pinned to the screen, if any, which a press unpins without finding the page again. */
    private Bounds pinnedGlyph()
    {
        return new Bounds(right - PAD - 6 - GLYPH_SIZE * 4 - 12, height - PAD - GLYPH_SIZE, GLYPH_SIZE, GLYPH_SIZE);
    }

    /** Whether the pinned page shows on its glyph, over a mate's tree as over the reader's own, since the pin is the reader's either way. */
    private boolean pinnedShown()
    {
        return PinnedPage.anyPinned();
    }

    /** What stands for the pinned page on its glyph: the item, a staff for a litany, a tablet for a pattern, or the cradle for the Chart of Habits. */
    private static ItemStack pinnedIcon()
    {
        if (PinnedPage.pinnedGuide() != null)
            return new ItemStack(net.voxelindustry.voidheart.common.content.crystal.CrystalContent.CRYSTAL_CRADLE);
        var pattern = Optional.ofNullable(PinnedPage.pinnedPattern()).flatMap(ComplexPatterns::byId);
        if (pattern.isPresent())
            return pattern.get().icon();
        var item = PinnedPage.pinned();
        return item == null ? new ItemStack(RuneContent.RUNE_STAFF) : new ItemStack(BuiltInRegistries.ITEM.getValue(item));
    }

    private static Component pinnedName()
    {
        var guide = PinnedPage.pinnedGuide();
        if (guide != null)
            return Component.translatable(ResearchGuides.titleKey(guide));
        var pattern = Optional.ofNullable(PinnedPage.pinnedPattern()).flatMap(ComplexPatterns::byId);
        if (pattern.isPresent())
            return pattern.get().name();
        var litany = PinnedPage.pinnedLitany();
        return litany != null ? Litanies.name(litany) : pinnedIcon().getHoverName();
    }

    private void extractPinnedGlyph(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (!pinnedShown())
            return;
        var glyph = pinnedGlyph();
        graphics.item(pinnedIcon(), glyph.x(), glyph.y());
        if (!glyph.contains(mouseX, mouseY))
            graphics.fill(glyph.x(), glyph.y(), glyph.x() + GLYPH_SIZE, glyph.y() + GLYPH_SIZE, GLYPH_DIM);
        // The pin's teal mark, as on the page that pinned it
        graphics.fill(glyph.x() + GLYPH_SIZE - 4, glyph.y(), glyph.x() + GLYPH_SIZE, glyph.y() + 4, FRONTIER_COLOR);
    }

    private void extractCovenant(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        covenantBounds = null;
        if (!covenantOpen)
        {
            covenantName.visible = false;
            covenantPlate.reset();
            return;
        }

        int x = right - PAD - CovenantPlate.WIDTH;
        boolean overLantern = x < insightButton.getX() + insightButton.getWidth() + 4;
        int bottom = (overLantern ? Math.min(covenantGlyph().y(), insightButton.getY()) : covenantGlyph().y()) - 4;
        covenantShown = Math.min(Math.min(CovenantPlate.ROWS, covenantPlate.rowCount(covenant)), CovenantPlate.rowsFitting(bottom - 6));
        int boxHeight = covenantPlate.height(covenant, covenantShown);
        covenantBounds = new Bounds(x, bottom - boxHeight, CovenantPlate.WIDTH, boxHeight);
        tablet(graphics, covenantBounds);
        covenantPlate.extract(graphics, font, covenantBounds, covenantShown, covenant, mouseX, mouseY);

        boolean renaming = covenantPlate.renaming() && covenant.owner();
        if (renaming && !covenantName.visible)
        {
            covenantName.setValue(covenant.name().orElse(""));
            setFocused(covenantName);
            covenantName.setFocused(true);
        }
        covenantName.visible = renaming;
        if (renaming)
        {
            var field = covenantPlate.nameField(covenantBounds);
            covenantName.setX(field.x());
            covenantName.setY(field.y());
            covenantName.setWidth(field.width());
        }
    }

    private void finishRenaming(boolean keep)
    {
        if (keep)
            CovenantPlate.rename(covenantName.getValue());
        covenantPlate.stopRenaming();
        covenantName.visible = false;
        covenantName.setFocused(false);
        setFocused(null);
    }

    private List<Map.Entry<Identifier, Double>> fedItems()
    {
        return snapshot.fed().entrySet().stream()
                .filter(entry -> BuiltInRegistries.ITEM.containsKey(entry.getKey()))
                .sorted(Map.Entry.comparingByKey())
                .toList();
    }

    /**
     * What has been fed, by how much it still has to give: two pips, one, or a darkened icon. The figures are on hover.
     */
    private void extractFed(GuiGraphicsExtractor graphics)
    {
        fedBounds = null;
        if (!fedOpen)
            return;

        var fed = fedItems();
        int columns = Math.clamp(fed.size(), 4, FED_COLUMNS);
        int rows = Math.min(FED_ROWS, (fed.size() + columns - 1) / columns);
        int totalRows = (fed.size() + columns - 1) / columns;
        fedScroll = Math.clamp(fedScroll, 0, Math.max(0, totalRows - rows));

        int boxWidth = columns * FED_PITCH + PAD * 2;
        int boxHeight = LINE + 3 + rows * FED_PITCH + PAD * 2;
        var glyph = fedGlyph();
        fedBounds = new Bounds(right - PAD - boxWidth, glyph.y() - 4 - boxHeight, boxWidth, boxHeight);
        tablet(graphics, fedBounds);

        graphics.text(font, Component.translatable("voidheart.research.extracted"), fedBounds.x() + PAD, fedBounds.y() + PAD, MUTED_COLOR);
        int top = fedBounds.y() + PAD + LINE + 3;
        for (int index = fedScroll * columns; index < fed.size() && index / columns - fedScroll < rows; index++)
        {
            int x = fedBounds.x() + PAD + index % columns * FED_PITCH;
            int y = top + (index / columns - fedScroll) * FED_PITCH;
            double count = fed.get(index).getValue();
            double next = KnowledgeMath.feedMultiplier(KnowledgeMath.feedSteps(count));

            graphics.item(new ItemStack(BuiltInRegistries.ITEM.getValue(fed.get(index).getKey())), x, y);
            // A spent item's shade lifts as it recovers toward giving again, so it fades back in
            if (next <= 0)
                graphics.fill(x, y, x + 16, y + 16, ARGB.color((int) (ARGB.alpha(SPENT_SHADE) * Math.clamp(count - SPENT_AFTER, 0.35, 1)), SPENT_SHADE));
            int pips = next >= 0.3 ? 2 : next > 0 ? 1 : 0;
            for (int pip = 0; pip < pips; pip++)
                graphics.fill(x + 13 - pip * 3, y + 14, x + 15 - pip * 3, y + 16, 0xFF000000 | FRONTIER_RGB);
        }
    }

    private Map.Entry<Identifier, Double> fedAt(double mouseX, double mouseY)
    {
        if (fedBounds == null)
            return null;

        var fed = fedItems();
        int columns = Math.clamp(fed.size(), 4, FED_COLUMNS);
        int x = (int) (mouseX - fedBounds.x() - PAD);
        int y = (int) (mouseY - fedBounds.y() - PAD - LINE - 3);
        if (x < 0 || y < 0 || x >= columns * FED_PITCH)
            return null;

        int index = (y / FED_PITCH + fedScroll) * columns + x / FED_PITCH;
        return index < fed.size() ? fed.get(index) : null;
    }

    /** The text of a detail tablet laid out at one width: its lines, where the sigil and the unlocks go among them, and how tall it stands. */
    private record DetailLayout(int boxWidth, int inner, List<Line> lines, int spaced, int unlocksAt, List<Given> unlocks, boolean named, int columns, int body, int footer)
    {
        int boxHeight()
        {
            return PAD * 2 + body + footer;
        }
    }

    /**
     * A tablet beside the selected research on the side away from the eye, or against the far edge when there is no room there,
     * so that it hides neither the eye nor what it talks about. Nothing about a research shows until it is asked about.
     */
    private void extractDetail(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        detailBounds = null;
        detailScrollMax = 0;
        actionButton.visible = false;
        unlockSlots.clear();
        detailLines.clear();
        if (modal() || selected == null || !tree.containsKey(selected))
            return;
        if (!selected.equals(detailScrolledFor))
        {
            detailScrolledFor = selected;
            detailScroll = 0;
        }

        var research = tree.get(selected);
        var state = stateOf(selected, research);
        boolean unknown = state == NodeState.UNKNOWN;
        double progress = state == NodeState.DONE || unknown ? 0 : shownProgress(selected, research) / snapshot.knowledgeCost(selected, research);
        boolean hasButton = state != NodeState.DONE || ResearchScenes.has(selected);
        int footer = (progress > 0 ? 5 : 0) + (hasButton ? BUTTON_H + 4 : 0);

        // A long text on a short window first widens the tablet, a step at a time, and only scrolls once it is as wide as the map allows
        int narrow = Math.clamp((int) (width * 0.3F), DETAIL_MIN, DETAIL_MAX);
        int widest = Math.max(narrow, Math.min(DETAIL_WIDE, right - left - 12));
        // A price in a named constellation's breakthroughs is wider than one in insights: the tablet widens until its plate holds it
        if (unknown && research.revealedByBreakthroughs())
            narrow = Math.min(widest, Math.max(narrow, font.width(breakthroughMessage(research)) + PAD * 2 + 10));
        DetailLayout layout = null;
        int x = 0;
        int lowest = 0;
        int top = 0;
        for (int boxWidth = narrow; ; boxWidth = Math.min(widest, boxWidth + DETAIL_STEP))
        {
            x = detailX(boxWidth);
            int bottom = detailBottom(x, boxWidth);
            top = detailTop(x, boxWidth);
            layout = layoutDetail(research, state, boxWidth, footer, bottom - top);
            lowest = bottom - layout.boxHeight();
            if (lowest >= top || boxWidth >= widest)
                break;
        }

        int boxWidth = layout.boxWidth();
        int inner = layout.inner();
        int boxHeight = Math.min(layout.boxHeight(), Math.max(PAD * 2 + footer + LINE, lowest + layout.boxHeight() - top));
        int view = boxHeight - PAD * 2 - footer;
        detailScrollMax = Math.max(0, layout.body() - view);
        detailScroll = Math.clamp(detailScroll, 0, detailScrollMax);
        int lowestY = Math.max(top, lowest + layout.boxHeight() - boxHeight);
        int y = Math.clamp(map.nodeY(selected) - boxHeight / 2, top, lowestY);
        // On the star's face a tablet that could not stand aside from the astra its research is paid from slips under or over it instead
        var payingAstra = map.astraCenter(research.constellation());
        if (payingAstra.isPresent())
            y = clearOfAstra(payingAstra.get(), x, y, boxWidth, boxHeight, top, lowestY);

        var bounds = new Bounds(x, y, boxWidth, boxHeight);
        if (cardOpen > 0 && overlaps(bounds, cardBounds))
            return;
        detailBounds = bounds;
        tablet(graphics, detailBounds);

        var lines = layout.lines();
        int spaced = layout.spaced();
        int unlocksAt = layout.unlocksAt();
        int sigilSpace = research.constellation().isNamed() ? ResearchMapView.SIGIL_SIZE + ResearchMapView.SIGIL_GAP : 0;
        int constellationColor = 0xFF000000 | ConstellationLook.of(research.constellation()).rgb();
        // What is scrolled out of the tablet is cut at its edge, and only what is wholly shown answers the cursor
        var shown = new Bounds(x, y + PAD, boxWidth, view);
        boolean scrolls = detailScrollMax > 0;
        int pointerX = shown.contains(mouseX, mouseY) ? mouseX : NOWHERE;
        int pointerY = shown.contains(mouseX, mouseY) ? mouseY : NOWHERE;
        if (scrolls)
            graphics.enableScissor(x, shown.y(), x + boxWidth, shown.y() + view);
        int slotsBefore = unlockSlots.size();
        int textY = y + PAD - detailScroll;
        for (int index = 0; index < lines.size(); index++)
        {
            if (index == spaced)
                textY += 3;
            if (index == unlocksAt)
                textY = extractUnlocks(graphics, layout.unlocks(), layout.named(), layout.columns(), x + PAD, textY, inner, pointerX, pointerY, constellationColor);
            boolean besideSigil = index == spaced - 1;
            if (besideSigil)
                ResearchMapView.sigil(graphics, research.constellation(), x + PAD, textY - 1, 255);
            graphics.text(font, lines.get(index).text(), x + PAD + (besideSigil ? sigilSpace : 0), textY, lines.get(index).color());
            if (textY >= shown.y() && textY + font.lineHeight <= shown.y() + view)
                detailLines.add(new ResearchText.Placed(lines.get(index).text(), x + PAD + (besideSigil ? sigilSpace : 0), textY));
            textY += LINE;
        }

        if (unlocksAt == lines.size())
            textY = extractUnlocks(graphics, layout.unlocks(), layout.named(), layout.columns(), x + PAD, textY, inner, pointerX, pointerY, constellationColor);
        if (scrolls)
        {
            graphics.disableScissor();
            // An unlock cut by the edge opens nothing
            unlockSlots.subList(slotsBefore, unlockSlots.size()).removeIf(slot -> slot.bounds().y() < shown.y() || slot.bounds().y() + slot.bounds().height() > shown.y() + view);
            int track = view - 2;
            int thumb = Math.min(track, Math.max(LINE, track * view / layout.body()));
            int thumbY = shown.y() + 1 + (track - thumb) * detailScroll / detailScrollMax;
            int barX = x + boxWidth - PAD / 2 - SCROLL_BAR_W / 2;
            graphics.fill(barX, shown.y() + 1, barX + SCROLL_BAR_W, shown.y() + 1 + track, BAR_BACK_COLOR);
            graphics.fill(barX, thumbY, barX + SCROLL_BAR_W, thumbY + thumb, MUTED_COLOR);
        }
        textY = shown.y() + Math.min(view, layout.body());

        if (progress > 0)
        {
            int barColor = state == NodeState.ACTIVE ? ACTIVE_COLOR : 0xFF000000 | FRONTIER_RGB;
            graphics.fill(x + PAD, textY + 1, x + PAD + inner, textY + 3, BAR_BACK_COLOR);
            graphics.fill(x + PAD, textY + 1, x + PAD + (int) (inner * Math.min(1, progress)), textY + 3, barColor);
            textY += 5;
        }

        if (hasButton)
            placeAction(research, state, x + PAD, textY + 3, inner);
    }

    /** Beside the selected research on the side away from the eye, or against the far edge when there is no room there. */
    private int detailX(int boxWidth)
    {
        int nodeX = map.nodeX(selected);
        boolean onRight = nodeX >= (left + right) / 2;
        // On the star's face it keeps clear of the astra its research is paid from, where that leaves it room, so the jewels to spend stay in sight
        var astra = map.astraCenter(tree.get(selected).constellation());
        if (astra.isPresent())
        {
            boolean awayFromAstra = astra.get()[0] < nodeX;
            int away = awayFromAstra ? nodeX + ASTRA_DETAIL_GAP : nodeX - ASTRA_DETAIL_GAP - boxWidth;
            if (away >= left + 6 && away + boxWidth <= right - 6)
                return away;
            // Too wide for that side, it goes against whichever edge of the window leaves the astra out
            int astraX = astra.get()[0];
            if (left + 6 + boxWidth <= astraX - AstraView.REACH)
                return left + 6;
            if (right - 6 - boxWidth >= astraX + AstraView.REACH)
                return right - 6 - boxWidth;
        }
        int x = onRight ? nodeX + DETAIL_GAP : nodeX - DETAIL_GAP - boxWidth;
        if (x < left + 6 || x + boxWidth > right - 6)
            x = onRight ? left + 6 : right - 6 - boxWidth;
        return x;
    }

    /** A tablet's top moved below or else above an astra it would lie over, where there is room, else left where it was. */
    private static int clearOfAstra(int[] astra, int x, int y, int boxWidth, int boxHeight, int top, int lowestY)
    {
        boolean across = x < astra[0] + AstraView.REACH && x + boxWidth > astra[0] - AstraView.REACH;
        boolean over = y < astra[1] + AstraView.REACH && y + boxHeight > astra[1] - AstraView.REACH;
        if (!across || !over)
            return y;
        int below = astra[1] + AstraView.REACH + 2;
        if (below <= lowestY)
            return below;
        int above = astra[1] - AstraView.REACH - 2 - boxHeight;
        return above >= top ? above : y;
    }

    /** How high a tablet at this place may reach: under the search field where it would slide beneath it, otherwise to the top of the window. */
    private int detailTop(int x, int boxWidth)
    {
        var field = search.plate();
        return x < field.x() + field.width() + 4 && x + boxWidth > field.x() - 4 ? ResearchSearchPlate.BOTTOM + 4 : 6;
    }

    /** How low a tablet at this place may reach: above the lantern or the readout where it would cover them, otherwise to the bottom of the window. */
    private int detailBottom(int x, int boxWidth)
    {
        boolean overButton = x < insightButton.getX() + insightButton.getWidth() + 4 && x + boxWidth > insightButton.getX() - 4;
        var readout = readoutBounds();
        boolean overReadout = x < readout.x() + readout.width() + 4;
        return overButton ? insightButton.getY() - 4 : overReadout ? readout.y() - 4 : height - 6;
    }

    /**
     * Lays out the tablet's text at this width. The unlocks go by name where that still fits in the room, otherwise as icons alone.
     */
    private DetailLayout layoutDetail(Research research, NodeState state, int boxWidth, int footer, int room)
    {
        boolean unknown = state == NodeState.UNKNOWN;
        int inner = boxWidth - PAD * 2;

        var lines = new ArrayList<Line>();
        int nameColor = unknown ? MUTED_COLOR : state == NodeState.DONE ? KNOWN_COLOR : state == NodeState.ACTIVE ? ACTIVE_COLOR : FRONTIER_COLOR;
        font.split(unknown && !named(research) ? Component.translatable("voidheart.research.unread") : Component.translatable(Research.nameKey(selected)), inner)
                .forEach(line -> lines.add(new Line(line, nameColor)));
        int sigilSpace = research.constellation().isNamed() ? ResearchMapView.SIGIL_SIZE + ResearchMapView.SIGIL_GAP : 0;
        int constellationColor = 0xFF000000 | ConstellationLook.of(research.constellation()).rgb();
        font.split(Component.translatable(research.constellation().nameKey()), inner - sigilSpace).forEach(line -> lines.add(new Line(line, constellationColor)));
        int spaced = lines.size();

        font.split(unknown ? Component.translatable("voidheart.research.unread_desc") : described(Research.descriptionKey(selected)), inner).forEach(line -> lines.add(new Line(line, TEXT_COLOR)));
        int unlocksAt = lines.size();
        if (!unknown)
            effects(research).forEach(effect -> font.split(effect, inner).forEach(line -> lines.add(new Line(line, FRONTIER_COLOR))));
        if (!unknown)
            missingGlyphs(research).ifPresent(missing -> font.split(marked(missing, LACK_COLOR), inner).forEach(line -> lines.add(new Line(line, LACK_COLOR))));
        if (unknown && snapshot.resonantPrice(research, tree) < research.insightCost())
            font.split(Component.translatable("voidheart.research.resonance"), inner).forEach(line -> lines.add(new Line(line, FRONTIER_COLOR)));
        if (unknown)
            offeringLines(research).forEach(offering -> font.split(marked(offering.text(), offering.color()), inner).forEach(line -> lines.add(new Line(line, offering.color()))));
        if (state != NodeState.DONE && snapshot.mateKnows(selected))
            font.split(Component.translatable("voidheart.research.mate_known"), inner).forEach(line -> lines.add(new Line(line, FRONTIER_COLOR)));
        if (!unknown && state != NodeState.DONE && research.strain() > 0)
        {
            int strainColor = tooStrained(research) ? LACK_COLOR : FRONTIER_COLOR;
            font.split(marked(strainOf(research), strainColor), inner).forEach(line -> lines.add(new Line(line, strainColor)));
        }
        boolean lacking = state == NodeState.ACTIVE && (starving() || tooStrained(research));
        statusOf(selected, research, state).ifPresent(status -> font.split(marked(status, lacking ? LACK_COLOR : MUTED_COLOR), inner).forEach(line -> lines.add(new Line(line, lacking ? LACK_COLOR : MUTED_COLOR))));

        int text = lines.size() * LINE + 3;
        var unlocks = unknown ? List.<Given>of() : unlocksOf(selected, research);
        int columns = Math.max(1, inner / UNLOCK_PITCH);
        boolean named = PAD * 2 + text + footer + unlockSpace(unlocks.size(), UNLOCK_ROW, 1) <= room;
        int unlockHeight = named ? unlockSpace(unlocks.size(), UNLOCK_ROW, 1) : unlockSpace(unlocks.size(), UNLOCK_PITCH, columns);
        return new DetailLayout(boxWidth, inner, lines, spaced, unlocksAt, unlocks, named, columns, text + unlockHeight, footer);
    }

    private record OfferingLine(Component text, int color)
    {
    }

    /** One line for each item revealing it asks, in the rose of what is lacking until the player carries them all. */
    private static List<OfferingLine> offeringLines(Research research)
    {
        var lacking = lackingOfferings(research).stream().map(Offering::item).toList();
        return research.offerings().stream().map(offering ->
        {
            var stack = offering.shown();
            var name = stack.isEmpty() ? Component.literal(offering.item().toString()) : stack.getHoverName();
            int color = lacking.contains(offering.item()) ? LACK_COLOR : FRONTIER_COLOR;
            return new OfferingLine(Component.translatable("voidheart.research.offering", name, offering.count()), color);
        }).toList();
    }

    private static List<Given> unlocksOf(Identifier id, Research research)
    {
        var given = new ArrayList<Given>();
        if (!RecipeSheet.ritesOf(recipeSheets, id, research.recipes()).isEmpty())
            given.add(new Given(id, new ItemStack(BuiltInRegistries.ITEM.getValue(research.icon())), Component.translatable("voidheart.research.rites"), GivenKind.RITES, false));
        Stream.concat(research.unlocks().stream(), research.grants().stream()).filter(BuiltInRegistries.ITEM::containsKey).forEach(item ->
        {
            var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(item));
            given.add(new Given(item, stack, stack.getHoverName(), GivenKind.ITEM, notYetFound(item)));
        });
        research.litanies().forEach(litany -> given.add(new Given(litany, new ItemStack(RuneContent.RUNE_STAFF),
                Component.translatable("voidheart.rune.litany", Litanies.name(litany)), GivenKind.LITANY, false)));
        ComplexPatterns.taughtBy(id).forEach(pattern -> given.add(new Given(pattern.id(), pattern.icon(),
                Component.translatable("voidheart.pattern", pattern.name()), GivenKind.PATTERN, false)));
        return given;
    }

    private static int unlockSpace(int count, int pitch, int columns)
    {
        return count == 0 ? 0 : UNLOCK_GAP + UNLOCK_HEAD + (count + columns - 1) / columns * pitch;
    }

    /**
     * Each thing by its name where the tablet has the height for it, otherwise just the icons, whose names wait under the cursor. Each opens its page.
     */
    private int extractUnlocks(GuiGraphicsExtractor graphics, List<Given> unlocks, boolean named, int columns, int x, int y, int inner, int mouseX, int mouseY, int tint)
    {
        if (unlocks.isEmpty())
            return y;

        y += UNLOCK_GAP;
        graphics.text(font, Component.translatable("voidheart.research.unlocks"), x, y, MUTED_COLOR);
        y += UNLOCK_HEAD;
        for (int index = 0; index < unlocks.size(); index++)
        {
            var given = unlocks.get(index);
            var stack = given.stack();
            int itemX = named ? x : x + index % columns * UNLOCK_PITCH;
            int itemY = named ? y + index * UNLOCK_ROW : y + index / columns * UNLOCK_PITCH;
            var bounds = new Bounds(itemX, itemY, named ? inner : GLYPH_SIZE, GLYPH_SIZE);
            boolean hovered = bounds.contains(mouseX, mouseY);
            graphics.fill(itemX, itemY, itemX + GLYPH_SIZE, itemY + GLYPH_SIZE, ResearchItemPage.SLOT_PLATE);
            if (hovered)
                graphics.fill(bounds.x() - 1, bounds.y(), bounds.x() + bounds.width() + 1, bounds.y() + bounds.height(), (UNLOCK_HOVER << 24) | (tint & 0xFFFFFF));
            graphics.item(stack, itemX, itemY);
            // A graft whose arm has grown already is struck out: it can't be eaten again
            boolean taken = given.kind() == GivenKind.ITEM && AvengingReach.bears(minecraft.player, stack);
            var name = taken ? given.name().copy().withStyle(style -> style.withStrikethrough(true)) : given.name();
            if (taken)
                graphics.fill(itemX, itemY, itemX + GLYPH_SIZE, itemY + GLYPH_SIZE, SPENT_SHADE);
            else if (given.unfound())
                graphics.fill(itemX, itemY, itemX + GLYPH_SIZE, itemY + GLYPH_SIZE, ResearchItemPage.NOT_FOUND_SHADE);
            if (named)
                graphics.text(font, name, itemX + GLYPH_SIZE + 4, itemY + 4, taken || given.unfound() ? MUTED_COLOR : hovered ? TEXT_COLOR : FRONTIER_COLOR);
            unlockSlots.add(new Unlock(given.id(), stack, name, bounds, named, given.kind(), taken, given.unfound()));
        }
        return y + (named ? unlocks.size() * UNLOCK_ROW : (unlocks.size() + columns - 1) / columns * UNLOCK_PITCH);
    }

    private Component strainOf(Research research)
    {
        var upgrades = snapshot.upgrades();
        if (upgrades.proxies() > 0)
            return Component.translatable("voidheart.research.strain_proxies", research.strain(), upgrades.tolerance(), upgrades.proxies() * upgrades.proxyStrain());
        return Component.translatable("voidheart.research.strain", research.strain(), upgrades.tolerance());
    }

    private static List<Component> effects(Research research)
    {
        var effects = new ArrayList<Component>();
        if (research.cogitantRate() > 0)
            effects.add(Component.translatable("voidheart.research.cogitant_rate", String.format(Locale.ROOT, "%.2f", research.cogitantRate())));
        if (research.passiveBonus() > 0)
            effects.add(Component.translatable("voidheart.research.passive_bonus", String.format(Locale.ROOT, "%.2f", research.passiveBonus())));
        if (research.columnCapacity() > 0)
            effects.add(Component.translatable("voidheart.research.column_capacity", wholeNumber(research.columnCapacity())));
        if (research.columnLimit() > 0)
            effects.add(Component.translatable("voidheart.research.column_limit", wholeNumber(research.columnLimit())));
        return effects;
    }

    /**
     * The glyphs its litanies' arrangements ask that the player has not learned from a carving and no finished research, nor this one, teaches.
     */
    private Optional<Component> missingGlyphs(Research research)
    {
        // A mate's repository holds their research, not the reader's, so what the reader lacks can't be told from it
        if (research.litanies().isEmpty() || minecraft.level == null || visiting())
            return Optional.empty();
        var litanies = minecraft.level.registryAccess().lookup(Litanies.REGISTRY);
        if (litanies.isEmpty())
            return Optional.empty();
        var missing = new java.util.TreeSet<Glyph>();
        research.litanies().forEach(id -> litanies.get().get(ResourceKey.create(Litanies.REGISTRY, id)).ifPresent(litany -> missing.addAll(litany.value().glyphs())));
        missing.removeAll(research.glyphs());
        missing.removeIf(ResearchScreen::knowsGlyph);
        if (missing.isEmpty())
            return Optional.empty();
        var names = ComponentUtils.formatList(missing, glyph -> Component.translatable(glyph.translationKey()));
        return Optional.of(Component.translatable("voidheart.research.glyphs_missing", names));
    }

    private Optional<Component> statusOf(Identifier id, Research research, NodeState state)
    {
        double seconds = secondsToFinish(id, research);
        return switch (state)
        {
            case ACTIVE ->
            {
                if (tooStrained(research))
                    yield Optional.of(Component.translatable("voidheart.research.strained"));
                if (starving() && !Double.isInfinite(seconds))
                    yield Optional.of(Component.translatable("voidheart.research.starving", duration(seconds)));
                yield Optional.of(Double.isInfinite(seconds) ? Component.translatable("voidheart.research.stalled") : Component.translatable("voidheart.research.left", duration(seconds)));
            }
            case REVEALED ->
            {
                double done = snapshot.progress().getOrDefault(id, 0D);
                if (done > 0)
                    yield Optional.of(Component.translatable("voidheart.research.row_paused", String.format(Locale.ROOT, "%.0f%%", 100 * done / snapshot.knowledgeCost(id, research))));
                yield Optional.of(Double.isInfinite(seconds)
                        ? Component.translatable("voidheart.research.row_cost", priceNumber(snapshot.knowledgeCost(id, research)))
                        : Component.translatable("voidheart.research.row_ready", priceNumber(snapshot.knowledgeCost(id, research)), duration(seconds)));
            }
            default -> Optional.empty();
        };
    }

    private void placeAction(Research research, NodeState state, int x, int y, int buttonWidth)
    {
        // A reader may open what a finished research shows, but neither reveal nor study anything
        if (visiting() && state != NodeState.DONE)
            return;
        actionButton.setX(x);
        actionButton.setY(y);
        actionButton.setWidth(buttonWidth);
        actionButton.visible = true;
        if (reading && state != NodeState.DONE)
        {
            // Read from afar, what is still to study says where it is studied
            actionButton.active = false;
            actionButton.setMessage(Component.translatable("voidheart.research.at_repository"));
            return;
        }
        boolean refused = state == NodeState.REVEALED && tooStrained(research);
        int price = snapshot.insightPrice(research, tree);
        actionButton.active = state == NodeState.UNKNOWN ? canReveal(research, tree) : !refused;
        actionButton.setMessage(switch (state)
        {
            case UNKNOWN -> research.revealedByBreakthroughs() ? breakthroughMessage(research)
                    : canReveal(research, tree)
                    ? Component.translatable("voidheart.research.reveal", priced(research.insightCost(), price))
                    : snapshot.insights() >= price ? Component.translatable("voidheart.research.offering_lacking") : heldOf(snapshot.insights(), research.insightCost(), price);
            case ACTIVE -> Component.translatable("voidheart.research.pause");
            case DONE -> Component.translatable("voidheart.research.see_scene");
            default -> refused ? Component.translatable("voidheart.research.too_strained") : Component.translatable(snapshot.progress().getOrDefault(selected, 0D) > 0 ? "voidheart.research.resume" : "voidheart.research.begin");
        });
    }

    /** What revealing a research of the star's face asks, in its own constellation's breakthroughs, as the plate says it. */
    private Component breakthroughMessage(Research research)
    {
        int price = breakthroughPrice(research, tree);
        int held = snapshot.astra(research.constellation().id()).held();
        if (canReveal(research, tree))
            return Component.translatable("voidheart.research.reveal", breakthroughs(price, research.constellation()));
        if (held >= price)
            return Component.translatable("voidheart.research.offering_lacking");
        return Component.translatable("voidheart.research.held_of", Component.literal(String.valueOf(held)).withColor(LACK_COLOR), breakthroughs(price, research.constellation()));
    }

    /** A count of one constellation's breakthroughs, named in its colour, since another's never pays. */
    private static Component breakthroughs(int count, Constellation constellation)
    {
        var name = Component.translatable(constellation.nameKey()).withColor(0xFF000000 | ConstellationLook.of(constellation).rgb());
        return Component.translatable(count == 1 ? "voidheart.research.breakthrough_one" : "voidheart.research.breakthrough_many", count, name);
    }

    private void act()
    {
        if (guide != null)
            return;
        if (!pages.isEmpty())
        {
            sceneOfPage().ifPresent(this::openScene);
            return;
        }
        if (selected == null || !tree.containsKey(selected))
            return;

        var state = stateOf(selected, tree.get(selected));
        if (reading && state != NodeState.DONE)
            return;
        if (state == NodeState.UNKNOWN)
            send(Action.Kind.REVEAL, selected);
        else if (state == NodeState.REVEALED || state == NodeState.ACTIVE)
            toggle(selected);
        else if (state == NodeState.DONE)
            openScene(selected);
    }

    /**
     * Starts or pauses a research. Breaking off one that has built momentum first only warns, and a second press on the same research soon after goes
     * through, so momentum is never thrown away by a stray click.
     */
    private void toggle(Identifier research)
    {
        var running = snapshot.active().filter(id -> !snapshot.completed().contains(id));
        boolean breaking = running.isPresent() && snapshot.upgrades().pace().momentum() > 0;
        if (breaking && !(research.equals(warnedFor) && Util.getMillis() - warnedAt < MOMENTUM_WARNING_MILLIS))
        {
            warnedFor = research;
            warnedAt = Util.getMillis();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F));
            return;
        }
        warnedFor = null;
        if (mayAct())
        {
            // Momentum may have taken a step since the last snapshot: a press the server then refuses shows the warning once it answers
            pendingToggle = breaking ? null : research;
            ClientPlayNetworking.send(new Action(Action.Kind.TOGGLE, Optional.of(research), breaking));
        }
    }

    /** Whether the warning about losing momentum is still showing. */
    private boolean warningMomentum()
    {
        return warnedFor != null && Util.getMillis() - warnedAt < MOMENTUM_WARNING_MILLIS;
    }

    private void openScene(Identifier research)
    {
        var scenes = ResearchScenes.all(research);
        if (scenes.isEmpty())
            return;
        sceneView = new ResearchSceneView(font, scenes, ConstellationLook.of(tree.get(research).constellation()));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1F));
    }

    private void refine()
    {
        // Shift pours up to ten at a time; the server refuses each one the repository can't pay
        int times = minecraft.hasShiftDown() ? 10 : 1;
        for (int i = 0; i < times && mayAct() && canRefine(); i++)
            send(Action.Kind.BUY_INSIGHT, null);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        // All is drawn with the background, relative to the screen rather than a centered panel
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        super.extractTooltip(graphics, mouseX, mouseY);

        if (!modal())
        {
            search.extractResults(graphics, mouseX, mouseY);
            if (search.covers(mouseX, mouseY))
                return;
        }

        if (sceneView != null)
        {
            var hint = sceneView.tooltip(mouseX, mouseY);
            if (hint != null)
                wrappedTooltip(graphics, font, List.of(hint), mouseX, mouseY);
            return;
        }

        if (guide != null)
        {
            var lines = guide.tooltip(mouseX, mouseY);
            if (!lines.isEmpty())
                wrappedTooltip(graphics, font, lines, mouseX, mouseY);
            return;
        }

        if (!pages.isEmpty())
        {
            var lines = pages.peek().tooltip(mouseX, mouseY);
            if (!lines.isEmpty())
                wrappedTooltip(graphics, font, lines, mouseX, mouseY);
            return;
        }

        // Nothing under the card answers the cursor, and a glyph or the lantern under a plate shows nothing of its own
        if (underCard(mouseX, mouseY))
            return;

        var mention = ResearchText.linkAt(font, detailLines, mouseX, mouseY);
        if (mention.isPresent())
        {
            wrappedTooltip(graphics, font, List.of(mention.get().tooltip().copy().withColor(MUTED_COLOR)), mouseX, mouseY);
            return;
        }

        unlockSlots.stream().filter(slot -> slot.bounds().contains(mouseX, mouseY)).findFirst()
                .ifPresent(slot ->
                {
                    var lines = new ArrayList<Component>();
                    if (!slot.named())
                        lines.add(slot.name());
                    if (slot.taken())
                        lines.add(AvengingReachTooltip.taken());
                    if (slot.unfound())
                        lines.add(Component.translatable("voidheart.research.not_found").withColor(MUTED_COLOR));
                    if (slot.kind() == GivenKind.PATTERN)
                    {
                        ComplexPatterns.byId(slot.item()).ifPresent(pattern -> lines.add(pattern.does().copy().withColor(MUTED_COLOR)));
                        lines.add(Component.translatable(PinnedPage.isPatternPinned(slot.item()) ? "voidheart.page.unpin" : "voidheart.page.pin").withColor(MUTED_COLOR));
                    }
                    else
                        lines.add(Component.translatable("voidheart.page.read").withColor(MUTED_COLOR));
                    wrappedTooltip(graphics, font, lines, mouseX, mouseY);
                });

        var fed = fedOpen ? fedAt(mouseX, mouseY) : null;
        if (fed != null)
            wrappedTooltip(graphics, font, fedTooltip(fed.getKey()), mouseX, mouseY);
        else if (overTablet(mouseX, mouseY))
            return;
        else if (!snapshot.fed().isEmpty() && fedGlyph().contains(mouseX, mouseY))
            wrappedTooltip(graphics, font, List.of(Component.translatable("voidheart.research.extracted")), mouseX, mouseY);
        else if (!visiting() && !discoveriesOpen && discoveryGlyph().contains(mouseX, mouseY))
            wrappedTooltip(graphics, font, List.of(Component.translatable("voidheart.research.discoveries")), mouseX, mouseY);
        else if (pinnedShown() && pinnedGlyph().contains(mouseX, mouseY))
            wrappedTooltip(graphics, font, List.of(pinnedName(),
                    Component.translatable("voidheart.page.unpin").withColor(MUTED_COLOR)), mouseX, mouseY);
        else if (!reading && !covenantOpen && covenantGlyph().contains(mouseX, mouseY))
        {
            var lines = new ArrayList<Component>();
            lines.add(Component.translatable("voidheart.covenant"));
            int waiting = covenant.received().size();
            if (waiting > 0)
                lines.add(Component.translatable(waiting == 1 ? "voidheart.covenant.waiting_one" : "voidheart.covenant.waiting", waiting).withColor(FRONTIER_COLOR));
            wrappedTooltip(graphics, font, lines, mouseX, mouseY);
        }
        else if (insightButton.visible && mouseX >= insightButton.getX() && mouseX < insightButton.getX() + insightButton.getWidth() && mouseY >= insightButton.getY()
                 && mouseY < insightButton.getY() + insightButton.getHeight())
            extractInsightTooltip(graphics, mouseX, mouseY);
        else if (eyeHovered(mouseX, mouseY))
            wrappedTooltip(graphics, font, List.of(Component.translatable(map.page() == ResearchPage.EYE ? "voidheart.research.page.to_star" : "voidheart.research.page.to_eye")),
                    mouseX, mouseY);
        else
            hoveredAstra(mouseX, mouseY).ifPresent(astra -> extractAstraTooltip(graphics, astra, mouseX, mouseY));
    }

    /**
     * Held above the plate rather than at the cursor, where it would cover the count it is there to explain.
     */
    private void extractInsightTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        int center = insightButton.getX() + insightButton.getWidth() / 2;
        int top = insightButton.getY();
        graphics.setTooltipForNextFrame(font, wrapped(font, insightTooltip()), Optional.empty(),
                (screenWidth, screenHeight, x, y, tooltipWidth, tooltipHeight) -> new Vector2i(Math.clamp(center - tooltipWidth / 2, TOOLTIP_EDGE, Math.max(TOOLTIP_EDGE, screenWidth - tooltipWidth - TOOLTIP_EDGE)), top - tooltipHeight - TOOLTIP_GAP),
                mouseX, mouseY, false, null);
    }

    private List<Component> insightTooltip()
    {
        var cost = priceNumber(snapshot.remainingInsightCost());
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("voidheart.research.craft"));
        lines.add(Component.translatable("voidheart.research.craft.kept", snapshot.insights()).withColor(MUTED_COLOR));
        if (snapshot.insight().progress() > 0)
            lines.add(Component.translatable("voidheart.research.craft.poured", wholeNumber(Math.floor(snapshot.insight().progress()))).withColor(MUTED_COLOR));

        if (paysOff())
        {
            lines.add(Component.translatable("voidheart.research.craft.cost", cost).withColor(FRONTIER_COLOR));
            lines.add(Component.translatable("voidheart.research.craft.key").withColor(READOUT_COLOR));
        }
        else if (pouringInParts())
        {
            lines.add(Component.translatable("voidheart.research.craft.capped", cost).withColor(FRONTIER_COLOR));
            lines.add(Component.translatable("voidheart.research.craft.key").withColor(READOUT_COLOR));
        }
        else
        {
            double wait = KnowledgeMath.secondsToReach(shownKnowledge(), snapshot.remainingInsightCost(), knowledgeChange());
            if (Double.isFinite(wait))
                lines.add(Component.translatable("voidheart.research.craft.wait", cost, duration(wait)).withColor(MUTED_COLOR));
            else
                lines.add(warned(Component.translatable(activeResearch().isPresent() ? "voidheart.research.craft.burning" : "voidheart.research.craft.stalled", cost)));
        }
        return lines;
    }

    private List<Component> fedTooltip(Identifier id)
    {
        var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        var lines = new ArrayList<Component>();
        lines.add(stack.getHoverName());
        appendKnowledgeLines(stack, lines);
        return lines;
    }

    /**
     * One step back through what was opened: a scene, then the pages in the order they were read, then the tablet on the map.
     *
     * @return false when nothing is left to go back from
     */
    private boolean stepBack()
    {
        if (sceneView != null)
            sceneView = null;
        else if (guide != null)
            guide = null;
        else if (!pages.isEmpty())
            pages.pop();
        else if (selected != null || fedOpen || discoveriesOpen || covenantOpen)
        {
            selected = null;
            fedOpen = false;
            discoveriesOpen = false;
            covenantOpen = false;
        }
        else
            return false;
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (event.button() == InputConstants.MOUSE_BUTTON_4)
        {
            stepBack();
            return true;
        }

        if (sceneView != null)
        {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && sceneView.mouseClicked(event.x(), event.y()))
                sceneView = null;
            return true;
        }

        if (guide != null)
        {
            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT)
                return true;
            var mentioned = guide.mentionAt(event.x(), event.y());
            if (mentioned.isPresent())
                follow(mentioned.get());
            else if (guide.overPin(event.x(), event.y()))
            {
                guide.togglePin();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, guide.pinnedNow() ? 1.4F : 0.8F));
            }
            else if (guide.overShare(event.x(), event.y()))
            {
                guide.share();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2F));
            }
            else if (guide.overClose(event.x(), event.y()))
                guide = null;
            return true;
        }

        // The search's results lie over the knowledge card, but its plate lies under it
        // A right press on the plate clears it
        boolean clearing = event.button() == InputConstants.MOUSE_BUTTON_RIGHT && search.plate().contains(event.x(), event.y()) && !underCard(event.x(), event.y());
        if (pages.isEmpty() && (clearing || event.button() == InputConstants.MOUSE_BUTTON_LEFT && (!underCard(event.x(), event.y()) || search.overResults(event.x(), event.y()))))
        {
            boolean taken = search.mouseClicked(event, doubleClick);
            if (search.focused())
                setFocused(search.field);
            else if (getFocused() == search.field)
                setFocused(null);
            if (taken)
                return true;
        }

        if (!pages.isEmpty())
        {
            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT)
                return true;
            if (actionButton.visible && actionButton.isMouseOver(event.x(), event.y()))
                return super.mouseClicked(event, doubleClick);
            var mentioned = pages.peek().mentionAt(event.x(), event.y());
            if (mentioned.isPresent())
                follow(mentioned.get());
            else if (pages.peek().overClose(event.x(), event.y()))
                pages.pop();
            else if (pages.peek().overPin(event.x(), event.y()))
            {
                pages.peek().togglePin();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pages.peek().pinnedNow() ? 1.4F : 0.8F));
            }
            else if (pages.peek().overShare(event.x(), event.y()))
            {
                pages.peek().share();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2F));
            }
            else
                pages.peek().linkAt(event.x(), event.y()).ifPresent(this::openPage);
            return true;
        }

        // The card takes the click, so nothing under it is pressed through it
        if (underCard(event.x(), event.y()))
            return true;

        // A right press on an astra takes back what waits on its orbit
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT)
        {
            var astra = hoveredAstra(event.x(), event.y());
            if (astra.isPresent())
            {
                withdrawAstra(astra.get());
                return true;
            }
        }

        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT)
            return super.mouseClicked(event, doubleClick);

        var unlock = unlockSlots.stream().filter(slot -> slot.bounds().contains(event.x(), event.y())).findFirst();
        if (unlock.isPresent())
        {
            lastClicked = null;
            switch (unlock.get().kind())
            {
                case LITANY -> openLitanyPage(unlock.get().item());
                case RITES -> openRitesPage(unlock.get().item());
                case PATTERN -> pinPattern(unlock.get().item());
                case ITEM -> openPage(unlock.get().item());
            }
            return true;
        }

        var mentioned = ResearchText.linkAt(font, detailLines, event.x(), event.y());
        if (mentioned.isPresent())
        {
            follow(mentioned.get());
            return true;
        }

        if (actionButton.visible && actionButton.isMouseOver(event.x(), event.y()))
        {
            lastClicked = null;
            return super.mouseClicked(event, doubleClick);
        }
        if (covenantName.visible && covenantName.isMouseOver(event.x(), event.y()))
            return super.mouseClicked(event, doubleClick);
        if (covenantName.visible)
            finishRenaming(true);
        if (covenantOpen && covenantBounds != null && covenantBounds.contains(event.x(), event.y()))
        {
            covenantPlate.click(event.x(), event.y());
            return true;
        }
        if (overTablet(event.x(), event.y()))
            return true;

        if (pinnedShown() && pinnedGlyph().contains(event.x(), event.y()))
        {
            PinnedPage.unpin();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8F));
            lastClicked = null;
            return true;
        }

        if (!reading && covenantGlyph().contains(event.x(), event.y()))
        {
            covenantOpen = !covenantOpen;
            discoveriesOpen = false;
            fedOpen = false;
            selected = null;
            lastClicked = null;
            return true;
        }

        if (!visiting() && discoveryGlyph().contains(event.x(), event.y()))
        {
            discoveriesOpen = !discoveriesOpen;
            covenantOpen = false;
            fedOpen = false;
            selected = null;
            lastClicked = null;
            return true;
        }

        if (!snapshot.fed().isEmpty() && fedGlyph().contains(event.x(), event.y()))
        {
            fedOpen = !fedOpen;
            discoveriesOpen = false;
            covenantOpen = false;
            selected = null;
            lastClicked = null;
            return true;
        }

        if (overInsightButton(event.x(), event.y()))
        {
            lastClicked = null;
            return super.mouseClicked(event, doubleClick) || true;
        }

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && eyeHovered(event.x(), event.y()))
        {
            selected = null;
            turnTo(map.page() == ResearchPage.EYE ? ResearchPage.STAR : ResearchPage.EYE, true);
            return true;
        }

        var astra = hoveredAstra(event.x(), event.y());
        if (astra.isPresent())
        {
            lastClicked = null;
            feedAstra(astra.get());
            return true;
        }

        var node = map.nodeAt(event.x(), event.y());
        if (node.isPresent())
        {
            // The game calls any two quick clicks a double click, wherever they landed
            boolean again = node.get().equals(lastClicked);
            lastClicked = node.get();
            selected = node.get();
            fedOpen = false;
            discoveriesOpen = false;
            covenantOpen = false;
            if (doubleClick && again)
                act();
            return true;
        }

        lastClicked = null;
        if (event.x() >= left && event.x() < right)
        {
            pressX = event.x();
            pressY = event.y();
            panning = false;
            return true;
        }

        selected = null;
        fedOpen = false;
        discoveriesOpen = false;
        covenantOpen = false;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY)
    {
        if (Double.isNaN(pressX) || event.button() != InputConstants.MOUSE_BUTTON_LEFT)
            return super.mouseDragged(event, dragX, dragY);

        if (!panning && Math.hypot(event.x() - pressX, event.y() - pressY) >= PAN_SLOP)
        {
            panning = true;
            map.panBy(event.x() - pressX, event.y() - pressY);
        }
        else if (panning)
            map.panBy(dragX, dragY);
        rememberPan();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        if (Double.isNaN(pressX) || event.button() != InputConstants.MOUSE_BUTTON_LEFT)
            return super.mouseReleased(event);

        if (!panning)
        {
            selected = null;
            fedOpen = false;
            discoveriesOpen = false;
            covenantOpen = false;
        }
        pressX = Double.NaN;
        panning = false;
        return true;
    }

    /** Lets the map rest where it does when first opened, for tests that pan it. */
    public static void resetPan()
    {
        PANS.clear();
    }

    /** Turns the repository back to the eye's face for the next time it opens, for tests that start from it. */
    public static void resetFace()
    {
        face = ResearchPage.EYE;
    }

    private void rememberPan()
    {
        PANS.put(map.page(), new double[] { map.panX(), map.panY() });
    }

    /** Brings what was just chosen into view, for a choice made where the map was not looked at, from the keyboard or a link. */
    private void choose(Identifier research)
    {
        // A name being written on the covenant is not thrown away by a reveal that comes in meanwhile
        if (research != null && covenantName.visible)
            return;
        // A research on a face that cannot be turned to yet is never chosen
        if (research != null && !bringFace(research))
            return;
        selected = research;
        if (research != null)
        {
            // A research chosen late, as a reveal answered after the tablet opened, or from the keyboard, shows alone rather than under another plate
            discoveriesOpen = false;
            fedOpen = false;
            covenantOpen = false;
            map.reveal(research);
            rememberPan();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (!modal() && underCard(mouseX, mouseY))
            return true;
        if (guide != null && sceneView == null)
        {
            guide.scroll(mouseX, mouseY, scrollY);
            return true;
        }
        if (!pages.isEmpty() && sceneView == null && pages.peek().scrollSide(mouseX, mouseY, scrollY))
            return true;
        if (detailScrollMax > 0 && detailBounds != null && detailBounds.contains(mouseX, mouseY))
        {
            detailScroll = Math.clamp(detailScroll - (int) Math.signum(scrollY) * DETAIL_SCROLL, 0, detailScrollMax);
            return true;
        }
        if (fedOpen && fedBounds != null && fedBounds.contains(mouseX, mouseY))
        {
            fedScroll -= (int) Math.signum(scrollY);
            return true;
        }
        if (discoveriesOpen && discoveryBounds != null && discoveryBounds.contains(mouseX, mouseY))
        {
            discoveryScroll -= (int) Math.signum(scrollY);
            return true;
        }
        if (covenantOpen && covenantBounds != null && covenantBounds.contains(mouseX, mouseY))
        {
            covenantPlate.scroll(-(int) Math.signum(scrollY), covenant, covenantShown);
            return true;
        }
        if (map.canPan() && !modal() && mouseX >= left && mouseX < right && !overTablet(mouseX, mouseY))
        {
            // The wheel pans down and up, and across with shift held, as a trackpad's sideways scroll does
            boolean across = minecraft.hasShiftDown();
            map.panBy((across ? scrollY : scrollX) * PAN_STEP, across ? 0 : scrollY * PAN_STEP);
            rememberPan();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * Up and down walk the frontier, Enter acts on what is selected, R refines an insight, and Escape lets go of a tablet before it leaves the screen.
     */
    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (search.focused())
        {
            search.keyPressed(event);
            if (!search.focused() && getFocused() == search.field)
                setFocused(null);
            return true;
        }
        if (event.key() == InputConstants.KEY_F && controlHeld(event) && sceneView == null && (covenantName == null || !covenantName.visible))
        {
            guide = null;
            pages.clear();
            focusSearch();
            return true;
        }
        if (covenantName != null && covenantName.visible)
        {
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)
                finishRenaming(true);
            else if (event.key() == InputConstants.KEY_ESCAPE)
                finishRenaming(false);
            else
                covenantName.keyPressed(event);
            return true;
        }
        if (covenantOpen && sceneView == null && guide == null && pages.isEmpty())
        {
            switch (event.key())
            {
                case InputConstants.KEY_UP ->
                {
                    covenantPlate.moveFocus(-1, covenant, covenantShown);
                    return true;
                }
                case InputConstants.KEY_DOWN ->
                {
                    covenantPlate.moveFocus(1, covenant, covenantShown);
                    return true;
                }
                case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER ->
                {
                    if (covenantPlate.hasFocus(covenant, covenantShown))
                    {
                        covenantPlate.pressFocused(covenant, covenantShown);
                        return true;
                    }
                }
                default ->
                {
                }
            }
        }
        if (sceneView != null)
        {
            if (event.key() == InputConstants.KEY_ESCAPE)
                stepBack();
            else
                sceneView.keyPressed(event.key());
            return true;
        }

        if (guide != null)
        {
            if (event.key() == InputConstants.KEY_ESCAPE)
                stepBack();
            return true;
        }

        if (!pages.isEmpty())
        {
            if (event.key() == InputConstants.KEY_ESCAPE)
                stepBack();
            else if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)
                act();
            return true;
        }

        switch (event.key())
        {
            case InputConstants.KEY_ESCAPE ->
            {
                if (stepBack())
                    return true;
            }
            case InputConstants.KEY_UP ->
            {
                moveSelection(-1);
                return true;
            }
            case InputConstants.KEY_DOWN ->
            {
                moveSelection(1);
                return true;
            }
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER ->
            {
                if (getFocused() == null)
                {
                    act();
                    return true;
                }
            }
            case InputConstants.KEY_R ->
            {
                refine();
                return true;
            }
            default ->
            {
            }
        }
        return super.keyPressed(event);
    }

    /** Whether a research shows only as a shadow, for tests. */
    public boolean isShadow(Identifier id)
    {
        return tree.containsKey(id) && shadowed(id, tree.get(id), tree);
    }

    /** Whether a research can be revealed or is known, rather than hidden or a shadow, for tests. */
    public boolean isShown(Identifier id)
    {
        return tree.containsKey(id) && stateOf(id, tree.get(id)) != NodeState.HIDDEN;
    }

    /** How many researches the map is playing as just revealed or finished, for tests. */
    public int bloomCount()
    {
        return map.bloomCount();
    }

    public int[] nodePosition(Identifier id)
    {
        return new int[] { map.nodeX(id), map.nodeY(id) };
    }

    /**
     * Pans the map until a research lies at a point of the screen, as near as the map lets it, for tests.
     *
     * @return how far from the point it ended up, in GUI pixels along each axis, at most
     */
    public int panNodeTo(Identifier id, int x, int y)
    {
        int dx = x - map.nodeX(id);
        int dy = y - map.nodeY(id);
        map.panBy(dx, dy);
        if (Math.abs(x - map.nodeX(id)) + Math.abs(y - map.nodeY(id)) > Math.abs(dx) + Math.abs(dy))
            map.panBy(-2D * dx, -2D * dy);
        return Math.max(Math.abs(x - map.nodeX(id)), Math.abs(y - map.nodeY(id)));
    }

    public int[] insightPosition()
    {
        return new int[] { insightButton.getX() + insightButton.getWidth() / 2, insightButton.getY() + insightButton.getHeight() / 2 };
    }

    public int[] readoutPosition()
    {
        var readout = readoutBounds();
        return new int[] { readout.x() + readout.width() / 2, readout.y() + readout.height() / 2 };
    }

    public int mawStage()
    {
        return map.mawStage();
    }

    /** Selects a research and brings it into view, for tests that open what its tablet offers. */
    public void show(Identifier research)
    {
        lastClicked = null;
        choose(research);
    }

    /** Lets go of whatever is selected, for tests that capture the bare map. */
    public void deselect()
    {
        selected = null;
        lastClicked = null;
    }

    public int[] eyePosition()
    {
        return new int[] { map.eyeX(), map.eyeY() };
    }

    /** The face the map is turned to, for tests. */
    public ResearchPage face()
    {
        return map.page();
    }

    /** Whether the map shows a research on the face it is turned to, for tests. */
    public boolean showsOnFace(Identifier id)
    {
        return map.shows(id);
    }

    /** Whether a research is kept from the player, its place on the map left dark, for tests. */
    public boolean hides(Identifier id)
    {
        return stateOf(id, tree.get(id)) == NodeState.HIDDEN;
    }

    /** Where a constellation's astra stands on screen, or nowhere when it isn't shown, for tests. */
    public int[] astraPosition(Identifier constellation)
    {
        return map.astraCenter(Constellation.of(constellation)).orElse(null);
    }

    /** A constellation's astra as the screen shows it now, for tests. */
    public Astra shownAstra(Identifier constellation)
    {
        return astraNow(Constellation.of(constellation));
    }

    /** Whether the research tablet lies over a constellation's astra, for tests. */
    public boolean coversAstra(Identifier constellation)
    {
        var center = map.astraCenter(Constellation.of(constellation));
        return center.isPresent() && detailBounds != null && detailBounds.contains(center.get()[0], center.get()[1]);
    }

    /** Whether the action plate can be pressed, for tests. */
    public boolean actionActive()
    {
        return actionButton.active;
    }

    public int[] actionPosition()
    {
        return new int[] { actionButton.getX() + actionButton.getWidth() / 2, actionButton.getY() + actionButton.getHeight() / 2 };
    }

    public Component actionMessage()
    {
        return actionButton.getMessage();
    }

    public int[] discoveryGlyphPosition()
    {
        var glyph = discoveryGlyph();
        return new int[] { glyph.x() + GLYPH_SIZE / 2, glyph.y() + GLYPH_SIZE / 2 };
    }

    public int[] covenantGlyphPosition()
    {
        var glyph = covenantGlyph();
        return new int[] { glyph.x() + GLYPH_SIZE / 2, glyph.y() + GLYPH_SIZE / 2 };
    }

    public int @org.jspecify.annotations.Nullable [] covenantActionPosition(String key)
    {
        return covenantPlate.actionPosition(key);
    }

    public @org.jspecify.annotations.Nullable String covenantFocusedId()
    {
        return covenantPlate.focusedId();
    }

    public boolean covenantOpen()
    {
        return covenantOpen && covenantBounds != null;
    }

    /** A spot on the map with nothing on it, no research, glyph or tablet, for tests that click the bare map. */
    public int @org.jspecify.annotations.Nullable [] bareMapPosition()
    {
        for (int row = 24; row < height - 24; row += 8)
        {
            for (int column = left + 8; column < right - 8; column += 8)
            {
                int x = column;
                int y = row;
                if (map.nodeAt(x, y).isEmpty() && !overTablet(x, y) && !covenantGlyph().contains(x, y) && !discoveryGlyph().contains(x, y) && !pinnedGlyph().contains(x, y)
                    && !fedGlyph().contains(x, y) && !insightButton.isMouseOver(x, y)
                    && unlockSlots.stream().noneMatch(slot -> slot.bounds().contains(x, y)))
                    return new int[] { x, y };
            }
        }
        return null;
    }

    public boolean discoveriesOpen()
    {
        return discoveriesOpen && discoveryBounds != null;
    }

    /** The middle of the pinned page's glyph, for tests that unpin it from the repository. */
    public int[] pinnedPosition()
    {
        var glyph = pinnedGlyph();
        return new int[] { glyph.x() + GLYPH_SIZE / 2, glyph.y() + GLYPH_SIZE / 2 };
    }

    public int[] extractedPosition()
    {
        var glyph = fedGlyph();
        return new int[] { glyph.x() + GLYPH_SIZE / 2, glyph.y() + GLYPH_SIZE / 2 };
    }

    public int[] scenePosition(String part, int step)
    {
        return switch (part)
        {
            case "expand" -> sceneView.expandPosition();
            case "close" -> sceneView.closePosition();
            case "play" -> sceneView.playPosition();
            case "mark" -> sceneView.markPosition(step);
            default -> sceneView.stageCenter();
        };
    }

    public boolean unlockTaken(int index)
    {
        return unlockSlots.get(index).taken();
    }

    public int[] unlockPosition(int index)
    {
        var bounds = unlockSlots.get(index).bounds();
        return new int[] { bounds.x() + 8, bounds.y() + 8 };
    }

    /** The slot of something the selected research gives, by its id, or null when it is out of view, for tests. */
    public int @Nullable [] unlockPosition(Identifier given)
    {
        for (int index = 0; index < unlockSlots.size(); index++)
            if (unlockSlots.get(index).item().equals(given))
                return unlockPosition(index);
        return null;
    }

    /** Where the selected research's text names the crystal habits guide, for tests. */
    public Optional<int[]> detailGuideMentionPosition()
    {
        return ResearchText.positionOf(font, detailLines, new ResearchText.Link(ResearchText.LinkKind.GUIDE, ResearchGuides.CRYSTAL_HABITS), width);
    }

    public boolean guideOpen()
    {
        return guide != null;
    }

    public Optional<int[]> guideCellPosition(net.voxelindustry.voidheart.common.content.crystal.CrystalHabit habit, net.voxelindustry.voidheart.common.content.crystal.CrystalKind kind)
    {
        return guide == null ? Optional.empty() : guide.cellPosition(habit, kind);
    }

    public int[] guideClosePosition()
    {
        return guide.closePosition();
    }

    public int[] guidePinPosition()
    {
        return guide.pinPosition();
    }

    public Optional<int[]> pageMentionPosition(Identifier research)
    {
        return pages.peek().mentionPosition(new ResearchText.Link(false, research));
    }

    public Optional<int[]> pageItemMentionPosition(Identifier item)
    {
        return pages.peek().mentionPosition(new ResearchText.Link(true, item));
    }

    public Identifier pageItem()
    {
        return pages.isEmpty() ? null : pages.peek().item();
    }

    public int[] pagePinPosition()
    {
        return pages.peek().pinPosition();
    }

    /** The middle of the open page's share button, for tests. */
    public int[] pageSharePosition()
    {
        return pages.peek().sharePosition();
    }

    public int[] guideSharePosition()
    {
        return guide.sharePosition();
    }

    /** The middle of the first temper shard on the litany's page open, if it shows any. */
    public Optional<int[]> pageCrystalPosition()
    {
        return pages.peek().crystalPosition();
    }

    public int[] pageSlotPosition(Identifier item)
    {
        return pages.peek().slotPosition(item);
    }

    public boolean conceals(Identifier item)
    {
        return concealedIn(item).isPresent();
    }

    /** Whether the open page's side column cuts sections off its foot, for game tests. */
    public boolean pageSideCut()
    {
        return pages.peek().sideCut();
    }

    public List<int[]> pageRiteIconPositions()
    {
        return pages.peek().riteIconPositions();
    }

    public int[] pageClosePosition()
    {
        return pages.peek().closePosition();
    }

    public boolean actionVisible()
    {
        return actionButton.visible;
    }

    public boolean sceneOpen()
    {
        return sceneView != null;
    }

    public boolean sceneFullScreen()
    {
        return sceneView != null && sceneView.fullScreen();
    }

    public boolean scenePaused()
    {
        return sceneView != null && sceneView.paused();
    }

    public int sceneStep()
    {
        return sceneView == null ? -1 : sceneView.currentStep();
    }

    public int sceneSteps()
    {
        return sceneView == null ? 0 : sceneView.steps();
    }

    /** What the open scene shows at the tick it stands on, for a test to check without reading the picture. */
    public net.voxelindustry.voidheart.client.scene.SceneFrame sceneFrame()
    {
        return sceneView.frame();
    }

    /** Opens a research's scene whatever is selected, so that a test can look at each of them without walking the map. */
    public void showScene(Identifier research)
    {
        openScene(research);
    }

    /** Where a point of the scene's world is drawn. */
    public int[] scenePoint(double x, double y, double z)
    {
        return sceneView.pointPosition(x, y, z);
    }

    /** What the scene names under the pointer, null for nothing. */
    public String sceneNameAt(int[] position)
    {
        var name = sceneView.tooltip(position[0], position[1]);
        return name == null ? null : name.getString();
    }

    /** Where a scene's tab is drawn, for a test to click it. */
    public int[] sceneTabCentre(int index)
    {
        return sceneView.tabCentre(index);
    }

    public int sceneTab()
    {
        return sceneView == null ? -1 : sceneView.shownScene();
    }

    public int sceneTabs()
    {
        return sceneView == null ? 0 : sceneView.scenes();
    }

    /** Holds the scene still on the end of a step, so that a test can look at it. */
    public void holdScene(int step)
    {
        sceneView.holdAtEndOf(step);
    }

    /** Holds the scene still a number of ticks into a step. */
    public void holdScene(int step, int offset)
    {
        sceneView.holdAt(step, offset);
    }

    /** Holds the scene still a number of ticks into a step, seen from the given camera. */
    public void holdScene(int step, int offset, net.voxelindustry.voidheart.client.scene.SceneView view)
    {
        sceneView.holdAt(step, offset, view);
    }

    /** Every research description and item page as it would be shown, by key. */
    /** Control, or Command on macOS, read from the event and from the keyboard both, since a key sent alone may come without its modifiers. */
    private static boolean controlHeld(KeyEvent event)
    {
        return event.hasControlDownWithQuirk() || InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
    }

    private void focusSearch()
    {
        search.focus();
        setFocused(search.field);
    }

    private static Identifier constellationId(Constellation constellation)
    {
        return constellation.id();
    }

    private static Constellation constellationOf(Identifier id)
    {
        return Constellation.of(id);
    }

    /**
     * What the search may find, read from what the screen shows now: shown constellations, researches shown by name with the text the tablet would
     * give them, the pages of their items and their litanies. An unread research gives its name alone, and a hidden one gives nothing.
     */
    private ResearchSearch searchIndex()
    {
        var entries = new ArrayList<ResearchSearch.Entry>();
        var shownConstellations = new TreeSet<Constellation>();
        var items = new HashSet<Identifier>();
        var litanies = new HashSet<Identifier>();
        tree.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
        {
            var id = entry.getKey();
            var research = entry.getValue();
            var state = stateOf(id, research);
            if (state == NodeState.HIDDEN)
                return;
            if (research.constellation().isNamed())
                shownConstellations.add(research.constellation());
            boolean unknown = state == NodeState.UNKNOWN;
            if (!unknown || named(research))
                entries.add(new ResearchSearch.Entry(ResearchSearch.Kind.RESEARCH, id, Component.translatable(Research.nameKey(id)).getString(),
                        unknown ? "" : described(Research.descriptionKey(id)).getString()));
            Stream.concat(research.unlocks().stream(), research.pages().stream())
                    .filter(item -> BuiltInRegistries.ITEM.containsKey(item) && !notYetFound(item) && hasPage(item) && items.add(item))
                    .forEach(item -> entries.add(new ResearchSearch.Entry(ResearchSearch.Kind.ITEM, item,
                            new ItemStack(BuiltInRegistries.ITEM.getValue(item)).getHoverName().getString(), described(ResearchItemPage.pageKey(item)).getString())));
            if (!unknown)
                research.litanies().stream().filter(litanies::add).forEach(litany -> entries.add(new ResearchSearch.Entry(ResearchSearch.Kind.LITANY, litany,
                        Litanies.name(litany).getString(), litanyText(litany).getString())));
        });
        shownConstellations.forEach(constellation -> entries.add(new ResearchSearch.Entry(ResearchSearch.Kind.CONSTELLATION, constellationId(constellation),
                Component.translatable(constellation.nameKey()).getString(), "")));
        return new ResearchSearch(entries);
    }

    private void searchIcon(GuiGraphicsExtractor graphics, ResearchSearch.Entry entry, int x, int y)
    {
        switch (entry.kind())
        {
            case RESEARCH -> graphics.item(new ItemStack(BuiltInRegistries.ITEM.getValue(tree.get(entry.id()).icon())), x, y);
            case ITEM -> graphics.item(new ItemStack(BuiltInRegistries.ITEM.getValue(entry.id())), x, y);
            case LITANY -> graphics.item(new ItemStack(RuneContent.RUNE_STAFF), x, y);
            case CONSTELLATION ->
            {
                int inset = (16 - ResearchMapView.SIGIL_SIZE) / 2;
                ResearchMapView.sigil(graphics, constellationOf(entry.id()), x + inset, y + inset, 255);
            }
        }
    }

    private int searchColor(ResearchSearch.Entry entry)
    {
        return switch (entry.kind())
        {
            case RESEARCH -> switch (stateOf(entry.id(), tree.get(entry.id())))
            {
                case DONE -> KNOWN_COLOR;
                case ACTIVE -> ACTIVE_COLOR;
                case UNKNOWN -> MUTED_COLOR;
                default -> FRONTIER_COLOR;
            };
            case CONSTELLATION -> 0xFF000000 | ConstellationLook.of(constellationOf(entry.id())).rgb();
            case ITEM -> TEXT_COLOR;
            case LITANY -> FRONTIER_COLOR;
        };
    }

    /** Opens what the search found: an item's or a litany's page, a research on the map, or a constellation's island. */
    private void openFound(ResearchSearch.Entry entry)
    {
        setFocused(null);
        switch (entry.kind())
        {
            case ITEM -> openPage(entry.id());
            case LITANY -> openLitanyPage(entry.id());
            case RESEARCH -> showOnMap(entry.id());
            case CONSTELLATION ->
            {
                var constellation = constellationOf(entry.id());
                tree.entrySet().stream().filter(found -> found.getValue().constellation() == constellation).map(Map.Entry::getKey).sorted().findFirst()
                        .ifPresent(this::bringFace);
                selected = null;
                map.revealConstellation(constellation);
                rememberPan();
            }
        }
    }

    /** The search plate, for tests. */
    public int[] searchPosition()
    {
        var plate = search.plate();
        return new int[] { plate.x() + plate.width() / 2, plate.y() + plate.height() / 2 };
    }

    /** What the search shows for its query, for tests. */
    public List<ResearchSearch.Hit> searchHits()
    {
        return search.hits();
    }

    public boolean searchFocused()
    {
        return search.focused();
    }

    public String searchQuery()
    {
        return search.field.getValue();
    }

    /** @return the suggestion the search shows after its caret, for tests */
    public String searchHint()
    {
        return search.hint();
    }

    public Map<String, String> describedTexts()
    {
        var texts = new TreeMap<String, String>();
        texts.put(LITANY_ABOUT, described(LITANY_ABOUT).getString());
        texts.put(GRAVEN_ABOUT, described(GRAVEN_ABOUT).getString());
        tree.forEach((id, research) ->
        {
            texts.put(Research.descriptionKey(id), described(Research.descriptionKey(id)).getString());
            research.unlocks().forEach(item -> texts.put(ResearchItemPage.pageKey(item), described(ResearchItemPage.pageKey(item)).getString()));
            research.pages().forEach(item -> texts.put(ResearchItemPage.pageKey(item), described(ResearchItemPage.pageKey(item)).getString()));
            research.litanies().forEach(litany -> texts.put(litanyKey(litany), described(litanyKey(litany)).getString()));
            if (!RecipeSheet.ritesOf(recipeSheets, id, research.recipes()).isEmpty())
                texts.put(ritesKey(id), described(ritesKey(id)).getString());
        });
        return texts;
    }

    /** The researches the face shown has on its map, but for the hidden ones, for tests. */
    public List<Identifier> shownNodes()
    {
        return tree.entrySet().stream().filter(entry -> map.shows(entry.getKey()) && stateOf(entry.getKey(), entry.getValue()) != NodeState.HIDDEN)
                .map(Map.Entry::getKey).sorted().toList();
    }

    private static boolean overlaps(Bounds first, Bounds second)
    {
        return first != null && second != null
                && first.x() < second.x() + second.width() && second.x() < first.x() + first.width()
                && first.y() < second.y() + second.height() && second.y() < first.y() + first.height();
    }

    public boolean cardOverlapsDetail()
    {
        return overlaps(cardBounds, detailBounds);
    }

    public boolean detailShown()
    {
        return detailBounds != null;
    }

    /** The detail tablet as x, y, width and height, or null while none shows. */
    public int @org.jspecify.annotations.Nullable [] detailRect()
    {
        return detailBounds == null ? null : new int[] { detailBounds.x(), detailBounds.y(), detailBounds.width(), detailBounds.height() };
    }

    /** How far the detail tablet's text is scrolled, and how far it can be. */
    public int[] detailScroll()
    {
        return new int[] { detailScroll, detailScrollMax };
    }

    public int @org.jspecify.annotations.Nullable [] cardCenter()
    {
        return cardBounds == null ? null : new int[] { cardBounds.x() + cardBounds.width() / 2, cardBounds.y() + cardBounds.height() / 2 };
    }

    public boolean cardOpen()
    {
        return cardOpen >= 1;
    }

    public boolean cardClosed()
    {
        return cardOpen <= 0;
    }

    public Identifier selected()
    {
        return selected;
    }

    private void moveSelection(int by)
    {
        var order = new ArrayList<Identifier>();
        // Stepping keeps to the face shown, as the frontier does, rather than turning the map over to what runs on the other one
        snapshot.active().filter(map::shows).ifPresent(order::add);
        order.addAll(frontier);
        if (order.isEmpty())
            return;

        fedOpen = false;
        discoveriesOpen = false;
        choose(order.get(Math.clamp(order.indexOf(selected) + by, 0, order.size() - 1)));
    }

    @Override
    public void removed()
    {
        if (reading && ClientPlayNetworking.canSend(KnowledgePayloads.Reading.TYPE))
            ClientPlayNetworking.send(new KnowledgePayloads.Reading(false));
        // A mate's tree must not pass for the reader's own once the visit ends: nothing is read from it until the server sends theirs again
        if (!reading && visiting())
        {
            snapshot = KnowledgePayloads.Snapshot.EMPTY;
            visit = KnowledgePayloads.Visit.NONE;
        }
        // Closed onto anything but the screen beneath, that screen closes too, and is told so as it would have been when this one opened
        if (reading && parent != null && !returningToParent)
            parent.removed();
        minecraft.getTextureManager().release(VOID_A);
        minecraft.getTextureManager().release(VOID_B);
        super.removed();
    }

    /**
     * Points out the items a repository would feed on, what the next one would yield and how drained that kind of item is.
     */
    public static void appendKnowledgeTooltip(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines)
    {
        appendKnowledgeLines(stack, lines);
    }

    private static void appendKnowledgeLines(ItemStack stack, List<Component> lines)
    {
        double value = Knowledge.valueOf(stack);
        if (value <= 0)
            return;

        int fed = KnowledgeMath.feedSteps(snapshot.fed().getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()), 0D));
        var exhaustion = KnowledgeMath.exhaustion(fed);
        var state = Component.translatable("voidheart.knowledge.exhaustion." + exhaustion.name().toLowerCase(Locale.ROOT));
        if (exhaustion == KnowledgeMath.Exhaustion.SPENT)
        {
            lines.add(state.withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        double yield = Math.round(value * KnowledgeMath.feedMultiplier(fed) * 10) / 10D;
        lines.add(Component.translatable("voidheart.knowledge.yield", yield == Math.rint(yield) ? wholeNumber(yield) : String.format(Locale.ROOT, "%.1f", yield)).withStyle(ChatFormatting.DARK_AQUA));
        lines.add(state.withStyle(ChatFormatting.GRAY));
    }
}
