package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.ChatFormatting;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationLegacy;
import net.voxelindustry.voidheart.common.content.abomination.AbominationMemoir;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameItem;
import net.voxelindustry.voidheart.common.content.abomination.graven.GravenHide;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.rune.mark.BodyMarks;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.abomination.RosterPlace;
import net.voxelindustry.voidheart.common.content.abomination.ReagentItem;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.KeptPayloads;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreWriting;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;
import static net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu.FRAME_X;
import static net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu.FRAME_Y;
import static net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu.JAR_X;
import static net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu.REAGENT_X;
import static net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu.REAGENT_Y;
import static net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu.SLOT;

/**
 * The Amalgamation Organ over the player's inventory, in a slab of the knowledge repository's voidstone. A torn mouth on the left takes the making in
 * the order it is laid, frame, parts, jar, each label lit teal while it is the next to lay and rose while it keeps the making from playing; on the right
 * a second hole shows the body it would be, turning to follow the cursor. Under them the stops, then what the making takes: blood, essence and the
 * hymn's length, known before it plays. One line says what keeps it from playing, and every refusal is listed over Play. The Kept plate lays a tablet
 * over both holes listing the viewer's creatures by size and then their watch, three rows at a time under the wheel, as their roster last saw them when the screen opened. Each creature's row has a Release plate,
 * which asks again in rose before it ends the creature for good, wherever it is, and a Rename plate, which turns its name into a field that Enter keeps
 * and Escape lets go. Hovered, a row's tooltip shows the creature's body as last seen, with its jar beside it while it rests in one. The Legacy plate
 * lays the same tablet listing the viewer's lost creatures, newest first, with how long each lived and what it died of; a row's Recreate plate lays its
 * making in the organ again from what the viewer carries, and shows whatever is still lacking faintly in its slot. Pressed anywhere else, a row opens the
 * creature's life over the whole panel: its body and kind over a line running down from its making to its death, each moment with how old it was and what
 * it made of it, under the wheel or the arrow keys.
 * <p>
 * Per frame: one blit for the baked slab, the slot plates, three bars and two rows of pips, a few plates and lines of text, and the preview.
 */
public class AmalgamationOrganScreen extends AbstractContainerScreen<AmalgamationOrganMenu>
{
    private static final int PANEL_W      = 248;
    private static final int PANEL_H      = 232;
    private static final int PAD          = 8;
    private static final int TITLE_Y      = 8;
    private static final int TEAR         = 3;
    private static final int MOUTH_X      = 8;
    private static final int MOUTH_Y      = 20;
    private static final int MOUTH_W      = 144;
    private static final int MOUTH_H      = 78;
    private static final int STEP_LABEL_Y = 27;
    private static final int SIGHT_X      = 156;
    private static final int SIGHT_Y      = 20;
    private static final int SIGHT_W      = 84;
    private static final int SIGHT_H      = 78;
    private static final int STOPS_Y      = 102;
    private static final int STOP_GAP     = 4;
    private static final int STOP_W       = (PANEL_W - 2 * PAD - 3 * STOP_GAP) / 4;
    private static final int STOP_H       = 14;
    private static final int COST_LABEL_Y = 120;
    private static final int COST_BAR_Y   = 131;
    private static final int COST_BAR_H   = 4;
    private static final int BLOOD_X      = PAD;
    private static final int BLOOD_W      = 56;
    private static final int ESSENCE_X    = BLOOD_X + BLOOD_W + 4;
    private static final int ESSENCE_W    = 66;
    private static final int HYMN_X       = ESSENCE_X + ESSENCE_W + 4;
    private static final int HYMN_W       = 46;
    private static final int PIP_PITCH    = 5;
    private static final int PLAY_W       = 52;
    private static final int PLAY_H       = 16;
    private static final int PLAY_X       = PANEL_W - PAD - PLAY_W;
    private static final int PLAY_Y       = 119;
    private static final int RECAST_W     = 34;
    private static final int RECAST_H     = 12;
    private static final int CALLING_W    = 70;
    private static final int CALLING_H    = 12;
    private static final int SHAPE_W      = 40;
    private static final int SHAPE_H      = 12;
    private static final int WHISPER_Y    = 140;
    private static final int KEPT_W       = 34;
    private static final int KEPT_H       = 12;
    private static final int KEPT_X       = PANEL_W - PAD - KEPT_W;
    private static final int KEPT_Y       = 5;
    private static final int HELP_W       = 12;
    private static final int LEGACY_W     = 42;
    private static final int LEGACY_X     = KEPT_X - 4 - LEGACY_W;
    private static final int HELP_X       = LEGACY_X - 4 - HELP_W;
    private static final int RANKS_X      = FRAME_X;
    private static final int RANKS_Y      = FRAME_Y + SLOT + 2;
    private static final int RANK_W       = 3;
    private static final int RANK_H       = 7;
    private static final int RANK_PITCH   = 5;
    private static final int WEIGHT_X     = REAGENT_X;
    private static final int WEIGHT_W     = 3;
    private static final int WEIGHT_H     = 4;
    private static final int WEIGHT_PITCH = 4;
    private static final int ROSTER_X     = MOUTH_X;
    private static final int ROSTER_Y     = MOUTH_Y;
    private static final int ROSTER_W     = SIGHT_X + SIGHT_W - MOUTH_X;
    private static final int ROSTER_SHOWN = 3;
    private static final int ROSTER_ROW   = MOUTH_H / ROSTER_SHOWN;
    private static final int ROSTER_PAD   = 7;
    private static final int NAME_DY      = 5;
    private static final int STATUS_DY    = 15;
    private static final int PIP_W        = 3;
    private static final int SCROLL_W     = 2;
    private static final int SCROLL_PAD   = 4;
    private static final int RELEASE_W    = 44;
    private static final int CANCEL_W     = 36;
    private static final int RENAME_W     = 30;
    private static final int RELEASE_H    = 12;
    private static final int RECREATE_W   = 52;
    private static final int WRITE_W      = 32;
    /** The life of a lost creature, over the holes and the inventory alike. */
    private static final int LIFE_X       = MOUTH_X;
    private static final int LIFE_Y       = MOUTH_Y;
    private static final int LIFE_W       = ROSTER_W;
    private static final int LIFE_H       = PANEL_H - PAD - LIFE_Y;
    private static final int LIFE_HEAD    = 46;
    private static final int LIFE_BODY_W  = 48;
    private static final int LIFE_RAIL_X  = 12;
    private static final int LIFE_TEXT_X  = 22;
    private static final int LIFE_RIGHT   = 10;
    private static final int LIFE_PAD     = 6;
    private static final int LIFE_GAP     = 7;
    private static final int LIFE_AGE_GAP = 6;
    private static final int LIFE_STEP    = 18;
    private static final int NODE         = 5;
    private static final int BACK_W       = 34;
    private static final int ROW_LIT      = 0x3036C5B0;
    /** Laid over an item still lacking, so it shows faintly in its slot. */
    private static final int LACKING_VEIL = 0x900B0810;
    /** From this wound stage on, a creature's hide is told in rose. */
    private static final int GRAVE_WOUND = 2;
    private static final long BREAK_ARMED_MILLIS = 3000;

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
    private static final int FIELD_COLOR   = 0xFF0B0810;
    private static final int FIELD_BORDER  = 0xFF36C5B0;
    private static final int MOUTH_RGB     = 0x4A2A3E;
    private static final int SIGHT_RGB     = 0x5A1E2A;

    private static final int FRAME_REFUSALS   = AmalgamationOrganTile.REFUSE_NOT_RESEARCHED | bit(Refusal.TOO_FEW_RANKS) | bit(Refusal.PLACE_TAKEN);
    private static final int PARTS_REFUSALS   = AmalgamationOrganTile.REFUSE_STRAY_REAGENT | bit(Refusal.TOO_MANY_PARTS) | bit(Refusal.OVER_BUDGET)
                                                | bit(Refusal.UNKNOWN_PART) | bit(Refusal.ONE_MOUTH) | bit(Refusal.UNFIT_GRAFT);
    private static final int BLOOD_REFUSALS   = bit(Refusal.MAKER_BLOOD_SMALL_ONLY) | bit(Refusal.SHORT_OF_BLOOD);
    private static final int CALLING_REFUSALS = bit(Refusal.NO_SADDLE) | bit(Refusal.TOO_SMALL_TO_RIDE) | bit(Refusal.SADDLE_UNRIDDEN)
                                                | bit(Refusal.UPRIGHT_UNRIDDEN);
    private static final int SHAPE_REFUSALS   = AmalgamationOrganTile.REFUSE_UNKNOWN_SHAPE | bit(Refusal.UPRIGHT_UNRIDDEN);

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/amalgamation_organ_panel");

    private final List<ResearchButton> stopButtons = new ArrayList<>();
    private ResearchButton play;
    private ResearchButton recast;
    private ResearchButton calling;
    private ResearchButton shape;
    private ResearchButton kept;
    private ResearchButton legacy;
    private ResearchButton help;
    private long           breakArmedUntil;
    private final EnumMap<RosterPlace, ResearchButton> releases = new EnumMap<>(RosterPlace.class);
    private final EnumMap<RosterPlace, ResearchButton> confirms = new EnumMap<>(RosterPlace.class);
    private final EnumMap<RosterPlace, ResearchButton> cancels  = new EnumMap<>(RosterPlace.class);
    /** The row whose release waits on its confirmation, if any. */
    private @Nullable RosterPlace releaseArmed;
    private final EnumMap<RosterPlace, ResearchButton> renames     = new EnumMap<>(RosterPlace.class);
    private final EnumMap<RosterPlace, ResearchButton> nameSaves   = new EnumMap<>(RosterPlace.class);
    private final EnumMap<RosterPlace, ResearchButton> nameCancels = new EnumMap<>(RosterPlace.class);
    /** The row whose name is being written, if any, in the one field the rows share. */
    private @Nullable RosterPlace renaming;
    private EditBox             nameField;
    /** The first roster row in sight, as there are more places than rows once the watch opens. */
    private int                 rosterTop;
    /** One per row in sight of the Legacy list. */
    private final List<ResearchButton> recreates = new ArrayList<>();
    /** The plates writing a creature out as a soldier's score, on the rows of both lists. */
    private final EnumMap<RosterPlace, ResearchButton> keptWrites = new EnumMap<>(RosterPlace.class);
    private final List<ResearchButton> lostWrites = new ArrayList<>();
    private int                 legacyTop;
    /** The rows of the Legacy list themselves, pressed to read a life; the list draws them. */
    private final List<Button>  lives = new ArrayList<>();
    private ResearchButton      back;
    /** The lost creature whose life is read, its moments laid out for this width, and how far down they are read. */
    private AbominationLegacy.@Nullable Entry reading;
    private List<Step>          steps = List.of();
    private int                 lifeTop;

