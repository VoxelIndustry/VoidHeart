package net.voxelindustry.voidheart.common.content.abomination.organ;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDeaths;
import net.voxelindustry.voidheart.common.content.abomination.AbominationLegacy;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameItem;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.abomination.ReagentItem;
import net.voxelindustry.voidheart.common.content.abomination.RosterPlace;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreWriting;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile.*;

/**
 * The organ's frame, reagent and jar slots beside the player's inventory, with its calling, stops, seed and the making under way. Each viewer is told what keeps them
 * from playing it, as research and the creatures they keep differ between players.
 */
public class AmalgamationOrganMenu extends AbstractContainerMenu
{
    public static final int FRAME_X     = 14;
    public static final int FRAME_Y     = 38;
    public static final int REAGENT_X   = 50;
    public static final int REAGENT_Y   = 38;
    /** Reagent slots per row: four, then three under them. */
    public static final int REAGENT_ROW = 4;
    public static final int JAR_X       = 128;
    public static final int JAR_Y       = 38;
    public static final int INVENTORY_X = 43;
    public static final int INVENTORY_Y = 150;
    public static final int HOTBAR_GAP  = 4;
    public static final int SLOT        = 18;

    private static final int PLAYER_SLOTS = 36;

    @Getter
    private final BlockPos                     pos;
    private final Container                    organ;
    private final ContainerData                data;
    /** The viewer's creatures as their roster last saw them when the screen opened; empty on the server. */
    @Getter
    private final List<AbominationRoster.Kept> kept;
    /** The places the viewer may fill; none on the server. */
    @Getter
    private final Set<RosterPlace>             open;
    /** The creatures the viewer has lost, newest first; none on the server. */
    @Getter
    @Setter
    private List<AbominationLegacy.Entry>      legacy;
    /** What the client shows where the organ's slots are, which neither draw nor take clicks under a list. */
    @Getter
    @Setter
    private Page                               page = Page.MAKING;

    public enum Page
    {
        MAKING,
        /** The creatures the viewer keeps. */
        KEPT,
        /** Those they have lost. */
        LEGACY,
        /** The life of one of the lost, over the whole panel, the viewer's own slots included. */
        LIFE
    }

    public AmalgamationOrganMenu(int containerId, Inventory inventory, BlockPos pos)
    {
        this(containerId, inventory, new OrganOpening(pos, List.of(), Set.of(), List.of()));
    }

