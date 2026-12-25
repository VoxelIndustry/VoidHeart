package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A few things held out of which one is kept, as plates in the research slab's hole. A click picks one and the button beneath keeps it.
 */
abstract class OfferScreen extends Screen
{
    private static final Identifier SLAB       = Identifier.fromNamespaceAndPath(MODID, "dynamic/offer_slab");
    private static final int        DEEP_COLOR = 0xFF07050B;
    private static final int        RIM_MIN    = 20;
    private static final int        RIM_MAX    = 40;
    protected static final int      PAD        = 8;
    private static final int        GAP        = 12;
    private static final int        PLATE_MAX  = 130;
    private static final int        PLATE_H    = 140;
    private static final int        ICON_SCALE = 2;
    private static final int        ICON       = 16;
    private static final int        ROW        = 18;
    /** How far apart rows stand where there is room, so that a name on two lines keeps clear of the next. */
    private static final int        ROW_LOOSE  = 22;
    private static final int        BUTTON_W   = 110;
    private static final int        BUTTON_H   = 18;

    private final int          count;
    private final Component    choose;
    private final Component    whisper;
    private final List<Bounds> plates = new ArrayList<>();

    private int            left;
    private int            right;
    private int            selected = -1;
    private ResearchButton keep;

    OfferScreen(Component title, Component whisper, Component choose, int count)
    {
        super(title);
        this.whisper = whisper;
        this.choose = choose;
        this.count = count;
    }

    /** Keeps the thing picked, just before the screen closes. */
    protected abstract void keep(int index);

    /** Draws one thing on its plate, over the tablet and its outline. */
    protected abstract void extractOffer(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen);

    /** What more is said of one thing while the cursor is over its plate, or null. */
    protected @Nullable Component hint(int index)
    {
        return null;
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        left = rim;
        right = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height, false, seed());

        plates.clear();
        int inner = right - left - PAD * 2;
        int plateWidth = Math.min(PLATE_MAX, (inner - GAP * (count - 1)) / Math.max(1, count));
        int total = plateWidth * count + GAP * (count - 1);
        int x = (width - total) / 2;
        int y = Math.max(PAD * 4, (height - PLATE_H - BUTTON_H - GAP) / 2);
        for (int i = 0; i < count; i++)
            plates.add(new Bounds(x + i * (plateWidth + GAP), y, plateWidth, PLATE_H));