    /** A moment of a life laid out: its lines, and where it starts and how tall it is down the line. */
    private record Step(AbominationMemoir.Moment moment, @Nullable Component age, List<FormattedCharSequence> title, List<FormattedCharSequence> words, int top,
                        int height)
    {
    }

    /** The lost creature whose making was last laid again, whose lacking items show in their slots. */
    private @Nullable AbominationDesign recreating;
    private final Map<AbominationPart, ItemStack> reagents = new HashMap<>();

    private @Nullable Abomination preview;
    private final Map<Long, Abomination> keptBodies = new HashMap<>();
    private int                   previewDesign = -1;
    private long                  previewParts;
    private long                  previewSeed   = -1;

    public AmalgamationOrganScreen(AmalgamationOrganMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
        inventoryLabelY = -1000;
    }

    private static int bit(Refusal refusal)
    {
        return 1 << refusal.ordinal();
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
            var button = addRenderableWidget(new ResearchButton(leftPos + PAD + index * (STOP_W + STOP_GAP), topPos + STOPS_Y, STOP_W, STOP_H, true,
                    pressed -> press(id)));
            button.toggle = true;
            button.setMessage(Component.translatable(MODID + ".organ.stop." + stops[index].name().toLowerCase(Locale.ROOT)));
            stopButtons.add(button);
        }
        play = addRenderableWidget(new ResearchButton(leftPos + PLAY_X, topPos + PLAY_Y, PLAY_W, PLAY_H, pressed -> pressPlay()));
        play.setMessage(Component.translatable(MODID + ".organ.play"));
        recast = addRenderableWidget(new ResearchButton(leftPos + SIGHT_X + SIGHT_W - RECAST_W - 4, topPos + SIGHT_Y + SIGHT_H - RECAST_H - 4, RECAST_W,
                RECAST_H, true, pressed -> press(AmalgamationOrganTile.BUTTON_RECAST)));
        recast.setMessage(Component.translatable(MODID + ".organ.recast"));
        calling = addRenderableWidget(new ResearchButton(leftPos + SIGHT_X + 4, topPos + SIGHT_Y + 4, CALLING_W, CALLING_H, true,
                pressed -> press(AmalgamationOrganTile.BUTTON_CALLING)));
        calling.cycles = true;
        shape = addRenderableWidget(new ResearchButton(leftPos + SIGHT_X + 4, topPos + SIGHT_Y + SIGHT_H - SHAPE_H - 4, SHAPE_W, SHAPE_H, true,
                pressed -> press(AmalgamationOrganTile.BUTTON_SHAPE)));
        kept = addRenderableWidget(new ResearchButton(leftPos + KEPT_X, topPos + KEPT_Y, KEPT_W, KEPT_H, true,
                pressed -> turnTo(AmalgamationOrganMenu.Page.KEPT)));
        kept.setMessage(Component.translatable(MODID + ".organ.kept"));
        legacy = addRenderableWidget(new ResearchButton(leftPos + LEGACY_X, topPos + KEPT_Y, LEGACY_W, KEPT_H, true,
                pressed -> turnTo(AmalgamationOrganMenu.Page.LEGACY)));
        legacy.setMessage(Component.translatable(MODID + ".organ.legacy"));
        recreates.clear();
        lostWrites.clear();
        for (int row = 0; row < ROSTER_SHOWN; row++)
        {
            int shown = row;
            var recreate = addRenderableWidget(new ResearchButton(leftPos + ROSTER_X + ROSTER_W - ROSTER_PAD - RECREATE_W,
                    topPos + ROSTER_Y + row * ROSTER_ROW + NAME_DY - 3, RECREATE_W, RELEASE_H, true, pressed -> recreate(shown)));
            recreate.setMessage(Component.translatable(MODID + ".organ.legacy.recreate"));
            recreates.add(recreate);
            var write = addRenderableWidget(new ResearchButton(recreate.getX() - 4 - WRITE_W, recreate.getY(), WRITE_W, RELEASE_H, true, pressed -> write(shown)));
            write.setMessage(Component.translatable(MODID + ".organ.write"));
            lostWrites.add(write);
        }
        // After the plates on them, which take the clicks on them first
        lives.clear();
        for (int row = 0; row < ROSTER_SHOWN; row++)
        {
            int shown = row;
            lives.add(addRenderableWidget(new RowButton(leftPos + ROSTER_X, topPos + ROSTER_Y + row * ROSTER_ROW, ROSTER_W, ROSTER_ROW,
                    List.of(recreates.get(row), lostWrites.get(row)),
                    pressed -> read(shown))));
        }
        back = addRenderableWidget(new ResearchButton(leftPos + LIFE_X + LIFE_W - LIFE_PAD - BACK_W, topPos + LIFE_Y + LIFE_PAD, BACK_W, KEPT_H, true,
                pressed -> turnTo(AmalgamationOrganMenu.Page.LEGACY)));
        back.setMessage(Component.translatable(MODID + ".organ.legacy.back"));
        if (reading != null)
            layLife();
        help = addRenderableWidget(new ResearchButton(leftPos + HELP_X, topPos + KEPT_Y, HELP_W, KEPT_H, true,
                pressed -> ResearchScreen.read(BuiltInRegistries.ITEM.getKey(AbominationContent.AMALGAMATION_ORGAN.asItem()))));
        help.setMessage(Component.literal("?"));

