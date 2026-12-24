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
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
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
 * The hoards over the player's inventory, cut in a slab of the knowledge repository's voidstone as large as the screen allows ({@link HoardFrame}): the
 * viewer's own hoard and their covenant's, each a band of plates in one torn hole under an eyebrow naming it with how full it is and a strip of chips
 * showing its essence reserve ({@link HoardShelf}),
 * sorted by count, name or mod with the plate beside the search, searched by name, and one whisper saying what a click does. A plate clicked gives a
 * stack onto the cursor, or into the inventory with shift held; whatever the cursor carries goes into the band it is clicked over, and a stack
 * shift-clicked from the inventory into the hoard the block opens onto. After each take or put the plates hold still for {@link HoardOrder#HOLD_TICKS},
 * so they don't slide out from under the cursor between clicks; once the hold runs out they are sorted again, wherever the cursor rests. The tab last
 * shown on a Fold and on a Reckoning is shown again on the next one opened.
 * <p>
 * Per frame: one blit for the baked slab, 36 slot plates, up to 130 item plates with their counts, two eyebrows and a few lines of text. The slab is
 * baked once per resize, and the listing is sorted and filtered only when it, the search or the sort changes, or a hold runs out.
 */
public class HoardScreen extends AbstractContainerScreen<HoardMenu> implements HoveredItem
{
    static final int PAD     = HoardFrame.PAD;
    static final int CELL    = HoardFrame.CELL;

    private static final int TITLE_Y   = 8;
    private static final int SEARCH_Y  = 19;
    private static final int SEARCH_H  = 12;
    private static final int WELL_X    = PAD;
    private static final int WELL_Y    = HoardFrame.WELL_Y;
    private static final int TEAR      = 3;
    private static final int GAUGE_H   = 2;
    private static final float COUNT_SCALE = 0.5F;
    static final int   COUNT_COLOR = 0xFFEDE6FF;

    private static final int CELL_BACK     = 0xB00B0810;
    private static final int CELL_LINE     = 0xFF2A2038;
    private static final int CELL_HOVER    = 0xFF7CE8D6;
    private static final int SLOT_BACK     = 0xF40B0810;
    private static final int OUTLINE_COLOR = 0xFF040208;
    private static final int GAUGE_BACK    = 0xFF08050C;
    private static final int SCROLL_COLOR  = 0xFF4A3860;
    private static final int EMPTIED_VEIL  = 0xC00B0810;
    private static final int PINNED_BACK   = 0xE8070509;

    private static final Identifier PANEL       = Identifier.fromNamespaceAndPath(MODID, "dynamic/hoard_panel");
    private static final Identifier WORKS_PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/works_panel");
    private static final Identifier SIDE_PANEL  = Identifier.fromNamespaceAndPath(MODID, "dynamic/works_side_panel");
    /** The works slab with its hole left clear, laid over the graph so what is panned past the torn edge goes under the stone. */
    private static final Identifier WORKS_RIM   = Identifier.fromNamespaceAndPath(MODID, "dynamic/works_rim");
    private static final int        TAB_Y       = 5;

    /** What a hoard screen shows, remembered per kind of screen for the next one opened. */
    private enum Tab
    {
        HOARD, WORKS, LOG
    }

    private static Tab lastFoldTab      = Tab.HOARD;
    private static Tab lastReckoningTab = Tab.WORKS;

    /** The slab's size, fitted to the screen on each resize, shared with the works and the log. */
    private final HoardFrame frame = new HoardFrame();
    /** Where the slab stands; leftPos and topPos instead place the menu's slots, which sit at fixed places, under its plates. */
    private int panelLeft;
    private int panelTop;
    /** Whether the log was the tab last shown, so it is shown once the server says there is one. */
    private boolean awaitingLog;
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
    /** Each section's plates as shown, by section. */
    private final List<List<HoardPayloads.Entry>> shown = new ArrayList<>(java.util.Collections.nCopies(HoardPayloads.SECTIONS, List.of()));
    private int shownListing = -1;
    private String shownSearch = "";
    private HoardOrder.Sort shownSort = sort;
    /** Ticks left before the plates, held still since the last take or put, are sorted again. */
    private int holdTicks;
    /** Whether a listing arrived while the plates were held, so they are out of order. */
    private boolean heldStale;
    /** How far down the shelf of bands the hole is scrolled, in pixels. */
    private int scroll;
    // The hoard's plate under the cursor in the last frame drawn, which is what the read key reads
    private ItemStack drawnHover = ItemStack.EMPTY;

    public HoardScreen(HoardMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, HoardFrame.MIN_COLUMNS * HoardFrame.CELL + 2 * HoardFrame.PAD + HoardFrame.TRACK, HoardFrame.LEAST_H);
        works = menu.isWorks() ? new WorksView(menu, frame) : null;
        var remembered = menu.isWorks() ? lastReckoningTab : lastFoldTab;
        worksTab = works != null && remembered == Tab.WORKS;
        awaitingLog = remembered == Tab.LOG;
        log = new HoardLogView(menu, frame);
    }

    private int panelW()
    {
        return frame.panelWidth();
    }

    private int panelH()
    {
        return frame.panelHeight();
    }

    @Override
    protected void init()
    {
        super.init();
        // The slab is centred alone. A Reckoning's slab of orders hangs on its left, so the slab is cut narrow enough to leave that room on both sides,
        // and only moves right on a screen too small for that
        int besides = menu.isWorks() ? WorksView.SIDE_SLAB_W + WorksView.SIDE_GAP + 2 : 0;
        frame.fit(width, height, 2 * besides);
        panelLeft = Math.max(0, Math.min(width - panelW(), Math.max(besides, (width - panelW()) / 2)));
        panelTop = Math.max(0, (height - panelH()) / 2);
        leftPos = panelLeft + frame.inventoryX() - HoardMenu.INVENTORY_X;
        topPos = panelTop + frame.inventoryY() - HoardMenu.INVENTORY_Y;
        bakePanel(PANEL, WELL_X, WELL_Y, frame.wellWidth(), frame.wellHeight());
        // The works and the covenant's log share one hole
        bakePanel(WORKS_PANEL, WorksView.REGION_X, WorksView.REGION_Y, frame.regionWidth(), frame.regionHeight());
        bakeRim(WORKS_RIM, WorksView.REGION_X, WorksView.REGION_Y, frame.regionWidth(), frame.regionHeight());
        addTabButtons();
        if (works != null)
        {
            works.rimOverlay = this::extractRim;
            // The slab of orders, its hole level with the works hole
            bakePanel(SIDE_PANEL, WorksView.SIDE_SLAB_W, panelH(), WorksView.SIDE_PAD, WorksView.REGION_Y, WorksView.SIDE_W + 4, frame.regionHeight());
            addWorksButtons();
        }
        // Returning from a page read over it, the screen is laid out again and keeps what was typed; opened anew, it takes up the last search
        var typed = search != null ? search.getValue() : menu.isWorks() ? lastWorksSearch : lastHoardSearch;
        search = new EditBox(font, panelLeft + WELL_X + 2, panelTop + SEARCH_Y + 2, searchWidth() - 4, SEARCH_H - 2, Component.translatable(MODID + ".hoard.search"));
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

        sortButton = new ResearchButton(panelLeft + WELL_X + frame.wellWidth() - SORT_W, panelTop + SEARCH_Y, SORT_W, SEARCH_H, true, button -> cycleSort());
        addRenderableWidget(sortButton);
        updateSortButton();
    }

    private int searchWidth()
    {
        return frame.wellWidth() - SORT_W - 2;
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
        int panelW = panelW();
        int panelH = panelH();
        var image = new NativeImage(panelW, panelH, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getMostSignificantBits();
        for (int y = 0; y < panelH; y++)
            for (int x = 0; x < panelW; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, wellX, wellY, wellW, wellH, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(panelW - 1 - x, panelH - 1 - y));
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
        bakePanel(target, panelW(), panelH(), wellX, wellY, wellW, wellH);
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
        var button = new ResearchButton(panelLeft + x, panelTop + y, width, height, quiet, onPress);
        button.setMessage(Component.translatable(MODID + ".works.button." + key));
        addRenderableWidget(button);
        return button;
    }

    private void extractRim(GuiGraphicsExtractor graphics)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, WORKS_RIM, panelLeft + WorksView.REGION_X, panelTop + WorksView.REGION_Y,
                WorksView.REGION_X, WorksView.REGION_Y, frame.regionWidth(), frame.regionHeight(), panelW(), panelH());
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
        logTabButton = new ResearchButton(panelLeft, panelTop + TAB_Y, LOG_TAB_W, TAB_H, true, button -> showTab(false, true));
        logTabButton.setMessage(Component.translatable(MODID + ".hoard.log.tab"));
        addRenderableWidget(logTabButton);
        updateTabButtons();
    }

    private void updateTabButtons()
    {
        boolean logShown = menu.isLogAvailable();
        // A log gone, as the viewer left their covenant, falls back to the hoard without forgetting that the log was the tab chosen
        if (!logShown && logTab)
            showTab(false, false, false);
        if (logShown && awaitingLog)
        {
            awaitingLog = false;
            showTab(false, true, false);
        }
        // The server said there is no log here, so the screen opens as it would have: a Reckoning on its works
        else if (awaitingLog && menu.getLogListing() > 0)
        {
            awaitingLog = false;
            if (works != null)
                showTab(true, false, false);
        }
        int x = panelLeft + panelW() - PAD;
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
        int y = frame.controlsY();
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
        amountBox = new EditBox(font, panelLeft + x + 28, panelTop + y + 2, 20, BUTTON_H - 2, Component.translatable(MODID + ".works.amount"));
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
        showTab(worksShown, logShown, true);
    }

    /**
     * @param chosen whether the player chose it, so the next screen of its kind opens on it
     */
    private void showTab(boolean worksShown, boolean logShown, boolean chosen)
    {
        worksTab = worksShown && works != null;
        logTab = logShown && !worksTab && menu.isLogAvailable();
        if (chosen)
        {
            awaitingLog = false;
            var tab = worksTab ? Tab.WORKS : logTab ? Tab.LOG : Tab.HOARD;
            if (menu.isWorks())
                lastReckoningTab = tab;
            else
                lastFoldTab = tab;
        }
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
     * @return why the works tab greys an item out, for tests, without warning marks; empty for one that can be made
     */
    public List<String> worksWhy(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant item)
    {
        return works == null ? List.of() : works.whyBlocked(item).stream().map(line -> line.getString().replace(ResearchScreen.WARN_MARK, "")).toList();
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
        return WorksView.sideSlab(panelLeft);
    }

    public boolean worksGraphShown()
    {
        return works != null && works.shownGraph() != null;
    }

    public int[] whisperCenter()
    {
        return new int[] { panelLeft + panelW() / 2, panelTop + frame.worksWhisperY() + font.lineHeight / 2 };
    }

    public int[] worksRegionCenter()
    {
        return new int[] { panelLeft + WorksView.REGION_X + frame.regionWidth() / 2, panelTop + WorksView.REGION_Y + frame.regionHeight() / 2 };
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
        return works == null ? new int[2] : works.jobCenter(index, panelLeft, panelTop);
    }

    public @Nullable int[] makeableCenter(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant item)
    {
        return works == null ? null : works.listedCenter(item, query(), panelLeft, panelTop);
    }

    public @Nullable int[] nodeCenter(int node)
    {
        return works == null ? null : works.nodeCenter(node, panelLeft, panelTop);
    }

    public boolean worksShown()
    {
        return worksTab;
    }

    // The listing

    /** Each kind's tooltip as the search last read it, so a listing arriving after every take or put does not read them all again. */
    private final Map<ItemVariant, String> tooltips = new HashMap<>();

    /**
     * Each section's plates in order. A new search or sort orders them at once, but a listing that arrives while they are held after a take or put keeps
     * every plate in its place, a kind all taken as an empty plate, until the hold runs out.
     */
    private List<List<HoardPayloads.Entry>> shown()
    {
        var query = query();
        boolean asked = !query.equals(shownSearch) || sort != shownSort;
        boolean arrived = menu.getListing() != shownListing;
        boolean released = heldStale && holdTicks <= 0;
        if (!asked && !arrived && !released)
            return shown;

        boolean holding = !asked && holdTicks > 0;
        for (int section = 0; section < HoardPayloads.SECTIONS; section++)
            shown.set(section, listed(menu.section(section), shown.get(section), query, holding));
        heldStale = holding;
        shownListing = menu.getListing();
        shownSearch = query;
        shownSort = sort;
        scroll = Math.clamp(scroll, 0, maxScroll());
        return shown;
    }

    private List<HoardPayloads.Entry> listed(HoardMenu.Section section, List<HoardPayloads.Entry> before, String query, boolean holding)
    {
        if (!section.isShown())
            return List.of();
        // Each name is read once here, rather than on every comparison of the sort
        var names = new HashMap<ItemVariant, String>();
        var entries = new ArrayList<HoardPayloads.Entry>();
        // Kinds the search finds only in their tooltip go after those it finds by name
        var byTooltip = new HashSet<ItemVariant>();
        for (var entry : section.getEntries())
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
        if (holding)
            return HoardOrder.held(before, entries, HoardPayloads.Entry::variant, entry -> new HoardPayloads.Entry(entry.variant(), 0), order);
        entries.sort(order);
        return entries;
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
        return new Bounds(panelLeft + WELL_X, panelTop + SEARCH_Y, worksTab ? frame.wellWidth() : searchWidth(), SEARCH_H);
    }

    private String hintFor = "";
    private Object hintListing;
    private String hint = "";

    /**
     * The rest of a name the search could be typing: among what the hoards hold, the most held first, or among what the works can make. Worked out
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
        {
            menu.getMakeable().forEach(item -> names.add(item.toStack().getHoverName().getString()));
            menu.getBlocked().keySet().forEach(item -> names.add(item.toStack().getHoverName().getString()));
        }
        else
            java.util.stream.IntStream.range(0, HoardPayloads.SECTIONS).mapToObj(menu::section).filter(HoardMenu.Section::isShown)
                    .flatMap(section -> section.getEntries().stream()).filter(entry -> !entry.variant().isBlank())
                    .sorted(Comparator.comparingLong(HoardPayloads.Entry::count).reversed())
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
     * @return the kinds shown on the plates of the hoard the block opens onto, in order, for tests
     */
    public List<HoardPayloads.Entry> shownPlates()
    {
        return shownPlates(menu.openedSection());
    }

    /**
     * @return the kinds shown on a section's plates, in order, for tests
     */
    public List<HoardPayloads.Entry> shownPlates(int section)
    {
        return List.copyOf(shown().get(section));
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

    // The shelf of bands, one for each hoard the viewer has

    private List<HoardShelf.Band> bands()
    {
        var entries = shown();
        var counts = new int[HoardPayloads.SECTIONS];
        var chips = new int[HoardPayloads.SECTIONS];
        for (int section = 0; section < HoardPayloads.SECTIONS; section++)
        {
            counts[section] = menu.section(section).isShown() ? entries.get(section).size() : -1;
            chips[section] = chips(menu.section(section)).size();
        }
        return HoardShelf.bands(counts, chips, frame.columns());
    }

    private int maxScroll()
    {
        return HoardShelf.maxScroll(bands(), frame.wellHeight());
    }

    private boolean overWell(double mouseX, double mouseY)
    {
        return mouseX >= panelLeft + WELL_X && mouseX < panelLeft + WELL_X + frame.wellWidth() && mouseY >= panelTop + WELL_Y
                && mouseY < panelTop + WELL_Y + frame.wellHeight();
    }

    /** A point of the hole, down the shelf. */
    private int shelfY(double mouseY)
    {
        return (int) Math.floor(mouseY) - panelTop - WELL_Y + scroll;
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

    /** A plate under the pointer and the section it belongs to. */
    private record Hit(int section, HoardPayloads.Entry entry)
    {
    }

    private @Nullable Hit entryAt(double mouseX, double mouseY)
    {
        if (!overWell(mouseX, mouseY))
            return null;
        var bands = bands();
        int x = (int) Math.floor(mouseX) - panelLeft - WELL_X;
        int y = shelfY(mouseY);
        int index = HoardShelf.plateAt(bands, x, y, scroll);
        var band = HoardShelf.bandAt(bands, y);
        if (index < 0 || band == null)
            return null;
        return new Hit(band.section(), shown().get(band.section()).get(index));
    }

    /**
     * @return the section whose band lies under the pointer, which takes what the cursor carries; the one the block opens onto when there is none
     */
    private int sectionAt(double mouseY)
    {
        var band = HoardShelf.bandAt(bands(), shelfY(mouseY));
        return band == null ? menu.openedSection() : band.section();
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
            panning = event.button() == InputConstants.MOUSE_BUTTON_LEFT && works.graphAt(panelLeft, panelTop, event.x(), event.y());
            return event.button() == InputConstants.MOUSE_BUTTON_LEFT && works.clicked(query(), panelLeft, panelTop, event.x(), event.y())
                    || event.button() == InputConstants.MOUSE_BUTTON_RIGHT && works.rightClicked(panelLeft, panelTop, event.x(), event.y())
                    || super.mouseClicked(event, doubleClick);
        }
        if (logTab)
            return super.mouseClicked(event, doubleClick);
        if (!overWell(event.x(), event.y()))
            return super.mouseClicked(event, doubleClick);
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT && event.button() != InputConstants.MOUSE_BUTTON_RIGHT)
            return true;

        // Plates hold still while the player works the hoard, so the next click lands on the same kind
        var hit = entryAt(event.x(), event.y());
        if (!menu.getCarried().isEmpty())
        {
            // Before any hoard's listing arrived no band says which hoard takes it, so nothing is put
            if (hit == null && bands().isEmpty())
                return true;
            if (hit != null && hit.entry().count() > 0 && hit.entry().variant().matches(menu.getCarried()) && event.button() == InputConstants.MOUSE_BUTTON_LEFT)
                ClientPlayNetworking.send(new HoardPayloads.Take(menu.containerId, hit.section(), hit.entry().variant(),
                        controlHeld(event) ? HoardPayloads.Grab.ONE : HoardPayloads.Grab.STACK));
            else
                ClientPlayNetworking.send(new HoardPayloads.Put(menu.containerId, hit != null ? hit.section() : sectionAt(event.y())));
            hold();
            return true;
        }

        // What the viewer has yet to learn is shown but never handed over, as taking it would name it
        if (hit != null && hit.entry().count() > 0 && !hit.entry().variant().isBlank())
        {
            ClientPlayNetworking.send(new HoardPayloads.Take(menu.containerId, hit.section(), hit.entry().variant(), grab(event)));
            hold();
        }
        return true;
    }

    /**
     * @return how much a click on a plate takes: space fills the inventory, shift a stack into it, control one onto the cursor, a right click half a
     * stack, and a plain click a stack
     */
    private static HoardPayloads.Grab grab(MouseButtonEvent event)
    {
        if (InputConstants.isKeyDown(InputConstants.KEY_SPACE))
            return HoardPayloads.Grab.FILL;
        if (event.hasShiftDown() || Minecraft.getInstance().hasShiftDown())
            return HoardPayloads.Grab.BAG;
        if (controlHeld(event))
            return HoardPayloads.Grab.ONE;
        return event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? HoardPayloads.Grab.HALF : HoardPayloads.Grab.STACK;
    }

    /** Control, or Command on macOS, read from the event and from the keyboard both, since a click may come without its modifiers. */
    private static boolean controlHeld(MouseButtonEvent event)
    {
        return event.hasControlDownWithQuirk() || Minecraft.getInstance().hasControlDown();
    }

    /**
     * The slab grows past the menu's own bounds with the screen, and the slab of orders hangs beside it, so a click on either must not count as outside
     * and throw what the cursor carries.
     */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top)
    {
        if (mouseX >= panelLeft && mouseX < panelLeft + panelW() && mouseY >= panelTop && mouseY < panelTop + panelH())
            return false;
        int side = WorksView.sideSlab(panelLeft);
        return !(worksTab && mouseX >= side && mouseX < side + WorksView.SIDE_SLAB_W && mouseY >= panelTop && mouseY < panelTop + panelH());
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
        if (worksTab && scrollY != 0 && works.scrolled(panelLeft, panelTop, mouseX, mouseY, scrollY))
            return true;
        if (logTab && scrollY != 0 && log.scrolled(panelLeft, panelTop, mouseX, mouseY, scrollY))
            return true;
        if (!worksTab && !logTab && overWell(mouseX, mouseY) && scrollY != 0)
        {
            scroll = Math.clamp(scroll - (int) Math.signum(scrollY) * CELL, 0, maxScroll());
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
        graphics.blit(RenderPipelines.GUI_TEXTURED, worksTab || logTab ? WORKS_PANEL : PANEL, panelLeft, panelTop, 0, 0, panelW(), panelH(), panelW(), panelH());
        if (worksTab)
            graphics.blit(RenderPipelines.GUI_TEXTURED, SIDE_PANEL, WorksView.sideSlab(panelLeft), panelTop, 0, 0, WorksView.SIDE_SLAB_W, panelH(),
                    WorksView.SIDE_SLAB_W, panelH());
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
        // Drawn from where the menu's slots are placed, so placed back over the slab, and kept clear of the tabs
        int room = (hoardTabButton.visible ? hoardTabButton.getX() - panelLeft : panelW() - PAD) - PAD - 4;
        graphics.text(font, font.plainSubstrByWidth(title.getString(), room), panelLeft - leftPos + PAD, panelTop - topPos + TITLE_Y, KNOWN_COLOR, false);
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
        search.setWidth((worksTab ? frame.wellWidth() : searchWidth()) - 4);
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        if (logTab)
        {
            extractLog(graphics, mouseX, mouseY);
            return;
        }
        SearchHint.extract(graphics, font, search, searchHint());
        if (worksTab)
        {
            works.extract(graphics, font, panelLeft, panelTop, query(), mouseX, mouseY);
            var whisper = works.whisper(query());
            var line = font.plainSubstrByWidth(whisper.getString(), panelW() - 2 * PAD);
            var color = whisper.getStyle().getColor() == null ? MUTED_COLOR : whisper.getStyle().getColor().getValue() | 0xFF000000;
            int lineX = panelLeft + (panelW() - font.width(line)) / 2;
            int lineY = panelTop + frame.worksWhisperY();
            graphics.text(font, line, lineX, lineY, color, false);
            // Everything a plan lacks shows above its whisper, each with its icon, so the line stays readable
            var lacking = works.lackingRows();
            if (!lacking.isEmpty() && mouseX >= lineX && mouseX < lineX + font.width(line) && mouseY >= lineY - 1 && mouseY < lineY + font.lineHeight)
            {
                var header = ResearchScreen.warned(Component.translatable(MODID + ".works.whisper.lacking"));
                net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner above = (screenWidth, screenHeight, x, y, tooltipWidth, tooltipHeight) ->
                        new org.joml.Vector2i(Math.clamp(x - tooltipWidth / 2, 4, Math.max(4, screenWidth - tooltipWidth - 4)), Math.max(4, lineY - tooltipHeight - 8));
                graphics.setTooltipForNextFrame(font, ResearchScreen.wrapped(font, List.of(header)), java.util.Optional.of(new ItemRowsTooltip(lacking)), above, mouseX, mouseY,
                        false, null);
            }
            return;
        }
        extractShelf(graphics, mouseX, mouseY);
        extractWhisper(graphics, mouseX, mouseY);
    }

    /**
     * The covenant's log in the works hole, a line saying what it is over it, and asking for older events as the reader nears the end of those held.
     */
    private void extractLog(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var heading = font.plainSubstrByWidth(Component.translatable(MODID + ".hoard.log.heading").getString(), frame.wellWidth());
        graphics.text(font, heading, panelLeft + WELL_X, panelTop + SEARCH_Y + 2, MUTED_COLOR, false);
        var gameTime = minecraft.level == null ? 0 : minecraft.level.getGameTime();
        log.extract(graphics, font, panelLeft, panelTop, mouseX, mouseY, gameTime, () -> extractRim(graphics));
        var ask = log.wanted();
        if (ask != null)
            ClientPlayNetworking.send(ask);
        var whisper = Component.translatable(MODID + (menu.isLogMore() ? ".hoard.log.whisper.more" : ".hoard.log.whisper"));
        var line = font.plainSubstrByWidth(whisper.getString(), panelW() - 2 * PAD);
        graphics.text(font, line, panelLeft + (panelW() - font.width(line)) / 2, panelTop + frame.worksWhisperY(), MUTED_COLOR, false);
    }

    /**
     * Every band of the shelf scrolled into the hole: its eyebrow, then its plates or why it has none. The eyebrow of a band scrolled past its top stays
     * pinned over its plates.
     */
    private void extractShelf(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var entries = shown();
        var bands = bands();
        scroll = Math.clamp(scroll, 0, HoardShelf.maxScroll(bands, frame.wellHeight()));
        var hovered = entryAt(mouseX, mouseY);
        var chipHover = chipAt(mouseX, mouseY);
        drawnHover = hovered == null || hovered.entry().variant().isBlank() ? ItemStack.EMPTY : hovered.entry().variant().toStack();
        int wellLeft = panelLeft + WELL_X;
        int wellTop = panelTop + WELL_Y;
        int wellBottom = wellTop + frame.wellHeight();
        long gameTime = minecraft.level == null ? 0 : minecraft.level.getGameTime();

        graphics.enableScissor(wellLeft, wellTop, wellLeft + frame.wellWidth(), wellBottom);
        for (var band : bands)
        {
            int bandTop = wellTop + band.top() - scroll;
            if (bandTop + band.bottom() - band.top() <= wellTop || bandTop >= wellBottom)
                continue;
            extractEyebrow(graphics, menu.section(band.section()), band.section(), wellLeft, bandTop, false);
            extractStrip(graphics, band, wellLeft, wellTop + band.stripTop() - scroll, chipHover);
            var plates = entries.get(band.section());
            if (plates.isEmpty())
            {
                extractEmptyBand(graphics, menu.section(band.section()), band.section(), wellLeft, wellTop + band.platesTop() - scroll);
                continue;
            }
            for (int index = 0; index < plates.size(); index++)
            {
                int x = wellLeft + index % frame.columns() * CELL;
                int y = wellTop + band.platesTop() - scroll + index / frame.columns() * CELL;
                if (y + CELL <= wellTop || y >= wellBottom)
                    continue;
                var entry = plates.get(index);
                extractPlate(graphics, entry, x, y, hovered != null && hovered.entry() == entry, gameTime);
            }
        }
        var pinned = HoardShelf.pinned(bands, scroll);
        if (pinned != null)
            extractEyebrow(graphics, menu.section(pinned.section()), pinned.section(), wellLeft, wellTop + HoardShelf.pinnedTop(pinned, scroll) - scroll, true);
        graphics.disableScissor();

        int maxScroll = HoardShelf.maxScroll(bands, frame.wellHeight());
        if (maxScroll > 0)
        {
            int trackX = wellLeft + frame.wellWidth() + 2;
            int wellH = frame.wellHeight();
            int barH = Math.max(6, wellH * wellH / HoardShelf.height(bands));
            int barY = wellTop + (wellH - barH) * scroll / maxScroll;
            graphics.fill(trackX, barY, trackX + 2, barY + barH, SCROLL_COLOR);
        }

        if (chipHover != null && menu.getCarried().isEmpty())
            ResearchScreen.wrappedTooltip(graphics, font, chipTooltip(chipHover.chip()), mouseX, mouseY);

        if (hovered != null && menu.getCarried().isEmpty())
        {
            if (hovered.entry().variant().isBlank())
                ResearchScreen.wrappedTooltip(graphics, font, Component.translatable(MODID + ".hoard.veiled"), mouseX, mouseY);
            else
                graphics.setTooltipForNextFrame(font, hovered.entry().variant().toStack(), mouseX, mouseY);
        }
    }

    private void extractPlate(GuiGraphicsExtractor graphics, HoardPayloads.Entry entry, int x, int y, boolean hovered, long gameTime)
    {
        if (entry.variant().isBlank())
        {
            HoardLogView.extractVeiled(graphics, x, y, hovered, gameTime);
            extractCount(graphics, font, countText(entry.count()), x + CELL - 1, y + CELL - 1);
            return;
        }
        graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, CELL_BACK);
        graphics.outline(x + 1, y + 1, CELL - 2, CELL - 2, hovered ? CELL_HOVER : CELL_LINE);
        graphics.item(entry.variant().toStack(), x + 1, y + 1);
        // A kind all taken while the plates are held keeps its place as a dim plate until they are sorted again
        if (entry.count() > 0)
            extractCount(graphics, font, countText(entry.count()), x + CELL - 1, y + CELL - 1);
        else
            graphics.fill(x + 2, y + 2, x + CELL - 2, y + CELL - 2, EMPTIED_VEIL);
    }

    /**
     * A band's eyebrow: whose hoard it is on the left, how much it holds of its room on the right, and between them a thin gauge of the same, rose with a
     * mark once it holds more than its room.
     */
    private void extractEyebrow(GuiGraphicsExtractor graphics, HoardMenu.Section section, int index, int x, int y, boolean pinned)
    {
        int width = frame.wellWidth();
        if (pinned)
        {
            graphics.fill(x, y, x + width, y + HoardShelf.EYEBROW_H, PINNED_BACK);
            graphics.fill(x, y + HoardShelf.EYEBROW_H - 1, x + width, y + HoardShelf.EYEBROW_H, CELL_LINE);
        }
        long total = section.getTotal();
        long capacity = section.getCapacity();
        boolean over = total > capacity;
        var count = (over ? ResearchScreen.WARN_MARK : "") + Component.translatable(MODID + ".hoard.held", countText(total), countText(capacity)).getString();
        int countWidth = font.width(count);
        var label = font.plainSubstrByWidth(sectionName(section, index).getString(), Math.max(0, width - countWidth - 24));
        int textY = y + 2;
        graphics.text(font, label, x + 1, textY, KNOWN_COLOR, false);
        graphics.text(font, count, x + width - countWidth - 1, textY, over ? LACK_COLOR : MUTED_COLOR, false);

        int gaugeLeft = x + 1 + font.width(label) + 5;
        int gaugeRight = x + width - countWidth - 6;
        if (gaugeRight - gaugeLeft < 6)
            return;
        int gaugeY = textY + 3;
        graphics.fill(gaugeLeft, gaugeY, gaugeRight, gaugeY + GAUGE_H, GAUGE_BACK);
        int span = gaugeRight - gaugeLeft;
        int filled = capacity <= 0 ? (total > 0 ? span : 0) : (int) Math.min(span, span * total / capacity);
        ResearchScreen.warnedFill(graphics, gaugeLeft, gaugeY, gaugeLeft + filled, gaugeY + GAUGE_H, over ? LACK_COLOR : FRONTIER_COLOR);
    }

    // The reserve strip: one chip for each essence the hoard's reserve holds or has vessels attuned to, and one for the room of vessels attuned to none

    /**
     * One chip of a reserve strip.
     *
     * @param aspect the essence, or null for the room no essence has taken yet
     */
    private record Chip(@Nullable EssenceType aspect, long amount, long capacity)
    {
    }

    private record ChipHit(int section, Chip chip)
    {
    }

    private static List<Chip> chips(HoardMenu.Section section)
    {
        if (!section.isShown())
            return List.of();
        var chips = new ArrayList<Chip>();
        for (var essence : section.getReserve())
        {
            var aspect = EssenceRegistry.ESSENCE_REGISTRY.getValue(essence.aspect());
            if (aspect != null)
                chips.add(new Chip(aspect, essence.amount(), essence.capacity()));
        }
        if (section.getFreeRoom() > 0)
            chips.add(new Chip(null, 0, section.getFreeRoom()));
        return chips;
    }

    private @Nullable ChipHit chipAt(double mouseX, double mouseY)
    {
        if (!overWell(mouseX, mouseY))
            return null;
        var bands = bands();
        int x = (int) Math.floor(mouseX) - panelLeft - WELL_X;
        int y = shelfY(mouseY);
        var pinned = HoardShelf.pinned(bands, scroll);
        if (pinned != null)
        {
            int pinnedTop = HoardShelf.pinnedTop(pinned, scroll);
            if (y >= pinnedTop && y < pinnedTop + HoardShelf.EYEBROW_H)
                return null;
        }
        var band = HoardShelf.bandAt(bands, y);
        if (band == null)
            return null;
        int index = band.chipAt(x, y);
        if (index < 0)
            return null;
        return new ChipHit(band.section(), chips(menu.section(band.section())).get(index));
    }

    /**
     * A band's reserve strip: each essence as its glyph and how much is held, over a thin gauge of the room its vessels give it, in the essence's own
     * colour; the room attuned to none last, as an empty gauge with its size.
     */
    private void extractStrip(GuiGraphicsExtractor graphics, HoardShelf.Band band, int x, int y, @Nullable ChipHit hovered)
    {
        var chips = chips(menu.section(band.section()));
        int perRow = band.chipsPerRow();
        for (int index = 0; index < chips.size(); index++)
        {
            var chip = chips.get(index);
            int chipX = x + index % perRow * HoardShelf.CHIP_W;
            int chipY = y + index / perRow * HoardShelf.CHIP_H;
            boolean lit = hovered != null && hovered.section() == band.section() && hovered.chip().equals(chip);
            extractChip(graphics, chip, chipX, chipY, lit);
        }
    }

    private void extractChip(GuiGraphicsExtractor graphics, Chip chip, int x, int y, boolean hovered)
    {
        int right = x + HoardShelf.CHIP_W - 3;
        if (hovered)
            graphics.outline(x, y, HoardShelf.CHIP_W - 2, HoardShelf.CHIP_H, CELL_HOVER);
        int textX = x + 2;
        var icon = chip.aspect() == null ? null : chip.aspect().iconText();
        if (icon != null)
        {
            graphics.text(font, icon, textX, y + 1, 0xFFFFFFFF, false);
            textX += font.width(icon) + 1;
        }
        var amount = chip.aspect() == null ? countText(chip.capacity()) : countText(chip.amount());
        amount = font.plainSubstrByWidth(amount, right - textX);
        graphics.text(font, amount, textX, y + 1, chip.aspect() == null ? MUTED_COLOR : KNOWN_COLOR, false);

        int gaugeY = y + HoardShelf.CHIP_H - GAUGE_H - 1;
        graphics.fill(x + 2, gaugeY, right, gaugeY + GAUGE_H, GAUGE_BACK);
        if (chip.aspect() == null)
        {
            // Room no essence has taken yet: a dotted gauge, unclaimed rather than empty
            for (int dot = x + 2; dot < right; dot += 2)
                graphics.fill(dot, gaugeY + (dot - x) / 2 % 2, dot + 1, gaugeY + (dot - x) / 2 % 2 + 1, SCROLL_COLOR);
            return;
        }
        int span = right - x - 2;
        int filled = chip.capacity() <= 0 ? (chip.amount() > 0 ? span : 0) : (int) Math.min(span, span * chip.amount() / chip.capacity());
        graphics.fill(x + 2, gaugeY, x + 2 + filled, gaugeY + GAUGE_H, 0xFF000000 | VoidBeamRender.aspectColor(chip.aspect()));
    }

    private static List<Component> chipTooltip(Chip chip)
    {
        if (chip.aspect() == null)
            return List.of(Component.translatable(MODID + ".hoard.reserve.free.name"),
                    Component.translatable(MODID + ".hoard.reserve.free", String.format(Locale.ROOT, "%,d", chip.capacity())).withColor(MUTED_COLOR));
        return List.of(chip.aspect().named(), Component.translatable(MODID + ".hoard.reserve.held",
                String.format(Locale.ROOT, "%,d", chip.amount()), String.format(Locale.ROOT, "%,d", chip.capacity())).withColor(MUTED_COLOR));
    }

    /** Whose hoard a section is: the viewer's own, or their covenant's, by its name when it has one. */
    private static Component sectionName(HoardMenu.Section section, int index)
    {
        if (index == HoardPayloads.PERSONAL)
            return Component.translatable(MODID + ".hoard.section.personal");
        return section.getName().isEmpty() ? Component.translatable(MODID + ".hoard.section.covenant")
                : Component.translatable(MODID + ".hoard.section.covenant.named", section.getName());
    }

    /** The single row of a band with no plates: no room for anything, nothing kept yet, or nothing the search finds. */
    private void extractEmptyBand(GuiGraphicsExtractor graphics, HoardMenu.Section section, int index, int x, int y)
    {
        String key;
        if (!section.getEntries().isEmpty())
            key = ".hoard.section.unmatched";
        else if (section.getCapacity() <= 0)
            key = index == HoardPayloads.PERSONAL ? ".hoard.whisper.no_room" : ".hoard.section.no_room.covenant";
        else
            key = ".hoard.section.empty";
        var line = font.plainSubstrByWidth(Component.translatable(MODID + key).getString(), frame.wellWidth() - 4);
        graphics.text(font, line, x + (frame.wellWidth() - font.width(line)) / 2, y + (CELL - font.lineHeight) / 2 + 1, MUTED_COLOR, false);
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

    /**
     * @return the whisper over a plate: what the key held makes a click take, or with none held the clicks and then the keys in turn
     */
    private static String takeWhisper()
    {
        if (InputConstants.isKeyDown(InputConstants.KEY_SPACE))
            return "take.fill";
        if (Minecraft.getInstance().hasShiftDown())
            return "take.bag";
        if (Minecraft.getInstance().hasControlDown())
            return "take.one";
        return Util.getMillis() / 3000 % 2 == 0 ? "take" : "take.keys";
    }

    private void extractWhisper(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        Component text;
        int color = MUTED_COLOR;
        var opened = menu.section(menu.openedSection());
        boolean both = menu.section(HoardPayloads.PERSONAL).isShown() && menu.section(HoardPayloads.COVENANT).isShown();
        var hit = entryAt(mouseX, mouseY);
        if (!menu.getCarried().isEmpty() && overWell(mouseX, mouseY))
        {
            int into = hit != null ? hit.section() : sectionAt(mouseY);
            boolean full = menu.section(into).getTotal() > menu.section(into).getCapacity();
            text = Component.translatable(MODID + (full ? ".hoard.whisper.over" : !both ? ".hoard.whisper.put"
                    : into == HoardPayloads.PERSONAL ? ".hoard.whisper.put.personal" : ".hoard.whisper.put.covenant"));
            color = full ? LACK_COLOR : MUTED_COLOR;
        }
        else if (hit != null && hit.entry().count() > 0 && !hit.entry().variant().isBlank())
            text = Component.translatable(MODID + ".hoard.whisper." + takeWhisper());
        else if (opened.getTotal() > opened.getCapacity())
        {
            text = Component.translatable(MODID + ".hoard.whisper.over");
            color = LACK_COLOR;
        }
        else if (opened.getEntries().isEmpty() && opened.getCapacity() == 0 && !both)
            text = Component.translatable(MODID + ".hoard.whisper.no_room");
        else if (both)
            text = Component.translatable(MODID + (menu.openedSection() == HoardPayloads.PERSONAL ? ".hoard.whisper.shift.personal" : ".hoard.whisper.shift.covenant"));
        else
            text = Component.translatable(MODID + ".hoard.whisper.shift");

        var line = font.plainSubstrByWidth(ResearchScreen.marked(text, color).getString(), panelW() - 2 * PAD);
        graphics.text(font, line, panelLeft + (panelW() - font.width(line)) / 2, panelTop + frame.whisperY(), color, false);
    }

    /**
     * The middle of the plate in a column and row of the hoard the block opens onto, for tests to aim at, as the shelf stands unscrolled.
     */
    public int[] plateCenter(int column, int row)
    {
        return plateCenter(menu.openedSection(), column, row);
    }

    /**
     * The middle of the plate in a column and row of a section's band, for tests to aim at, as the shelf stands unscrolled.
     */
    public int[] plateCenter(int section, int column, int row)
    {
        var band = bands().stream().filter(found -> found.section() == section).findFirst().orElse(null);
        int top = band == null ? 0 : band.platesTop();
        return new int[] { panelLeft + WELL_X + column * CELL + CELL / 2, panelTop + WELL_Y + top + row * CELL + CELL / 2 };
    }

    /**
     * The middle of a chip of a section's reserve strip, for tests to aim at, as the shelf stands unscrolled.
     */
    public int[] chipCenter(int section, int index)
    {
        var band = bands().stream().filter(found -> found.section() == section).findFirst().orElseThrow();
        return new int[] { panelLeft + WELL_X + index % band.chipsPerRow() * HoardShelf.CHIP_W + HoardShelf.CHIP_W / 2,
                panelTop + WELL_Y + band.stripTop() + index / band.chipsPerRow() * HoardShelf.CHIP_H + HoardShelf.CHIP_H / 2 };
    }

    /**
     * How many chips a section's reserve strip shows, for tests.
     */
    public int chipCount(int section)
    {
        return chips(menu.section(section)).size();
    }

    /**
     * The middle of a section's eyebrow, for tests to aim at, as the shelf stands unscrolled.
     */
    public int[] eyebrowCenter(int section)
    {
        var band = bands().stream().filter(found -> found.section() == section).findFirst().orElseThrow();
        return new int[] { panelLeft + WELL_X + frame.wellWidth() / 2, panelTop + WELL_Y + band.top() + HoardShelf.EYEBROW_H / 2 };
    }

    /** The columns and rows of plates the slab was cut for, for tests. */
    public int[] plateGrid()
    {
        return new int[] { frame.columns(), frame.rows() };
    }

    /** The slab on screen as x, y, width and height, with the slab of orders beside a Reckoning's works, so a recipe viewer's overlay keeps off them. */
    public List<int[]> slabs()
    {
        var slabs = new ArrayList<int[]>();
        slabs.add(new int[] { panelLeft, panelTop, panelW(), panelH() });
        if (worksTab)
            slabs.add(new int[] { WorksView.sideSlab(panelLeft), panelTop, WorksView.SIDE_SLAB_W, panelH() });
        return slabs;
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
