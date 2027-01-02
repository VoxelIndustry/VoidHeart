package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.WarGround;
import net.voxelindustry.voidheart.client.render.conquest.WarPipelines;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceRender;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreBlock;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import net.voxelindustry.voidheart.common.content.conquest.portal.Storming;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GatePayloads;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The conquest portals near the player, each open onto the landing of the world its war is fought in. The landing is real geometry, drawn where it lies
 * beyond the opening but at the depth of the opening's plane, so it is seen through it at full size from wherever one stands and stays out of the world on
 * this side. Its two draws, land and sky, are kept to the part of the screen the opening takes, and made only while it is on it.
 */
public final class GateDoors
{
    private static final double SEEN_FROM   = 192;
    static final int            UBO         = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().get() + Door.RINGS * 16;
    private static final int    MARGIN      = 16;
    private static final float  BOBS        = 0.35F;

    private static final Map<BlockPos, Door>       DOORS   = new HashMap<>();
    private static final Map<Door.Beyond, FarGround> GROUNDS = new HashMap<>();
    private static final List<Shown>               FRAME   = new ArrayList<>();

    private static @Nullable DynamicGpuDataStorageMapped<DoorData> ubos;
    private static @Nullable GpuBuffer                             indices, sheet;
    private static IndexType                                       indexType = IndexType.SHORT;
    private static long                                            ticks;

    private GateDoors()
    {
    }

    /** @param ground null while only its sky is shown */
    record Shown(@Nullable FarGround ground, GpuBufferSlice uniform, int[] screen)
    {
    }

