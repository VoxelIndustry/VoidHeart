package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Constellation;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A few things held out of which one is kept, as plates over the dark in the research slab's hole. A click picks one and the button beneath keeps it. The
 * plates unfold as the screen opens and fold shut round the one kept.
 */
abstract class OfferScreen extends Screen
{
    private static final Identifier SLAB          = Identifier.fromNamespaceAndPath(MODID, "dynamic/offer_slab");
    private static final Identifier DEPTHS        = Identifier.fromNamespaceAndPath(MODID, "dynamic/offer_depths");
    private static final int        RIM_MIN       = 20;
    private static final int        RIM_MAX       = 40;
    protected static final int      PAD           = 8;
    /** How far plates keep from the furthest the slab's torn edge reaches. */
    private static final int        EDGE_GAP      = 4;
    private static final int        GAP           = 12;
    private static final int        PLATE_MAX     = 130;
    private static final int        PLATE_MIN_H   = 140;
    private static final int        ICON          = 16;
    private static final int        ROW           = 18;
    /** How far apart rows stand where there is room, so that a name on two lines keeps clear of the next. */
    private static final int        ROW_LOOSE     = 22;
    private static final int        ROW_LINES     = 2;
    private static final int        BUTTON_W      = 110;
    private static final int        BUTTON_H      = 18;
    private static final int        BUTTON_PAD    = 8;
    /** What the line of keys takes at the screen's foot. */
    private static final int        KEYS_H        = 20;

    /** Screens narrower than this pull everything closer together. */
    private static final int        COMPACT_W     = 480;
    private static final int        COMPACT_GAP   = 4;
    /** Screens at least this wide get wider plates and larger icons. */
    private static final int        ROOMY_W       = 600;
    private static final int        ROOMY_PLATE   = 160;

    /** Under this a plate's text is too narrow to read, and plates that may lie down do. */
    private static final int        LYING_BELOW   = 96;
    private static final int        LYING_PAD     = 5;
    private static final int        LYING_MAX     = 340;

    /** The lit sheet behind an icon, light enough for the darkest of them to stand out on. */
    private static final int        SHEET_COLOR   = 0xFF7F739F;
    private static final int        SHEET_LIT     = 0xFFA093C2;
    private static final int        SHEET_EDGE    = 0xFFC9BCE8;
    private static final float      SHEET_TINT    = 0.25F;
    private static final int        SHEET_MARGIN  = 4;
    private static final int        LYING_MARGIN  = 2;
    private static final float      LINE_LIGHT    = 0.22F;
    private static final int        HINGE_COLOR   = 0xFF7A5534;
    private static final int        HINGE_LIGHT   = 0xFFB4874F;
    private static final int        PICKED_WASH   = 0x3016463F;
    private static final int        BRACKET       = 7;
    private static final int        SIGN_MARGIN   = 2;
    private static final int        MARK          = 7;

    private static final int        LIGHT_REACH   = 105;
    private static final float      LIGHT_STRENGTH = 0.4F;
    /** Fainter lights scattered round each plate, so that the lit dark frays rather than ending on an oval. */
    private static final int        WISPS         = 5;
    private static final int        WISP_REACH    = 48;
    private static final float      WISP_STRENGTH = 0.22F;

    private static final int        UNFOLD_MILLIS = 260;
    private static final int        UNFOLD_STEP   = 90;
    /** Short enough that whoever keeps something in a fight is back in it at once. */
    private static final int        FOLD_MILLIS   = 160;

    private final int         count;
    private final Component   whisper;
    private final List<Plate> plates = new ArrayList<>();

    private int            titleY;
    /** How wide the whisper may run before it breaks, clear of the slab's torn edge. */
    private int            whisperWidth;
    private int            iconScale = 2;
    private boolean        lying;
    private int            selected  = -1;
    private long           openedAt;
    private long           keptAt;
    private boolean        kept;
    /** Whether Enter or Space is still down from picking a plate, so that holding it doesn't go on to keep what it picked. */
    private boolean        pickHeld;
    /** Whether the last click picked a plate, so that a double click on one not picked yet only picks it. */
    private boolean        clickPicked;
    private ResearchButton keep;

