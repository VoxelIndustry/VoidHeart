package net.voxelindustry.voidheart.common.energy.pearl;

import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.coalescence.BoundlessVesselBlock;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.machine.PowerMeter;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.energy.superfluid.TesseractItem;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * A pearl growing under a chain. Relays route Fiery into it like any receiver, and it draws void energy from the field around it; the lesser of the
 * two sets how fast it grows. Pearls growing in reach of each other form a choir and reinforce each other, up to six. A mature pearl stops drawing
 * and leaves its choir, but keeps shuddering.
 * <p>
 * Clients get its growth, whether it is being fed, why not, and the positions of its choir, which its look and its tremor are worked out from.
 * <p>
 * Once mature it pulls on the azurium of cradles standing near, which winds about it as rings of superfluid, see
 * {@link net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidContent}. A tesseract draws them off; taken down, it loses them.
 */
public class HangingPearlTile extends TileBase implements IEssenceReceiver
{
    /**
     * Ticks between looking for the pearls in reach.
     */
    private static final int SCAN_PERIOD = 20;
    /**
     * Ticks a pearl still counts as fed after its last feeding, so a choir doesn't break up on a short gap.
     */
    private static final int FED_GRACE   = 40;
    /**
     * Growth is sent to clients each time it passes another step of this size, so a lone pearl sends it about every two and a half minutes.
     */
    private static final int SHOWN_STEPS = 100;

    /**
     * The client's sounds, installed by the client registrar so the server never loads them.
     */
    public static Consumer<HangingPearlTile> clientTick = pearl ->
    {
    };

    private final PearlGrowth growth = new PearlGrowth();
    private int    fiery;
    private double credit;

    // Server only
    private final PowerMeter meter = new PowerMeter();
    private int ticksSinceFed = FED_GRACE;
    /** When this pearl's choir was last walked, by it or another pearl of it. */
    private long rootWalkedAt = Long.MIN_VALUE / 2;

    // Synced to clients
    private List<BlockPos> choir = List.of();
    /** The lowest position among every pearl linked to this one through their neighbours, see {@link PearlChoir}. */
    private long           choirRoot;
    private boolean        fed;
    private boolean        fieryShort;
    private MachinePower   power = MachinePower.IDLE;
    private int            shownStep;

    // Superfluid wound about a mature pearl, in units, synced
    private int     superfluid;

    // What a mature, ringed pearl presses toward the next coalescence, and the empty vessel it presses onto, so many blocks below with only air between
    private final CoalescingPress press = new CoalescingPress();
    private       int             vesselBelow;
    private       long            lastPressed = Long.MIN_VALUE / 2;
    // Synced for the lens: whether essence came in lately, and how far the coalescence has come
    private       boolean         pressing;
    private       boolean         pressChanged;
    private boolean superfluidChanged;
    private long    superfluidSyncedAt = Long.MIN_VALUE / 2;
    /** Who last drew its rings off, for the look of the rings unspooling into their tesseract. */
    private int     drawer = -1;

    // Client only
    private float sync;
    private float previousSync;
    private double  shownSuperfluid;
    private double  previousShownSuperfluid;
    private boolean superfluidSeen;
    /** Units the rings held when the client saw them drawn off, and the client tick it saw it, so the unspooling starts when it arrives. */
    private double  drawnFrom;
    private int     drawAge = -1;
    private double  previousDrawAge = -1;

    public HangingPearlTile(BlockPos pos, BlockState state)
    {
        super(PearlContent.HANGING_PEARL_TILE, pos, state);
        choirRoot = pos.asLong();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, HangingPearlTile pearl)
    {
        if (level instanceof ServerLevel serverLevel)
            pearl.serverTick(serverLevel);
        else
            pearl.animate();
    }

