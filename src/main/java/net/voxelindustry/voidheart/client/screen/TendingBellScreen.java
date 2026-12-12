package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.CombatStance;
import net.voxelindustry.voidheart.common.content.abomination.MovementStance;
import net.voxelindustry.voidheart.common.content.abomination.bell.BellPayloads;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Tending Bell's ring, opened over the world at a creature its maker rang it at: the bell on a tablet at its hub, and around it two rings of plates,
 * dotted out in the stone's rule colour. The inner ring sets how the creature fights, the outer ring, turned a sixth so its plates fall between, where it
 * keeps; a guardian or labourer keeps to its chime, so its outer ring holds one plate that takes up its note instead. Each plate is a {@link ResearchButton},
 * its lamp lit on the stance the creature holds, and the one under the cursor tells what it does in the whisper at the foot of the screen. A name plate
 * under the rings names it. A click sends its pick at once and leaves the ring open; the number keys pick on the inner ring, with Shift on the outer.
 * Enter keeps the name written, as does closing the ring, and it closes on its own once the creature is gone or out of reach.
 * <p>
 * Per frame: six plates or four, two dotted rings of under four hundred dots, three tablets, an item, the field and a few lines of text.
 */
public class TendingBellScreen extends Screen
{
    /** The rings' radii when their plates stand clear there; longer labels push them out ({@link BellRingLayout#fit}). */
    private static final int   INNER_R     = 46;
    private static final int   OUTER_R     = 78;
    private static final int   PLATE_H     = 14;
    /** Room in a plate beside its label: its lamp on the left and a margin each side. */
    private static final int   PLATE_PAD   = 16;
    private static final int   PLATE_MIN_W = 56;
    private static final int   HUB         = 28;
    /** Pixels along a dotted ring between its dots, each a block of {@link MawFlesh#CELL} on its grid. */
    private static final int   DOT_EVERY   = 6;
    private static final int   NAME_W      = 132;
    private static final int   NAME_H      = 14;
    private static final int   NAME_GAP    = 10;
    private static final int   TITLE_GAP   = 8;
    private static final int   TITLE_PAD   = 4;
    /** Kept clear at the foot of the screen for the whisper, which is left out where the ring would cover it. */
    private static final int   WHISPER_ROOM = 20;
    /** How far past the outer ring a click still counts as on the ring rather than letting it go. */
    private static final int   CLICK_SLACK = 24;

    private static final int DIM_COLOR    = 0x60050308;
    private static final int DOT_COLOR    = 0xFF4A3860;
    private static final int FIELD_COLOR  = 0xFF0B0810;
    private static final int FIELD_BORDER = 0xFF4A3860;
    private static final int FIELD_LIVE   = 0xFF36C5B0;

    private final int          entity;
    private final boolean      keepsHome;
    private final String       given;
    private final ItemStack    bell = new ItemStack(AbominationContent.TENDING_BELL);
    private final List<Plate>  plates = new ArrayList<>();
    private CombatStance       combat;
    private MovementStance     movement;
    private EditBox            name;
    private boolean            noteTaken;
    /** Whether the player wrote in the name field, which alone sends a name. */
    private boolean            edited;
    private @Nullable String   sentName;
    private int                centerX;
    private int                centerY;
    private int                top;
    private int                bottom;
    private BellRingLayout     layout;

    /** A stance on the ring: which ring, and which of its stances, the outer ring of a creature that keeps home holding only its note. */
    private record Pick(boolean outer, int index)
    {
    }

    private record Plate(Pick pick, ResearchButton button)
    {
    }

    public TendingBellScreen(BellPayloads.Open open)
    {
        super(Component.translatable(MODID + ".bell.ring.title"));
        this.entity = open.entity();
        this.keepsHome = open.keepsHome();
        this.given = open.name();
        this.combat = open.combat();
        this.movement = open.movement();
    }

    public static void receive(BellPayloads.Open open)
    {
        Minecraft.getInstance().gui.setScreen(new TendingBellScreen(open));
    }

    // Layout

    private int count(boolean outer)
    {
        return !outer ? CombatStance.values().length : keepsHome ? 1 : MovementStance.values().length;
    }

    private int[] plateCenter(Pick pick)
    {
        var offset = layout.offset(pick.outer(), pick.index());
        return new int[] { centerX + offset[0], centerY + offset[1] };
    }

    /** The width every plate of a ring shares: its longest label's, plus its lamp and margins. */
    private int plateWidth(boolean outer)
    {
        int widest = 0;
        for (int index = 0; index < count(outer); index++)
            widest = Math.max(widest, font.width(label(new Pick(outer, index))));
        return Math.max(PLATE_MIN_W, widest + PLATE_PAD);
    }

