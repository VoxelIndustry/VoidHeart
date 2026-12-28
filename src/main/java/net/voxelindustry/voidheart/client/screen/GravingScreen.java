package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.minecraft.world.entity.player.Inventory;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingPrice;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPattern;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPatterns;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.LitanyLayout;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import java.util.LinkedHashMap;
import java.util.Map;
import net.voxelindustry.voidheart.common.content.rune.RuneForetelling;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Locale;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;

/**
 * The Graving Table's grid over the player's inventory, cut in the same slab as the apparatus grid. A memoriam slate lies in a torn hole lit from below; on the
 * tablet beside it sit the socket for the slate or staff, the rune's weight against what the player bears, the table's four essence vials, and the glyphs the
 * player knows, a row for each role. The Foresight films the rune in a slab of its own on the left, as wide as the screen leaves it, a Graven Tablet's graph
 * stands between the two, and the hoard's stock hangs on the right.
 * <p>
 * Laid glyphs are their characters of the Kernacian script cut into the slate at full resolution, one character a cell, with a rim glistening round each piece
 * so it reads as one block. Palette icons stay small and flat, so the two never look alike. The pointer over the slate shines like a projector: strokes near
 * it brighten and glint.
 * <p>
 * A picked glyph follows the cursor over the grid, turned with R, a right click or the wheel, and a click lays it, paying its price. A shift click lifts a laid
 * glyph off for nothing. Each edit runs on the client at once and on the server through a menu button.
 * <p>
 * Per frame, at worst: a 6x6 slate of carved cells, each a few dozen merged pixel runs, the rims of its pieces pixel by pixel, 41 chips and a few lines of text.
 * The slab is baked once per resize and the carvings once per screen.
 */
public class GravingScreen extends AbstractContainerScreen<GravingMenu>
{
    static final int         PANEL_W   = 260;
    private static final int PANEL_H   = 240;
    private static final int PAD       = 8;
    private static final int TITLE_Y   = 8;
    private static final int WELL_X    = PAD;
    private static final int WELL_Y    = 20;
    private static final int WELL      = 108;
    private static final int WELL_RIM  = 4;
    static final int CELL      = RuneCarving.SIZE;
    static final int         TABLET_X  = WELL_X + WELL + 6;
    private static final int TABLET_W  = PANEL_W - TABLET_X - PAD;
    private static final int TABLET_H  = 122;
    private static final int WHISPER_Y = WELL_Y + TABLET_H + 3;
    private static final int TEAR      = 3;

    private static final int BAR_X      = 30;
    private static final int LABEL_Y    = 3;
    private static final int BAR_Y      = 13;
    private static final int BAR_H      = 5;
    private static final int NOTCH      = 5;
    private static final int VIALS_Y    = 21;
    private static final int VIAL_W     = 10;
    private static final int VIAL_H     = 10;
    /** One pixel, so the six wider vials leave the Lift button room for its word. */
    private static final int VIAL_GAP   = 1;
    /** A table vial is its essence's icon, shaded from the top by what its tank lacks. */
    private static final int VIAL_ICON  = 8;
    private static final int VIAL_SHADE = 0xB8080510;
    private static final int PALETTE_Y  = 35;
    private static final int PALETTE_INSET = 6;
    private static final int PALETTE_W  = TABLET_W - 2 * PALETTE_INSET;
    /** Height the palette may fill, down to the tablet's foot. */
    private static final int PALETTE_ROOM = TABLET_H - PALETTE_Y - 3;
    private static final int ROLE_LABEL_H = 9;
    private static final int ROLE_GAP     = 2;
    private static final int ROLE_RULE_LEAST = 6;
    /**
     * The sizes the palette's chips come in, largest first: the first whose rows fit the tablet is used, so the few glyphs a newcomer knows show large and
     * named by role, and a full palette falls back to the small chips.
     */
    private static final ChipSize[] CHIP_SIZES = {
            new ChipSize(24, 14, 2, 2, 3, true),
            new ChipSize(20, 10, 2, 2, 2, true),
            new ChipSize(24, 14, 2, 2, 3, false),
            new ChipSize(20, 10, 2, 2, 2, false),
            new ChipSize(16, 10, 1, 1, 1, false),
            new ChipSize(16, 10, 1, 0, 1, false),
            // Seven to a row, so a palette of every glyph, the profane ones too, still fits the tablet
            new ChipSize(15, 10, 0, 0, 1, false)
    };
    /** How far a glyph the player can't pay for fades: its back and rim, while its mark stays readable. */
    private static final int LACK_MARK_ALPHA = 0xE0;
    private static final int LACK_NOTCH      = 3;
    private static final String ELLIPSIS     = "…";
    static final int SLATE_LIP  = 4;
    private static final int SIDE_GAP     = 3;
    /** Room kept clear at the screen's edges. */
    private static final int MARGIN       = 4;
    /** The Foresight's slab on the left: no narrower than this, or it gives way to an icon on the table, and no wider. */
    private static final int FORESIGHT_MIN = 140;
    private static final int FORESIGHT_MAX = 280;
    private static final int SIDE_W       = 92;
    private static final int SIDE_TABLET  = 7;
    private static final int PLATE        = 18;
    private static final int PLATE_GAP    = 0;
    private static final int PLATES_ROW   = 4;
    private static final int SECTION_GAP  = 6;
    private static final int LABEL_H      = 11;
    private static final int RESERVE_VIAL_W = 12;
    private static final int RESERVE_VIAL_H = 22;
    /** The reserve's vials stand three to a row, so the amounts under them have room. */
    private static final int RESERVE_ROW    = 3;
    private static final int RESERVE_GAP    = 12;
    private static final int RESERVE_ICON   = 8;
    private static final int RESERVE_ROW_H  = RESERVE_VIAL_H + 14;
    /** The hoard's slab is only as tall as what it shows. */
    /** Rows of stock plates: the ink and one shard per crystal-backed temper, {@link #PLATES_ROW} to a row. */
    private static final int STOCK_ROWS     = (1 + (int) java.util.Arrays.stream(net.voxelindustry.voidheart.common.content.rune.BuiltInGlyph.values())
            .filter(glyph -> glyph.role() == GlyphRole.TEMPER && glyph.habit() != null).count() + PLATES_ROW - 1) / PLATES_ROW;
    private static final int SIDE_H         = WELL_Y + 4 + LABEL_H + STOCK_ROWS * PLATE + SECTION_GAP + LABEL_H + RESERVE_ROW_H + RESERVE_VIAL_H + 12 + 4 + 10;
    /** Reserve shown full at this much essence, since the reserve's own room isn't synced. */
    private static final int RESERVE_SHOWN = 2_000;
    private static final int DRAWN_COLOR  = 0xFF7CE8D6;

    // The Graven Tablet's graph, on a slab left of the table's, or in the hoard's place where the screen is too narrow for both
    private static final int GRAPH_W      = SIDE_W;
    private static final int GRAPH_H      = 228;
    private static final int GRAPH_FIELD  = 128;
    static final int         NODE         = 16;
    private static final int ARROW        = 4;
    private static final int GRAPH_LIFT_W = 70;
    private static final int GRAPH_LIFT_H = 14;
    static final int         EDGE_COLOR   = 0xFF4FA89A;

    /** A pattern's plate in the list an empty tablet's field shows. */
    private static final int PATTERN_H    = 13;
    private static final int PATTERN_GAP  = 1;

    // Narrower than the table and the graph side by side, the two take turns under a pair of tabs above the slab
    private static final int TABBED_BELOW = PANEL_W + SIDE_GAP + GRAPH_W;
    private static final int TAB_H        = 13;
    private static final int TAB_MIN_W    = 40;
    private static final int TAB_GAP      = 2;

    static final int PLATE_COLOR   = 0xFF0B0810;
    static final int CELL_BACK     = 0xC0130D16;
    static final int CELL_LINE     = 0xFF2A2038;
    private static final int SLOT_BACK     = 0xF40B0810;
    private static final int OUTLINE_COLOR = 0xFF040208;
    private static final int GHOST_ALPHA   = 0xB0;
    static final int         FITS_COLOR    = 0xFF7CE8D6;
    private static final int PICKED_COLOR  = 0xFFEDE6FF;
    private static final int WEIGHT_COLOR  = 0xFFC9B2F2;
    private static final int ADDED_COLOR   = 0xFF8E78B8;
    private static final int BAR_BACK      = 0xFF08050C;
    private static final int NOTCH_COLOR   = 0xFF2A2038;
    private static final int NOTCH_EMPTY_COLOR = 0xFF6A5A85;
    static final int SLATE_COLOR   = 0xFF2D262F;
    static final int SLATE_EDGE    = 0xFF130D0E;
    static final int SLATE_LIGHT   = 0xFF3E3C45;
    static final int MEMORIAM_RGB  = 0xFFB433;
    static final int GROOVE_COLOR  = 0xF0050308;
    private static final int DIM_ALPHA     = 0x60;
    /** How wide the foretelling's hover card may run, beside a pointer on the Foresight's stage. */
    private static final int CARD_LEAST_WRAP = 160;
    private static final int CARD_MOST_WRAP  = 300;

    static final float CARVED_TINT  = 0.12F;
    static final float LIGHT_TINT   = 0.42F;
    static final float SHADE_TINT   = 0.55F;
    static final float LESSER_TINT  = 0.6F;
    static final float RIM_TINT     = 0.3F;
    private static final int   RIM_ALPHA    = 0xD0;
    private static final long  RIM_PERIOD   = 2600;
    private static final float RIM_GLINT    = 0.09F;

    private static final float LIGHT_RADIUS = 26;
    private static final float LIGHT_GAIN   = 0.6F;
    private static final float GLINT_CHANCE = 0.12F;
    private static final long  GLINT_STEP   = 110;
    private static final int   GLINT_COLOR  = 0xFFFFFDF2;

    private static final int FIERY_RGB      = 0xFF8A3D;
    private static final int STILLNESS_RGB  = 0x7FB8FF;
    private static final int SUFFERING_RGB  = 0xE0303F;
    private static final int CONTRAVOID_RGB = 0x9B5CF0;
    private static final int VOID_RGB       = 0x7A4FE0;
    private static final int OFFERING_RGB   = 0xE8C46A;
    private static final int FORM_RGB       = 0xC9B2F2;
    private static final int TRIGGER_RGB    = 0xA899BC;
    private static final int TARGET_RGB     = 0x7CE8D6;
    private static final int SEARING_RGB    = 0xF2A65A;
    private static final int VERDANT_RGB    = 0x8FC46A;
    private static final int STILL_RGB      = 0x5FB8C8;
    private static final int WRUNG_RGB      = 0xE0574F;
    private static final int DEEP_RGB       = 0x8E6BE8;
    private static final int SCOURED_RGB    = 0xEDE6FF;
    private static final int CLEAR_RGB      = 0x9EE8F2;
    private static final int FOULED_RGB     = 0x6FA85A;
    /** Every profane glyph the Deities teach, whatever its part, is the colour of raw flesh. */
    private static final int PROFANE_RGB    = 0xB23A48;

    private static final Glyph[]     VIALS = {Glyph.FIERY, Glyph.STILLNESS, Glyph.SUFFERING, Glyph.CONTRAVOID, Glyph.VOID, Glyph.OFFERING};
    private static final GlyphRole[] ROWS  = {GlyphRole.ELEMENT, GlyphRole.FORM, GlyphRole.TEMPER, GlyphRole.TARGET, GlyphRole.TRIGGER};

    private static final Identifier PANEL       = Identifier.fromNamespaceAndPath(MODID, "dynamic/graving_panel");
    private static final Identifier SIDE        = Identifier.fromNamespaceAndPath(MODID, "dynamic/graving_hoard_panel");
    private static final Identifier GRAPH       = Identifier.fromNamespaceAndPath(MODID, "dynamic/graving_graph_panel");
    private static final Identifier FORESIGHT   = Identifier.fromNamespaceAndPath(MODID, "dynamic/graving_foresight_panel");
    static final Identifier         SCRIPT      = Identifier.fromNamespaceAndPath(MODID, "textures/gui/kernacian_script.png");
    static final int                SCRIPT_CELL = RuneCarving.SOURCE;
    static final int                SCRIPT_W    = RuneScript.CHARACTERS * SCRIPT_CELL;
    static final int                SCRIPT_H    = 4 * SCRIPT_CELL;

    /** Each character of the script cut at each turn. */
    private byte[][][] carvings;

    private @Nullable Glyph picked;
    private int rotation;
    /** One bit per mouse button whose press this screen took rather than passed on to the container screen, so overlapping presses each end where they began. */
    private int ownPresses;
    /** Where the reading line was last drawn: x, y, width, height. */
    private int @Nullable [] whisperBounds;
    /** The reading line whole, while the line drawn is cut short; null while it fits. */
    private @Nullable Component whisperFull;
    private @Nullable Foretold foretoldFor;
    private List<Component> foretold = List.of();
    private @Nullable ForesightPane foresight;
    /** Whether the screen is wide enough for the hoard's slab beside the table. */
    private boolean hoardFits = true;
    /** How wide the Foresight's slab stands left of the table, 0 when the screen leaves too little room and it is only an icon. */
    private int foresightW;
    /** The width the Foresight's slab was last baked at. */
    private int bakedForesightW = -1;
    /** Where the leftmost slab starts. */
    private int spanLeft;
    /** Whether the screen is too narrow for the table and the tablet's graph side by side, so tabs show one at a time. */
    private boolean tabbed;
    /** Whether the tabs show the tablet's graph rather than the table. */
    private boolean graphTab;
    private ResearchButton tableTabButton;
    private ResearchButton graphTabButton;
    /** The pinned litany's card, in a slab of its own right of the table, or opened from its mark on the title where the screen leaves no room for that. */
    private final LitanyCard litanyCard = new LitanyCard();
    /** The pinned pattern's card, in the same place. */
    private final PatternCard patternCard = new PatternCard();
    private @Nullable PatternView patternView;
    /** The rubbing on the tablet the player put aside for a pattern or a pin of theirs, until another tablet lies there. */
    private @Nullable ComplexPattern rubbingAside;
    /** What the pattern was last read against, so its card is only worked out again once that changes. */
    private GravingMenu.@Nullable PatternFit patternFit;
    private int              patternState;
    private final Map<ComplexPattern, ResearchButton> patternPlates = new LinkedHashMap<>();
    private ResearchButton   layButton;
    /** Whether the screen holds the pinned litany's slab beside the table. */
    private boolean          pinFits;
    /** Whether the pinned litany's card is opened over the table from its mark, while it has no slab of its own. */
    private boolean          pinOpen;
    private @Nullable PinView pinView;
    /** Where the pinned litany's card was last drawn, to take the clicks on it. */
    private @Nullable Bounds pinDrawn;

    /**
     * The pinned litany against what lies on the table: the card to draw, what keeps it from being laid, and what to lay once nothing does.
     */
    private record PinView(LitanyCard.Model model, LitanyLayout.@Nullable Plan plan, List<Component> notes, boolean ready)
    {
    }

    /**
     * The pinned pattern against what lies on the table.
     *
     * @param needs what laying it takes, or null once it is laid there
     */
    private record PatternView(ComplexPattern pattern, @Nullable List<PatternCard.Need> needs, List<Component> notes, boolean ready)
    {
    }

