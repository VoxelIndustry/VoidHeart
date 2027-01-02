package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight.Stage;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateMenu;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;

/**
 * What the land beyond a portal has paid, on the left, and what that land is and drinks, on the right, with the plate that has a world hauled in once it is
 * taken or opens a portal that waits onto a war already on. Per frame: one blit for the baked slab, two fills a slot and a few lines of text.
 */
public class GateScreen extends AbstractContainerScreen<GateMenu>
{
    private static final int PANEL_W = 290, PANEL_H = 236, PAD = 11, TITLE_Y = 8, TOLD_Y = 138;
    private static final int MOUTH_X = 181, MOUTH_Y = 18, MOUTH_W = 102, MOUTH_H = 114, TEAR = 3;
    private static final int WORDS_X = 191, WORDS_W = 82, WORDS_Y = 28, LINE = 10;
    private static final int BARS_END = 128, BAR_APART = 19, BAR_DOWN = 10, BAR_H = 3;
    private static final int PLATE_X = 184, PLATE_Y = 153, PLATE_W = 96, PLATE_H = 16, PLATE_APART = 19;

    private static final int SLOT_BACK = 0xF40B0810, CELL_LINE = 0xFF2A2038, TRACK = 0xFF08050C, OUTLINE = 0xFF040208;
    private static final int MOUTH_RGB = 0x4A2A6E;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/conquest_gate_panel");

    private       ResearchButton       haul;
    private final List<ResearchButton> joins = new ArrayList<>();
    private       int                  sure;

    public GateScreen(GateMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(GateSight.TYPE, (sight, context) ->
        {
            if (context.player().containerMenu instanceof GateMenu menu)
                menu.see(sight);
        });
    }

