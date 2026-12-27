package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfTile;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfCategory;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfLayout;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfPayloads;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfPayloads.Act;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Hoard Shelf shows: its four places on the left tablet, and on the right one the category that fills those kept for nothing, over every kind
 * they can be kept for. A place is picked, then a kind for it. It closes on its own once the shelf is gone, too far
 * or no longer the viewer's to work.
 * <p>
 * Per frame: two tablets, up to some forty plates and a few lines of text.
 */
public class ShelfScreen extends Screen
{
    private static final Identifier SLAB = Identifier.fromNamespaceAndPath(MODID, "dynamic/shelf_slab");
    private static final int DEEP_COLOR = 0xFF07050B;
    private static final int CELL_BACK  = 0xB00B0810;
    private static final int CELL_LINE  = 0xFF2A2038;
    private static final int CELL_HOVER = 0xFF7CE8D6;
    private static final int CELL_LIVE  = 0xFF36C5B0;
    private static final int EMPTY_VEIL = 0xA00B0810;

    private static final int RIM_MIN = 16, RIM_MAX = 40;
    private static final int PAD        = 8;
    private static final int GAP        = 6;
    private static final int PLACE      = 38;
    private static final int PLACE_GAP  = 2;
    private static final int CELL       = 18;
    private static final int SHELF_W    = PLACE * 2 + PLACE_GAP + PAD * 4;
    private static final int KINDS_MIN  = 6, KINDS_MAX = 10;
    private static final int TALL_MAX   = 220;
    private static final int PLATE_H    = 16;
    private static final int PLATE_GAP  = 3;
    private static final int CATEGORY_COLUMNS = 2;
    private static final int ASKS_EVERY = 10;

    /** An item's cell, pressed as a button is and told by its item's name. */
    private final class Cell extends Button
    {
        private @Nullable ItemVariant kind;
        private String  count = "";
        private boolean chosen;
        private boolean faint;

        private Cell(int x, int y, int size, OnPress onPress)
        {
            super(x, y, size, size, Component.empty(), onPress, DEFAULT_NARRATION);
        }

        private void set(@Nullable ItemVariant kind, String count, boolean chosen, boolean faint, Component name)
        {
            this.kind = kind;
            this.count = count;
            this.chosen = chosen;
            this.faint = faint;
            setMessage(name);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
        {
            graphics.fill(getX(), getY(), getRight(), getBottom(), CELL_BACK);
            graphics.outline(getX(), getY(), width, height, chosen ? CELL_LIVE : isHoveredOrFocused() ? CELL_HOVER : CELL_LINE);
            if (kind == null)
                return;
            int scale = width / 16;
            int margin = (width - 16 * scale) / 2;
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(getX() + margin, getY() + margin);
            pose.scale(scale);
            graphics.item(kind.toStack(), 0, 0);
            pose.popMatrix();
            if (faint)
                graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, EMPTY_VEIL);
            if (!count.isEmpty())
                HoardScreen.extractCount(graphics, font, count, getRight() - 1, getBottom() - 1);
        }
    }

    private final BlockPos shelf;
    private ShelfPayloads.Told told;
    private final Cell[] places = new Cell[ShelfLayout.PLACES];
    private final Map<ShelfCategory, ResearchButton> categories = new EnumMap<>(ShelfCategory.class);
    private final List<Cell> cells = new ArrayList<>();
    private List<HoardPayloads.Entry> kinds = List.of();
    private ResearchButton free;
    private @Nullable ResearchButton widen;
    private Bounds left;
    private Bounds right;
    private int slabLeft, slabRight;
    private int columns;
    private int kindsY;
    private int scroll;
    private int chosen;
    private int ticks;

    public ShelfScreen(ShelfPayloads.Told told)
    {
        super(Component.translatable("block." + MODID + ".hoard_shelf"));
        shelf = told.shelf();
        this.told = told;
    }

