package net.voxelindustry.voidheart.client.render.portal;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Phase;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFormerState;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalPayloads;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSight;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSightSampler;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * Every portal surface on this client, open, opening or on its way out. A surface outlives its interior blocks and even its core, so a portal cut or
 * broken by the server still drains or tears here. A core seen open the first time it loads shows open at once; one seen opening later plays its opening.
 * Also asks the server for each nearby open portal's far side, and hums near them.
 */
public final class PortalSurfaces
{
    /** How close the camera must be for a portal to show its far side, in blocks. Under the server's own range. */
    private static final double SIGHT_RANGE  = PortalPayloads.SIGHT_RANGE - 8;
    private static final double HUM_RANGE    = 12;
    private static final int    HUM_EVERY    = 80;
    private static final int    HUM_SPREAD   = 40;
    private static final float  HUM_VOLUME   = 0.25F;
    private static final float  HUM_PITCH    = 0.5F;
    /** Ink and sparks thrown from a torn surface, per block of its opening. */
    private static final float  TEAR_INK     = 0.35F;
    private static final float  TEAR_SPARKS  = 1.2F;
    /** A shudder: how far an open surface tears and how long it takes to tear and mend, when a reactor's blast goes through it. */
    private static final float  SHUDDER_TEAR  = 0.35F;
    private static final float  SHUDDER_TICKS = 20;

    static final Map<BlockPos, Surface> SURFACES = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static @Nullable ClientLevel seenLevel;
    private static long ticks;

    static final class Surface
    {
        final BlockPos core;
        PortalFormerState shape;
        Phase phase;
        long phaseStart;
        final PortalSightTexture sight;
        long sightAsked = -PortalSightSampler.STALE_TICKS;
        /** Where a tear starts: the frame block that broke, or the core. */
        BlockPos tearFrom;
        /** How it looked when it began closing, which closing never goes past, so an opening cut short doesn't jump open first. */
        PortalSurfaceTimeline.@Nullable Look closingFrom;
        long humAt;
        /** When a shudder started, or never. */
        long shudderStart = Long.MIN_VALUE / 2;

        Surface(BlockPos core, PortalFormerState shape, Phase phase)
        {
            this.core = core;
            this.shape = shape;
            this.sight = new PortalSightTexture(core);
            this.tearFrom = core;
            enter(phase);
        }

        void enter(Phase phase)
        {
            closingFrom = phase == Phase.DRAINING || phase == Phase.TEARING ? look(0) : null;
            this.phase = phase;
            this.phaseStart = ticks;
        }

