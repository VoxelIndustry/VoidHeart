package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;

/**
 * The Amalgamation Organ over the player's inventory, in a slab of the knowledge repository's voidstone. The frame and reagents lie in a torn mouth on the
 * left; on the right a second hole shows what the laid making would be, turning to follow the cursor. Under them the four stops, then the hymn, the
 * maker's blood and the essence it draws, and one line saying what keeps it from playing.
 * <p>
 * Per frame: one blit for the baked slab, the slot plates, three bars, a few plates and lines of text, and the preview. The slab is baked once per resize.
 */
public class AmalgamationOrganScreen extends AbstractContainerScreen<AmalgamationOrganMenu>
{
    private static final int PANEL_W   = 232;
    private static final int PANEL_H   = 232;
    private static final int PAD       = 8;
    private static final int TITLE_Y   = 8;
    private static final int TEAR      = 3;
    private static final int MOUTH_X   = 8;
    private static final int MOUTH_Y   = 20;
    private static final int MOUTH_W   = 114;
    private static final int MOUTH_H   = 78;
    private static final int SIGHT_X   = 128;
    private static final int SIGHT_Y   = 20;
    private static final int SIGHT_W   = 96;
    private static final int SIGHT_H   = 78;
    private static final int STOPS_Y   = 102;
    private static final int STOP_W    = 52;
    private static final int STOP_H    = 14;
    private static final int BARS_X0   = PAD;
    private static final int BARS_X1   = 168;
    private static final int HYMN_Y    = 121;
    private static final int BLOOD_Y   = 128;
    private static final int ESSENCE_Y = 134;
    private static final int PLAY_X    = 176;
    private static final int PLAY_Y    = 119;
    private static final int PLAY_W    = 48;
    private static final int PLAY_H    = 16;
    private static final int RECAST_W  = 34;
    private static final int RECAST_H  = 12;
    private static final int CALLING_W = 58;
    private static final int CALLING_H = 12;
    private static final int WHISPER_Y = 139;

    private static final int SLOT_BACK     = 0xF40B0810;
    private static final int CELL_LINE     = 0xFF2A2038;
    private static final int OUTLINE_COLOR = 0xFF040208;
    private static final int TRACK_COLOR   = 0xFF08050C;
    private static final int HYMN_COLOR    = 0xFFB08CF5;
    private static final int BLOOD_COLOR   = 0xFFB0202E;
    private static final int BLOOD_DIM     = 0xFF3A1418;
    /** Bottled bloods' pips: lit once drawn, at half while they stand in the font. */
    private static final int QUICKENED_COLOR = 0xFF7E0C22;
    private static final int QUICKENED_HELD  = 0xFF4E0A18;
    private static final int ICHOR_COLOR     = 0xFFE0B040;
    private static final int ICHOR_HELD      = 0xFF7A5E22;
    private static final int MOUTH_RGB     = 0x4A2A3E;
    private static final int SIGHT_RGB     = 0x5A1E2A;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/amalgamation_organ_panel");

    private final List<ResearchButton> stopButtons = new ArrayList<>();
    private ResearchButton play;
    private ResearchButton recast;
    private ResearchButton calling;

    private @Nullable Abomination preview;
    private int                   previewDesign = -1;
    private long                  previewSeed   = -1;

    public AmalgamationOrganScreen(AmalgamationOrganMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
        inventoryLabelY = -1000;
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        stopButtons.clear();
        var stops = OrganStop.values();
        for (int index = 0; index < stops.length; index++)
        {
            int id = AmalgamationOrganTile.BUTTON_STOP + index;
            var button = addRenderableWidget(new ResearchButton(leftPos + PAD + index * (STOP_W + 4), topPos + STOPS_Y, STOP_W, STOP_H, true,
                    pressed -> press(id)));
            button.setMessage(Component.translatable(MODID + ".organ.stop." + stops[index].name().toLowerCase(java.util.Locale.ROOT)));
            stopButtons.add(button);
        }
        play = addRenderableWidget(new ResearchButton(leftPos + PLAY_X, topPos + PLAY_Y, PLAY_W, PLAY_H, pressed -> press(AmalgamationOrganTile.BUTTON_PLAY)));
        play.setMessage(Component.translatable(MODID + ".organ.play"));
        recast = addRenderableWidget(new ResearchButton(leftPos + SIGHT_X + SIGHT_W - RECAST_W - 4, topPos + SIGHT_Y + SIGHT_H - RECAST_H - 4, RECAST_W,
                RECAST_H, true, pressed -> press(AmalgamationOrganTile.BUTTON_RECAST)));
        recast.setMessage(Component.translatable(MODID + ".organ.recast"));
        calling = addRenderableWidget(new ResearchButton(leftPos + SIGHT_X + 4, topPos + SIGHT_Y + 4, CALLING_W, CALLING_H, true,
                pressed -> press(AmalgamationOrganTile.BUTTON_CALLING)));
    }