    private void serverTick(ServerLevel level)
    {
        if (growth.isMature())
        {
            pressTick(level);
            if (superfluidChanged && level.getGameTime() - superfluidSyncedAt >= SuperfluidBalance.SYNC_TICKS)
            {
                superfluidChanged = false;
                superfluidSyncedAt = level.getGameTime();
                sync();
            }
            if (fed || !choir.isEmpty() || power != MachinePower.IDLE || fieryShort)
            {
                fed = false;
                fieryShort = false;
                choir = List.of();
                choirRoot = worldPosition.asLong();
                meter.record(0, 0);
                power = MachinePower.IDLE;
                setChanged();
                sync();
            }
            return;
        }

        var changed = false;
        if ((level.getGameTime() + worldPosition.asLong()) % SCAN_PERIOD == 0)
        {
            var found = scanChoir(level);
            var root = rootOf(level, found);
            if (!found.equals(choir) || root != choirRoot)
            {
                choir = found;
                choirRoot = root;
                changed = true;
            }
        }

        var fieryShare = PearlGrowth.fieryShare(credit + fiery);
        var wanted = PearlGrowth.voidWanted(fieryShare);
        var got = wanted > 0 ? VoidEnergy.draw(level, worldPosition, wanted) : 0;
        var feed = PearlGrowth.feed(credit, fiery, got);
        if (feed.fiery() > 0 || feed.credit() != credit)
        {
            fiery -= (int) feed.fiery();
            credit = feed.credit();
            setChanged();
        }

        var matured = growth.tick(PearlGrowth.boost(1 + choir.size()), feed.supply());
        ticksSinceFed = feed.supply() > 0 ? 0 : Math.min(FED_GRACE, ticksSinceFed + 1);

        var meterChanged = meter.record(wanted, got);
        var nowFed = ticksSinceFed < FED_GRACE;
        var nowShort = fieryShare < 1;
        if (meterChanged || meter.state() != power || nowFed != fed || nowShort != fieryShort)
        {
            power = meter.state();
            fed = nowFed;
            fieryShort = nowShort;
            changed = true;
        }

        var step = (int) (growth.share() * SHOWN_STEPS);
        if (step != shownStep)
        {
            shownStep = step;
            changed = true;
        }
        if (feed.supply() > 0)
            setChanged();

        updateStage();
        if (matured)
            level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.8F, 0.5F);

