package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Inventory;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;

/**
 * The Graving Table's grid over the player's inventory, cut in the same slab as the apparatus grid. The slate lies in a torn hole lit from below; on the tablet
 * beside it sits the slot for the slate or staff, how heavy the rune is against what the player bears, and the glyphs they know, picked like a held piece.
 * <p>
 * A picked glyph follows the cursor over the grid, turned with R, a right click or the wheel, and a click lays it, paying its price. With nothing picked, a click
 * on a laid glyph lifts it off for nothing. Each edit runs on the client at once and on the server through a menu button.
 * <p>
 * Glyphs are drawn as tinted plates with their first letters until their art exists.
 */
public class GravingScreen extends AbstractContainerScreen<GravingMenu>
{
    private static final int PANEL_W   = 248;
    private static final int PANEL_H   = 228;
    private static final int PAD       = 10;
    private static final int TITLE_Y   = 8;
    private static final int WELL_X    = PAD;
    private static final int WELL_Y    = 20;
    private static final int WELL      = 108;
    private static final int WELL_RIM  = 4;
    private static final int CELL      = 16;
    private static final int TABLET_X  = WELL_X + WELL + 8;
    private static final int TABLET_W  = PANEL_W - TABLET_X - PAD;
    private static final int WHISPER_Y = WELL_Y + WELL + 4;
    private static final int TEAR      = 3;

    private static final int CHIP         = 13;
    private static final int CHIPS_ROW    = 8;
    private static final int PALETTE_Y    = 26;
    private static final int STRAIN_X     = 24;
    private static final int STRAIN_H     = 4;
    private static final int LIFT_Y       = 12;

    private static final int   PLATE_COLOR   = 0xFF0B0810;
    private static final int   CELL_BACK     = 0xB00B0810;
    private static final int   CELL_LINE     = 0xFF2A2038;
    private static final int   SLOT_BACK     = 0xF40B0810;
    private static final int   OUTLINE_COLOR = 0xFF040208;
    private static final int   GHOST_ALPHA   = 0xC0;
    private static final int   FITS_COLOR    = 0xFF7CE8D6;
    private static final int   PICKED_COLOR  = 0xFFEDE6FF;
    private static final int   STRAIN_COLOR  = 0xFFC9B2F2;
    private static final int   STRAIN_BACK   = 0xFF08050C;

    private static final int FIERY_RGB      = 0xFF8A3D;
    private static final int STILLNESS_RGB  = 0x7FB8FF;
    private static final int SUFFERING_RGB  = 0xC0182F;
    private static final int CONTRAVOID_RGB = 0x9B5CF0;
    private static final int VOID_RGB       = 0x6A3FD0;
    private static final int OFFERING_RGB   = 0xE8C46A;
    private static final int FORM_RGB       = 0xC9B2F2;
    private static final int TRIGGER_RGB    = 0x8A7A99;
    private static final int TARGET_RGB     = 0x7CE8D6;
    private static final int SEARING_RGB    = 0xF2A65A;
    private static final int STILL_RGB      = 0x5FB8C8;
    private static final int WRUNG_RGB      = 0xE0574F;
    private static final int DEEP_RGB       = 0x8E6BE8;
    private static final int SCOURED_RGB    = 0xEDE6FF;
    private static final int CLEAR_RGB      = 0x9EE8F2;
    private static final int FOULED_RGB     = 0x6FA85A;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/graving_panel");

    private static final Identifier SCRIPT       = Identifier.fromNamespaceAndPath(MODID, "textures/gui/kernacian_script.png");
    private static final int        SCRIPT_CELL  = 8;
    private static final int        SCRIPT_W     = RuneScript.CHARACTERS * SCRIPT_CELL;
    private static final int        SCRIPT_H     = 4 * SCRIPT_CELL;
    private static final float      CARVED_TINT  = 0.14F;
    private static final float      EDGE_TINT    = 0.6F;
    private static final int        SHADOW_COLOR = 0x040208;
    private static final int        SHADOW_ALPHA = 0xE0;

    private @Nullable Glyph picked;
    private int rotation;