        PortalSurfaceTimeline.Look look(float partialTicks)
        {
            var look = PortalSurfaceTimeline.at(phase, age(partialTicks));
            var shudder = (ticks - shudderStart + partialTicks) / SHUDDER_TICKS;
            if (phase == Phase.OPEN && shudder >= 0 && shudder < 1)
                look = new PortalSurfaceTimeline.Look(look.rim(), look.spread(), look.sight(), SHUDDER_TEAR * (1 - Math.abs(2 * shudder - 1)));
            if (closingFrom == null)
                return look;
            return new PortalSurfaceTimeline.Look(Math.min(look.rim(), closingFrom.rim()), Math.min(look.spread(), closingFrom.spread()),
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
    }

    private PortalSurfaces()
    {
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

        var live = new HashSet<BlockPos>();
        PortalFrameCoreTile.CLIENT_CORES.removeIf(core -> core.isRemoved() || core.getLevel() != level);
        for (var core : PortalFrameCoreTile.CLIENT_CORES)
        {
            var pos = core.getBlockPos();
            live.add(pos);
            var surface = SURFACES.get(pos);
            if (isOpen(core))
            {
                if (surface == null)
                {
                    surface = new Surface(pos.immutable(), core.getPortalState(), Phase.OPEN);
                    SURFACES.put(surface.core, surface);
                    opening(level, surface, core);
                }
                else
                {
                    surface.shape = core.getPortalState();
                    if (!surface.showing())
                        opening(level, surface, core);
                }
            }
            else if (surface != null && surface.showing())
            {
                // The core's unlit block and its own data come in separate packets: until they agree, keep showing it
                if (!core.isLinked() || !core.isFormed())
                    close(level, surface, Phase.TEARING);
                else if (core.isDark())
                    close(level, surface, Phase.DRAINING);
            }
        }

        for (var surface : SURFACES.values())
        {
            if (live.contains(surface.core) || !surface.showing())
                continue;
            // A core gone from a loaded chunk was broken; from an unloaded one, only out of sight
            if (level.isLoaded(surface.core))
                close(level, surface, Phase.TEARING);
            else
                surface.enter(Phase.TEARING);
        }

        for (var surface : SURFACES.values())
            if (surface.phase == Phase.OPENING && PortalSurfaceTimeline.over(Phase.OPENING, surface.age(0)))
                surface.enter(Phase.OPEN);

        SURFACES.values().removeIf(surface ->
        {
            boolean gone = !surface.showing() && (PortalSurfaceTimeline.over(surface.phase, surface.age(0)) || !level.isLoaded(surface.core));
            if (gone)
                surface.sight.close();
            return gone;
        });

        if (minecraft.player == null)
            return;
        var camera = minecraft.player.getEyePosition();
        for (var surface : SURFACES.values())
        {
            if (!surface.showing())
                continue;
            var middle = PortalSight.middle(surface.shape);
            double distance = middle.distanceTo(camera);
            if (distance < SIGHT_RANGE && ticks - surface.sightAsked >= PortalSightSampler.STALE_TICKS && PortalSurfaceRender.drawsSurfaces())
            {
                surface.sightAsked = ticks;
                ClientPlayNetworking.send(new PortalPayloads.SightRequest(surface.core));
            }
            if (surface.phase == Phase.OPEN && distance < HUM_RANGE && ticks >= surface.humAt)
            {
                surface.humAt = ticks + HUM_EVERY + RANDOM.nextInt(HUM_SPREAD);
                minecraft.getSoundManager().play(new SimpleSoundInstance(SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, HUM_VOLUME, HUM_PITCH, RANDOM,
                        middle.x, middle.y, middle.z));
            }
        }
    }

    /**
     * Plays the opening from where the server's clock says it is, or shows it open at once when it opened before this client saw it. The client's clock
     * may trail the server's by a few ticks, so an opening seen early starts from its beginning.
     */
    private static void opening(ClientLevel level, Surface surface, PortalFrameCoreTile core)
    {
        long since = core.getOpenedAt() == Long.MIN_VALUE ? Long.MAX_VALUE : Math.max(0, level.getGameTime() - core.getOpenedAt());
        if (since >= PortalSurfaceTimeline.length(Phase.OPENING))
            surface.enter(Phase.OPEN);
        else
        {
            surface.enter(Phase.OPENING);
            surface.phaseStart = ticks - since;
        }
    }

    private static boolean isOpen(PortalFrameCoreTile core)
    {
        var state = core.getBlockState();
        return core.isLinked() && !core.isDark() && core.isFormed() && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
    }

    private static void close(ClientLevel level, Surface surface, Phase phase)
    {
        surface.enter(phase);
        if (phase == Phase.TEARING)
        {
            surface.tearFrom = brokenFrame(level, surface);
            throwInk(level, surface.shape);
        }
    }

    /**
     * The first block of the frame no longer standing, where the tear starts, or the core when the whole frame stands.
     */
    private static BlockPos brokenFrame(ClientLevel level, Surface surface)
    {
        var interior = net.voxelindustry.voidheart.common.content.portalframe.PortalFormer.excludeBorders(surface.shape);
        for (var pos : BlockPos.betweenClosed(surface.shape.getFrom(), surface.shape.getTo()))
        {
            boolean inside = pos.getX() >= interior.getLeft().getX() && pos.getX() <= interior.getRight().getX()
                    && pos.getY() >= interior.getLeft().getY() && pos.getY() <= interior.getRight().getY()
                    && pos.getZ() >= interior.getLeft().getZ() && pos.getZ() <= interior.getRight().getZ();
            if (!inside && !surface.shape.isCorner(pos) && !(level.getBlockState(pos).getBlock() instanceof net.voxelindustry.voidheart.common.content.portalframe.PortalFrameBlock))
                return pos.immutable();
        }
        return surface.core;
    }

    private static void throwInk(ClientLevel level, PortalFormerState shape)
    {
        var middle = PortalSight.middle(shape);
        var facing = shape.getFacing();
        var right = PortalSight.rightLookingIn(facing);
        var up = PortalSight.up(facing);
        int width = PortalSight.openWidth(shape), height = PortalSight.openHeight(shape);
        int blocks = width * height;
        for (int index = 0; index < blocks * (TEAR_INK + TEAR_SPARKS); index++)
        {
            var at = middle.add(along(right, (RANDOM.nextFloat() - 0.5) * width)).add(along(up, (RANDOM.nextFloat() - 0.5) * height));
            double out = (RANDOM.nextFloat() - 0.5) * 0.12;
            var velocity = along(facing, out).add(0, -0.02, 0);
            var particle = index < blocks * TEAR_INK ? ParticleTypes.SQUID_INK : ParticleTypes.GLOW;
            level.addParticle(particle, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
        }
    }

    private static Vec3 along(Direction direction, double length)
    {
        return new Vec3(direction.getStepX() * length, direction.getStepY() * length, direction.getStepZ() * length);
    }

    public static void receive(PortalPayloads.Sight sight)
    {
        var surface = SURFACES.get(sight.core());
        if (surface != null)
            surface.sight.upload(sight);
    }

    /**
     * Whether the portal whose core is here shows its far side yet, for tests.
     */
    /**
     * Tears an open surface part way and mends it, as a reactor's blast goes through it. Does nothing to a core with no open surface.
     */
    public static void shudder(BlockPos core)
    {
        var surface = SURFACES.get(core);
        if (surface != null && surface.phase == Phase.OPEN)
            surface.shudderStart = ticks;
    }

    public static boolean seesThrough(BlockPos core)
    {
        var surface = SURFACES.get(core);
        return surface != null && surface.sight.ready();
    }

    static long ticks()
    {
        return ticks;
    }

    private static void clear()
    {
        SURFACES.values().forEach(surface -> surface.sight.close());
        SURFACES.clear();
    }
}
