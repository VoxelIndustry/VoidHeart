package net.voxelindustry.voidheart.common.content.portalframe;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.content.portalinterior.PortalInteriorTile;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.grid.DeepReach;
import net.voxelindustry.voidheart.common.energy.machine.MachineEnergyBalance;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The core of a portal, which holds its link. A linked pair draws void energy while it is open, from the field around either core, and goes dark without it:
 * it keeps its link but lets nobody through until power comes back.
 */
@Log4j2
public class PortalFrameCoreTile extends PortalFrameTile
{
    @Getter
    private final List<BlockPos> linkedFrames = new ArrayList<>();
    @Getter
    private final List<BlockPos> linkedInteriors = new ArrayList<>();

    @Getter
    @Setter(AccessLevel.PACKAGE)
    private PortalFormerState portalState = new PortalFormerState();

    @Setter(AccessLevel.PACKAGE)
    private boolean isBroken;

    @Getter
    @Nullable
    private PortalLink link;
    @Getter
    @Nullable
    private PortalLink previousLink;

    @Getter
    @Setter
    private UUID ownerPlayerUUID;

    /**
     * Linked but out of power: no interior, and unlit.
     */
    @Getter
    private boolean      dark;
    /**
     * What is left of a Deep field reaching out of this portal from its partner's side, for the ring drawn around it.
     */
    @Getter
    private float        deepReach;
    private static final int DEEP_REACH_POLL = 20;
    private int          starvedTicks;
    /**
     * How well the pair's draw was met on the last tick this core paid it. IDLE while the other core pays.
     */
    @Getter
    private MachinePower power = MachinePower.IDLE;
    /**
     * How well the pair is powered, whichever core pays, kept on both and sent to clients for the frame's veins.
     */
    @Getter
    private MachinePower pairPower = MachinePower.IDLE;
    /**
     * The game time it last opened, linked or lit again, so a client that sees it open can tell an opening still under way from one long done.
     */
    @Getter
    private long openedAt = Long.MIN_VALUE;

    /** A change in the pair's power is only shown to clients once it has held this long, in ticks, so a draw on the edge doesn't sync every tick. */
    private static final int POWER_SHOWN_AFTER = 20;
    private MachinePower pendingPower = MachinePower.IDLE;
    private int          pendingTicks;

    private static final float OPEN_VOLUME     = 0.7F;
    private static final float OPEN_PITCH      = 0.6F;
    private static final float OPEN_HUM_PITCH  = 0.8F;
    private static final float DARK_PITCH      = 0.9F;
    private static final float TEAR_VOLUME     = 0.8F;
    private static final float TEAR_PITCH      = 0.5F;
    private static final float TEAR_DEEP_PITCH = 0.7F;

