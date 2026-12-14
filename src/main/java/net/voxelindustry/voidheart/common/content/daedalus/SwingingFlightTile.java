package net.voxelindustry.voidheart.common.content.daedalus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusFlights;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusFlights.Flight;
import net.voxelindustry.voidheart.common.world.daedalus.FlightCycle;
import net.voxelindustry.voidheart.common.world.daedalus.FlightCycle.Phase;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Keeps a stairwell's swinging flight's clock from the turntable it turns on, and which of its two ways it lies. While a player is near it shudders,
 * dust sifting from under it, its chains rattling and its turntable grinding, then it swings: its blocks are taken up at once, so whoever stands on
 * them falls, and the clients draw them turning a quarter round the well's middle ({@code SwingingFlightRender}) until they are set down on its other
 * way. Where it left the walkways their rails close behind it, and where it lands they open. A block wedged where it would land jams it for that cycle.
 */
public class SwingingFlightTile extends BlockEntity
{
    /** How near a player must be for the flight to swing: no one sees the rest. */
    static final double REACH = 48;
    private static final int RATTLE_EVERY_TICKS = 4;
    private static final int GRIND_EVERY_TICKS = 10;
    private static final int MEND_EVERY_TICKS = 20;
    private static final float RATTLE_PITCH_LOW = 0.6F;
    private static final float RATTLE_PITCH_RISE = 0.5F;
    private static final BlockParticleOption DUST = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.CONCRETE_POWDER.lightGray().defaultBlockState());

    /** A block the flight carries round as it swings, by where it lies along, across and up from its low deck. */
    public record Piece(int along, int across, int up, BlockState state)
    {
        static final Codec<Piece> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("along").forGetter(Piece::along),
                Codec.INT.fieldOf("across").forGetter(Piece::across),
                Codec.INT.fieldOf("up").forGetter(Piece::up),
                BlockState.CODEC.fieldOf("state").forGetter(Piece::state)
        ).apply(instance, Piece::new));
    }

    private FlightCycle cycle;
    /** How far its clock was moved on for review. */
    private long shift;

    private int size;
    private int ground;
    private int first = -1;
    private int way = -1;

    private int swingFrom = -1;
    private int swingTo = -1;
    private long swingCycle = Long.MIN_VALUE;
    private long armedCycle = Long.MIN_VALUE;
    private long triedCycle = Long.MIN_VALUE;
    private long jammedCycle = Long.MIN_VALUE;
    private List<Piece> pieces = List.of();
    /** How many swings it has started, so a client tells a new one from the last. */
    private int swings;

    /** On a client, its game time when it saw this swing start, so a clock trailing the server's still draws it from then. */
    private long seenAt = Long.MIN_VALUE;

    public SwingingFlightTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.SWINGING_FLIGHT, pos, state);
    }

    /** Sets the flight it turns, as the generator lays it. */
    public void lead(Flight flight)
    {
        size = flight.size();
        ground = flight.groundY();
        first = flight.first();
        way = flight.initial();
        setChanged();
    }

    public boolean hasFlight()
    {
        return size > DaedalusFlights.RISE && first >= 0;
    }

    /** Its flight, laid the way it lies now. */
    public Flight flight()
    {
        int wellX = worldPosition.getX() - size / 2 + 1;
        int wellZ = worldPosition.getZ() - size / 2 + 1;
        return new Flight(wellX, wellZ, size, ground, worldPosition.getY() - DaedalusFlights.TURNTABLE_UP, first, way);
    }

    /** The way it lies now, or is swinging from. */
    public int way()
    {
        return way;
    }

    public boolean isSwinging()
    {
        return swingFrom >= 0;
    }

    public int swingFrom()
    {
        return swingFrom;
    }

    public int swingTo()
    {
        return swingTo;
    }

    public List<Piece> pieces()
    {
        return pieces;
    }

    public int swings()
    {
        return swings;
    }

    /**
     * How far round the swing under way has come, from 0 to 1, for the clients to draw: by the flight's own clock, which the server lands it by, or from
     * when this client saw it start if its clock trails the server's.
     */
    public float swingProgress(long gameTime, float partialTicks)
    {
        float byClock = cycle().swingProgress(gameTime + shift, partialTicks, swingCycle);
        float sinceSeen = seenAt == Long.MIN_VALUE ? 0 : Math.clamp((gameTime - seenAt + partialTicks) / FlightCycle.SWING_TICKS, 0, 1);
        return Math.max(byClock, sinceSeen);
    }

    /** Its state in words, for review. */
    public String describe(Level level)
    {
        long time = level.getGameTime() + shift;
        return "way " + way + (isSwinging() ? ", swinging " + swingFrom + " to " + swingTo + " with " + pieces.size() + " blocks" : ", at rest") + ", "
               + cycle().phase(time).getSerializedName() + " in cycle " + cycle().cycle(time) + " (armed " + armedCycle + ", jammed " + jammedCycle + ")";
    }

    private FlightCycle cycle()
    {
        if (cycle == null)
            cycle = new FlightCycle(FlightCycle.seed(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()));
        return cycle;
    }

    /** Moves the clock on so the warning starts now, for review. */
    public void warnNow(Level level)
    {
        shift += cycle().shiftTo(level.getGameTime() + shift, Phase.WARN);
        setChanged();
    }

    void tick(Level level)
    {
        if (!(level instanceof ServerLevel server) || !hasFlight())
            return;
        long now = level.getGameTime();
        long time = now + shift;
        var phase = cycle().phase(time);
        long index = cycle().cycle(time);
        var flight = flight();

        if (isSwinging())
        {
            mend(server, flight, swingFrom);
            if (phase != Phase.SWING || swingCycle != index)
                land(server, flight);
            else if (now % GRIND_EVERY_TICKS == 0)
                sound(server, middle(flight), VoidHeartSounds.SWINGING_FLIGHT_GRIND, 0.9F, 0.8F);
            return;
        }
        // The rails where it doesn't lie stay closed, mended once whatever stood in a gap has gone
        if (now % MEND_EVERY_TICKS == 0)
            mend(server, flight, flight.other(way));
        if (phase == Phase.REST)
            return;
        if (armedCycle != index)
        {
            // Never swings without its warning: a flight come upon mid-cycle waits for the next
            if (phase != Phase.WARN || !server.hasNearbyAlivePlayer(flight.centreX(), flight.floorY() + 1, flight.centreZ(), REACH))
                return;
            armedCycle = index;
            setChanged();
        }
        if (phase == Phase.WARN)
        {
            warn(server, flight, cycle().warning(time));
            return;
        }
        if (jammedCycle == index)
        {
            if (now % GRIND_EVERY_TICKS == 0)
                sound(server, middle(flight), VoidHeartSounds.SWINGING_FLIGHT_GRIND, 1, 0.6F);
            return;
        }
        if (triedCycle == index)
            return;
        triedCycle = index;
        setChanged();
        var taken = collect(level, flight, way);
        if (taken == null || jammed(level, flight, way, taken))
        {
            jammedCycle = index;
            sound(server, middle(flight), VoidHeartSounds.SWINGING_FLIGHT_GRIND, 1, 0.6F);
            return;
        }
        swing(server, flight, taken, index);
    }

    private static BlockPos at(Flight flight, int way, Piece piece)
    {
        return new BlockPos(flight.x(way, piece.along(), piece.across()), flight.floorY() + piece.up(), flight.z(way, piece.along(), piece.across()));
    }

    /**
     * Everything lying on the flight this way, from its low deck up to its high one, but its column and turntable.
     *
     * @return null when something it holds can't be carried: a block entity or an unbreakable block
     */
    static List<Piece> collect(Level level, Flight flight, int way)
    {
        var taken = new ArrayList<Piece>();
        var pos = new BlockPos.MutableBlockPos();
        for (int along = 0; along < flight.size(); along++)
        {
            for (int across = 0; across < DaedalusFlights.WIDTH; across++)
            {
                int x = flight.x(way, along, across);
                int z = flight.z(way, along, across);
                for (int up = 0; up <= DaedalusFlights.RISE; up++)
                {
                    int y = flight.floorY() + up;
                    if (flight.isPivot(x, y, z))
                        continue;
                    var state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir())
                        continue;
                    if (state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0)
                        return null;
                    taken.add(new Piece(along, across, up, state));
                }
            }
        }
        return taken;
    }

    /** Whether something it can't sweep aside stands where any of its blocks would land, outside where it lies now. */
    static boolean jammed(Level level, Flight flight, int from, List<Piece> taken)
    {
        var footprint = new HashSet<Long>();
        for (int along = 0; along < flight.size(); along++)
        {
            for (int across = 0; across < DaedalusFlights.WIDTH; across++)
                footprint.add(BlockPos.asLong(flight.x(from, along, across), 0, flight.z(from, along, across)));
        }
        int to = flight.other(from);
        for (var piece : taken)
        {
            var target = at(flight, to, piece);
            if (footprint.contains(BlockPos.asLong(target.getX(), 0, target.getZ())))
                continue;
            var there = level.getBlockState(target);
            if (!there.isAir() && !there.canBeReplaced())
                return true;
        }
        return false;
    }

    /** Takes the flight up from under whoever stands on it and starts it swinging, the clients drawing it round. */
    private void swing(ServerLevel level, Flight flight, List<Piece> taken, long index)
    {
        var air = Blocks.AIR.defaultBlockState();
        // Every piece comes away before anything round it hears of it, so a piece hanging on another, such as a torch on a tread, is carried rather
        // than also dropped as its support goes
        // Taken up, not lost: the stone it carries isn't the maze's to knit back where it stood
        KnittingWalls.hush(() ->
        {
            for (var piece : taken)
                level.setBlock(at(flight, way, piece), air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        for (var piece : taken)
        {
            var pos = at(flight, way, piece);
            air.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, air.getBlock());
            // What a piece tells round it as it goes, now none is left to drop: a powered rail's or plate's power leaving the blocks it fed
            piece.state().affectNeighborsAfterRemoval(level, pos, false);
        }
        swingFrom = way;
        swingTo = flight.other(way);
        swingCycle = index;
        pieces = List.copyOf(taken);
        swings++;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        mend(level, flight, swingFrom);
        sound(level, middle(flight), VoidHeartSounds.SWINGING_FLIGHT_SWING, 1.2F, 1);
    }

    /**
     * Sets the flight down on the way it swung onto, turned a quarter, sweeping aside what little stood there, and opens the rails it lands at. A block
     * wedged where it lands since it was taken up sends it back the way it came, unless that is wedged too.
     */
    private void land(ServerLevel level, Flight flight)
    {
        boolean back = jammed(level, flight, swingFrom, pieces) && !jammed(level, flight, swingTo, pieces);
        int onto = back ? swingFrom : swingTo;
        var rotation = back ? Rotation.NONE : flight.turnsClockwise(swingFrom) ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;
        for (var piece : pieces)
        {
            var target = at(flight, onto, piece);
            var there = level.getBlockState(target);
            if (!there.isAir())
                level.destroyBlock(target, true);
            level.setBlock(target, piece.state().rotate(rotation), Block.UPDATE_ALL);
        }
        open(level, flight, onto);
        way = onto;
        swingFrom = -1;
        swingTo = -1;
        pieces = List.of();
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        sound(level, middle(flight), VoidHeartSounds.SWINGING_FLIGHT_LOCK, 1, 1);
    }

    /** The gaps in the walkways' rails where the flight lands this way, low then high. */
    private static List<BlockPos> landings(Flight flight, int way)
    {
        var gaps = new ArrayList<BlockPos>();
        for (int end = 0; end < 2; end++)
        {
            boolean high = end == 1;
            int along = high ? flight.size() : -1;
            for (int across = 0; across < DaedalusFlights.WIDTH; across++)
                gaps.add(new BlockPos(flight.x(way, along, across), flight.landingY(high) + 1, flight.z(way, along, across)));
        }
        return gaps;
    }

    /** Closes the rail where the flight landed this way, wherever nothing stands in the gap, with the wall of the rail beside it. */
    private static void mend(Level level, Flight flight, int way)
    {
        for (var gap : landings(flight, way))
        {
            if (!level.getBlockState(gap).isAir() || !level.getEntities((Entity) null, new AABB(gap), entity -> !entity.isSpectator()).isEmpty())
                continue;
            var rail = railBeside(level, flight, way, gap);
            if (rail != null)
                level.setBlock(gap, Block.updateFromNeighbourShapes(rail.defaultBlockState(), level, gap), Block.UPDATE_ALL);
        }
    }

    /** The wall the walkway's rail is made of, read from beside a gap in it. */
    private static Block railBeside(Level level, Flight flight, int way, BlockPos gap)
    {
        boolean high = gap.getY() > flight.floorY() + 1;
        int along = high ? flight.size() : -1;
        for (int across : new int[] { -1, DaedalusFlights.WIDTH, -2, DaedalusFlights.WIDTH + 1 })
        {
            var state = level.getBlockState(new BlockPos(flight.x(way, along, across), gap.getY(), flight.z(way, along, across)));
            if (state.getBlock() instanceof WallBlock)
                return state.getBlock();
        }
        return null;
    }

    /** Opens the rail where the flight lands this way. */
    private static void open(Level level, Flight flight, int way)
    {
        for (var gap : landings(flight, way))
        {
            if (level.getBlockState(gap).getBlock() instanceof WallBlock)
                level.setBlock(gap, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static Vec3 middle(Flight flight)
    {
        return new Vec3(flight.centreX(), flight.floorY() + DaedalusFlights.RISE / 2.0, flight.centreZ());
    }

    /** Dust sifting from under the flight and grit from where it meets the walkways, its chains rattling faster and its turntable grinding. */
    private void warn(ServerLevel level, Flight flight, float warning)
    {
        var random = level.getRandom();
        int sifts = 1 + (int) (warning * 3);
        for (int sift = 0; sift < sifts; sift++)
        {
            int along = random.nextInt(flight.size());
            int across = random.nextInt(DaedalusFlights.WIDTH);
            double x = flight.x(way, along, across) + random.nextDouble();
            double z = flight.z(way, along, across) + random.nextDouble();
            level.sendParticles(DUST, x, flight.heightAt(along) - 0.05, z, 1, 0, 0, 0, 0);
        }
        long now = level.getGameTime();
        if (now % RATTLE_EVERY_TICKS == 0)
        {
            sound(level, middle(flight), VoidHeartSounds.SWINGING_FLIGHT_RATTLE, 0.9F, RATTLE_PITCH_LOW + RATTLE_PITCH_RISE * warning);
            for (int end = 0; end < 2; end++)
            {
                boolean high = end == 1;
                int along = high ? flight.size() - 1 : 0;
                var deck = level.getBlockState(new BlockPos(flight.x(way, along, 0), flight.landingY(high), flight.z(way, along, 0)));
                if (deck.isAir())
                    continue;
                double x = (flight.x(way, along, 0) + flight.x(way, along, 1)) / 2.0 + 0.5;
                double z = (flight.z(way, along, 0) + flight.z(way, along, 1)) / 2.0 + 0.5;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, deck), x, flight.landingY(high) + 1.02, z, 3, 0.5, 0, 0.5, 0.02);
            }
        }
        if (now % GRIND_EVERY_TICKS == 0)
            sound(level, new Vec3(flight.centreX(), flight.turntableY() + 0.5, flight.centreZ()), VoidHeartSounds.SWINGING_FLIGHT_GRIND, 0.7F, 0.7F + 0.2F * warning);
    }

    private void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch)
    {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch * (0.92F + level.getRandom().nextFloat() * 0.12F));
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putInt("size", size);
        output.putInt("ground", ground);
        output.putInt("first", first);
        output.putInt("way", way);
        output.putLong("shift", shift);
        output.putInt("swingFrom", swingFrom);
        output.putInt("swingTo", swingTo);
        output.putLong("swingCycle", swingCycle);
        output.putLong("armedCycle", armedCycle);
        output.putLong("triedCycle", triedCycle);
        output.putLong("jammedCycle", jammedCycle);
        output.putInt("swings", swings);
        output.store("pieces", Piece.CODEC.listOf(), pieces);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        size = input.getIntOr("size", 0);
        ground = input.getIntOr("ground", 0);
        first = input.getIntOr("first", -1);
        way = input.getIntOr("way", first);
        shift = input.getLongOr("shift", 0);
        swingFrom = input.getIntOr("swingFrom", -1);
        swingTo = input.getIntOr("swingTo", -1);
        swingCycle = input.getLongOr("swingCycle", Long.MIN_VALUE);
        armedCycle = input.getLongOr("armedCycle", Long.MIN_VALUE);
        triedCycle = input.getLongOr("triedCycle", Long.MIN_VALUE);
        jammedCycle = input.getLongOr("jammedCycle", Long.MIN_VALUE);
        int seen = swings;
        swings = input.getIntOr("swings", 0);
        pieces = input.read("pieces", Piece.CODEC.listOf()).map(List::copyOf).orElse(List.of());

        // A way it can't lie is its first; a swing missing either end is no swing
        if (first < 0 || first > 3)
            first = -1;
        else if (way != first && way != (first + 1 & 3))
            way = first;
        if (swingFrom >= 0 && (swingFrom != way || swingTo != (first >= 0 ? flight().other(way) : -1)))
        {
            swingFrom = -1;
            swingTo = -1;
            pieces = List.of();
        }
        if (level != null && level.isClientSide() && isSwinging() && swings != seen)
            seenAt = level.getGameTime();
    }

    /** The clients draw the swing from its blocks, so they are sent the whole of it. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
