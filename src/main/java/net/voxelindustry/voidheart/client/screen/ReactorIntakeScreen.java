package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorBalance;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorCycle;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorIntakeMenu;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorIntakeMenu.Held;

import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;

/**
 * A reactor intake over the player's inventory, cut in a small slab of the knowledge repository's voidstone like the Void Furnace's. Its allicium sits
 * in a torn mouth lit a dusky mauve, with a thin seam under it emptying as the shard drawn into the burn is spent. Lines under the mouth say what the
 * intake holds, whether the Contravoid across the core is enough to kindle a fusion, and what the reactor is doing.
 * <p>
 * Per frame: one blit for the baked slab, 37 slot plates, one bar and three lines of text. The slab is baked once per resize.
 */
public class ReactorIntakeScreen extends AbstractContainerScreen<ReactorIntakeMenu>
{
    private static final int PANEL_W = 214;
    private static final int PANEL_H = 198;
    private static final int PAD     = 10;
    private static final int TITLE_Y = 8;
    private static final int MOUTH_X = 72;
    private static final int MOUTH_Y = 22;
    private static final int MOUTH_W = 70;
    private static final int MOUTH_H = 42;
    private static final int TEAR    = 3;
    private static final int SEAM_Y  = ReactorIntakeMenu.SLOT_Y + 21;
    private static final int LINES_Y = MOUTH_Y + MOUTH_H + 6;
    private static final int LINE_H  = 11;

    private static final int SLOT_BACK     = 0xF40B0810;
    private static final int CELL_LINE     = 0xFF2A2038;
    private static final int OUTLINE_COLOR = 0xFF040208;
    private static final int TRACK_COLOR   = 0xFF08050C;
    private static final int ALLICIUM      = 0xFFB98AD0;
    private static final int MOUTH_RGB     = 0x3A1E4E;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/reactor_intake_panel");

    public ReactorIntakeScreen(ReactorIntakeMenu menu, Inventory inventory, Component title)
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

    private void bakePanel()
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(PANEL_W, PANEL_H, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() ^ 0xA11;
        var lights = List.of(new ResearchVoid.Light(MOUTH_X + MOUTH_W / 2D, MOUTH_Y + MOUTH_H * 0.5, MOUTH_W * 0.5, 0.8, MOUTH_RGB));
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, MOUTH_X, MOUTH_Y, MOUTH_W, MOUTH_H, TEAR, seed);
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

        // What is left of the shard drawn into the burn
        int seamX0 = leftPos + ReactorIntakeMenu.SLOT_X - 1;
        int seamX1 = seamX0 + 18;
        int seamY = topPos + SEAM_Y;
        graphics.fill(seamX0, seamY, seamX1, seamY + 2, TRACK_COLOR);
        int left = Math.round(18 * menu.shardLeft());
        if (left > 0)
            graphics.fill(seamX0, seamY, seamX0 + left, seamY + 2, ALLICIUM);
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
        line(graphics, 0, heldLine(), heldColor());
        line(graphics, 1, partnerLine(), partnerColor());
        line(graphics, 2, phaseLine(), phaseColor());
    }

    private void line(GuiGraphicsExtractor graphics, int index, Component text, int color)
    {
        var line = font.plainSubstrByWidth(text.getString(), PANEL_W - 2 * PAD);
        graphics.text(font, line, leftPos + (PANEL_W - font.width(line)) / 2, topPos + LINES_Y + index * LINE_H, color, false);
    }

    private Component heldLine()
    {
        var held = menu.held();
        return switch (held)
        {
            case NOTHING -> Component.translatable(MODID + ".reactor_intake.held.nothing");
            case ALLICIUM -> Component.translatable(MODID + ".reactor_intake.held.allicium", String.format(Locale.ROOT, "%.0f", Math.ceil(menu.fusionMinutes())));
            default -> Component.translatable(MODID + ".reactor_intake.held." + held.name().toLowerCase(Locale.ROOT), menu.heldAmount(),
                    ReactorBalance.INTAKE_TANK);
        };
    }

    private int heldColor()
    {
        return menu.held() == Held.ALLICIUM ? ALLICIUM : menu.held() == Held.NOTHING ? MUTED_COLOR : TEXT_COLOR;
    }

    /** Across the core, the Contravoid a fusion lights with: enough to kindle it, or what it lacks. */
    private Component partnerLine()
    {
        var contravoid = menu.partnerContravoid();
        if (menu.held() != Held.ALLICIUM && menu.shards().isEmpty())
            return Component.translatable(MODID + ".reactor_intake.partner", contravoid);
        if (contravoid >= ReactorBalance.FUSION_KINDLING)
            return Component.translatable(MODID + ".reactor_intake.kindling.ready", contravoid);
        return Component.translatable(MODID + ".reactor_intake.kindling.lacking", contravoid, ReactorBalance.FUSION_KINDLING);
    }

    private int partnerColor()
    {
        if (menu.held() != Held.ALLICIUM && menu.shards().isEmpty())
            return MUTED_COLOR;
        if (menu.phase() != null && menu.phase().isRunning())
            return ACTIVE_COLOR;
        return menu.partnerContravoid() >= ReactorBalance.FUSION_KINDLING ? FRONTIER_COLOR : LACK_COLOR;
    }

    private Component phaseLine()
    {
        var phase = menu.phase();
        return Component.translatable(MODID + ".reactor_intake.phase." + (phase == null ? "none" : phase.name().toLowerCase(Locale.ROOT)));
    }

    private int phaseColor()
    {
        var phase = menu.phase();
        if (phase == null || phase == ReactorCycle.Phase.FAILED || phase == ReactorCycle.Phase.FAILING || phase == ReactorCycle.Phase.COLLAPSING)
            return LACK_COLOR;
        return phase == ReactorCycle.Phase.COLD ? MUTED_COLOR : ACTIVE_COLOR;
    }
}
