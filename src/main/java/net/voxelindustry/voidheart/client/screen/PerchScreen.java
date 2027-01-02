package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.SoldierScoreItem;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterTelling;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchMenu;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchNamed;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchSight;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import net.voxelindustry.voidheart.common.content.conquest.muster.Roll;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Losses;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Seek;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;

/**
 * Who a perch's squads are made of, on the left, a row a score with a pip for each soldier, and the doctrine punched on their skulls' cards, on the right. Under
 * both, what keeps the squad, and what its skull is cast from. Per frame: one blit for the baked slab, some fifty small fills and ten plates.
 */
public class PerchScreen extends AbstractContainerScreen<PerchMenu>
{
    private static final int PANEL_W = 248, PANEL_H = 236, PAD = 10, TITLE_Y = 7, NAMED_W = 168, NAMED_Y = 16;
    private static final int MOUTH_X = 6, MOUTH_Y = 18, MOUTH_W = 121, MOUTH_H = 93, TEAR = 3;

    private static final int ROWS = 4, ROW_Y = 23, ROW_H = 22, STEP = 13, FEWER_X = 10, NAME_X = 27, NAME_W = 79, MORE_X = 110;
    private static final int PIP = 5, PIP_APART = 6, PIPS_Y = 12, TRACK_X = 124, TRACK_W = 2;

    private static final int RIGHT_X = 130, RIGHT_W = 108, ROLE_W = 53, ROLE_H = 14, ROLE_Y = 20, ROLE_APART = 15, CYCLE_Y = 67, CYCLE_APART = 15;
    private static final int WHISPER_Y = 115;

    private static final int BARS_X = 84, BAR_X = 142, BAR_RIGHT = 186, BARS_Y = 128, BAR_APART = 10, BAR_H = 3, POUR_X = 192, POUR_W = 46;

    private static final int SLOT_BACK  = 0xF40B0810;
    private static final int CELL_LINE  = 0xFF2A2038;
    private static final int TRACK      = 0xFF08050C;
    private static final int VEIL       = 0x900B0810;
    private static final int MOUTH_RGB  = 0x4A2A6E;
    private static final int OUTLINE    = 0xFF040208;
    private static final int EXPERIENCE = 0xFF9BE05A;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/conquest_perch_panel");

    /** What casts a skull, in the order of its slots, shown faintly in each while it lies bare. */
    private static final ItemLike[] STUFF = { VoidHeartBlocks.EXPERIENCE_SKULL, Items.BONE, VoidHeartItems.LISTLESS_LEAD_INGOT };

    private final List<ResearchButton> fewer = new ArrayList<>(), more = new ArrayList<>(), roles = new ArrayList<>();
    private       ResearchButton       seek, losses, backs, pour;
    private @Nullable EditBox          name;
    /** What the perch last said its squads are called. */
    private       String               heard = "";
    /** How many scores lie over the top of those shown. */
    private int scrolled;

    public PerchScreen(PerchMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(PerchSight.TYPE, (sight, context) ->
        {
            if (context.player().containerMenu instanceof PerchMenu menu)
                menu.see(sight);
        });
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        fewer.clear();
        more.clear();
        roles.clear();
        for (int row = 0; row < ROWS; row++)
        {
            int place = row, y = topPos + ROW_Y + row * ROW_H;
            fewer.add(plate(leftPos + FEWER_X, y, STEP, STEP, () -> 2 * (place + scrolled) + PerchMenu.FEWER));
            more.add(plate(leftPos + MORE_X, y, STEP, STEP, () -> 2 * (place + scrolled) + PerchMenu.MORE));
            fewer.getLast().setMessage(Component.literal("-"));
            more.getLast().setMessage(Component.literal("+"));
        }
        for (var role : Role.values())
        {
            int column = role.ordinal() % 2, row = role.ordinal() / 2;
            roles.add(plate(leftPos + RIGHT_X + column * (RIGHT_W - ROLE_W), topPos + ROLE_Y + row * ROLE_APART, ROLE_W, ROLE_H, () -> PerchMenu.ROLES + role.ordinal()));
            roles.getLast().setMessage(MusterTelling.told(role));
        }
        seek = cycle(0, () -> PerchMenu.SEEKS + (sight().doctrine().seek().ordinal() + 1) % Seek.values().length);
        losses = cycle(1, () -> PerchMenu.LOSSES + (sight().doctrine().losses().ordinal() + 1) % Losses.values().length);
        backs = cycle(2, () -> PerchMenu.BACKS);
        pour = plate(leftPos + POUR_X, topPos + PerchMenu.STOCK_Y, POUR_W, ROLE_H + 2, () -> PerchMenu.POURS);
        pour.setMessage(Component.translatable(MODID + ".muster.pour"));
        var typed = name == null ? heard : name.getValue();
        name = addRenderableWidget(new EditBox(font, leftPos + PAD, topPos + TITLE_Y, NAMED_W, font.lineHeight, Component.translatable(MODID + ".muster.name")));
        name.setBordered(false);
        name.setMaxLength(PerchTile.LONGEST_NAME);
        name.setTextColor(KNOWN_COLOR);
        name.setHint(Component.translatable(MODID + ".muster.name").withColor(MUTED_COLOR));
        name.setValue(typed);
        show();
    }

