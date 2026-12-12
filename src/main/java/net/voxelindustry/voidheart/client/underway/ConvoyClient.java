package net.voxelindustry.voidheart.client.underway;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.client.render.mob.ArmoredConvoyRender;
import net.voxelindustry.voidheart.common.content.underway.UnderwayPropBlock;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyAssembly;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidField;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidFields;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the Armored Convoy does to the tunnel round whoever watches it, on their client alone: the fog closes in near black while it stands, thinning
 * inside a Contravoid field and turning a faint lilac there, so the field's edge shows where it meets the dark; the tunnel's lamps near it gutter and go
 * out, coming back one at a time once it has gone; and the walls its pieces tear out of, worked out once each time it assembles or comes apart.
 */
public final class ConvoyClient
{
    /** How far from the camera a convoy darkens the tunnel. */
    private static final double REACH        = 96;
    /** How many ticks the fog takes to close in, and to lift or thin. */
    private static final float  CLOSING      = 40;
    private static final float  THINNING     = 30;
    private static final float  DARK_START   = 0;
    private static final float  DARK_END     = 10;
    private static final int    DARK_COLOR   = 0x07040C;
    /** Inside a field: the fog pushed back nearly to the field's edge, and tinted. */
    private static final float  CLEAR_START  = 6;
    private static final float  CLEAR_END    = 26;
    private static final int    CLEAR_COLOR  = 0x1D1726;

    /** How far from the convoy's head the lamps go out, how long each gutters first and how often one comes back once it has gone. */
    private static final double LAMP_REACH   = 24;
    private static final int    LAMP_SCAN    = 5;
    private static final int    FLICKER      = 20;
    private static final int    RETURN_EVERY = 6;

    /** How far across from a piece's place its wall is looked for, how far into the wall it starts and where it starts when no wall is found. */
    private static final double WALL_LOOK    = 9;
    private static final double WALL_SINK    = 1.5;
    private static final double NO_WALL      = 7;
    private static final int    DUST         = 6;

    /** Off only while a review looks at the convoy's body, which its fog would hide. */
    private static boolean fogShown = true;
    private static float dark;
    private static float darkO;
    private static float clear;
    private static float clearO;

    private record Lamp(BlockState lit, BlockState dark, long found) {}

    private static final Map<BlockPos, Lamp> LAMPS = new LinkedHashMap<>();
    private static ClientLevel lampLevel;
    private static long nextReturn;

    /** Where each of a convoy's pieces comes out of the wall, from its place, in blocks along its segment's axes, and the block it tears out of. */
    public record Walls(ArmoredConvoy.Stage stage, Vector3f[][] from, Vec3[][] wall, BlockState[][] block, float[] lastTick)
    {
        public Vector3f from(int segment, int piece)
        {
            return from[segment][piece];
        }
    }

    private static final Map<ArmoredConvoy, Walls> WALLS = new WeakHashMap<>();

