package net.voxelindustry.voidheart.common.content.underway;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates.Gate;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blast gates thrown open from a station's signal cabin, which stay open for good. A gate rises a row at a time into its lintel, as far as its chunks
 * are loaded; whatever of it was not loaded is drawn up as its chunks next load.
 */
public class UnderwayGateOpening extends SavedData
{
    private record Entry(long gate, long openedAt)
    {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("gate").forGetter(Entry::gate),
                Codec.LONG.fieldOf("opened_at").forGetter(Entry::openedAt)
        ).apply(instance, Entry::new));
    }

    public static final Codec<UnderwayGateOpening> CODEC = Entry.CODEC.listOf().fieldOf("gates").codec().xmap(UnderwayGateOpening::new, UnderwayGateOpening::entries);
    public static final SavedDataType<UnderwayGateOpening> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "underway_gates"), UnderwayGateOpening::new, CODEC,
            null);

    /** How far the grind of a rising gate carries. */
    private static final float GRIND_VOLUME = 4.0F;
    /** How far over or under its level's floor a unit of the section may stand, and how far past its post it may have walked, when looking for it. */
    private static final int UNIT_DEPTH = 16;
    private static final int UNIT_WANDER = 48;

    private final Map<Long, Long> opened = new HashMap<>();
    // How many rows of each gate still rising were drawn up, so each row is drawn once; unsaved, the first tick after a load draws them all again
    private final Map<Long, Integer> drawn = new HashMap<>();
    private final Queue<ChunkPos> loaded = new ArrayDeque<>();

    public UnderwayGateOpening()
    {
    }

    private UnderwayGateOpening(List<Entry> entries)
    {
        for (var entry : entries)
            opened.put(entry.gate(), entry.openedAt());
    }

    private List<Entry> entries()
    {
        return opened.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue())).toList();
    }

    /** @return the gates of the Daedalus, or null in any other dimension */
    public static @Nullable UnderwayGateOpening of(ServerLevel level)
    {
        return level.dimension() == VoidDaedalus.WORLD_KEY ? level.getDataStorage().computeIfAbsent(TYPE) : null;
    }

    public static void tickLevel(ServerLevel level)
    {
        var gates = of(level);
        if (gates != null)
            gates.tick(level);
    }

    public static void chunkLoaded(ServerLevel level, ChunkPos chunk)
    {
        var gates = of(level);
        // Blocks are taken a tick later, once the chunk is fully part of the level
        if (gates != null && !gates.opened.isEmpty())
            gates.loaded.add(chunk);
    }

    public boolean isOpen(Gate gate)
    {
        return opened.containsKey(gate.pack());
    }

    /** @return the gates that were still shut and now rise */
    public List<Gate> open(ServerLevel level, List<Gate> gates)
    {
        var raised = new ArrayList<Gate>();
        for (var gate : gates)
        {
            if (opened.putIfAbsent(gate.pack(), level.getGameTime()) == null)
                raised.add(gate);
        }
        if (!raised.isEmpty())
            setDirty();
        return raised;
    }

    /** Shuts a gate again, for review: its blocks are written back where its chunks are loaded. */
    public boolean close(ServerLevel level, Gate gate)
    {
        if (opened.remove(gate.pack()) == null)
            return false;
        drawn.remove(gate.pack());
        setDirty();
        var shut = VoidHeartBlocks.UNDERWAY_BLAST_GATE.defaultBlockState();
        for (int y = Gate.minY(); y <= Gate.maxY(); y++)
        {
            for (int x = gate.minX(); x <= gate.maxX(); x++)
            {
                for (int z = gate.minZ(); z <= gate.maxZ(); z++)
                {
                    var pos = new BlockPos(x, y, z);
                    if (level.isLoaded(pos))
                        level.setBlock(pos, shut, Block.UPDATE_ALL);
                }
            }
        }
        return true;
    }

    private void tick(ServerLevel level)
    {
        long now = level.getGameTime();
        for (var entry : opened.entrySet())
        {
            int rows = UnderwayGates.rowsRaised(entry.getValue(), now);
            int before = drawn.getOrDefault(entry.getKey(), UnderwayGates.isRisen(entry.getValue(), now) ? UnderwayGates.ROWS : 0);
            if (rows <= before)
                continue;
            drawn.put(entry.getKey(), rows);
            var gate = Gate.of(entry.getKey());
            for (int row = before; row < rows; row++)
                drawUp(level, gate, row, null);
            rose(level, gate, rows);
        }

        for (var chunk = loaded.poll(); chunk != null; chunk = loaded.poll())
        {
            if (!level.hasChunk(chunk.x(), chunk.z()))
                continue;
            for (var entry : opened.entrySet())
            {
                var gate = Gate.of(entry.getKey());
                if (gate.maxX() < chunk.getMinBlockX() || gate.minX() > chunk.getMaxBlockX() || gate.maxZ() < chunk.getMinBlockZ() || gate.minZ() > chunk.getMaxBlockZ())
                    continue;
                int rows = UnderwayGates.rowsRaised(entry.getValue(), now);
                for (int row = 0; row < rows; row++)
                    drawUp(level, gate, row, chunk);
            }
        }
    }

    /** Takes a row of the gate up into its lintel, where it is loaded and, if given, in that chunk alone. */
    private static void drawUp(ServerLevel level, Gate gate, int row, @Nullable ChunkPos only)
    {
        int y = Gate.minY() + row;
        for (int x = gate.minX(); x <= gate.maxX(); x++)
        {
            for (int z = gate.minZ(); z <= gate.maxZ(); z++)
            {
                if (only != null && (x >> 4 != only.x() || z >> 4 != only.z()))
                    continue;
                var pos = new BlockPos(x, y, z);
                if (level.isLoaded(pos) && level.getBlockState(pos).is(VoidHeartBlocks.UNDERWAY_BLAST_GATE))
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** The grind of a row going up, with dust shaken down off its new edge, and the boom of the gate meeting its stop. */
    private static void rose(ServerLevel level, Gate gate, int rows)
    {
        var centre = new BlockPos((int) Math.floor(gate.centreX()), Gate.minY() + rows, (int) Math.floor(gate.centreZ()));
        if (!level.isLoaded(centre))
            return;
        boolean risen = rows >= UnderwayGates.ROWS;
        double edge = Gate.minY() + rows;
        var dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, VoidHeartBlocks.UNDERWAY_BLAST_GATE.defaultBlockState());
        double spreadX = (gate.maxX() - gate.minX() + 1) / 2.0;
        double spreadZ = (gate.maxZ() - gate.minZ() + 1) / 2.0;
        level.sendParticles(dust, gate.centreX(), edge, gate.centreZ(), risen ? 12 : 30, spreadX * 0.8, 0.05, spreadZ * 0.8, 0);
        level.sendParticles(ParticleTypes.POOF, gate.centreX(), edge, gate.centreZ(), risen ? 4 : 8, spreadX * 0.6, 0.05, spreadZ * 0.6, 0.01);
        level.playSound(null, gate.centreX(), edge, gate.centreZ(), risen ? VoidHeartSounds.UNDERWAY_BLAST_GATE_STOP : VoidHeartSounds.UNDERWAY_BLAST_GATE_GRIND,
                SoundSource.BLOCKS, GRIND_VOLUME, 1.0F);
    }

    /** What a pull of a lever frame's lever answers, or null when that lever frame works no gates. */
    public static @Nullable Component pull(ServerLevel level, BlockPos lever, ServerPlayer player)
    {
        var gates = of(level);
        var key = UnderwaySecurity.Key.at(lever);
        if (gates == null || key == null || key.section() != UnderwaySection.RAIL)
            return null;
        var district = key.district();
        var fort = UnderwayPlans.fort(level.getSeed(), district);
        if (fort.node() == UnderwayNode.POST || !UnderwayGates.isLeverRoom(fort, lever.getX(), lever.getY(), lever.getZ()))
            return null;

        var security = UnderwaySecurity.of(level);
        if (security != null && !security.isSecured(level, key) && !isCleared(level, key, fort))
        {
            level.playSound(null, lever, VoidHeartSounds.UNDERWAY_LEVER_FRAME_JAM, SoundSource.BLOCKS, 1.0F, 1.0F);
            return Component.translatable("voidheart.underway.levers.locked");
        }
        var raised = gates.open(level, UnderwayGates.ofLevers(level.getSeed(), district));
        level.playSound(null, lever, VoidHeartSounds.UNDERWAY_LEVER_FRAME_THROW, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (raised.isEmpty())
            return Component.translatable("voidheart.underway.levers.open");
        // The gates are far off: their grind reaches the cabin only as a far boom
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.25F, 0.4F);
        return Component.translatable(raised.size() == 1 ? "voidheart.underway.levers.thrown_one" : "voidheart.underway.levers.thrown");
    }

    /**
     * Whether nothing of a section's security still stands, read from the world rather than the plan's count. A fort written before some of its units
     * were planned never posted those, so its count of wrecks never reaches today's plan; this lets its levers work once what was posted has fallen.
     * Every chunk a unit of the section was posted in must have its entities loaded, or it cannot be told.
     */
    private static boolean isCleared(ServerLevel level, UnderwaySecurity.Key key, net.voxelindustry.voidheart.common.world.underway.UnderwayFort fort)
    {
        var frame = fort.frame();
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (var unit : fort.units())
        {
            if (unit.section() != key.section())
                continue;
            int x = frame.x(unit.along(), unit.across());
            int z = frame.z(unit.along(), unit.across());
            if (!level.areEntitiesLoaded(ChunkPos.pack(x >> 4, z >> 4)))
                return false;
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }
        if (minX > maxX)
            return true;
        var floor = key.section().floorY();
        var around = new net.minecraft.world.phys.AABB(minX, floor - UNIT_DEPTH, minZ, maxX + 1, floor + UNIT_DEPTH, maxZ + 1).inflate(UNIT_WANDER, 0, UNIT_WANDER);
        return level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, around, mob -> mob.isAlive() && key.equals(sectionOf(mob))).isEmpty();
    }

    private static UnderwaySecurity.@Nullable Key sectionOf(net.minecraft.world.entity.Mob mob)
    {
        var link = mob instanceof net.voxelindustry.voidheart.common.content.underway.security.SecurityMob unit ? unit.link()
                : mob instanceof net.voxelindustry.voidheart.common.content.underway.security.MountedUnit mounted ? mounted.link() : null;
        return link != null && link.isPosted() ? link.key() : null;
    }
}