    private ResearchButton plate(int x, int y, int width, int height, IntSupplier button)
    {
        return addRenderableWidget(new ResearchButton(x, y, width, height, true,
                pressed -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button.getAsInt())));
    }

    private ResearchButton cycle(int row, IntSupplier button)
    {
        var plate = plate(leftPos + RIGHT_X, topPos + CYCLE_Y + row * CYCLE_APART, RIGHT_W, ROLE_H, button);
        plate.cycles = true;
        return plate;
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
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() ^ 0x5C11;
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

    // What it is told -------------------------------------------------------------------------------------------------

    private PerchSight sight()
    {
        return menu.sight();
    }

    private List<PerchSight.Row> rows()
    {
        return sight().rows();
    }

    /** Has every plate say and allow what the perch is at. */
    private void show()
    {
        scrolled = Math.clamp(scrolled, 0, Math.max(0, rows().size() - ROWS));
        for (int row = 0; row < ROWS; row++)
        {
            boolean shown = row + scrolled < rows().size();
            fewer.get(row).visible = more.get(row).visible = shown;
            if (!shown)
                continue;
            int count = rows().get(row + scrolled).count();
            fewer.get(row).active = count > 0;
            more.get(row).active = sight().total() < sight().most() && (count > 0 || rows().stream().filter(one -> one.count() > 0).count() < Roll.SCORES);
        }
        if (!heard.equals(sight().name()))
        {
            heard = sight().name();
            if (!name.isFocused())
                name.setValue(heard);
        }
        var doctrine = sight().doctrine();
        for (var role : Role.values())
            roles.get(role.ordinal()).selected = role == doctrine.role();
        seek.setMessage(MusterTelling.told(doctrine.seek()));
        losses.setMessage(MusterTelling.told(doctrine.losses()));
        backs.setMessage(Component.translatable(backsKey()));
        pour.active = sight().lacking() > 0 && minecraft.player.totalExperience > 0;
    }

    private String backsKey()
    {
        var backed = sight().doctrine().backs();
        return MODID + ".muster.backs." + (backed == null ? "any" : Doctrine.name(backed));
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        show();
    }

    /** Has the perch call its squads what is written, nothing included. */
    private void rename()
    {
        var written = PerchTile.cleanName(name.getValue());
        leaveName(written);
        if (!written.equals(heard))
            ClientPlayNetworking.send(new PerchNamed(menu.containerId, written));
    }

    private void leaveName(String shown)
    {
        name.setValue(shown);
        name.moveCursorToStart(false);
        name.setFocused(false);
        setFocused(null);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (!name.isFocused())
            return super.keyPressed(event);
        // A name being written keeps every other key, or the inventory's would close the screen
        switch (event.key())
        {
            case InputConstants.KEY_ESCAPE -> leaveName(heard);
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_TAB -> rename();
            default -> name.keyPressed(event);
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (name.isFocused() && !name.isMouseOver(event.x(), event.y()))
            rename();
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (rows().size() <= ROWS || mouseX < leftPos || mouseX >= leftPos + RIGHT_X || mouseY < topPos + MOUTH_Y || mouseY >= topPos + MOUTH_Y + MOUTH_H)
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        scrolled -= (int) Math.signum(scrollY);
        show();
        return true;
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
            if (slot.index >= PerchTile.SLOTS || slot.hasItem())
                continue;
            graphics.fakeItem(new ItemStack(STUFF[slot.index]), x, y);
            graphics.fill(x, y, x + 16, y + 16, VEIL);
        }
        extractBars(graphics);
    }

    private void extractBars(GuiGraphicsExtractor graphics)
    {
        bar(graphics, 0, Component.translatable(EssenceRegistry.OFFERING.translationKey()), 0xFF000000 | EssenceRegistry.OFFERING.textColour(), sight().offering(), MusterBalance.TANK);
        bar(graphics, 1, Component.translatable(MODID + ".muster.experience"), EXPERIENCE, sight().experience(), sight().experience() + sight().lacking());
    }

    private void bar(GuiGraphicsExtractor graphics, int row, Component name, int color, int held, int most)
    {
        int y = topPos + BARS_Y + row * BAR_APART, line = y + (font.lineHeight - BAR_H) / 2;
        graphics.text(font, name, leftPos + BARS_X, y, color, false);
        graphics.fill(leftPos + BAR_X, line, leftPos + BAR_RIGHT, line + BAR_H, TRACK);
        if (most > 0)
            graphics.fill(leftPos + BAR_X, line, leftPos + BAR_X + (int) Math.ceil((BAR_RIGHT - BAR_X) * Math.clamp(held / (double) most, 0, 1)), line + BAR_H, color);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        graphics.fill(PAD, NAMED_Y, PAD + NAMED_W, NAMED_Y + 1, name.isFocused() ? KNOWN_COLOR : CELL_LINE);
        var size = Component.translatable(MODID + ".muster.size", sight().total(), sight().most());
        graphics.text(font, size, PANEL_W - PAD - font.width(size), TITLE_Y, sight().total() < MusterBalance.LEAST ? LACK_COLOR : MUTED_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        extractRows(graphics);
        int color = sight().troubled() ? LACK_COLOR : sight().leaving() ? ACTIVE_COLOR : MUTED_COLOR;
        var told = cut(ResearchScreen.marked(sight().told(), color), PANEL_W - 2 * PAD);
        graphics.text(font, told, leftPos + (PANEL_W - font.width(told)) / 2, topPos + WHISPER_Y, color, false);
        var lines = menu.getCarried().isEmpty() ? tooltip(mouseX, mouseY) : List.<Component>of();
        if (!lines.isEmpty())
            ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
    }

    private void extractRows(GuiGraphicsExtractor graphics)
    {
        if (rows().isEmpty())
        {
            int y = topPos + ROW_Y + 4;
            for (var line : font.split(Component.translatable(MODID + ".muster.no_score", (int) MusterBalance.REACH), MOUTH_W - 2 * PAD))
            {
                graphics.text(font, line, leftPos + MOUTH_X + PAD, y, MUTED_COLOR, false);
                y += font.lineHeight + 1;
            }
            return;
        }
        for (int shown = 0; shown < ROWS && shown + scrolled < rows().size(); shown++)
        {
            var row = rows().get(shown + scrolled);
            int y = topPos + ROW_Y + shown * ROW_H;
            graphics.text(font, cut(kind(row.design()), NAME_W), leftPos + NAME_X, y, !row.made() ? LACK_COLOR : row.count() > 0 ? TEXT_COLOR : MUTED_COLOR, false);
            for (int pip = 0; pip < row.count(); pip++)
            {
                int x = leftPos + NAME_X + pip * PIP_APART;
                graphics.outline(x, y + PIPS_Y, PIP, PIP, MUTED_COLOR);
                if (pip < row.standing() + row.coming())
                    graphics.fill(x, y + PIPS_Y, x + PIP, y + PIPS_Y + PIP, pip < row.standing() ? KNOWN_COLOR : ACTIVE_COLOR);
            }
        }
        if (rows().size() <= ROWS)
            return;
        int top = topPos + ROW_Y, tall = ROWS * ROW_H - PIP, thumb = tall * ROWS / rows().size();
        int at = top + (tall - thumb) * scrolled / (rows().size() - ROWS);
        graphics.fill(leftPos + TRACK_X, top, leftPos + TRACK_X + TRACK_W, top + tall, TRACK);
        graphics.fill(leftPos + TRACK_X, at, leftPos + TRACK_X + TRACK_W, at + thumb, KNOWN_COLOR);
    }

    private String cut(Component line, int width)
    {
        var whole = line.getString();
        return font.width(whole) <= width ? whole : font.plainSubstrByWidth(whole, width - font.width(CommonComponents.ELLIPSIS)) + CommonComponents.ELLIPSIS.getString();
    }

    // Tooltips --------------------------------------------------------------------------------------------------------

    private List<Component> tooltip(int mouseX, int mouseY)
    {
        int x = mouseX - leftPos, y = mouseY - topPos;
        for (var role : Role.values())
            if (roles.get(role.ordinal()).isHovered())
                return told(MusterTelling.key(role));
        if (name.isHovered() && !name.isFocused())
            return List.of(muted(MODID + ".muster.name.desc"));
        if (seek.isHovered())
            return told(MusterTelling.key(sight().doctrine().seek()));
        if (losses.isHovered())
            return told(MusterTelling.key(sight().doctrine().losses()));
        if (backs.isHovered())
            return List.of(Component.translatable(backsKey()), muted(MODID + ".muster.backs.desc"));
        if (pour.isHovered())
            return List.of(muted(MODID + (sight().lacking() > 0 ? ".muster.pour.desc" : ".muster.pour.full"), sight().lacking()));
        if (x >= BARS_X && x < BAR_RIGHT && y >= BARS_Y && y < BARS_Y + 2 * BAR_APART)
            return y < BARS_Y + BAR_APART
                    ? List.of(Component.translatable(EssenceRegistry.OFFERING.translationKey()), muted(MODID + ".line.amount", sight().offering(), MusterBalance.TANK),
                    muted(MODID + ".muster.offering.desc"))
                    : List.of(Component.translatable(MODID + ".muster.experience"), muted(MODID + ".line.amount", sight().experience(), sight().experience() + sight().lacking()),
                    muted(MODID + ".muster.experience.desc"));
        if (hoveredSlot != null && hoveredSlot.index < PerchTile.SLOTS && !hoveredSlot.hasItem())
            return List.of(new ItemStack(STUFF[hoveredSlot.index]).getHoverName(), muted(MODID + (hoveredSlot.index == PerchTile.MOULD ? ".muster.slot.mould" : ".muster.slot.cast")));
        if (y >= WHISPER_Y - 1 && y < WHISPER_Y + font.lineHeight && font.width(sight().told()) > PANEL_W - 2 * PAD - 8)
            return List.of(sight().told());
        int row = Math.floorDiv(y - ROW_Y, ROW_H);
        if (x < NAME_X || x >= NAME_X + NAME_W || row < 0 || row >= ROWS || row + scrolled >= rows().size())
            return List.of();
        return told(rows().get(row + scrolled));
    }

    /** Its size and form alone, the rest of it being told by its tooltip. */
    private static Component kind(AbominationDesign design)
    {
        return Component.translatable(MODID + ".muster.kind", Component.translatable(MODID + ".abomination.size." + design.size().getSerializedName()),
                Component.translatable(design.form().translationKey()));
    }

    private static List<Component> told(PerchSight.Row row)
    {
        var lines = new ArrayList<Component>(List.of(SoldierScoreItem.kind(row.design())));
        if (!row.design().parts().isEmpty())
            lines.add(ComponentUtils.formatList(row.design().parts(), Component.literal(", "), part -> Component.translatable(part.translationKey())).withColor(MUTED_COLOR));
        if (row.count() > 0)
            lines.add(muted(MODID + ".muster.row", row.standing(), row.count(), row.coming()));
        if (!row.made())
            lines.add(Component.translatable(MODID + ".muster.row.unmade").withColor(LACK_COLOR));
        return lines;
    }

    private static List<Component> told(String key)
    {
        return List.of(Component.translatable(key), muted(key + ".desc"));
    }

    private static Component muted(String key, Object... args)
    {
        return Component.translatable(key, args).withColor(MUTED_COLOR);
    }
}
