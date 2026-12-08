package net.voxelindustry.voidheart.client.render.rime;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.GlowCube;
import net.voxelindustry.voidheart.common.content.rime.FrozenEffigyTile;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The mob a frozen effigy holds, standing still in its ice, and the cracks that spread over the ice once it wakes. The ice itself is the block's
 * translucent model, drawn after this, so it lies over the mob and tints it. Per frame: one mob and at most nine crack quads per effigy in view.
 */
public class FrozenEffigyRender implements BlockEntityRenderer<FrozenEffigyTile, FrozenEffigyRender.State>
{
    private static final Identifier CRACKS = Identifier.fromNamespaceAndPath(MODID, "textures/entity/frozen_effigy_cracks.png");
    private static final RenderType CRACK_TYPE = RenderTypes.entityTranslucentEmissive(CRACKS);
    /** Frames of the crack sheet, stacked top to bottom, each a block wide and two tall. */
    private static final int CRACK_FRAMES = 5;
    private static final int CRACK_COLOR = ARGB.color(220, 200, 225, 245);
    private static final float CRACK_INFLATE = 0.004F;
    /** Light the mob is drawn in, dimmed under the ice whatever lights the hall. */
    private static final int HELD_LIGHT = LightCoordsUtil.pack(4, 2);
    /** The idle moment the mob is caught in, spread over this many ticks between effigies so they don't stand alike. */
    private static final int POSE_SPREAD = 80;
    private static final float TWITCH_FROM = 14;
    private static final float TWITCH_TICKS = 3;
    private static final float TWITCH_DEGREES = 7;
    private static final int RENDER_DISTANCE = 48;
    /** Mobs are drawn a little smaller than life, so arms and weapons held out stay inside the block of ice. */
    private static final float HELD_SCALE = 0.8F;
    private static final int STAND_IN_IDS = -0x7E000000;

    /** Each stand-in holds the level it was made in, so they are let go when the client changes level or leaves, see {@link #register()}. */
    private static final Map<EntityType<?>, Entity> standIns = new HashMap<>();
    private static @Nullable Level standInLevel;

    private final EntityRenderDispatcher dispatcher;

    public static class State extends BlockEntityRenderState
    {
        public @Nullable EntityRenderState held;
        public int crackFrame = -1;
        public long seed;
    }

    public static void register()
    {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> forget());
        // Disconnecting may be heard off the client thread, so the clearing waits for it
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(FrozenEffigyRender::forget));
    }

    private static void forget()
    {
        standIns.clear();
        standInLevel = null;
    }

    public FrozenEffigyRender(BlockEntityRendererProvider.Context context)
    {
        dispatcher = context.entityRenderer();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(FrozenEffigyTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.held = null;
        state.crackFrame = -1;
        var level = tile.getLevel();
        if (level == null)
            return;

        var pos = tile.getBlockPos();
        state.seed = HashCommon.murmurHash3(pos.asLong());
        float cracking = tile.crackingFor(level.getGameTime(), partialTicks);
        if (cracking >= 0)
            state.crackFrame = Math.min(CRACK_FRAMES - 1, (int) (cracking / FrozenEffigyTile.CRACK_TICKS * CRACK_FRAMES));

        var standIn = standIn(level, DungeonMobSpawner.type(tile.mob()));
        if (standIn == null)
            return;
        var held = dispatcher.extractEntity(standIn, 1);
        float yaw = tile.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
        held.lightCoords = HELD_LIGHT;
        held.outlineColor = 0;
        held.nameTag = null;
        held.shadowRadius = 0;
        held.shadowPieces.clear();
        held.displayFireAnimation = false;
        held.ageInTicks = Math.floorMod(state.seed, POSE_SPREAD);
        if (held instanceof LivingEntityRenderState living)
        {
            float twitch = cracking - TWITCH_FROM;
            living.bodyRot = yaw + (twitch >= 0 && twitch < TWITCH_TICKS ? Mth.sin(twitch / TWITCH_TICKS * Mth.PI) * TWITCH_DEGREES : 0);
            living.yRot = 0;
            living.xRot = 0;
            living.walkAnimationPos = 0;
            living.walkAnimationSpeed = 0;
            living.hasRedOverlay = false;
            living.deathTime = 0;
        }
        state.held = held;
    }

    private static @Nullable Entity standIn(Level level, EntityType<?> type)
    {
        if (standInLevel != level)
        {
            standIns.clear();
            standInLevel = level;
        }
        return standIns.computeIfAbsent(type, key ->
        {
            var entity = key.create(level, EntitySpawnReason.LOAD);
            if (entity != null)
                entity.setId(STAND_IN_IDS - standIns.size());
            return entity;
        });
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.held != null)
        {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.02, 0.5);
            poseStack.scale(HELD_SCALE, HELD_SCALE, HELD_SCALE);
            dispatcher.submit(state.held, camera, 0, 0, 0, poseStack, collector);
            poseStack.popPose();
        }
        if (state.crackFrame >= 0)
            collector.submitCustomGeometry(poseStack, CRACK_TYPE, (pose, buffer) -> cracks(pose, buffer, state));
    }

    private static void cracks(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        float frameTop = state.crackFrame / (float) CRACK_FRAMES;
        float half = 0.5F / CRACK_FRAMES;
        for (var face : Direction.values())
        {
            if (face == Direction.DOWN)
                continue;
            // Each face mirrors the sheet its own way, so the cracks' origins differ around the shell and between effigies
            boolean flip = ((state.seed >>> face.ordinal()) & 1) != 0;
            if (face != Direction.UP)
                quad(pose, buffer, face, 0, frameTop + half, frameTop + 2 * half, flip);
            quad(pose, buffer, face, 1, frameTop, frameTop + half, flip);
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Direction face, int y, float v0, float v1, boolean flip)
    {
        var corners = GlowCube.faceCorners(face, 0, y, 0, CRACK_INFLATE);
        float u0 = flip ? 1 : 0;
        float u1 = flip ? 0 : 1;
        float[][] uvs = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
        var normal = face.getUnitVec3i();
        for (int i = 0; i < 4; i++)
            GlowCube.vertex(pose, buffer, corners[i][0], corners[i][1], corners[i][2], uvs[i][0], uvs[i][1], CRACK_COLOR,
                    normal.getX(), normal.getY(), normal.getZ());
    }

    @Override
    public int getViewDistance()
    {
        return RENDER_DISTANCE;
    }
}