    public GravingScreen(GravingMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        // Its texture may have been released while a page was read over the screen
        bakedForesightW = -1;
        carvings = KernacianCarvings.get(minecraft);
        if (foresight == null)
            foresight = new ForesightPane(font);
        tableTabButton = tabButton(Component.translatable(MODID + ".graving_screen.tab.table"), false);
        graphTabButton = tabButton(Component.translatable(MODID + ".graving_screen.complex"), true);
        // Pressed by the card's own click handling, so it is not added as a widget the screen would press as well
        layButton = new ResearchButton(0, 0, LitanyCard.WIDTH, 14, pressed -> { });
        layButton.setMessage(Component.translatable(MODID + ".litany_pin.lay"));
        layout();
    }

    private ResearchButton tabButton(Component label, boolean graph)
    {
        var button = new ResearchButton(0, 0, Math.max(TAB_MIN_W, font.width(label) + 8), TAB_H, true, pressed -> graphTab = graph);
        button.setMessage(label);
        button.visible = false;
        addRenderableWidget(button);
        return button;
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        minecraft.getTextureManager().release(SIDE);
        minecraft.getTextureManager().release(GRAPH);
        minecraft.getTextureManager().release(FORESIGHT);
        super.removed();
    }

    private int size()
    {
        var rune = menu.rune();
        return rune == null ? 0 : rune.slate().grid();
    }

    private int gridX()
    {
        return leftPos + WELL_X + WELL_RIM + (WELL - 2 * WELL_RIM - size() * CELL) / 2;
    }

    private int gridY()
    {
        return topPos + WELL_Y + WELL_RIM + (WELL - 2 * WELL_RIM - size() * CELL) / 2;
    }

    private Bounds tablet()
    {
        return new Bounds(leftPos + TABLET_X, topPos + WELL_Y, TABLET_W, TABLET_H);
    }

