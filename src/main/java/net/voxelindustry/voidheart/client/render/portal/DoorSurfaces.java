package net.voxelindustry.voidheart.client.render.portal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Look;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Phase;
import net.voxelindustry.voidheart.common.content.door.DoorSights;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSight;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Every door on this client that leads somewhere, as the server tells it, and the surface its doorway shows while it stands open: the portal's void, with
 * the far side marched through it, a different far side from each side of the door. Opening a door plays the surface's opening at once, with a spark of
 * the rim and a low charge; shutting it drains it back into the threshold; a door gone tears it. A door already open when first seen shows open at once,
 * unless it was raised out of thin air just now.
 */
public final class DoorSurfaces
{
    private static final double HUM_RANGE  = 6;
    private static final int    HUM_EVERY  = 100;
    private static final int    HUM_SPREAD = 60;
    private static final float  HUM_VOLUME = 0.12F;
    private static final float  HUM_PITCH  = 0.6F;

    private static final float OPEN_VOLUME = 0.35F;
    private static final float OPEN_PITCH  = 1.1F;
    /** Sparks thrown off the rim as a door opens, and ink and sparks as a torn one falls apart. */
    private static final int   OPEN_SPARKS = 10;
    private static final int   TEAR_INK    = 4;
    private static final int   TEAR_SPARKS = 6;
    private static final float SPARK_DRIFT = 0.015F;

    /** An open door's panel thinner than this share of its block across is taken for a panel swung aside, and its doorway is the rest. */
    private static final double PANEL_MAX = 0.5;

    static final Map<BlockPos, Surface> SURFACES = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static @Nullable ClientLevel seenLevel;
    private static long ticks;

    static final class Surface
    {
        final BlockPos door;
        /** The door's facing when its far sides were taken: the front side is the one it faces. */
        Direction facing;
        final PortalSightTexture fromFront;
        final PortalSightTexture fromBack;
        boolean leads;
        long raisedAt = Long.MIN_VALUE;
        /** Whether this door was looked at on a tick yet: if not, an open door shows open at once. */
        boolean seen;
        @Nullable Phase phase;
        long phaseStart;
        @Nullable Look closingFrom;
        /** The open part of the doorway across its block, from its low to its high coordinate along the axis across it. */
        double openFrom = 0;
        double openTo   = 1;
        /** How far the doorway's plane stands from its block's middle along the door's facing, where the shut panel stands. */
        double planeShift;
        long humAt;

        Surface(BlockPos door)
        {
            this.door = door;
            this.facing = Direction.NORTH;
            var name = "door_sight/" + door.getX() + "_" + door.getY() + "_" + door.getZ();
            fromFront = new PortalSightTexture(name + "_front", PortalSurfaceRender::doorSurfaceType);
            fromBack = new PortalSightTexture(name + "_back", PortalSurfaceRender::doorSurfaceType);
        }

        void enter(Phase phase)
        {
            closingFrom = phase == Phase.DRAINING || phase == Phase.TEARING ? look(0) : null;
            this.phase = phase;
            this.phaseStart = ticks;
        }

        Look look(float partialTicks)
        {
            if (phase == null)
                return new Look(0, 0, 0, 0);
            var look = DoorSurfaceTimeline.at(phase, age(partialTicks));
            if (closingFrom == null)
                return look;
            return new Look(Math.min(look.rim(), closingFrom.rim()), Math.min(look.spread(), closingFrom.spread()),
                    Math.min(look.sight(), closingFrom.sight()), look.tear());
        }

        float age(float partialTicks)
        {
            return ticks - phaseStart + partialTicks;
        }

        boolean showing()
        {
            return phase == Phase.OPENING || phase == Phase.OPEN;
        }

        boolean drawn()
        {
            return phase != null;
        }

        /**
         * The middle of the doorway, in the plane the shut panel stands in, so the open panel swings clear of it from its hinge.
         */
        Vec3 middle()
        {
            var middle = DoorSights.middle(door);
            return facing.getAxis() == Direction.Axis.X ? middle.add(planeShift, 0, 0) : middle.add(0, 0, planeShift);
        }

