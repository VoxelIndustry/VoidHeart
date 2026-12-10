package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.hoard.HoardMenu;
import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;

/**
 * The hoard over the player's inventory, cut in a slab of the knowledge repository's voidstone: each kind it holds as a plate in a torn hole, sorted by
 * count, name or mod with the plate beside the search, searched by name, with how full it is under them and one whisper saying what a click does. A
 * plate clicked gives a stack onto the cursor, or into the inventory with shift held; whatever the cursor carries goes into the hoard when clicked over
 * the hole. After each take or put the plates hold still for {@link HoardOrder#HOLD_TICKS}, so they don't slide out from under the cursor between
 * clicks; once the hold runs out they are sorted again, wherever the cursor rests.
 * <p>
 * Per frame: one blit for the baked slab, 36 slot plates, up to 45 item plates with their counts, a gauge and a few lines of text. The slab is baked
 * once per resize, and the listing is sorted and filtered only when it, the search or the sort changes, or a hold runs out.
 */
public class HoardScreen extends AbstractContainerScreen<HoardMenu> implements HoveredItem
{
    static final int PAD     = 8;
    static final int COLUMNS = 9;
    static final int ROWS    = 4;
    static final int CELL    = 18;

    private static final int PANEL_W   = COLUMNS * CELL + 2 * PAD + 6;
    private static final int TITLE_Y   = 8;
    private static final int SEARCH_Y  = 19;
    private static final int SEARCH_H  = 12;
    private static final int WELL_X    = PAD;
    private static final int WELL_Y    = 35;
    private static final int WELL_W    = COLUMNS * CELL;
    private static final int WELL_H    = ROWS * CELL;
    private static final int TEAR      = 3;
    private static final int GAUGE_Y   = WELL_Y + WELL_H + 5;
    private static final int GAUGE_H   = 3;
    private static final int COUNT_Y   = GAUGE_Y + 5;
    private static final int WHISPER_Y = COUNT_Y + 11;
    private static final float COUNT_SCALE = 0.5F;
    static final int   COUNT_COLOR = 0xFFEDE6FF;
    private static final int PANEL_H   = HoardMenu.INVENTORY_Y + 4 * CELL + HoardMenu.HOTBAR_GAP + PAD;

    private static final int CELL_BACK     = 0xB00B0810;
    private static final int CELL_LINE     = 0xFF2A2038;
    private static final int CELL_HOVER    = 0xFF7CE8D6;
    private static final int SLOT_BACK     = 0xF40B0810;
    private static final int OUTLINE_COLOR = 0xFF040208;
    private static final int GAUGE_BACK    = 0xFF08050C;
    private static final int SCROLL_COLOR  = 0xFF4A3860;
    private static final int EMPTIED_VEIL  = 0xC00B0810;

    private static final Identifier PANEL       = Identifier.fromNamespaceAndPath(MODID, "dynamic/hoard_panel");
    private static final Identifier WORKS_PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/works_panel");
    private static final Identifier SIDE_PANEL  = Identifier.fromNamespaceAndPath(MODID, "dynamic/works_side_panel");
    /** The works slab with its hole left clear, laid over the graph so what is panned past the torn edge goes under the stone. */
    private static final Identifier WORKS_RIM   = Identifier.fromNamespaceAndPath(MODID, "dynamic/works_rim");
    private static final int        TAB_Y       = 5;
    private static final int        TAB_H       = 11;
    private static final int        BUTTON_H    = 12;

    @Nullable
    private final WorksView works;
    private boolean worksTab;
    /** The covenant's log, in the same hole as the works. */
    private final HoardLogView log;
    private boolean logTab;
    private ResearchButton hoardTabButton;
    private ResearchButton worksTabButton;
    private ResearchButton logTabButton;
    private ResearchButton backButton;
    private ResearchButton lessButton;
    private ResearchButton moreButton;
    private ResearchButton beginButton;
    private ResearchButton keepButton;
    private ResearchButton cancelButton;
    private ResearchButton stationsButton;
    private ResearchButton scopeButton;
    /** The scope switch's tooltip key last set, so it is only built again when it changes. */
    private String scopeTooltip = "";
    /** The amount to plan, typed or stepped. */
    private EditBox amountBox;
    /** Whether the left button went down on a graph, so moving it pans the graph. */
    private boolean panning;

    private static final int SORT_W = 30;
    /** The sort last chosen, kept for the next hoard opened this session. */
    private static HoardOrder.Sort lastSort = HoardOrder.Sort.COUNT;
    /** The searches last typed in a hoard and in a Reckoning, kept for the next one opened this session. */
    private static String lastHoardSearch = "";
    private static String lastWorksSearch = "";

    private EditBox search;
    private ResearchButton sortButton;
    private HoardOrder.Sort sort = lastSort;
    private List<HoardPayloads.Entry> shown = List.of();
    private int shownListing = -1;
    private String shownSearch = "";
    private HoardOrder.Sort shownSort = sort;
    /** Ticks left before the plates, held still since the last take or put, are sorted again. */
    private int holdTicks;
    /** Whether a listing arrived while the plates were held, so they are out of order. */
    private boolean heldStale;
    private int scroll;
    // The hoard's plate under the cursor in the last frame drawn, which is what the read key reads
    private ItemStack drawnHover = ItemStack.EMPTY;

    public HoardScreen(HoardMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
        works = menu.isWorks() ? new WorksView(menu) : null;
        worksTab = works != null;
        log = new HoardLogView(menu);
    }