    private void press(int id)
    {
        if (minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        preview = null;
        super.removed();
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        boolean idle = !menu.playing();
        var stops = OrganStop.values();
        for (int index = 0; index < stopButtons.size(); index++)
        {
            var button = stopButtons.get(index);
            button.active = idle;
            button.selected = menu.hasStop(stops[index]);
        }
        play.active = idle && menu.refusals() == 0;
        recast.active = idle;
        recast.visible = menu.laidDesign() != null;
        calling.active = idle;
        calling.visible = menu.laidDesign() != null;
        calling.setMessage(Component.translatable(MODID + ".abomination.calling." + menu.calling().getSerializedName()));
    }

    // The slab, baked once: voidstone with a lip, a torn mouth for the slots and a second hole to see the making in

    private void bakePanel()
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(PANEL_W, PANEL_H, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() ^ 0x0A6A;
        var mouthLight = List.of(new ResearchVoid.Light(MOUTH_X + MOUTH_W * 0.3, MOUTH_Y + MOUTH_H * 0.6, MOUTH_W * 0.5, 0.8, MOUTH_RGB));
        var sightLight = List.of(new ResearchVoid.Light(SIGHT_X + SIGHT_W / 2D, SIGHT_Y + SIGHT_H * 0.75, SIGHT_W * 0.5, 1, SIGHT_RGB));
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int mouth = ResearchVoid.tornHoleDepth(x, y, MOUTH_X, MOUTH_Y, MOUTH_W, MOUTH_H, TEAR, seed);
                int sight = ResearchVoid.tornHoleDepth(x, y, SIGHT_X, SIGHT_Y, SIGHT_W, SIGHT_H, TEAR, seed + 1);
                int rim = Math.min(Math.min(x, y), Math.min(PANEL_W - 1 - x, PANEL_H - 1 - y));
                int color;
                if (mouth >= 0)
                    color = ResearchVoid.voidAt(x, y, mouth, 0, mouthLight, seed);
                else if (sight >= 0)
                    color = ResearchVoid.voidAt(x, y, sight, 0, sightLight, seed);
                else if (rim == 0)
                    color = OUTLINE_COLOR;
                else
                    color = ResearchVoid.stoneAt(stone, x, y, Math.min(Math.min(-mouth, -sight), rim), seed);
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
            if (!slot.isActive())
                continue;
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + 18, y + 18, SLOT_BACK);
            graphics.outline(x, y, 18, 18, slot.index == AmalgamationOrganTile.FRAME || slot.index == AmalgamationOrganTile.JAR ? RULE_COLOR : CELL_LINE);
        }

        int x0 = leftPos + BARS_X0;
        int x1 = leftPos + BARS_X1;

        // The hymn, rose while it holds its note
        int hymnY = topPos + HYMN_Y;
        graphics.fill(x0, hymnY, x1, hymnY + 4, TRACK_COLOR);
        int played = Math.round((x1 - x0) * menu.hymn());
        if (played > 0)
            graphics.fill(x0, hymnY, x0 + played, hymnY + 4, menu.holding() ? LACK_COLOR : HYMN_COLOR);
        if (menu.holding())
        {
            int held = Math.round((x1 - x0) * menu.held());
            graphics.fill(x0, hymnY + 4, x0 + held, hymnY + 5, LACK_COLOR);
        }

        // The blood, a pip per draught, lit once drawn; a bottled blood's are half lit while they stand in the font
        int needed = draughtsNeeded();
        var tier = bloodTier();
        int blood = Math.min(needed, menu.draughts());
        int standing = tier == BloodTier.MAKER ? 0 : Math.min(needed, blood + menu.fontDraughts());
        int pipY = topPos + BLOOD_Y;
        for (int pip = 0; pip < needed; pip++)
        {
            int px = x0 + pip * 5;
            if (px + 3 > x1)
                break;
            int color = pip < blood ? pipColor(tier, false) : pip < standing ? pipColor(tier, true) : BLOOD_DIM;
            graphics.fill(px, pipY, px + 3, pipY + 4, color);
        }