    private GateSight sight()
    {
        return menu.sight();
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        haul = addRenderableWidget(new ResearchButton(leftPos + PLATE_X, topPos + PLATE_Y, PLATE_W, PLATE_H, true, pressed -> press()));
        joins.clear();
        for (int join = 0; join < GateMenu.JOINS; join++)
        {
            int button = GateMenu.JOIN + join;
            joins.add(addRenderableWidget(new ResearchButton(leftPos + PLATE_X, topPos + PLATE_Y + join * PLATE_APART, PLATE_W, PLATE_H, true, pressed ->
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button))));
        }
        show();
    }

    private void press()
    {
        if (sure == 0)
        {
            sure = WarLeanScreen.SURE_TICKS;
            show();
            return;
        }
        sure = 0;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GateMenu.HAUL);
    }

    private void show()
    {
        haul.visible = sight().allied() && sight().haul().filter(haul -> haul.stage() == Stage.READY).isPresent();
        haul.setMessage(Component.translatable(MODID + (sure > 0 ? ".conquest.haul.sure" : ".conquest.haul")));
        for (int join = 0; join < joins.size(); join++)
        {
            var plate = joins.get(join);
            plate.visible = join < sight().joins().size();
            if (plate.visible)
                plate.setMessage(Component.translatable(MODID + ".gate.join." + key(sight().joins().get(join).world().land())));
        }
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        sure = Math.max(0, sure - 1);
        show();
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
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() ^ 0x6A7E;
        var lights = List.of(new ResearchVoid.Light(MOUTH_X + MOUTH_W / 2D, MOUTH_Y + MOUTH_H / 2D, MOUTH_W * 0.5, 0.7, MOUTH_RGB));
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, MOUTH_X, MOUTH_Y, MOUTH_W, MOUTH_H, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(PANEL_W - 1 - x, PANEL_H - 1 - y));
                image.setPixel(x, y, hole >= 0 ? ResearchVoid.voidAt(x, y, hole, 0, lights, seed)
                        : rim == 0 ? OUTLINE : ResearchVoid.stoneAt(stone, x, y, Math.min(-hole, rim), seed));
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, PANEL, image);
    }

    // Drawing ---------------------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        for (var slot : menu.slots)
        {
            int x = leftPos + slot.x, y = topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, SLOT_BACK);
            graphics.outline(x - 1, y - 1, 18, 18, CELL_LINE);
        }
        sight().world().ifPresentOrElse(world ->
        {
            extractWorld(graphics, world);
            var bars = bars(world);
            for (int row = 0; row < bars.size(); row++)
                extractBar(graphics, barsY(bars) + row * BAR_APART, bars.get(row));
        }, () -> words(graphics, Component.translatable(MODID + (sight().joins().isEmpty() ? ".gate.nothing" : ".gate.nothing.joins")), topPos + WORDS_Y, MUTED_COLOR));
    }

    private void extractWorld(GuiGraphicsExtractor graphics, WorldSpec world)
    {
        int y = words(graphics, Component.translatable(MODID + ".adrift.land." + key(world.land())), topPos + WORDS_Y, KNOWN_COLOR);
        words(graphics, Component.translatable(MODID + ".adrift.people." + key(world.people())), y + 2, TEXT_COLOR);
    }

    private static String key(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private int words(GuiGraphicsExtractor graphics, Component text, int y, int color)
    {
        for (var line : font.split(text, WORDS_W))
        {
            graphics.text(font, line, leftPos + WORDS_X, y, color, false);
            y += LINE;
        }
        return y;
    }

    /** What is kept of one essence, with what it is for. */
    private record Bar(EssenceType essence, int held, int most, String use)
    {
    }

    /** The Void and what the land lacks while it still drinks, and the Contravoid its chains are thrown with. */
    private List<Bar> bars(WorldSpec world)
    {
        var bars = new ArrayList<Bar>();
        if (sight().room() > 0)
        {
            bars.add(new Bar(EssenceRegistry.VOID, sight().dark(), sight().room(), "void"));
            bars.add(new Bar(world.land().lacks(), sight().lacking(), sight().room(), "lacks"));
        }
        sight().haul().filter(haul -> !haul.stage().chained()).ifPresent(haul -> bars.add(new Bar(EssenceRegistry.CONTRAVOID, haul.held(), haul.asks(), "contravoid")));
        return bars;
    }

    private static int barsY(List<Bar> bars)
    {
        return BARS_END - bars.size() * BAR_APART;
    }

    private void extractBar(GuiGraphicsExtractor graphics, int down, Bar bar)
    {
        int x = leftPos + WORDS_X, y = topPos + down, color = 0xFF000000 | bar.essence.textColour();
        graphics.text(font, Component.translatable(bar.essence.translationKey()), x, y, color, false);
        graphics.fill(x, y + BAR_DOWN, x + WORDS_W, y + BAR_DOWN + BAR_H, TRACK);
        graphics.fill(x, y + BAR_DOWN, x + (int) Math.ceil(WORDS_W * Math.clamp(bar.held / (double) Math.max(1, bar.most), 0, 1)), y + BAR_DOWN + BAR_H, color);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        graphics.text(font, title, PAD, TITLE_Y, KNOWN_COLOR, false);
        if (sight().portals() > 1)
            graphics.text(font, Component.translatable(MODID + ".gate.portals", sight().portals()), WORDS_X, TITLE_Y, MUTED_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        int color = sight().troubled() ? LACK_COLOR : sight().world().isPresent() ? ACTIVE_COLOR : MUTED_COLOR;
        var told = cut(ResearchScreen.marked(sight().told(), color));
        graphics.text(font, told, leftPos + (PANEL_W - font.width(told)) / 2, topPos + TOLD_Y, color, false);
        var lines = menu.getCarried().isEmpty() ? tooltip(mouseX, mouseY) : List.<Component>of();
        if (!lines.isEmpty())
            ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
    }

    private String cut(Component line)
    {
        var whole = line.getString();
        int most = PANEL_W - 2 * PAD;
        return font.width(whole) <= most ? whole : font.plainSubstrByWidth(whole, most - font.width(CommonComponents.ELLIPSIS)) + CommonComponents.ELLIPSIS.getString();
    }

    private List<Component> tooltip(int mouseX, int mouseY)
    {
        int x = mouseX - leftPos - WORDS_X, y = mouseY - topPos;
        if (haul.visible && haul.isHovered())
            return List.of(muted(MODID + ".conquest.haul.desc"));
        for (int join = 0; join < sight().joins().size(); join++)
            if (joins.get(join).isHovered())
                return told(sight().joins().get(join));
        if (y >= TOLD_Y - 1 && y < TOLD_Y + font.lineHeight && font.width(sight().told()) > PANEL_W - 2 * PAD - 8)
            return List.of(sight().told());
        var bars = sight().world().map(this::bars).orElse(List.of());
        int row = Math.floorDiv(y - barsY(bars), BAR_APART);
        if (x < 0 || x >= WORDS_W || row < 0 || row >= bars.size())
            return List.of();
        var bar = bars.get(row);
        return List.of(Component.translatable(bar.essence.translationKey()), muted(MODID + ".line.amount", bar.held, bar.most), muted(MODID + ".gate." + bar.use + ".desc"));
    }

    private static List<Component> told(GateSight.Joinable join)
    {
        var world = Component.translatable(MODID + ".adrift.land." + key(join.world().land())).append(", ")
                .append(Component.translatable(MODID + ".adrift.people." + key(join.world().people())));
        var whose = join.whose().isEmpty() ? muted(MODID + ".gate.join.yours") : muted(MODID + ".gate.join.whose", join.whose());
        return List.of(world, whose, muted(MODID + ".gate.join.desc"));
    }

    private static Component muted(String key, Object... args)
    {
        return Component.translatable(key, args).withColor(MUTED_COLOR);
    }
}