    public AmalgamationOrganMenu(int containerId, Inventory inventory, OrganOpening opening)
    {
        super(AbominationContent.AMALGAMATION_ORGAN_MENU, containerId);
        this.pos = opening.pos();
        this.kept = new ArrayList<>(opening.kept());
        this.open = opening.open();
        this.legacy = opening.legacy();
        var level = inventory.player.level();
        var tile = !level.isClientSide() && level.getBlockEntity(pos) instanceof AmalgamationOrganTile found ? found : null;
        this.organ = tile != null ? tile : new SimpleContainer(SLOTS);
        if (tile != null && inventory.player instanceof ServerPlayer viewer)
        {
            var shared = tile.data();
            this.data = new ContainerData()
            {
                @Override
                public int get(int index)
                {
                    if (index == DATA_REFUSALS)
                        return tile.refusalsFor(viewer) & 0xFFFF;
                    if (index == DATA_REFUSALS_HIGH)
                        return tile.refusalsFor(viewer) >>> 16;
                    if (index == DATA_STATE)
                        return shared.get(index) | tile.viewerState(viewer);
                    return shared.get(index);
                }

                @Override
                public void set(int index, int value)
                {
                }

                @Override
                public int getCount()
                {
                    return DATA_COUNT;
                }
            };
        }
        else
            this.data = new SimpleContainerData(DATA_COUNT);

        addSlot(new Slot(organ, FRAME, FRAME_X, FRAME_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return !playing() && stack.getItem() instanceof FrameItem;
            }

            @Override
            public boolean isActive()
            {
                return makingShown();
            }

            @Override
            public boolean mayPickup(Player player)
            {
                return !playing();
            }
        });
        for (int index = 0; index < REAGENTS; index++)
        {
            int reagent = index;
            addSlot(new Slot(organ, REAGENT + index, REAGENT_X + index % REAGENT_ROW * SLOT, REAGENT_Y + index / REAGENT_ROW * SLOT)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return !playing();
                }

                @Override
                public boolean mayPickup(Player player)
                {
                    return !playing();
                }

                @Override
                public boolean isActive()
                {
                    return makingShown() && (reagent < reagentSlots() || hasItem());
                }
            });
        }

        addSlot(new Slot(organ, JAR, JAR_X, JAR_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return !playing() && AmalgamationOrganTile.isEmptyJar(stack);
            }

            @Override
            public boolean mayPickup(Player player)
            {
                return !playing();
            }

            @Override
            public int getMaxStackSize()
            {
                return 1;
            }

            @Override
            public boolean isActive()
            {
                return makingShown() && (hasItem() || !writing());
            }
        });

        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new PackSlot(inventory, column + row * 9 + 9, INVENTORY_X + column * SLOT, INVENTORY_Y + row * SLOT));
        for (int column = 0; column < 9; column++)
            addSlot(new PackSlot(inventory, column, INVENTORY_X + column * SLOT, INVENTORY_Y + 3 * SLOT + HOTBAR_GAP));

        addDataSlots(data);
    }

    private final class PackSlot extends Slot
    {
        private PackSlot(Container container, int index, int x, int y)
        {
            super(container, index, x, y);
        }

        @Override
        public boolean isActive()
        {
            return !lifeShown();
        }
    }

    public boolean lifeShown()
    {
        return page == Page.LIFE;
    }

    public boolean rosterShown()
    {
        return page == Page.KEPT;
    }

    public boolean legacyShown()
    {
        return page == Page.LEGACY;
    }

    public boolean makingShown()
    {
        return page == Page.MAKING;
    }

    /** Shows a new name on a creature's line of the roster, as the server gives it; a line with no sighting has nowhere to show it. */
    public void renameKept(RosterPlace place, String name)
    {
        var clean = AbominationRoster.cleanName(name);
        kept.replaceAll(line -> line.place() == place && line.seen().isPresent()
                                ? new AbominationRoster.Kept(place, line.seen().map(seen -> seen.named(clean)), line.borrower(), line.graven(), line.fallow()) : line);
    }

    /** Drops a dismissed creature's line from the roster shown, as the server frees its place. */
    public void forgetKept(RosterPlace place)
    {
        kept.removeIf(line -> line.place() == place);
    }

    /** How many reagent slots the frame laid opens, a Small frame's three while none is laid. */
    public int reagentSlots()
    {
        return organ.getItem(FRAME).getItem() instanceof FrameItem frame ? frame.size().slots() : FrameSize.SMALL.slots();
    }

    public boolean playing()
    {
        return (data.get(DATA_STATE) & 3) != 0;
    }

    public boolean holding()
    {
        return (data.get(DATA_STATE) & 3) == 2;
    }

    public boolean viewerMakes()
    {
        return (data.get(DATA_STATE) & STATE_VIEWER_MAKES) != 0;
    }

    /** Whether the viewer has studied how to stand a body upright, and so may turn the shape plate. */
    public boolean viewerStandsBodies()
    {
        return (data.get(DATA_STATE) & AmalgamationOrganTile.STATE_VIEWER_STANDS) != 0;
    }

    /** Whether the viewer has studied how to write a soldier's score. */
    public boolean viewerWrites()
    {
        return (data.get(DATA_STATE) & AmalgamationOrganTile.STATE_VIEWER_WRITES) != 0;
    }

    /** Whether what is laid would be written out as a soldier's score rather than played. */
    public boolean writing()
    {
        return calling() == Calling.SOLDIER && !playing() && !(frame().isEmpty() && refusals() == 0);
    }

    /** The blood the making under way is made with. */
    public net.voxelindustry.voidheart.common.content.abomination.BloodTier playingBlood()
    {
        var tiers = net.voxelindustry.voidheart.common.content.abomination.BloodTier.values();
        return tiers[Math.clamp(data.get(DATA_STATE) >> 2 & 3, 0, tiers.length - 1)];
    }

    public int ranks()
    {
        return data.get(DATA_RANKS);
    }

    public float hymn()
    {
        int total = data.get(DATA_TOTAL);
        return total <= 0 ? 0 : Math.clamp(data.get(DATA_TICK) / (float) total, 0, 1);
    }

    public int hymnTicks()
    {
        return data.get(DATA_TOTAL);
    }

    public int draughts()
    {
        return data.get(DATA_DRAUGHTS);
    }

    public int draughtsNeeded()
    {
        return data.get(DATA_DRAUGHTS_NEEDED);
    }

    public int essence()
    {
        return data.get(DATA_ESSENCE);
    }

    public int essenceNeeded()
    {
        return data.get(DATA_ESSENCE_NEEDED);
    }

    public float held()
    {
        return Math.clamp(data.get(DATA_HELD) / (float) net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.HOLD_TICKS, 0, 1);
    }

    public int refusals()
    {
        // Each half travels as a short, read back sign-extended
        return data.get(DATA_REFUSALS) & 0xFFFF | (data.get(DATA_REFUSALS_HIGH) & 0xFFFF) << 16;
    }

    public long seed()
    {
        return data.get(DATA_SEED_LOW) & 0x7FFF | (long) (data.get(DATA_SEED_HIGH) & 0x7FFF) << 15;
    }

    public Calling calling()
    {
        var callings = Calling.values();
        return callings[Math.clamp(data.get(DATA_CALLING), 0, callings.length - 1)];
    }

    public BodyShape shape()
    {
        return data.get(AmalgamationOrganTile.DATA_SHAPE) == BodyShape.BIPED.ordinal() ? BodyShape.BIPED : BodyShape.BEAST;
    }

    /** The bottled blood standing in the font, empty when it holds none. */
    public FontBlood fontBlood()
    {
        return AmalgamationOrganTile.fontBloodOf(data.get(AmalgamationOrganTile.DATA_FONT));
    }

    public int fontDraughts()
    {
        return AmalgamationOrganTile.fontDraughtsOf(data.get(AmalgamationOrganTile.DATA_FONT));
    }

    public ItemStack jar()
    {
        return organ.getItem(JAR);
    }

    public boolean hasStop(OrganStop stop)
    {
        return (data.get(DATA_STOPS) & 1 << stop.ordinal()) != 0;
    }

    /** The making the slots describe as the screen sees it, for its preview, or null without a frame or with a stray item laid. */
    public @Nullable AbominationDesign laidDesign()
    {
        if (!(organ.getItem(FRAME).getItem() instanceof FrameItem frame))
            return null;
        var parts = new ArrayList<AbominationPart>();
        net.voxelindustry.voidheart.common.content.glebe.Genome graft = null;
        for (int slot = REAGENT; slot < JAR; slot++)
        {
            var stack = organ.getItem(slot);
            if (stack.isEmpty())
                continue;
            var part = AbominationPart.ofReagent(stack);
            if (part == null)
                return null;
            // A scion's strain is the graft's, as the organ reads it; a second scion is a second graft, which the rules refuse
            if (part == AbominationPart.GRAFT)
            {
                if (graft != null)
                    return null;
                graft = net.voxelindustry.voidheart.common.content.glebe.ScionItem.genome(stack);
            }
            parts.add(part);
        }
        var stops = EnumSet.noneOf(OrganStop.class);
        for (var stop : OrganStop.values())
            if (hasStop(stop))
                stops.add(stop);
        return new AbominationDesign(frame.size(), frame.form(), fontBlood().tier(), parts, stops, calling(), seed(), graft, shape());
    }

    public ItemStack frame()
    {
        return organ.getItem(FRAME);
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (id >= AmalgamationOrganTile.BUTTON_DISMISS && id < AmalgamationOrganTile.BUTTON_DISMISS + RosterPlace.values().length)
        {
            if (player instanceof ServerPlayer viewer)
                dismiss(viewer, RosterPlace.values()[id - AmalgamationOrganTile.BUTTON_DISMISS]);
            return true;
        }
        if (id >= AmalgamationOrganTile.BUTTON_WRITE && id < AmalgamationOrganTile.BUTTON_WRITE + RosterPlace.values().length)
        {
            if (player instanceof ServerPlayer viewer)
                AbominationRoster.get(viewer.level().getServer()).keptBy(viewer.getUUID(), RosterPlace.values()[id - AmalgamationOrganTile.BUTTON_WRITE])
                        .flatMap(AbominationRoster.get(viewer.level().getServer())::lastSeen)
                        .ifPresent(seen -> ScoreWriting.write(viewer, seen.design(), seen.name().orElse(""), pos));
            return true;
        }
        if (player instanceof ServerPlayer serverPlayer && organ instanceof AmalgamationOrganTile tile)
            tile.press(serverPlayer, id);
        return true;
    }

    /** Lays a design in the organ again from what the viewer carries, see {@link AmalgamationOrganTile#layAgain}. */
    void layAgain(ServerPlayer viewer, AbominationDesign design)
    {
        if (organ instanceof AmalgamationOrganTile tile)
            tile.layAgain(viewer, design);
    }

    /** Frees one of the viewer's places and ends its creature: now if it is loaded anywhere, else the moment it or its jar is found. */
    private static void dismiss(ServerPlayer viewer, RosterPlace place)
    {
        var server = viewer.level().getServer();
        var roster = AbominationRoster.get(server);
        // Told now, wherever its body is; one lying fallow already died, as did one still toppling or unloaded as it did, whose loss is listed
        boolean alive = roster.keptBy(viewer.getUUID(), place)
                .filter(body -> !roster.isFallow(body) && AbominationLegacy.get(server).find(viewer.getUUID(), body).isEmpty()).isPresent();
        var seen = roster.keptBy(viewer.getUUID(), place).flatMap(roster::lastSeen);
        roster.keptBy(viewer.getUUID(), place).ifPresent(body ->
        {
            // Told before its place is freed, which forgets what it remembers
            if (alive)
            {
                var name = seen.flatMap(AbominationRoster.Sighting::name);
                var cause = AbominationDeaths.dismissed(AbominationDeaths.called(place.size(), name.orElse("")));
                seen.ifPresentOrElse(last -> AbominationDeaths.lost(server, viewer.getUUID(), body, last.design(), name, last.born(), cause),
                        () -> AbominationDeaths.announce(server, viewer.getUUID(), cause));
            }
            roster.dismiss(viewer.getUUID(), place);
            for (var level : server.getAllLevels())
                if (level.getEntity(body) instanceof Abomination creature)
                    creature.dieIfDismissed(level);
        });
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem() || playing())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        var copy = stack.copy();
        if (index < SLOTS)
        {
            if (!moveItemStackTo(stack, SLOTS, SLOTS + PLAYER_SLOTS, true))
                return ItemStack.EMPTY;
        }
        else if (AmalgamationOrganTile.isEmptyJar(stack))
        {
            if (!moveItemStackTo(stack, JAR, JAR + 1, false))
                return ItemStack.EMPTY;
        }
        else if (stack.getItem() instanceof FrameItem)
        {
            if (!moveItemStackTo(stack, FRAME, FRAME + 1, false))
                return ItemStack.EMPTY;
        }
        else if (AbominationPart.ofReagent(stack) != null)
        {
            if (!moveOne(stack))
                return ItemStack.EMPTY;
        }
        else if (index < SLOTS + 27)
        {
            if (!moveItemStackTo(stack, SLOTS + 27, SLOTS + PLAYER_SLOTS, false))
                return ItemStack.EMPTY;
        }
        else if (!moveItemStackTo(stack, SLOTS, SLOTS + 27, false))
            return ItemStack.EMPTY;

        if (stack.isEmpty())
            slot.setByPlayer(ItemStack.EMPTY);
        else
            slot.setChanged();
        if (stack.getCount() == copy.getCount())
            return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return copy;
    }

    /** Lays one reagent in the first open slot that is empty, since a making only plays one of each. */
    private boolean moveOne(ItemStack stack)
    {
        for (int index = REAGENT; index < REAGENT + reagentSlots(); index++)
        {
            var slot = slots.get(index);
            if (!slot.hasItem())
            {
                slot.setByPlayer(stack.split(1));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return organ.stillValid(player);
    }
}