        // The essence drawn from relays
        int essenceY = topPos + ESSENCE_Y;
        graphics.fill(x0, essenceY, x1, essenceY + 2, TRACK_COLOR);
        int essenceNeeded = menu.essenceNeeded();
        if (essenceNeeded > 0)
        {
            int filled = Math.round((x1 - x0) * Math.min(1F, menu.essence() / (float) essenceNeeded));
            if (filled > 0)
                graphics.fill(x0, essenceY, x0 + filled, essenceY + 2, essenceColor());
        }
    }

    /** The blood the making under way, or the one laid, is made with. */
    private BloodTier bloodTier()
    {
        return menu.playing() ? menu.playingBlood() : menu.fontBlood().tier();
    }

    private static int pipColor(BloodTier tier, boolean standing)
    {
        return switch (tier)
        {
            case MAKER -> BLOOD_COLOR;
            case QUICKENED -> standing ? QUICKENED_HELD : QUICKENED_COLOR;
            case ICHOR -> standing ? ICHOR_HELD : ICHOR_COLOR;
        };
    }

    private int draughtsNeeded()
    {
        if (menu.playing())
            return menu.draughtsNeeded();
        var design = menu.laidDesign();
        if (design != null)
            return MakingRules.blood(design);
        return lessonLaid() ? AbominationBalance.LESSON_DRAUGHTS : 0;
    }

    private boolean lessonLaid()
    {
        return menu.frame().isEmpty() && menu.refusals() == 0;
    }

    private int essenceColor()
    {
        var design = menu.laidDesign();
        var form = design == null ? FrameForm.FLESH : design.form();
        return switch (form)
        {
            case FLESH -> 0xFFC04050;
            case EARTH -> 0xFF5C9AD0;
            case METAL -> 0xFFF0A050;
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        graphics.text(font, font.plainSubstrByWidth(title.getString(), PANEL_W - 2 * PAD), PAD, TITLE_Y, KNOWN_COLOR, false);
        var ranks = Component.translatable(MODID + ".organ.ranks", menu.ranks());
        graphics.text(font, ranks, PANEL_W - PAD - font.width(ranks), TITLE_Y, MUTED_COLOR, false);
        if (!menu.frame().isEmpty() || menu.slots.get(AmalgamationOrganTile.FRAME).isActive())
            graphics.text(font, Component.translatable(MODID + ".organ.frame"), AmalgamationOrganMenu.FRAME_X + 22, AmalgamationOrganMenu.FRAME_Y + 5,
                    MUTED_COLOR, false);
        var jar = Component.translatable(MODID + ".organ.jar");
        graphics.text(font, jar, AmalgamationOrganMenu.JAR_X - 4 - font.width(jar), AmalgamationOrganMenu.JAR_Y + 5, MUTED_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        extractPreview(graphics, mouseX, mouseY);
        extractWhisper(graphics);

        if (!menu.getCarried().isEmpty())
            return;
        if (overBar(mouseX, mouseY, HYMN_Y, 5))
            graphics.setTooltipForNextFrame(font, Component.translatable(MODID + ".organ.hymn." + (menu.holding() ? "held" : "plays")), mouseX, mouseY);
        else if (overBar(mouseX, mouseY, BLOOD_Y, 4))
            graphics.setTooltipForNextFrame(font, bloodTier() == BloodTier.MAKER ? Component.translatable(MODID + ".organ.blood", menu.draughts(), draughtsNeeded())
                    : Component.translatable(MODID + ".organ.blood.font", Component.translatable(MODID + ".blood." + bloodTier().getSerializedName()), menu.draughts(),
                    draughtsNeeded(), menu.fontDraughts()), mouseX, mouseY);
        else if (overBar(mouseX, mouseY, ESSENCE_Y, 2))
            graphics.setTooltipForNextFrame(font, Component.translatable(MODID + ".organ.essence", menu.essence(), menu.essenceNeeded()), mouseX, mouseY);
        else if (calling.visible && calling.isHovered())
            graphics.setTooltipForNextFrame(font, Component.translatable(MODID + ".abomination.calling." + menu.calling().getSerializedName() + ".desc"),
                    mouseX, mouseY);
        else
            for (int index = 0; index < stopButtons.size(); index++)
                if (stopButtons.get(index).isHovered())
                    graphics.setTooltipForNextFrame(font, Component.translatable(MODID + ".organ.stop." + OrganStop.values()[index].name()
                            .toLowerCase(java.util.Locale.ROOT) + ".desc"), mouseX, mouseY);
    }

    private boolean overBar(int mouseX, int mouseY, int barY, int barH)
    {
        return mouseX >= leftPos + BARS_X0 && mouseX < leftPos + BARS_X1 && mouseY >= topPos + barY - 1 && mouseY < topPos + barY + barH + 1;
    }

    /** The making laid, standing in the right hole and turning to the cursor; the Shoulder Eye floats there for the first small making. */
    private void extractPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        int x0 = leftPos + SIGHT_X;
        int y0 = topPos + SIGHT_Y;
        var design = menu.laidDesign();
        if (design != null)
        {
            var body = preview(design);
            if (body != null)
            {
                int scale = switch (design.size())
                {
                    case SMALL -> 46;
                    case MEDIUM -> 32;
                    case LARGE -> 22;
                };
                InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, x0 + 4, y0 + 4, x0 + SIGHT_W - 4, y0 + SIGHT_H - 8, scale, 0.0625F, mouseX,
                        mouseY, body);
            }
            return;
        }
        if (lessonLaid() && menu.slots.stream().anyMatch(slot -> slot.index > 0 && slot.index < AmalgamationOrganTile.JAR && slot.hasItem()))
        {
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(x0 + (SIGHT_W - 48) / 2F, y0 + (SIGHT_H - 48) / 2F);
            pose.scale(3);
            graphics.item(new ItemStack(VoidHeartItems.SHOULDER_EYE), 0, 0);
            pose.popMatrix();
        }
    }

    private @Nullable Abomination preview(AbominationDesign design)
    {
        if (preview != null && previewDesign == design.pack() && previewSeed == design.seed())
            return preview;
        if (minecraft.level == null)
            return null;
        var body = Abomination.typeOf(design.size()).create(minecraft.level, EntitySpawnReason.LOAD);
        if (body == null)
            return null;
        // Its render state reads an id, which only joining a world would give it
        body.setId(-0x0A6A);
        body.form(design, null);
        preview = body;
        previewDesign = design.pack();
        previewSeed = design.seed();
        return body;
    }

    private void extractWhisper(GuiGraphicsExtractor graphics)
    {
        String key;
        int color = MUTED_COLOR;
        int refusals = menu.refusals();
        if (menu.playing())
        {
            key = menu.holding() ? "held" : menu.playingBlood() == BloodTier.MAKER ? "plays" : "plays_font";
            color = menu.holding() ? LACK_COLOR : ACTIVE_COLOR;
        }
        else if (refusals == 0)
        {
            key = menu.frame().isEmpty() ? "lesson" : "ready";
            color = ResearchScreen.FRONTIER_COLOR;
        }
        else
        {
            key = refusalKey(refusals);
            color = key.equals("no_frame") ? MUTED_COLOR : LACK_COLOR;
        }
        var text = Component.translatable(MODID + ".organ.whisper." + key);
        var line = font.plainSubstrByWidth(ResearchScreen.marked(text, color).getString(), PANEL_W - 2 * PAD);
        graphics.text(font, line, leftPos + (PANEL_W - font.width(line)) / 2, topPos + WHISPER_Y, color, false);
    }

    /** The first thing keeping the making from being played, in the order a maker would put them right. */
    private static String refusalKey(int refusals)
    {
        if ((refusals & AmalgamationOrganTile.REFUSE_NOT_RESEARCHED) != 0)
            return "not_researched";
        if ((refusals & AmalgamationOrganTile.REFUSE_NO_FONT) != 0)
            return "no_font";
        if ((refusals & AmalgamationOrganTile.REFUSE_NO_FRAME) != 0)
            return "no_frame";
        if ((refusals & AmalgamationOrganTile.REFUSE_STRAY_REAGENT) != 0)
            return "stray_reagent";
        if ((refusals & AmalgamationOrganTile.REFUSE_NO_JAR) != 0)
            return "no_jar";
        for (var refusal : MakingRules.Refusal.values())
            if ((refusals & 1 << refusal.ordinal()) != 0)
                return refusal.name().toLowerCase(java.util.Locale.ROOT);
        return "playing";
    }
}