    @Override
    protected void init()
    {
        super.init();
        // On a narrow screen the Reckoning moves right, so the slab of orders left of it stays on screen
        if (menu.isWorks())
        {
            int room = WorksView.SIDE_SLAB_W + WorksView.SIDE_GAP + 2;
            if (leftPos < room)
                leftPos = Math.max(0, Math.min(room, width - PANEL_W - 2));
        }
        bakePanel(PANEL, WELL_X, WELL_Y, WELL_W, WELL_H);
        // The works and the covenant's log share one hole
        bakePanel(WORKS_PANEL, WorksView.REGION_X, WorksView.REGION_Y, WorksView.REGION_W, WorksView.REGION_H);
        bakeRim(WORKS_RIM, WorksView.REGION_X, WorksView.REGION_Y, WorksView.REGION_W, WorksView.REGION_H);
        addTabButtons();
        if (works != null)
        {
            works.rimOverlay = this::extractRim;
            // The slab of orders, its hole level with the works hole
            bakePanel(SIDE_PANEL, WorksView.SIDE_SLAB_W, PANEL_H, WorksView.SIDE_PAD, WorksView.REGION_Y, WorksView.SIDE_W + 4, WorksView.REGION_H);
            addWorksButtons();
        }
        // Returning from a page read over it, the screen is laid out again and keeps what was typed; opened anew, it takes up the last search
        var typed = search != null ? search.getValue() : menu.isWorks() ? lastWorksSearch : lastHoardSearch;
        search = new EditBox(font, leftPos + WELL_X + 2, topPos + SEARCH_Y + 2, searchWidth() - 4, SEARCH_H - 2, Component.translatable(MODID + ".hoard.search"));
        search.setValue(typed);
        search.setResponder(text ->
        {
            if (menu.isWorks())
                lastWorksSearch = text;
            else
                lastHoardSearch = text;
        });
        search.setBordered(false);
        search.setTextColor(KNOWN_COLOR);
        search.setHint(Component.translatable(MODID + ".hoard.search").withColor(MUTED_COLOR));
        addRenderableWidget(search);

        sortButton = new ResearchButton(leftPos + WELL_X + WELL_W - SORT_W, topPos + SEARCH_Y, SORT_W, SEARCH_H, true, button -> cycleSort());
        addRenderableWidget(sortButton);
        updateSortButton();
    }

    private static int searchWidth()
    {
        return WELL_W - SORT_W - 2;
    }

    private void cycleSort()
    {
        sort = sort.next();
        lastSort = sort;
        updateSortButton();
    }

