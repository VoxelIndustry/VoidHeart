package net.voxelindustry.voidheart.common.content.trawler;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryCoreBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.works.Drawing;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The crown of a World Trawler. Every few ticks it looks for its cage and the formed armillary under it, setting the cage's blocks to their pieces
 * when all stand and loose again when one goes. It keeps the trawler's hold, where a harvest lands and hoppers may only draw from, and its anchor bay,
 * which makes an anchor from Ravenous Gold, void pearls and an azurium bundle, then charges it with the Contravoid relays bring. A bubble it has hauled
 * comes apart in the armillary's rings into the hold, see {@link TrawlHauls#tickHarvest}.
 * <p>
 * A trawler only answers to the last anchor it made, see {@link AnchorCharge}.
 */
public class TrawlerCrownTile extends TileBase implements WorldlyContainer, IEssenceReceiver
{
    public static final int HOLD_SLOTS = 27;
    public static final int GOLD       = HOLD_SLOTS;
    /** The first of the pearl slots: a void pearl doesn't stack, so each one the anchor needs lies in its own. */
    public static final int PEARLS      = HOLD_SLOTS + 1;
    public static final int PEARL_SLOTS = TrawlBalance.ANCHOR_PEARLS;
    public static final int BUNDLE     = PEARLS + PEARL_SLOTS;
    public static final int ANCHOR     = BUNDLE + 1;
    public static final int SLOTS      = ANCHOR + 1;

    /** How far the anchor being made has got, in thousandths. */
    public static final int DATA_MAKING  = 0;
    /** The {@link Problem} keeping the cage from forming. */
    public static final int DATA_PROBLEM = 1;
    /** 1 while an anchor it made is out of the bay. */
    public static final int DATA_OUT     = 2;
    /** 0 with no harvest, 1 while a bubble comes apart in the rings, 2 while it waits for room in the hold. */
    public static final int DATA_HARVEST = 3;
    public static final int DATA_COUNT   = 4;

    private static final int[] HOLD = IntStream.range(0, HOLD_SLOTS).toArray();

    /** Why the cage stands unformed, if it does. */
    public enum Problem
    {
        NONE,
        /** Cage blocks are missing around the crown. */
        INCOMPLETE,
        /** No formed armillary stands under it. */
        NO_ARMILLARY,
        /** Built in the void's dungeons or the Daedalus, where it would be one more way out. */
        IN_DUNGEON;

        public String key()
        {
            return MODID + ".trawler.problem." + name().toLowerCase(Locale.ROOT);
        }

        public static Problem byOrdinal(int ordinal)
        {
            var values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NONE;
        }
    }

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

    private boolean formed;
    private Problem problem = Problem.INCOMPLETE;
    private int     making;
    /**
     * Tells this crown from one built later in its place, whose serials start over; null for a crown from before crowns were told apart, until it
     * makes its next anchor.
     */
    private @Nullable UUID identity = UUID.randomUUID();
    /** Counted up with each anchor made; the trawler only answers to the anchor carrying the last one. */
    private int     serial;
    /** The serial of the last anchor hauled home, spent with its bubble, so it is no longer out. */
    private int     spentSerial;
    /** Whether the last anchor made has left the bay. */
    private boolean anchorOut;
    private long    previewUntil;
    /** The theme of the bubble coming apart in the rings, or -1 when none is; with how far it has got, kept for clients to draw. */
    private int     globeTheme = -1;
    private int     globeDone;
    private boolean globeWaiting;
    /** The hauled dungeon in small, breaking up in the bubble, or null without a harvest or once it has come apart. */
    private @Nullable HarvestMiniature globeMiniature;
    /** Client only: the server's game time as it sent {@link #globeDone}. */
    private long globeSyncedAt;

    // Server only
    private boolean checkRequested = true;
    /** The game time the harvest was last worked at, or -1 before the first since the crown loaded. */
    private long    harvestedAt    = -1;