    /**
     * Cores loaded on this client, for the ring of a Deep field reaching out of them.
     */
    public static final java.util.Set<PortalFrameCoreTile> CLIENT_CORES = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        if (level.isClientSide())
            CLIENT_CORES.add(this);
    }

    public PortalFrameCoreTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.PORTAL_FRAME_CORE, pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);

        link = PortalLink.load(tag, "linked");
        previousLink = PortalLink.load(tag, "previousLinked");

        isBroken = tag.getBooleanOr("isBroken", false);

        portalState = new PortalFormerState();
        tag.child("portalState").ifPresent(portalState::load);

        linkedFrames.clear();
        int count = tag.getIntOr("linkedFramesCount", 0);
        for (int index = 0; index < count; index++)
            tag.getLong("linkedFrame" + index).map(BlockPos::of).ifPresent(this::addFrame);

        linkedInteriors.clear();
        count = tag.getIntOr("linkedInteriorsCount", 0);
        for (int index = 0; index < count; index++)
        {
            var interior = tag.getLong("linkedInterior" + index).map(BlockPos::of);
            if (interior.isPresent() && !linkedInteriors.contains(interior.get()))
                linkedInteriors.add(interior.get());
        }

        ownerPlayerUUID = tag.read("ownerPlayerUUID", UUIDUtil.CODEC).orElse(null);
        dark = tag.getBooleanOr("dark", false);
        deepReach = tag.getFloatOr("deep_reach", 0);
        starvedTicks = tag.getIntOr("starvedTicks", 0);
        openedAt = tag.getLongOr("opened_at", Long.MIN_VALUE);
        pairPower = MachinePower.values()[Math.floorMod(tag.getIntOr("pair_power", 0), MachinePower.values().length)];
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        if (link != null)
            link.save(tag, "linked");

        if (previousLink != null)
            previousLink.save(tag, "previousLinked");

        tag.putBoolean("isBroken", isBroken());

        if (portalState != null)
            portalState.save(tag.child("portalState"));

        tag.putInt("linkedFramesCount", linkedFrames.size());

        int index = 0;
        for (BlockPos frame : linkedFrames)
        {
            tag.putLong("linkedFrame" + index, frame.asLong());
            index++;
        }

        tag.putInt("linkedInteriorsCount", linkedInteriors.size());

        index = 0;
        for (BlockPos interior : linkedInteriors)
        {
            tag.putLong("linkedInterior" + index, interior.asLong());
            index++;
        }

        if (ownerPlayerUUID != null)
            tag.store("ownerPlayerUUID", UUIDUtil.CODEC, ownerPlayerUUID);
        tag.putBoolean("dark", dark);
        tag.putFloat("deep_reach", deepReach);
        tag.putInt("starvedTicks", starvedTicks);
        tag.putInt("pair_power", pairPower.ordinal());
        tag.putLong("opened_at", openedAt);

        super.saveAdditional(tag);
    }

    @Override
    public boolean isCore()
    {
        return true;
    }

    void addFrame(BlockPos framePos)
    {
        if (!linkedFrames.contains(framePos))
            linkedFrames.add(framePos.immutable());
    }

    void removeFrame(BlockPos framePos)
    {
        // A frame can still reference a core that was replaced by a new one at the same position
        if (!linkedFrames.remove(framePos))
            return;
        breakTile(framePos);
    }

    /**
     * Release every frame of this portal so it can be formed again without keeping stale references
     */
    void detachFrames()
    {
        for (BlockPos framePos : List.copyOf(linkedFrames))
        {
            if (framePos.equals(getBlockPos()))
                continue;

            if (level.getBlockEntity(framePos) instanceof PortalFrameTile frame && !frame.isCore())
                frame.removeCore(this);
        }
        linkedFrames.clear();
        setChanged();
    }

    /**
     * Cut link and notify potential linked portal
     *
     * @param eventSource the frame that was removed, or null when this core itself is removed
     */
    @Override
    public void breakTile(@Nullable BlockPos eventSource)
    {
        if (level == null || level.isClientSide())
            return;

        setChanged();
        setBroken(true);

        for (BlockPos framePos : List.copyOf(linkedFrames))
        {
            if (framePos.equals(eventSource) || framePos.equals(getBlockPos()))
                continue;

            if (level.getBlockEntity(framePos) instanceof PortalFrameTile frame && !frame.isCore())
            {
                frame.removeCore(this);
                frame.refreshLitStatus();
            }
        }
        linkedFrames.clear();

        destroyInteriors();

        if (eventSource != null && isStillInWorld())
            level.setBlockAndUpdate(getBlockPos(), level.getBlockState(getBlockPos()).setValue(StateProperties.BROKEN, true));

        if (link != null)
        {
            // Linked core is broken if the core of this portal is broken
            // Breaking a frame does not break the linked core since the portal can be restored later
            boolean shouldBreakLinkedCore = eventSource == null;
            findLinkedPortal().ifPresent(linked -> linked.cutLinkFromPortal(shouldBreakLinkedCore));
        }

        cutLinkFromPortal(false);
    }

    void setLink(PortalLink link)
    {
        if (this.link != null)
            throw new IllegalStateException("Portal " + this + " is already linked to " + this.link + ", cut the link before linking to " + link);
        this.link = link;
        setChanged();
    }

    /**
     * Must only be called once both cores of the link have been validated with {@link #canBeLinked()}
     */
    void linkPortal()
    {
        if (link == null)
            throw new IllegalStateException("Cannot activate portal " + this + " without a link");

        isBroken = false;
        dark = false;
        starvedTicks = 0;
        level.setBlockAndUpdate(worldPosition, level.getBlockState(worldPosition)
                .setValue(BlockStateProperties.LIT, true)
                .setValue(StateProperties.BROKEN, false)
        );

        var heartData = getOwnerHeartData();
        if (heartData != null)
            heartData.addPortal(level, worldPosition);

        placeInteriors();
        refreshFrames();
        playOpening();
        setChanged();
        sync();
    }

    private void playOpening()
    {
        openedAt = level.getGameTime();
        level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, OPEN_VOLUME, OPEN_PITCH);
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, OPEN_VOLUME, OPEN_HUM_PITCH);
    }

    private void placeInteriors()
    {
        Direction facing = getFacing();

        Pair<BlockPos, BlockPos> interiorPoints = PortalFormer.excludeBorders(portalState);

        linkedInteriors.clear();
        BlockPos.betweenClosedStream(interiorPoints.getLeft(), interiorPoints.getRight())
                .map(BlockPos::immutable)
                .forEach(pos ->
                {
                    if (!canHoldInterior(pos))
                    {
                        log.error("Portal interior is obstructed, skipping. pos={}, block={}, portal={}", pos, level.getBlockState(pos), this);
                        return;
                    }

                    level.setBlockAndUpdate(pos, VoidHeartBlocks.PORTAL_INTERIOR.defaultBlockState().setValue(BlockStateProperties.FACING, facing));

                    if (!(level.getBlockEntity(pos) instanceof PortalInteriorTile interior))
                    {
                        log.error("Tile inside portal is not of correct instance. tilePos={}, portal={}, portalPoints={}", pos, this, interiorPoints);
                        return;
                    }
                    interior.setCore(getBlockPos());

                    linkedInteriors.add(pos);
                });
    }

    private void refreshFrames()
    {
        for (BlockPos linkedFrame : List.copyOf(linkedFrames))
        {
            if (level.getBlockEntity(linkedFrame) instanceof PortalFrameTile frame && !frame.isCore())
                frame.refreshLitStatus();
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, PortalFrameCoreTile core)
    {
        if (level instanceof ServerLevel serverLevel)
            core.tickServer(serverLevel);
    }

    /**
     * One core of a pair pays for both: the one that sorts first, unless it isn't ticking. It draws from its own field, then from the other core's, so a
     * portal into the pocket works with a pylon on either side. The pair only goes dark while both sides are loaded.
     */
    private void tickServer(ServerLevel level)
    {
        if (level.getGameTime() % DEEP_REACH_POLL == 0)
        {
            float reach = DeepReach.reachAt(level, worldPosition);
            if (reach != deepReach)
            {
                deepReach = reach;
                sync();
            }
        }
        if (link == null || isBroken())
        {
            power = MachinePower.IDLE;
            showPower(MachinePower.IDLE);
            return;
        }

        var partner = tickingPartner(level);
        if (partner != null && partner.paysBefore(this))
        {
            power = MachinePower.IDLE;
            return;
        }

        long need = MachineEnergyBalance.PORTAL_HOLD;
        long got = VoidEnergy.draw(level, worldPosition, need);
        if (got < need && partner != null)
            got += VoidEnergy.draw((ServerLevel) partner.getLevel(), partner.getBlockPos(), need - got);
        power = MachinePower.of(need, got);

        boolean paid = got >= need;
        // Alone, a core can't reach the far side's field, so it holds as it is until that side loads, like any unloaded machine. This also keeps a
        // pocket side without a pylon from trapping whoever is in there.
        if (!paid && partner == null)
        {
            // Holds as it is, but a change of power only shows once it has held unbroken
            pendingTicks = 0;
            return;
        }
        int before = starvedTicks;
        // A dark pair waits only for power, so it has nothing left to count
        starvedTicks = paid || dark ? 0 : starvedTicks + 1;
        if (starvedTicks != before)
            setChanged();
        // The grid can miss the first tick of a draw, so one short tick still reads as paid
        if (starvedTicks == 1)
            power = MachinePower.POWERED;
        showPower(power);
        if (partner != null)
            partner.showPower(power);
        if (dark ? paid : starvedTicks >= MachineEnergyBalance.PORTAL_STARVED_TICKS)
        {
            setDark(!dark);
            if (partner != null)
                partner.setDark(dark);
        }
        else if (partner != null && partner.isDark() != dark)
            partner.setDark(dark);
    }

    private void showPower(MachinePower shown)
    {
        if (pairPower == shown)
        {
            pendingTicks = 0;
            return;
        }
        if (shown != pendingPower)
        {
            pendingPower = shown;
            pendingTicks = 0;
        }
        // Closing the pair shows at once; any other change waits to hold
        if (shown != MachinePower.IDLE && ++pendingTicks < POWER_SHOWN_AFTER)
            return;
        pairPower = shown;
        pendingTicks = 0;
        setChanged();
        sync();
    }

    private boolean paysBefore(PortalFrameCoreTile other)
    {
        int byWorld = level.dimension().identifier().compareTo(other.getLevel().dimension().identifier());
        return byWorld != 0 ? byWorld < 0 : getBlockPos().asLong() < other.getBlockPos().asLong();
    }

    /**
     * @return whether the linked core on the far side is loaded and ticking, so the pair can draw on it and go dark. Server only
     */
    public boolean isFarSideLoaded()
    {
        return link != null && level instanceof ServerLevel serverLevel && tickingPartner(serverLevel) != null;
    }

    /**
     * The other core of the pair, only if it is loaded and ticking, so that paying never loads a chunk.
     */
    @Nullable
    private PortalFrameCoreTile tickingPartner(ServerLevel level)
    {
        var target = level.getServer().getLevel(link.world());
        if (target == null || !target.shouldTickBlocksAt(link.pos()))
            return null;
        if (!(target.getBlockEntity(link.pos()) instanceof PortalFrameCoreTile core) || core == this || core.isRemoved())
            return null;
        return core.getLink() != null && core.getLink().pointsTo(level, worldPosition) ? core : null;
    }

    /**
     * Darkens a linked portal that lost its power, keeping its link, or opens it again once power is back.
     */
    void setDark(boolean dark)
    {
        if (this.dark == dark || link == null || !isStillInWorld())
            return;

        this.dark = dark;
        starvedTicks = 0;
        if (dark)
            destroyInteriors();
        else
            placeInteriors();
        level.setBlockAndUpdate(worldPosition, level.getBlockState(worldPosition).setValue(BlockStateProperties.LIT, !dark));
        refreshFrames();
        if (dark)
            level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, OPEN_VOLUME, DARK_PITCH);
        else
            playOpening();
        setChanged();
        sync();
    }

    public void cutLinkFromPortal(boolean breakCore)
    {
        if (level == null || level.isClientSide())
            return;

        boolean wasOpen = link != null && !dark;
        dark = false;
        starvedTicks = 0;
        if (link != null)
        {
            previousLink = link;
            link = null;

            var heartData = getOwnerHeartData();
            if (heartData != null)
                heartData.removePortal(level, worldPosition);
        }

        if (isStillInWorld())
        {
            level.setBlockAndUpdate(worldPosition, level.getBlockState(worldPosition).setValue(BlockStateProperties.LIT, false));

            for (BlockPos linkedFrame : List.copyOf(linkedFrames))
            {
                if (level.getBlockEntity(linkedFrame) instanceof PortalFrameTile frame && !frame.isCore())
                    frame.refreshLitStatus();
            }
        }
        destroyInteriors();
        if (wasOpen)
        {
            level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, TEAR_VOLUME, TEAR_PITCH);
            level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, TEAR_VOLUME, TEAR_DEEP_PITCH);
        }
        setChanged();
        if (isStillInWorld())
            sync();

        if (breakCore && isStillInWorld())
            level.setBlockAndUpdate(getBlockPos(), VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
    }

    /**
     * Only removes interiors still owned by this core, a stale position may now hold any block placed by a player
     */
    private void destroyInteriors()
    {
        for (BlockPos pos : List.copyOf(linkedInteriors))
        {
            // Removed quietly: the surface drawn over them plays its own way out on clients
            if (level.getBlockEntity(pos) instanceof PortalInteriorTile interior && getBlockPos().equals(interior.getCorePos()))
                level.removeBlock(pos, false);
        }
        linkedInteriors.clear();
    }

    private boolean canHoldInterior(BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (state.isAir())
            return true;
        return state.is(VoidHeartBlocks.PORTAL_INTERIOR)
                && level.getBlockEntity(pos) instanceof PortalInteriorTile interior
                && getBlockPos().equals(interior.getCorePos());
    }

    /**
     * During preRemoveSideEffects the world already contains the replacing block
     */
    private boolean isStillInWorld()
    {
        return !isRemoved() && level.getBlockState(worldPosition).is(VoidHeartBlocks.PORTAL_FRAME_CORE);
    }

    public boolean isLinked()
    {
        return link != null;
    }

    @Nullable
    public UUID getOwnerPlayerUUID()
    {
        return ownerPlayerUUID;
    }

    /**
     * Formed, unbroken and with a clear interior: the portal can receive a link
     */
    public boolean canBeLinked()
    {
        if (!isFormed() || isBroken())
            return false;

        var interiorPoints = PortalFormer.excludeBorders(portalState);
        return BlockPos.betweenClosedStream(interiorPoints.getLeft(), interiorPoints.getRight()).allMatch(this::canHoldInterior);
    }

    public boolean isFormed()
    {
        if (portalState == null || !isStillInWorld())
            return false;

        var from = portalState.getFrom();
        var to = portalState.getTo();
        if (from.equals(to))
            return false;

        var pos = getBlockPos();
        return pos.getX() >= from.getX() && pos.getX() <= to.getX()
                && pos.getY() >= from.getY() && pos.getY() <= to.getY()
                && pos.getZ() >= from.getZ() && pos.getZ() <= to.getZ();
    }

    /**
     * @return the linked core, only if it still exists and is linked back to this core
     */
    public Optional<PortalFrameCoreTile> findLinkedPortal()
    {
        if (link == null)
            return Optional.empty();

        var linked = findCore(link);
        if (linked.isEmpty())
        {
            log.warn("Portal {} is linked to {} but no core exists there", this, link);
            return Optional.empty();
        }

        var linkedBack = linked.get().getLink();
        if (linkedBack == null || !linkedBack.pointsTo(level, getBlockPos()))
        {
            log.warn("Portal {} is linked to {} but that core is linked to {}", this, link, linkedBack);
            return Optional.empty();
        }
        return linked;
    }

    /**
     * @return the previously linked core, only if it is not linked anymore and its own previous link is this core
     */
    public Optional<PortalFrameCoreTile> findPreviouslyLinkedPortal()
    {
        if (previousLink == null)
            return Optional.empty();

        return findCore(previousLink)
                .filter(previous -> !previous.isLinked())
                .filter(previous -> previous.getPreviousLink() != null && previous.getPreviousLink().pointsTo(level, getBlockPos()));
    }

    private Optional<PortalFrameCoreTile> findCore(PortalLink target)
    {
        if (level == null || level.getServer() == null)
            return Optional.empty();

        ServerLevel targetLevel = level.getServer().getLevel(target.world());
        if (targetLevel == null)
            return Optional.empty();

        return targetLevel.getBlockEntity(target.pos(), VoidHeartTiles.PORTAL_FRAME_CORE)
                .filter(core -> !core.isRemoved() && core != this);
    }

    @Nullable
    private VoidHeartData getOwnerHeartData()
    {
        if (ownerPlayerUUID == null)
        {
            log.warn("Portal {} has no owner, cannot update its flexion count", this);
            return null;
        }

        var heartData = VoidPocketState.getVoidPocketState(level).getHeartData(ownerPlayerUUID);
        if (heartData == null)
            log.warn("Portal {} owner {} has no pocket, cannot update its flexion count", this, ownerPlayerUUID);
        return heartData;
    }

    public Vec3 getPortalMiddlePos(boolean yCentered)
    {
        return portalState.middle(getFacing(), yCentered);
    }

    public boolean isBroken()
    {
        return getBlockState().getBlock() == VoidHeartBlocks.PORTAL_FRAME_CORE && isBroken;
    }

    public Direction getFacing()
    {
        // Cached state, the world may already hold another block while this tile is being removed
        return getBlockState().getOptionalValue(BlockStateProperties.FACING).orElse(portalState.getFacing());
    }

    @Override
    public String toString()
    {
        return "PortalCore[" + (level == null ? "?" : level.dimension().identifier()) + " " + getBlockPos().toShortString() + "]";
    }
}