        void close()
        {
            fromFront.close();
            fromBack.close();
        }
    }

    private DoorSurfaces()
    {
    }

    public static void receive(DoorSights.Sight sight)
    {
        var level = Minecraft.getInstance().level;
        if (level != seenLevel)
            clear();
        seenLevel = level;
        if (level == null)
            return;
        var surface = SURFACES.computeIfAbsent(sight.door().immutable(), Surface::new);
        surface.facing = sight.facing();
        surface.leads = true;
        surface.raisedAt = sight.raisedAt();
        surface.fromFront.upload(DoorSights.GRID_WIDTH, DoorSights.GRID_HEIGHT, PortalSight.DEPTH, sight.fromFront());
        surface.fromBack.upload(DoorSights.GRID_WIDTH, DoorSights.GRID_HEIGHT, PortalSight.DEPTH, sight.fromBack());
    }

    public static void forget(DoorSights.Forget forget)
    {
        var surface = SURFACES.get(forget.door());
        if (surface != null)
            surface.leads = false;
    }

    public static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level != seenLevel)
            clear();
        seenLevel = level;
        if (level == null)
            return;
        ticks++;

        for (var surface : SURFACES.values())
        {
            if (!level.isLoaded(surface.door))
                continue;
            var state = level.getBlockState(surface.door);
            boolean isDoor = isLowerDoor(state);
            boolean open = isDoor && state.getValue(DoorBlock.OPEN) && state.getValue(DoorBlock.FACING) == surface.facing && surface.leads;
            if (open)
            {
                doorway(level, surface, state);
                if (!surface.showing())
                    opening(level, surface);
            }
            else if (surface.showing())
            {
                if (isDoor)
                    surface.enter(Phase.DRAINING);
                else
                {
                    surface.enter(Phase.TEARING);
                    throwOff(level, surface, TEAR_INK, TEAR_SPARKS);
                }
            }
            surface.seen = true;

            if (surface.phase == Phase.OPENING && DoorSurfaceTimeline.over(Phase.OPENING, surface.age(0)))
                surface.enter(Phase.OPEN);
            if (surface.phase != null && !surface.showing() && DoorSurfaceTimeline.over(surface.phase, surface.age(0)))
                surface.phase = null;
        }

        SURFACES.values().removeIf(surface ->
        {
            boolean gone = !level.isLoaded(surface.door) || !surface.leads && !surface.drawn();
            if (gone)
                surface.close();
            return gone;
        });

        if (minecraft.player == null)
            return;
        var camera = minecraft.player.getEyePosition();
        for (var surface : SURFACES.values())
        {
            var middle = surface.middle();
            if (surface.phase == Phase.OPEN && middle.distanceTo(camera) < HUM_RANGE && ticks >= surface.humAt)
            {
                surface.humAt = ticks + HUM_EVERY + RANDOM.nextInt(HUM_SPREAD);
                minecraft.getSoundManager().play(new SimpleSoundInstance(SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, HUM_VOLUME, HUM_PITCH, RANDOM,
                        middle.x, middle.y, middle.z));
            }
        }
    }

    /**
     * Plays the opening, unless the door stood open before this client looked at it, which shows open at once. A Rift Key's entry raised just now plays
     * its opening from where the server's clock says it is.
     */
    private static void opening(ClientLevel level, Surface surface)
    {
        long since = 0;
        if (!surface.seen)
            since = surface.raisedAt == Long.MIN_VALUE ? Long.MAX_VALUE : Math.max(0, level.getGameTime() - surface.raisedAt);
        if (since >= DoorSurfaceTimeline.length(Phase.OPENING))
        {
            surface.enter(Phase.OPEN);
            return;
        }
        surface.enter(Phase.OPENING);
        surface.phaseStart = ticks - since;
        var middle = surface.middle();
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, OPEN_VOLUME, OPEN_PITCH,
                RANDOM, middle.x, middle.y, middle.z));
        throwOff(level, surface, 0, OPEN_SPARKS);
    }

    /**
     * Where the shut panel stands, which the doorway's plane is, and where the open panel stands aside, from their shapes, so the surface fills only
     * the rest of the doorway.
     */
    private static void doorway(ClientLevel level, Surface surface, BlockState state)
    {
        var shut = state.setValue(DoorBlock.OPEN, false).getShape(level, surface.door);
        var through = surface.facing.getAxis();
        surface.planeShift = shut.isEmpty() ? 0 : (shut.bounds().min(through) + shut.bounds().max(through)) / 2 - 0.5;

        var axis = surface.facing.getClockWise().getAxis();
        var shape = state.getShape(level, surface.door);
        surface.openFrom = 0;
        surface.openTo = 1;
        if (shape.isEmpty())
            return;
        var bounds = shape.bounds();
        double low = bounds.min(axis), high = bounds.max(axis);
        if (high - low >= PANEL_MAX)
            return;
        if (low < 1 - high)
            surface.openFrom = high;
        else
            surface.openTo = low;
    }

    /**
     * Ink and sparks off the doorway's edges, drifting out either side.
     */
    private static void throwOff(ClientLevel level, Surface surface, int ink, int sparks)
    {
        var middle = surface.middle();
        var facing = surface.facing;
        var across = facing.getClockWise();
        for (int index = 0; index < ink + sparks; index++)
        {
            double along = RANDOM.nextDouble() * (DoorSights.OPEN_WIDTH + 2 * DoorSights.OPEN_HEIGHT);
            // Round the doorway's edge: up one jamb, across the lintel, down the other
            double x, y;
            if (along < DoorSights.OPEN_HEIGHT)
            {
                x = -0.5;
                y = along - 1;
            }
            else if (along < DoorSights.OPEN_HEIGHT + DoorSights.OPEN_WIDTH)
            {
                x = along - DoorSights.OPEN_HEIGHT - 0.5;
                y = 1;
            }
            else
            {
                x = 0.5;
                y = DoorSights.OPEN_HEIGHT + DoorSights.OPEN_WIDTH + DoorSights.OPEN_HEIGHT - along - 1;
            }
            var at = middle.add(along(across, x * 0.9)).add(0, y * 0.95, 0);
            double out = (RANDOM.nextBoolean() ? 1 : -1) * SPARK_DRIFT * (0.5 + RANDOM.nextDouble());
            var velocity = along(facing, out).add(0, index < ink ? -0.02 : 0.01, 0);
            var particle = index < ink ? ParticleTypes.SQUID_INK : ParticleTypes.GLOW;
            level.addParticle(particle, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
        }
    }

    private static Vec3 along(Direction direction, double length)
    {
        return new Vec3(direction.getStepX() * length, direction.getStepY() * length, direction.getStepZ() * length);
    }

    private static boolean isLowerDoor(BlockState state)
    {
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
    }

    /**
     * Whether the door here shows its far side from both sides, open, for tests.
     */
    public static boolean seesThrough(BlockPos door)
    {
        var surface = SURFACES.get(door);
        return surface != null && surface.showing() && surface.fromFront.ready() && surface.fromBack.ready();
    }

    /**
     * Whether the server told this client the door here leads somewhere, for tests.
     */
    public static boolean knows(BlockPos door)
    {
        var surface = SURFACES.get(door);
        return surface != null && surface.leads && surface.fromFront.ready();
    }

    /**
     * Whether the door here shows a surface at all, opening, open or closing, for tests.
     */
    public static boolean drawn(BlockPos door)
    {
        var surface = SURFACES.get(door);
        return surface != null && surface.drawn();
    }

    static long ticks()
    {
        return ticks;
    }

    private static void clear()
    {
        SURFACES.values().forEach(Surface::close);
        SURFACES.clear();
    }
}
