package net.voxelindustry.voidheart.client.render.door;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.door.DoorGuises;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The doors a Void Key linked, drawn on this client as void doors. Once settled, a door's chunk draws it so ({@link DoorGuiseModel}); while it turns,
 * {@link DoorGuiseRender} draws the void door over it through {@code door_guise.fsh}. Turning in, the void door seeps out from where the key touched,
 * and only once it covers the door does the chunk take over. Turning back, the chunk shows the door's own look at once and the void door drawn over it
 * goes, front running out from its middle. The doors linked when this client first hears of its level show as void doors at once.
 */
public final class DoorGuise
{
    public static final int   IN_TICKS   = 30;
    public static final int   OUT_TICKS  = 20;
    /** How long the void door is still drawn over the door once it covers it, while the chunk is rebuilt beneath. */
    public static final int   HOLD_TICKS = 6;
    /** Matches {@code RIM} in the shader. */
    public static final float RIM        = 0.08F;

    private static final float SPREAD_VOLUME = 1.0F;
    private static final float SPREAD_PITCH  = 0.7F;
    private static final int   MOTES_PER_TICK = 2;
    private static final int   MOTE_TRIES     = 16;
    /** How near the front a mote lifts off, as a share of the whole run. */
    private static final float MOTE_BAND      = 0.06F;
    private static final double MOTE_LIFT     = 0.015;

    /** Where a front runs from when no key touched the door: its middle. */
    static final Vec3 MIDDLE = new Vec3(0.5, 1, 0.5);

    /** Settled doors, by their lower half, read by the chunk builders. */
    private static final Set<BlockPos> SETTLED = ConcurrentHashMap.newKeySet();
    static final Map<BlockPos, Shift> SHIFTS = new HashMap<>();
    private static Set<BlockPos> linked = new HashSet<>();
    private static boolean heard;
    private static @Nullable ClientLevel seenLevel;
    private static long ticks;
    private static final RandomSource RANDOM = RandomSource.create();

    /**
     * A door turning into a void door, or back.
     *
     * @param touch where the front runs from, in blocks from the lower half's corner
     */
    record Shift(boolean in, Vec3 touch, long start)
    {
        float age(float partialTicks)
        {
            return ticks - start + partialTicks;
        }
    }

    private DoorGuise()
    {
    }

    /**
     * Whether the chunk draws the door whose lower half is here as a void door. Called from the chunk builders.
     */
    public static boolean showsVoid(BlockPos lower)
    {
        return SETTLED.contains(lower);
    }