    private void updateSortButton()
    {
        var name = sort.name().toLowerCase(Locale.ROOT);
        sortButton.setMessage(Component.translatable(MODID + ".hoard.sort." + name));
        sortButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(MODID + ".hoard.sort." + name + ".tooltip")));
    }

    /**
     * Holds the plates where they are for a while, as the player takes from or puts into the hoard.
     */
    private void hold()
    {
        holdTicks = HoardOrder.HOLD_TICKS;
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        if (works != null)
            works.followAwaited();
        if (holdTicks > 0)
            holdTicks--;
    }

    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int button, net.minecraft.world.inventory.ContainerInput input)
    {
        // Shift-clicking a stack of the inventory puts it into the hoard
        if (input == net.minecraft.world.inventory.ContainerInput.QUICK_MOVE && slot != null && slot.hasItem())
            hold();
        super.slotClicked(slot, slotId, button, input);
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        minecraft.getTextureManager().release(WORKS_PANEL);
        minecraft.getTextureManager().release(WORKS_RIM);
        if (works != null)
            minecraft.getTextureManager().release(SIDE_PANEL);
        super.removed();
    }

    // The slab, baked once: voidstone with a torn hole the hoard shows in, lit from within like the research map

    /**
     * The slab's stone around a hole, the hole itself clear but for the shadow its wall casts, as the void under it is shaded.
     */
    private void bakeRim(Identifier target, int wellX, int wellY, int wellW, int wellH)
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(PANEL_W, PANEL_H, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getMostSignificantBits();
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, wellX, wellY, wellW, wellH, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(PANEL_W - 1 - x, PANEL_H - 1 - y));
                int color;
                if (hole >= 0)
                {
                    float shadow = hole < ResearchVoid.INNER_SHADOW ? (1 - hole / ResearchVoid.INNER_SHADOW) * 0.85F : 0;
                    color = net.minecraft.util.ARGB.color((int) (shadow * 255), ResearchVoid.DEEP_COLOR);
                }
                else if (rim == 0)
                    color = OUTLINE_COLOR;
                else
                    color = ResearchVoid.stoneAt(stone, x, y, Math.min(-hole, rim), seed);
                image.setPixel(x, y, color);
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, target, image);
    }

    private void bakePanel(Identifier target, int wellX, int wellY, int wellW, int wellH)
    {
        bakePanel(target, PANEL_W, PANEL_H, wellX, wellY, wellW, wellH);
    }

    private void bakePanel(Identifier target, int panelW, int panelH, int wellX, int wellY, int wellW, int wellH)
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(panelW, panelH, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getMostSignificantBits();
        var lights = List.of(new ResearchVoid.Light(wellX + wellW / 2D, wellY + wellH / 2D, wellW * 0.7, 0.9, ResearchVoid.LIT_RGB));
        for (int y = 0; y < panelH; y++)
            for (int x = 0; x < panelW; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, wellX, wellY, wellW, wellH, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(panelW - 1 - x, panelH - 1 - y));
                int color;
                if (hole >= 0)
                    color = ResearchVoid.voidAt(x, y, hole, 0, lights, seed);
                else if (rim == 0)
                    color = OUTLINE_COLOR;
                else
                    color = ResearchVoid.stoneAt(stone, x, y, Math.min(-hole, rim), seed);
                image.setPixel(x, y, color);
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, target, image);
    }

    // The works tab of a Reckoning

    private ResearchButton worksButton(int x, int y, int width, int height, boolean quiet, String key, Button.OnPress onPress)
    {
        var button = new ResearchButton(leftPos + x, topPos + y, width, height, quiet, onPress);
        button.setMessage(Component.translatable(MODID + ".works.button." + key));
        addRenderableWidget(button);
        return button;
    }

    private void extractRim(GuiGraphicsExtractor graphics)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, WORKS_RIM, leftPos + WorksView.REGION_X, topPos + WorksView.REGION_Y,
                WorksView.REGION_X, WorksView.REGION_Y, WorksView.REGION_W, WorksView.REGION_H, PANEL_W, PANEL_H);
    }

    private static final int HOARD_TAB_W = 36;
    private static final int WORKS_TAB_W = 36;
    private static final int LOG_TAB_W   = 26;
    private static final int TAB_GAP     = 2;

    /**
     * The hoard's, the works' and the covenant's log's tabs, right to left from the slab's corner. The works' shows only on a Reckoning, the log's
     * only once the server says there is a covenant's log to read, and the hoard's only beside another.
     */
    private void addTabButtons()
    {
        hoardTabButton = worksButton(0, TAB_Y, HOARD_TAB_W, TAB_H, true, "hoard", button -> showTab(false, false));
        worksTabButton = worksButton(0, TAB_Y, WORKS_TAB_W, TAB_H, true, "works", button -> showTab(true, false));
        logTabButton = new ResearchButton(leftPos, topPos + TAB_Y, LOG_TAB_W, TAB_H, true, button -> showTab(false, true));
        logTabButton.setMessage(Component.translatable(MODID + ".hoard.log.tab"));
        addRenderableWidget(logTabButton);
        updateTabButtons();
    }

    private void updateTabButtons()
    {
        boolean logShown = menu.isLogAvailable();
        if (!logShown && logTab)
            showTab(false, false);
        int x = leftPos + PANEL_W - PAD;
        logTabButton.visible = logShown;
        if (logShown)
        {
            x -= LOG_TAB_W;
            logTabButton.setX(x);
            x -= TAB_GAP;
        }
        worksTabButton.visible = works != null;
        if (works != null)
        {
            x -= WORKS_TAB_W;
            worksTabButton.setX(x);
            x -= TAB_GAP;
        }
        hoardTabButton.visible = works != null || logShown;
        hoardTabButton.setX(x - HOARD_TAB_W);
        hoardTabButton.selected = !worksTab && !logTab;
        worksTabButton.selected = worksTab;
        logTabButton.selected = logTab;
    }

    private void addWorksButtons()
    {
        int y = WorksView.CONTROLS_Y;
        int x = WorksView.REGION_X;
        backButton = worksButton(x, y, 11, BUTTON_H, true, "back", button -> works.back());
        lessButton = worksButton(x + 13, y, 11, BUTTON_H, true, "less", button -> works.changeAmount(-1));
        moreButton = worksButton(x + 50, y, 11, BUTTON_H, true, "more", button -> works.changeAmount(1));
        beginButton = worksButton(x + 63, y, 76, BUTTON_H, false, "begin", button -> works.begin());
        keepButton = worksButton(x + 141, y, 27, BUTTON_H, true, "keep", button -> works.keep());
        cancelButton = worksButton(x + 63, y, 76, BUTTON_H, true, "cancel", button -> works.cancelShown());
        stationsButton = worksButton(x, y, 62, BUTTON_H, true, "stations", button -> works.roster = true);
        scopeButton = worksButton(x + 63, y, 76, BUTTON_H, true, "scope.personal", button -> works.toggleScope());
        // A new button shows neither label nor tooltip of the scope until told
        scopeTooltip = "";

        // The amount, typed or stepped, between its steps
        amountBox = new EditBox(font, leftPos + x + 28, topPos + y + 2, 20, BUTTON_H - 2, Component.translatable(MODID + ".works.amount"));
        amountBox.setBordered(false);
        amountBox.setMaxLength(4);
        amountBox.setTextColor(KNOWN_COLOR);
        amountBox.setValue(String.valueOf(works.amount));
        amountBox.setResponder(text ->
        {
            // Only digits stay, and an amount past what can be ordered shows as the most that can
            var digits = text.replaceAll("[^0-9]", "");
            if (!digits.equals(text))
            {
                amountBox.setValue(digits);
                return;
            }
            if (digits.isEmpty())
                return;
            var typed = digits.length() > 9 ? Long.MAX_VALUE : Long.parseLong(digits);
            var clamped = Math.clamp(typed, 1, net.voxelindustry.voidheart.common.content.works.WorksBalance.MAX_ORDER);
            if (clamped != typed)
                amountBox.setValue(String.valueOf(clamped));
            else
                works.typeAmount(clamped);
        });
        addRenderableWidget(amountBox);
        updateWorksButtons();
    }

    private void updateWorksButtons()
    {
        if (works == null)
            return;
        boolean graph = worksTab && works.shownGraph() != null;
        boolean job = worksTab && works.shownJob() != null;
        boolean roster = worksTab && !graph && works.roster;
        backButton.visible = graph || roster;
        stationsButton.visible = worksTab && !graph && !roster;
        // In a covenant of two or more, whose works are shown and ordered into
        // Greyed out on their own works while they may not draw on the covenant's hoard
        scopeButton.visible = worksTab && !graph && !roster && menu.isWorksScopeAvailable();
        scopeButton.active = !menu.isWorksScopeLocked();
        var scope = menu.isWorksForCovenant() ? "covenant" : "personal";
        var tooltip = MODID + ".works.button.scope." + (menu.isWorksScopeLocked() ? "locked" : scope) + ".tooltip";
        if (!tooltip.equals(scopeTooltip))
        {
            scopeTooltip = tooltip;
            scopeButton.setMessage(Component.translatable(MODID + ".works.button.scope." + scope));
            scopeButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(tooltip)));
        }
        lessButton.visible = moreButton.visible = beginButton.visible = keepButton.visible = amountBox.visible = graph && !job;
        cancelButton.visible = job;
        keepButton.setMessage(Component.translatable(MODID + ".works.button." + (works.isKept() ? "kept" : "keep")));
        // Begin turns rose when the plan lacks something: the order still waits for it, but not silently. Neither it nor Keep acts while the
        // amount is blank or the plan for it is still on its way
        // An item awaiting something can't be queued to wait for it, so neither is offered
        boolean awaiting = works.awaits() != null;
        beginButton.warning = !awaiting && works.beginWarns();
        beginButton.active = !awaiting && !amountBox.getValue().isEmpty() && works.planCurrent();
        keepButton.active = !amountBox.getValue().isEmpty() && works.planCurrent() && (!awaiting || works.isKept());
        beginButton.setMessage(Component.translatable(MODID + ".works.button." + (beginButton.warning ? "queue_anyway" : "begin")));
        if (!amountBox.isFocused() && !amountBox.getValue().equals(String.valueOf(works.amount)))
            amountBox.setValue(String.valueOf(works.amount));
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (!worksTab && !logTab)
            super.extractSlots(graphics, mouseX, mouseY);
    }

    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY)
    {
        return !worksTab && !logTab && super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    private String query()
    {
        return search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Shows the works tab or the hoard, for tests.
     */
    public void showWorks(boolean shown)
    {
        showTab(shown, false);
    }

    /**
     * Shows the covenant's log, for tests.
     */
    public void showLog()
    {
        showTab(false, true);
    }

    public boolean logShown()
    {
        return logTab;
    }

    public boolean logTabShown()
    {
        return logTabButton.visible;
    }

    /**
     * @return how many of the log's events the screen holds, for tests
     */
    public int logHeld()
    {
        return log.held();
    }

    /**
     * Scrolls the log to the end of the events held, for tests.
     */
    public void scrollLogToEnd()
    {
        log.scrollToEnd();
    }

    private void showTab(boolean worksShown, boolean logShown)
    {
        worksTab = worksShown && works != null;
        logTab = logShown && !worksTab && menu.isLogAvailable();
        drawnHover = ItemStack.EMPTY;
        if (works != null)
            works.hovered = null;
    }

    /**
     * The middle of a listed or job plate, or of a control, for tests to aim at.
     */
    public int[] worksControl(String name)
    {
        if (name.equals("amount"))
            return new int[] { amountBox.getX() + amountBox.getWidth() / 2, amountBox.getY() + amountBox.getHeight() / 2 };
        var button = switch (name)
        {
            case "back" -> backButton;
            case "less" -> lessButton;
            case "more" -> moreButton;
            case "begin" -> beginButton;
            case "keep" -> keepButton;
            case "cancel" -> cancelButton;
            case "stations" -> stationsButton;
            case "scope" -> scopeButton;
            case "hoard" -> hoardTabButton;
            case "log" -> logTabButton;
            default -> worksTabButton;
        };
        return new int[] { button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2 };
    }

    /**
     * @return the works tab's line under the controls, for tests, without its warning mark
     */
    public String worksWhisper()
    {
        return works == null ? "" : works.whisper(query()).getString().replace(ResearchScreen.WARN_MARK, "");
    }

    /**
     * @return what a control of the works tab reads, for tests
     */
    public String worksControlText(String name)
    {
        return switch (name)
        {
            case "begin" -> beginButton.getMessage().getString();
            case "stations" -> stationsButton.getMessage().getString();
            default -> amountBox.getValue();
        };
    }

    /**
     * @return the left of the slab of orders, for tests
     */
    public int worksSideLeft()
    {
        return WorksView.sideSlab(leftPos);
    }

    public boolean worksGraphShown()
    {
        return works != null && works.shownGraph() != null;
    }

    public int[] whisperCenter()
    {
        return new int[] { leftPos + PANEL_W / 2, topPos + WorksView.WHISPER_Y + font.lineHeight / 2 };
    }

    public int[] worksRegionCenter()
    {
        return new int[] { leftPos + WorksView.REGION_X + WorksView.REGION_W / 2, topPos + WorksView.REGION_Y + WorksView.REGION_H / 2 };
    }

    public float worksZoom()
    {
        return works == null ? 1 : works.zoom;
    }

    public float[] worksPan()
    {
        return works == null ? new float[2] : new float[] { works.panX, works.panY };
    }

    public int[] jobCenter(int index)
    {
        return works == null ? new int[2] : works.jobCenter(index, leftPos, topPos);
    }

    public @Nullable int[] makeableCenter(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant item)
    {
        return works == null ? null : works.listedCenter(item, query(), leftPos, topPos);
    }

    public @Nullable int[] nodeCenter(int node)
    {
        return works == null ? null : works.nodeCenter(node, leftPos, topPos);
    }

    public boolean worksShown()
    {
        return worksTab;
    }

    // The listing

    /**
     * The plates in order. A new search or sort orders them at once, but a listing that arrives while they are held after a take or put keeps every plate
     * in its place, a kind all taken as an empty plate, until the hold runs out.
     */
    /** Each kind's tooltip as the search last read it, so a listing arriving after every take or put does not read them all again. */
    private final Map<ItemVariant, String> tooltips = new HashMap<>();

    private List<HoardPayloads.Entry> shown()
    {
        var query = query();
        boolean asked = !query.equals(shownSearch) || sort != shownSort;
        boolean arrived = menu.getListing() != shownListing;
        boolean released = heldStale && holdTicks <= 0;
        if (!asked && !arrived && !released)
            return shown;

        // Each name is read once here, rather than on every comparison of the sort
        var names = new HashMap<ItemVariant, String>();
        var entries = new ArrayList<HoardPayloads.Entry>();
        // Kinds the search finds only in their tooltip go after those it finds by name
        var byTooltip = new HashSet<ItemVariant>();
        for (var entry : menu.getEntries())
        {
            var stack = entry.variant().toStack();
            var name = nameOf(entry.variant());
            names.put(entry.variant(), name);
            int match = HoardOrder.match(query, name, () -> tooltips.computeIfAbsent(entry.variant(), variant -> tooltipText(minecraft, stack)));
            if (match == HoardOrder.NO_MATCH)
                continue;
            if (match == HoardOrder.TOOLTIP_MATCH)
                byTooltip.add(entry.variant());
            entries.add(entry);
        }
        var order = Comparator.<HoardPayloads.Entry, Boolean>comparing(entry -> byTooltip.contains(entry.variant()))
                .thenComparing(comparator(sort, entry -> names.computeIfAbsent(entry.variant(), HoardScreen::nameOf)));
        if (!asked && holdTicks > 0)
        {
            shown = HoardOrder.held(shown, entries, HoardPayloads.Entry::variant, entry -> new HoardPayloads.Entry(entry.variant(), 0), order);
            heldStale = true;
        }
        else
        {
            entries.sort(order);
            shown = entries;
            heldStale = false;
        }
        shownListing = menu.getListing();
        shownSearch = query;
        shownSort = sort;
        scroll = Math.clamp(scroll, 0, maxScroll());
        return shown;
    }

    /**
     * @return a kind's name, or for the plate gathering what the viewer has yet to learn, what that plate says
     */
    private static String nameOf(ItemVariant variant)
    {
        return variant.isBlank() ? Component.translatable(MODID + ".hoard.veiled").getString() : variant.toStack().getHoverName().getString();
    }

    private Bounds searchBounds()
    {
        return new Bounds(leftPos + WELL_X, topPos + SEARCH_Y, worksTab ? WELL_W : searchWidth(), SEARCH_H);
    }

    private String hintFor = "";
    private Object hintListing;
    private String hint = "";

    /**
     * The rest of a name the search could be typing: among what the hoard holds, the most held first, or among what the works can make. Worked out
     * again only when the search or the list changes.
     */
    private String searchHint()
    {
        var typed = search.getValue();
        Object listing = worksTab ? "works" + menu.getMakeableListing() : menu.getListing();
        if (typed.equals(hintFor) && java.util.Objects.equals(listing, hintListing))
            return hint;
        hintFor = typed;
        hintListing = listing;
        var names = new ArrayList<String>();
        if (worksTab)
            menu.getMakeable().forEach(item -> names.add(item.toStack().getHoverName().getString()));
        else
            menu.getEntries().stream().filter(entry -> !entry.variant().isBlank()).sorted(Comparator.comparingLong(HoardPayloads.Entry::count).reversed())
                    .forEach(entry -> names.add(entry.variant().toStack().getHoverName().getString()));
        hint = SearchHint.complete(typed, names);
        return hint;
    }

    /**
     * What an item's tooltip says under its name, as the player would read it, for the search.
     */
    static String tooltipText(Minecraft minecraft, ItemStack stack)
    {
        var lines = getTooltipFromItem(minecraft, stack);
        var text = new StringBuilder();
        for (int line = 1; line < lines.size(); line++)
            text.append(lines.get(line).getString()).append('\n');
        return text.toString();
    }

    private static Comparator<HoardPayloads.Entry> comparator(HoardOrder.Sort sort, Function<HoardPayloads.Entry, String> nameOf)
    {
        var byCount = Comparator.comparingLong(HoardPayloads.Entry::count).reversed();
        var byName = Comparator.comparing(nameOf, String.CASE_INSENSITIVE_ORDER);
        return switch (sort)
        {
            case COUNT -> byCount.thenComparing(byName);
            case NAME -> byName.thenComparing(byCount);
            case MOD -> Comparator.<HoardPayloads.Entry, String>comparing(
                    entry -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.variant().getItem()).getNamespace())
                    .thenComparing(byName).thenComparing(byCount);
        };
    }

    /**
     * Sets how the plates are sorted, for tests.
     */
    public void sortBy(HoardOrder.Sort sort)
    {
        this.sort = sort;
        lastSort = sort;
        updateSortButton();
    }

    /**
     * @return the kinds shown on the plates, in order, for tests
     */
    public List<HoardPayloads.Entry> shownPlates()
    {
        return List.copyOf(shown());
    }

    public int[] searchCenter()
    {
        return new int[] { search.getX() + search.getWidth() / 2, search.getY() + search.getHeight() / 2 };
    }

    /**
     * @return what the search holds, for tests
     */
    public String searchText()
    {
        return search.getValue();
    }

    /**
     * @return the suggestion the search shows after its caret, for tests
     */
    public String searchSuggestion()
    {
        return searchHint();
    }

    public int[] sortCenter()
    {
        return new int[] { sortButton.getX() + sortButton.getWidth() / 2, sortButton.getY() + sortButton.getHeight() / 2 };
    }

    /**
     * Holds the plates still until {@link #releaseHold()}, for tests, so the hold can't run out while a listing is on its way.
     */
    public void holdPlates()
    {
        holdTicks = Integer.MAX_VALUE;
    }

    /**
     * Lets the hold after a take or put run out at once, for tests.
     */
    public void releaseHold()
    {
        holdTicks = 0;
    }

    private int maxScroll()
    {
        return Math.max(0, (shown.size() + COLUMNS - 1) / COLUMNS - ROWS);
    }

    private boolean overWell(double mouseX, double mouseY)
    {
        return mouseX >= leftPos + WELL_X && mouseX < leftPos + WELL_X + WELL_W && mouseY >= topPos + WELL_Y && mouseY < topPos + WELL_Y + WELL_H;
    }

    @Override
    public ItemStack hoveredItem()
    {
        if (worksTab)
            return works.hovered == null ? ItemStack.EMPTY : works.hovered.toStack();
        if (logTab)
            return ItemStack.EMPTY;
        return drawnHover;
    }

    private @Nullable HoardPayloads.Entry entryAt(double mouseX, double mouseY)
    {
        if (!overWell(mouseX, mouseY))
            return null;
        int column = (int) (mouseX - leftPos - WELL_X) / CELL;
        int row = (int) (mouseY - topPos - WELL_Y) / CELL;
        int index = (scroll + row) * COLUMNS + column;
        var entries = shown();
        return index < entries.size() ? entries.get(index) : null;
    }

    /**
     * How many a plate shows: whole up to a thousand, then shortened.
     */
    static String countText(long count)
    {
        if (count < 1_000)
            return String.valueOf(count);
        if (count < 1_000_000)
            return shorten(count / 1_000D) + "k";
        return shorten(count / 1_000_000D) + "M";
    }

    private static String shorten(double value)
    {
        return value < 10 ? String.format(Locale.ROOT, "%.1f", Math.floor(value * 10) / 10) : String.valueOf((long) value);
    }

    // Input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        // A right click on the search clears it
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && searchBounds().contains(event.x(), event.y()))
        {
            search.setValue("");
            setFocused(search);
            search.setFocused(true);
            return true;
        }
        // The container screen takes every click, so the works view's plates go first: they lie clear of every button
        if (worksTab)
        {
            panning = event.button() == InputConstants.MOUSE_BUTTON_LEFT && works.graphAt(leftPos, topPos, event.x(), event.y());
            return event.button() == InputConstants.MOUSE_BUTTON_LEFT && works.clicked(query(), leftPos, topPos, event.x(), event.y())
                    || event.button() == InputConstants.MOUSE_BUTTON_RIGHT && works.rightClicked(leftPos, topPos, event.x(), event.y())
                    || super.mouseClicked(event, doubleClick);
        }
        if (logTab)
            return super.mouseClicked(event, doubleClick);
        if (!overWell(event.x(), event.y()))
            return super.mouseClicked(event, doubleClick);
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT && event.button() != InputConstants.MOUSE_BUTTON_RIGHT)
            return true;

        // Plates hold still while the player works the hoard, so the next click lands on the same kind
        if (!menu.getCarried().isEmpty())
        {
            var entry = entryAt(event.x(), event.y());
            if (entry != null && entry.count() > 0 && entry.variant().matches(menu.getCarried()) && event.button() == InputConstants.MOUSE_BUTTON_LEFT)
                ClientPlayNetworking.send(new HoardPayloads.Take(menu.containerId, entry.variant(), false));
            else
                ClientPlayNetworking.send(new HoardPayloads.Put(menu.containerId));
            hold();
            return true;
        }

        var entry = entryAt(event.x(), event.y());
        // What the viewer has yet to learn is shown but never handed over, as taking it would name it
        if (entry != null && entry.count() > 0 && !entry.variant().isBlank())
        {
            ClientPlayNetworking.send(new HoardPayloads.Take(menu.containerId, entry.variant(), event.hasShiftDown()));
            hold();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY)
    {
        if (worksTab && panning)
        {
            works.dragged(dragX, dragY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        panning = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (worksTab && scrollY != 0 && works.scrolled(leftPos, topPos, mouseX, mouseY, scrollY))
            return true;
        if (logTab && scrollY != 0 && log.scrolled(leftPos, topPos, mouseX, mouseY, scrollY))
            return true;
        if (overWell(mouseX, mouseY) && scrollY != 0)
        {
            shown();
            scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        boolean enter = event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER;
        if (worksTab)
        {
            // Enter begins the plan shown, Escape goes back a step before it closes the screen
            // Checked against the field as it is now, since the button's state is only refreshed once a frame
            if (enter && beginButton.visible && !amountBox.getValue().isEmpty() && works.planCurrent())
            {
                amountBox.setFocused(false);
                works.begin();
                return true;
            }
            if (event.key() == InputConstants.KEY_ESCAPE && (works.shownGraph() != null || works.roster))
            {
                amountBox.setFocused(false);
                works.back();
                return true;
            }
            if (amountBox.isFocused() && event.key() != InputConstants.KEY_ESCAPE)
                return amountBox.keyPressed(event) || true;
        }
        // Tab takes the suggestion shown after the caret
        if (search.isFocused() && event.key() == InputConstants.KEY_TAB)
        {
            var hint = searchHint();
            if (!hint.isEmpty() && SearchHint.shown(search))
            {
                search.setValue(search.getValue() + hint);
                search.moveCursorToEnd(false);
            }
            return true;
        }
        // Typing in the search never closes the screen or drops an item
        if (search.isFocused() && event.key() != InputConstants.KEY_ESCAPE)
            return search.keyPressed(event) || true;
        return super.keyPressed(event);
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, worksTab || logTab ? WORKS_PANEL : PANEL, leftPos, topPos, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        if (worksTab)
            graphics.blit(RenderPipelines.GUI_TEXTURED, SIDE_PANEL, WorksView.sideSlab(leftPos), topPos, 0, 0, WorksView.SIDE_SLAB_W, PANEL_H,
                    WorksView.SIDE_SLAB_W, PANEL_H);
        for (var slot : worksTab || logTab ? List.<Slot>of() : menu.slots)
        {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + CELL, y + CELL, SLOT_BACK);
            graphics.outline(x, y, CELL, CELL, CELL_LINE);
        }
        if (!logTab)
            ResearchScreen.tablet(graphics, searchBounds());
        if (amountBox != null && amountBox.visible)
            ResearchScreen.tablet(graphics, new Bounds(amountBox.getX() - 2, amountBox.getY() - 2, amountBox.getWidth() + 2, BUTTON_H));
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        // Kept clear of the tabs
        int room = (hoardTabButton.visible ? hoardTabButton.getX() - leftPos : PANEL_W - PAD) - PAD - 4;
        graphics.text(font, font.plainSubstrByWidth(title.getString(), room), PAD, TITLE_Y, KNOWN_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        updateTabButtons();
        updateWorksButtons();
        // The works tab sorts nothing, so its search runs the whole width; the log has none
        sortButton.visible = !worksTab && !logTab;
        search.visible = !logTab;
        if (logTab && search.isFocused())
            search.setFocused(false);
        search.setWidth((worksTab ? WELL_W : searchWidth()) - 4);
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        if (logTab)
        {
            extractLog(graphics, mouseX, mouseY);
            return;
        }
        SearchHint.extract(graphics, font, search, searchHint());
        if (worksTab)
        {
            works.extract(graphics, font, leftPos, topPos, query(), mouseX, mouseY);
            var whisper = works.whisper(query());
            var line = font.plainSubstrByWidth(whisper.getString(), PANEL_W - 2 * PAD);
            var color = whisper.getStyle().getColor() == null ? MUTED_COLOR : whisper.getStyle().getColor().getValue() | 0xFF000000;
            int lineX = leftPos + (PANEL_W - font.width(line)) / 2;
            int lineY = topPos + WorksView.WHISPER_Y;
            graphics.text(font, line, lineX, lineY, color, false);
            // Everything a plan lacks shows above its whisper, each with its icon, so the line stays readable
            var lacking = works.lackingRows();
            if (!lacking.isEmpty() && mouseX >= lineX && mouseX < lineX + font.width(line) && mouseY >= lineY - 1 && mouseY < lineY + font.lineHeight)
            {
                var header = ResearchScreen.warned(Component.translatable(MODID + ".works.whisper.lacking"));
                net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner above = (screenWidth, screenHeight, x, y, tooltipWidth, tooltipHeight) ->
                        new org.joml.Vector2i(Math.clamp(x - tooltipWidth / 2, 4, Math.max(4, screenWidth - tooltipWidth - 4)), Math.max(4, lineY - tooltipHeight - 8));
                graphics.setTooltipForNextFrame(font, List.of(header.getVisualOrderText()), java.util.Optional.of(new ItemRowsTooltip(lacking)), above, mouseX, mouseY,
                        false, null);
            }
            return;
        }
        extractPlates(graphics, mouseX, mouseY);
        extractGauge(graphics);
        extractWhisper(graphics, mouseX, mouseY);
    }

    /**
     * The covenant's log in the works hole, a line saying what it is over it, and asking for older events as the reader nears the end of those held.
     */
    private void extractLog(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var heading = font.plainSubstrByWidth(Component.translatable(MODID + ".hoard.log.heading").getString(), WELL_W);
        graphics.text(font, heading, leftPos + WELL_X, topPos + SEARCH_Y + 2, MUTED_COLOR, false);
        var gameTime = minecraft.level == null ? 0 : minecraft.level.getGameTime();
        log.extract(graphics, font, leftPos, topPos, mouseX, mouseY, gameTime, () -> extractRim(graphics));
        var ask = log.wanted();
        if (ask != null)
            ClientPlayNetworking.send(ask);
        var whisper = Component.translatable(MODID + (menu.isLogMore() ? ".hoard.log.whisper.more" : ".hoard.log.whisper"));
        var line = font.plainSubstrByWidth(whisper.getString(), PANEL_W - 2 * PAD);
        graphics.text(font, line, leftPos + (PANEL_W - font.width(line)) / 2, topPos + WorksView.WHISPER_Y, MUTED_COLOR, false);
    }

    private void extractPlates(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var entries = shown();
        var hovered = entryAt(mouseX, mouseY);
        drawnHover = hovered == null || hovered.variant().isBlank() ? ItemStack.EMPTY : hovered.variant().toStack();
        for (int row = 0; row < ROWS; row++)
            for (int column = 0; column < COLUMNS; column++)
            {
                int index = (scroll + row) * COLUMNS + column;
                int x = leftPos + WELL_X + column * CELL;
                int y = topPos + WELL_Y + row * CELL;
                if (index >= entries.size())
                    continue;
                var entry = entries.get(index);
                if (entry.variant().isBlank())
                {
                    HoardLogView.extractVeiled(graphics, x, y, entry == hovered, minecraft.level == null ? 0 : minecraft.level.getGameTime());
                    extractCount(graphics, font, countText(entry.count()), x + CELL - 1, y + CELL - 1);
                    continue;
                }
                graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, CELL_BACK);
                graphics.outline(x + 1, y + 1, CELL - 2, CELL - 2, entry == hovered ? CELL_HOVER : CELL_LINE);
                var stack = entry.variant().toStack();
                graphics.item(stack, x + 1, y + 1);
                // A kind all taken while the plates are held keeps its place as a dim plate until they are sorted again
                if (entry.count() > 0)
                    extractCount(graphics, font, countText(entry.count()), x + CELL - 1, y + CELL - 1);
                else
                    graphics.fill(x + 2, y + 2, x + CELL - 2, y + CELL - 2, EMPTIED_VEIL);
            }

        if (maxScroll() > 0)
        {
            int trackX = leftPos + WELL_X + WELL_W + 2;
            int barH = Math.max(6, WELL_H * ROWS / (ROWS + maxScroll()));
            int barY = topPos + WELL_Y + (WELL_H - barH) * scroll / maxScroll();
            graphics.fill(trackX, barY, trackX + 2, barY + barH, SCROLL_COLOR);
        }

        if (hovered != null && menu.getCarried().isEmpty())
        {
            if (hovered.variant().isBlank())
                graphics.setTooltipForNextFrame(font, Component.translatable(MODID + ".hoard.veiled"), mouseX, mouseY);
            else
                graphics.setTooltipForNextFrame(font, hovered.variant().toStack(), mouseX, mouseY);
        }
    }

    /**
     * A count in half-size text, its bottom right corner at x, y, so a long count stays inside its plate.
     */
    static void extractCount(GuiGraphicsExtractor graphics, Font font, String count, int x, int y)
    {
        extractCount(graphics, font, count, x, y, COUNT_COLOR);
    }

    static void extractCount(GuiGraphicsExtractor graphics, Font font, String count, int x, int y, int color)
    {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(COUNT_SCALE, COUNT_SCALE);
        graphics.text(font, count, -font.width(count), -font.lineHeight + 1, color, true);
        pose.popMatrix();
    }

    private void extractGauge(GuiGraphicsExtractor graphics)
    {
        int x = leftPos + WELL_X;
        int y = topPos + GAUGE_Y;
        long total = menu.getTotal();
        long capacity = menu.getCapacity();
        boolean over = total > capacity;
        graphics.fill(x, y, x + WELL_W, y + GAUGE_H, GAUGE_BACK);
        int filled = capacity <= 0 ? (total > 0 ? WELL_W : 0) : (int) Math.min(WELL_W, WELL_W * total / capacity);
        ResearchScreen.warnedFill(graphics, x, y, x + filled, y + GAUGE_H, over ? LACK_COLOR : FRONTIER_COLOR);

        var count = (over ? ResearchScreen.WARN_MARK : "") + Component.translatable(MODID + ".hoard.held", countText(total), countText(capacity)).getString();
        graphics.text(font, count, x + (WELL_W - font.width(count)) / 2, topPos + COUNT_Y, over ? LACK_COLOR : MUTED_COLOR, false);
    }

    private void extractWhisper(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        Component text;
        int color = MUTED_COLOR;
        if (menu.getTotal() > menu.getCapacity())
        {
            text = Component.translatable(MODID + ".hoard.whisper.over");
            color = LACK_COLOR;
        }
        else if (!menu.getCarried().isEmpty() && overWell(mouseX, mouseY))
            text = Component.translatable(MODID + ".hoard.whisper.put");
        else if (entryAt(mouseX, mouseY) instanceof HoardPayloads.Entry entry && entry.count() > 0 && !entry.variant().isBlank())
            text = Component.translatable(MODID + ".hoard.whisper.take");
        else if (menu.getEntries().isEmpty() && menu.getCapacity() == 0)
            text = Component.translatable(MODID + ".hoard.whisper.no_room");
        else
            text = Component.translatable(MODID + ".hoard.whisper.shift");

        var line = font.plainSubstrByWidth(ResearchScreen.marked(text, color).getString(), PANEL_W - 2 * PAD);
        graphics.text(font, line, leftPos + (PANEL_W - font.width(line)) / 2, topPos + WHISPER_Y, color, false);
    }

    /**
     * The middle of the plate in a column and row of the hole, for tests to aim at.
     */
    public int[] plateCenter(int column, int row)
    {
        return new int[] { leftPos + WELL_X + column * CELL + CELL / 2, topPos + WELL_Y + row * CELL + CELL / 2 };
    }

    /**
     * The middle of a menu slot on screen, for tests to aim at.
     */
    public int[] slotCenter(int menuSlot)
    {
        var slot = menu.slots.get(menuSlot);
        return new int[] { leftPos + slot.x + 8, topPos + slot.y + 8 };
    }
}