    record DoorData(Matrix4fc view, Door.Seen seen, float[] heart, float opened, float seconds, float steeped, float day, float dims, float camp, int haze,
                            int zenith, FarFold fold, float[][] rings) implements DynamicGpuDataStorage.DynamicGpuData
    {
        @Override
        public void write(ByteBuffer buffer)
        {
            var std = Std140Builder.intoBuffer(buffer).putMat4f(view).putVec4(seen.half(), seen.tall(), heart[0], heart[1])
                    .putVec4(opened, seconds, seen.slack(), rings.length).putVec4(steeped, day, dims, camp);
            colour(std, haze);
            colour(std, zenith);
            std.putVec4(fold.bent(), fold.cracked(), fold.given(), 0);
            for (int ring = 0; ring < Door.RINGS; ring++)
                if (ring < rings.length)
                    std.putVec4(rings[ring][0], rings[ring][1], rings[ring][2], rings[ring][3]);
                else
                    std.putVec4(0, 0, 0, 0);
        }

        private static void colour(Std140Builder std, int colour)
        {
            std.putVec4((colour >> 16 & 0xFF) / 255F, (colour >> 8 & 0xFF) / 255F, (colour & 0xFF) / 255F, 1);
        }
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(GateDoors::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(GateDoors::collectSubmits);
        LevelRenderEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register(GateDoors::hideOutline);
        ClientPlayNetworking.registerGlobalReceiver(GatePayloads.Through.TYPE, (through, context) ->
        {
            var door = DOORS.get(through.core());
            if (door != null)
                door.touched(through);
        });
        ClientPlayNetworking.registerGlobalReceiver(GatePayloads.Beside.TYPE, (beside, context) ->
        {
            var door = DOORS.get(beside.core());
            if (door != null)
                door.met(beside.body());
        });
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) ->
        {
            if (entity instanceof ConquestCoreTile core)
                DOORS.computeIfAbsent(core.getBlockPos(), pos -> new Door(core)).stands(core);
        });
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) ->
        {
            var door = entity instanceof ConquestCoreTile ? DOORS.get(entity.getBlockPos()) : null;
            if (door != null)
                door.lost(broken(level, entity.getBlockPos()), level.getGameTime());
        });
    }

    /** A block's outline over the view would give the door away as a wall of blocks. */
    private static void hideOutline(LevelExtractionContext context, @Nullable HitResult looked)
    {
        var outline = context.levelState().blockOutlineRenderState;
        if (outline != null && context.level().getBlockState(outline.pos()).is(GateContent.VEIL))
            context.levelState().blockOutlineRenderState = null;
    }

    private static boolean broken(ClientLevel level, BlockPos pos)
    {
        return level.isLoaded(pos) && !(level.getBlockState(pos).getBlock() instanceof ConquestCoreBlock);
    }

    private static void tick(Minecraft client)
    {
        if (client.level == null)
        {
            clear();
            return;
        }
        if (client.isPaused())
            return;
        ticks++;
        for (var door : DOORS.values())
        {
            door.tick(client.level.getGameTime());
            door.fight(client);
            door.haul(client);
        }
        DOORS.values().removeIf(Door::over);
        for (var door : DOORS.values())
            if (door.look.phase(0) != DoorLook.Phase.SHUT)
                door.beyond().ifPresent(beyond -> GROUNDS.computeIfAbsent(beyond, FarGround::new));
        GROUNDS.entrySet().removeIf(entry ->
        {
            boolean used = DOORS.values().stream().anyMatch(door -> door.beyond().filter(entry.getKey()::equals).isPresent() && door.look.phase(0) != DoorLook.Phase.SHUT);
            if (!used)
                entry.getValue().close();
            return !used;
        });
    }

    private static void clear()
    {
        DOORS.clear();
        GROUNDS.values().forEach(FarGround::close);
        GROUNDS.clear();
        FRAME.clear();
        FoeRender.clear();
    }

    /** Null when it isn't to be seen. */
    private static Door.@Nullable Seen seen(Door door, CameraRenderState camera)
    {
        var shape = door.shape();
        if (shape == null || shape.middle().distanceToSqr(camera.pos) > SEEN_FROM * SEEN_FROM || !camera.cullFrustum.isVisible(shape.box(0.1)))
            return null;
        return door.seen(camera.pos);
    }

    // Its land and sky ------------------------------------------------------------------------------------------------

    /** Uploads whatever is ready and writes this frame's uniforms. No render pass may be open. */
    public static void prepare(CameraRenderState camera)
    {
        FRAME.clear();
        if (DOORS.isEmpty() || !PortalSurfaceRender.drawsSurfaces())
            return;
        if (ubos == null)
        {
            ubos = new DynamicGpuDataStorageMapped<>("Conquest door UBO", UBO, GpuBuffer.USAGE_UNIFORM, 4);
            sheet = WarGround.buffer(sheet(), "Conquest door sheet");
        }
        ubos.endFrame();
        float partial = camera.cameraEntityPartialTicks, seconds = GameClock.looping(ticks, partial) / 20;
        int most = 1;
        for (var door : DOORS.values())
        {
            var phase = door.look.phase(partial);
            var world = door.told().world().orElse(null);
            var seen = phase == DoorLook.Phase.SHUT || phase == DoorLook.Phase.FALLING || world == null ? null : seen(door, camera);
            if (seen == null)
                continue;
            boolean dark = phase == DoorLook.Phase.DARK;
            var ground = GROUNDS.computeIfAbsent(door.beyond().orElseThrow(), FarGround::new);
            var fold = FarFold.of(door.pulled(partial));
            ground.upload(Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS), door.pulled(1) >= 0 && !fold.gone());
            var view = new Matrix4f(camera.viewRotationMatrix).mul(seen.fromDoor());
            var land = FarLand.of(world.land());
            var data = new DoorData(view, seen, door.heart(seen), door.look.opened(partial, (float) Math.hypot(seen.half() * 2, seen.tall())), seconds, door.look.steeped(partial),
                    dark ? 0 : door.look.day(partial), door.look.dims(partial), door.look.camp(partial), land.haze(), land.zenith(), fold, door.rings(seen, partial));
            FRAME.add(new Shown(dark || fold.gone() || ground.mesh() == null ? null : ground, ubos.writeData(data), screen(new Matrix4f(camera.projectionMatrix).mul(view), seen)));
            most = Math.max(most, ground.quads());
        }
        if (FRAME.isEmpty())
            return;
        var sequence = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices = sequence.getBuffer(most * 6);
        indexType = sequence.type();
    }

    /** One quad over the whole of an opening, its corners told as shares of it. */
    static int[] sheet()
    {
        var vertices = new int[FarMesh.PER_QUAD];
        for (int corner = 0; corner < 4; corner++)
        {
            vertices[corner * FarMesh.INTS] = Float.floatToRawIntBits(corner == 1 || corner == 2 ? 1 : -1);
            vertices[corner * FarMesh.INTS + 1] = Float.floatToRawIntBits(corner >= 2 ? 1 : 0);
        }
        return vertices;
    }

    /** The part of the screen an opening lies in, from its lower left, with room for the view to bob; all of it when the opening reaches behind the eye. */
    private static int[] screen(Matrix4f seen, Door.Seen door)
    {
        var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        float left = 1, right = -1, low = 1, high = -1, nearest = Float.MAX_VALUE;
        for (int corner = 0; corner < 4; corner++)
        {
            var at = new Vector4f(Door.corner(door, corner), 1).mul(seen);
            if (at.w < 0.1F)
                return new int[] { 0, 0, target.width, target.height };
            nearest = Math.min(nearest, at.w);
            left = Math.min(left, at.x / at.w);
            right = Math.max(right, at.x / at.w);
            low = Math.min(low, at.y / at.w);
            high = Math.max(high, at.y / at.w);
        }
        int margin = MARGIN + Math.round(target.height * BOBS / Math.max(0.5F, nearest));
        int fromX = Math.clamp(Math.round((left * 0.5F + 0.5F) * target.width) - margin, 0, target.width);
        int fromY = Math.clamp(Math.round((low * 0.5F + 0.5F) * target.height) - margin, 0, target.height);
        int toX = Math.clamp(Math.round((right * 0.5F + 0.5F) * target.width) + margin, 0, target.width);
        int toY = Math.clamp(Math.round((high * 0.5F + 0.5F) * target.height) + margin, 0, target.height);
        return new int[] { fromX, fromY, toX - fromX, toY - fromY };
    }

    public static void draw(RenderPass pass)
    {
        if (FRAME.isEmpty() || indices == null || sheet == null)
            return;
        pass.pushDebugGroup(() -> "Conquest doors");
        var blocks = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();
        for (var shown : FRAME)
        {
            if (shown.screen[2] <= 0 || shown.screen[3] <= 0)
                continue;
            pass.enableScissor(shown.screen[0], shown.screen[1], shown.screen[2], shown.screen[3]);
            if (shown.ground != null && shown.ground.mesh() != null)
            {
                begin(pass, GatePipelines.LAND, shown);
                pass.setUniform(GatePipelines.BLOCKS_SAMPLER, blocks, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true));
                quads(pass, shown.ground.mesh(), shown.ground.quads());
            }
            begin(pass, GatePipelines.SKY, shown);
            quads(pass, sheet, 1);
        }
        pass.disableScissor();
        pass.popDebugGroup();
        FRAME.clear();
    }

    private static void begin(RenderPass pass, RenderPipeline pipeline, Shown shown)
    {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
        pass.setUniform(GatePipelines.DOOR_UNIFORM, shown.uniform);
    }

    private static void quads(RenderPass pass, GpuBuffer vertices, int quads)
    {
        pass.setVertexBuffer(0, vertices.slice());
        pass.setIndexBuffer(indices, indexType);
        pass.drawIndexed(quads * 6, 1, 0, 0, 0);
    }

    // Whoever is beyond it --------------------------------------------------------------------------------------------

    private static void collectSubmits(LevelRenderContext context)
    {
        if (DOORS.isEmpty() || !PortalSurfaceRender.drawsSurfaces())
            return;
        var camera = context.levelState().cameraRenderState;
        float partial = context.levelState().worldPartialTicks;
        int slot = 0;
        for (var door : DOORS.values())
        {
            var phase = door.look.phase(partial);
            var seen = phase == DoorLook.Phase.SHUT || phase == DoorLook.Phase.DARK ? null : seen(door, camera);
            if (seen == null)
                continue;
            if (phase == DoorLook.Phase.FALLING)
            {
                var poseStack = new PoseStack();
                poseStack.mulPose(seen.fromDoor());
                float falling = door.look.falling(partial);
                var shards = door.shards();
                context.submitNodeCollector().submitCustomGeometry(poseStack, WarPipelines.FIGURES, (pose, buffer) -> shards.draw(pose, buffer, falling, Float.NEGATIVE_INFINITY));
                continue;
            }
            var ground = door.beyond().map(GROUNDS::get).orElse(null);
            var landing = ground == null ? null : ground.landing();
            if (landing != null)
                door.landing(landing);
            if (landing != null && slot < GatePipelines.SLOTS && door.look.opened(partial, 1) >= 1)
                GhostRender.submit(door, seen, landing, slot++, context.submitNodeCollector(), camera, partial);
            HaulRender.lights(door, context.submitNodeCollector(), camera, partial);
        }
    }

    /** Shows somebody coming for a landing whoever truly does, or no longer, for tests. */
    public static void stage(BlockPos core, @Nullable Storming storming)
    {
        DOORS.get(core).staged = storming;
    }

    /** How many are seen against ours through it, for tests. */
    public static long against(BlockPos core)
    {
        var door = DOORS.get(core);
        return door == null ? 0 : door.fray.foes.stream().filter(foe -> !foe.down()).count();
    }

    /** How many of the shards a hauled world leaves are still on their way out of it, for tests. */
    public static long leaving(BlockPos core)
    {
        var door = DOORS.get(core);
        return door == null || door.leaving == null ? 0 : IntStream.range(0, door.leaving.shards()).filter(shard -> DriftingLight.along(shard, door.leftFor(1)) < 1).count();
    }

    public static float alarm(BlockPos core)
    {
        var door = DOORS.get(core);
        return door == null ? 0 : door.look.alarm(1);
    }

    /** Who is seen standing beyond the portal whose core stands there, for tests. */
    public static List<Crosser> standing(BlockPos core)
    {
        var door = DOORS.get(core);
        return door == null ? List.of() : door.ghosts.standing().stream().map(ghost -> ghost.crosser).toList();
    }

    /** What the portal whose core stands there shows, for tests. */
    public static String describe(BlockPos core)
    {
        var door = DOORS.get(core);
        if (door == null)
            return "no door";
        var ground = door.beyond().map(GROUNDS::get).orElse(null);
        return "%s, %.1f steeped, day %.2f, camp %.2f, %d beyond, %d against them, alarm %.2f, land %s".formatted(door.look.phase(1), door.look.steeped(1), door.look.day(1), door.look.camp(1),
                door.ghosts.standing().size(), against(core), door.look.alarm(1), ground == null ? "none" : ground.mesh() == null ? "building" : ground.quads() + " quads");
    }
}