    @Override
    protected void init()
    {
        centerX = width / 2;
        layout = BellRingLayout.fit(count(false), plateWidth(false), count(true), plateWidth(true), PLATE_H, HUB, INNER_R, OUTER_R);
        int above = layout.above();
        int below = layout.below();
        int titleRoom = TITLE_GAP + font.lineHeight + TITLE_PAD * 2;
        int nameRoom = NAME_GAP + NAME_H;
        int block = titleRoom + above + below + nameRoom;
        top = Math.max(2, (height - WHISPER_ROOM - block) / 2);
        centerY = top + titleRoom + above;
        bottom = centerY + below;

        plates.clear();
        for (boolean outer : new boolean[] { false, true })
        {
            for (int index = 0; index < count(outer); index++)
            {
                var pick = new Pick(outer, index);
                var box = layout.box(outer, index);
                var button = addRenderableWidget(new ResearchButton(centerX + box[0], centerY + box[1], box[2] - box[0], box[3] - box[1], true,
                        pressed -> choose(pick)));
                button.toggle = true;
                button.setMessage(label(pick));
                plates.add(new Plate(pick, button));
            }
        }
        refreshPlates();

        var typed = name != null ? name.getValue() : given;
        int nameTop = bottom + NAME_GAP;
        name = addRenderableWidget(new EditBox(font, centerX - NAME_W / 2 + 4, nameTop + (NAME_H - font.lineHeight) / 2 + 1, NAME_W - 8, font.lineHeight,
                Component.translatable(MODID + ".bell.ring.name")));
        name.setBordered(false);
        name.setMaxLength(AbominationRoster.NAME_LENGTH);
        name.setTextColor(ResearchScreen.TEXT_COLOR);
        name.setHint(Component.translatable(MODID + ".bell.ring.name").withColor(ResearchScreen.MUTED_COLOR));
        name.setValue(typed);
        // Set after the value, so only a name the player wrote is sent: a longer one the field cut short stays as it was
        name.setResponder(value -> edited = true);
    }

    private void refreshPlates()
    {
        for (var plate : plates)
            plate.button().selected = current(plate.pick());
    }

    private @Nullable Abomination body()
    {
        return minecraft.level != null && minecraft.level.getEntity(entity) instanceof Abomination body && body.isAlive() ? body : null;
    }

    @Override
    public void tick()
    {
        var body = body();
        // A block short of the server's reach, so the name sent on closing still lands
        if (body == null || minecraft.player == null || body.distanceTo(minecraft.player) > AbominationBalance.TEND_REACH - 1)
            onClose();
    }

    // Picking