    OfferScreen(Component title, Component whisper, int count)
    {
        super(title);
        this.whisper = whisper;
        this.count = count;
    }

    /** Keeps the thing picked, just before the screen closes. */
    protected abstract void keep(int index);

    /** What the button says once a thing is picked. */
    protected abstract Component keepLabel(int index);

    /** What one thing is called, for the narrator. */
    protected abstract Component nameOf(int index);

    /** What is told of one thing, for the narrator. */
    protected abstract Component toldOf(int index);

    /** Draws one thing on its plate, over the tablet and its outline. */
    protected abstract void extractOffer(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen);

    /** How tall a plate must be to show all of one thing at that width. */
    protected int needs(int index, int plateWidth)
    {
        return PLATE_MIN_H;
    }

    /** Whether plates may lie one over the other where there is no room for them side by side; {@link #extractOffer} must then draw both. */
    protected boolean mayLie()
    {
        return false;
    }

    /** The colour of the light in the dark behind one plate. */
    protected int lightOf(int index)
    {
        return ResearchVoid.LIT_RGB;
    }

    /** Whether the plates are leaves of one folded thing, shown hinged together. */
    protected boolean hinged()
    {
        return false;
    }

    /** What more is said of one thing while the cursor or the keyboard is on its plate, or null. */
    protected @Nullable Component hint(int index)
    {
        return null;
    }

    /** All that is said over a plate, with the cursor there. */
    protected List<Component> hints(Bounds plate, int index, int mouseX, int mouseY)
    {
        var hint = hint(index);
        return hint == null ? List.of() : List.of(hint);
    }

    protected boolean lying()
    {
        return lying;
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        int left = rim;
        int right = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height, false, seed());

        boolean compact = width < COMPACT_W || height < 300;
        int gap = compact ? PAD : GAP;
        int space = compact ? COMPACT_GAP + 1 : GAP;
        int inner = right - left - 2 * ((int) Math.ceil(ResearchVoid.TEAR_DEPTH) + EDGE_GAP);
        whisperWidth = inner;
        int head = font.lineHeight + COMPACT_GAP + font.split(whisper, whisperWidth).size() * (font.lineHeight + 1) + space;
        int foot = space + BUTTON_H;
        int top = compact ? 6 : PAD;
        int room = height - KEYS_H - top - head - foot;

        boolean roomy = width >= ROOMY_W;
        int plateWidth = Math.min(roomy ? ROOMY_PLATE : PLATE_MAX, (inner - gap * (count - 1)) / Math.max(1, count));
        lying = false;
        iconScale = roomy ? 3 : 2;
        int plateHeight = needed(plateWidth);
        if (plateHeight > room && iconScale > 2)
        {
            iconScale = 2;
            plateHeight = needed(plateWidth);
        }
        if (mayLie() && count > 1 && (plateWidth < LYING_BELOW || plateHeight > room))
        {
            lying = true;
            iconScale = 2;
            gap = COMPACT_GAP;
            plateWidth = Math.min(LYING_MAX, inner);
            plateHeight = Math.min(needed(plateWidth), (room - gap * (count - 1)) / count);
        }
        plateHeight = Math.min(plateHeight, room);

        int across = lying ? plateWidth : plateWidth * count + gap * (count - 1);
        int down = lying ? plateHeight * count + gap * (count - 1) : plateHeight;
        titleY = Math.max(top, (height - KEYS_H - head - down - foot) / 2);
        int x = (width - across) / 2;
        int y = titleY + head;

        plates.clear();
        var lights = new ArrayList<ResearchVoid.Light>();
        for (int i = 0; i < count; i++)
        {
            var plate = new Plate(i, lying ? x : x + i * (plateWidth + gap), lying ? y + i * (plateHeight + gap) : y, plateWidth, plateHeight);
            plates.add(addRenderableWidget(plate));
            addLights(lights, plate);
        }
        ResearchVoid.bakeDepths(minecraft, DEPTHS, 0, 0, width, height, lights, seed());

