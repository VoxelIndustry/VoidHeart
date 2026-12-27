package net.voxelindustry.voidheart.common.content.recollection;

import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixBlock.RavenousStorageMatrixPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.coalescence.BoundlessVesselBlock;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A projector's recording, by the id its memoriam carried. The server finds the recording itself in {@link BuildRecordings} and sends it to clients with
 * the block's data, so it is never saved twice. Clients work out now and then which of its blocks are still missing in front of it, to draw as a ghost,
 * and which spots another block has taken.
 */
public class BuildProjectorTile extends TileBase
{
    /** Ticks between two looks at which of the building's blocks are missing. */
    public static final int LOOK_TICKS = 20;

    private @Nullable UUID           recordingId;
    /** Who set the memoriam down: an Officiant only rebuilds from its own owner's hoard for them. */
    private @Nullable UUID           setBy;
    private @Nullable BuildRecording recording;

    /** On the client: the blocks still missing, where each goes and as what, and the spots another block has taken. */
    private List<Cell>     missing   = List.of();
    private List<BlockPos> conflicts = List.of();
    private long           lookedAt  = Long.MIN_VALUE / 2;
    /** On the client, when it first showed, so the ghost fades in from then. */
    private long           shownAt   = Long.MIN_VALUE;

    /** A block of the building where it stands in front of the projector, turned as it is. */
    public record Cell(BlockPos pos, BlockState state)
    {
    }

    public BuildProjectorTile(BlockPos pos, BlockState state)
    {
        super(RecollectionContent.BUILD_PROJECTOR_TILE, pos, state);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, BuildProjectorTile projector)
    {
        long now = level.getGameTime();
        if (projector.shownAt == Long.MIN_VALUE && projector.recording != null)
            projector.shownAt = now;
        if (projector.recording != null && now - projector.lookedAt >= LOOK_TICKS)
        {
            projector.lookedAt = now;
            var missing = new ArrayList<Cell>();
            var conflicts = new ArrayList<BlockPos>();
            projector.survey(level, missing::add, conflicts::add);
            projector.missing = List.copyOf(missing);
            projector.conflicts = List.copyOf(conflicts);
        }
    }

    /**
     * Goes over the building from the ground up: each block not yet standing where it goes is missing if its spot is free, or a conflict if another block
     * holds it. Only blocks that have an item are counted, so neither fluids nor fire are rebuilt.
     */
    public void survey(Level level, Consumer<Cell> missing, Consumer<BlockPos> conflict)
    {
        // Through the getter, so a server that reloaded the projector finds its recording again before any client asks for it
        var recording = recording();
        if (recording == null)
            return;
        var facing = getBlockState().getValue(BuildProjectorBlock.FACING);
        var rotation = BuildFrame.rotation(recording, facing);
        var origin = floorOrigin(level);
        for (int y = 0; y < recording.sizeY(); y++)
            for (int z = 0; z < recording.sizeZ(); z++)
                for (int x = 0; x < recording.sizeX(); x++)
                {
                    var wanted = asBuilt(recording.at(x, y, z));
                    if (wanted.isAir() || wanted.getBlock().asItem() == net.minecraft.world.item.Items.AIR)
                        continue;
                    var pos = BuildFrame.worldOf(recording, origin, facing, x, y, z);
                    var standing = level.getBlockState(pos);
                    if (standing.is(wanted.getBlock()))
                        continue;
                    if (standing.canBeReplaced())
                        missing.accept(new Cell(pos, wanted.rotate(rotation)));
                    else
                        conflict.accept(pos);
                }
    }

    /**
     * Where the building is measured from: the projector, or the Officiant under it, so that a building rebuilt by an Officiant stands on the Officiant's
     * ground rather than a block above it.
     */
    public BlockPos floorOrigin(Level level)
    {
        return level.getBlockState(worldPosition.below()).is(WorksContent.OFFICIANT) ? worldPosition.below() : worldPosition;
    }

