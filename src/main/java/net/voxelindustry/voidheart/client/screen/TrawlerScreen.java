package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorItem;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerMenu;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;

/**
 * The World Trawler over the player's inventory, cut in a slab of the knowledge repository's voidstone. Its hold lies in a wide torn mouth, where a
 * harvest lands. Under it the anchor bay: Ravenous Gold, void pearls and a bundle joined by a seam that fills as the anchor is made, the anchor, and its
 * five rings, lit one by one as Contravoid charges it deeper. A plate under the bay lays out what it
 * lacks from the viewer's hoards. One line says what the bay is at.
 * <p>
 * Per frame: one blit for the baked slab, 70 slot plates, a seam, five rings and a line of text. The slab is baked once per resize.
 */
public class TrawlerScreen extends AbstractContainerScreen<TrawlerMenu>
{
    private static final int PANEL_W   = 214;
    private static final int PANEL_H   = 238;
    private static final int PAD       = 10;
    private static final int TITLE_Y   = 8;
    private static final int HOLD_X    = 18;
    private static final int HOLD_Y    = 19;
    private static final int HOLD_W    = 178;
    private static final int HOLD_H    = 68;
    private static final int BAY_X     = 18;
    private static final int BAY_Y     = 92;
    private static final int BAY_W     = 178;
    private static final int BAY_H     = 44;
    private static final int TEAR      = 3;
    private static final int WHISPER_Y = BAY_Y + BAY_H + 4;

    private static final int SEAM_X0 = TrawlerMenu.BUNDLE_X + 20;
    private static final int SEAM_X1 = TrawlerMenu.ANCHOR_X - 6;
    private static final int SEAM_Y  = TrawlerMenu.BAY_Y + 7;

    /** The plate under what the anchor is made of, as wide as its slots. */
    private static final int DRAW_X = TrawlerMenu.GOLD_X - 1;
    private static final int DRAW_Y = TrawlerMenu.BAY_Y + TrawlerMenu.SLOT + 1;
    private static final int DRAW_W = TrawlerMenu.BUNDLE_X + 17 - DRAW_X;
    private static final int DRAW_H = 12;

    /** The anchor's rings, in a row under it: one for each depth it can be charged for. */
    private static final int RING      = 6;
    private static final int RING_GAP  = 1;
    private static final int RINGS_X   = TrawlerMenu.ANCHOR_X + 8 - (TrawlBalance.MAX_DEPTH * (RING + RING_GAP) - RING_GAP) / 2;
    private static final int RINGS_Y   = TrawlerMenu.BAY_Y + TrawlerMenu.SLOT + 3;

    private static final int SLOT_BACK     = 0xF40B0810;
    private static final int CELL_LINE     = 0xFF2A2038;
    private static final int OUTLINE_COLOR = 0xFF040208;
    private static final int TRACK_COLOR   = 0xFF08050C;
    private static final int MAKING_COLOR  = 0xFFB08CF5;
    private static final int HOLD_RGB      = 0x2E1E48;
    private static final int BAY_RGB       = 0x4A2A6E;
    /** A lit ring: the pale white-violet of Contravoid. */
    private static final int RING_LIT      = 0xFFE6DAFF;
    private static final int RING_HALO     = 0xFF8A6CC8;
    private static final int RING_DARK     = 0xFF2E2440;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/trawler_panel");

    private ResearchButton draw;

    public TrawlerScreen(TrawlerMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        draw = addRenderableWidget(new ResearchButton(leftPos + DRAW_X, topPos + DRAW_Y, DRAW_W, DRAW_H, pressed -> pressDraw()));
        draw.setMessage(Component.translatable(MODID + ".trawler.draw"));
        refreshDraw();
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        refreshDraw();
    }

    private void refreshDraw()
    {
        draw.active = menu.drawable() == TrawlerCrownTile.Drawable.HELD;
        // A new anchor leaves the one that is out dead
        draw.warning = menu.anchorOut();
    }

    private void pressDraw()
    {
        if (minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TrawlerMenu.DRAW);
    }

    /** The middle of the plate drawing on the hoards, in GUI units, for tests. */
    public int[] drawCenter()
    {
        return new int[]{leftPos + DRAW_X + DRAW_W / 2, topPos + DRAW_Y + DRAW_H / 2};
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        super.removed();
    }

    // The slab, baked once: voidstone with a lip around its edge, a wide torn mouth for the hold and a narrower one for the bay