        keep = addRenderableWidget(new ResearchButton((width - BUTTON_W) / 2, y + PLATE_H + GAP, BUTTON_W, BUTTON_H, pressed -> choose()));
        keep.setMessage(choose);
        // A resize rebuilds the widgets but keeps what was picked
        keep.visible = selected >= 0;
    }

    private long seed()
    {
        return minecraft.player == null ? 0 : minecraft.player.getUUID().getMostSignificantBits();
    }

    private void choose()
    {
        if (selected < 0 || selected >= count)
            return;
        keep(selected);
        onClose();
    }

    private int plateAt(double mouseX, double mouseY)
    {
        for (int i = 0; i < plates.size(); i++)
        {
            if (plates.get(i).contains(mouseX, mouseY))
                return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (super.mouseClicked(event, doubleClick))
            return true;

        int plate = plateAt(event.x(), event.y());
        if (plate >= 0 && plate != selected)
        {
            select(plate);
            return true;
        }
        if (doubleClick && plate >= 0 && plate == selected)
        {
            choose();
            return true;
        }
        return false;
    }

    private void select(int plate)
    {
        selected = plate;
        keep.visible = true;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SCULK_CLICKING, 1.4F));
    }

    /** The number keys pick a plate, the arrows move between them, and Enter or Space keeps the one picked. */
    @Override
    public boolean keyPressed(KeyEvent event)
    {
        int key = event.key();
        if (key >= InputConstants.KEY_1 && key < InputConstants.KEY_1 + count)
        {
            select(key - InputConstants.KEY_1);
            return true;
        }
        if ((key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT) && count > 0)
        {
            int step = key == InputConstants.KEY_LEFT ? -1 : 1;
            select(selected < 0 ? (step > 0 ? 0 : count - 1) : Math.floorMod(selected + step, count));
            return true;
        }
        if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE) && selected >= 0)
        {
            choose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.fill(left, 0, right, height, DEEP_COLOR);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);

        graphics.centeredText(font, title, width / 2, plates.isEmpty() ? PAD * 2 : plates.getFirst().y() - font.lineHeight - GAP, ResearchScreen.KNOWN_COLOR);

        int hovered = plateAt(mouseX, mouseY);
        for (int i = 0; i < count; i++)
            extractPlate(graphics, plates.get(i), i, i == selected, i == hovered);

        ResearchScreen.whisper(graphics, font, whisper, ResearchScreen.MUTED_COLOR, width / 2, height);
        var hint = hovered < 0 ? null : hint(hovered);
        if (hint != null)
            ResearchScreen.wrappedTooltip(graphics, font, hint, mouseX, mouseY);
    }

    private void extractPlate(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen, boolean hovered)
    {
        ResearchScreen.tablet(graphics, plate);
        if (chosen || hovered)
            graphics.outline(plate.x(), plate.y(), plate.width(), plate.height(), chosen ? ResearchScreen.ACTIVE_COLOR : ResearchScreen.FRONTIER_COLOR);

        extractOffer(graphics, plate, index, chosen);
    }

    /** An item's icon at twice its size at the head of a plate, its name under it and a rule; the height under them to write from. */
    protected int extractHead(GuiGraphicsExtractor graphics, Bounds plate, ItemStack item, Component name, boolean chosen)
    {
        int y = plate.y() + PAD;
        int iconSize = ICON * ICON_SCALE;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(plate.x() + (plate.width() - iconSize) / 2F, y);
        pose.scale(ICON_SCALE);
        graphics.item(item, 0, 0);
        pose.popMatrix();
        y += iconSize + PAD;

        int nameColor = chosen ? ResearchScreen.ACTIVE_COLOR : ResearchScreen.KNOWN_COLOR;
        for (var line : font.split(name, plate.width() - PAD * 2))
        {
            graphics.centeredText(font, line, plate.x() + plate.width() / 2, y, nameColor);
            y += font.lineHeight + 1;
        }
        y += 3;
        graphics.fill(plate.x() + PAD, y, plate.x() + plate.width() - PAD, y + 1, ResearchScreen.RULE_COLOR);
        return y + 5;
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
            var lines = font.split(stack.getHoverName(), plate.x() + plate.width() - PAD / 2 - text);
            int shown = Math.min(2, lines.size());
            int line = y + (ICON - shown * font.lineHeight) / 2 + 1;
            for (int i = 0; i < shown; i++)
                graphics.text(font, lines.get(i), text, line + i * font.lineHeight, ResearchScreen.TEXT_COLOR);
            y += row;
        }
    }

    /** A blueprint's plate: its icon and name, what is told of it and, if wanted, the constellation its research is in. */
    protected void extractDesign(GuiGraphicsExtractor graphics, Bounds plate, BlueprintPayloads.Design design, boolean chosen, boolean reveal)
    {
        var item = BuiltInRegistries.ITEM.getOptional(design.icon()).map(ItemStack::new).orElse(ItemStack.EMPTY);
        int y = extractHead(graphics, plate, item, Component.translatable(Blueprints.nameKey(design.blueprint())), chosen);
        int inner = plate.width() - PAD * 2;
        List<FormattedCharSequence> reveals = !reveal ? List.of() : font.split(Component.translatable("voidheart.blueprint.screen.reveals", Component.translatable(design.constellation())), inner);
        int revealsTop = plate.y() + plate.height() - PAD - reveals.size() * (font.lineHeight + 1) + 1;
        for (var line : font.split(Component.translatable(Blueprints.loreKey(design.blueprint())), inner))
        {
            if (y + font.lineHeight > revealsTop - 3)
                break;
            graphics.text(font, line, plate.x() + PAD, y, ResearchScreen.TEXT_COLOR);
            y += font.lineHeight + 1;
        }
        for (int i = 0; i < reveals.size(); i++)
            graphics.text(font, reveals.get(i), plate.x() + PAD, revealsTop + i * (font.lineHeight + 1), ResearchScreen.MUTED_COLOR);
    }

    /** Where a plate is, in GUI units, for game tests to click. */
    public int[] plateCenter(int index)
    {
        var plate = plates.get(index);
        return new int[] { plate.x() + plate.width() / 2, plate.y() + plate.height() / 2 };
    }

    public int[] keepCenter()
    {
        return new int[] { keep.getX() + keep.getWidth() / 2, keep.getY() + keep.getHeight() / 2 };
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
    }
}