        if (changed || matured)
            sync();
    }

    /**
     * Looks for the vessel under it now and then, binds a full press onto it, and tells the clients when the lens should show or change.
     */
    private void pressTick(ServerLevel level)
    {
        long now = level.getGameTime();
        if ((now + worldPosition.asLong()) % PearlBalance.VESSEL_SCAN_PERIOD == 0)
        {
            int found = scanVessel(level);
            if (found != vesselBelow)
            {
                vesselBelow = found;
                pressChanged = true;
            }
        }

        if (press.isFull() && vesselBelow > 0 && superfluid >= SuperfluidBalance.RING_UNITS)
        {
            var vessel = worldPosition.below(vesselBelow);
            var fill = VesselFill.of(press.essence());
            // Looked at again now, since the vessel or the air over it may have changed since the last scan, and only then
            // finished, so a press with nowhere to go keeps what it pressed
            if (fill != null && scanVessel(level) == vesselBelow
                && level.setBlockAndUpdate(vessel, level.getBlockState(vessel).setValue(BoundlessVesselBlock.FILL, fill)))
            {
                press.finish();
                superfluid -= SuperfluidBalance.RING_UNITS;
                superfluidChanged = true;
                level.playSound(null, vessel, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.BLOCKS, 0.8F, 0.6F);
            }
            // Filled, or gone or blocked since the last scan: either way it waits for the next scan to find an empty one
            vesselBelow = 0;
            pressChanged = true;
            setChanged();
        }

        boolean nowPressing = vesselBelow > 0 && now - lastPressed < PearlBalance.PRESS_GRACE;
        if (nowPressing != pressing)
        {
            pressing = nowPressing;
            pressChanged = true;
        }
        if (pressChanged && now - superfluidSyncedAt >= SuperfluidBalance.SYNC_TICKS)
        {
            pressChanged = false;
            superfluidSyncedAt = now;
            sync();
        }
    }

    /** How many blocks below stands an empty vessel with only air between, or 0 when none does. */
    private int scanVessel(ServerLevel level)
    {
        for (int depth = 1; depth <= PearlBalance.VESSEL_REACH; depth++)
        {
            var state = level.getBlockState(worldPosition.below(depth));
            if (state.isAir())
                continue;
            return BoundlessVesselBlock.isEmpty(state) && depth > 1 ? depth : 0;
        }
        return 0;
    }

    /**
     * The other pearls being fed in reach, nearest chunks only, in a stable order so an unchanged choir is never sent again.
     */
    private List<BlockPos> scanChoir(ServerLevel level)
    {
        var reach = PearlBalance.REACH;
        var reachSqr = reach * reach;
        var span = (int) Math.ceil(reach);
        var found = new ArrayList<BlockPos>();

        for (var chunkX = SectionPos.blockToSectionCoord(worldPosition.getX() - span); chunkX <= SectionPos.blockToSectionCoord(worldPosition.getX() + span); chunkX++)
        {
            for (var chunkZ = SectionPos.blockToSectionCoord(worldPosition.getZ() - span); chunkZ <= SectionPos.blockToSectionCoord(worldPosition.getZ() + span); chunkZ++)
            {
                if (!level.hasChunk(chunkX, chunkZ))
                    continue;
                for (var entity : level.getChunk(chunkX, chunkZ).getBlockEntities().values())
                {
                    if (entity == this || !(entity instanceof HangingPearlTile other) || !other.isFed() || other.growth.isMature())
                        continue;
                    if (other.worldPosition.distSqr(worldPosition) <= reachSqr)
                        found.add(other.worldPosition.immutable());
                }
            }
        }
        found.sort(Comparator.comparingLong(BlockPos::asLong));
        return List.copyOf(found);
    }

    /**
     * The root of the choir this pearl is in, see {@link PearlChoir#scan}. A fed pearl another of its choir walked moments ago keeps the root it was
     * handed until a scan passes or its own neighbours change; an unfed one borrows its neighbours' each scan, which costs no walk.
     */
    private long rootOf(ServerLevel level, List<BlockPos> found)
    {
        var self = worldPosition.asLong();
        if (found.isEmpty())
            return self;
        var now = level.getGameTime();
        if (fed && found.equals(choir) && now - rootWalkedAt < SCAN_PERIOD)
            return choirRoot;
        if (fed)
            rootWalkedAt = now;

        return PearlChoir.scan(self, fed, new PearlChoir.Field()
        {
            @Override
            public List<Long> neighbours(long pearl)
            {
                return choirOf(level, pearl, found);
            }

            @Override
            public long root(long pearl)
            {
                return pearlAt(level, pearl) instanceof HangingPearlTile other ? other.choirRoot : pearl;
            }

            @Override
            public void hand(long pearl, long root)
            {
                if (pearlAt(level, pearl) instanceof HangingPearlTile other)
                    other.handRoot(root, now);
            }
        });
    }

    private static @Nullable HangingPearlTile pearlAt(ServerLevel level, long packed)
    {
        var pos = BlockPos.of(packed);
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof HangingPearlTile pearl ? pearl : null;
    }

    private void handRoot(long root, long now)
    {
        rootWalkedAt = now;
        if (choirRoot == root)
            return;
        choirRoot = root;
        setChanged();
        sync();
    }

    /**
     * The pearls a pearl counts in reach, as packed positions: this one's just found, or another loaded one's from its last scan.
     */
    private List<Long> choirOf(ServerLevel level, long packed, List<BlockPos> ownFound)
    {
        if (packed == worldPosition.asLong())
            return ownFound.stream().map(BlockPos::asLong).toList();
        var other = pearlAt(level, packed);
        return other == null ? List.of() : other.choir.stream().map(BlockPos::asLong).toList();
    }

    private void animate()
    {
        animateSuperfluid();
        previousSync = sync;
        if (!choir.isEmpty())
            sync = Math.min(1, sync + 1F / PearlTremor.SYNC_TICKS);
        else
            sync = Math.max(0, sync - 4F / PearlTremor.SYNC_TICKS);
        clientTick.accept(this);
    }

    /**
     * Rings ease toward what the server holds as cradles pour in, and unspool outermost first over {@link #DRAW_TICKS} when drawn off. A pearl
     * first seen already ringed shows its rings at once.
     */
    private void animateSuperfluid()
    {
        previousShownSuperfluid = shownSuperfluid;
        previousDrawAge = drawAge;
        if (!superfluidSeen)
        {
            superfluidSeen = true;
            shownSuperfluid = superfluid;
            previousShownSuperfluid = superfluid;
            return;
        }
        if (superfluid < shownSuperfluid - 1E-3 && drawAge < 0)
        {
            drawnFrom = shownSuperfluid;
            drawAge = 0;
            previousDrawAge = 0;
        }
        if (drawAge >= 0)
        {
            drawAge++;
            var t = Math.min(1, drawAge / (double) DRAW_TICKS);
            shownSuperfluid = Math.max(superfluid, drawnFrom + (superfluid - drawnFrom) * t);
            if (drawAge >= DRAW_TICKS)
                drawAge = -1;
            return;
        }
        shownSuperfluid += (superfluid - shownSuperfluid) * SUPERFLUID_EASE;
        // Easing never quite arrives, and a ring a hair short of closed would still show its head
        if (Math.abs(superfluid - shownSuperfluid) < 1)
            shownSuperfluid = superfluid;
    }

    //
    // Superfluid
    //

    /** Ticks the rings take to unspool into a tesseract. */
    public static final int    DRAW_TICKS      = 20;
    private static final double SUPERFLUID_EASE = 0.1;

    public int superfluid()
    {
        return superfluid;
    }

    /**
     * Units it can still take: none until it is mature.
     */
    public int superfluidRoom()
    {
        return growth.isMature() ? SuperfluidBalance.PEARL_CAPACITY - superfluid : 0;
    }

    /**
     * Winds poured azurium about it, as much as there is room for, and says how much it took.
     */
    public int receiveSuperfluid(int units)
    {
        var taken = Math.clamp(units, 0, superfluidRoom());
        if (taken > 0)
        {
            superfluid += taken;
            superfluidChanged = true;
            setChanged();
        }
        return taken;
    }

    /**
     * Draws its rings off into a tesseract, as much as it has room for, and says how much moved.
     */
    public int drawInto(ItemStack tesseract, Player player)
    {
        var moved = Math.min(superfluid, TesseractItem.room(tesseract));
        if (moved <= 0)
            return 0;
        TesseractItem.setHeld(tesseract, TesseractItem.held(tesseract) + moved);
        superfluid -= moved;
        drawer = player.getId();
        if (player instanceof ServerPlayer drawn)
            Milestone.SUPERFLUID_DRAWN.reach(drawn);
        superfluidChanged = false;
        if (level != null)
            superfluidSyncedAt = level.getGameTime();
        setChanged();
        sync();
        return moved;
    }

    /**
     * Sets its rings, for review.
     */
    public void setSuperfluid(int units)
    {
        superfluid = growth.isMature() ? Math.clamp(units, 0, SuperfluidBalance.PEARL_CAPACITY) : 0;
        superfluidChanged = false;
        setChanged();
        sync();
    }

    /**
     * The rings drawn, eased, in units.
     */
    public double shownSuperfluid(float partialTicks)
    {
        return previousShownSuperfluid + (shownSuperfluid - previousShownSuperfluid) * partialTicks;
    }

    /**
     * How far the rings have unspooled into a tesseract, from 0 to 1, or a negative number when they aren't.
     */
    public float drawProgress(float partialTicks)
    {
        if (drawAge < 0)
            return -1;
        var age = previousDrawAge < 0 ? drawAge : previousDrawAge + (drawAge - previousDrawAge) * partialTicks;
        return (float) Math.clamp(age / DRAW_TICKS, 0, 1);
    }

    public int drawer()
    {
        return drawer;
    }

    //
    // Essence
    //

    @Override
    public int spaceFor(EssenceType type)
    {
        if (!growth.isMature())
            return type == EssenceRegistry.FIERY ? PearlBalance.FIERY_TANK - fiery : 0;
        // Ripe, it only takes what it can press: an essence that coalesces, while a ring is left to bind it and an empty vessel waits under it
        if (vesselBelow <= 0 || superfluid < SuperfluidBalance.RING_UNITS || VesselFill.of(type.identifier()) == null)
            return 0;
        return press.room(type.identifier());
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var taken = Math.min(Math.max(0, amount), spaceFor(type));
        if (taken <= 0)
            return 0;
        if (growth.isMature())
        {
            press.press(type.identifier(), taken);
            lastPressed = level == null ? 0 : level.getGameTime();
            pressChanged = true;
        }
        else
            fiery += taken;
        setChanged();
        return taken;
    }

    /** The essence being pressed, or null while none is. */
    public @Nullable Identifier pressEssence()
    {
        return press.essence();
    }

    /** How far the coalescence has come, from 0 to 1. */
    public float pressShare()
    {
        return press.share();
    }

    public CoalescingPress press()
    {
        return press;
    }

    /** How many blocks below the empty vessel stands, or 0 when none does. */
    public int vesselBelow()
    {
        return vesselBelow;
    }

    /** Whether essence came in lately with a vessel to press onto, so that the lens shows. */
    public boolean isPressing()
    {
        return pressing;
    }

    /** Fills the press to the brim with that essence, for review. */
    public void fillPress(Identifier essence)
    {
        fillPress(essence, CoalescingPress.AMOUNT);
    }

    /**
     * Presses that much of an essence at once, for review, whatever stands under the pearl; the lens shows for a moment if a vessel does.
     *
     * @return how much was pressed: none while another essence is
     */
    public int fillPress(Identifier essence, int amount)
    {
        var pressed = press.press(essence, amount);
        lastPressed = level == null ? 0 : level.getGameTime();
        pressChanged = true;
        setChanged();
        return pressed;
    }

    /**
     * None of it can be drawn back out.
     */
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

    //
    // Drops and review
    //

    /**
     * What it leaves when taken down: the pearl once mature, otherwise its seed carrying the growth it had.
     */
    public ItemStack dropped()
    {
        if (growth.isMature())
            return new ItemStack(PearlContent.COLLAPSING_RUBRUM_PEARL);
        var seed = new ItemStack(PearlContent.KINDLED_FRACTAL_SEED);
        if (growth.progress() > 0)
            seed.set(PearlContent.PEARL_GROWTH, growth.progress());
        return seed;
    }

    public void restoreGrowth(double progress)
    {
        growth.setProgress(progress);
        shownStep = (int) (growth.share() * SHOWN_STEPS);
        updateStage();
        setChanged();
        sync();
    }

    /**
     * Sets how far it has grown, for review.
     */
    public void setShare(double share)
    {
        restoreGrowth(share * growth.duration());
    }

    /**
     * Fills its Fiery, for review.
     */
    public void fillFiery()
    {
        fiery = PearlBalance.FIERY_TANK;
        setChanged();
    }

    private void updateStage()
    {
        if (level == null || level.isClientSide())
            return;
        var stage = growth.stage().ordinal();
        if (getBlockState().getValue(HangingPearlBlock.STAGE) != stage)
            level.setBlock(worldPosition, getBlockState().setValue(HangingPearlBlock.STAGE, stage), Block.UPDATE_ALL);
    }

    //
    // Getters
    //

    public PearlGrowth growth()
    {
        return growth;
    }

    public List<BlockPos> choir()
    {
        return choir;
    }

    public boolean isFed()
    {
        return fed;
    }

    public boolean isFieryShort()
    {
        return fieryShort;
    }

    public MachinePower power()
    {
        return power;
    }

    public int fiery()
    {
        return fiery;
    }

    public float sync(float partialTicks)
    {
        return previousSync + (sync - previousSync) * partialTicks;
    }

    /**
     * The choir's shared seed, from its root, so every pearl linked into one choir works out the same, even those out of each other's reach.
     */
    public long choirSeed()
    {
        return PearlTremor.seedOf(choir.isEmpty() ? worldPosition.asLong() : choirRoot);
    }

    public long seed()
    {
        return PearlTremor.seedOf(worldPosition.asLong());
    }

    //
    // Saving
    //

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);

        growth.setProgress(nbt.getDoubleOr("growth", 0));
        fiery = Math.clamp(nbt.getIntOr("fiery", 0), 0, PearlBalance.FIERY_TANK);
        credit = Math.clamp(nbt.getDoubleOr("credit", 0), 0, 1);
        choir = nbt.read("choir", BlockPos.CODEC.listOf()).map(List::copyOf).orElse(List.of());
        choirRoot = nbt.getLongOr("choirRoot", worldPosition.asLong());
        fed = nbt.getBooleanOr("fed", false);
        fieryShort = nbt.getBooleanOr("fieryShort", false);
        power = MachinePower.byOrdinal(nbt.getIntOr("power", 0));
        meter.restore(power);
        shownStep = (int) (growth.share() * SHOWN_STEPS);
        superfluid = growth.isMature() ? Math.clamp(nbt.getIntOr("superfluid", 0), 0, SuperfluidBalance.PEARL_CAPACITY) : 0;
        drawer = nbt.getIntOr("drawer", -1);
        press.load(nbt.read("press", CoalescingPress.Saved.CODEC).orElse(CoalescingPress.Saved.EMPTY));
        vesselBelow = Math.clamp(nbt.getIntOr("vesselBelow", 0), 0, PearlBalance.VESSEL_REACH);
        pressing = nbt.getBooleanOr("pressing", false);
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);

        nbt.putDouble("growth", growth.progress());
        nbt.putInt("fiery", fiery);
        nbt.putDouble("credit", credit);
        nbt.store("choir", BlockPos.CODEC.listOf(), choir);
        nbt.putLong("choirRoot", choirRoot);
        nbt.putBoolean("fed", fed);
        nbt.putBoolean("fieryShort", fieryShort);
        nbt.putInt("power", power.ordinal());
        nbt.putInt("superfluid", superfluid);
        nbt.putInt("drawer", drawer);
        nbt.store("press", CoalescingPress.Saved.CODEC, press.save());
        nbt.putInt("vesselBelow", vesselBelow);
        nbt.putBoolean("pressing", pressing);
    }
}