    private final ContainerData data = new ContainerData()
    {
        @Override
        public int get(int index)
        {
            return switch (index)
            {
                case DATA_MAKING -> making * 1000 / TrawlBalance.ANCHOR_TICKS;
                case DATA_PROBLEM -> problem.ordinal();
                case DATA_OUT -> anchorOut ? 1 : 0;
                case DATA_HARVEST -> globeTheme < 0 ? 0 : globeWaiting ? 2 : 1;
                default -> 0;
            };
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

    public TrawlerCrownTile(BlockPos pos, BlockState state)
    {
        super(TrawlerContent.TRAWLER_CROWN_TILE, pos, state);
    }

    /**
     * The crown of the cage a block here belongs to, or could: the first crown among every place it could stand, preferring a formed one.
     */
    public static @Nullable TrawlerCrownTile crownOf(Level level, BlockPos part)
    {
        TrawlerCrownTile found = null;
        for (var crown : TrawlerLayout.crownsAround(part))
        {
            if (level.getBlockEntity(crown) instanceof TrawlerCrownTile tile)
            {
                if (tile.formed)
                    return tile;
                if (found == null)
                    found = tile;
            }
        }
        return found;
    }

    public ContainerData data()
    {
        return data;
    }

    public boolean isFormed()
    {
        return formed;
    }

    public Problem getProblem()
    {
        return problem;
    }

    public boolean isAnchorOut()
    {
        return anchorOut;
    }

    public int getSerial()
    {
        return serial;
    }

    /** How far the anchor being made has got, from 0 to 1, or 0 when none is. */
    public float makingProgress()
    {
        return making / (float) TrawlBalance.ANCHOR_TICKS;
    }

    /** @return the theme of the bubble coming apart in the rings, or -1 */
    public int globeTheme()
    {
        return globeTheme;
    }

    /** @return ticks the bubble in the rings has been coming apart for, counted on by the client from the last sync */
    public int globeDone()
    {
        if (level == null || !level.isClientSide() || globeTheme < 0 || globeWaiting)
            return globeDone;
        return (int) Math.clamp(globeDone + Math.max(0, level.getGameTime() - globeSyncedAt), 0, TrawlBalance.HARVEST_TICKS);
    }

    /** @return the hauled dungeon in small, or null without a harvest or once it has come apart */
    public @Nullable HarvestMiniature globeMiniature()
    {
        return globeMiniature;
    }

    /** Whether the bubble in the rings has come apart and waits for room in the hold. */
    public boolean isGlobeWaiting()
    {
        return globeWaiting;
    }

    public boolean isPreviewActive()
    {
        return !formed && level != null && level.getGameTime() < previewUntil;
    }

    /** The armillary's core this trawler stands over. */
    public BlockPos corePos()
    {
        return TrawlerLayout.coreUnder(worldPosition);
    }

    public @Nullable ArmillaryTile armillary()
    {
        return level != null && level.getBlockEntity(corePos()) instanceof ArmillaryTile armillary ? armillary : null;
    }

    public void requestCheck()
    {
        checkRequested = true;
    }

    // Use

    /**
     * Opens the trawler for its armillary's owner and their covenant. While the cage is incomplete it shows what is still to build instead.
     */
    public InteractionResult use(Player player)
    {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel))
            return InteractionResult.SUCCESS;
        checkStructure();
        if (!formed)
        {
            previewUntil = level.getGameTime() + TrawlBalance.PREVIEW_TICKS;
            sync();
            serverPlayer.sendOverlayMessage(Component.translatable(problem.key()));
            return InteractionResult.SUCCESS;
        }
        var armillary = armillary();
        if (armillary == null || !armillary.mayCommand(serverPlayer))
        {
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".trawler.not_yours"));
            return InteractionResult.SUCCESS;
        }
        serverPlayer.openMenu(new ExtendedMenuProvider<BlockPos>()
        {
            @Override
            public BlockPos getScreenOpeningData(ServerPlayer player)
            {
                return worldPosition;
            }

            @Override
            public Component getDisplayName()
            {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
            {
                return new TrawlerMenu(containerId, inventory, worldPosition);
            }
        });
        return InteractionResult.SUCCESS;
    }

    /** Whether a player may take from and fill the trawler: its armillary's owner and their covenant. */
    public boolean mayWork(Player player)
    {
        var armillary = armillary();
        return formed && player instanceof ServerPlayer serverPlayer && armillary != null && armillary.mayCommand(serverPlayer);
    }

    // Ticking

    public void tickServer()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return;
        if (checkRequested || serverLevel.getGameTime() % TrawlBalance.STRUCTURE_INTERVAL == 0)
            checkStructure();
        if (formed)
            makeAnchor(serverLevel);
        else if (making > 0)
            making = 0;

        if (formed)
            harvest(serverLevel);

        boolean out = serial > 0 && serial != spentSerial && !holdsCurrentAnchor();
        if (out != anchorOut)
        {
            anchorOut = out;
            setChanged();
            sync();
        }
    }

    private void checkStructure()
    {
        checkRequested = false;
        var found = findProblem();
        if (found != problem)
        {
            problem = found;
            setChanged();
        }
        boolean complete = found == Problem.NONE;
        if (complete == formed)
        {
            if (formed)
            {
                setParts(true);
                // Those who come up to one raised before this was asked, or without them
                if (level instanceof ServerLevel server)
                    Milestone.TRAWLER_FORMED.reachNear(server, Vec3.atCenterOf(worldPosition), 16);
            }
            return;
        }
        formed = complete;
        previewUntil = 0;
        setParts(formed);
        if (getBlockState().getValue(TrawlerCrownBlock.FORMED) != formed)
            level.setBlock(worldPosition, getBlockState().setValue(TrawlerCrownBlock.FORMED, formed), Block.UPDATE_CLIENTS);
        level.playSound(null, worldPosition, formed ? SoundEvents.RESPAWN_ANCHOR_SET_SPAWN : SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS,
                0.8F, formed ? 0.6F : 0.8F);
        if (formed && level instanceof ServerLevel server)
        {
            var armillary = armillary();
            Milestone.TRAWLER_FORMED.reach(server.getServer(), armillary == null ? null : armillary.getOwner());
            Milestone.TRAWLER_FORMED.reachNear(server, Vec3.atCenterOf(worldPosition), 16);
        }
        setChanged();
        sync();
    }

    private Problem findProblem()
    {
        var dimension = level.dimension();
        if (dimension.equals(VoidDungeons.WORLD_KEY) || dimension.equals(VoidDaedalus.WORLD_KEY))
            return Problem.IN_DUNGEON;
        for (var part : TrawlerLayout.parts())
        {
            if (!(level.getBlockState(worldPosition.offset(part.offset())).getBlock() instanceof TrawlPartBlock block) || block.kind() != part.kind())
                return Problem.INCOMPLETE;
        }
        var core = level.getBlockState(corePos());
        if (!core.is(VoidHeartBlocks.ARMILLARY_CORE) || !core.getValue(ArmillaryCoreBlock.FORMED))
            return Problem.NO_ARMILLARY;
        return Problem.NONE;
    }

    /** Shows each block of the cage as its piece while formed, or sets them loose again. Only blocks whose state changes are touched. */
    private void setParts(boolean formed)
    {
        for (var part : TrawlerLayout.parts())
        {
            var pos = worldPosition.offset(part.offset());
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TrawlPartBlock block) || block.kind() != part.kind())
                continue;
            var shown = formed ? TrawlPartBlock.Part.of(part.piece()) : TrawlPartBlock.Part.LOOSE;
            var facing = formed ? part.facing() : Direction.NORTH;
            if (state.getValue(TrawlPartBlock.PART) != shown || state.getValue(TrawlPartBlock.FACING) != facing)
                level.setBlock(pos, state.setValue(TrawlPartBlock.PART, shown).setValue(TrawlPartBlock.FACING, facing), Block.UPDATE_CLIENTS);
        }
    }

    // The harvest

    private static final int GLOBE_SAVE_TICKS = 20;

    /**
     * Takes the harvest of a bubble this trawler hauled, as it comes apart in the rings, into the hold. Clients count its ticks themselves, so it is only
     * synced, miniature and all, when it starts, ends, waits or jumps, or when the crown stood unticked a while, as
     * clients still in sight of it counted on.
     */
    private void harvest(ServerLevel level)
    {
        var harvest = TrawlHauls.tickHarvest(this, level);
        int theme = harvest == null ? -1 : harvest.address().theme().id();
        int done = harvest == null ? 0 : harvest.done();
        boolean waiting = harvest != null && harvest.isWaiting();
        boolean changed = theme != globeTheme || waiting != globeWaiting || harvest != null && !waiting && done != globeDone + 1;
        long now = level.getGameTime();
        changed |= harvest != null && !waiting && (harvestedAt < 0 || now > harvestedAt + 1);
        harvestedAt = now;
        // A bubble hauled home took its anchor with it
        if (harvest != null && globeTheme < 0)
            spentSerial = serial;
        if (harvest == null || waiting)
            globeMiniature = null;
        else if (globeMiniature == null || theme != globeTheme || done < globeDone)
        {
            globeMiniature = HarvestMiniature.of(VoidDungeons.plan(VoidDungeons.level(level.getServer()).getSeed(), harvest.address()));
            changed = true;
        }
        globeTheme = theme;
        globeDone = done;
        globeWaiting = waiting;
        if (harvest != null && now % GLOBE_SAVE_TICKS == 0)
            setChanged();
        if (changed)
        {
            setChanged();
            sync();
        }
    }

    // The anchor bay

    /**
     * Works on an anchor while the bay holds all it is made of and nothing waits where the anchor lands. Taking anything away starts it over.
     */
    private void makeAnchor(ServerLevel level)
    {
        if (!canMakeAnchor())
        {
            if (making > 0)
            {
                making = 0;
                setChanged();
            }
            return;
        }
        making++;
        if (making < TrawlBalance.ANCHOR_TICKS)
            return;

        making = 0;
        items.get(GOLD).shrink(TrawlBalance.ANCHOR_GOLD);
        for (int slot = PEARLS; slot < PEARLS + PEARL_SLOTS; slot++)
            items.get(slot).shrink(1);
        items.get(BUNDLE).shrink(TrawlBalance.ANCHOR_BUNDLES);
        items.set(ANCHOR, newAnchor());
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1F, 0.5F);
        setChanged();
        sync();
    }

    private boolean canMakeAnchor()
    {
        return items.get(ANCHOR).isEmpty()
               && items.get(GOLD).getCount() >= TrawlBalance.ANCHOR_GOLD && TrawlerMenu.isGold(items.get(GOLD))
               && pearlsLaid()
               && items.get(BUNDLE).getCount() >= TrawlBalance.ANCHOR_BUNDLES && TrawlerMenu.isBundle(items.get(BUNDLE));
    }

    private boolean pearlsLaid()
    {
        for (int slot = PEARLS; slot < PEARLS + PEARL_SLOTS; slot++)
        {
            if (!TrawlerMenu.isPearl(items.get(slot)))
                return false;
        }
        return true;
    }

    /** What the bay still lacks for an anchor, and whether a player's hoards hold any of it. */
    public enum Drawable
    {
        /** An anchor lies in the bay, or nothing is missing. */
        NOTHING_MISSING,
        /** Something is missing, and no hoard the player may draw on holds it. */
        NOT_HELD,
        HELD;

        public static Drawable byOrdinal(int ordinal)
        {
            var values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NOTHING_MISSING;
        }
    }

    /** Whether the player's hoard, or their covenant's if they may draw on it, holds something the bay lacks. */
    public Drawable drawable(ServerPlayer player)
    {
        if (!items.get(ANCHOR).isEmpty())
            return Drawable.NOTHING_MISSING;
        boolean gold = goldMissing() > 0;
        boolean pearls = pearlsMissing() > 0;
        boolean bundle = items.get(BUNDLE).isEmpty();
        if (!gold && !pearls && !bundle)
            return Drawable.NOTHING_MISSING;
        return Drawing.payable(player, kind -> gold && goldFits(kind) || pearls && TrawlerMenu.isPearl(kind.toStack()) || bundle && isSpareBundle(kind)) > 0
                ? Drawable.HELD : Drawable.NOT_HELD;
    }

    /**
     * Lays out what the bay lacks from the player's hoard, then their covenant's if they may draw on it, as much of it as they hold.
     *
     * @return whether anything was laid
     */
    public boolean drawMissing(ServerPlayer player)
    {
        if (!mayWork(player) || !items.get(ANCHOR).isEmpty())
            return false;
        boolean laid = false;
        for (var gold : Drawing.take(player, this::goldFits, null, goldMissing()).entrySet())
        {
            int count = items.get(GOLD).getCount() + gold.getValue().intValue();
            items.set(GOLD, gold.getKey().toStack(count));
            laid = true;
        }
        for (var pearls : Drawing.take(player, kind -> TrawlerMenu.isPearl(kind.toStack()), null, pearlsMissing()).entrySet())
        {
            long left = pearls.getValue();
            for (int slot = PEARLS; slot < PEARLS + PEARL_SLOTS && left > 0; slot++)
            {
                if (!items.get(slot).isEmpty())
                    continue;
                items.set(slot, pearls.getKey().toStack());
                left--;
            }
            laid = true;
        }
        if (items.get(BUNDLE).isEmpty())
        {
            // The smallest of a hoard does as well as any
            var smallest = Comparator.<ItemVariant>comparingInt(kind -> CrystalBundles.sizeOf(CrystalBundles.bundleOf(kind.toStack())).worth());
            for (var bundle : Drawing.take(player, TrawlerCrownTile::isSpareBundle, smallest, TrawlBalance.ANCHOR_BUNDLES).keySet())
            {
                items.set(BUNDLE, bundle.toStack(TrawlBalance.ANCHOR_BUNDLES));
                laid = true;
            }
        }
        if (!laid)
            return false;
        level.playSound(null, worldPosition, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.BLOCKS, 0.8F, 0.7F);
        setChanged();
        sync();
        return true;
    }

    private int goldMissing()
    {
        return Math.max(0, TrawlBalance.ANCHOR_GOLD - items.get(GOLD).getCount());
    }

    /** Whether that gold stacks with what lies in the bay, plain gold being laid in an empty one. */
    private boolean goldFits(ItemVariant kind)
    {
        var laid = items.get(GOLD);
        return laid.isEmpty() ? kind.equals(ItemVariant.of(VoidHeartItems.RAVENOUS_GOLD_INGOT)) : kind.matches(laid);
    }

    private int pearlsMissing()
    {
        return (int) IntStream.range(PEARLS, PEARLS + PEARL_SLOTS).filter(slot -> items.get(slot).isEmpty()).count();
    }

    /** A bundle grown into a habit is worth more than an anchor makes of it, so it is only ever laid by hand. */
    private static boolean isSpareBundle(ItemVariant kind)
    {
        var stack = kind.toStack();
        return TrawlerMenu.isBundle(stack) && !CrystalBundles.habitOf(stack).isHabit();
    }

    public static boolean isPearlSlot(int slot)
    {
        return slot >= PEARLS && slot < PEARLS + PEARL_SLOTS;
    }

    /** A new anchor from this trawler, leaving any older one dead. */
    public ItemStack newAnchor()
    {
        if (identity == null)
            identity = UUID.randomUUID();
        serial++;
        setChanged();
        if (level != null && level.getServer() != null)
            AnchorSerials.get(level.getServer()).made(identity, serial);
        var anchor = new ItemStack(TrawlerContent.TRAWL_ANCHOR);
        anchor.set(TrawlerContent.ANCHOR_CHARGE, new AnchorCharge(GlobalPos.of(level.dimension(), worldPosition), Optional.of(identity), serial, 0));
        return anchor;
    }

    /** Whether this is the last anchor the trawler made, the only one it answers to. */
    public boolean isCurrent(ItemStack stack)
    {
        var charge = stack.get(TrawlerContent.ANCHOR_CHARGE);
        return charge != null && answersTo(charge);
    }

    /** Whether this crown made that anchor, and made none since. */
    public boolean answersTo(AnchorCharge charge)
    {
        return charge.serial() == serial && Objects.equals(charge.crown().orElse(null), identity)
               && charge.trawler().equals(GlobalPos.of(level.dimension(), worldPosition));
    }

    private boolean holdsCurrentAnchor()
    {
        return isCurrent(items.get(ANCHOR));
    }

    /** Charges the anchor in the bay to this much Contravoid, for review. */
    public void chargeAnchor(int contravoid)
    {
        var anchor = items.get(ANCHOR);
        var charge = anchor.get(TrawlerContent.ANCHOR_CHARGE);
        if (charge == null)
            return;
        anchor.set(TrawlerContent.ANCHOR_CHARGE, charge.charged(contravoid));
        setChanged();
    }

    // Contravoid, through relays, into the anchor in the bay

    @Override
    public int spaceFor(EssenceType type)
    {
        if (type != EssenceRegistry.CONTRAVOID || !formed || !holdsCurrentAnchor())
            return 0;
        var charge = items.get(ANCHOR).get(TrawlerContent.ANCHOR_CHARGE);
        return charge == null ? 0 : TrawlBalance.MAX_CONTRAVOID - charge.contravoid();
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        var anchor = items.get(ANCHOR);
        var charge = anchor.get(TrawlerContent.ANCHOR_CHARGE);
        int before = charge.depth();
        anchor.set(TrawlerContent.ANCHOR_CHARGE, charge.charged(charge.contravoid() + taken));
        // A ring lights
        if (anchor.get(TrawlerContent.ANCHOR_CHARGE).depth() > before)
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8F, 0.5F + before * 0.15F);
        setChanged();
        return taken;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    /** Charging an anchor is a choice: Contravoid only goes in through a relay, never from a store or collector standing by. */
    @Override
    public boolean directlyFed()
    {
        return false;
    }

    // Container: the hold, then the bay

    @Override
    public int getContainerSize()
    {
        return SLOTS;
    }

    @Override
    public boolean isEmpty()
    {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot)
    {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount)
    {
        var removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty())
            setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        setChanged();
    }

    /** Puts what a harvest brings into the hold, returning what found no room. */
    public ItemStack addToHold(ItemStack stack)
    {
        var left = stack.copy();
        for (int slot = 0; slot < HOLD_SLOTS && !left.isEmpty(); slot++)
        {
            var held = items.get(slot);
            if (held.isEmpty())
            {
                items.set(slot, left.split(Math.min(left.getCount(), left.getMaxStackSize())));
                continue;
            }
            if (ItemStack.isSameItemSameComponents(held, left))
            {
                int moved = Math.min(left.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(moved);
                left.shrink(moved);
            }
        }
        setChanged();
        return left;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player) && formed;
    }

    @Override
    public void clearContent()
    {
        items.clear();
    }

    /** Nothing goes in by a hopper: the hold only fills from a harvest, and the bay by hand. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        if (isPearlSlot(slot))
            return TrawlerMenu.isPearl(stack);
        return switch (slot)
        {
            case GOLD -> TrawlerMenu.isGold(stack);
            case BUNDLE -> TrawlerMenu.isBundle(stack);
            case ANCHOR -> isCurrent(stack);
            default -> false;
        };
    }

    @Override
    public int[] getSlotsForFace(Direction direction)
    {
        return HOLD;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction)
    {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction)
    {
        return slot < HOLD_SLOTS;
    }

    // Lifecycle

    /** The cage falls loose, the hold and bay fall like a chest's, and every anchor it made is dead. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel serverLevel)
        {
            if (formed)
                setParts(false);
            Containers.dropContents(level, pos, items);
            if (identity != null)
                AnchorSerials.get(serverLevel.getServer()).forget(identity);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        formed = tag.getBooleanOr("formed", false);
        problem = Problem.byOrdinal(tag.getIntOr("problem", Problem.INCOMPLETE.ordinal()));
        making = Math.clamp(tag.getIntOr("making", 0), 0, TrawlBalance.ANCHOR_TICKS);
        identity = tag.read("identity", UUIDUtil.CODEC).orElse(null);
        serial = Math.max(0, tag.getIntOr("serial", 0));
        spentSerial = tag.getIntOr("spent_serial", 0);
        anchorOut = serial > 0 && tag.getBooleanOr("anchor_out", false);
        previewUntil = tag.getLongOr("preview_until", 0);
        globeTheme = tag.getIntOr("globe_theme", -1);
        globeDone = tag.getIntOr("globe_done", 0);
        globeWaiting = tag.getBooleanOr("globe_waiting", false);
        var miniature = tag.read("globe_miniature", HarvestMiniature.CODEC).orElse(null);
        // The same dungeon sent again keeps its instance, which the mesh built from it is kept by
        if (miniature == null || globeMiniature == null || !miniature.matches(globeMiniature))
            globeMiniature = miniature;
        globeSyncedAt = tag.getLongOr("globe_synced_at", 0);
        checkRequested = true;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putBoolean("formed", formed);
        tag.putInt("problem", problem.ordinal());
        tag.putInt("making", making);
        tag.storeNullable("identity", UUIDUtil.CODEC, identity);
        tag.putInt("serial", serial);
        tag.putInt("spent_serial", spentSerial);
        tag.putBoolean("anchor_out", anchorOut);
        tag.putLong("preview_until", previewUntil);
        tag.putInt("globe_theme", globeTheme);
        tag.putInt("globe_done", globeDone);
        tag.putBoolean("globe_waiting", globeWaiting);
        tag.storeNullable("globe_miniature", HarvestMiniature.CODEC, globeMiniature);
        if (level != null)
            tag.putLong("globe_synced_at", level.getGameTime());
    }
}