    private ConvoyClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft ->
        {
            if (minecraft.level == null)
                forget();
            else if (!minecraft.isPaused())
                tick(minecraft, minecraft.level);
        });
    }

    private static void tick(Minecraft minecraft, ClientLevel level)
    {
        if (lampLevel != level)
        {
            forget();
            lampLevel = level;
        }
        var camera = minecraft.gameRenderer.mainCamera().position();
        var convoys = level.getEntitiesOfClass(ArmoredConvoy.class, new AABB(camera, camera).inflate(REACH));
        var standing = convoys.stream().filter(convoy -> convoy.stage() != ArmoredConvoy.Stage.COMING_APART).toList();

        darkO = dark;
        dark = Mth.approach(dark, standing.isEmpty() ? 0 : 1, 1 / CLOSING);
        clearO = clear;
        clear = Mth.approach(clear, ContravoidField.anyReaches(ContravoidFields.in(level), camera.x, camera.y, camera.z, 0) ? 1 : 0, 1 / THINNING);

        for (var convoy : convoys)
            tearOut(level, convoy);
        lamps(level, standing, camera);
    }

    /** Lets go of the level it watched and all it kept about it, on leaving it. */
    private static void forget()
    {
        LAMPS.clear();
        WALLS.clear();
        nextReturn = 0;
        dark = darkO = clear = clearO = 0;
        lampLevel = null;
    }

    /** @return the lamps this client has put out, which a convoy leaving lights again */
    public static List<BlockPos> lampsOutAt()
    {
        return List.copyOf(LAMPS.keySet());
    }

    /** @return how many lamps this client has put out */
    public static int lampsOut()
    {
        return LAMPS.size();
    }

    public static void showFog(boolean shown)
    {
        fogShown = shown;
    }

    /** Thickens the fog round a watcher near a standing convoy, from whatever every other rule made of it. */
    public static void fog(FogData fog, float partialTicks)
    {
        float closed = Mth.lerp(partialTicks, darkO, dark);
        if (closed <= 0 || !fogShown)
            return;
        float cleared = Mth.lerp(partialTicks, clearO, clear);
        fog.environmentalStart = Mth.lerp(closed, fog.environmentalStart, Mth.lerp(cleared, DARK_START, CLEAR_START));
        fog.environmentalEnd = Mth.lerp(closed, fog.environmentalEnd, Mth.lerp(cleared, DARK_END, CLEAR_END));
        int color = ARGB.srgbLerp(cleared, DARK_COLOR, CLEAR_COLOR);
        fog.color.set(Mth.lerp(closed, fog.color.x, ARGB.red(color) / 255F), Mth.lerp(closed, fog.color.y, ARGB.green(color) / 255F),
                Mth.lerp(closed, fog.color.z, ARGB.blue(color) / 255F), fog.color.w);
    }

    /** @return where its pieces come out of the walls, worked out the first time it is asked for each assembly and coming apart */
    public static Walls walls(ArmoredConvoy convoy)
    {
        var walls = WALLS.get(convoy);
        if (walls == null || walls.stage != convoy.stage())
        {
            walls = findWalls(convoy);
            WALLS.put(convoy, walls);
        }
        return walls;
    }

    private static Walls findWalls(ArmoredConvoy convoy)
    {
        var level = convoy.level();
        var segments = convoy.segments();
        var from = new Vector3f[ConvoyBalance.SEGMENTS][ConvoyAssembly.PIECES];
        var wall = new Vec3[ConvoyBalance.SEGMENTS][ConvoyAssembly.PIECES];
        var block = new BlockState[ConvoyBalance.SEGMENTS][ConvoyAssembly.PIECES];
        for (int segment = 0; segment < ConvoyBalance.SEGMENTS; segment++)
        {
            float yaw = (float) segments[segment][2];
            var across = ArmoredConvoyRender.across(yaw);
            var forward = new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
            for (int piece = 0; piece < ConvoyAssembly.PIECES; piece++)
            {
                int side = ConvoyAssembly.side(segment, piece);
                float up = ConvoyAssembly.height(segment, piece) * ConvoyBalance.HEIGHT;
                float along = ConvoyAssembly.along(segment, piece);
                var start = new Vec3(segments[segment][0], convoy.getY() + up, segments[segment][1]).add(forward.scale(along));
                var hit = level.clip(new ClipContext(start, start.add(across.scale(side * WALL_LOOK)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                        CollisionContext.empty()));
                double reach = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(start) : NO_WALL;
                wall[segment][piece] = start.add(across.scale(side * reach));
                block[segment][piece] = hit.getType() == HitResult.Type.BLOCK ? level.getBlockState(hit.getBlockPos())
                        : VoidHeartBlocks.UNDERWAY_ARMOUR.defaultBlockState();
                // Model +z runs backward along the segment
                from[segment][piece] = new Vector3f((float) (side * (reach + WALL_SINK)), up, -along);
            }
        }
        float[] lastTick = { Float.NaN };
        return new Walls(convoy.stage(), from, wall, block, lastTick);
    }

    /** Throws dust off the wall wherever a piece tears out of it, or sinks back into it as the convoy comes apart. */
    private static void tearOut(ClientLevel level, ArmoredConvoy convoy)
    {
        var stage = convoy.stage();
        if (stage == ArmoredConvoy.Stage.HUNTING)
            return;
        var walls = walls(convoy);
        float age = Math.max(0, convoy.stageAge());
        float tick = stage == ArmoredConvoy.Stage.ASSEMBLING ? age : ConvoyAssembly.apart(age);
        float last = walls.lastTick[0];
        walls.lastTick[0] = tick;
        if (Float.isNaN(last))
            return;
        var random = level.getRandom();
        for (int segment = 0; segment < ConvoyBalance.SEGMENTS; segment++)
            for (int piece = 0; piece < ConvoyAssembly.PIECES; piece++)
            {
                int launch = ConvoyAssembly.launch(segment, piece);
                boolean crossed = stage == ArmoredConvoy.Stage.ASSEMBLING ? last < launch && tick >= launch : last >= launch && tick < launch;
                if (!crossed)
                    continue;
                var at = walls.wall[segment][piece];
                var dust = new BlockParticleOption(ParticleTypes.BLOCK, walls.block[segment][piece]);
                var inward = new Vec3(convoy.getX(), convoy.getY() + ConvoyBalance.HEIGHT / 2, convoy.getZ()).subtract(at).normalize().scale(0.25);
                for (int i = 0; i < DUST; i++)
                    level.addParticle(dust, at.x + random.nextGaussian() * 0.4, at.y + random.nextGaussian() * 0.6, at.z + random.nextGaussian() * 0.4,
                            inward.x + random.nextGaussian() * 0.05, inward.y + 0.1, inward.z + random.nextGaussian() * 0.05);
                level.addParticle(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, inward.x * 0.3, 0.02, inward.z * 0.3);
            }
    }

    /** Puts out the lamps near each standing convoy, guttering first, and once none stands lights them again one at a time, nearest first. */
    private static void lamps(ClientLevel level, List<ArmoredConvoy> standing, Vec3 camera)
    {
        long now = level.getGameTime();
        if (!standing.isEmpty() && now % LAMP_SCAN == 0)
        {
            for (var convoy : standing)
                findLamps(level, convoy.blockPosition(), now);
        }
        for (var entry : LAMPS.entrySet())
        {
            var lamp = entry.getValue();
            long age = now - lamp.found;
            if (age > FLICKER + 1)
                continue;
            boolean on = age < FLICKER && Mth.sin(age * 1.7F + entry.getKey().hashCode()) > 0.1F;
            set(level, entry.getKey(), on ? lamp.lit : lamp.dark, on ? lamp.dark : lamp.lit);
        }
        if (standing.isEmpty() && !LAMPS.isEmpty() && now >= nextReturn)
        {
            var nearest = LAMPS.keySet().stream().min(Comparator.comparingDouble(pos -> pos.distToCenterSqr(camera))).orElseThrow();
            var lamp = LAMPS.remove(nearest);
            set(level, nearest, lamp.lit, lamp.dark);
            nextReturn = now + RETURN_EVERY;
        }
    }

    private static void findLamps(ClientLevel level, BlockPos head, long now)
    {
        int reach = (int) LAMP_REACH;
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(head.offset(-reach, -4, -reach), head.offset(reach, 12, reach)))
        {
            if (LAMPS.containsKey(pos) || pos.distSqr(head) > LAMP_REACH * LAMP_REACH)
                continue;
            var state = level.getBlockState(pos);
            if (state.getLightEmission() > 0 && darkOf(state) != null)
                found.add(pos.immutable());
        }
        for (var pos : found)
        {
            var state = level.getBlockState(pos);
            LAMPS.put(pos, new Lamp(state, darkOf(state), now));
        }
    }

    /** @return the same lamp put out, facing the same way, or null for anything that isn't one of the Underway's lamps */
    private static BlockState darkOf(BlockState state)
    {
        for (var pair : LAMP_PAIRS.entrySet())
            if (state.is(VoidHeartBlocks.underwayProp(pair.getKey())))
                return VoidHeartBlocks.underwayProp(pair.getValue()).defaultBlockState().setValue(UnderwayPropBlock.FACING, state.getValue(UnderwayPropBlock.FACING));
        return null;
    }

    private static final Map<UnderwayProp, UnderwayProp> LAMP_PAIRS = new HashMap<>(Map.of(
            UnderwayProp.EMERGENCY_LAMP, UnderwayProp.EMERGENCY_LAMP_DARK,
            UnderwayProp.EMERGENCY_LAMP_ALARM, UnderwayProp.EMERGENCY_LAMP_DARK,
            UnderwayProp.CEILING_LAMP_LIT, UnderwayProp.CEILING_LAMP,
            UnderwayProp.WALL_LAMP_LIT, UnderwayProp.WALL_LAMP,
            UnderwayProp.EMERGENCY_WALL_LAMP, UnderwayProp.WALL_LAMP,
            UnderwayProp.EMERGENCY_WALL_LAMP_ALARM, UnderwayProp.WALL_LAMP));

    /** Turns a lamp on this client alone, only while it still shows what this client last set, so a change the server sends wins. */
    private static void set(ClientLevel level, BlockPos pos, BlockState to, BlockState expected)
    {
        if (level.isLoaded(pos) && level.getBlockState(pos) == expected)
            level.setBlock(pos, to, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