    private void bakePanel()
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(PANEL_W, PANEL_H, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() ^ 0x7A3;
        var lights = List.of(
                new ResearchVoid.Light(HOLD_X + HOLD_W / 2D, HOLD_Y + HOLD_H * 0.5, HOLD_W * 0.5, 0.7, HOLD_RGB),
                new ResearchVoid.Light(BAY_X + BAY_W * 0.62, BAY_Y + BAY_H * 0.6, BAY_W * 0.4, 0.9, BAY_RGB));
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int hold = ResearchVoid.tornHoleDepth(x, y, HOLD_X, HOLD_Y, HOLD_W, HOLD_H, TEAR, seed);
                int bay = ResearchVoid.tornHoleDepth(x, y, BAY_X, BAY_Y, BAY_W, BAY_H, TEAR, seed ^ 0x51);
                int hole = Math.max(hold, bay);
                int rim = Math.min(Math.min(x, y), Math.min(PANEL_W - 1 - x, PANEL_H - 1 - y));
                int color;
                if (hole >= 0)
                    color = ResearchVoid.voidAt(x, y, hole, 0, lights, seed);
                else if (rim == 0)
                    color = OUTLINE_COLOR;
                else
                    color = ResearchVoid.stoneAt(stone, x, y, Math.min(-Math.max(hold, bay), rim), seed);
                image.setPixel(x, y, color);
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, PANEL, image);
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        for (var slot : menu.slots)
        {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + 18, y + 18, SLOT_BACK);
            graphics.outline(x, y, 18, 18, CELL_LINE);
        }

        // The seam from what the anchor is made of to where it lands, filling as it is made
        int seamX0 = leftPos + SEAM_X0;
        int seamX1 = leftPos + SEAM_X1;
        int seamY = topPos + SEAM_Y;
        graphics.fill(seamX0, seamY, seamX1, seamY + 3, TRACK_COLOR);
        int filled = Math.round((seamX1 - seamX0) * menu.making());
        if (filled > 0)
            graphics.fill(seamX0, seamY, seamX0 + filled, seamY + 3, MAKING_COLOR);
        graphics.fill(seamX1, seamY - 2, seamX1 + 1, seamY + 5, RULE_COLOR);
        graphics.fill(seamX1 + 1, seamY - 1, seamX1 + 2, seamY + 4, RULE_COLOR);
        graphics.fill(seamX1 + 2, seamY, seamX1 + 3, seamY + 3, RULE_COLOR);

        extractRings(graphics);
    }

    /**
     * Five small rings in a row, one for each depth, lit from the first as the anchor in the bay is charged. With no anchor in the bay they stay dark.
     */
    private void extractRings(GuiGraphicsExtractor graphics)
    {
        int lit = TrawlAnchorItem.depth(menu.anchor());
        for (int ring = 0; ring < TrawlBalance.MAX_DEPTH; ring++)
        {
            int x = leftPos + RINGS_X + ring * (RING + RING_GAP);
            int y = topPos + RINGS_Y;
            boolean on = ring < lit;
            int color = on ? RING_LIT : RING_DARK;
            // A ring of whole pixels: the square's edge without its corners
            graphics.fill(x + 1, y, x + RING - 1, y + 1, color);
            graphics.fill(x + 1, y + RING - 1, x + RING - 1, y + RING, color);
            graphics.fill(x, y + 1, x + 1, y + RING - 1, color);
            graphics.fill(x + RING - 1, y + 1, x + RING, y + RING - 1, color);
            if (on)
                graphics.fill(x + 2, y + 2, x + RING - 2, y + RING - 2, RING_HALO);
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
        extractWhisper(graphics);
        if (overRings(mouseX, mouseY) && menu.getCarried().isEmpty())
            graphics.setTooltipForNextFrame(font, Component.translatable(MODID + ".trawl_anchor.rings." + TrawlAnchorItem.depth(menu.anchor())), mouseX, mouseY);
        if (draw.isHovered() && menu.getCarried().isEmpty())
            extractDrawTooltip(graphics, mouseX, mouseY);
    }

    private void extractDrawTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var lines = new ArrayList<Component>();
        switch (menu.drawable())
        {
            case HELD ->
            {
                lines.add(Component.translatable(MODID + ".trawler.draw.held"));
                if (menu.anchorOut())
                    lines.add(ResearchScreen.warned(Component.translatable(MODID + ".trawler.draw.anchor_out")));
            }
            case NOT_HELD -> lines.add(Component.translatable(MODID + ".trawler.draw.not_held").withColor(LACK_COLOR));
            case NOTHING_MISSING -> lines.add(Component.translatable(MODID + ".trawler.draw.nothing_missing").withColor(MUTED_COLOR));
        }
        ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
    }

    private boolean overRings(int mouseX, int mouseY)
    {
        int x0 = leftPos + RINGS_X;
        int y0 = topPos + RINGS_Y;
        return mouseX >= x0 - 1 && mouseX < x0 + TrawlBalance.MAX_DEPTH * (RING + RING_GAP) && mouseY >= y0 - 1 && mouseY < y0 + RING + 1;
    }

    private void extractWhisper(GuiGraphicsExtractor graphics)
    {
        var anchor = menu.anchor();
        var bay = menu.slots;
        boolean anyMaterial = !bay.get(TrawlerCrownTile.GOLD).getItem().isEmpty() || !bay.get(TrawlerCrownTile.BUNDLE).getItem().isEmpty();
        for (int pearl = 0; pearl < TrawlerCrownTile.PEARL_SLOTS; pearl++)
            anyMaterial |= !bay.get(TrawlerCrownTile.PEARLS + pearl).getItem().isEmpty();
        String key;
        int color = MUTED_COLOR;
        if (menu.harvest() != 0)
        {
            boolean waiting = menu.harvest() == 2;
            key = waiting ? "waiting" : "harvest";
            color = waiting ? LACK_COLOR : ACTIVE_COLOR;
        }
        else if (anchor.has(TrawlerContent.ANCHOR_CHARGE))
        {
            boolean charged = TrawlAnchorItem.depth(anchor) > 0;
            key = charged ? "ready" : "charge";
            color = charged ? FRONTIER_COLOR : MUTED_COLOR;
        }
        else if (menu.making() > 0)
        {
            key = "making";
            color = ACTIVE_COLOR;
        }
        else if (anyMaterial)
        {
            key = "lacking";
            color = LACK_COLOR;
        }
        else if (menu.anchorOut())
            key = "out";
        else
            key = "empty";

        var text = Component.translatable(MODID + ".trawler.whisper." + key);
        var line = font.plainSubstrByWidth(ResearchScreen.marked(text, color).getString(), PANEL_W - 2 * PAD);
        graphics.text(font, line, leftPos + (PANEL_W - font.width(line)) / 2, topPos + WHISPER_Y, color, false);
    }
}