    /**
     * How many items placing this state takes: none for the half of a door, tall plant or bed that comes with the other, two for a double slab, and one for
     * each candle, pickle, egg, petal, leaf or layer it stands as. The half that comes free is the one that drops nothing broken alone (a door's upper, a
     * bed's foot), so a free half standing without its other never breaks into an item.
     */
    public static int itemsFor(BlockState state)
    {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER)
            return 0;
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT)
            return 0;
        // A window is one item however many blocks it fills
        if (state.getBlock() instanceof net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassBlock window)
            return window.tileOf(state) == 0 ? 1 : 0;
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE) && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE)
            return 2;
        for (var count : COUNTS)
            if (state.hasProperty(count))
                return state.getValue(count);
        return 1;
    }

    /** Properties that count how many of the block's item a state stands for. */
    private static final IntegerProperty[] COUNTS = { BlockStateProperties.CANDLES, BlockStateProperties.PICKLES, BlockStateProperties.EGGS,
            BlockStateProperties.FLOWER_AMOUNT, BlockStateProperties.SEGMENT_AMOUNT, BlockStateProperties.LAYERS };

    /**
     * The state a recorded one is rebuilt as: what it had grown or held left out, a crop or bush as just planted, a hive without honey, a composter, anchor
     * or cauldron empty, so a block never comes back worth more than the item it took.
     */
    public static BlockState asBuilt(BlockState state)
    {
        if (state.getBlock() instanceof AbstractCauldronBlock && !state.is(Blocks.CAULDRON))
            return Blocks.CAULDRON.defaultBlockState();
        // A matrix's columns come with its core, and a great storage's blocks are laid loose and join into a cube as the last one stands
        if (state.getBlock() instanceof RavenousStorageMatrixBlock)
            return state.getValue(RavenousStorageMatrixBlock.PART) == RavenousStorageMatrixPart.BASE ? state.getBlock().defaultBlockState() : Blocks.AIR.defaultBlockState();
        if (state.getBlock() instanceof GreatRavenousStorageBlock)
            return state.getBlock().defaultBlockState();
        for (var property : state.getProperties())
        {
            if (property.getName().equals("age") || property == BlockStateProperties.BERRIES || property == BlockStateProperties.LEVEL_HONEY
                || property == BlockStateProperties.LEVEL_COMPOSTER || property == BlockStateProperties.RESPAWN_ANCHOR_CHARGES
                || property == BoundlessVesselBlock.FILL)
                state = reset(state, property);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState reset(BlockState state, Property<T> property)
    {
        return state.setValue(property, state.getBlock().defaultBlockState().getValue(property));
    }

    public void setRecording(UUID id, @Nullable BuildRecording recording)
    {
        this.recordingId = id;
        this.recording = recording;
        setChanged();
        sync();
    }

    public @Nullable UUID recordingId()
    {
        return recordingId;
    }

    public void setSetBy(UUID player)
    {
        setBy = player;
        setChanged();
    }

    /** Whether an owner's Officiant may rebuild for this projector: they set it down, or it was set before projectors kept who did. */
    public boolean setFor(UUID owner)
    {
        return setBy == null || setBy.equals(owner);
    }

    public @Nullable BuildRecording recording()
    {
        if (recording == null && recordingId != null && level instanceof ServerLevel server)
            recording = BuildRecordings.find(server.getServer(), recordingId);
        return recording;
    }

    public List<Cell> missing()
    {
        return missing;
    }

    public List<BlockPos> conflicts()
    {
        return conflicts;
    }

    public long shownAt()
    {
        return shownAt;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        var tag = super.getUpdateTag(registries);
        var recording = recording();
        if (recording != null)
            tag.store("recording", BuildRecording.CODEC, recording);
        return tag;
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        recordingId = input.read("recording_id", UUIDUtil.CODEC).orElse(null);
        setBy = input.read("set_by", UUIDUtil.CODEC).orElse(null);
        input.read("recording", BuildRecording.CODEC).ifPresent(read ->
        {
            recording = read;
            lookedAt = Long.MIN_VALUE / 2;
        });
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (recordingId != null)
            output.store("recording_id", UUIDUtil.CODEC, recordingId);
        if (setBy != null)
            output.store("set_by", UUIDUtil.CODEC, setBy);
    }

    /** Broken, it gives back its memoriam carrying the recording. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components)
    {
        super.collectImplicitComponents(components);
        if (recordingId != null)
            components.set(RecollectionContent.BUILD_RECORDING, recordingId);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components)
    {
        super.applyImplicitComponents(components);
        var id = components.get(RecollectionContent.BUILD_RECORDING);
        if (id != null)
            recordingId = id;
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output)
    {
        output.discard("recording_id");
    }

    /** Whether the block above an Officiant is a projector worth working, for the Officiant. */
    public static @Nullable BuildProjectorTile above(@Nullable Level level, BlockPos officiant)
    {
        return level != null && level.getBlockEntity(officiant.above()) instanceof BuildProjectorTile projector ? projector : null;
    }
}