    private void bakePanel()
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(PANEL_W, PANEL_H, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits();
        var lights = List.of(new ResearchVoid.Light(WELL_X + WELL / 2D, WELL_Y + WELL / 2D, WELL * 0.7, 0.9, ResearchVoid.LIT_RGB));
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, WELL_X, WELL_Y, WELL, WELL, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(PANEL_W - 1 - x, PANEL_H - 1 - y));
                int color;
                if (hole >= 0)
                    color = ResearchVoid.voidAt(x, y, hole, 0, lights, seed);
                else if (rim == 0)
                    color = OUTLINE_COLOR;
                else
                    color = ResearchVoid.stoneAt(stone, x, y, Math.min(-hole, rim), seed);
                image.setPixel(x, y, color);
            }
        ResearchVoid.upload(minecraft, PANEL, image);

        // The hoard's slab: the same voidstone and lip, with no hole
        var side = new NativeImage(SIDE_W, SIDE_H, false);
        for (int y = 0; y < SIDE_H; y++)
            for (int x = 0; x < SIDE_W; x++)
            {
                int rim = Math.min(Math.min(x, y), Math.min(SIDE_W - 1 - x, SIDE_H - 1 - y));
                side.setPixel(x, y, rim == 0 ? OUTLINE_COLOR : ResearchVoid.stoneAt(stone, PANEL_W + x, y, rim, seed));
            }
        // The graph's slab, cut from the stone on the other side
        var graph = new NativeImage(GRAPH_W, GRAPH_H, false);
        for (int y = 0; y < GRAPH_H; y++)
            for (int x = 0; x < GRAPH_W; x++)
            {
                int rim = Math.min(Math.min(x, y), Math.min(GRAPH_W - 1 - x, GRAPH_H - 1 - y));
                graph.setPixel(x, y, rim == 0 ? OUTLINE_COLOR : ResearchVoid.stoneAt(stone, x + 7, y + PANEL_H / 3, rim, seed));
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, SIDE, side);
        ResearchVoid.upload(minecraft, GRAPH, graph);
    }

    /**
     * The Foresight's slab left of the table, as tall as it and as wide as the layout gives it, baked again whenever that width changes.
     */
    private void bakeForesight()
    {
        if (foresightW == bakedForesightW || foresightW <= 0)
            return;
        bakedForesightW = foresightW;
        var stone = ResearchVoid.readStone(minecraft);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits();
        var foreseen = new NativeImage(foresightW, PANEL_H, false);
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < foresightW; x++)
            {
                int rim = Math.min(Math.min(x, y), Math.min(foresightW - 1 - x, PANEL_H - 1 - y));
                foreseen.setPixel(x, y, rim == 0 ? OUTLINE_COLOR : ResearchVoid.stoneAt(stone, x + 3 * PANEL_W, y, rim, seed));
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, FORESIGHT, foreseen);
    }

    public static int rgb(Glyph glyph)
    {
        if (glyph.counterpart() != null)
            return PROFANE_RGB;
        return switch (glyph.role())
        {
            case ELEMENT -> switch (glyph.kind())
            {
                case FIERY -> FIERY_RGB;
                case STILLNESS -> STILLNESS_RGB;
                case SUFFERING -> SUFFERING_RGB;
                case CONTRAVOID -> CONTRAVOID_RGB;
                case VOID -> VOID_RGB;
                case null -> glyph.element().rgb();
                default -> OFFERING_RGB;
            };
            case FORM -> FORM_RGB;
            case TRIGGER -> TRIGGER_RGB;
            case TARGET -> TARGET_RGB;
            case TEMPER -> switch (glyph.kind())
            {
                case SEARING -> SEARING_RGB;
                case STILL -> STILL_RGB;
                case WRUNG -> WRUNG_RGB;
                case DEEP -> DEEP_RGB;
                case SCOURED -> SCOURED_RGB;
                case CLEAR -> CLEAR_RGB;
                case VERDANT -> VERDANT_RGB;
                case null -> glyph.temper() != null ? glyph.temper().rgb() : FOULED_RGB;
                default -> FOULED_RGB;
            };
        };
    }

    // The palette: the glyphs the player knows, a group for each role, each over as many rows as it needs

    /**
     * @param gap    between chips side by side
     * @param rowGap between rows, and between roles when they go unnamed
     * @param dot    pixels a cell of the glyph's shape takes
     * @param labels whether each role is named over its chips
     */
    private record ChipSize(int width, int height, int gap, int rowGap, int dot, boolean labels)
    {
        int perRow()
        {
            return (PALETTE_W + gap) / (width + gap);
        }

        int rows(int glyphs)
        {
            return (glyphs + perRow() - 1) / perRow();
        }

        /** How tall the palette stands with these groups of glyphs. */
        int height(List<List<Glyph>> groups)
        {
            int height = 0;
            for (int i = 0; i < groups.size(); i++)
            {
                int rows = rows(groups.get(i).size());
                if (i > 0)
                    height += labels ? ROLE_GAP : rowGap;
                if (labels)
                    height += ROLE_LABEL_H;
                height += rows * this.height + (rows - 1) * rowGap;
            }
            return height;
        }
    }

    private record Chip(Glyph glyph, int x, int y, ChipSize size)
    {
        boolean contains(double mouseX, double mouseY)
        {
            return mouseX >= x && mouseX < x + size.width() && mouseY >= y && mouseY < y + size.height();
        }
    }

    private record RoleLabel(GlyphRole role, int y)
    {
    }

    private record Palette(List<Chip> chips, List<RoleLabel> labels)
    {
    }

    private Palette palette()
    {
        var roles = new ArrayList<GlyphRole>();
        var groups = new ArrayList<List<Glyph>>();
        for (var role : ROWS)
        {
            var known = Glyph.of(role).stream().filter(menu::knows).toList();
            if (known.isEmpty())
                continue;
            roles.add(role);
            groups.add(known);
        }
        var size = CHIP_SIZES[CHIP_SIZES.length - 1];
        for (var candidate : CHIP_SIZES)
            if (candidate.height(groups) <= PALETTE_ROOM)
            {
                size = candidate;
                break;
            }

        var tablet = tablet();
        var chips = new ArrayList<Chip>();
        var labels = new ArrayList<RoleLabel>();
        int y = tablet.y() + PALETTE_Y;
        for (int i = 0; i < groups.size(); i++)
        {
            if (i > 0)
                y += size.labels() ? ROLE_GAP : size.rowGap();
            if (size.labels())
            {
                labels.add(new RoleLabel(roles.get(i), y));
                y += ROLE_LABEL_H;
            }
            var group = groups.get(i);
            for (int at = 0; at < group.size(); at++)
                chips.add(new Chip(group.get(at), tablet.x() + PALETTE_INSET + at % size.perRow() * (size.width() + size.gap()),
                        y + at / size.perRow() * (size.height() + size.rowGap()), size));
            int rows = size.rows(group.size());
            y += rows * size.height() + (rows - 1) * size.rowGap();
        }
        return new Palette(chips, labels);
    }

    private List<Chip> chips()
    {
        return palette().chips();
    }

    private @Nullable Glyph chipUnder(double mouseX, double mouseY)
    {
        if (!showsTable())
            return null;
        for (var chip : chips())
            if (chip.contains(mouseX, mouseY))
                return chip.glyph();
        return null;
    }

    private boolean staffHoldsSlate()
    {
        return RuneHolders.rune(menu.workStack()) != null;
    }

    private int[] liftBounds()
    {
        var tablet = tablet();
        // Right of the vials, to the tablet's edge
        int x = tablet.x() + BAR_X + VIALS.length * (VIAL_W + VIAL_GAP) + 1;
        return new int[] { x, tablet.y() + VIALS_Y - 1, tablet.x() + tablet.width() - 6 - x, VIAL_H + 2 };
    }

    private boolean overLift(double mouseX, double mouseY)
    {
        if (!showsTable() || !staffHoldsSlate())
            return false;
        var lift = liftBounds();
        return mouseX >= lift[0] && mouseX < lift[0] + lift[2] && mouseY >= lift[1] && mouseY < lift[1] + lift[3];
    }

    // Input

    private int cellAtX(double mouseX)
    {
        return (int) Math.floor((mouseX - gridX()) / CELL);
    }

    private int cellAtY(double mouseY)
    {
        return (int) Math.floor((mouseY - gridY()) / CELL);
    }

    private boolean overGrid(double mouseX, double mouseY)
    {
        return showsTable() && size() > 0 && mouseX >= gridX() && mouseY >= gridY() && cellAtX(mouseX) < size() && cellAtY(mouseY) < size();
    }

    private int originX(Glyph glyph, double mouseX)
    {
        return cellAtX(mouseX) - (glyph.shape().rotated(rotation).width() - 1) / 2;
    }

    private int originY(Glyph glyph, double mouseY)
    {
        return cellAtY(mouseY) - (glyph.shape().rotated(rotation).height() - 1) / 2;
    }

    private void press(int button)
    {
        if (menu.clickMenuButton(minecraft.player, button))
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    /**
     * Client side, only the place is checked: the server takes the price and answers.
     */
    private void pressServer(int button)
    {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    private void press(GravingMenu.Press press)
    {
        if (menu.press(minecraft.player, press))
            pressServer(press);
    }

    private void pressServer(GravingMenu.Press press)
    {
        ClientPlayNetworking.send(new GravingMenu.Edit(menu.containerId, press));
    }

    private boolean settingSlate()
    {
        if (!(menu.getCarried().getItem() instanceof RuneSlateItem))
            return false;
        // An item already holding a slate counts: the click is refused with the reason rather than swapping the item for the slate
        return menu.onTablet() || RuneHolders.carrierOf(menu.workStack()) != null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        ownPresses |= 1 << event.button();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && (foresight.wide() || showsForesight() || compactForesight() && showsTable())
            && foresight.mouseClicked(event.x(), event.y()))
            return true;
        if (foresight.wide())
            return true;
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && clickPin(event.x(), event.y()))
            return true;
        if (pinDrawn != null && pinDrawn.contains(event.x(), event.y()))
            return true;
        if (tabbed && event.button() == InputConstants.MOUSE_BUTTON_LEFT)
            for (var tab : List.of(tableTabButton, graphTabButton))
                if (tab.mouseClicked(event, doubleClick))
                    return true;
        if (!showsTable())
        {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && clickGraph(event.x(), event.y(), event.hasShiftDown()))
                return true;
            // The table hidden behind the graph takes no clicks, nor do they count as outside, throwing what the cursor carries
            if (graphPanel().contains(event.x(), event.y()) || tableBounds().contains(event.x(), event.y()))
                return true;
            ownPresses &= ~(1 << event.button());
            return super.mouseClicked(event, doubleClick);
        }
        var chip = chipUnder(event.x(), event.y());
        if (chip != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT)
        {
            picked = picked == chip ? null : chip;
            rotation = 0;
            return true;
        }
        if (showsGraph() && event.button() == InputConstants.MOUSE_BUTTON_LEFT && clickGraph(event.x(), event.y(), event.hasShiftDown()))
            return true;
        if (overLift(event.x(), event.y()) && event.button() == InputConstants.MOUSE_BUTTON_LEFT && menu.getCarried().isEmpty())
        {
            press(GravingMenu.takeSlateButton());
            return true;
        }
        // Only a left click sets the slate in; any other button goes on to the slot as usual
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && overWork(event.x(), event.y()) && settingSlate())
        {
            press(GravingMenu.setSlateButton());
            return true;
        }
        if (!overGrid(event.x(), event.y()))
        {
            ownPresses &= ~(1 << event.button());
            return super.mouseClicked(event, doubleClick);
        }

        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT)
        {
            if (picked != null)
                rotation = (rotation + 1) & 3;
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT)
            return true;

        var rune = menu.rune();
        int cellX = cellAtX(event.x());
        int cellY = cellAtY(event.y());
        // A node lifted by someone else may leave the selection past the design until the menu catches up; the click is spent on nothing then
        var design = menu.design();
        int node = menu.selected();
        if (menu.onTablet() && node >= design.size())
            return true;
        if (event.hasShiftDown())
        {
            // Lifting gives nothing back, so it takes a deliberate shift click, picked glyph or not
            var lifted = rune == null ? null : rune.at(cellX, cellY);
            if (lifted != null)
                press(menu.onTablet() ? GravingMenu.takeFromNode(lifted, cellX, cellY, node, design) : GravingMenu.take(lifted, cellX, cellY, rune));
        }
        else if (picked != null)
        {
            // The stock shown here may lag what the hoard holds, so a refusal on price alone still asks the server, which takes the price only if it is there
            var refusal = menu.refusal(picked, originX(picked, event.x()), originY(picked, event.y()), rotation);
            if (refusal == null || "price".equals(refusal))
            {
                int x = originX(picked, event.x());
                int y = originY(picked, event.y());
                if (menu.onTablet())
                    pressServer(GravingMenu.placeOnNode(picked, x, y, rotation, node, design));
                else
                    pressServer(GravingMenu.placeButton(picked, x, y, rotation));
            }
        }
        return true;
    }

    /**
     * A press this screen took for itself ends there: the container screen would otherwise drop a slate a refused setting left on the cursor into the slot
     * under it on release, swapping out the tablet or staff.
     */
    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        int bit = 1 << event.button();
        if ((ownPresses & bit) != 0)
        {
            ownPresses &= ~bit;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (overGrid(mouseX, mouseY) && picked != null && scrollY != 0)
        {
            rotation = (rotation + (scrollY < 0 ? 1 : 3)) & 3;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (event.key() == InputConstants.KEY_ESCAPE && foresight.wide())
        {
            foresight.close();
            return true;
        }
        // A picked glyph is put down first, so Esc never closes the table on a hand still holding one
        if (event.key() == InputConstants.KEY_ESCAPE && picked != null && showsTable())
        {
            picked = null;
            rotation = 0;
            return true;
        }
        // F as the research scenes have it, but never over a slot, where the game swaps that slot's stack with the offhand
        if (event.key() == InputConstants.KEY_F && (foresight.wide() || (showsForesight() || compactForesight()) && hoveredSlot == null))
        {
            foresight.toggleWide();
            return true;
        }
        if (event.key() == InputConstants.KEY_R && picked != null)
        {
            rotation = (rotation + 1) & 3;
            return true;
        }
        return super.keyPressed(event);
    }

    // Drawing

    /**
     * The hoard's tablet hangs beside the slab, so while it shows the two are centred together. The link is only known once the menu has synced, after the
     * screen opened, so this follows it rather than being set once.
     */
    @Override
    protected void containerTick()
    {
        super.containerTick();
        if (!menu.onTablet())
            rubbingAside = null;
        layout();
        if (menu.selected() >= menu.design().size())
            menu.select(menu.design().size() - 1);
    }

    /**
     * Below {@link #TABBED_BELOW} a tablet's graph can't stand beside the table, so the two take turns, centred, with their tabs above them. Otherwise the
     * slabs stand side by side, centred together: the Foresight, the graph on a tablet, the table and the hoard's stock. What the screen leaves goes to the
     * Foresight; when that is too little for it, the hoard's stock gives way first, then the Foresight shrinks to an icon on the table.
     */
    private void layout()
    {
        if (!menu.onTablet())
            graphTab = false;
        tabbed = menu.onTablet() && width < TABBED_BELOW;
        tableTabButton.visible = graphTabButton.visible = tabbed;
        if (tabbed)
        {
            hoardFits = false;
            pinFits = false;
            foresightW = 0;
            leftPos = Math.max(0, (width - PANEL_W) / 2);
            topPos = Math.max(TAB_H + TAB_GAP, (height - PANEL_H + TAB_H + TAB_GAP) / 2);
            int tabsWidth = tableTabButton.getWidth() + TAB_GAP + graphTabButton.getWidth();
            int x = Math.max(0, (width - tabsWidth) / 2);
            int y = topPos - TAB_GAP - TAB_H;
            tableTabButton.setX(x);
            tableTabButton.setY(y);
            graphTabButton.setX(x + tableTabButton.getWidth() + TAB_GAP);
            graphTabButton.setY(y);
            return;
        }
        topPos = (height - imageHeight) / 2;
        int graph = menu.onTablet() ? GRAPH_W + SIDE_GAP : 0;
        int hoard = menu.linked() ? SIDE_GAP + SIDE_W : 0;
        int pin = pinsCard() ? SIDE_GAP + LitanyCard.WIDTH : 0;
        int room = width - 2 * MARGIN - PANEL_W - graph;
        // The first of these the screen holds, each the Foresight's slab at its least, the pinned litany's and the hoard's stock: the pin is the work at
        // hand, so it gives way last, then the Foresight shrinks to an icon, and the hoard's stock is left to the tablet's own label first of all
        boolean[][] tries = { { true, true, true }, { true, true, false }, { false, true, true }, { false, true, false }, { true, false, true },
                              { true, false, false }, { false, false, true }, { false, false, false } };
        pinFits = false;
        hoardFits = false;
        foresightW = 0;
        for (var choice : tries)
        {
            if (choice[1] && pin == 0 || choice[2] && hoard == 0)
                continue;
            int taken = (choice[1] ? pin : 0) + (choice[2] ? hoard : 0);
            if (taken + (choice[0] ? SIDE_GAP + FORESIGHT_MIN : 0) > room)
                continue;
            pinFits = choice[1];
            hoardFits = choice[2];
            foresightW = choice[0] ? Math.min(FORESIGHT_MAX, room - taken - SIDE_GAP) : 0;
            break;
        }
        if (pinFits)
            pinOpen = false;
        int span = (foresightW > 0 ? foresightW + SIDE_GAP : 0) + graph + PANEL_W + (hoardFits ? hoard : 0) + (pinFits ? pin : 0);
        spanLeft = Math.max(0, (width - span) / 2);
        leftPos = spanLeft + (foresightW > 0 ? foresightW + SIDE_GAP : 0) + graph;
        bakeForesight();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        if (showsGraph())
        {
            var graph = graphPanel();
            graphics.blit(RenderPipelines.GUI_TEXTURED, GRAPH, graph.x(), graph.y(), 0, 0, GRAPH_W, GRAPH_H, GRAPH_W, GRAPH_H);
            ResearchScreen.tablet(graphics, graphField());
        }
        if (!showsTable())
            return;
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        if (showsHoard())
        {
            var side = sidePanel();
            graphics.blit(RenderPipelines.GUI_TEXTURED, SIDE, side.x(), side.y(), 0, 0, SIDE_W, SIDE_H, SIDE_W, SIDE_H);
            ResearchScreen.tablet(graphics, sideTablet());
        }
        if (showsForesight())
        {
            var pane = foresightPanel();
            graphics.blit(RenderPipelines.GUI_TEXTURED, FORESIGHT, pane.x(), pane.y(), 0, 0, pane.width(), pane.height(), pane.width(), PANEL_H);
        }
        ResearchScreen.tablet(graphics, tablet());
        for (var slot : menu.slots)
        {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + 18, y + 18, SLOT_BACK);
            graphics.outline(x, y, 18, 18, slot.index == 0 && settingSlate() ? menu.setRefusal() == null ? FITS_COLOR : LACK_COLOR : CELL_LINE);
        }
        if (size() > 0)
            extractSlate(graphics);
    }

    /**
     * The memoriam slate itself: a stone tablet a little larger than its grid, lit on its upper edge, with memoriam set at its corners and its cells sunk.
     */
    private void extractSlate(GuiGraphicsExtractor graphics)
    {
        int x0 = gridX() - SLATE_LIP;
        int y0 = gridY() - SLATE_LIP;
        int span = size() * CELL + 2 * SLATE_LIP;
        graphics.fill(x0 - 1, y0 - 1, x0 + span + 1, y0 + span + 1, SLATE_EDGE);
        graphics.fill(x0, y0, x0 + span, y0 + span, SLATE_COLOR);
        graphics.fill(x0, y0, x0 + span, y0 + 1, SLATE_LIGHT);
        int memoriam = 0xFF000000 | MEMORIAM_RGB;
        for (int[] corner : new int[][] { { x0, y0 }, { x0 + span - 2, y0 }, { x0, y0 + span - 2 }, { x0 + span - 2, y0 + span - 2 } })
            graphics.fill(corner[0], corner[1], corner[0] + 2, corner[1] + 2, memoriam);
        for (int y = 0; y < size(); y++)
            for (int x = 0; x < size(); x++)
            {
                int cellX = gridX() + x * CELL;
                int cellY = gridY() + y * CELL;
                graphics.fill(cellX + 1, cellY + 1, cellX + CELL - 1, cellY + CELL - 1, CELL_BACK);
                graphics.outline(cellX, cellY, CELL, CELL, CELL_LINE);
            }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        if (showsTable())
            graphics.text(font, font.plainSubstrByWidth(title.getString(), PANEL_W - 2 * PAD - (compactForesight() ? ForesightPane.ICON + 4 : 0)
                                                                                  - (pinMarked() ? ForesightPane.ICON + 4 : 0)), PAD, TITLE_Y,
                    KNOWN_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        tableTabButton.selected = !graphTab;
        graphTabButton.selected = graphTab;
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        var rune = menu.rune();
        if (showsTable())
        {
            if (rune != null)
                extractGlyphs(graphics, rune, mouseX, mouseY);
            extractTablet(graphics, rune, mouseX, mouseY);
        }
        if (showsGraph())
            extractGraph(graphics, mouseX, mouseY);
        if (showsTable())
            extractWhisper(graphics, rune, mouseX, mouseY);
        if (showsHoard())
            extractHoardStock(graphics);
        // Worked out whether or not the column shows, so the film opened wide never shows a rune that has left the table
        foresee(rune, mouseX, mouseY);
        if (showsForesight())
            foresight.extract(graphics, foresightPanel(), shownForetelling, mouseX, mouseY);
        else if (compactForesight() && showsTable())
            foresight.extractCompact(graphics, leftPos + PANEL_W - PAD - ForesightPane.ICON, topPos + TITLE_Y - 1, mouseX, mouseY);
        if (foresight.wide())
        {
            foresight.extractWide(graphics, width, height, shownForetelling, mouseX, mouseY);
            return;
        }
        extractPin(graphics, mouseX, mouseY, partialTick);
        extractHovered(graphics, rune, mouseX, mouseY);
    }

    /** The pinned litany beside the table, as it would be laid on what lies there now, or its mark on the title while the screen leaves it no slab. */
    private void extractPin(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        pinDrawn = null;
        var pattern = patternView();
        var view = pattern == null ? pinView() : null;
        if (view == null && pattern == null)
        {
            pinOpen = false;
            return;
        }
        // Once graved, there is nothing left to press
        boolean laid = pattern != null ? pattern.needs() == null : view.plan() != null && view.plan().status() == LitanyLayout.Status.LAID;
        layButton.active = (pattern != null ? pattern.ready() : view.ready()) && !awaitingTable();
        layButton.visible = !laid;
        if (pinMarked())
        {
            var mark = pinMark();
            int tint = pinOpen || mark.contains(mouseX, mouseY) ? 0xFFEDE6FF : ResearchScreen.FRONTIER_COLOR;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, mark.x(), mark.y(), ResearchItemPage.PIN_U, ResearchItemPage.ICON_V,
                    ForesightPane.ICON, ForesightPane.ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, tint);
        }
        if (!pinFits && !(pinOpen && pinMarked()))
            return;
        int x;
        int y;
        if (pinFits)
        {
            x = leftPos + PANEL_W + SIDE_GAP + (showsHoard() ? SIDE_W + SIDE_GAP : 0);
            y = topPos;
        }
        else
        {
            // Hung from its mark over the table, as far right as the screen lets it
            var mark = pinMark();
            x = Math.max(MARGIN, Math.min(width - MARGIN - LitanyCard.WIDTH, mark.x() + mark.width() - LitanyCard.WIDTH));
            y = mark.y() + mark.height() + 2;
            graphics.nextStratum();
        }
        int maxHeight = Math.min(PANEL_H, height - y - MARGIN);
        int drawn = pattern != null
                ? patternCard.extract(graphics, font, x, y, maxHeight, pattern.pattern(), pattern.needs(), pattern.notes(), laid ? null : layButton, mouseX, mouseY, partialTick)
                : litanyCard.extract(graphics, font, x, y, maxHeight, view.model(), shardStock(), view.notes(), laid ? null : layButton, mouseX, mouseY, partialTick);
        pinDrawn = new Bounds(x, y, LitanyCard.WIDTH, drawn);
    }

    /** Whether a litany or a pattern is pinned, the pins the table has a use for. */
    private boolean pinsCard()
    {
        return PinnedPage.litany(minecraft) != null || shownPattern() != null;
    }

    /** Whether the pinned litany shows as a mark on the table's title, the screen leaving it no slab. */
    private boolean pinMarked()
    {
        return showsTable() && !pinFits && pinsCard();
    }

    private Bounds pinMark()
    {
        int x = leftPos + PANEL_W - PAD - ForesightPane.ICON - (compactForesight() ? ForesightPane.ICON + 4 : 0);
        return new Bounds(x, topPos + TITLE_Y - 1, ForesightPane.ICON, ForesightPane.ICON);
    }

    /** What the player has of each temper's shards: in the inventory, and with the hoard behind the table. */
    private LitanyCard.Stock shardStock()
    {
        return new LitanyCard.Stock()
        {
            @Override
            public int carried(Glyph temper)
            {
                return countCarried(stack -> GravingMenu.isShardOf(stack, temper.habit()));
            }

            @Override
            public int reachable(Glyph temper)
            {
                return carried(temper) + menu.hoardShards(temper);
            }
        };
    }

    private int countCarried(java.util.function.Predicate<ItemStack> matches)
    {
        var inventory = minecraft.player.getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (matches.test(inventory.getItem(slot)))
                count += inventory.getItem(slot).getCount();
        return count;
    }

    /**
     * The pinned litany as it stands against the table: laid out on what lies there, with what keeps it from being laid, or null with none pinned.
     */
    private @Nullable PinView pinView()
    {
        var model = PinnedPage.litany(minecraft);
        if (model == null)
            return null;
        var rune = menu.rune();
        if (rune == null)
        {
            var key = menu.workStack().isEmpty() ? "no_slate" : "slateless";
            return new PinView(model, null, List.of(Component.translatable(MODID + ".litany_pin." + key).withColor(LACK_COLOR)), false);
        }
        // Worked out again only once the table, the litany or what the player holds toward it changes
        int stock = stockDigest();
        if (pinView != null && pinPlannedFor == model && rune.equals(pinPlanned) && pinStockSeen == stock)
            return pinView;
        var plan = LitanyLayout.plan(model.shape(), model.example(), rune);
        var notes = new ArrayList<Component>();
        switch (plan.status())
        {
            case LAID -> notes.add(Component.translatable(MODID + ".litany_pin.laid").withColor(ResearchScreen.KNOWN_COLOR));
            case FOREIGN -> notes.add(Component.translatable(MODID + ".litany_pin.foreign").withColor(LACK_COLOR));
            case CROWDED -> notes.add(Component.translatable(MODID + ".litany_pin.crowded").withColor(LACK_COLOR));
            case TOO_SMALL -> notes.add((plan.smallest() == null
                    ? Component.translatable(MODID + ".litany_pin.too_small.none")
                    : Component.translatable(MODID + ".litany_pin.too_small", new ItemStack(RuneContent.slate(plan.smallest())).getHoverName())).withColor(LACK_COLOR));
            case READY -> notes.addAll(lacking(plan.adding()));
        }
        var shown = plan.whole() != null ? plan.whole() : model.shown();
        var view = new PinView(new LitanyCard.Model(model.id(), model.name(), model.shape(), model.example(), shown, model.crystals()), plan, notes,
                plan.ready() && notes.isEmpty());
        pinView = view;
        pinPlannedFor = model;
        pinPlanned = rune;
        pinStockSeen = stock;
        return view;
    }

    /** What the cached view was worked out from: the pinned litany, the rune on the table and the stock. */
    private LitanyCard.@Nullable Model pinPlannedFor;
    private @Nullable Rune             pinPlanned;
    private int                        pinStockSeen;

    /** A digest of what the price of laying it is judged against, so the warnings follow the inventory, tanks and hoard. */
    private int stockDigest()
    {
        int hash = minecraft.player.getInventory().getTimesChanged();
        hash = hash * 31 + menu.bearableStrain();
        // On a tablet the weight is the whole complex's, which an edge drawn on the graph changes with the node's rune as it was
        hash = hash * 31 + menu.weight();
        hash = hash * 31 + menu.hoardInk();
        hash = hash * 31 + menu.hoardMemoriam();
        for (var size : SlateSize.values())
            hash = hash * 31 + menu.hoardSlates(size);
        for (var pattern : ComplexPatterns.all())
            hash = hash * 31 + (menu.knowsPattern(pattern) ? 1 : 0);
        hash = hash * 31 + menu.largestComplex();
        for (var element : VIALS)
            hash = (hash * 31 + menu.tank(element)) * 31 + menu.reserve(element);
        for (var temper : Glyph.of(GlyphRole.TEMPER))
            hash = hash * 31 + menu.hoardShards(temper);
        for (int id = 0; id < net.voxelindustry.voidheart.common.content.rune.Glyphs.count(); id++)
            hash = hash * 31 + (menu.knows(net.voxelindustry.voidheart.common.content.rune.Glyphs.byRawId(id)) ? 1 : 0);
        return hash * 31 + (minecraft.player.isCreative() ? 1 : 0);
    }

    /**
     * What keeps the glyphs from being laid, a line each: glyphs not yet learned, a weight past what the player bears, and what of the price is missing,
     * the ink, each element's essence and each habit's shards counted together as the table would take them one after another.
     */
    private List<Component> lacking(List<Rune.Placement> adding)
    {
        var lines = new ArrayList<Component>();
        var unknown = adding.stream().map(Rune.Placement::glyph).filter(glyph -> !menu.knows(glyph)).map(RuneText::name).toList();
        if (!unknown.isEmpty())
            lines.add(Component.translatable(MODID + ".litany_pin.unknown", joined(unknown)).withColor(LACK_COLOR));
        int weight = adding.stream().mapToInt(placement -> placement.glyph().weight()).sum();
        if (menu.weight() + weight > menu.bearableStrain())
            lines.add(Component.translatable(MODID + ".litany_pin.strain").withColor(LACK_COLOR));
        lines.addAll(unpaid(GravingPrice.of(adding)));
        return lines;
    }

    /** One line naming all a price still lacks, or none once it can be paid. */
    private List<Component> unpaid(GravingPrice price)
    {
        if (minecraft.player.isCreative())
            return List.of();
        var missing = new ArrayList<Component>();
        for (var need : PatternCard.needs(price, minecraft.player, reach()))
        {
            if (need.lacking() == 0)
                continue;
            if (need.element() != null)
                missing.add(Component.translatable(MODID + ".litany_pin.lacking.essence", need.lacking(), RuneText.name(need.element())));
            else if (need.icon().is(RuneContent.GRAVING_INK))
                missing.add(Component.translatable(MODID + ".litany_pin.lacking.ink", need.lacking()));
            else
                missing.add(Component.translatable(MODID + ".pattern_card.need", need.lacking(), need.name()));
        }
        return missing.isEmpty() ? List.of() : List.of(Component.translatable(MODID + ".litany_pin.lacking", joined(missing)).withColor(LACK_COLOR));
    }

    /** What the table's tanks and the hoard behind it hold toward a price. */
    private PatternCard.Reach reach()
    {
        return new PatternCard.Reach()
        {
            @Override
            public int slates(SlateSize size)
            {
                return menu.hoardSlates(size);
            }

            @Override
            public int memoriam()
            {
                return menu.hoardMemoriam();
            }

            @Override
            public int ink()
            {
                return menu.hoardInk();
            }

            @Override
            public int shards(Glyph temper)
            {
                return menu.hoardShards(temper);
            }

            @Override
            public int essence(Glyph element)
            {
                return menu.tank(element) + menu.reserve(element);
            }
        };
    }

    // The patterns

    /** The pattern whose card shows: the rubbing the tablet holds unless it was put aside, else the pinned one, or null. */
    private @Nullable ComplexPattern shownPattern()
    {
        var rubbing = menu.rubbing();
        return rubbing != null && rubbing != rubbingAside ? rubbing : PinnedPage.pattern(minecraft);
    }

    /** That pattern as it stands against the table: what laying it takes and what keeps it from being laid, or null with none. */
    private @Nullable PatternView patternView()
    {
        var pattern = shownPattern();
        if (pattern == null)
            return null;
        var fit = menu.fit(pattern);
        int state = 31 * stockDigest() + menu.workStack().hashCode();
        if (patternView != null && patternView.pattern() == pattern && patternFit == fit && patternState == state)
            return patternView;
        patternFit = fit;
        patternState = state;
        var notes = new ArrayList<Component>();
        if (fit == GravingMenu.PatternFit.LAID)
            return patternView = new PatternView(pattern, null, PatternCard.laying(pattern), false);
        // Nothing the table holds matters while the pattern itself is out of reach
        if (!menu.knowsPattern(pattern))
            notes.add(refusal("untaught", joined(pattern.research().stream().filter(research -> !ResearchScreen.researchDone(research))
                    .<Component>map(research -> Component.translatable(Research.nameKey(research))).toList())));
        else
            switch (fit)
            {
                case NOTHING -> notes.add(Component.translatable(MODID + ".pattern_card." + (pattern.single() ? "lay_slate" : "lay_tablet")).withColor(LACK_COLOR));
                case SLATE -> notes.add(refusal("needs_tablet"));
                case HELD -> notes.add(refusal(menu.onTablet() ? "tablet_held" : "slate_held"));
                default -> { }
            }
        var unknown = pattern.glyphs().stream().sorted().filter(glyph -> !menu.knows(glyph)).map(RuneText::name).toList();
        if (!unknown.isEmpty())
            notes.add(Component.translatable(MODID + ".litany_pin.unknown", joined(unknown)).withColor(LACK_COLOR));
        // The research it needs is what lets more runes be joined, so naming that says it
        if (menu.knowsPattern(pattern) && !pattern.single() && pattern.design().size() > menu.largestComplex())
            notes.add(refusal("too_many"));
        if (pattern.design().weight() > menu.bearableStrain())
            notes.add(Component.translatable(MODID + ".litany_pin.strain").withColor(LACK_COLOR));
        // What is lacking is marked on the card's own slots, so a word is enough
        var needs = PatternCard.needs(menu.price(pattern), minecraft.player, reach());
        if (!minecraft.player.isCreative() && needs.stream().anyMatch(need -> need.lacking() > 0))
            notes.add(refusal("lacking"));
        return patternView = new PatternView(pattern, needs, notes, notes.isEmpty());
    }

    private static Component refusal(String key, Object... args)
    {
        return Component.translatable(MODID + ".pattern_card." + key, args).withColor(LACK_COLOR);
    }

    private void layPattern()
    {
        var view = patternView();
        if (view == null || !view.ready() || awaitingTable())
            return;
        pressServer(menu.layPattern(view.pattern()));
        picked = null;
        laidWork = menu.workStack().copy();
        laidAt = Util.getMillis();
        AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
    }

    /** The patterns the empty tablet's field lists: the one it holds a rubbing of, then those the player's research taught them. */
    private List<ComplexPattern> listedPatterns()
    {
        if (!showsGraph() || !menu.design().isEmpty())
            return List.of();
        return Stream.concat(Stream.ofNullable(menu.rubbing()), ComplexPatterns.all().stream().filter(menu::knowsPattern)).distinct().toList();
    }

    private void extractPatterns(GuiGraphicsExtractor graphics, List<ComplexPattern> listed, int mouseX, int mouseY)
    {
        var field = graphField();
        int y = field.y() + field.height() - 4 - listed.size() * (PATTERN_H + PATTERN_GAP);
        for (var pattern : listed)
        {
            var plate = patternPlates.computeIfAbsent(pattern, ignored -> new ResearchButton(0, 0, field.width() - 8, PATTERN_H, true, pressed -> { }));
            plate.setMessage(pattern.name());
            plate.setPosition(field.x() + 4, y);
            plate.selected = pattern == shownPattern();
            plate.extractRenderState(graphics, mouseX, mouseY, 0);
            y += PATTERN_H + PATTERN_GAP;
        }
    }

    private @Nullable ComplexPattern patternUnder(double mouseX, double mouseY)
    {
        for (var pattern : listedPatterns())
        {
            var plate = patternPlates.get(pattern);
            if (plate != null && plate.isMouseOver(mouseX, mouseY))
                return pattern;
        }
        return null;
    }

    /** Pins a pattern from the list and shows its card, turning to the table where a narrow screen holds only one of the two. A rubbing stays with its tablet. */
    private void pickPattern(ComplexPattern pattern)
    {
        var rubbing = menu.rubbing();
        rubbingAside = pattern == rubbing ? null : rubbing;
        if (pattern != rubbing)
            PinnedPage.pinPattern(pattern.id());
        graphTab = false;
        pinOpen = true;
        layout();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2F));
    }

    /** The middle of a listed pattern's plate, for tests to press. */
    public int @Nullable [] patternPosition(ComplexPattern pattern)
    {
        var plate = listedPatterns().contains(pattern) ? patternPlates.get(pattern) : null;
        return plate == null ? null : new int[] { plate.getX() + plate.getWidth() / 2, plate.getY() + plate.getHeight() / 2 };
    }

    /** The middle of a rune on the pinned pattern's card, for tests to hover. */
    public int @Nullable [] patternNodePosition(int node)
    {
        return patternCard.nodePosition(node);
    }

    private static Component joined(List<Component> parts)
    {
        var joined = Component.empty();
        for (int index = 0; index < parts.size(); index++)
            joined.append(index == 0 ? Component.empty() : Component.literal(", ")).append(parts.get(index));
        return joined;
    }

    /** Lays every glyph the pinned litany still lacks, each as its own press, so the server judges and takes the price of each as it would by hand. */
    private void layPinned()
    {
        var view = pinView();
        if (view == null || !view.ready() || view.plan() == null || awaitingTable())
            return;
        var design = menu.design();
        int node = menu.selected();
        for (var placement : view.plan().adding())
        {
            if (menu.onTablet())
                pressServer(GravingMenu.placeOnNode(placement.glyph(), placement.x(), placement.y(), placement.rotation(), node, design));
            else
                pressServer(GravingMenu.placeButton(placement.glyph(), placement.x(), placement.y(), placement.rotation()));
        }
        picked = null;
        // Laid as one, it is not offered again until the table answers, or a moment passes with the slate as it was, every glyph refused
        laidWork = menu.workStack().copy();
        laidAt = Util.getMillis();
        pinView = null;
        AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
    }

    /** The slate or tablet the pin was last laid on and when, so its plate waits for the table's answer rather than sending the glyphs again. */
    private @Nullable ItemStack laidWork;
    private long                laidAt;
    private static final long LAID_WAIT_MILLIS = 1000;

    private boolean awaitingTable()
    {
        return laidWork != null && ItemStack.isSameItemSameComponents(laidWork, menu.workStack()) && Util.getMillis() - laidAt < LAID_WAIT_MILLIS;
    }

    /**
     * A click on the pinned litany: its mark opens or closes the card, the card's pin unpins it and its plate lays it. A click elsewhere closes a card opened
     * over the table and goes on.
     *
     * @return whether the click was the pin's
     */
    private boolean clickPin(double mouseX, double mouseY)
    {
        if (!pinsCard())
            return false;
        if (pinMarked() && pinMark().contains(mouseX, mouseY))
        {
            pinOpen = !pinOpen;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pinOpen ? 1.2F : 0.9F));
            return true;
        }
        if (pinDrawn == null || !pinDrawn.contains(mouseX, mouseY))
        {
            pinOpen = false;
            return false;
        }
        var shown = shownPattern();
        boolean pattern = shown != null;
        if (pattern ? patternCard.overPin(mouseX, mouseY) : litanyCard.overPin(mouseX, mouseY))
        {
            boolean rubbed = pattern && shown == menu.rubbing();
            if (rubbed)
                rubbingAside = shown;
            // A rubbing of the very pattern pinned is one card, which would only show again as the pin
            if (!rubbed || PinnedPage.isPatternPinned(shown.id()))
                PinnedPage.unpin();
            pinOpen = false;
            pinView = null;
            patternView = null;
            layout();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8F));
        }
        else if (layButton.visible && layButton.active && layButton.isMouseOver(mouseX, mouseY))
        {
            if (pattern)
                layPattern();
            else
                layPinned();
        }
        return true;
    }

    /** The pinned litany's card as last drawn, for tests: where it stands, its plate's middle and whether that plate may be pressed. */
    public boolean pinShown()
    {
        return pinDrawn != null;
    }

    /** The middle of the pin's mark on the card as last drawn, which unpins it. */
    public int[] pinUnpinPosition()
    {
        return shownPattern() != null ? patternCard.pinPosition() : litanyCard.pinPosition();
    }

    public int[] layPosition()
    {
        return new int[] { layButton.getX() + layButton.getWidth() / 2, layButton.getY() + layButton.getHeight() / 2 };
    }

    public boolean layReady()
    {
        var pattern = patternView();
        var view = pattern == null ? pinView() : null;
        return pattern != null ? pattern.ready() : view != null && view.ready();
    }

    public List<Component> pinNotes()
    {
        var pattern = patternView();
        var view = pattern == null ? pinView() : null;
        return pattern != null ? pattern.notes() : view == null ? List.of() : view.notes();
    }

    public int @Nullable [] pinMarkPosition()
    {
        if (!pinMarked())
            return null;
        var mark = pinMark();
        return new int[] { mark.x() + mark.width() / 2, mark.y() + mark.height() / 2 };
    }

    public int @Nullable [] pinCellPosition(int cellX, int cellY)
    {
        return litanyCard.cellCenter(cellX, cellY);
    }

    public int @Nullable [] pinCrystalPosition()
    {
        return litanyCard.crystalCenter();
    }

    private List<Component> cardTooltip(double mouseX, double mouseY)
    {
        return shownPattern() != null ? patternCard.tooltip(mouseX, mouseY) : litanyCard.tooltip(mouseX, mouseY);
    }

    /** The tooltip the pinned card shows at this point, for tests. */
    public List<Component> pinTooltip(double mouseX, double mouseY)
    {
        return pinDrawn != null && pinDrawn.contains(mouseX, mouseY) ? cardTooltip(mouseX, mouseY) : List.of();
    }

    /** The menu's slots belong to the table, so while the graph shows in its place they neither draw nor answer the pointer. */
    @Override
    protected void extractSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (showsTable())
            super.extractSlots(graphics, mouseX, mouseY);
    }

    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY)
    {
        // The pinned litany's card opened over the table hides the slots under it, so they neither light, name their item nor take keys
        return showsTable() && !(pinDrawn != null && pinDrawn.contains(mouseX, mouseY)) && super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    /** Whether the table shows: always, unless a narrow screen's tabs show the tablet's graph instead. */
    private boolean showsTable()
    {
        return !tabbed || !graphTab;
    }

    /** Whether the tablet's graph shows: beside the table, in the hoard's place, or alone under the tabs. */
    private boolean showsGraph()
    {
        return menu.onTablet() && (!tabbed || graphTab);
    }

    private Bounds tableBounds()
    {
        return new Bounds(leftPos, topPos, PANEL_W, PANEL_H);
    }

    /**
     * The hoard's slab hangs past the menu's width, so a click on it must not count as outside and throw what the cursor carries.
     */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top)
    {
        if (foresight.wide())
            return false;
        if (pinDrawn != null && pinDrawn.contains(mouseX, mouseY))
            return false;
        if (showsForesight())
        {
            var pane = foresightPanel();
            if (mouseX >= pane.x() && mouseX < pane.x() + pane.width() && mouseY >= pane.y() && mouseY < pane.y() + pane.height())
                return false;
        }
        if (showsGraph())
        {
            var graph = graphPanel();
            if (mouseX >= graph.x() && mouseX < graph.x() + graph.width() && mouseY >= graph.y() && mouseY < graph.y() + graph.height())
                return false;
        }
        if (showsHoard())
        {
            var side = sidePanel();
            if (mouseX >= side.x() && mouseX < side.x() + side.width() && mouseY >= side.y() && mouseY < side.y() + side.height())
                return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top);
    }

    /** Whether the hoard's slab shows beside the table: while it is linked and the screen holds it. */
    private boolean showsHoard()
    {
        return menu.linked() && hoardFits;
    }

    /**
     * Whether a click lands on the work slot, judged from the click itself rather than the slot the last frame found under the pointer.
     */
    private boolean overWork(double mouseX, double mouseY)
    {
        var slot = menu.slots.get(0);
        return isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY);
    }

    private Bounds sidePanel()
    {
        return new Bounds(leftPos + PANEL_W + SIDE_GAP, topPos, SIDE_W, SIDE_H);
    }

    private Bounds sideTablet()
    {
        var side = sidePanel();
        return new Bounds(side.x() + SIDE_TABLET, side.y() + WELL_Y, SIDE_W - 2 * SIDE_TABLET, SIDE_H - WELL_Y - SIDE_TABLET);
    }

    /**
     * One thing the hoard holds toward a price, where it sits in the hoard's tablet.
     */
    private record Stock(Component name, ItemStack icon, @Nullable Identifier essenceIcon, int essenceColor, int count, boolean drawn, int x, int y)
    {
    }

    /**
     * The hoard's slab beside the table's: its ink on a plate, the shard of each temper's habit on plates four to a row, and the reserve of each element's
     * essence as vials, each section under a quiet label, the way the main tablet sets its socket, weight and vials.
     */
    private List<Stock> stocks()
    {
        var tablet = sideTablet();
        var stocks = new ArrayList<Stock>();
        int x0 = tablet.x() + (tablet.width() - PLATES_ROW * PLATE) / 2;
        int y = tablet.y() + 4 + LABEL_H;
        stocks.add(new Stock(new ItemStack(RuneContent.GRAVING_INK).getHoverName(), new ItemStack(RuneContent.GRAVING_INK), null, 0, menu.hoardInk(),
                picked != null && RuneBalance.cost(picked).payment() == RuneBalance.Payment.INK, x0, y));
        var tempers = Glyph.of(GlyphRole.TEMPER).stream().filter(temper -> temper.habit() != null).toList();
        for (int i = 0; i < tempers.size(); i++)
        {
            var temper = tempers.get(i);
            int at = i + 1;
            stocks.add(new Stock(Component.translatable(MODID + ".graving_screen.stock.shard", Component.translatable(temper.habit().translationKey())),
                    CrystalBundles.shards(CrystalKind.AZURIUM, 1, temper.habit()), null, 0, menu.hoardShards(temper), picked == temper,
                    x0 + at % PLATES_ROW * PLATE, y + at / PLATES_ROW * PLATE));
        }

        y += STOCK_ROWS * PLATE + SECTION_GAP + LABEL_H;
        // Each vial has its essence's icon on its left, so the row is centred with the first icon
        int vialsWidth = RESERVE_ROW * RESERVE_VIAL_W + (RESERVE_ROW - 1) * RESERVE_GAP + RESERVE_ICON + 2;
        int vx = tablet.x() + (tablet.width() - vialsWidth) / 2 + RESERVE_ICON + 2;
        for (int i = 0; i < VIALS.length; i++)
            stocks.add(new Stock(withIcon(VIALS[i], Component.translatable(MODID + ".graving_screen.stock.reserve", RuneText.name(VIALS[i]))), ItemStack.EMPTY, essenceIcon(VIALS[i]),
                    0xFF000000 | rgb(VIALS[i]), menu.reserve(VIALS[i]), picked == VIALS[i], vx + i % RESERVE_ROW * (RESERVE_VIAL_W + RESERVE_GAP),
                    y + i / RESERVE_ROW * RESERVE_ROW_H));
        return stocks;
    }

    private void extractHoardStock(GuiGraphicsExtractor graphics)
    {
        var side = sidePanel();
        var tablet = sideTablet();
        graphics.text(font, Component.translatable(MODID + ".graving_screen.hoard"), side.x() + PAD, side.y() + TITLE_Y, KNOWN_COLOR, false);

        var stocks = stocks();
        label(graphics, tablet, stocks.getFirst().y() - LABEL_H, "stock");
        label(graphics, tablet, stocks.get(stocks.size() - VIALS.length).y() - LABEL_H, "reserve_label");
        for (var stock : stocks)
        {
            if (stock.icon().isEmpty())
                extractReserveVial(graphics, stock);
            else
                extractStockPlate(graphics, stock);
        }
    }

    private void label(GuiGraphicsExtractor graphics, Bounds tablet, int y, String key)
    {
        graphics.text(font, Component.translatable(MODID + ".graving_screen.stock." + key), tablet.x() + 6, y + 1, MUTED_COLOR, false);
        int textEnd = tablet.x() + 8 + font.width(Component.translatable(MODID + ".graving_screen.stock." + key));
        graphics.fill(textEnd, y + 5, tablet.x() + tablet.width() - 6, y + 6, RULE_COLOR);
    }

    /**
     * A plate like the slots below, its item dimmed when the hoard has none, its count in the corner as a stack's, rimmed in teal when the picked glyph draws
     * on it.
     */
    private void extractStockPlate(GuiGraphicsExtractor graphics, Stock stock)
    {
        int x = stock.x();
        int y = stock.y();
        graphics.fill(x, y, x + PLATE, y + PLATE, SLOT_BACK);
        graphics.outline(x, y, PLATE, PLATE, CELL_LINE);
        graphics.item(stock.icon(), x + 1, y + 1);
        if (stock.count() == 0)
            graphics.fill(x + 1, y + 1, x + PLATE - 1, y + PLATE - 1, ARGB.color(0xB0, PLATE_COLOR));
        else
            graphics.itemDecorations(font, stock.icon(), x + 1, y + 1, compact(stock.count()));
        // Drawn over its neighbours' shared edges, so a plate the picked glyph draws on stands out whole
        if (stock.drawn())
            graphics.outline(x, y, PLATE, PLATE, DRAWN_COLOR);
    }

    /**
     * An upright vial like the table's own, filled in its essence's colour by what the reserve holds, with the amount under it.
     */
    private void extractReserveVial(GuiGraphicsExtractor graphics, Stock stock)
    {
        int x = stock.x();
        int y = stock.y();
        graphics.fill(x, y, x + RESERVE_VIAL_W, y + RESERVE_VIAL_H, BAR_BACK);
        int fill = (int) Math.ceil((RESERVE_VIAL_H - 2) * Math.min(1F, stock.count() / (float) RESERVE_SHOWN));
        graphics.fill(x + 1, y + RESERVE_VIAL_H - 1 - fill, x + RESERVE_VIAL_W - 1, y + RESERVE_VIAL_H - 1, stock.essenceColor());
        graphics.outline(x, y, RESERVE_VIAL_W, RESERVE_VIAL_H, stock.drawn() ? DRAWN_COLOR : CELL_LINE);
        if (stock.essenceIcon() != null)
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, stock.essenceIcon(), x - RESERVE_ICON - 2, y + (RESERVE_VIAL_H - RESERVE_ICON) / 2, RESERVE_ICON, RESERVE_ICON);
        var shown = compact(stock.count());
        graphics.text(font, shown, x + (RESERVE_VIAL_W - font.width(shown)) / 2, y + RESERVE_VIAL_H + 3,
                stock.count() == 0 ? LACK_COLOR : stock.drawn() ? PICKED_COLOR : MUTED_COLOR, false);
    }

    private static String compact(int count)
    {
        if (count >= Short.MAX_VALUE)
            return "32k+";
        if (count >= 1_000)
            return (count / 100) / 10F + "k";
        return String.valueOf(count);
    }

    /**
     * Where the pointer shines on the slate, or null when it is off it.
     */
    private float @Nullable [] light(int mouseX, int mouseY)
    {
        if (size() == 0)
            return null;
        int span = size() * CELL;
        if (mouseX < gridX() - LIGHT_RADIUS || mouseY < gridY() - LIGHT_RADIUS || mouseX > gridX() + span + LIGHT_RADIUS
                || mouseY > gridY() + span + LIGHT_RADIUS)
            return null;
        return new float[] { mouseX, mouseY };
    }

    private void extractGlyphs(GuiGraphicsExtractor graphics, Rune rune, int mouseX, int mouseY)
    {
        var light = light(mouseX, mouseY);
        boolean shift = minecraft.hasShiftDown();
        var under = overGrid(mouseX, mouseY) ? rune.at(cellAtX(mouseX), cellAtY(mouseY)) : null;
        for (var placement : rune.placements())
        {
            boolean lifting = shift && placement == under;
            extractPiece(graphics, placement.glyph(), placement.rotation(), placement.x(), placement.y(), 0xFF, lifting ? LACK_COLOR : 0, light);
        }
        if (picked != null && overGrid(mouseX, mouseY) && !shift)
        {
            boolean fits = menu.refusal(picked, originX(picked, mouseX), originY(picked, mouseY), rotation) == null;
            extractPiece(graphics, picked, rotation, originX(picked, mouseX), originY(picked, mouseY), GHOST_ALPHA, fits ? 0 : LACK_COLOR, light);
        }
    }

    /**
     * A glyph cut into the slate: its cells sunk as one dark piece, its characters carved across them a cell each, and a rim round the whole piece with a glint
     * running along it.
     *
     * @param rimOverride a colour for the rim instead of its own glistening one, or 0
     */
    private void extractPiece(GuiGraphicsExtractor graphics, Glyph glyph, int turn, int originX, int originY, int alpha, int rimOverride, float @Nullable [] light)
    {
        var shape = glyph.shape().rotated(turn);
        int rgb = 0xFF000000 | rgb(glyph);
        int x0 = gridX() + originX * CELL;
        int y0 = gridY() + originY * CELL;
        int fill = ARGB.color(alpha * 0xE0 / 0xFF, ARGB.srgbLerp(CARVED_TINT, PLATE_COLOR, rgb));
        for (var cell : shape.cells())
        {
            int x = x0 + cell.x() * CELL;
            int y = y0 + cell.y() * CELL;
            graphics.fill(x, y, x + CELL, y + CELL, fill);
        }
        for (var mark : RuneScript.marks(glyph, turn))
            extractCarving(graphics, carvings[mark.character()][mark.turn()], x0 + mark.x() * CELL, y0 + mark.y() * CELL, rgb, alpha, light);
        extractRim(graphics, glyph, shape, x0, y0, rgb, alpha, rimOverride, light);
    }

    /**
     * One carved character, row by row in runs of one colour. Strokes near the light brighten with it and now and then glint.
     */
    private static void extractCarving(GuiGraphicsExtractor graphics, byte[] cut, int x0, int y0, int rgb, int alpha, float @Nullable [] light)
    {
        long step = Util.getMillis() / GLINT_STEP;
        for (int y = 0; y < CELL; y++)
        {
            int runStart = 0;
            int runColor = 0;
            for (int x = 0; x <= CELL; x++)
            {
                int color = x == CELL ? 0 : toneColor(cut[y * CELL + x], rgb, alpha, x0 + x, y0 + y, light, step);
                if (color != runColor)
                {
                    if (runColor != 0)
                        graphics.fill(x0 + runStart, y0 + y, x0 + x, y0 + y + 1, runColor);
                    runStart = x;
                    runColor = color;
                }
            }
        }
    }

    private static int toneColor(byte tone, int rgb, int alpha, int x, int y, float @Nullable [] light, long step)
    {
        if (tone == RuneCarving.EMPTY)
            return 0;
        if (tone == RuneCarving.GROOVE)
            return ARGB.color(ARGB.alpha(GROOVE_COLOR) * alpha / 0xFF, GROOVE_COLOR);
        int color = switch (tone)
        {
            case RuneCarving.LIGHT -> ARGB.srgbLerp(LIGHT_TINT, rgb, 0xFFFFFFFF);
            case RuneCarving.SHADE -> ARGB.srgbLerp(SHADE_TINT, PLATE_COLOR, rgb);
            case RuneCarving.LESSER -> ARGB.srgbLerp(LESSER_TINT, PLATE_COLOR, rgb);
            default -> rgb;
        };
        float shine = shine(light, x, y);
        if (shine > 0)
        {
            if (glints(x, y, step, shine))
                color = GLINT_COLOR;
            else
                color = ARGB.srgbLerp(shine * LIGHT_GAIN, color, 0xFFFFFFFF);
        }
        return ARGB.color(alpha, color);
    }

    private static float shine(float @Nullable [] light, int x, int y)
    {
        if (light == null)
            return 0;
        float distance = (float) Math.sqrt((x + 0.5F - light[0]) * (x + 0.5F - light[0]) + (y + 0.5F - light[1]) * (y + 0.5F - light[1]));
        float shine = 1 - distance / LIGHT_RADIUS;
        return shine <= 0 ? 0 : shine * shine;
    }

    private static boolean glints(int x, int y, long step, float shine)
    {
        long hash = (x * 73_856_093L) ^ (y * 19_349_663L) ^ (step * 83_492_791L);
        hash ^= hash >>> 13;
        hash *= 0x5bd1e995L;
        hash ^= hash >>> 15;
        return (hash & 0xFFFF) / 65_536F < shine * GLINT_CHANCE;
    }

    /**
     * The rim round a piece: every pixel of its outer edge, lit a little toward white, with a glint travelling round it once each period and brighter near
     * the pointer's light.
     */
    private static void extractRim(GuiGraphicsExtractor graphics, Glyph glyph, ComponentShape shape, int x0, int y0, int rgb, int alpha, int rimOverride,
                                   float @Nullable [] light)
    {
        int width = shape.width() * CELL;
        int height = shape.height() * CELL;
        float centerX = (float) shape.cells().stream().mapToDouble(cell -> cell.x() + 0.5).average().orElse(0) * CELL;
        float centerY = (float) shape.cells().stream().mapToDouble(cell -> cell.y() + 0.5).average().orElse(0) * CELL;
        float phase = ((Util.getMillis() + glyph.index() * 397L + x0 * 31L + y0 * 17L) % RIM_PERIOD) / (float) RIM_PERIOD;
        var cells = new boolean[shape.width()][shape.height()];
        for (var cell : shape.cells())
            cells[cell.x()][cell.y()] = true;
        int base = rimOverride != 0 ? rimOverride : ARGB.srgbLerp(RIM_TINT, rgb, 0xFFFFFFFF);
        int rimAlpha = RIM_ALPHA * alpha / 0xFF;
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++)
            {
                if (!inside(cells, x, y) || inside(cells, x - 1, y) && inside(cells, x + 1, y) && inside(cells, x, y - 1) && inside(cells, x, y + 1))
                    continue;
                int color = base;
                if (rimOverride == 0)
                {
                    float around = (float) ((Math.atan2(y + 0.5 - centerY, x + 0.5 - centerX) / (2 * Math.PI) + 1) % 1);
                    float gap = Math.abs(around - phase);
                    gap = Math.min(gap, 1 - gap);
                    float glint = Math.max(0, 1 - gap / RIM_GLINT);
                    glint = Math.max(glint, shine(light, x0 + x, y0 + y));
                    if (glint > 0)
                        color = ARGB.srgbLerp(glint, base, 0xFFFFFFFF);
                }
                graphics.fill(x0 + x, y0 + y, x0 + x + 1, y0 + y + 1, ARGB.color(rimAlpha, color));
            }
    }

    private static boolean inside(boolean[][] cells, int x, int y)
    {
        return x >= 0 && y >= 0 && x / CELL < cells.length && y / CELL < cells[0].length && cells[x / CELL][y / CELL];
    }

    /**
     * Beside the socket: the rune's weight against what the player bears, notched every five, with what the picked glyph would add; under it the table's six
     * essence vials and, for a staff holding a slate, the way to lift it out. Below: the glyphs the player knows.
     */
    private void extractTablet(GuiGraphicsExtractor graphics, @Nullable Rune rune, int mouseX, int mouseY)
    {
        var tablet = tablet();
        int barX = tablet.x() + BAR_X;
        int barW = tablet.width() - BAR_X - 6;
        int barY = tablet.y() + BAR_Y;
        graphics.text(font, Component.translatable(MODID + ".graving_screen.weight"), barX, tablet.y() + LABEL_Y, MUTED_COLOR, false);
        if (menu.linked())
        {
            var hoard = Component.translatable(MODID + ".graving_screen.hoard");
            graphics.text(font, hoard, tablet.x() + tablet.width() - 6 - font.width(hoard), tablet.y() + LABEL_Y, FITS_COLOR, false);
        }
        graphics.fill(barX, barY, barX + barW, barY + BAR_H, BAR_BACK);
        int bearable = Math.max(1, menu.bearableStrain());
        int weight = menu.weight();
        int added = picked == null ? 0 : picked.weight();
        boolean over = weight + added > bearable;
        int weightEnd = barX + Math.min(barW, barW * weight / bearable);
        graphics.fill(barX, barY, weightEnd, barY + BAR_H, WEIGHT_COLOR);
        int filledEnd = weightEnd;
        if (added > 0)
        {
            filledEnd = barX + Math.min(barW, barW * (weight + added) / bearable);
            ResearchScreen.warnedFill(graphics, weightEnd, barY, filledEnd, barY + BAR_H, over ? LACK_COLOR : ADDED_COLOR);
            // What the picked glyph adds is parted from what the rune weighs already, the two lilacs being close
            if (weight > 0 && filledEnd - weightEnd >= 2)
                graphics.fill(weightEnd, barY, weightEnd + 1, barY + BAR_H, BAR_BACK);
        }
        // Notches dark across the filled bar and light across the empty, so they show on both
        for (int notch = NOTCH; notch < bearable; notch += NOTCH)
        {
            int x = barX + barW * notch / bearable;
            graphics.fill(x, barY, x + 1, barY + BAR_H, x < filledEnd ? NOTCH_COLOR : NOTCH_EMPTY_COLOR);
        }
        // Past the end the bar has no room left to show it, so the whole bar is rimmed red instead
        if (over)
            ResearchScreen.warnedOutline(graphics, barX - 1, barY - 1, barW + 2, BAR_H + 2, LACK_COLOR);

        for (int i = 0; i < VIALS.length; i++)
        {
            int x = barX + i * (VIAL_W + VIAL_GAP);
            int y = tablet.y() + VIALS_Y;
            graphics.fill(x, y, x + VIAL_W, y + VIAL_H, BAR_BACK);
            int tank = menu.tank(VIALS[i]);
            var icon = essenceIcon(VIALS[i]);
            if (icon != null)
            {
                // The icon names the essence; what the tank lacks shades it from the top, so a full vial shows it whole and an empty one only dimly
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon, x + 1, y + 1, VIAL_ICON, VIAL_ICON);
                int held = tank <= 0 ? 0 : Math.min(VIAL_ICON, (int) Math.ceil(VIAL_ICON * tank / (double) RuneBalance.TABLE_TANK));
                if (held < VIAL_ICON)
                    graphics.fill(x + 1, y + 1, x + 1 + VIAL_ICON, y + 1 + VIAL_ICON - held, VIAL_SHADE);
            }
            else
            {
                int fill = (VIAL_H - 2) * tank / RuneBalance.TABLE_TANK;
                graphics.fill(x + 1, y + VIAL_H - 1 - fill, x + VIAL_W - 1, y + VIAL_H - 1, 0xFF000000 | rgb(VIALS[i]));
            }
            // A vial the pocket's reserve backs is rimmed in the hoard's teal
            graphics.outline(x, y, VIAL_W, VIAL_H, menu.reserve(VIALS[i]) > 0 ? FITS_COLOR : CELL_LINE);
        }
        if (staffHoldsSlate())
        {
            var lift = liftBounds();
            boolean hover = overLift(mouseX, mouseY);
            graphics.fill(lift[0], lift[1], lift[0] + lift[2], lift[1] + lift[3], hover ? CELL_LINE : BAR_BACK);
            graphics.outline(lift[0], lift[1], lift[2], lift[3], hover ? PICKED_COLOR : RULE_COLOR);
            var text = Component.translatable(MODID + ".graving_screen.lift");
            graphics.text(font, text, lift[0] + (lift[2] - font.width(text)) / 2, lift[1] + 2, hover ? PICKED_COLOR : MUTED_COLOR, false);
        }

        var palette = palette();
        if (palette.chips().isEmpty())
        {
            var lines = font.split(Component.translatable(MODID + ".graving_screen.no_glyphs"), PALETTE_W);
            for (int i = 0; i < lines.size(); i++)
                graphics.text(font, lines.get(i), tablet.x() + PALETTE_INSET, tablet.y() + PALETTE_Y + i * 10, MUTED_COLOR, false);
            return;
        }
        // Named roles carry their own rules, so the one parting the palette from the vials only shows without them
        if (palette.labels().isEmpty())
            graphics.fill(tablet.x() + PALETTE_INSET, tablet.y() + PALETTE_Y - 3, tablet.x() + tablet.width() - PALETTE_INSET, tablet.y() + PALETTE_Y - 2, RULE_COLOR);
        for (var label : palette.labels())
            extractRoleLabel(graphics, tablet, label);
        for (var chip : palette.chips())
            extractChip(graphics, chip);
    }

    /** A role's name over its chips, quiet like the hoard's section labels, with a rule running on from it. */
    private void extractRoleLabel(GuiGraphicsExtractor graphics, Bounds tablet, RoleLabel label)
    {
        var name = Component.translatable(MODID + ".rune.role." + label.role().name().toLowerCase(Locale.ROOT));
        int x = tablet.x() + PALETTE_INSET;
        graphics.text(font, name, x, label.y(), MUTED_COLOR, false);
        int ruleX = x + font.width(name) + 3;
        int ruleEnd = tablet.x() + tablet.width() - PALETTE_INSET;
        // A stub of rule left by a long name reads as a stray mark, so none is drawn
        if (ruleEnd - ruleX >= ROLE_RULE_LEAST)
            graphics.fill(ruleX, label.y() + 3, ruleEnd, label.y() + 4, RULE_COLOR);
    }

    /**
     * A palette icon: the glyph's first character small and flat, and beside it its shape, a dot of pixels a cell. One that can't be paid for sinks its back
     * and rim and takes a rose notch at its corner, its mark still readable.
     */
    private void extractChip(GuiGraphicsExtractor graphics, Chip chip)
    {
        var glyph = chip.glyph();
        var size = chip.size();
        boolean affords = menu.canAfford(glyph);
        int back = affords ? 0xFF : DIM_ALPHA;
        int mark = affords ? 0xFF : LACK_MARK_ALPHA;
        int rgb = 0xFF000000 | rgb(glyph);
        int x = chip.x();
        int y = chip.y();
        int width = size.width();
        int height = size.height();
        graphics.fill(x, y, x + width, y + height, ARGB.color(back, ARGB.srgbLerp(CARVED_TINT, PLATE_COLOR, rgb)));
        graphics.outline(x, y, width, height, glyph == picked ? PICKED_COLOR : ARGB.color(back, ARGB.srgbLerp(0.5F, PLATE_COLOR, rgb)));
        if (!affords && glyph != picked)
        {
            graphics.fill(x + width - LACK_NOTCH, y + height - 1, x + width, y + height, LACK_COLOR);
            graphics.fill(x + width - 1, y + height - LACK_NOTCH, x + width, y + height, LACK_COLOR);
        }
        var first = RuneScript.marks(glyph, 0).getFirst();
        graphics.blit(RenderPipelines.GUI_TEXTURED, SCRIPT, x + 1, y + (height - SCRIPT_CELL) / 2, first.character() * SCRIPT_CELL, 0, SCRIPT_CELL, SCRIPT_CELL,
                SCRIPT_CELL, SCRIPT_CELL, SCRIPT_W, SCRIPT_H, ARGB.color(mark, rgb));
        // The shape centred in a box four cells a side, right of the character
        var shape = glyph.shape();
        int dot = size.dot();
        int box = 4 * dot;
        int shapeX = x + width - 2 - box + (box - shape.width() * dot) / 2;
        int shapeY = y + (height - shape.height() * dot) / 2;
        for (var cell : shape.cells())
            graphics.fill(shapeX + cell.x() * dot, shapeY + cell.y() * dot, shapeX + (cell.x() + 1) * dot, shapeY + (cell.y() + 1) * dot, ARGB.color(mark, rgb));
    }

    private void extractWhisper(GuiGraphicsExtractor graphics, @Nullable Rune rune, int mouseX, int mouseY)
    {
        Component text;
        int color = MUTED_COLOR;
        if (settingSlate())
        {
            var refusal = menu.setRefusal();
            boolean remembers = GravingMenu.rememberedBy(menu.carrier());
            String set = menu.onTablet() ? "set_node" : remembers ? "set_slate_gear" : menu.carrier().kind() == null ? "set_slate_item" : menu.carrier() == RuneCarrier.VOID_ARMOR || menu.carrier() == RuneCarrier.ASSAULT_STAFF ? "set_slate_mount" : "set_slate";
            text = Component.translatable(MODID + ".graving_screen.whisper." + (refusal != null ? "refusal." + refusal : set), menu.largestComplex());
            if (refusal != null)
                color = LACK_COLOR;
        }
        else if (rune == null)
        {
            var holder = RuneHolders.carrierOf(menu.workStack());
            String empty = menu.onTablet() ? "tablet_empty" : holder == null ? "lay_slate" : GravingMenu.rememberedBy(holder) ? "gear_empty"
                    : holder.kind() == null ? "item_empty" : holder == RuneCarrier.VOID_ARMOR || holder == RuneCarrier.ASSAULT_STAFF ? "mount_empty" : "staff_empty";
            text = Component.translatable(MODID + ".graving_screen.whisper." + empty);
        }
        else if (minecraft.hasShiftDown() && overGrid(mouseX, mouseY) && rune.at(cellAtX(mouseX), cellAtY(mouseY)) != null)
        {
            text = Component.translatable(MODID + ".graving_screen.whisper.lift");
            color = LACK_COLOR;
        }
        else if (picked != null && overGrid(mouseX, mouseY))
        {
            var refusal = menu.refusal(picked, originX(picked, mouseX), originY(picked, mouseY), rotation);
            text = Component.translatable(MODID + ".graving_screen.whisper." + (refusal == null ? "lay" : "refusal." + refusal));
            if (refusal != null)
                color = LACK_COLOR;
        }
        else if (picked != null)
            text = Component.translatable(MODID + ".graving_screen.whisper.turn");
        else if (!rune.isEmpty() && !RuneGrammar.reads(rune, menu.carrier()))
        {
            var flaw = RuneGrammar.flaws(rune, menu.carrier()).iterator().next();
            text = Component.translatable(MODID + ".graving_screen.flaw." + flaw.name().toLowerCase(Locale.ROOT));
        }
        else if (!rune.isEmpty())
        {
            text = Component.translatable(MODID + ".graving_screen.whisper.reads", RuneText.describe(rune));
        }
        else
            text = Component.translatable(MODID + ".graving_screen.whisper.pick");
        // One line fits between the tablet and the inventory: a longer one ends in an ellipsis and is read whole by hovering it
        var line = ResearchScreen.marked(text, color).getString();
        whisperFull = null;
        if (font.width(line) > PANEL_W - 2 * PAD)
        {
            line = font.plainSubstrByWidth(line, PANEL_W - 2 * PAD - font.width(ELLIPSIS)).stripTrailing() + ELLIPSIS;
            whisperFull = ResearchScreen.marked(text, color);
        }
        int x = leftPos + (PANEL_W - font.width(line)) / 2;
        whisperBounds = new int[] { x, topPos + WHISPER_Y, font.width(line), font.lineHeight };
        graphics.text(font, line, x, topPos + WHISPER_Y, color, false);
    }

    /**
     * What the rune shown will do, from the same outcome the server lays down, for the item it is set in or the carrier a bare slate is read as.
     * Worked out again only when the rune, its carrier or the item change.
     */
    private List<Component> foretelling(@Nullable Rune rune, RuneCarrier carrier)
    {
        if (rune == null || rune.isEmpty())
            return List.of();
        var stack = menu.workStack();
        var litany = knownLitany(rune, carrier);
        var laidAs = laidAsLitany(rune, carrier, litany);
        if (foretoldFor == null || !foretoldFor.rune().equals(rune) || foretoldFor.carrier() != carrier
                || !ItemStack.isSameItemSameComponents(foretoldFor.stack(), stack) || !Objects.equals(foretoldFor.litany(), litany)
                || !Objects.equals(foretoldFor.laidAs(), laidAs))
        {
            foretold = RuneForetelling.lines(rune, carrier, stack, inVoid(), litany, laidAs);
            foretoldFor = new Foretold(rune, carrier, stack.copy(), litany, laidAs);
        }
        return foretold;
    }

    private record Foretold(Rune rune, RuneCarrier carrier, ItemStack stack, @Nullable Identifier litany, @Nullable Identifier laidAs)
    {
    }

    /** Staves cast litanies, and a body's slate answers as a graven one. */
    private static boolean castsLitanies(RuneCarrier carrier)
    {
        return carrier == RuneCarrier.STAFF || carrier == RuneCarrier.ASSAULT_STAFF || carrier == RuneCarrier.BODY;
    }

    /** The litany a staff's rune answers as for this player, as the server told which they know, or null: a staff casts it in place of its glyphs. */
    private @Nullable Identifier knownLitany(@Nullable Rune rune, RuneCarrier carrier)
    {
        if (rune == null || !castsLitanies(carrier) || minecraft.level == null)
            return null;
        var answer = Litanies.shown(minecraft.level.registryAccess(), rune, carrier);
        return answer == null ? null : answer.id();
    }

    /** The litany a staff's rune is laid as that this player doesn't know, which then answers as its glyphs, or null. */
    private @Nullable Identifier laidAsLitany(@Nullable Rune rune, RuneCarrier carrier, @Nullable Identifier known)
    {
        if (known != null || rune == null || !castsLitanies(carrier) || minecraft.level == null)
            return null;
        var answer = Litanies.matching(minecraft.level.registryAccess(), rune, carrier, litany -> true);
        return answer == null ? null : answer.id();
    }

    private boolean inVoid()
    {
        return minecraft.level != null && VoidGrafts.isVoid(minecraft.level.dimension());
    }

    // The Foresight

    /** The card of what the Foresight shows this frame, the rune held over the slate included. */
    private List<Component> shownForetelling = List.of();

    /** Whether the screen leaves the Foresight its slab left of the table. */
    private boolean showsForesight()
    {
        return foresightW > 0 && showsTable();
    }

    /** Whether the screen is too narrow for the Foresight's slab, so it is only an icon on the table's slab that opens it wide. */
    private boolean compactForesight()
    {
        return foresightW <= 0;
    }

    /** Whether the tablet's graph offers the rehearsal, as the Foresight that otherwise does is only an icon. */
    private boolean graphRehearses()
    {
        return showsGraph() && !tabbed && compactForesight();
    }

    private Bounds foresightPanel()
    {
        return new Bounds(spanLeft, topPos, foresightW, PANEL_H);
    }

    /**
     * The carrier the Foresight and its card read the rune for: the item's, or for a bare slate, what its toggle names.
     */
    private RuneCarrier shownCarrier()
    {
        var chosen = foresight == null ? null : foresight.chosen();
        return chosen != null ? chosen : menu.carrier();
    }

    /**
     * A bare Lesser slate whose trigger both an armor piece and the body answer may become either: the toggle shows it as one or the other.
     */
    private List<ForesightPane.Choice> bareChoices(@Nullable Rune rune)
    {
        if (rune == null || menu.onTablet() || RuneHolders.carrierOf(menu.workStack()) != null || rune.slate() != SlateSize.LESSER)
            return List.of();
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
        if (trigger == null || !RuneCarrier.ARMOR.triggers().contains(trigger) || !RuneCarrier.BODY.triggers().contains(trigger))
            return List.of();
        return List.of(new ForesightPane.Choice(RuneCarrier.ARMOR, new ItemStack(Items.IRON_CHESTPLATE), Component.translatable(MODID + ".graving_screen.foresight.as.armor")),
                new ForesightPane.Choice(RuneCarrier.BODY, new ItemStack(RuneContent.GRAVEN_MARK), Component.translatable(MODID + ".graving_screen.foresight.as.mark")));
    }

    /**
     * The glyph held over the slate where it would fit, laid in a copy of the rune to show what it would do before it is paid for. Null when nothing is held
     * there or it would not fit.
     */
    private @Nullable Rune whatIf(@Nullable Rune rune, int mouseX, int mouseY)
    {
        if (rune == null || picked == null || !overGrid(mouseX, mouseY))
            return null;
        int x = originX(picked, mouseX);
        int y = originY(picked, mouseY);
        if (rune.refusal(picked, x, y, rotation) != null)
            return null;
        return rune.with(new Rune.Placement(picked, x, y, rotation));
    }

    private void foresee(@Nullable Rune rune, int mouseX, int mouseY)
    {
        foresight.choices(bareChoices(rune));
        foresight.rehearsal(menu.rehearsable() ? this::rehearse : null);
        var held = whatIf(rune, mouseX, mouseY);
        var shown = held != null ? held : rune;
        // A glyph held over a bare slate is read for what the slate would become with it, as the table reads the slate once it is laid, unless the
        // toggle names a carrier
        var carrier = held != null && foresight.chosen() == null && !menu.onTablet() && RuneHolders.carrierOf(menu.workStack()) == null
                      ? RuneHolders.meantFor(held) : shownCarrier();
        Component flaw = null;
        if (shown != null && !shown.isEmpty() && !RuneGrammar.reads(shown, carrier))
            flaw = Component.translatable(MODID + ".graving_screen.flaw." + RuneGrammar.flaws(shown, carrier).iterator().next().name().toLowerCase(Locale.ROOT));
        foresight.show(shown, carrier, menu.workStack(), inVoid(), held != null, flaw, knownLitany(shown, carrier));
        shownForetelling = flaw == null ? foretelling(shown, carrier) : List.of();
    }

    /**
     * Closes the table and shows the face rune or the tablet in the world where the player looks; the slate or the tablet stays on the table.
     */
    private void rehearse()
    {
        press(GravingMenu.rehearseButton(menu.selected()));
        onClose();
    }

    private void extractHovered(GuiGraphicsExtractor graphics, @Nullable Rune rune, int mouseX, int mouseY)
    {
        if (pinDrawn != null && pinDrawn.contains(mouseX, mouseY))
        {
            var lines = cardTooltip(mouseX, mouseY);
            if (lines.isEmpty() && layButton.visible && layButton.isMouseOver(mouseX, mouseY) && !layButton.active)
                lines = pinNotes().isEmpty() ? List.of() : List.of(Component.translatable(MODID + ".litany_pin.lay.blocked").withColor(LACK_COLOR));
            if (!lines.isEmpty())
                ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
            return;
        }
        if (pinMarked() && pinMark().contains(mouseX, mouseY))
        {
            var model = PinnedPage.litany(minecraft);
            var pattern = shownPattern();
            if (pattern != null)
                ResearchScreen.wrappedTooltip(graphics, font, List.of(pattern.name(), Component.translatable(MODID + ".pattern_card.mark").withColor(MUTED_COLOR)), mouseX, mouseY);
            else if (model != null)
                ResearchScreen.wrappedTooltip(graphics, font, List.of(model.name(), Component.translatable(MODID + ".litany_pin.mark").withColor(MUTED_COLOR)), mouseX, mouseY);
            return;
        }
        var listed = patternUnder(mouseX, mouseY);
        if (listed != null)
        {
            ResearchScreen.wrappedTooltip(graphics, font, List.of(listed.name(), listed.does().copy().withColor(MUTED_COLOR),
                    Component.translatable(MODID + ".pattern_card.pick").withStyle(ChatFormatting.DARK_AQUA)), mouseX, mouseY);
            return;
        }
        var chip = chipUnder(mouseX, mouseY);
        // Only a palette chip says what of its price is lacking: a laid glyph is already paid for
        var lacking = chip != null && !menu.canAfford(chip) ? lacking(chip) : null;
        if (chip == null && rune != null && picked == null && overGrid(mouseX, mouseY))
        {
            var placement = rune.at(cellAtX(mouseX), cellAtY(mouseY));
            if (placement != null)
                chip = placement.glyph();
        }
        if (chip != null)
        {
            var lines = new ArrayList<>(RuneText.glyphTooltip(chip, menu::knows));
            if (lacking != null)
                lines.add(lacking);
            ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
        }
        else if (showsTable() && whisperFull != null && overWhisper(mouseX, mouseY))
        {
            var lines = new ArrayList<FormattedCharSequence>(font.split(whisperFull, CARD_LEAST_WRAP + 80));
            graphics.setTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
        else if ((showsForesight() || compactForesight() && showsTable()) && foresight.overIcon(mouseX, mouseY))
            ResearchScreen.wrappedTooltip(graphics, font, List.of(Component.translatable(MODID + ".graving_screen.foresight.expand")), mouseX, mouseY);
        else if (showsForesight() && foresight.overStage(mouseX, mouseY) && !shownForetelling.isEmpty())
        {
            var card = new ArrayList<>(shownForetelling);
            card.add(Component.translatable(MODID + ".graving_screen.foresight.replay").withStyle(ChatFormatting.DARK_GRAY));
            // Wrapped to the room on the wider side of the pointer, so a long line, as a litany's deed, never runs off the screen
            int wrap = Math.max(CARD_LEAST_WRAP, Math.min(CARD_MOST_WRAP, Math.max(mouseX, width - mouseX) - 12));
            var lines = new ArrayList<FormattedCharSequence>();
            for (var line : card)
                lines.addAll(font.split(line, wrap));
            graphics.setTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
        else if (showsForesight() && foresight.overRehearse(mouseX, mouseY) || overGraphRehearse(mouseX, mouseY))
            ResearchScreen.wrappedTooltip(graphics, font, List.of(Component.translatable(MODID + ".graving_screen.foresight.rehearse.hint")), mouseX, mouseY);
        else if (showsForesight() && foresight.toggleUnder(mouseX, mouseY) != null)
            ResearchScreen.wrappedTooltip(graphics, font, List.of(foresight.toggleUnder(mouseX, mouseY)), mouseX, mouseY);
        else if (vialUnder(mouseX, mouseY) != null)
        {
            var vial = vialUnder(mouseX, mouseY);
            ResearchScreen.wrappedTooltip(graphics, font, List.of(withIcon(vial,
                    Component.translatable(MODID + ".graving_screen.vial", RuneText.name(vial), menu.tank(vial), RuneBalance.TABLE_TANK))), mouseX, mouseY);
        }
        else if (stockUnder(mouseX, mouseY) != null)
            ResearchScreen.wrappedTooltip(graphics, font, List.of(stockUnder(mouseX, mouseY)), mouseX, mouseY);
        else if (overHoard(mouseX, mouseY))
            graphics.setTooltipForNextFrame(font, hoardCard(), mouseX, mouseY);
        else if (menu.onTablet() && nodeUnder(mouseX, mouseY) >= 0)
            ResearchScreen.wrappedTooltip(graphics, font, nodeTooltip(nodeUnder(mouseX, mouseY)), mouseX, mouseY);
        else if (staffHoldsSlate() && overLift(mouseX, mouseY))
            ResearchScreen.wrappedTooltip(graphics, font, List.of(Component.translatable(MODID + ".graving_screen.lift.hint")), mouseX, mouseY);
    }

    /** What of a glyph's price is missing, in rose, for its chip's tooltip; null for a price that can always be paid. */
    private static @Nullable Component lacking(Glyph glyph)
    {
        return switch (RuneBalance.cost(glyph).payment())
        {
            case ESSENCE -> Component.translatable(MODID + ".graving_screen.chip.lacking.essence").withColor(LACK_COLOR);
            case INK -> Component.translatable(MODID + ".graving_screen.chip.lacking.ink").withColor(LACK_COLOR);
            case SHARD -> Component.translatable(MODID + ".graving_screen.chip.lacking.shard").withColor(LACK_COLOR);
            case CORRUPTION -> null;
        };
    }

    private boolean overWhisper(int mouseX, int mouseY)
    {
        return whisperBounds != null && mouseX >= whisperBounds[0] && mouseX < whisperBounds[0] + whisperBounds[2] && mouseY >= whisperBounds[1]
               && mouseY < whisperBounds[1] + whisperBounds[3];
    }

    /**
     * The table's vial under the pointer, or null.
     */
    private @Nullable Glyph vialUnder(int mouseX, int mouseY)
    {
        if (!showsTable())
            return null;
        var tablet = tablet();
        int y = tablet.y() + VIALS_Y;
        if (mouseY < y - 1 || mouseY >= y + VIAL_H + 1)
            return null;
        // Each vial answers across its gap too, so the pointer never falls between two
        for (int i = 0; i < VIALS.length; i++)
        {
            int x = tablet.x() + BAR_X + i * (VIAL_W + VIAL_GAP);
            if (mouseX >= x && mouseX < x + VIAL_W + VIAL_GAP)
                return VIALS[i];
        }
        return null;
    }

    /**
     * A line about an element's essence with that essence's icon before it
     */
    private static Component withIcon(Glyph element, Component line)
    {
        var essence = GravingTableTile.essenceOf(element);
        return essence == null ? line : essence.beside(line);
    }

    private static @Nullable Identifier essenceIcon(Glyph element)
    {
        var essence = GravingTableTile.essenceOf(element);
        return essence == null || essence.glyph() == null ? null
                : Identifier.fromNamespaceAndPath(essence.identifier().getNamespace(), "essence/" + essence.identifier().getPath());
    }

    /**
     * The name of the stock under the pointer in the hoard's slab, or null.
     */
    private @Nullable Component stockUnder(int mouseX, int mouseY)
    {
        if (!showsHoard())
            return null;
        for (var stock : stocks())
        {
            int width = stock.icon().isEmpty() ? RESERVE_VIAL_W : PLATE;
            int height = stock.icon().isEmpty() ? RESERVE_VIAL_H : PLATE;
            if (mouseX >= stock.x() && mouseX < stock.x() + width && mouseY >= stock.y() && mouseY < stock.y() + height)
                return stock.name();
        }
        return null;
    }

    /**
     * The hoard label's card: what the link does, and while the screen leaves no room for the hoard's own slab, what it holds toward prices, the stock the
     * picked glyph draws on in teal, or rose when it holds none. Stock it holds none of goes unlisted otherwise.
     */
    private List<FormattedCharSequence> hoardCard()
    {
        var lines = new ArrayList<FormattedCharSequence>(font.split(Component.translatable(MODID + ".graving_screen.hoard.hint"), CARD_LEAST_WRAP + 40));
        if (showsHoard())
            return lines;
        for (var stock : stocks())
        {
            if (stock.count() == 0 && !stock.drawn())
                continue;
            int color = stock.drawn() ? stock.count() == 0 ? LACK_COLOR : DRAWN_COLOR : MUTED_COLOR;
            lines.add(Component.translatable(MODID + ".graving_screen.hoard.count", stock.name(), compact(stock.count())).withColor(color).getVisualOrderText());
        }
        return lines;
    }

    private boolean overHoard(int mouseX, int mouseY)
    {
        if (!menu.linked() || !showsTable())
            return false;
        var tablet = tablet();
        int width = font.width(Component.translatable(MODID + ".graving_screen.hoard"));
        int x = tablet.x() + tablet.width() - 6 - width;
        return mouseX >= x && mouseX < x + width && mouseY >= tablet.y() + LABEL_Y - 1 && mouseY < tablet.y() + LABEL_Y + 9;
    }

    // The Graven Tablet's graph

    private Bounds graphPanel()
    {
        int x = tabbed ? Math.max(0, (width - GRAPH_W) / 2) : leftPos - SIDE_GAP - GRAPH_W;
        return new Bounds(x, topPos, GRAPH_W, GRAPH_H);
    }

    private Bounds graphField()
    {
        var panel = graphPanel();
        return new Bounds(panel.x() + SIDE_TABLET, panel.y() + WELL_Y, GRAPH_W - 2 * SIDE_TABLET, GRAPH_FIELD);
    }

    private int[] graphLiftBounds()
    {
        var panel = graphPanel();
        var field = graphField();
        return new int[] { panel.x() + (GRAPH_W - GRAPH_LIFT_W) / 2, field.y() + field.height() + 48, GRAPH_LIFT_W, GRAPH_LIFT_H };
    }

    /** Under the lift, where the graph has taken the Foresight's column: the tablet's own way to be rehearsed. */
    private int[] graphRehearseBounds()
    {
        var lift = graphLiftBounds();
        return new int[] { lift[0], lift[1] + lift[3] + 2, lift[2], lift[3] };
    }

    private boolean overGraphRehearse(double mouseX, double mouseY)
    {
        if (!graphRehearses() || !menu.rehearsable())
            return false;
        var at = graphRehearseBounds();
        return mouseX >= at[0] && mouseX < at[0] + at[2] && mouseY >= at[1] && mouseY < at[1] + at[3];
    }

    private boolean overGraphLift(double mouseX, double mouseY)
    {
        if (!showsGraph() || menu.design().isEmpty())
            return false;
        var lift = graphLiftBounds();
        return mouseX >= lift[0] && mouseX < lift[0] + lift[2] && mouseY >= lift[1] && mouseY < lift[1] + lift[3];
    }

    /** Each node's top left corner on screen. */
    private List<int[]> nodeCorners()
    {
        var field = graphField();
        var inner = 6;
        int width = field.width() - 2 * inner;
        int height = field.height() - 2 * inner;
        var points = ComplexGraphView.positions(menu.design(), width, height, width / (NODE + 3), height / (NODE + 3));
        var corners = new ArrayList<int[]>();
        for (var point : points)
            corners.add(new int[] { field.x() + inner + point.x() - NODE / 2, field.y() + inner + point.y() - NODE / 2 });
        return corners;
    }

    private int nodeUnder(double mouseX, double mouseY)
    {
        if (!showsGraph())
            return -1;
        var corners = nodeCorners();
        for (int node = 0; node < corners.size(); node++)
        {
            var corner = corners.get(node);
            if (mouseX >= corner[0] && mouseX < corner[0] + NODE && mouseY >= corner[1] && mouseY < corner[1] + NODE)
                return node;
        }
        return -1;
    }

    /**
     * A click on the graph: on a node it picks the node the grid edits, or with shift draws or erases the edge from the picked node to it; on the lift it
     * takes the picked node out of the tablet as its slate.
     */
    private boolean clickGraph(double mouseX, double mouseY, boolean shift)
    {
        var pattern = patternUnder(mouseX, mouseY);
        if (pattern != null)
        {
            pickPattern(pattern);
            return true;
        }
        int node = nodeUnder(mouseX, mouseY);
        if (node >= 0)
        {
            if (!shift)
                menu.select(node);
            else if (menu.linkRefusal(menu.selected(), node) == null)
                press(GravingMenu.link(menu.selected(), node, menu.design()));
            return true;
        }
        if (overGraphLift(mouseX, mouseY) && menu.getCarried().isEmpty())
        {
            // A selection left past a design someone else shrank lifts nothing rather than another node
            var design = menu.design();
            int lifted = menu.selected();
            if (lifted < design.size())
                press(GravingMenu.takeNode(lifted, design));
            return true;
        }
        if (overGraphRehearse(mouseX, mouseY))
        {
            rehearse();
            return true;
        }
        return false;
    }

    private void extractGraph(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var panel = graphPanel();
        var field = graphField();
        var design = menu.design();
        graphics.text(font, Component.translatable(MODID + ".graving_screen.complex"), panel.x() + PAD, panel.y() + TITLE_Y, KNOWN_COLOR, false);

        var corners = nodeCorners();
        int hovered = nodeUnder(mouseX, mouseY);
        boolean shift = minecraft.hasShiftDown();
        for (var edge : design.edges())
        {
            var from = corners.get(edge.from());
            var to = corners.get(edge.to());
            boolean erasing = shift && edge.from() == menu.selected() && edge.to() == hovered;
            extractEdge(graphics, from[0] + NODE / 2, from[1] + NODE / 2, to[0] + NODE / 2, to[1] + NODE / 2, erasing ? LACK_COLOR : EDGE_COLOR);
        }
        // The edge a shift click would draw, as a ghost
        if (shift && hovered >= 0 && hovered != menu.selected() && menu.selected() < corners.size() && !design.linked(menu.selected(), hovered))
        {
            var from = corners.get(menu.selected());
            var to = corners.get(hovered);
            int color = menu.linkRefusal(menu.selected(), hovered) == null ? ARGB.color(GHOST_ALPHA, EDGE_COLOR) : LACK_COLOR;
            extractEdge(graphics, from[0] + NODE / 2, from[1] + NODE / 2, to[0] + NODE / 2, to[1] + NODE / 2, color);
        }
        for (int node = 0; node < corners.size(); node++)
            extractNode(graphics, font, design.nodes().get(node), node, corners.get(node)[0], corners.get(node)[1],
                    node == menu.selected() ? PICKED_COLOR : node == hovered ? FITS_COLOR : 0);

        if (design.isEmpty())
        {
            var listed = listedPatterns();
            extractPatterns(graphics, listed, mouseX, mouseY);
            var lines = font.split(Component.translatable(MODID + ".graving_screen.complex.empty" + (listed.isEmpty() ? "" : ".patterns")), field.width() - 12);
            for (int i = 0; i < lines.size(); i++)
                graphics.text(font, lines.get(i), field.x() + 6, field.y() + 8 + i * 10, MUTED_COLOR, false);
        }

        var count = Component.translatable(MODID + ".graving_screen.complex.count", design.size(), menu.largestComplex());
        graphics.text(font, count, panel.x() + (GRAPH_W - font.width(count)) / 2, field.y() + field.height() + 4, MUTED_COLOR, false);
        var edges = Component.translatable(MODID + ".graving_screen.complex.edges", design.edges().size());
        graphics.text(font, edges, panel.x() + (GRAPH_W - font.width(edges)) / 2, field.y() + field.height() + 14, MUTED_COLOR, false);
        var hint = Component.translatable(MODID + ".graving_screen.complex.hint");
        var hintLines = font.split(hint, GRAPH_W - 2 * PAD);
        for (int i = 0; i < Math.min(2, hintLines.size()); i++)
            graphics.text(font, hintLines.get(i), panel.x() + (GRAPH_W - font.width(hintLines.get(i))) / 2, field.y() + field.height() + 26 + i * 10, MUTED_COLOR, false);

        if (!design.isEmpty())
        {
            var lift = graphLiftBounds();
            boolean hover = overGraphLift(mouseX, mouseY);
            graphics.fill(lift[0], lift[1], lift[0] + lift[2], lift[1] + lift[3], hover ? CELL_LINE : BAR_BACK);
            graphics.outline(lift[0], lift[1], lift[2], lift[3], hover ? PICKED_COLOR : RULE_COLOR);
            var text = Component.translatable(MODID + ".graving_screen.complex.lift", menu.selected() + 1);
            graphics.text(font, text, lift[0] + (lift[2] - font.width(text)) / 2, lift[1] + 3, hover ? PICKED_COLOR : MUTED_COLOR, false);
        }
        if (graphRehearses() && menu.rehearsable())
        {
            var at = graphRehearseBounds();
            boolean hover = overGraphRehearse(mouseX, mouseY);
            graphics.fill(at[0], at[1], at[0] + at[2], at[1] + at[3], hover ? CELL_LINE : BAR_BACK);
            graphics.outline(at[0], at[1], at[2], at[3], hover ? PICKED_COLOR : RULE_COLOR);
            var text = Component.translatable(MODID + ".graving_screen.foresight.rehearse");
            graphics.text(font, text, at[0] + (at[2] - font.width(text)) / 2, at[1] + 3, hover ? PICKED_COLOR : MUTED_COLOR, false);
        }
    }

    /**
     * A node as a small slate: its element's colour sunk into the stone, its number on it, memoriam at the corners of the one laid on the chosen face, rimmed
     * bright while the grid edits it.
     *
     * @param rim the colour of its rim, or 0 for none
     */
    static void extractNode(GuiGraphicsExtractor graphics, Font font, Rune rune, int node, int x, int y, int rim)
    {
        var element = rune.single(GlyphRole.ELEMENT).orElse(null);
        int rgb = element == null ? SLATE_LIGHT : 0xFF000000 | rgb(element);
        graphics.fill(x - 1, y - 1, x + NODE + 1, y + NODE + 1, SLATE_EDGE);
        graphics.fill(x, y, x + NODE, y + NODE, SLATE_COLOR);
        graphics.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, ARGB.srgbLerp(0.35F, PLATE_COLOR, rgb));
        if (node == 0)
        {
            int memoriam = 0xFF000000 | MEMORIAM_RGB;
            for (int[] dot : new int[][] { { x, y }, { x + NODE - 2, y }, { x, y + NODE - 2 }, { x + NODE - 2, y + NODE - 2 } })
                graphics.fill(dot[0], dot[1], dot[0] + 2, dot[1] + 2, memoriam);
        }
        var number = String.valueOf(node + 1);
        boolean reads = RuneGrammar.reads(rune, RuneCarrier.COMPLEX_NODE);
        // A rune that doesn't read yet keeps its number legible, in rose
        graphics.text(font, number, x + (NODE - font.width(number)) / 2 + 1, y + 4, reads ? PICKED_COLOR : LACK_COLOR, false);
        if (rim != 0)
            graphics.outline(x - 2, y - 2, NODE + 4, NODE + 4, rim);
    }

    /**
     * A straight edge from one node's middle to another's, stopping at the second node's rim with an arrowhead, drawn a pixel at a time.
     */
    static void extractEdge(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color)
    {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double length = Math.sqrt(dx * dx + dy * dy);
        if (length < 1)
            return;
        double ux = dx / length;
        double uy = dy / length;
        // Stop where the line leaves the square of the node it points at
        double reach = NODE / 2.0 + 2;
        double stop = length - reach / Math.max(Math.abs(ux), Math.abs(uy));
        double start = reach / Math.max(Math.abs(ux), Math.abs(uy));
        for (double t = start; t <= stop; t += 0.5)
        {
            int px = (int) Math.round(x0 + ux * t);
            int py = (int) Math.round(y0 + uy * t);
            graphics.fill(px, py, px + 1, py + 1, color);
        }
        double tipX = x0 + ux * stop;
        double tipY = y0 + uy * stop;
        for (double t = 0; t <= ARROW; t += 0.5)
            for (int side : new int[] { -1, 1 })
            {
                // Back along the edge and out to either side, at 45 degrees
                int px = (int) Math.round(tipX - ux * t + side * -uy * t);
                int py = (int) Math.round(tipY - uy * t + side * ux * t);
                graphics.fill(px, py, px + 1, py + 1, color);
            }
    }

    private List<Component> nodeTooltip(int node)
    {
        var design = menu.design();
        var rune = design.nodes().get(node);
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable(MODID + ".graving_screen.complex.node", node + 1));
        if (rune.isEmpty())
            lines.add(Component.translatable(MODID + ".rune.blank").withStyle(ChatFormatting.DARK_GRAY));
        else
            lines.add(RuneText.describe(rune).copy().withStyle(ChatFormatting.GRAY));
        if (!rune.isEmpty() && !RuneGrammar.reads(rune, RuneCarrier.COMPLEX_NODE))
        {
            var flaw = RuneGrammar.flaws(rune, RuneCarrier.COMPLEX_NODE).iterator().next();
            lines.add(Component.translatable(MODID + ".graving_screen.flaw." + flaw.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.RED));
        }
        if (node == 0)
            lines.add(Component.translatable(MODID + ".graving_screen.complex.first").withStyle(ChatFormatting.GOLD));
        if (node != menu.selected())
            lines.add(Component.translatable(MODID + ".graving_screen.complex." + (design.linked(menu.selected(), node) ? "unlink" : "link"), menu.selected() + 1)
                    .withStyle(ChatFormatting.DARK_AQUA));
        return lines;
    }

    /** The middle of a tablet node in the graph, for tests to aim at. */
    public int[] nodeCenter(int node)
    {
        var corner = nodeCorners().get(node);
        return new int[] { corner[0] + NODE / 2, corner[1] + NODE / 2 };
    }

    public int[] graphLiftCenter()
    {
        var lift = graphLiftBounds();
        return new int[] { lift[0] + lift[2] / 2, lift[1] + lift[3] / 2 };
    }

    public int[] cellCenter(int cellX, int cellY)
    {
        return new int[] { gridX() + cellX * CELL + CELL / 2, gridY() + cellY * CELL + CELL / 2 };
    }

    /**
     * The middle of a menu slot on screen, for tests to aim at: 0 is the work slot, then the inventory as the menu lists it.
     */
    public int[] slotCenter(int menuIndex)
    {
        var slot = menu.slots.get(menuIndex);
        return new int[] { leftPos + slot.x + 8, topPos + slot.y + 8 };
    }

    public int[] chipCenter(Glyph glyph)
    {
        for (var chip : chips())
            if (chip.glyph() == glyph)
                return new int[] { chip.x() + chip.size().width() / 2, chip.y() + chip.size().height() / 2 };
        throw new IllegalArgumentException("No chip for " + glyph);
    }

    public int[] liftCenter()
    {
        var lift = liftBounds();
        return new int[] { lift[0] + lift[2] / 2, lift[1] + lift[3] / 2 };
    }

    /** The middle of the reading line. */
    public int[] whisperCenter()
    {
        return whisperBounds == null ? new int[] { leftPos + PANEL_W / 2, topPos + WHISPER_Y + 4 }
                                     : new int[] { whisperBounds[0] + whisperBounds[2] / 2, whisperBounds[1] + whisperBounds[3] / 2 };
    }

    /** The glyph picked from the palette, or null, for tests. */
    public @Nullable Glyph picked()
    {
        return picked;
    }

    /** Whether the hoard's slab stands beside the table, for tests. */
    public boolean hoardShown()
    {
        return showsHoard();
    }

    /** The middle of the tablet's hoard label, for tests to aim at. */
    public int[] hoardLabelCenter()
    {
        var tablet = tablet();
        int width = font.width(Component.translatable(MODID + ".graving_screen.hoard"));
        return new int[] { tablet.x() + tablet.width() - 6 - width / 2, tablet.y() + LABEL_Y + 4 };
    }

    /** Whether the reading line was too long and drew cut short, for tests. */
    public boolean whisperCut()
    {
        return whisperFull != null;
    }

    /** The Foretelling card's lines for what the Foresight shows, empty while it doesn't read. */
    public List<Component> foretold()
    {
        return shownForetelling;
    }

    public int[] foresightStageCenter()
    {
        return foresight.stageCenter();
    }

    public int[] foresightExpandCenter()
    {
        return foresight.iconCenter();
    }

    public int[] foresightRehearseCenter()
    {
        if (graphRehearses())
        {
            var at = graphRehearseBounds();
            return new int[] { at[0] + at[2] / 2, at[1] + at[3] / 2 };
        }
        return foresight.rehearseCenter();
    }

    public int[] foresightToggleCenter(int index)
    {
        return foresight.toggleCenter(index);
    }

    public boolean foresightCompact()
    {
        return compactForesight();
    }

    public boolean foresightWide()
    {
        return foresight.wide();
    }

    /** What the Foresight films just now, for tests: null while nothing reads. */
    public net.voxelindustry.voidheart.client.scene.@Nullable Scene foreseen()
    {
        return foresight.scene();
    }

    public boolean foreseesWhatIf()
    {
        return foresight.whatIf();
    }

    public RuneCarrier foreseenCarrier()
    {
        return shownCarrier();
    }

    /** Whether the table and the tablet's graph take turns under tabs, the screen being too narrow for both, for tests. */
    public boolean tabbed()
    {
        return tabbed;
    }

    public boolean tableShown()
    {
        return showsTable();
    }

    public boolean graphShown()
    {
        return showsGraph();
    }

    /**
     * Every slab on screen as x, y, width and height, so a recipe viewer's overlay keeps off them. The Foresight opened wide shades the whole screen, so
     * then the whole screen is kept clear.
     */
    public List<int[]> slabs()
    {
        if (foresight.wide())
            return List.of(new int[] { 0, 0, width, height });
        var slabs = new ArrayList<int[]>();
        if (showsGraph())
            slabs.add(graphSlab());
        if (tabbed)
        {
            slabs.add(tab(false));
            slabs.add(tab(true));
        }
        if (showsTable())
        {
            slabs.add(tableSlab());
            if (showsHoard())
            {
                var side = sidePanel();
                slabs.add(new int[] { side.x(), side.y(), side.width(), side.height() });
            }
            if (showsForesight())
            {
                var pane = foresightPanel();
                slabs.add(new int[] { pane.x(), pane.y(), pane.width(), pane.height() });
            }
            // The pinned litany's card, beside the table or opened over it, takes its clicks before REI's panels
            if (pinDrawn != null)
                slabs.add(new int[] { pinDrawn.x(), pinDrawn.y(), pinDrawn.width(), pinDrawn.height() });
        }
        return slabs;
    }

    /** The table's slab on screen as x, y, width and height, for tests. */
    public int[] tableSlab()
    {
        return new int[] { leftPos, topPos, PANEL_W, PANEL_H };
    }

    /** The graph's slab on screen as x, y, width and height, for tests. */
    public int[] graphSlab()
    {
        var graph = graphPanel();
        return new int[] { graph.x(), graph.y(), graph.width(), graph.height() };
    }

    /** One of the narrow screen's tabs on screen as x, y, width and height, for tests. */
    public int[] tab(boolean graph)
    {
        var tab = graph ? graphTabButton : tableTabButton;
        return new int[] { tab.getX(), tab.getY(), tab.getWidth(), tab.getHeight() };
    }
}