    public static void receive(ShelfPayloads.Told told)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof ShelfScreen screen && screen.shelf.equals(told.shelf()))
        {
            screen.told = told;
            screen.update();
        }
        else if (told.opens())
            minecraft.gui.setScreen(new ShelfScreen(told));
    }

    /** The shelf, or null once it is gone, too far or turned back to its placer's own hoard under a mate. */
    private @Nullable HoardShelfTile tile()
    {
        return minecraft.level != null && minecraft.player != null && minecraft.player.position().closerThan(Vec3.atCenterOf(shelf), ShelfPayloads.REACH)
                && minecraft.level.getBlockEntity(shelf) instanceof HoardShelfTile tile
                && (tile.getWidenedTo() != null || minecraft.player.getUUID().equals(tile.getOwner())) ? tile : null;
    }

    private void send(Act act, int number, ItemVariant kind)
    {
        ClientPlayNetworking.send(new ShelfPayloads.Change(shelf, act, number, kind));
    }

    private static Component text(String key, Object... args)
    {
        return Component.translatable(MODID + ".hoard_shelf." + key, args);
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        slabLeft = rim;
        slabRight = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, slabLeft, slabRight, height, false, shelf.asLong());

        int room = slabRight - slabLeft - PAD * 2 - GAP - SHELF_W;
        columns = Math.clamp((room - PAD * 2) / CELL, KINDS_MIN, KINDS_MAX);
        int wide = columns * CELL + PAD * 2;
        int tall = Math.min(TALL_MAX, height - PAD * 2);
        int x = (width - SHELF_W - GAP - wide) / 2;
        int y = (height - tall) / 2;
        left = new Bounds(x, y, SHELF_W, tall);
        right = new Bounds(x + SHELF_W + GAP, y, wide, tall);

        int placesX = left.x() + PAD * 2;
        int placesY = contentY(left);
        for (int place = 0; place < places.length; place++)
        {
            int at = place;
            places[place] = addRenderableWidget(new Cell(placesX + place % ShelfLayout.COLUMNS * (PLACE + PLACE_GAP),
                    placesY + place / ShelfLayout.COLUMNS * (PLACE + PLACE_GAP), PLACE, button ->
            {
                chosen = at;
                update();
            }));
        }
        int foot = left.y() + left.height() - PAD - PLATE_H;
        widen = addRenderableWidget(new ResearchButton(left.x() + PAD, foot, left.width() - PAD * 2, PLATE_H, true, button -> send(Act.WIDEN, 0, ItemVariant.blank())));
        free = addRenderableWidget(new ResearchButton(left.x() + PAD, foot - PLATE_H - PLATE_GAP, left.width() - PAD * 2, PLATE_H, true,
                button -> send(Act.KEEP, chosen, ItemVariant.blank())));
        free.setMessage(text("free"));

        int categoryW = (wide - PAD * 2 - PLATE_GAP) / CATEGORY_COLUMNS;
        for (var category : ShelfCategory.values())
        {
            int index = category.ordinal();
            var plate = addRenderableWidget(new ResearchButton(right.x() + PAD + index % CATEGORY_COLUMNS * (categoryW + PLATE_GAP),
                    contentY(right) + index / CATEGORY_COLUMNS * (PLATE_H + PLATE_GAP), categoryW, PLATE_H, true,
                    button -> send(Act.FOLLOW, index, ItemVariant.blank())));
            plate.setMessage(category.label());
            categories.put(category, plate);
        }

        int categoryRows = (ShelfCategory.values().length + CATEGORY_COLUMNS - 1) / CATEGORY_COLUMNS;
        kindsY = contentY(right) + categoryRows * (PLATE_H + PLATE_GAP) + PAD / 2 + font.lineHeight + 2;
        int rows = Math.max(1, (right.y() + right.height() - PAD - kindsY) / CELL);
        cells.clear();
        for (int index = 0; index < rows * columns; index++)
        {
            int at = index;
            cells.add(addRenderableWidget(new Cell(right.x() + PAD + index % columns * CELL, kindsY + index / columns * CELL, CELL - 1, button -> keepFor(at))));
        }
        update();
    }

    /** Where a tablet's content starts, under its heading and rule. */
    private int contentY(Bounds tablet)
    {
        return tablet.y() + PAD + font.lineHeight + PAD;
    }

    private void keepFor(int cell)
    {
        int index = cell + scroll * columns;
        if (index < kinds.size())
            send(Act.KEEP, chosen, kinds.get(index).variant());
    }

    private int maxScroll()
    {
        return Math.max(0, (kinds.size() - cells.size() + columns - 1) / columns);
    }

    /** Lays out anew what the shelf and its hoard were told to hold. */
    private void update()
    {
        var tile = tile();
        if (tile == null)
            return;
        kinds = kinds(tile);
        scroll = Math.clamp(scroll, 0, maxScroll());
        var counts = new LinkedHashMap<ItemVariant, Long>();
        told.kinds().forEach(entry -> counts.put(entry.variant(), entry.count()));

        for (int place = 0; place < places.length; place++)
        {
            var kind = tile.kept(place) != null ? tile.kept(place) : tile.shown(place);
            long count = kind == null ? 0 : counts.getOrDefault(kind, 0L);
            places[place].set(kind, count > 0 ? HoardScreen.countText(count) : "", place == chosen, count == 0,
                    text("place", place + 1, kind == null ? text("nothing") : kind.toStack().getHoverName()));
        }
        var kept = tile.kept(chosen);
        for (int index = 0; index < cells.size(); index++)
        {
            int at = index + scroll * columns;
            var cell = cells.get(index);
            cell.visible = at < kinds.size();
            if (!cell.visible)
                continue;
            var entry = kinds.get(at);
            cell.set(entry.variant(), entry.count() > 0 ? HoardScreen.countText(entry.count()) : "", entry.variant().equals(kept), entry.count() == 0,
                    entry.variant().toStack().getHoverName());
        }
        categories.forEach((category, plate) -> plate.selected = category == tile.getCategory());
        free.active = kept != null;
        widen.visible = told.mayWiden();
        widen.setMessage(text(tile.getWidenedTo() == null ? "widen" : "narrow"));
    }

    /** Every kind a place can be kept for: what the hoard holds, what the viewer carries and what the shelf is already kept for, by category and name. */
    private List<HoardPayloads.Entry> kinds(HoardShelfTile tile)
    {
        var all = new LinkedHashMap<ItemVariant, Long>();
        told.kinds().forEach(entry -> all.put(entry.variant(), entry.count()));
        for (var stack : minecraft.player.getInventory().getNonEquipmentItems())
        {
            var kind = ItemVariant.of(stack);
            if (ShelfCategory.holds(kind))
                all.putIfAbsent(kind, 0L);
        }
        for (int place = 0; place < places.length; place++)
            if (tile.kept(place) != null)
                all.putIfAbsent(tile.kept(place), 0L);
        return all.entrySet().stream().map(entry -> new HoardPayloads.Entry(entry.getKey(), entry.getValue()))
                .sorted(Comparator.<HoardPayloads.Entry, ShelfCategory>comparing(entry -> ShelfCategory.of(entry.variant()))
                        .thenComparing(entry -> entry.variant().toStack().getHoverName().getString())).toList();
    }

    @Override
    public void tick()
    {
        if (tile() == null)
        {
            onClose();
            return;
        }
        // The shelf itself syncs only after what was told of it, so a change of its places shows up here
        update();
        if (++ticks % ASKS_EVERY == 0)
            send(Act.ASK, 0, ItemVariant.blank());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (!right.contains(mouseX, mouseY) || scrollY == 0)
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
        update();
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.fill(slabLeft, 0, slabRight, height, DEEP_COLOR);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);
        ResearchScreen.tablet(graphics, left);
        ResearchScreen.tablet(graphics, right);
        extractHeading(graphics, left, title);
        extractHeading(graphics, right, text("fills"));
        graphics.text(font, text("keeps"), right.x() + PAD, kindsY - font.lineHeight - 1, ResearchScreen.MUTED_COLOR);
        if (kinds.isEmpty())
            extractLines(graphics, text("no_kinds"), right.x() + PAD, kindsY + 4, right.width() - PAD * 2, ResearchScreen.MUTED_COLOR);
        extractPlace(graphics);
    }

    private void extractHeading(GuiGraphicsExtractor graphics, Bounds tablet, Component heading)
    {
        int x = tablet.x() + PAD, y = tablet.y() + PAD;
        graphics.text(font, heading, x, y, ResearchScreen.KNOWN_COLOR);
        graphics.fill(x, y + font.lineHeight + 1, tablet.x() + tablet.width() - PAD, y + font.lineHeight + 2, ResearchScreen.RULE_COLOR);
    }

    /** What the place picked shows and why, under the four, or that the shelf reaches no hoard. */
    private void extractPlace(GuiGraphicsExtractor graphics)
    {
        var tile = tile();
        if (tile == null)
            return;
        var kept = tile.kept(chosen);
        var line = !told.reached() ? ResearchScreen.warned(text("unreached"))
                : kept != null ? text(tile.shown(chosen) == null ? "kept.out" : "kept", kept.toStack().getHoverName())
                : tile.getCategory() == ShelfCategory.BY_HAND ? text("follows.by_hand") : text("follows", tile.getCategory().label());
        int y = places[places.length - 1].getBottom() + PAD / 2;
        extractLines(graphics, line, left.x() + PAD, y, left.width() - PAD * 2, ResearchScreen.TEXT_COLOR);
    }

    private void extractLines(GuiGraphicsExtractor graphics, Component text, int x, int y, int wide, int color)
    {
        for (var piece : font.split(text, wide))
        {
            graphics.text(font, piece, x, y, color);
            y += font.lineHeight + 1;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        for (var child : children())
            if (child instanceof Cell cell && cell.visible && cell.kind != null && cell.isHovered())
                graphics.setTooltipForNextFrame(font, cell.kind.toStack(), mouseX, mouseY);
    }

    /** The middle of a place's plate, for game tests. */
    public int[] placePosition(int place)
    {
        return middle(places[place]);
    }

    /** The middle of a category's plate, for game tests. */
    public int[] categoryPosition(ShelfCategory category)
    {
        return middle(categories.get(category));
    }

    /** The middle of the plate that keeps the place picked for nothing, for game tests. */
    public int[] freePosition()
    {
        return middle(free);
    }

    /** The middle of the plate that opens the shelf onto the covenant's hoard or back onto its placer's, for game tests. */
    public int[] widenPosition()
    {
        return middle(widen);
    }

    /** The middle of a kind's cell, or null while it isn't shown, for game tests. */
    public int @Nullable [] kindPosition(ItemVariant kind)
    {
        for (var cell : cells)
            if (cell.visible && kind.equals(cell.kind))
                return middle(cell);
        return null;
    }

    private static int[] middle(Button button)
    {
        return new int[] { button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2 };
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