    /**
     * The void door's state matching a door's, half, hinge and swing alike.
     */
    public static BlockState voidStateOf(BlockState door)
    {
        return VoidHeartBlocks.VOID_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, door.getValue(DoorBlock.FACING))
                .setValue(DoorBlock.HALF, door.getValue(DoorBlock.HALF))
                .setValue(DoorBlock.HINGE, door.getValue(DoorBlock.HINGE))
                .setValue(DoorBlock.OPEN, door.getValue(DoorBlock.OPEN));
    }

    /**
     * Whether this door is one that turns: any door but a void door or a Rift Key's entry, which look as they are.
     */
    public static boolean turns(BlockState state)
    {
        return state.getBlock() instanceof DoorBlock && !state.is(VoidHeartBlocks.VOID_DOOR) && !state.is(VoidHeartBlocks.RIFT_ENTRY);
    }

    /**
     * How far the front has run, from 0 before it reaches the door to 1 past its far end.
     */
    public static float front(boolean in, float age)
    {
        float t = Mth.clamp(age / (in ? IN_TICKS : OUT_TICKS), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static void receive(DoorGuises.Guises guises)
    {
        var level = Minecraft.getInstance().level;
        follow(level);
        if (level == null)
            return;
        var now = new HashSet<BlockPos>(guises.doors());
        if (!heard)
        {
            heard = true;
            linked = now;
            SETTLED.addAll(now);
            now.forEach(door -> dirty(level, door));
            return;
        }

        var touches = new HashMap<BlockPos, Vec3>();
        guises.touches().forEach(touch -> touches.put(touch.door(), touch.at()));
        for (var door : now)
        {
            if (linked.contains(door))
                continue;
            var touch = touches.get(door);
            var local = touch == null ? MIDDLE : new Vec3(Mth.clamp(touch.x - door.getX(), 0, 1), Mth.clamp(touch.y - door.getY(), 0, 2),
                    Mth.clamp(touch.z - door.getZ(), 0, 1));
            SHIFTS.put(door, new Shift(true, local, ticks));
            if (touch != null)
                Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, SPREAD_VOLUME,
                        SPREAD_PITCH, RANDOM, touch.x, touch.y, touch.z));
        }
        for (var door : linked)
        {
            if (now.contains(door))
                continue;
            boolean wasShown = SETTLED.remove(door) || SHIFTS.containsKey(door);
            SHIFTS.remove(door);
            if (wasShown)
            {
                SHIFTS.put(door, new Shift(false, MIDDLE, ticks));
                dirty(level, door);
            }
        }
        linked = now;
    }

    public static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        follow(level);
        if (level == null)
            return;
        ticks++;

        SHIFTS.entrySet().removeIf(entry ->
        {
            var door = entry.getKey();
            var shift = entry.getValue();
            float age = shift.age(0);
            if (!shift.in())
                return age >= OUT_TICKS;
            if (age >= IN_TICKS && SETTLED.add(door))
                dirty(level, door);
            if (age < IN_TICKS)
                motes(level, door, shift, front(true, age));
            return age >= IN_TICKS + HOLD_TICKS;
        });
    }

    /**
     * Teal motes lifting off the front as it runs, on the door's own faces.
     */
    private static void motes(ClientLevel level, BlockPos door, Shift shift, float front)
    {
        var state = level.getBlockState(door);
        if (!turns(state))
            return;
        var bounds = state.getShape(level, door).bounds();
        if (bounds.getSize() <= 0)
            return;
        float run = front * (1 + 2 * RIM) - RIM;
        int made = 0;
        for (int tries = 0; tries < MOTE_TRIES && made < MOTES_PER_TICK; tries++)
        {
            double x = bounds.minX + RANDOM.nextDouble() * (bounds.maxX - bounds.minX);
            double y = RANDOM.nextDouble() * 2;
            double z = bounds.minZ + RANDOM.nextDouble() * (bounds.maxZ - bounds.minZ);
            // Onto one of the panel's broad faces
            if (bounds.maxX - bounds.minX < bounds.maxZ - bounds.minZ)
                x = RANDOM.nextBoolean() ? bounds.minX - 0.02 : bounds.maxX + 0.02;
            else
                z = RANDOM.nextBoolean() ? bounds.minZ - 0.02 : bounds.maxZ + 0.02;
            var touch = shift.touch();
            double farthest = new Vec3(Math.max(touch.x, 1 - touch.x), Math.max(touch.y, 2 - touch.y), Math.max(touch.z, 1 - touch.z)).length();
            double reach = new Vec3(x, y, z).distanceTo(touch) / farthest;
            if (Math.abs(reach * 0.7 + 0.15 - run) > MOTE_BAND)
                continue;
            level.addParticle(ParticleTypes.GLOW, door.getX() + x, door.getY() + y, door.getZ() + z, 0, MOTE_LIFT, 0);
            made++;
        }
    }

    private static void dirty(ClientLevel level, BlockPos door)
    {
        for (var pos : new BlockPos[] { door, door.above() })
            level.setSectionDirtyWithNeighbors(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /**
     * Whether the door whose lower half is here shows as a void door, settled, for tests.
     */
    public static boolean settled(BlockPos door)
    {
        return SETTLED.contains(door) && !SHIFTS.containsKey(door);
    }

    /**
     * Whether the door whose lower half is here is turning, either way, for tests.
     */
    public static boolean turning(BlockPos door)
    {
        return SHIFTS.containsKey(door);
    }

    /**
     * How long the door whose lower half is here has been turning, in ticks, or -1, for tests.
     */
    public static float turnAge(BlockPos door)
    {
        var shift = SHIFTS.get(door);
        return shift == null ? -1 : shift.age(0);
    }

    static long ticks()
    {
        return ticks;
    }

    static boolean isLower(BlockState state)
    {
        return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
    }

    /**
     * Starts afresh in a new level, whichever of a tick or the server's word notices it first.
     */
    private static void follow(@Nullable ClientLevel level)
    {
        if (level != seenLevel)
            clear();
        seenLevel = level;
    }

    private static void clear()
    {
        SETTLED.clear();
        SHIFTS.clear();
        linked = new HashSet<>();
        heard = false;
    }
}