    public GravingScreen(GravingMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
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
        return new Bounds(leftPos + TABLET_X, topPos + WELL_Y, TABLET_W, WELL);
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
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, PANEL, image);
    }

    static int rgb(Glyph glyph)
    {
        return switch (glyph.role())
        {
            case ELEMENT -> switch (glyph)
            {
                case FIERY -> FIERY_RGB;
                case STILLNESS -> STILLNESS_RGB;
                case SUFFERING -> SUFFERING_RGB;
                case CONTRAVOID -> CONTRAVOID_RGB;
                case VOID -> VOID_RGB;
                default -> OFFERING_RGB;
            };
            case FORM -> FORM_RGB;
            case TRIGGER -> TRIGGER_RGB;
            case TARGET -> TARGET_RGB;
            case TEMPER -> switch (glyph)
            {
                case SEARING -> SEARING_RGB;
                case STILL -> STILL_RGB;
                case WRUNG -> WRUNG_RGB;
                case DEEP -> DEEP_RGB;
                case SCOURED -> SCOURED_RGB;
                case CLEAR -> CLEAR_RGB;
                default -> FOULED_RGB;
            };
        };
    }


    // The palette: every glyph the player knows, by role, in rows of chips

    private List<Glyph> known()
    {
        var known = new ArrayList<Glyph>();
        for (var role : GlyphRole.values())
            for (var glyph : Glyph.of(role))
                if (menu.knows(glyph))
                    known.add(glyph);
        return known;
    }

    private int[] chipAt(int index)
    {
        var tablet = tablet();
        return new int[] { tablet.x() + 6 + index % CHIPS_ROW * CHIP, tablet.y() + PALETTE_Y + index / CHIPS_ROW * CHIP };
    }

    private @Nullable Glyph chipUnder(double mouseX, double mouseY)
    {
        var known = known();
        for (int i = 0; i < known.size(); i++)
        {
            var at = chipAt(i);
            if (mouseX >= at[0] && mouseX < at[0] + CHIP - 1 && mouseY >= at[1] && mouseY < at[1] + CHIP - 1)
                return known.get(i);
        }
        return null;
    }

    private boolean overLift(double mouseX, double mouseY)
    {
        var tablet = tablet();
        return menu.workStack().getItem() instanceof RuneStaffItem && RuneStaffItem.rune(menu.workStack()) != null
                && mouseX >= tablet.x() + STRAIN_X && mouseX < tablet.x() + tablet.width() - 4
                && mouseY >= tablet.y() + LIFT_Y && mouseY < tablet.y() + LIFT_Y + 9;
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
        return size() > 0 && mouseX >= gridX() && mouseY >= gridY() && cellAtX(mouseX) < size() && cellAtY(mouseY) < size();
    }

    private ComponentShape shape(Glyph glyph)
    {
        return glyph.shape().rotated(rotation);
    }

    private int originX(Glyph glyph, double mouseX)
    {
        return cellAtX(mouseX) - (shape(glyph).width() - 1) / 2;
    }

    private int originY(Glyph glyph, double mouseY)
    {
        return cellAtY(mouseY) - (shape(glyph).height() - 1) / 2;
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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        var chip = chipUnder(event.x(), event.y());
        if (chip != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT)
        {
            picked = picked == chip ? null : chip;
            rotation = 0;
            return true;
        }
        if (overLift(event.x(), event.y()) && event.button() == InputConstants.MOUSE_BUTTON_LEFT && menu.getCarried().isEmpty())
        {
            press(GravingMenu.takeSlateButton());
            return true;
        }
        if (hoveredSlot != null && hoveredSlot.index == 0 && menu.getCarried().getItem() instanceof RuneSlateItem
                && menu.workStack().getItem() instanceof RuneStaffItem && RuneStaffItem.rune(menu.workStack()) == null)
        {
            press(GravingMenu.setSlateButton());
            return true;
        }
        if (!overGrid(event.x(), event.y()))
            return super.mouseClicked(event, doubleClick);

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
        if (picked != null)
        {
            if (menu.refusal(picked, originX(picked, event.x()), originY(picked, event.y()), rotation) == null)
                pressServer(GravingMenu.placeButton(picked, originX(picked, event.x()), originY(picked, event.y()), rotation));
        }
        else if (rune != null && rune.at(cellX, cellY) != null)
            press(GravingMenu.takeButton(cellX, cellY));
        return true;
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
        if (event.key() == InputConstants.KEY_R && picked != null)
        {
            rotation = (rotation + 1) & 3;
            return true;
        }
        return super.keyPressed(event);
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        ResearchScreen.tablet(graphics, tablet());
        for (var slot : menu.slots)
        {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + 18, y + 18, SLOT_BACK);
            graphics.outline(x, y, 18, 18, CELL_LINE);
        }

        int gridX = gridX();
        int gridY = gridY();
        for (int y = 0; y < size(); y++)
            for (int x = 0; x < size(); x++)
            {
                int cellX = gridX + x * CELL;
                int cellY = gridY + y * CELL;
                graphics.fill(cellX + 1, cellY + 1, cellX + CELL - 1, cellY + CELL - 1, CELL_BACK);
                graphics.outline(cellX + 1, cellY + 1, CELL - 2, CELL - 2, CELL_LINE);
            }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        graphics.text(font, font.plainSubstrByWidth(title.getString(), PANEL_W - 2 * PAD), PAD, TITLE_Y, KNOWN_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        var rune = menu.rune();
        if (rune != null)
            extractGlyphs(graphics, rune, mouseX, mouseY);
        extractTablet(graphics, rune, mouseX, mouseY);
        extractWhisper(graphics, rune, mouseX, mouseY);
        extractHovered(graphics, rune, mouseX, mouseY);
    }

    private void extractGlyphs(GuiGraphicsExtractor graphics, Rune rune, int mouseX, int mouseY)
    {
        for (var placement : rune.placements())
        {
            int rgb = 0xFF000000 | rgb(placement.glyph());
            extractPiece(graphics, placement.glyph(), placement.rotation(), placement.x(), placement.y(), ARGB.srgbLerp(CARVED_TINT, PLATE_COLOR, rgb),
                    ARGB.srgbLerp(EDGE_TINT, PLATE_COLOR, rgb), rgb, 0xFF);
        }
        if (!overGrid(mouseX, mouseY))
            return;
        if (picked != null)
        {
            int rgb = 0xFF000000 | rgb(picked);
            boolean fits = menu.refusal(picked, originX(picked, mouseX), originY(picked, mouseY), rotation) == null;
            extractPiece(graphics, picked, rotation, originX(picked, mouseX), originY(picked, mouseY),
                    ARGB.color(GHOST_ALPHA, ARGB.srgbLerp(CARVED_TINT, PLATE_COLOR, rgb)), fits ? FITS_COLOR : LACK_COLOR, rgb, GHOST_ALPHA);
        }
        else
        {
            var placement = rune.at(cellAtX(mouseX), cellAtY(mouseY));
            if (placement != null)
                extractOutline(graphics, placement.shape(), placement.x(), placement.y(), LACK_COLOR);
        }
    }

    /**
     * A glyph carved into the slate: its cells sunk as one dark piece with a quiet rim, and its characters of the script lit in its colour across them,
     * joined where its cells meet.
     */
    private void extractPiece(GuiGraphicsExtractor graphics, Glyph glyph, int rotation, int originX, int originY, int fill, int edge, int lit, int alpha)
    {
        var shape = glyph.shape().rotated(rotation);
        int gridX = gridX();
        int gridY = gridY();
        for (var cell : shape.cells())
        {
            int x = gridX + (originX + cell.x()) * CELL;
            int y = gridY + (originY + cell.y()) * CELL;
            graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, fill);
            if (ApparatusScreen.has(shape, cell.x() + 1, cell.y()))
                graphics.fill(x + CELL - 1, y + 1, x + CELL + 1, y + CELL - 1, fill);
            if (ApparatusScreen.has(shape, cell.x(), cell.y() + 1))
                graphics.fill(x + 1, y + CELL - 1, x + CELL - 1, y + CELL + 1, fill);
            if (ApparatusScreen.has(shape, cell.x() + 1, cell.y()) && ApparatusScreen.has(shape, cell.x(), cell.y() + 1)
                    && ApparatusScreen.has(shape, cell.x() + 1, cell.y() + 1))
                graphics.fill(x + CELL - 1, y + CELL - 1, x + CELL + 1, y + CELL + 1, fill);
        }
        extractOutline(graphics, shape, originX, originY, edge);
        extractScript(graphics, glyph, rotation, gridX + originX * CELL, gridY + originY * CELL, CELL, lit, alpha);
    }

    /**
     * A glyph's characters of the Kernacian script, each in a cell of the given size from the corner given, with a carved shadow under them and strokes
     * joining neighbouring cells.
     */
    private static void extractScript(GuiGraphicsExtractor graphics, Glyph glyph, int rotation, int originX, int originY, int cell, int rgb, int alpha)
    {
        int lit = ARGB.color(alpha, rgb);
        int shadow = ARGB.color(alpha * SHADOW_ALPHA / 0xFF, SHADOW_COLOR);
        int pixel = cell / SCRIPT_CELL;
        int bar = Math.max(1, pixel);
        for (var join : RuneScript.joins(glyph, rotation))
        {
            int x = originX + join.x() * cell;
            int y = originY + join.y() * cell;
            if (join.down())
                graphics.fill(x + cell / 2 - bar, y + cell - 2 * pixel, x + cell / 2 + bar, y + cell + 2 * pixel, lit);
            else
                graphics.fill(x + cell - 2 * pixel, y + cell / 2 - bar, x + cell + 2 * pixel, y + cell / 2 + bar, lit);
        }
        for (var mark : RuneScript.marks(glyph, rotation))
        {
            int x = originX + mark.x() * cell;
            int y = originY + mark.y() * cell;
            int u = mark.character() * SCRIPT_CELL;
            int v = mark.turn() * SCRIPT_CELL;
            graphics.blit(RenderPipelines.GUI_TEXTURED, SCRIPT, x + pixel, y + pixel, u, v, cell, cell, SCRIPT_CELL, SCRIPT_CELL, SCRIPT_W, SCRIPT_H, shadow);
            graphics.blit(RenderPipelines.GUI_TEXTURED, SCRIPT, x, y, u, v, cell, cell, SCRIPT_CELL, SCRIPT_CELL, SCRIPT_W, SCRIPT_H, lit);
        }
    }

    private void extractOutline(GuiGraphicsExtractor graphics, ComponentShape shape, int originX, int originY, int color)
    {
        int gridX = gridX();
        int gridY = gridY();
        for (var cell : shape.cells())
        {
            int x = gridX + (originX + cell.x()) * CELL;
            int y = gridY + (originY + cell.y()) * CELL;
            if (!ApparatusScreen.has(shape, cell.x(), cell.y() - 1))
                graphics.fill(x + 1, y + 1, x + CELL - 1, y + 2, color);
            if (!ApparatusScreen.has(shape, cell.x(), cell.y() + 1))
                graphics.fill(x + 1, y + CELL - 2, x + CELL - 1, y + CELL - 1, color);
            if (!ApparatusScreen.has(shape, cell.x() - 1, cell.y()))
                graphics.fill(x + 1, y + 1, x + 2, y + CELL - 1, color);
            if (!ApparatusScreen.has(shape, cell.x() + 1, cell.y()))
                graphics.fill(x + CELL - 2, y + 1, x + CELL - 1, y + CELL - 1, color);
        }
    }

    /**
     * Beside the slot: how much of the strain the player bears the rune takes, and the way to lift a staff's slate out. Below: the glyphs they know.
     */
    private void extractTablet(GuiGraphicsExtractor graphics, @Nullable Rune rune, int mouseX, int mouseY)
    {
        var tablet = tablet();
        int barX = tablet.x() + STRAIN_X;
        int barW = tablet.width() - STRAIN_X - 6;
        int barY = tablet.y() + 7;
        graphics.fill(barX, barY, barX + barW, barY + STRAIN_H, STRAIN_BACK);
        int bearable = Math.max(1, menu.bearableStrain());
        if (rune != null)
            graphics.fill(barX, barY, barX + Math.min(barW, barW * rune.weight() / bearable), barY + STRAIN_H, STRAIN_COLOR);
        if (overLift(mouseX, mouseY) || menu.workStack().getItem() instanceof RuneStaffItem && RuneStaffItem.rune(menu.workStack()) != null)
            graphics.text(font, Component.translatable(MODID + ".graving_screen.lift"), barX, tablet.y() + LIFT_Y,
                    overLift(mouseX, mouseY) ? PICKED_COLOR : MUTED_COLOR, false);

        var known = known();
        if (known.isEmpty())
        {
            graphics.text(font, Component.translatable(MODID + ".graving_screen.no_glyphs"), tablet.x() + 6, tablet.y() + PALETTE_Y, MUTED_COLOR, false);
            return;
        }
        graphics.fill(tablet.x() + 6, tablet.y() + PALETTE_Y - 3, tablet.x() + tablet.width() - 6, tablet.y() + PALETTE_Y - 2, RULE_COLOR);
        for (int i = 0; i < known.size(); i++)
        {
            var glyph = known.get(i);
            var at = chipAt(i);
            int rgb = 0xFF000000 | rgb(glyph);
            graphics.fill(at[0], at[1], at[0] + CHIP - 1, at[1] + CHIP - 1, ARGB.srgbLerp(CARVED_TINT, PLATE_COLOR, rgb));
            graphics.outline(at[0], at[1], CHIP - 1, CHIP - 1, glyph == picked ? PICKED_COLOR : rgb);
            // A chip shows the glyph's first character of the script
            var first = RuneScript.marks(glyph, 0).getFirst();
            graphics.blit(RenderPipelines.GUI_TEXTURED, SCRIPT, at[0] + (CHIP - 1 - SCRIPT_CELL) / 2, at[1] + (CHIP - 1 - SCRIPT_CELL) / 2,
                    first.character() * SCRIPT_CELL, 0, SCRIPT_CELL, SCRIPT_CELL, SCRIPT_CELL, SCRIPT_CELL, SCRIPT_W, SCRIPT_H, rgb);
        }
    }

    private void extractWhisper(GuiGraphicsExtractor graphics, @Nullable Rune rune, int mouseX, int mouseY)
    {
        String key;
        int color = MUTED_COLOR;
        if (rune == null)
            key = menu.workStack().getItem() instanceof RuneStaffItem ? "set_slate" : "lay_slate";
        else if (picked != null && overGrid(mouseX, mouseY))
        {
            var refusal = menu.refusal(picked, originX(picked, mouseX), originY(picked, mouseY), rotation);
            key = refusal == null ? "lay" : "refusal." + refusal;
            if (refusal != null)
                color = LACK_COLOR;
        }
        else if (picked != null)
            key = "turn";
        else if (overGrid(mouseX, mouseY) && rune.at(cellAtX(mouseX), cellAtY(mouseY)) != null)
        {
            key = "lift";
            color = LACK_COLOR;
        }
        else if (!rune.isEmpty() && !RuneGrammar.reads(rune, menu.carrier()))
            key = "unread";
        else
            key = "pick";
        var line = font.plainSubstrByWidth(Component.translatable(MODID + ".graving_screen.whisper." + key).getString(), PANEL_W - 2 * PAD);
        graphics.text(font, line, leftPos + (PANEL_W - font.width(line)) / 2, topPos + WHISPER_Y, color, false);
    }

    private void extractHovered(GuiGraphicsExtractor graphics, @Nullable Rune rune, int mouseX, int mouseY)
    {
        var chip = chipUnder(mouseX, mouseY);
        if (chip != null)
        {
            graphics.setTooltipForNextFrame(font, RuneText.name(chip), mouseX, mouseY);
            return;
        }
        if (rune != null && picked == null && overGrid(mouseX, mouseY))
        {
            var placement = rune.at(cellAtX(mouseX), cellAtY(mouseY));
            if (placement != null)
                graphics.setTooltipForNextFrame(font, RuneText.name(placement.glyph()), mouseX, mouseY);
        }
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
        int index = known().indexOf(glyph);
        var at = chipAt(index);
        return new int[] { at[0] + CHIP / 2, at[1] + CHIP / 2 };
    }
}