        for (var place : RosterPlace.values())
        {
            int right = leftPos + ROSTER_X + ROSTER_W - ROSTER_PAD;
            // Level with the name of whichever row it is laid on, see layRoster
            int y = topPos + ROSTER_Y + NAME_DY - 3;
            var release = addRenderableWidget(new ResearchButton(right - RELEASE_W, y, RELEASE_W, RELEASE_H, true, pressed -> releaseArmed = place));
            release.setMessage(Component.translatable(MODID + ".organ.release"));
            releases.put(place, release);
            var confirm = addRenderableWidget(new ResearchButton(right - RELEASE_W, y, RELEASE_W, RELEASE_H, pressed -> release(place)));
            confirm.warning = true;
            confirm.setMessage(Component.translatable(MODID + ".organ.release.confirm"));
            confirms.put(place, confirm);
            var cancel = addRenderableWidget(new ResearchButton(right - RELEASE_W - 4 - CANCEL_W, y, CANCEL_W, RELEASE_H, true, pressed -> releaseArmed = null));
            cancel.setMessage(Component.translatable(MODID + ".organ.release.cancel"));
            cancels.put(place, cancel);

            var rename = addRenderableWidget(new ResearchButton(right - RELEASE_W - 4 - RENAME_W, y, RENAME_W, RELEASE_H, true, pressed -> rename(place)));
            rename.setMessage(Component.translatable(MODID + ".organ.rename"));
            renames.put(place, rename);
            var write = addRenderableWidget(new ResearchButton(rename.getX() - 4 - WRITE_W, y, WRITE_W, RELEASE_H, true,
                    pressed -> press(AmalgamationOrganTile.BUTTON_WRITE + place.ordinal())));
            write.setMessage(Component.translatable(MODID + ".organ.write"));
            keptWrites.put(place, write);
            var save = addRenderableWidget(new ResearchButton(right - RELEASE_W, y, RELEASE_W, RELEASE_H, pressed -> saveName()));
            save.setMessage(Component.translatable(MODID + ".organ.rename.save"));
            nameSaves.put(place, save);
            var keepName = addRenderableWidget(new ResearchButton(right - RELEASE_W - 4 - CANCEL_W, y, CANCEL_W, RELEASE_H, true, pressed -> stopRenaming()));
            keepName.setMessage(Component.translatable(MODID + ".organ.rename.cancel"));
            nameCancels.put(place, keepName);
        }
        var typed = nameField != null ? nameField.getValue() : "";
        nameField = addRenderableWidget(new EditBox(font, 0, 0, 10, font.lineHeight, Component.translatable(MODID + ".organ.rename")));
        nameField.setBordered(false);
        nameField.setMaxLength(AbominationRoster.NAME_LENGTH);
        nameField.setTextColor(TEXT_COLOR);
        nameField.setHint(Component.translatable(MODID + ".organ.rename.hint").withColor(MUTED_COLOR));
        nameField.setValue(typed);
        // Every place's plates start on the first row, and would show there until the next tick
        layRoster();
        if (renaming != null)
            placeNameField(renaming);
        else
            nameField.visible = false;
    }

    /** Shows a list over the organ's slots, or the slots again if it is the one shown. */
    private void turnTo(AmalgamationOrganMenu.Page page)
    {
        menu.setPage(menu.getPage() == page ? AmalgamationOrganMenu.Page.MAKING : page);
        layRoster();
    }

    /** Opens the life of the creature on this row of the Legacy list, from its making. */
    private void read(int row)
    {
        var entry = legacyRow(row);
        if (entry == null || !menu.getCarried().isEmpty())
            return;
        reading = entry;
        lifeTop = 0;
        layLife();
        setFocused(null);
        turnTo(AmalgamationOrganMenu.Page.LIFE);
    }

    private void layLife()
    {
        int room = LIFE_W - LIFE_TEXT_X - LIFE_RIGHT;
        var laid = new ArrayList<Step>();
        int top = LIFE_PAD;
        for (var told : AbominationMemoir.of(reading))
        {
            var age = told.age().map(AbominationLegacy::lifespan).orElse(null);
            var title = font.split(told.title(), room - (age == null ? 0 : font.width(age) + LIFE_AGE_GAP));
            var words = font.split(told.words(), room);
            int height = (title.size() + words.size()) * (font.lineHeight + 1);
            laid.add(new Step(told.moment(), age, title, words, top, height));
            top += height + LIFE_GAP;
        }
        steps = laid;
        scrollLife(0);
    }

    private int lifeHeight()
    {
        return steps.isEmpty() ? 0 : steps.getLast().top() + steps.getLast().height() + LIFE_PAD;
    }

    private void scrollLife(int by)
    {
        lifeTop = Math.clamp(lifeTop + by, 0, Math.max(0, lifeHeight() - (LIFE_H - LIFE_HEAD)));
    }

    /** The lost creature whose life is shown, for tests. */
    public @Nullable UUID readBody()
    {
        return menu.lifeShown() && reading != null ? reading.body() : null;
    }

    /** Whether a life longer than the panel is read down to its end, for tests. */
    public boolean readToEnd()
    {
        return lifeTop > 0 && lifeTop == lifeHeight() - (LIFE_H - LIFE_HEAD);
    }

    /** Asks for the making of the creature on this row of the Legacy list, and turns back to the slots it is laid in. */
    private void recreate(int row)
    {
        var entry = legacyRow(row);
        if (entry == null)
            return;
        ClientPlayNetworking.send(new KeptPayloads.Recreate(entry.body()));
        recreating = entry.design();
        turnTo(AmalgamationOrganMenu.Page.MAKING);
    }

    /** Asks for the creature on this row of the Legacy list written out as a score. */
    private void write(int row)
    {
        var entry = legacyRow(row);
        if (entry != null)
            ClientPlayNetworking.send(new KeptPayloads.Write(entry.body()));
    }

    private boolean hasLeather()
    {
        return minecraft.player != null && ScoreWriting.hasLeather(minecraft.player);
    }

    /** Turns a row's name into a field holding it, ready to write over. */
    private void rename(RosterPlace place)
    {
        releaseArmed = null;
        renaming = place;
        nameField.setValue(keptLine(place).flatMap(AbominationRoster.Kept::seen).flatMap(AbominationRoster.Sighting::name).orElse(""));
        nameField.moveCursorToEnd(false);
        placeNameField(place);
    }

    private void placeNameField(RosterPlace place)
    {
        int left = leftPos + ROSTER_X + ROSTER_PAD + PIP_W + 4;
        int right = leftPos + ROSTER_X + ROSTER_W - ROSTER_PAD - RELEASE_W - CANCEL_W - 12;
        nameField.setX(left + 3);
        nameField.setY(topPos + ROSTER_Y + rowOf(place) * ROSTER_ROW + NAME_DY);
        nameField.setWidth(right - left - 6);
        nameField.visible = true;
        setFocused(nameField);
        nameField.setFocused(true);
    }

    /** Sends the name written, an empty one taking the creature's name away, and shows it on the row at once. */
    private void saveName()
    {
        if (renaming == null)
            return;
        var name = nameField.getValue();
        ClientPlayNetworking.send(new KeptPayloads.Rename(renaming, name));
        menu.renameKept(renaming, name);
        stopRenaming();
    }

    private void stopRenaming()
    {
        renaming = null;
        nameField.setFocused(false);
        nameField.visible = false;
        setFocused(null);
    }

    /** Ends the creature in this place for good, its line dropped from the roster at once. */
    private void release(RosterPlace place)
    {
        releaseArmed = null;
        press(AmalgamationOrganTile.BUTTON_DISMISS + place.ordinal());
        menu.forgetKept(place);
        // A place held past the viewer's research leaves the list with its creature, so the rows in sight may have to move up before they are next read
        layRoster();
    }

    private void press(int id)
    {
        if (minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /** Plays the hymn, or while it plays breaks it off, but only at a second press within a few seconds of the first. */
    private void pressPlay()
    {
        if (!menu.playing())
            press(AmalgamationOrganTile.BUTTON_PLAY);
        else if (breakArmed())
        {
            breakArmedUntil = 0;
            press(AmalgamationOrganTile.BUTTON_BREAK);
        }
        else
            breakArmedUntil = Util.getMillis() + BREAK_ARMED_MILLIS;
    }

    private boolean breakArmed()
    {
        return Util.getMillis() < breakArmedUntil;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        // A name being written keeps every key, so the inventory key types rather than closing the screen
        if (renaming != null)
        {
            switch (event.key())
            {
                case InputConstants.KEY_ESCAPE -> stopRenaming();
                case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> saveName();
                default ->
                {
                    nameField.setFocused(true);
                    nameField.keyPressed(event);
                }
            }
            return true;
        }
        if (menu.lifeShown())
        {
            if (event.key() == InputConstants.KEY_ESCAPE)
            {
                turnTo(AmalgamationOrganMenu.Page.LEGACY);
                return true;
            }
            if (event.isUp() || event.isDown())
            {
                scrollLife(event.isUp() ? -LIFE_STEP : LIFE_STEP);
                return true;
            }
            // The Play plate is out of sight, so Enter must not reach it
            return super.keyPressed(event);
        }
        if ((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) && !menu.playing() && play.active
            // A lost creature's row reached by the keyboard opens on it instead
            && !(getFocused() instanceof RowButton))
        {
            press(AmalgamationOrganTile.BUTTON_PLAY);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        if (renaming == null)
            return super.charTyped(event);
        nameField.setFocused(true);
        return nameField.charTyped(event);
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        preview = null;
        keptBodies.clear();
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
        play.warning = !idle;
        if (idle)
        {
            breakArmedUntil = 0;
            play.active = menu.refusals() == 0;
            play.setMessage(Component.translatable(MODID + (menu.writing() ? ".organ.write" : ".organ.play")));
        }
        else
        {
            play.active = menu.viewerMakes();
            play.setMessage(Component.translatable(MODID + ".organ.break" + (breakArmed() ? ".confirm" : "")));
        }
        if (!idle)
            recreating = null;
        boolean sight = menu.makingShown() && menu.laidDesign() != null;
        recast.active = idle;
        recast.visible = sight;
        calling.active = idle;
        calling.visible = sight;
        shape.active = idle;
        // Kept in sight on an upright body whoever looks, so one who can't play it can still turn it back
        shape.visible = sight && (menu.viewerStandsBodies() || menu.shape() == BodyShape.BIPED);
        kept.selected = menu.rosterShown();
        legacy.selected = menu.legacyShown() || menu.lifeShown();
        // One grown back while its life is read has more of it to live
        if (menu.lifeShown() && (reading == null || menu.getLegacy().stream().noneMatch(entry -> entry.body().equals(reading.body()))))
            turnTo(AmalgamationOrganMenu.Page.LEGACY);
        for (var recreate : recreates)
            recreate.active = idle;
        boolean leather = hasLeather();
        for (var write : lostWrites)
            write.active = leather;
        for (var write : keptWrites.values())
            write.active = leather;
        if (!menu.rosterShown() || releaseArmed != null && keptLine(releaseArmed).isEmpty())
            releaseArmed = null;
        if (renaming != null && (!menu.rosterShown() || keptLine(renaming).isEmpty()))
            stopRenaming();
        layRoster();
        calling.setMessage(Component.translatable(MODID + ".abomination.calling." + menu.calling().getSerializedName()));
        shape.setMessage(Component.translatable(MODID + ".abomination.shape." + menu.shape().getSerializedName()));
    }

    /** The places the roster lists: one of each size, those the viewer's research opened, and any still held past them. */
    private List<RosterPlace> rosterPlaces()
    {
        return Arrays.stream(RosterPlace.values())
                .filter(place -> place.research() == null || menu.getOpen().contains(place) || keptLine(place).isPresent()).toList();
    }

    /** The row a place is shown on, counted from the first in sight. */
    private int rowOf(RosterPlace place)
    {
        return rosterPlaces().indexOf(place) - rosterTop;
    }

    private boolean inSight(RosterPlace place)
    {
        int row = rowOf(place);
        return rosterPlaces().contains(place) && row >= 0 && row < ROSTER_SHOWN;
    }

    /** Lays each place's plates on the row it is shown on, and hides those of places out of sight. */
    private void layRoster()
    {
        rosterTop = Math.clamp(rosterTop, 0, rosterPlaces().size() - ROSTER_SHOWN);
        for (var place : RosterPlace.values())
        {
            boolean shown = menu.rosterShown() && keptLine(place).isPresent() && inSight(place);
            boolean plain = shown && releaseArmed != place && renaming != place;
            releases.get(place).visible = plain;
            renames.get(place).visible = plain;
            keptWrites.get(place).visible = plain && writable(place);
            confirms.get(place).visible = shown && releaseArmed == place;
            cancels.get(place).visible = shown && releaseArmed == place;
            nameSaves.get(place).visible = shown && renaming == place;
            nameCancels.get(place).visible = shown && renaming == place;
            int y = topPos + ROSTER_Y + rowOf(place) * ROSTER_ROW + NAME_DY - 3;
            for (var plates : List.of(releases, renames, keptWrites, confirms, cancels, nameSaves, nameCancels))
                plates.get(place).setY(y);
        }
        legacyTop = Math.clamp(legacyTop, 0, Math.max(0, menu.getLegacy().size() - ROSTER_SHOWN));
        for (int row = 0; row < ROSTER_SHOWN; row++)
        {
            var entry = menu.legacyShown() ? legacyRow(row) : null;
            recreates.get(row).visible = entry != null;
            lostWrites.get(row).visible = entry != null && menu.viewerWrites();
            lives.get(row).visible = entry != null;
            if (entry != null)
                lives.get(row).setMessage(nameOf(entry));
        }
        boolean life = menu.lifeShown();
        back.visible = life;
        play.visible = !life;
        for (var stop : stopButtons)
            stop.visible = !life;
        if (life)
            for (var plate : List.of(recast, calling, shape))
                plate.visible = false;
    }

    /** Whether the viewer can write this place's creature out, which takes having seen what it is. */
    private boolean writable(RosterPlace place)
    {
        return menu.viewerWrites() && keptLine(place).flatMap(AbominationRoster.Kept::seen).isPresent();
    }

    /** The lost creature on this row of those in sight, if any. */
    private AbominationLegacy.@Nullable Entry legacyRow(int row)
    {
        int index = legacyTop + row;
        return index < menu.getLegacy().size() ? menu.getLegacy().get(index) : null;
    }

    /** The wheel over a list moves it a row, letting go of a release or a name under way, whose row would leave from under the cursor. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (menu.lifeShown())
        {
            scrollLife((int) Math.round(-scrollY * LIFE_STEP));
            return true;
        }
        if (menu.makingShown() || scrollY == 0 || !over((int) mouseX, (int) mouseY, ROSTER_X, ROSTER_Y, ROSTER_W, ROSTER_ROW * ROSTER_SHOWN))
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (menu.legacyShown())
        {
            legacyTop -= (int) Math.signum(scrollY);
            layRoster();
            return true;
        }
        int top = Math.clamp(rosterTop - (int) Math.signum(scrollY), 0, rosterPlaces().size() - ROSTER_SHOWN);
        if (top != rosterTop)
        {
            releaseArmed = null;
            if (renaming != null)
                stopRenaming();
            rosterTop = top;
            layRoster();
        }
        return true;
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

    // What the making laid would be and take, known before it plays

    private @Nullable FrameSize laidSize()
    {
        return menu.frame().getItem() instanceof FrameItem frame ? frame.size() : null;
    }

    private boolean lessonLaid()
    {
        return menu.frame().isEmpty() && menu.refusals() == 0;
    }

    private boolean refused(int bits)
    {
        return !menu.playing() && (menu.refusals() & bits) != 0;
    }

    /** The blood the making under way, or the one laid, is made with. */
    private BloodTier bloodTier()
    {
        return menu.playing() ? menu.playingBlood() : menu.fontBlood().tier();
    }

    private int draughtsNeeded()
    {
        if (menu.playing())
            return menu.draughtsNeeded();
        var design = menu.laidDesign();
        if (design != null)
            return menu.writing() ? 0 : MakingRules.blood(design);
        return lessonLaid() ? AbominationBalance.LESSON_DRAUGHTS : 0;
    }

    private int essenceNeeded()
    {
        if (menu.playing())
            return menu.essenceNeeded();
        var size = laidSize();
        if (size != null)
            return menu.writing() ? 0 : AbominationBalance.essence(size);
        return lessonLaid() ? AbominationBalance.LESSON_ESSENCE : 0;
    }

    private int hymnTicks()
    {
        if (menu.playing())
            return menu.hymnTicks();
        var size = laidSize();
        if (size != null)
            return menu.writing() ? 0 : AbominationBalance.hymnTicks(size);
        return lessonLaid() ? AbominationBalance.LESSON_TICKS : 0;
    }

    /** The essence the making draws, its frame's form's or the lesson's Suffering, or none with nothing to make. */
    private @Nullable EssenceType essenceDrawn()
    {
        if (menu.frame().getItem() instanceof FrameItem frame)
            return AmalgamationOrganTile.essenceOf(frame.form());
        return menu.playing() || lessonLaid() ? EssenceRegistry.SUFFERING : null;
    }

    /** Just under the last row of reagent slots the frame opens. */
    private int weightY()
    {
        int rows = (menu.reagentSlots() + AmalgamationOrganMenu.REAGENT_ROW - 1) / AmalgamationOrganMenu.REAGENT_ROW;
        return REAGENT_Y + rows * SLOT + 2;
    }

    private int partsWeight()
    {
        int weight = 0;
        for (int slot = AmalgamationOrganTile.REAGENT; slot < AmalgamationOrganTile.JAR; slot++)
        {
            var stack = menu.slots.get(slot).getItem();
            if (AbominationPart.ofReagent(stack) instanceof AbominationPart part)
                // A scion weighs as its strain does, a heavy one more than a light
                weight += part == AbominationPart.GRAFT
                          ? net.voxelindustry.voidheart.common.content.abomination.GraftRules.weight(net.voxelindustry.voidheart.common.content.glebe.ScionItem.genome(stack))
                          : part.weight();
        }
        return weight;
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
            ResearchScreen.warnedOutline(graphics, x, y, 18, 18, slotLine(slot));
        }
        if (menu.lifeShown())
        {
            extractLife(graphics);
            return;
        }
        if (menu.rosterShown())
            extractRoster(graphics);
        else if (menu.legacyShown())
            extractLegacy(graphics, mouseX, mouseY);
        else
        {
            extractLacking(graphics);
            extractLeather(graphics);
            extractRanks(graphics);
            extractWeight(graphics);
        }
        extractBlood(graphics);
        extractEssence(graphics);
        extractHymn(graphics);
    }

    private int slotLine(Slot slot)
    {
        if (slot.index >= AmalgamationOrganTile.SLOTS)
            return CELL_LINE;
        if (slot.index == AmalgamationOrganTile.FRAME)
            return refused(FRAME_REFUSALS) ? LACK_COLOR : slot.hasItem() || lessonLaid() || menu.playing() ? RULE_COLOR : FRONTIER_COLOR;
        if (slot.index == AmalgamationOrganTile.JAR)
            return refused(AmalgamationOrganTile.REFUSE_NO_JAR) && !menu.frame().isEmpty() ? FRONTIER_COLOR : RULE_COLOR;
        return slot.hasItem() && AbominationPart.ofReagent(slot.getItem()) == null ? LACK_COLOR : CELL_LINE;
    }

    /** Where the jar would lie, the leather a score is written on, faint while the viewer carries none. */
    private void extractLeather(GuiGraphicsExtractor graphics)
    {
        if (!leatherShown())
            return;
        int x = leftPos + JAR_X;
        int y = topPos + REAGENT_Y;
        graphics.fakeItem(new ItemStack(Items.LEATHER), x, y);
        if (!hasLeather())
            graphics.fill(x, y, x + 16, y + 16, LACKING_VEIL);
    }

    private boolean leatherShown()
    {
        return menu.makingShown() && menu.writing() && menu.jar().isEmpty();
    }

    /** A pipe for each rank the organ may have: filled for each standing, hollow rose for each the laid frame lacks. */
    private void extractRanks(GuiGraphicsExtractor graphics)
    {
        var size = laidSize();
        int needed = size == null ? 0 : size.ranks();
        for (int rank = 0; rank < OrganLayout.MAX_RANKS; rank++)
        {
            int x = leftPos + RANKS_X + rank * RANK_PITCH;
            int y = topPos + RANKS_Y;
            if (rank < menu.ranks())
                graphics.fill(x, y, x + RANK_W, y + RANK_H, KNOWN_COLOR);
            else
                graphics.outline(x, y, RANK_W, RANK_H, rank < needed ? LACK_COLOR : RULE_COLOR);
        }
    }

    /** A pip for each weight the blood carries, filled as the parts laid take it, and rose past what it carries. */
    private void extractWeight(GuiGraphicsExtractor graphics)
    {
        int budget = AbominationBalance.budget(bloodTier());
        int weight = partsWeight();
        for (int pip = 0; pip < Math.max(budget, weight); pip++)
        {
            int x = leftPos + WEIGHT_X + pip * WEIGHT_PITCH;
            int y = topPos + weightY();
            if (pip >= budget)
                graphics.fill(x, y, x + WEIGHT_W, y + WEIGHT_H, LACK_COLOR);
            else if (pip < weight)
                graphics.fill(x, y, x + WEIGHT_W, y + WEIGHT_H, KNOWN_COLOR);
            else
                graphics.outline(x, y, WEIGHT_W, WEIGHT_H, RULE_COLOR);
        }
    }

    /** A pip per draught, lit once drawn; a bottled blood's are half lit while they stand in the font. Too many to part run together as a bar. */
    private void extractBlood(GuiGraphicsExtractor graphics)
    {
        int needed = draughtsNeeded();
        int x0 = leftPos + BLOOD_X;
        int y0 = topPos + COST_BAR_Y;
        if (needed <= 0)
        {
            graphics.fill(x0, y0, x0 + BLOOD_W, y0 + COST_BAR_H, TRACK_COLOR);
            return;
        }
        var tier = bloodTier();
        int blood = Math.min(needed, menu.draughts());
        int standing = tier == BloodTier.MAKER ? 0 : Math.min(needed, blood + menu.fontDraughts());
        int pitch = Math.min(PIP_PITCH, BLOOD_W / needed);
        for (int pip = 0; pip < needed; pip++)
        {
            int color = pip < blood ? pipColor(tier, false) : pip < standing ? pipColor(tier, true) : BLOOD_DIM;
            int x = x0 + pip * BLOOD_W / needed;
            graphics.fill(x, y0, pitch >= 2 ? x + pitch - 1 : x0 + (pip + 1) * BLOOD_W / needed, y0 + COST_BAR_H, color);
        }
    }

    private void extractEssence(GuiGraphicsExtractor graphics)
    {
        int x0 = leftPos + ESSENCE_X;
        int y0 = topPos + COST_BAR_Y;
        graphics.fill(x0, y0, x0 + ESSENCE_W, y0 + COST_BAR_H, TRACK_COLOR);
        int needed = essenceNeeded();
        if (needed <= 0 || !menu.playing())
            return;
        int filled = Math.round(ESSENCE_W * Math.min(1F, menu.essence() / (float) needed));
        graphics.fill(x0, y0, x0 + filled, y0 + COST_BAR_H, essenceColor());
    }

    /** The hymn played, rose while it holds its note, with what it has held under it. */
    private void extractHymn(GuiGraphicsExtractor graphics)
    {
        int x0 = leftPos + HYMN_X;
        int y0 = topPos + COST_BAR_Y;
        graphics.fill(x0, y0, x0 + HYMN_W, y0 + COST_BAR_H, TRACK_COLOR);
        int played = Math.round(HYMN_W * menu.hymn());
        if (played > 0)
            graphics.fill(x0, y0, x0 + played, y0 + COST_BAR_H, menu.holding() ? LACK_COLOR : HYMN_COLOR);
        if (menu.holding())
            graphics.fill(x0, y0 + COST_BAR_H, x0 + Math.round(HYMN_W * menu.held()), y0 + COST_BAR_H + 1, LACK_COLOR);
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

    private int essenceColor()
    {
        var form = menu.frame().getItem() instanceof FrameItem frame ? frame.form() : FrameForm.FLESH;
        return switch (form.kind())
        {
            case null -> 0xFF000000 | AmalgamationOrganTile.essenceOf(form).colour();
            case FLESH -> 0xFFC04050;
            case EARTH -> 0xFF5C9AD0;
            case METAL -> 0xFFF0A050;
            case WRAITH -> 0xFF8A62C8;
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        graphics.text(font, font.plainSubstrByWidth(title.getString(), HELP_X - 2 * PAD), PAD, TITLE_Y, KNOWN_COLOR, false);
        if (menu.makingShown())
        {
            graphics.text(font, Component.translatable(MODID + ".organ.frame"), FRAME_X - 1, STEP_LABEL_Y, frameLabelColor(), false);
            graphics.text(font, Component.translatable(MODID + ".organ.parts"), REAGENT_X - 1, STEP_LABEL_Y, partsLabelColor(), false);
            if (leatherShown())
            {
                var leather = Component.translatable(MODID + ".organ.leather");
                graphics.text(font, leather, Math.min(JAR_X - 1, MOUTH_X + MOUTH_W - 4 - font.width(leather)), STEP_LABEL_Y, hasLeather() ? KNOWN_COLOR : LACK_COLOR, false);
            }
            else
                graphics.text(font, Component.translatable(MODID + ".organ.jar"), JAR_X - 1, STEP_LABEL_Y, jarLabelColor(), false);
        }

        if (menu.lifeShown())
            return;
        var bloodLabel = Component.translatable(MODID + ".organ.cost." + bloodTier().getSerializedName());
        graphics.text(font, bloodLabel, BLOOD_X, COST_LABEL_Y, refused(BLOOD_REFUSALS) ? LACK_COLOR : MUTED_COLOR, false);
        var essence = essenceDrawn();
        graphics.text(font, essence == null ? Component.translatable(MODID + ".organ.cost.essence") : essence.named(), ESSENCE_X, COST_LABEL_Y, MUTED_COLOR,
                false);
        graphics.text(font, Component.translatable(MODID + ".organ.cost.hymn"), HYMN_X, COST_LABEL_Y, MUTED_COLOR, false);
        int ticks = hymnTicks();
        if (ticks > 0)
        {
            var seconds = Component.translatable(MODID + ".organ.cost.seconds", ticks / 20);
            graphics.text(font, seconds, HYMN_X + HYMN_W - font.width(seconds), COST_LABEL_Y, MUTED_COLOR, false);
        }
    }

    /** Teal for the next thing to lay, rose for what keeps the making from playing, lilac once laid. */
    private int frameLabelColor()
    {
        if (refused(FRAME_REFUSALS))
            return LACK_COLOR;
        if (!menu.frame().isEmpty())
            return KNOWN_COLOR;
        return lessonLaid() || menu.playing() ? MUTED_COLOR : FRONTIER_COLOR;
    }

    private int partsLabelColor()
    {
        if (refused(PARTS_REFUSALS))
            return LACK_COLOR;
        return partsWeight() > 0 || lessonLaid() ? KNOWN_COLOR : MUTED_COLOR;
    }

    private int jarLabelColor()
    {
        if (refused(AmalgamationOrganTile.REFUSE_NO_JAR) && !menu.frame().isEmpty())
            return FRONTIER_COLOR;
        return menu.jar().isEmpty() ? MUTED_COLOR : KNOWN_COLOR;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        // Under the plates, which stay readable over a body too large for its hole
        extractPreview(graphics, mouseX, mouseY);
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        if (!menu.lifeShown())
            extractWhisper(graphics);
        if (calling.visible && refused(CALLING_REFUSALS))
            ResearchScreen.warnedOutline(graphics, calling.getX() - 1, calling.getY() - 1, CALLING_W + 2, CALLING_H + 2, LACK_COLOR);
        if (shape.visible && refused(SHAPE_REFUSALS))
            ResearchScreen.warnedOutline(graphics, shape.getX() - 1, shape.getY() - 1, SHAPE_W + 2, SHAPE_H + 2, LACK_COLOR);
        if (refused(bit(Refusal.PLACE_TAKEN)))
            ResearchScreen.warnedOutline(graphics, kept.getX() - 1, kept.getY() - 1, KEPT_W + 2, KEPT_H + 2, LACK_COLOR);

        if (!menu.getCarried().isEmpty())
            return;
        var lines = tooltip(mouseX, mouseY);
        if (lines.isEmpty())
            return;
        var creature = menu.legacyShown() ? lostCreature(mouseX, mouseY) : keptCreature(mouseX, mouseY);
        if (creature != null)
            graphics.setTooltipForNextFrame(font, ResearchScreen.wrapped(font, lines), Optional.of(creature), DefaultTooltipPositioner.INSTANCE, mouseX, mouseY,
                    false, null);
        else
            ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
    }

    // Tooltips: the first line says what it is, gray lines after it how it works

    private List<Component> tooltip(int mouseX, int mouseY)
    {
        if (help.isHovered())
            return lines(Component.translatable(MODID + ".organ.help"),
                    Component.translatable(MODID + ".organ.help.read", ReadKey.READ.getTranslatedKeyMessage()));
        if (kept.isHovered())
            return lines(Component.translatable(MODID + ".organ.kept.desc"));
        if (legacy.isHovered())
            return lines(Component.translatable(MODID + ".organ.legacy.desc"), Component.translatable(MODID + ".organ.legacy.desc.life"),
                    Component.translatable(MODID + ".organ.legacy.desc.recreate"));
        for (var place : RosterPlace.values())
        {
            if (releases.get(place).visible && releases.get(place).isHovered())
                return lines(Component.translatable(MODID + ".organ.release.desc"), Component.translatable(MODID + ".organ.release.how"));
            if (confirms.get(place).visible && confirms.get(place).isHovered())
                return lines(Component.translatable(MODID + ".organ.release.desc").withColor(LACK_COLOR), Component.translatable(MODID + ".organ.release.final"));
            if (cancels.get(place).visible && cancels.get(place).isHovered())
                return lines(Component.translatable(MODID + ".organ.release.keep"));
            if (renames.get(place).visible && renames.get(place).isHovered())
                return lines(Component.translatable(MODID + ".organ.rename.desc"), Component.translatable(MODID + ".organ.rename.later"));
            if (keptWrites.get(place).visible && keptWrites.get(place).isHovered())
                return writeTooltip();
        }
        if (menu.lifeShown())
            return back.isHovered() ? lines(Component.translatable(MODID + ".organ.legacy.back.desc")) : List.of();
        if (menu.rosterShown())
            return rosterTooltip(mouseX, mouseY);
        if (menu.legacyShown())
            return legacyTooltip(mouseX, mouseY);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < AmalgamationOrganTile.SLOTS)
            return emptySlotTooltip(hoveredSlot);
        if (leatherShown() && over(mouseX, mouseY, JAR_X - 1, REAGENT_Y - 1, SLOT, SLOT))
            return writeTooltip();
        if (over(mouseX, mouseY, RANKS_X, RANKS_Y, OrganLayout.MAX_RANKS * RANK_PITCH, RANK_H))
            return lines(Component.translatable(MODID + ".organ.ranks", menu.ranks(), OrganLayout.MAX_RANKS),
                    Component.translatable(MODID + ".organ.ranks.needs", FrameSize.SMALL.ranks(), FrameSize.MEDIUM.ranks(), FrameSize.LARGE.ranks()));
        if (over(mouseX, mouseY, WEIGHT_X, weightY() - 1, REAGENT_X + AmalgamationOrganMenu.REAGENT_ROW * SLOT - WEIGHT_X, WEIGHT_H + 2))
            return weightTooltip();
        if (menu.writing() && over(mouseX, mouseY, BLOOD_X, COST_LABEL_Y - 1, HYMN_X + HYMN_W - BLOOD_X, COST_BAR_Y + COST_BAR_H + 2 - COST_LABEL_Y))
            return lines(Component.translatable(MODID + ".organ.write.free"), Component.translatable(MODID + ".organ.write.free.how"));
        if (over(mouseX, mouseY, BLOOD_X, COST_LABEL_Y - 1, BLOOD_W, COST_BAR_Y + COST_BAR_H + 2 - COST_LABEL_Y))
            return bloodTooltip();
        if (over(mouseX, mouseY, ESSENCE_X, COST_LABEL_Y - 1, ESSENCE_W, COST_BAR_Y + COST_BAR_H + 2 - COST_LABEL_Y))
            return essenceTooltip();
        if (over(mouseX, mouseY, HYMN_X, COST_LABEL_Y - 1, HYMN_W, COST_BAR_Y + COST_BAR_H + 2 - COST_LABEL_Y))
            return hymnTooltip();
        if (calling.visible && calling.isHovered())
            return lines(Component.translatable(MODID + ".abomination.calling." + menu.calling().getSerializedName() + ".desc"),
                    Component.translatable(MODID + ".organ.calling.next"));
        if (shape.visible && shape.isHovered())
            return lines(Component.translatable(MODID + ".abomination.shape." + menu.shape().getSerializedName() + ".desc"),
                    Component.translatable(MODID + ".organ.shape.next"));
        if (recast.visible && recast.isHovered())
            return lines(Component.translatable(MODID + ".organ.recast.desc"));
        if (play.isHovered())
            return playTooltip();
        for (int index = 0; index < stopButtons.size(); index++)
            if (stopButtons.get(index).isHovered())
                return lines(Component.translatable(MODID + ".organ.stop." + OrganStop.values()[index].name().toLowerCase(Locale.ROOT) + ".desc"));
        if (over(mouseX, mouseY, PAD, WHISPER_Y - 1, PANEL_W - 2 * PAD, font.lineHeight + 1) && refusalKeys().size() > 1)
            return refusalLines();
        return List.of();
    }

    private boolean over(int mouseX, int mouseY, int x, int y, int width, int height)
    {
        int dx = mouseX - leftPos - x;
        int dy = mouseY - topPos - y;
        return dx >= 0 && dx < width && dy >= 0 && dy < height;
    }

    private static List<Component> lines(Component first, Component... rest)
    {
        var lines = new ArrayList<Component>();
        lines.add(first);
        for (var line : rest)
            lines.add(line.copy().withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private List<Component> emptySlotTooltip(Slot slot)
    {
        var lacking = lacking().get(slot.index);
        if (lacking != null)
            return lines(Component.translatable(MODID + ".organ.legacy.lacks", lacking.getHoverName()));
        if (slot.index == AmalgamationOrganTile.FRAME)
            return lines(Component.translatable(MODID + ".organ.frame.empty"), Component.translatable(MODID + ".organ.frame.lesson"));
        if (slot.index == AmalgamationOrganTile.JAR)
            return lines(Component.translatable(MODID + ".organ.jar.empty"));
        var size = laidSize();
        return lines(Component.translatable(MODID + ".organ.parts.empty"), size == null
                ? Component.translatable(MODID + ".organ.parts.sizes", FrameSize.SMALL.slots(), FrameSize.MEDIUM.slots(), FrameSize.LARGE.slots())
                : Component.translatable(MODID + ".organ.parts.holds", size.slots()));
    }

    private List<Component> weightTooltip()
    {
        var first = Component.translatable(MODID + ".organ.weight", partsWeight(), AbominationBalance.budget(bloodTier()));
        return lines(refused(bit(Refusal.OVER_BUDGET)) ? first.withColor(LACK_COLOR) : first,
                Component.translatable(MODID + ".organ.weight.bloods", AbominationBalance.budget(BloodTier.MAKER), AbominationBalance.budget(BloodTier.QUICKENED),
                        AbominationBalance.budget(BloodTier.ICHOR)));
    }

    private List<Component> bloodTooltip()
    {
        var tier = bloodTier();
        if (tier == BloodTier.MAKER)
            return lines(Component.translatable(MODID + ".organ.blood", menu.draughts(), draughtsNeeded()), Component.translatable(MODID + ".organ.blood.how"));
        return lines(Component.translatable(MODID + ".organ.blood.font", Component.translatable(MODID + ".blood." + tier.getSerializedName()), menu.draughts(),
                draughtsNeeded(), menu.fontDraughts()), Component.translatable(MODID + ".organ.blood.font.how"));
    }

    private List<Component> essenceTooltip()
    {
        var essence = essenceDrawn();
        if (essence == null)
            return lines(Component.translatable(MODID + ".organ.essence.none"));
        return lines(Component.translatable(MODID + ".organ.essence.drawn", essence.named(), menu.playing() ? menu.essence() : 0, essenceNeeded()),
                Component.translatable(MODID + ".organ.essence.how"));
    }

    private List<Component> hymnTooltip()
    {
        if (menu.holding())
            return lines(Component.translatable(MODID + ".organ.hymn.held").withColor(LACK_COLOR));
        int ticks = hymnTicks();
        if (ticks <= 0)
            return lines(Component.translatable(MODID + ".organ.hymn.none"));
        return lines(Component.translatable(MODID + ".organ.hymn.plays", ticks / 20), Component.translatable(MODID + ".organ.hymn.how"));
    }

    private List<Component> playTooltip()
    {
        if (menu.playing())
            return menu.viewerMakes() ? lines(Component.translatable(MODID + ".organ.break.desc").withColor(LACK_COLOR),
                    Component.translatable(MODID + ".organ.break.keeps"), Component.translatable(MODID + ".organ.break." + (breakArmed() ? "again" : "twice")))
                    : lines(Component.translatable(MODID + ".organ.break.maker_only"));
        if (menu.refusals() != 0)
            return refusalLines();
        if (menu.writing())
            return writeTooltip();
        return lines(Component.translatable(MODID + ".organ.play.desc"), Component.translatable(MODID + ".organ.play.key"));
    }

    private List<Component> writeTooltip()
    {
        var lines = lines(Component.translatable(MODID + ".organ.write.desc"), Component.translatable(MODID + ".organ.write.how"));
        lines.add(ingredient(new ItemStack(Items.LEATHER).getHoverName(), hasLeather()));
        return lines;
    }

    private List<Component> refusalLines()
    {
        var lines = new ArrayList<Component>();
        for (var key : refusalKeys())
            lines.add(Component.translatable(MODID + ".organ.whisper." + key).withColor(guidance(key) ? MUTED_COLOR : LACK_COLOR));
        return lines;
    }

    /** The making laid, standing in the right hole and turning to the cursor; the Shoulder Eye floats there for the first small making. */
    private void extractPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (menu.lifeShown())
            extractLifeBody(graphics, mouseX, mouseY);
        if (!menu.makingShown())
            return;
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
                    case SMALL -> design.biped() ? 34 : 40;
                    case MEDIUM -> design.biped() ? 23 : 26;
                    case LARGE -> design.biped() ? 17 : 18;
                };
                InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, x0 + 4, y0 + 4, x0 + SIGHT_W - 4, y0 + SIGHT_H - 4, scale, 0.0625F,
                        mouseX, mouseY, body);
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
        if (preview != null && previewDesign == design.pack() && previewParts == design.partBits() && previewSeed == design.seed())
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
        previewParts = design.partBits();
        previewSeed = design.seed();
        return body;
    }

    // The roster

    private void extractRoster(GuiGraphicsExtractor graphics)
    {
        int x0 = leftPos + ROSTER_X;
        int y0 = topPos + ROSTER_Y;
        ResearchScreen.tablet(graphics, new ResearchScreen.Bounds(x0, y0, ROSTER_W, ROSTER_ROW * ROSTER_SHOWN));
        int left = x0 + ROSTER_PAD;
        var places = rosterPlaces();
        extractScroll(graphics, rosterTop, places.size());
        for (int row = 0; row < ROSTER_SHOWN && rosterTop + row < places.size(); row++)
        {
            var place = places.get(rosterTop + row);
            var size = place.size();
            int right = x0 + ROSTER_W - ROSTER_PAD;
            int top = y0 + row * ROSTER_ROW;
            if (row > 0)
                graphics.fill(left, top, right, top + 1, RULE_COLOR);
            var line = keptLine(place);
            var seen = line.flatMap(AbominationRoster.Kept::seen);
            int textX = left + PIP_W + 4;
            if (renaming == place)
            {
                int fieldRight = right - RELEASE_W - CANCEL_W - 12;
                graphics.fill(textX, top + NAME_DY - 3, fieldRight, top + NAME_DY + font.lineHeight + 1, FIELD_COLOR);
                graphics.outline(textX, top + NAME_DY - 3, fieldRight - textX, font.lineHeight + 4, FIELD_BORDER);
                graphics.text(font, font.plainSubstrByWidth(Component.translatable(MODID + ".organ.rename.how").getString(), right - textX), textX,
                        top + STATUS_DY + 1, MUTED_COLOR, false);
                continue;
            }
            if (releaseArmed == place)
            {
                int room = right - RELEASE_W - CANCEL_W - 12 - textX;
                var name = seen.flatMap(AbominationRoster.Sighting::name).<Component>map(Component::literal)
                        .orElseGet(() -> Component.translatable(Abomination.typeOf(size).getDescriptionId()));
                graphics.text(font, font.plainSubstrByWidth(name.getString(), room), textX, top + NAME_DY, TEXT_COLOR, false);
                graphics.text(font, font.plainSubstrByWidth(Component.translatable(MODID + ".organ.release.ask").getString(), right - textX), textX,
                        top + STATUS_DY, LACK_COLOR, false);
                continue;
            }
            // A kept creature's name line leaves room for its Name and Release plates: its wound stands by its name, its kind left to the row's tooltip
            int rowRight = right;
            if (line.isPresent())
                right -= RELEASE_W + 4 + RENAME_W + 6 + (writable(place) ? 4 + WRITE_W : 0);
            int nameRight = right;
            if (seen.isPresent())
            {
                var sighting = seen.get();
                graphics.fill(left, top + NAME_DY - 1, left + PIP_W, top + STATUS_DY + font.lineHeight - 2, pipColor(sighting.design().blood(), false));
                var wound = Component.translatable(MODID + ".organ.roster.wound." + sighting.wound());
                graphics.text(font, wound, right - font.width(wound), top + NAME_DY, sighting.wound() >= GRAVE_WOUND ? LACK_COLOR : MUTED_COLOR, false);
                nameRight -= font.width(wound) + 6;
            }
            else if (line.isEmpty())
            {
                var kind = place.watch() ? Component.translatable(MODID + ".organ.roster.watch") : sizeName(size);
                graphics.text(font, kind, right - font.width(kind), top + NAME_DY, MUTED_COLOR, false);
                nameRight -= font.width(kind) + 6;
            }
            var name = seen.flatMap(AbominationRoster.Sighting::name).<Component>map(Component::literal)
                    .orElseGet(() -> Component.translatable(Abomination.typeOf(size).getDescriptionId()));
            graphics.text(font, font.plainSubstrByWidth(name.getString(), nameRight - textX), textX, top + NAME_DY, line.isPresent() ? TEXT_COLOR : MUTED_COLOR,
                    false);
            var status = status(place, line);
            if (place.watch() && line.isPresent())
            {
                var watch = Component.translatable(MODID + ".organ.roster.watch");
                rowRight -= font.width(watch);
                graphics.text(font, watch, rowRight, top + STATUS_DY, MUTED_COLOR, false);
                rowRight -= 6;
            }
            graphics.text(font, font.plainSubstrByWidth(status.getString(), rowRight - textX), textX, top + STATUS_DY, statusColor(line), false);
        }
    }

    /** Where a list too long for the tablet stands, down its right side. */
    private void extractScroll(GuiGraphicsExtractor graphics, int first, int rows)
    {
        if (rows <= ROSTER_SHOWN)
            return;
        int y0 = topPos + ROSTER_Y + SCROLL_PAD;
        int track = ROSTER_ROW * ROSTER_SHOWN - 2 * SCROLL_PAD;
        int bar = leftPos + ROSTER_X + ROSTER_W - SCROLL_W - 2;
        graphics.fill(bar, y0, bar + SCROLL_W, y0 + track, TRACK_COLOR);
        graphics.fill(bar, y0 + track * first / rows, bar + SCROLL_W, y0 + track * (first + ROSTER_SHOWN) / rows, RULE_COLOR);
    }

    // The Legacy: the viewer's lost creatures

    private void extractLegacy(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        int x0 = leftPos + ROSTER_X;
        int y0 = topPos + ROSTER_Y;
        ResearchScreen.tablet(graphics, new ResearchScreen.Bounds(x0, y0, ROSTER_W, ROSTER_ROW * ROSTER_SHOWN));
        if (menu.getLegacy().isEmpty())
        {
            var none = Component.translatable(MODID + ".organ.legacy.empty");
            graphics.text(font, none, x0 + (ROSTER_W - font.width(none)) / 2, y0 + (ROSTER_ROW * ROSTER_SHOWN - font.lineHeight) / 2, MUTED_COLOR, false);
            return;
        }
        extractScroll(graphics, legacyTop, menu.getLegacy().size());
        int left = x0 + ROSTER_PAD;
        int right = x0 + ROSTER_W - ROSTER_PAD;
        int textX = left + PIP_W + 4;
        for (int row = 0; row < ROSTER_SHOWN; row++)
        {
            var entry = legacyRow(row);
            if (entry == null)
                return;
            int top = y0 + row * ROSTER_ROW;
            if (row > 0)
                graphics.fill(left, top, right, top + 1, RULE_COLOR);
            if (lives.get(row).isFocused() || entry == legacyUnder(mouseX, mouseY) && !recreateHovered() && !writeHovered())
                graphics.fill(x0 + 1, top + 1, x0 + ROSTER_W - 1, top + ROSTER_ROW, ROW_LIT);
            graphics.fill(left, top + NAME_DY - 1, left + PIP_W, top + STATUS_DY + font.lineHeight - 2, pipColor(entry.design().blood(), true));
            int nameRight = right - RECREATE_W - 6 - (menu.viewerWrites() ? 4 + WRITE_W : 0);
            if (entry.lived().isPresent())
            {
                var lived = AbominationLegacy.lifespan(entry.lived().get());
                nameRight -= font.width(lived);
                graphics.text(font, lived, nameRight, top + NAME_DY, MUTED_COLOR, false);
                nameRight -= 6;
            }
            graphics.text(font, font.plainSubstrByWidth(nameOf(entry).getString(), nameRight - textX), textX, top + NAME_DY, TEXT_COLOR, false);
            graphics.text(font, font.plainSubstrByWidth(entry.cause().getString(), right - textX), textX, top + STATUS_DY, MUTED_COLOR, false);
        }
    }

    private static Component nameOf(AbominationLegacy.Entry entry)
    {
        return entry.name().<Component>map(Component::literal)
                .orElseGet(() -> Component.translatable(Abomination.typeOf(entry.design().size()).getDescriptionId()));
    }

    /** The row of the Legacy list under the cursor, or null off it. */
    private AbominationLegacy.@Nullable Entry legacyUnder(int mouseX, int mouseY)
    {
        return menu.legacyShown() && over(mouseX, mouseY, ROSTER_X, ROSTER_Y, ROSTER_W, ROSTER_ROW * ROSTER_SHOWN)
                ? legacyRow((mouseY - topPos - ROSTER_Y) / ROSTER_ROW) : null;
    }

    private boolean writeHovered()
    {
        return lostWrites.stream().anyMatch(plate -> plate.visible && plate.isHovered());
    }

    private boolean recreateHovered()
    {
        return recreates.stream().anyMatch(plate -> plate.visible && plate.isHovered());
    }

    /** The body of the lost creature under the cursor as it was made; none over its plate, which tells what a new one takes. */
    private @Nullable KeptCreatureTooltip lostCreature(int mouseX, int mouseY)
    {
        var entry = legacyUnder(mouseX, mouseY);
        var body = entry == null || recreateHovered() || writeHovered() ? null : keptBody(entry.design(), 0);
        if (body == null)
            return null;
        body.removeAttached(GravenHide.SHOWN);
        return new KeptCreatureTooltip(body, ItemStack.EMPTY);
    }

    private List<Component> legacyTooltip(int mouseX, int mouseY)
    {
        var entry = legacyUnder(mouseX, mouseY);
        if (entry == null)
            return List.of();
        var design = entry.design();
        if (recreateHovered())
            return recreateTooltip(design);
        if (writeHovered())
            return writeTooltip();
        var lines = new ArrayList<Component>();
        lines.add(kind(design));
        lines.add(entry.cause().copy().withColor(TEXT_COLOR));
        lines.add(lived(entry).copy().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(MODID + ".blood." + design.blood().getSerializedName()).withStyle(ChatFormatting.GRAY));
        for (var part : design.parts())
            lines.add(Component.translatable(part.translationKey()).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable(MODID + ".organ.legacy.read").withColor(FRONTIER_COLOR));
        return lines;
    }

    // A lost creature's life

    private void extractLife(GuiGraphicsExtractor graphics)
    {
        var entry = reading;
        if (entry == null)
            return;
        int x0 = leftPos + LIFE_X;
        int y0 = topPos + LIFE_Y;
        ResearchScreen.tablet(graphics, new ResearchScreen.Bounds(x0, y0, LIFE_W, LIFE_H));
        int textX = x0 + LIFE_BODY_W + LIFE_PAD;
        int lineH = font.lineHeight + 2;
        int right = x0 + LIFE_W - LIFE_PAD;
        graphics.text(font, font.plainSubstrByWidth(nameOf(entry).getString(), right - BACK_W - LIFE_PAD - textX), textX, y0 + LIFE_PAD + 2, TEXT_COLOR, false);
        graphics.text(font, font.plainSubstrByWidth(kind(entry.design()).getString(), right - textX), textX, y0 + LIFE_PAD + 4 + lineH, KNOWN_COLOR, false);
        graphics.text(font, font.plainSubstrByWidth(lived(entry).getString(), right - textX), textX, y0 + LIFE_PAD + 4 + 2 * lineH, MUTED_COLOR, false);

        int viewY = y0 + LIFE_HEAD;
        int viewH = LIFE_H - LIFE_HEAD;
        graphics.fill(x0 + LIFE_PAD, viewY - 1, right, viewY, RULE_COLOR);
        graphics.enableScissor(x0 + 1, viewY, x0 + LIFE_W - 1, viewY + viewH - 1);
        int from = viewY - lifeTop;
        int rail = x0 + LIFE_RAIL_X;
        int middle = font.lineHeight / 2 - 1;
        // The line runs from the first moment to the last, and no further
        graphics.fill(rail, from + steps.getFirst().top() + middle, rail + 1, from + steps.getLast().top() + middle, RULE_COLOR);
        for (var step : steps)
        {
            int y = from + step.top();
            if (y + step.height() < viewY || y > viewY + viewH)
                continue;
            node(graphics, rail, y + middle, step.moment(), entry.design().blood());
            if (step.age() != null)
                graphics.text(font, step.age(), x0 + LIFE_W - LIFE_RIGHT - font.width(step.age()), y, MUTED_COLOR, false);
            for (var line : step.title())
            {
                graphics.text(font, line, x0 + LIFE_TEXT_X, y, step.moment().ends() ? LACK_COLOR : TEXT_COLOR, false);
                y += font.lineHeight + 1;
            }
            for (var line : step.words())
            {
                graphics.text(font, line, x0 + LIFE_TEXT_X, y, KNOWN_COLOR, false);
                y += font.lineHeight + 1;
            }
        }
        graphics.disableScissor();
        int whole = lifeHeight();
        if (whole > viewH)
        {
            int track = viewH - 2 * SCROLL_PAD;
            int bar = x0 + LIFE_W - SCROLL_W - 2;
            int barY = viewY + SCROLL_PAD;
            graphics.fill(bar, barY, bar + SCROLL_W, barY + track, TRACK_COLOR);
            graphics.fill(bar, barY + track * lifeTop / whole, bar + SCROLL_W, barY + track * (lifeTop + viewH) / whole, RULE_COLOR);
        }
    }

    /** A moment's mark on the line: its blood where the life starts, hollow where it ends. */
    private static void node(GuiGraphicsExtractor graphics, int x, int y, AbominationMemoir.Moment moment, BloodTier blood)
    {
        int half = NODE / 2;
        int color = moment.ends() ? LACK_COLOR : moment == AbominationMemoir.Moment.BORN ? pipColor(blood, true) : KNOWN_COLOR;
        graphics.fill(x - half, y - half, x + half + 1, y + half + 1, color);
        if (moment.ends())
            graphics.fill(x - half + 1, y - half + 1, x + half, y + half, OUTLINE_COLOR);
    }

    private void extractLifeBody(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var body = reading == null ? null : keptBody(reading.design(), 0);
        if (body == null)
            return;
        body.removeAttached(GravenHide.SHOWN);
        var design = reading.design();
        int scale = switch (design.size())
        {
            case SMALL -> design.biped() ? 19 : 23;
            case MEDIUM -> design.biped() ? 14 : 18;
            case LARGE -> design.biped() ? 10 : 14;
        };
        int x0 = leftPos + LIFE_X;
        int y0 = topPos + LIFE_Y;
        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, x0 + 2, y0 + 2, x0 + LIFE_BODY_W, y0 + LIFE_HEAD - 3, scale, 0.0625F, mouseX, mouseY, body);
    }

    private static Component lived(AbominationLegacy.Entry entry)
    {
        return entry.lived().<Component>map(ticks -> Component.translatable(MODID + ".organ.legacy.lived", AbominationLegacy.lifespan(ticks)))
                .orElseGet(() -> Component.translatable(MODID + ".organ.legacy.lived.unknown"));
    }

    /** A list's row as something to press, which draws nothing itself: the list lights it. */
    private static final class RowButton extends Button
    {
        private final List<ResearchButton> plates;

        /** @param plates the plates lying on the row, whose clicks never reach the row, even while they can't be pressed */
        private RowButton(int x, int y, int width, int height, List<ResearchButton> plates, OnPress onPress)
        {
            super(x, y, width, height, Component.empty(), onPress, DEFAULT_NARRATION);
            this.plates = plates;
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY)
        {
            return super.isMouseOver(mouseX, mouseY) && plates.stream().noneMatch(plate -> plate.visible && mouseX >= plate.getX() && mouseX < plate.getRight()
                                                          && mouseY >= plate.getY() && mouseY < plate.getBottom());
        }

        /** Only the keyboard focuses it, or a row clicked would stay lit once its life is closed, whichever creature is scrolled onto it. */
        @Override
        public boolean shouldTakeFocusAfterInteraction()
        {
            return false;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
        {
        }
    }

    /** What another of this design takes, in rose for what is neither laid nor carried. */
    private List<Component> recreateTooltip(AbominationDesign design)
    {
        if (menu.playing())
            return lines(Component.translatable(MODID + ".organ.whisper.playing"));
        var lines = lines(Component.translatable(MODID + ".organ.legacy.recreate.desc"), Component.translatable(MODID + ".organ.legacy.recreate.how"));
        lines.add(ingredient(MakingIngredients.frame(design).getHoverName(), atHand(stack -> MakingIngredients.isFrameOf(design, stack))));
        for (var part : design.parts())
            lines.add(ingredient(reagentName(design, part), atHand(stack -> MakingIngredients.pays(design, part, stack))));
        lines.add(ingredient(new ItemStack(AbominationContent.GLASS_JAR).getHoverName(), atHand(AmalgamationOrganTile::isEmptyJar)));
        lines.add(ingredient(Component.translatable(MODID + ".organ.legacy.recreate.blood." + design.blood().getSerializedName()),
                menu.fontBlood().tier() == design.blood()));
        return lines;
    }

    private static Component ingredient(Component name, boolean held)
    {
        return Component.literal("- ").append(name).withColor(held ? KNOWN_COLOR : LACK_COLOR);
    }

    private ItemStack reagent(AbominationDesign design, AbominationPart part)
    {
        // Each graft has a scion of its own; the others are looked for once
        return part == AbominationPart.GRAFT ? MakingIngredients.reagent(design, part)
                : reagents.computeIfAbsent(part, key -> MakingIngredients.reagent(design, key));
    }

    /** What pays for a part, or the part itself where no item does, as an addon's tag may be empty. */
    private Component reagentName(AbominationDesign design, AbominationPart part)
    {
        var reagent = reagent(design, part);
        return reagent.isEmpty() ? Component.translatable(part.translationKey()) : reagent.getHoverName();
    }

    private boolean atHand(Predicate<ItemStack> fits)
    {
        return menu.slots.stream().map(Slot::getItem).anyMatch(stack -> !stack.isEmpty() && fits.test(stack));
    }

    /** What the making last laid again still lacks, by the empty slot each would go in; nothing once something it doesn't ask for is laid. */
    private Map<Integer, ItemStack> lacking()
    {
        var design = recreating;
        if (design == null || !menu.makingShown())
            return Map.of();
        var lacking = new HashMap<Integer, ItemStack>();
        if (menu.frame().isEmpty())
            lacking.put(AmalgamationOrganTile.FRAME, MakingIngredients.frame(design));
        else if (!MakingIngredients.isFrameOf(design, menu.frame()))
            return Map.of();
        var parts = new ArrayList<>(design.parts());
        var free = new ArrayList<Slot>();
        for (int index = AmalgamationOrganTile.REAGENT; index < AmalgamationOrganTile.JAR; index++)
        {
            var slot = menu.slots.get(index);
            var laid = slot.getItem();
            if (laid.isEmpty())
            {
                if (slot.isActive())
                    free.add(slot);
                continue;
            }
            var paid = parts.stream().filter(part -> MakingIngredients.pays(design, part, laid)).findFirst();
            if (paid.isEmpty())
                return Map.of();
            parts.remove(paid.get());
        }
        parts.removeIf(part -> reagent(design, part).isEmpty());
        for (int index = 0; index < Math.min(parts.size(), free.size()); index++)
            lacking.put(free.get(index).index, reagent(design, parts.get(index)));
        if (menu.jar().isEmpty() && !menu.writing())
            lacking.put(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
        return lacking;
    }

    private void extractLacking(GuiGraphicsExtractor graphics)
    {
        lacking().forEach((index, stack) ->
        {
            var slot = menu.slots.get(index);
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            graphics.fakeItem(stack, x, y);
            graphics.fill(x, y, x + 16, y + 16, LACKING_VEIL);
        });
    }

    /** The place whose roster row is under the cursor, if any. */
    private @Nullable RosterPlace rosterRow(int mouseX, int mouseY)
    {
        int row = (mouseY - topPos - ROSTER_Y) / ROSTER_ROW;
        int x = mouseX - leftPos - ROSTER_X;
        if (mouseY < topPos + ROSTER_Y || row >= ROSTER_SHOWN || x < 0 || x >= ROSTER_W)
            return null;
        return rosterPlaces().get(rosterTop + row);
    }

    /** The body of the creature on the roster row under the cursor, as last seen, with its jar if it rests in one; none off the rows or their plates. */
    private @Nullable KeptCreatureTooltip keptCreature(int mouseX, int mouseY)
    {
        if (!menu.rosterShown() || kept.isHovered())
            return null;
        var place = rosterRow(mouseX, mouseY);
        if (place == null || renaming == place || releases.get(place).isHovered() || confirms.get(place).isHovered() || cancels.get(place).isHovered()
            || renames.get(place).isHovered() || keptWrites.get(place).visible && keptWrites.get(place).isHovered())
            return null;
        var sighting = keptLine(place).flatMap(AbominationRoster.Kept::seen).orElse(null);
        if (sighting == null)
            return null;
        var body = keptBody(sighting.design(), sighting.wound());
        if (body == null)
            return null;
        // Its hide shows the marks cut into it, as it would in the world
        var graven = keptLine(place).map(AbominationRoster.Kept::graven).orElse(List.of());
        if (graven.isEmpty())
            body.removeAttached(GravenHide.SHOWN);
        else
            body.setAttached(GravenHide.SHOWN, new BodyMarks(graven));
        return new KeptCreatureTooltip(body, sighting.jarred() ? GlassJarItem.picturing(sighting.design()) : ItemStack.EMPTY);
    }

    /** A body formed from a design, its hide torn to this wound stage, made once per creature while the screen is open. */
    private @Nullable Abomination keptBody(AbominationDesign design, int wound)
    {
        long key = (design.seed() * 31 + design.pack()) * 31 + design.partBits();
        var body = keptBodies.get(key);
        if (body == null)
        {
            if (minecraft.level == null)
                return null;
            body = Abomination.typeOf(design.size()).create(minecraft.level, EntitySpawnReason.LOAD);
            if (body == null)
                return null;
            // Its render state reads an id, which only joining a world would give it
            body.setId(-0x0A6B - keptBodies.size());
            body.form(design, null);
            keptBodies.put(key, body);
        }
        body.setHealth(body.getMaxHealth() * woundShare(wound));
        return body;
    }

    /** A share of health that shows this wound stage: whole at the top, then just under each threshold. */
    private static float woundShare(int wound)
    {
        return wound <= 0 ? 1 : AbominationBalance.WOUND_STAGES[Math.min(wound, AbominationBalance.WOUND_STAGES.length) - 1] - 0.01F;
    }

    /** A row's blood, kind and whole status, which its line may have had to cut short. */
    private List<Component> rosterTooltip(int mouseX, int mouseY)
    {
        var place = rosterRow(mouseX, mouseY);
        if (place == null)
            return List.of();
        var line = keptLine(place);
        var lines = new ArrayList<Component>();
        line.flatMap(AbominationRoster.Kept::seen).ifPresent(sighting ->
        {
            lines.add(kind(sighting.design()));
            lines.add(Component.translatable(MODID + ".blood." + sighting.design().blood().getSerializedName()));
        });
        lines.add(status(place, line));
        if (place.watch())
            lines.add(Component.translatable(MODID + ".organ.roster.watch.desc"));
        line.ifPresent(kept ->
        {
            for (var mark : kept.graven())
                lines.add(Component.translatable(MODID + ".organ.roster.graven", RuneText.describe(mark)).withColor(KNOWN_COLOR));
        });
        return lines;
    }

    private Optional<AbominationRoster.Kept> keptLine(RosterPlace place)
    {
        return menu.getKept().stream().filter(line -> line.place() == place).findFirst();
    }

    private static Component kind(AbominationDesign design)
    {
        return Component.translatable(MODID + ".organ.roster.kind", sizeName(design.size()),
                Component.translatable(design.form().translationKey()), BodyShape.roleOf(design));
    }

    private static Component sizeName(FrameSize size)
    {
        return Component.translatable(MODID + ".abomination.size." + size.getSerializedName());
    }

    private static Component status(RosterPlace place, Optional<AbominationRoster.Kept> line)
    {
        if (line.isEmpty())
            return Component.translatable(MODID + ".organ.roster." + (place.watch() ? "watch.empty" : "empty"));
        if (line.get().fallow())
            return Component.translatable(MODID + ".organ.roster.fallow");
        var seen = line.get().seen();
        if (seen.isEmpty())
            return Component.translatable(MODID + ".organ.roster.unseen");
        var sighting = seen.get();
        if (sighting.jarred())
            return Component.translatable(MODID + ".organ.roster.jarred");
        if (sighting.borrower().isPresent())
            return line.get().borrower().isEmpty() ? Component.translatable(MODID + ".organ.roster.lent.mate")
                    : Component.translatable(MODID + ".organ.roster.lent", line.get().borrower());
        var pos = sighting.pos();
        var dimension = sighting.dimension().identifier();
        return Component.translatable(MODID + ".organ.roster.loose", pos.getX(), pos.getY(), pos.getZ(),
                Component.translatableWithFallback(MODID + ".dimension." + dimension.getNamespace() + "." + dimension.getPath(), dimension.getPath()));
    }

    /** Lilac at rest in a jar, teal loose and its maker's to call, gold with a mate, muted when nothing is known. */
    private static int statusColor(Optional<AbominationRoster.Kept> line)
    {
        if (line.map(AbominationRoster.Kept::fallow).orElse(false))
            return KNOWN_COLOR;
        var seen = line.flatMap(AbominationRoster.Kept::seen);
        if (seen.isEmpty())
            return MUTED_COLOR;
        if (seen.get().jarred())
            return KNOWN_COLOR;
        return seen.get().borrower().isPresent() ? ACTIVE_COLOR : FRONTIER_COLOR;
    }

    // The whisper: the first thing keeping the making from playing, and how many more there are, all of them listed when it is hovered

    private void extractWhisper(GuiGraphicsExtractor graphics)
    {
        String key;
        int color;
        var refusals = refusalKeys();
        if (menu.playing())
        {
            key = menu.holding() ? "held" : menu.playingBlood() == BloodTier.MAKER ? "plays" : "plays_font";
            color = menu.holding() ? LACK_COLOR : ACTIVE_COLOR;
        }
        else if (refusals.isEmpty())
        {
            key = menu.frame().isEmpty() ? "lesson" : menu.writing() ? "ready_write" : menu.fontBlood().tier() == BloodTier.MAKER ? "ready" : "ready_font";
            color = FRONTIER_COLOR;
        }
        else
        {
            key = refusals.getFirst();
            color = guidance(key) ? MUTED_COLOR : LACK_COLOR;
        }
        var more = menu.playing() || refusals.size() < 2 ? "" : " " + Component.translatable(MODID + ".organ.whisper.more", refusals.size() - 1).getString();
        int room = PANEL_W - 2 * PAD - font.width(more);
        var line = font.plainSubstrByWidth(ResearchScreen.marked(Component.translatable(MODID + ".organ.whisper." + key), color).getString(), room);
        int x = leftPos + (PANEL_W - font.width(line) - font.width(more)) / 2;
        graphics.text(font, line, x, topPos + WHISPER_Y, color, false);
        graphics.text(font, more, x + font.width(line), topPos + WHISPER_Y, MUTED_COLOR, false);
    }

    /** Steps still to take rather than mistakes, told muted. */
    private static boolean guidance(String key)
    {
        return key.equals("no_frame") || key.equals("no_jar") || key.equals("no_leather");
    }

    /** Everything keeping the making from being played, in the order a maker would put them right. */
    private List<String> refusalKeys()
    {
        int refusals = menu.refusals();
        var keys = new ArrayList<String>();
        if (menu.playing() || refusals == 0)
            return keys;
        if ((refusals & AmalgamationOrganTile.REFUSE_NOT_RESEARCHED) != 0)
            keys.add("not_researched");
        if ((refusals & AmalgamationOrganTile.REFUSE_NO_FONT) != 0)
            keys.add("no_font");
        if ((refusals & AmalgamationOrganTile.REFUSE_NO_FRAME) != 0)
            keys.add("no_frame");
        if ((refusals & AmalgamationOrganTile.REFUSE_STRAY_REAGENT) != 0)
            keys.add("stray_reagent");
        if ((refusals & AmalgamationOrganTile.REFUSE_UNKNOWN_SHAPE) != 0)
            keys.add("unknown_shape");
        Arrays.stream(Refusal.values()).filter(refusal -> (refusals & bit(refusal)) != 0).forEach(refusal -> keys.add(refusal.name().toLowerCase(Locale.ROOT)));
        if ((refusals & AmalgamationOrganTile.REFUSE_NO_JAR) != 0 && (!menu.frame().isEmpty() || keys.isEmpty()))
            keys.add("no_jar");
        if ((refusals & AmalgamationOrganTile.REFUSE_NO_LEATHER) != 0)
            keys.add("no_leather");
        return keys;
    }
}