    private void choose(Pick pick)
    {
        if (!pick.outer())
        {
            combat = CombatStance.values()[pick.index()];
            ClientPlayNetworking.send(BellPayloads.Tend.combat(entity, combat));
        }
        else if (!keepsHome)
        {
            movement = MovementStance.values()[pick.index()];
            ClientPlayNetworking.send(BellPayloads.Tend.movement(entity, movement));
        }
        else if (!noteTaken)
        {
            noteTaken = true;
            ClientPlayNetworking.send(BellPayloads.Tend.note(entity));
        }
        refreshPlates();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (super.mouseClicked(event, doubleClick))
            return true;
        // A click well off the rings and the name plate lets the ring go
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && !nameBounds().contains(event.x(), event.y())
            && Math.hypot(event.x() - centerX, event.y() - centerY) > layout.outer() + CLICK_SLACK)
            onClose();
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        int key = event.key();
        if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) && name.isFocused())
        {
            sendName();
            name.setFocused(false);
            setFocused(null);
            return true;
        }
        // While the name is written every key types, the inventory key too
        if (key != InputConstants.KEY_ESCAPE && name.isFocused())
            return name.keyPressed(event) || name.canConsumeInput();
        // Read from the keys held as well as the event's modifiers, which input sent by game tests leaves out
        boolean outer = event.hasShiftDown() || minecraft.hasShiftDown();
        if (key >= InputConstants.KEY_1 && key < InputConstants.KEY_1 + count(outer))
        {
            choose(new Pick(outer, key - InputConstants.KEY_1));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            return true;
        }
        return super.keyPressed(event);
    }

    /** The name the creature bears as far as this ring knows: the last one sent, else the one it opened with. */
    private String sent()
    {
        return sentName != null ? sentName : given;
    }

    /** Sends the name written, if it differs from the one the creature bears; an empty one takes its name away. */
    private void sendName()
    {
        var value = AbominationRoster.cleanName(name.getValue());
        if (!edited || value.equals(sent()))
            return;
        sentName = value;
        ClientPlayNetworking.send(BellPayloads.Tend.name(entity, value));
    }

    @Override
    public void removed()
    {
        if (body() != null)
            sendName();
        super.removed();
    }

    private Bounds nameBounds()
    {
        return new Bounds(centerX - NAME_W / 2, bottom + NAME_GAP, NAME_W, NAME_H);
    }

    // Drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        // Only dimmed, so the creature stays in sight behind its ring
        graphics.fill(0, 0, width, height, DIM_COLOR);
        dottedRing(graphics, layout.inner());
        dottedRing(graphics, layout.outer());
        ResearchScreen.tablet(graphics, new Bounds(centerX - HUB / 2, centerY - HUB / 2, HUB, HUB));
        graphics.item(bell, centerX - 8, centerY - 8);

        var body = body();
        var title = body == null ? this.title : body.getDisplayName();
        int titleW = font.width(title) + TITLE_PAD * 2;
        int titleH = font.lineHeight + TITLE_PAD * 2;
        ResearchScreen.tablet(graphics, new Bounds(centerX - titleW / 2, top, titleW, titleH));
        graphics.centeredText(font, title, centerX, top + TITLE_PAD + 1, ResearchScreen.TEXT_COLOR);

        var plate = nameBounds();
        graphics.fill(plate.x(), plate.y(), plate.x() + plate.width(), plate.y() + plate.height(), FIELD_COLOR);
        graphics.outline(plate.x(), plate.y(), plate.width(), plate.height(), name.isFocused() ? FIELD_LIVE : FIELD_BORDER);
    }

    /** A ring of dots in the plates' rim colour through its plates' middles, each a block snapped to the two-unit grid, which the plates are laid over. */
    private void dottedRing(GuiGraphicsExtractor graphics, int radius)
    {
        int cell = MawFlesh.CELL;
        int dots = (int) Math.round(Math.PI * 2 * radius / DOT_EVERY);
        for (int dot = 0; dot < dots; dot++)
        {
            double angle = Math.PI * 2 * dot / dots;
            int x = centerX + Math.floorDiv((int) Math.round(Math.sin(angle) * radius), cell) * cell;
            int y = centerY + Math.floorDiv((int) Math.round(-Math.cos(angle) * radius), cell) * cell;
            graphics.fill(x, y, x + cell, y + cell, DOT_COLOR);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (bottom + NAME_GAP + NAME_H + WHISPER_ROOM > height)
            return;
        // The whisper tells what the plate under the cursor does, and how the ring is worked otherwise
        var hovered = plates.stream().filter(plate -> plate.button().isHovered()).findFirst();
        var whisper = hovered.map(plate -> description(plate.pick())).orElseGet(() -> Component.translatable(MODID + (keepsHome ? ".bell.ring.whisper.home" : ".bell.ring.whisper")));
        ResearchScreen.whisper(graphics, font, whisper, hovered.isPresent() ? ResearchScreen.TEXT_COLOR : ResearchScreen.MUTED_COLOR, centerX, height);
    }

    private boolean current(Pick pick)
    {
        if (!pick.outer())
            return combat.ordinal() == pick.index();
        return keepsHome ? noteTaken : movement.ordinal() == pick.index();
    }

    private Component label(Pick pick)
    {
        if (!pick.outer())
            return Component.translatable(MODID + ".abomination.combat." + CombatStance.values()[pick.index()].getSerializedName());
        if (keepsHome)
            return Component.translatable(MODID + ".bell.ring.note");
        return Component.translatable(MODID + ".bell.ring.movement." + MovementStance.values()[pick.index()].getSerializedName());
    }

    private Component description(Pick pick)
    {
        if (!pick.outer())
        {
            var key = MODID + ".abomination.combat." + CombatStance.values()[pick.index()].getSerializedName();
            return Component.translatable(MODID + ".bell.combat", Component.translatable(key), Component.translatable(key + ".desc"));
        }
        if (keepsHome)
            return Component.translatable(MODID + ".bell.ring.note.desc");
        return Component.translatable(MODID + ".abomination.movement." + MovementStance.values()[pick.index()].getSerializedName());
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    /** Where a plate's middle is, in GUI units, for game tests to click: the inner ring's stances, or the outer ring's. */
    public int[] sectorCenter(boolean outer, int index)
    {
        return plateCenter(new Pick(outer, index));
    }

    public int[] nameCenter()
    {
        var plate = nameBounds();
        return new int[] { plate.x() + plate.width() / 2, plate.y() + plate.height() / 2 };
    }
}