        keep = addRenderableWidget(new ResearchButton(0, y + down + space, BUTTON_W, BUTTON_H, pressed -> choose()));
        showPicked();
        if (openedAt == 0)
            openedAt = Util.getMillis();
    }

    private void addLights(List<ResearchVoid.Light> lights, Plate plate)
    {
        double x = plate.getX() + plate.getWidth() / 2D;
        double y = plate.getY() + plate.getHeight() / 2D;
        int color = lightOf(plate.index);
        // Plates lying close over one another share their light, or it would add up
        float share = lying ? 1F / count : 1;
        lights.add(new ResearchVoid.Light(x, y, LIGHT_REACH, LIGHT_STRENGTH * share, color));
        var random = new Random(seed() + plate.index);
        for (int i = 0; i < WISPS; i++)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            double out = LIGHT_REACH * (0.8 + random.nextDouble() * 0.7);
            lights.add(new ResearchVoid.Light(x + Math.cos(angle) * out, y + Math.sin(angle) * out, WISP_REACH * (0.7 + random.nextDouble() * 0.8), WISP_STRENGTH * share, color));
        }
    }

    private int needed(int plateWidth)
    {
        int needed = lying ? 0 : PLATE_MIN_H;
        for (int i = 0; i < count; i++)
            needed = Math.max(needed, needs(i, plateWidth));
        return needed;
    }

    /** The button always stands there, dead until something is picked, so that picking moves nothing. */
    private void showPicked()
    {
        keep.active = selected >= 0;
        keep.setMessage(selected < 0 ? Component.translatable(MODID + ".offer.screen.none") : keepLabel(selected));
        keep.setWidth(Math.max(BUTTON_W, font.width(keep.getMessage()) + BUTTON_PAD * 2));
        keep.setX((width - keep.getWidth()) / 2);
    }

    private long seed()
    {
        return minecraft.player == null ? 0 : minecraft.player.getUUID().getMostSignificantBits();
    }

    /** Whether the player has asked the game for less movement on screen. */
    private boolean still()
    {
        return minecraft.options.screenEffectScale().get() <= 0;
    }

    private void choose()
    {
        if (kept || selected < 0 || selected >= count)
            return;
        kept = true;
        keptAt = Util.getMillis();
        keep(selected);
        if (still())
            onClose();
    }

    @Override
    public void tick()
    {
        super.tick();
        if (kept && Util.getMillis() - keptAt >= FOLD_MILLIS)
            onClose();
    }

    private void select(int plate)
    {
        if (kept)
            return;
        setFocused(plates.get(plate));
        if (selected == plate)
            return;
        selected = plate;
        showPicked();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SCULK_CLICKING, 1.4F));
    }

    private static boolean confirms(int key)
    {
        return key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE;
    }

    /** The number keys pick a plate, the arrows move between them, and Enter or Space picks the plate the keyboard is on, then keeps the one picked. */
    @Override
    public boolean keyPressed(KeyEvent event)
    {
        int key = event.key();
        if (key >= InputConstants.KEY_1 && key < InputConstants.KEY_1 + count)
        {
            select(key - InputConstants.KEY_1);
            return true;
        }
        int step = key == (lying ? InputConstants.KEY_UP : InputConstants.KEY_LEFT) ? -1 : key == (lying ? InputConstants.KEY_DOWN : InputConstants.KEY_RIGHT) ? 1 : 0;
        if (step != 0 && count > 0)
        {
            select(selected < 0 ? (step > 0 ? 0 : count - 1) : Math.floorMod(selected + step, count));
            return true;
        }
        if (confirms(key))
        {
            if (pickHeld)
                return true;
            if (getFocused() instanceof Plate plate && plate.index != selected)
            {
                select(plate.index);
                pickHeld = true;
                return true;
            }
            if (selected >= 0)
            {
                choose();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        if (confirms(event.key()))
            pickHeld = false;
        return super.keyReleased(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, DEPTHS, 0, 0, 0, 0, width, height, width, height);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);

        graphics.centeredText(font, title, width / 2, titleY, ResearchScreen.KNOWN_COLOR);
        int y = titleY + font.lineHeight + COMPACT_GAP;
        for (var line : font.split(whisper, whisperWidth))
        {
            graphics.centeredText(font, line, width / 2, y, ResearchScreen.MUTED_COLOR);
            y += font.lineHeight + 1;
        }
        if (hinged() && !lying && opened())
            extractHinges(graphics);

        var keys = count == 1 ? Component.translatable(MODID + ".offer.screen.keys.one") : Component.translatable(MODID + ".offer.screen.keys", count);
        ResearchScreen.whisper(graphics, font, keys, ResearchScreen.READOUT_COLOR, width / 2, height);
    }

    private boolean opened()
    {
        return !kept && (still() || Util.getMillis() - openedAt >= UNFOLD_MILLIS + UNFOLD_STEP * (count - 1) / 2);
    }

    /** How far a plate is unfolded, from 0 to 1: the middle one first, then those beside it, and as one is kept the others shut before it does. */
    private float unfolded(int index)
    {
        if (still())
            return 1;
        if (kept)
        {
            float shut = (Util.getMillis() - keptAt) / (float) FOLD_MILLIS;
            return Math.clamp(index == selected ? 2 - shut * 2 : 1 - shut * 2, 0, 1);
        }
        float from = Math.abs(index - (count - 1) / 2F) * UNFOLD_STEP;
        float left = 1 - Math.clamp((Util.getMillis() - openedAt - from) / UNFOLD_MILLIS, 0, 1);
        return 1 - left * left * left;
    }

    /** What shows of a plate, a plate beside the middle opening away from it as a leaf does. */
    private Bounds shown(Plate plate)
    {
        float unfolded = unfolded(plate.index);
        int side = Float.compare(plate.index, (count - 1) / 2F);
        if (kept && plate.index == selected)
            side = 0;
        int length = lying ? plate.getHeight() : plate.getWidth();
        int open = Math.round(length * unfolded);
        int from = side > 0 ? 0 : side < 0 ? length - open : (length - open) / 2;
        return lying ? new Bounds(plate.getX(), plate.getY() + from, plate.getWidth(), open) : new Bounds(plate.getX() + from, plate.getY(), open, plate.getHeight());
    }

    private void extractHinges(GuiGraphicsExtractor graphics)
    {
        for (int i = 1; i < plates.size(); i++)
        {
            var plate = plates.get(i);
            int from = plates.get(i - 1).getRight() - 2;
            int to = plate.getX() + 2;
            for (int quarter = 1; quarter < 4; quarter += 2)
            {
                int y = plate.getY() + plate.getHeight() * quarter / 4;
                graphics.fill(from, y - 2, to, y + 3, HINGE_COLOR);
                graphics.fill(from, y - 2, to, y - 1, HINGE_LIGHT);
                int pin = (from + to) / 2;
                graphics.fill(pin - 1, y - 4, pin + 1, y + 5, HINGE_COLOR);
                graphics.fill(pin - 1, y - 4, pin, y + 5, HINGE_LIGHT);
            }
        }
    }

    /** One thing held out, reached by the cursor, the keyboard and the narrator alike. */
    private final class Plate extends AbstractWidget
    {
        private final int index;

        private Plate(int index, int x, int y, int width, int height)
        {
            super(x, y, width, height, nameOf(index));
            this.index = index;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
        {
            var shown = shown(this);
            if (shown.width() < 2 || shown.height() < 2)
                return;

            boolean chosen = index == selected;
            ResearchScreen.tablet(graphics, shown);
            if (chosen)
                graphics.fill(shown.x(), shown.y(), shown.x() + shown.width(), shown.y() + shown.height(), PICKED_WASH);
            boolean whole = shown.width() == width && shown.height() == height;
            int rim = chosen ? ResearchScreen.FRONTIER_COLOR : !whole || isHoveredOrFocused() ? ResearchScreen.KNOWN_COLOR : ResearchScreen.RULE_COLOR;
            graphics.outline(shown.x(), shown.y(), shown.width(), shown.height(), rim);

            graphics.enableScissor(shown.x() + 1, shown.y() + 1, shown.x() + shown.width() - 1, shown.y() + shown.height() - 1);
            extractOffer(graphics, bounds(), index, chosen);
            graphics.disableScissor();

            if (!whole || kept)
                return;
            if (chosen)
                brackets(graphics, bounds());
            boolean byKeyboard = isFocused() && minecraft.getLastInputType().isKeyboard();
            if (!isHovered() && !byKeyboard)
                return;
            int atX = isHovered() ? mouseX : getX();
            int atY = isHovered() ? mouseY : getBottom();
            var hints = hints(bounds(), index, mouseX, mouseY);
            if (!hints.isEmpty())
                ResearchScreen.wrappedTooltip(graphics, font, hints, atX, atY);
        }

        private Bounds bounds()
        {
            return new Bounds(getX(), getY(), width, height);
        }

        /** A click picks, and only a double click on what was picked before it keeps, since what isn't kept is lost. */
        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick)
        {
            if (index != selected)
            {
                select(index);
                clickPicked = true;
            }
            else if (!doubleClick)
                clickPicked = false;
            else if (!clickPicked)
                choose();
        }

        @Override
        public void playDownSound(SoundManager sounds)
        {
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output)
        {
            output.add(NarratedElementType.TITLE, index == selected ? Component.translatable(MODID + ".offer.screen.picked", getMessage()) : getMessage());
            output.add(NarratedElementType.HINT, toldOf(index));
        }
    }

    /** Corners standing off a plate, as the research map marks what is selected. */
    private static void brackets(GuiGraphicsExtractor graphics, Bounds plate)
    {
        int left = plate.x() - 2;
        int top = plate.y() - 2;
        int right = plate.x() + plate.width() + 2;
        int bottom = plate.y() + plate.height() + 2;
        for (int x : new int[] { left, right - BRACKET })
        {
            graphics.fill(x, top, x + BRACKET, top + 1, ResearchScreen.TEXT_COLOR);
            graphics.fill(x, bottom - 1, x + BRACKET, bottom, ResearchScreen.TEXT_COLOR);
        }
        for (int x : new int[] { left, right - 1 })
        {
            graphics.fill(x, top, x + 1, top + BRACKET, ResearchScreen.TEXT_COLOR);
            graphics.fill(x, bottom - BRACKET, x + 1, bottom, ResearchScreen.TEXT_COLOR);
        }
    }

    private int sheetSize()
    {
        return ICON * iconScale + 2 * (lying ? LYING_MARGIN : SHEET_MARGIN);
    }

    /**
     * An item's icon on a lit sheet.
     *
     * @param tint    what colour the sheet leans to
     * @param drafted whether the sheet is ruled as a drawing is
     */
    private void extractSheet(GuiGraphicsExtractor graphics, ItemStack item, int x, int y, int tint, boolean drafted, boolean chosen)
    {
        int size = sheetSize();
        int color = ARGB.srgbLerp(SHEET_TINT, chosen ? SHEET_LIT : SHEET_COLOR, ARGB.opaque(tint));
        int edge = ARGB.srgbLerp(SHEET_TINT, SHEET_EDGE, ARGB.opaque(tint));
        graphics.fill(x, y, x + size, y + size, color);
        if (drafted)
        {
            int line = ARGB.srgbLerp(LINE_LIGHT, color, 0xFFFFFFFF);
            for (int at = size / 4; at < size; at += size / 4)
            {
                graphics.fill(x + at, y, x + at + 1, y + size, line);
                graphics.fill(x, y + at, x + size, y + at + 1, line);
            }
        }
        graphics.outline(x, y, size, size, edge);

        var pose = graphics.pose();
        pose.pushMatrix();
        int margin = (size - ICON * iconScale) / 2;
        pose.translate(x + margin, y + margin);
        pose.scale(iconScale);
        graphics.item(item, 0, 0);
        pose.popMatrix();
    }

    private int headHeight(Component name, int plateWidth)
    {
        return PAD + sheetSize() + PAD - 2 + font.split(name, plateWidth - PAD * 2).size() * (font.lineHeight + 1) + 8;
    }

    /** An item's icon at the head of a plate, its name under it and a rule; the height under them to write from. */
    protected int extractHead(GuiGraphicsExtractor graphics, Bounds plate, ItemStack item, Component name, boolean chosen)
    {
        return extractHead(graphics, plate, item, name, SHEET_COLOR, false, chosen);
    }

    private int extractHead(GuiGraphicsExtractor graphics, Bounds plate, ItemStack item, Component name, int tint, boolean drafted, boolean chosen)
    {
        extractSheet(graphics, item, plate.x() + (plate.width() - sheetSize()) / 2, plate.y() + PAD, tint, drafted, chosen);
        int y = plate.y() + PAD + sheetSize() + PAD - 2;
        for (var line : font.split(name, plate.width() - PAD * 2))
        {
            graphics.centeredText(font, line, plate.x() + plate.width() / 2, y, chosen ? ResearchScreen.FRONTIER_COLOR : ResearchScreen.KNOWN_COLOR);
            y += font.lineHeight + 1;
        }
        y += 2;
        graphics.fill(plate.x() + PAD, y, plate.x() + plate.width() - PAD, y + 1, ResearchScreen.RULE_COLOR);
        return y + 6;
    }

    /** How tall a plate must be for a head and a text under it. */
    protected int textNeeds(Component name, Component text, int plateWidth)
    {
        return headHeight(name, plateWidth) + font.split(text, plateWidth - PAD * 2).size() * (font.lineHeight + 1) + PAD;
    }

    /** Writes a text down to a height, ending it with an ellipsis if there is more of it. */
    protected void extractText(GuiGraphicsExtractor graphics, Component text, int x, int y, int textWidth, int bottom)
    {
        var lines = cutLines(text, textWidth, linesIn(bottom - y));
        for (int i = 0; i < lines.size(); i++)
            graphics.text(font, lines.get(i), x, y + i * (font.lineHeight + 1), ResearchScreen.TEXT_COLOR);
    }

    /** A text broken into so many lines at most, the last ending with an ellipsis if there is more of it. */
    private List<FormattedCharSequence> cutLines(Component text, int textWidth, int most)
    {
        var lines = font.splitIgnoringLanguage(text, textWidth);
        var shown = new ArrayList<FormattedCharSequence>();
        for (int i = 0; i < Math.min(most, lines.size()); i++)
        {
            FormattedText line = lines.get(i);
            if (i == most - 1 && most < lines.size())
                line = FormattedText.composite(font.substrByWidth(line, Math.max(0, textWidth - font.width(CommonComponents.ELLIPSIS))), CommonComponents.ELLIPSIS);
            shown.add(Language.getInstance().getVisualOrder(line));
        }
        return shown;
    }

    /** What is said over a plate written by {@link #extractHead} and {@link #extractText}: its text where the plate cuts it, then its hint. */
    protected List<Component> textHints(Bounds plate, int index, Component text)
    {
        var hints = new ArrayList<Component>();
        if (textNeeds(nameOf(index), text, plate.width()) - PAD / 2 > plate.height())
            hints.add(text);
        var hint = hint(index);
        if (hint != null)
            hints.add(hint);
        return hints;
    }

    private int linesIn(int space)
    {
        return Math.max(0, (space + 1) / (font.lineHeight + 1));
    }

    /** How tall a bundle's plate must be to show everything in it. */
    protected int bundleNeeds(Component name, List<ItemStack> items, int plateWidth)
    {
        return headHeight(name, plateWidth) + items.size() * ROW + PAD;
    }

    private static int rowTextWidth(Bounds plate)
    {
        return plate.width() - PAD - ICON - 4 - PAD / 2;
    }

    /** Everything in a bundle whose plate has no room for all of it or for a name in it, or nothing. */
    protected List<Component> bundleHints(Bounds plate, Component name, List<ItemStack> items)
    {
        boolean named = items.stream().allMatch(stack -> font.split(stack.getHoverName(), rowTextWidth(plate)).size() <= ROW_LINES);
        if (named && bundleNeeds(name, items, plate.width()) - PAD <= plate.height())
            return List.of();
        return items.stream().<Component>map(stack -> Component.literal(stack.getCount() + " × ").append(stack.getHoverName())).toList();
    }

    /** A bundle's plate: the first thing in it, its name, then everything in it down to the plate's foot. */
    protected void extractBundle(GuiGraphicsExtractor graphics, Bounds plate, Component name, List<ItemStack> items, boolean chosen)
    {
        var first = items.isEmpty() ? ItemStack.EMPTY : items.getFirst().copyWithCount(1);
        int y = extractHead(graphics, plate, first, name, chosen);
        int text = plate.x() + PAD + ICON + 4;
        int left = plate.y() + plate.height() - PAD - y;
        int row = Math.min(ROW_LOOSE, Math.max(ROW, items.size() < 2 ? ROW : (left - ICON) / (items.size() - 1)));
        for (var stack : items)
        {
            if (y + ICON > plate.y() + plate.height())
                break;
            graphics.item(stack, plate.x() + PAD, y);
            graphics.itemDecorations(font, stack, plate.x() + PAD, y);
            var lines = cutLines(stack.getHoverName(), rowTextWidth(plate), ROW_LINES);
            int line = y + (ICON - lines.size() * font.lineHeight) / 2 + 1;
            for (int i = 0; i < lines.size(); i++)
                graphics.text(font, lines.get(i), text, line + i * font.lineHeight, ResearchScreen.TEXT_COLOR);
            y += row;
        }
    }

    protected static Component nameOf(BlueprintPayloads.Design design)
    {
        return Component.translatable(Blueprints.nameKey(design.blueprint()));
    }

    protected static Component loreOf(BlueprintPayloads.Design design)
    {
        return Component.translatable(Blueprints.loreKey(design.blueprint()));
    }

    private static Component constellationOf(BlueprintPayloads.Design design)
    {
        return Component.translatable(design.constellation().nameKey());
    }

    private int signWidth(Constellation constellation)
    {
        return (constellation.isNamed() ? ResearchMapView.SIGIL_SIZE + 2 : 0) + font.width(Component.translatable(constellation.nameKey()));
    }

    protected int designNeeds(BlueprintPayloads.Design design, int plateWidth)
    {
        if (!lying)
            return textNeeds(nameOf(design), loreOf(design), plateWidth) + font.lineHeight + PAD - 2;
        int lore = font.split(loreOf(design), lyingTextWidth(plateWidth)).size() * (font.lineHeight + 1);
        return LYING_PAD * 2 + Math.max(sheetSize(), font.lineHeight + 3 + lore - 1);
    }

    private int lyingTextWidth(int plateWidth)
    {
        return plateWidth - LYING_PAD * 2 - sheetSize() - PAD;
    }

    /** Where a blueprint's constellation is written on its plate. Beside a name it gives way to it, its sigil left and its tooltip telling it whole. */
    protected Bounds signOf(Bounds plate, BlueprintPayloads.Design design)
    {
        int signWidth = Math.min(signWidth(design.constellation()), plate.width() - SIGN_MARGIN * 2);
        if (lying)
        {
            int least = signWidth(design.constellation()) - font.width(constellationOf(design)) + font.width(CommonComponents.ELLIPSIS);
            signWidth = Math.min(signWidth, Math.max(least, lyingTextWidth(plate.width()) - font.width(nameOf(design)) - 4));
            return new Bounds(plate.x() + plate.width() - LYING_PAD - signWidth, plate.y() + LYING_PAD, signWidth, font.lineHeight);
        }
        return new Bounds(plate.x() + (plate.width() - signWidth) / 2, plate.y() + plate.height() - PAD - font.lineHeight + 1, signWidth, font.lineHeight);
    }

    /** Whether a blueprint's plate has no room for all that is told of it. */
    protected boolean isCut(Bounds plate, BlueprintPayloads.Design design)
    {
        return designNeeds(design, plate.width()) > plate.height();
    }

    /** A blueprint's plate: its icon on the sheet it is drawn on, its name, what is told of it and the constellation its research is in. */
    protected void extractDesign(GuiGraphicsExtractor graphics, Bounds plate, BlueprintPayloads.Design design, boolean chosen, boolean favoured)
    {
        var item = BuiltInRegistries.ITEM.getOptional(design.icon()).map(ItemStack::new).orElse(ItemStack.EMPTY);
        int tint = ConstellationLook.of(design.constellation()).rgb();
        var sign = signOf(plate, design);
        if (lying)
        {
            int sheetY = plate.y() + (plate.height() - sheetSize()) / 2;
            extractSheet(graphics, item, plate.x() + LYING_PAD, sheetY, tint, true, chosen);
            int text = plate.x() + LYING_PAD + sheetSize() + PAD;
            int y = plate.y() + LYING_PAD;
            var name = CovenantPlate.fit(font, nameOf(design), sign.x() - 4 - text);
            graphics.text(font, name, text, y, chosen ? ResearchScreen.FRONTIER_COLOR : ResearchScreen.KNOWN_COLOR);
            extractText(graphics, loreOf(design), text, y + font.lineHeight + 3, lyingTextWidth(plate.width()), plate.y() + plate.height() - LYING_PAD + 1);
        }
        else
        {
            int y = extractHead(graphics, plate, item, nameOf(design), tint, true, chosen);
            extractText(graphics, loreOf(design), plate.x() + PAD, y, plate.width() - PAD * 2, sign.y() - PAD / 2);
        }
        if (favoured)
        {
            var mark = markOf(plate);
            for (int row = 0; row < mark.height(); row++)
            {
                int out = Math.abs(row - mark.height() / 2);
                graphics.fill(mark.x() + out, mark.y() + row, mark.x() + mark.width() - out, mark.y() + row + 1, ResearchScreen.ACTIVE_COLOR);
            }
        }

        ResearchMapView.sigil(graphics, design.constellation(), sign.x(), sign.y() - 1, 255);
        int sigil = design.constellation().isNamed() ? ResearchMapView.SIGIL_SIZE + 2 : 0;
        graphics.text(font, CovenantPlate.fit(font, constellationOf(design), sign.width() - sigil), sign.x() + sigil, sign.y(), ARGB.opaque(tint));
    }

    /** Where the mark of the favoured design is on its plate. */
    protected Bounds markOf(Bounds plate)
    {
        int inset = lying ? 2 : PAD;
        return new Bounds(plate.x() + inset, plate.y() + inset, MARK, MARK);
    }

    /** Where a plate is, in GUI units, for game tests to click. */
    public int[] plateCenter(int index)
    {
        var plate = plates.get(index);
        return new int[] { plate.getX() + plate.getWidth() / 2, plate.getY() + plate.getHeight() / 2 };
    }

    protected Bounds plateBounds(int index)
    {
        return plates.get(index).bounds();
    }

    public int[] keepCenter()
    {
        return new int[] { keep.getX() + keep.getWidth() / 2, keep.getY() + keep.getHeight() / 2 };
    }

    /** The plate picked, or -1, for game tests. */
    public int picked()
    {
        return selected;
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    public void removed()
    {
        super.removed();
        minecraft.getTextureManager().release(SLAB);
        minecraft.getTextureManager().release(DEPTHS);
    }
}
