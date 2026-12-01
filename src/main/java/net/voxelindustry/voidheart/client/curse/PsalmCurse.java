package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.curse.CursePayloads;
import net.voxelindustry.voidheart.common.curse.PsalmSite;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A grave is dug for the player out of their sight: a mound of dirt and a mossy headstone carved with their name. Nothing stirs until they look at it.
 * Then the dirt heaves, and something wearing their own skin, grey and slouched, claws its way out and walks after them at their own pace. When it reaches
 * them it lunges into their face and is gone, grave and all. None of it exists outside this class: nothing to hit, nothing anyone else sees.
 */
public final class PsalmCurse extends ClientCurse
{
    private static final double LOOK_CONE   = Math.toRadians(14);
    private static final double LOOK_RANGE  = 40;
    private static final double LEAVE_RANGE = 72;
    private static final double SIGHT_MOUND = 0.25;
    private static final float  SIGHT_HEADSTONE = 0.8F;
    private static final float  PLOT_SIZE   = 1.6F;

    // A walking player's pace, in blocks a tick
    private static final double WALK_SPEED   = 0.2158;
    private static final double LURCH        = 0.45;
    private static final float  TURN_DEGREES = 14;
    private static final double STEP_UP      = 1.1;
    private static final double RISE_RATE    = 0.25;
    private static final double FALL_RATE    = 0.5;
    private static final double LUNGE_RANGE  = 1.5;
    private static final double LUNGE_HEIGHT = 1.2;
    private static final double LUNGE_NEAR   = 0.45;

    private static final Identifier COARSE_DIRT = Identifier.withDefaultNamespace("block/coarse_dirt");
    private static final Identifier DIRT        = Identifier.withDefaultNamespace("block/dirt");
    private static final Identifier ROOTED_DIRT = Identifier.withDefaultNamespace("block/rooted_dirt");
    private static final Identifier STONE       = Identifier.withDefaultNamespace("block/stone");
    private static final Identifier PLINTH      = Identifier.withDefaultNamespace("block/cobblestone");
    private static final Identifier MOSS        = Identifier.withDefaultNamespace("block/moss_block");
    private static final RenderType TOMB_TYPE   = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
    private static final RenderType SHADE_TYPE  = RenderTypes.entityShadow(Identifier.withDefaultNamespace("textures/misc/shadow.png"));

    private static final float GRID_SHIFT      = 0.5F;
    private static final float HEADSTONE_AT    = 2.25F;
    private static final float HEADSTONE_DEPTH = 0.18F;
    private static final float HEADSTONE_WIDTH = 0.7F;
    private static final float HEADSTONE_TALL  = 0.95F;
    private static final float MAX_TILT        = 7;
    private static final float MAX_TWIST       = 5;
    private static final float NAME_HEIGHT     = 0.62F;
    private static final float NAME_WIDTH      = 0.58F;
    private static final int   NAME_COLOR      = 0xFF2A2724;

    private static final int   ROT_TINT       = 0xFF8A9C7C;
    private static final float LUNGE_ARMS     = -115;
    // Pixels, past the skin's outer layer at a quarter pixel and under its hat at half of one
    private static final float DECAY_INFLATE  = 0.32F;
    private static final RenderType WIDE_DECAY = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_psalm_wide.png"));
    private static final RenderType SLIM_DECAY = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_psalm_slim.png"));
    private static final float HEAD_DROOP     = 24;
    private static final float HEAD_TILT      = 0.22F;
    private static final float SHADE_RADIUS   = 0.45F;
    private static final float SHADE_ALPHA    = 0.55F;

    private static final int   DIRT_PER_TICK   = 3;
    private static final int   DIRT_BURST      = 30;
    private static final int   DIG_EVERY       = 5;
    private static final int   GROAN_MIN       = 50;
    private static final int   GROAN_MORE      = 60;
    private static final float GROAN_PITCH     = 0.6F;
    private static final float LUNGE_VOLUME    = 1.6F;

    private PsalmSite.@Nullable Plot plot;
    private float tilt;
    private float twist;
    private float lumpShift;
    private String name = "";

    private int lookedAt = -1;
    private int lungedAt = -1;
    private double x, y, z, xO, yO, zO;
    private float yaw, yawO;
    private float walkPos, walkPosO, walkSpeed;
    private int nextGroan;
    private Vec3 lungeFrom = Vec3.ZERO;

    private @Nullable PsalmFigureModel wide;
    private @Nullable PsalmFigureModel slim;
    private @Nullable PsalmFigureModel wideDecay;
    private @Nullable PsalmFigureModel slimDecay;
    private final PsalmFigureModel.Pose state = new PsalmFigureModel.Pose();

    public PsalmCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    public PsalmSite.@Nullable Plot plot()
    {
        return plot;
    }

    public boolean risen()
    {
        return lookedAt >= 0;
    }

    public int sinceLooked()
    {
        return lookedAt < 0 ? -1 : age - lookedAt;
    }

    public boolean lunging()
    {
        return lungedAt >= 0;
    }

    public Vec3 figure()
    {
        return new Vec3(x, y, z);
    }

    public String name()
    {
        return name;
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        var level = player.level();
        if (plot == null)
        {
            var terrain = PsalmSite.terrainOf(level);
            plot = PsalmSite.find(terrain, player.getX(), player.getY(), player.getZ(), player.getYRot(), true, seed);
            if (plot == null)
                plot = PsalmSite.find(terrain, player.getX(), player.getY(), player.getZ(), player.getYRot(), false, seed);
            if (plot == null)
            {
                settle();
                return;
            }
            name = player.getName().getString();
            tilt = (random.nextFloat() * 2 - 1) * MAX_TILT;
            twist = (random.nextFloat() * 2 - 1) * MAX_TWIST;
            lumpShift = random.nextFloat() * 0.4F - 0.2F;
        }

        if (player.distanceToSqr(plot.centerX(), plot.y(), plot.centerZ()) > LEAVE_RANGE * LEAVE_RANGE)
        {
            settle();
            return;
        }

        if (lookedAt < 0)
        {
            if (looksAt(player))
                rise(player);
            return;
        }

        float since = age - lookedAt;
        xO = x;
        yO = y;
        zO = z;
        yawO = yaw;
        walkPosO = walkPos;

        if (lungedAt >= 0)
        {
            if (age - lungedAt >= PsalmTimeline.LUNGE_TICKS)
                settle();
            return;
        }

        if (PsalmTimeline.stirring(since))
            stir(minecraft, since);
        if (since == PsalmTimeline.SHOULDERS || since == PsalmTimeline.STANDING)
            groan(minecraft, 1);
        if (PsalmTimeline.walking(since))
            walk(minecraft, player);
    }

    private boolean looksAt(LocalPlayer player)
    {
        var eye = player.getEyePosition();
        var center = new Vec3(plot.centerX(), plot.y() + 0.5, plot.centerZ());
        var to = center.subtract(eye);
        double distance = to.length();
        if (distance > LOOK_RANGE || distance < 1.0E-3)
            return false;
        double angle = Math.acos(Mth.clamp(player.getLookAngle().dot(to) / distance, -1, 1));
        if (angle > LOOK_CONE + Math.atan(PLOT_SIZE / distance))
            return false;
        for (var point : sightPoints())
            if (player.level().clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS)
                return true;
        return false;
    }

    // The mound's two cells and the headstone's top, any of which in clear view shows the grave
    private List<Vec3> sightPoints()
    {
        var points = new ArrayList<Vec3>();
        for (int i = 0; i < PsalmSite.LENGTH - 1; i++)
            points.add(new Vec3(plot.x() + 0.5 + plot.stepX() * i, plot.y() + SIGHT_MOUND, plot.z() + 0.5 + plot.stepZ() * i));
        var headstone = plot.headstone();
        points.add(new Vec3(headstone.getX() + 0.5, plot.y() + HEADSTONE_TALL * SIGHT_HEADSTONE, headstone.getZ() + 0.5));
        return points;
    }

    private void rise(LocalPlayer player)
    {
        lookedAt = age;
        x = plot.x() + 0.5 + plot.stepX();
        z = plot.z() + 0.5 + plot.stepZ();
        y = plot.y();
        yaw = facing(player.getX() - x, player.getZ() - z);
        xO = x;
        yO = y;
        zO = z;
        yawO = yaw;
        nextGroan = PsalmTimeline.STANDING + GROAN_MIN + random.nextInt(GROAN_MORE);
    }

    private void stir(Minecraft minecraft, float since)
    {
        var dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());
        int count = since == PsalmTimeline.HAND_AT ? DIRT_BURST : DIRT_PER_TICK;
        for (int i = 0; i < count; i++)
        {
            double along = 0.15 + random.nextDouble() * 1.8;
            double across = (random.nextDouble() - 0.5) * 0.8;
            double px = plot.x() + 0.5 + plot.stepX() * (along - 0.5) - plot.stepZ() * across;
            double pz = plot.z() + 0.5 + plot.stepZ() * (along - 0.5) + plot.stepX() * across;
            double lift = since == PsalmTimeline.HAND_AT ? 0.25 : 0.1;
            minecraft.level.addParticle(dirt, px, plot.y() + 0.3, pz, (random.nextDouble() - 0.5) * 0.2, lift + random.nextDouble() * 0.2,
                    (random.nextDouble() - 0.5) * 0.2);
        }
        if (since % DIG_EVERY == 0)
            play(minecraft, random.nextBoolean() ? SoundEvents.ROOTED_DIRT_BREAK : SoundEvents.GRAVEL_HIT, 0.8F, 0.7F + random.nextFloat() * 0.3F, x, y, z);
        if (since == PsalmTimeline.HAND_AT)
            play(minecraft, SoundEvents.GRAVEL_BREAK, 1, 0.6F, x, y, z);
    }

    private void walk(Minecraft minecraft, LocalPlayer player)
    {
        double dx = player.getX() - x;
        double dz = player.getZ() - z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        yaw = Mth.approachDegrees(yaw, facing(dx, dz), TURN_DEGREES);

        if (distance <= LUNGE_RANGE)
        {
            // Under someone out of its reach, it stands and waits
            walkSpeed = Mth.lerp(0.4F, walkSpeed, 0);
            if (Math.abs(player.getY() - y) > LUNGE_HEIGHT)
                return;
            lungedAt = age;
            lungeFrom = new Vec3(x, y, z);
            play(minecraft, SoundEvents.ZOMBIE_AMBIENT, LUNGE_VOLUME, 0.45F, player.getX(), player.getEyeY(), player.getZ());
            play(minecraft, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.7F, 0.6F, player.getX(), player.getEyeY(), player.getZ());
            return;
        }

        double speed = WALK_SPEED * (1 + LURCH * Mth.sin(walkPos * 0.6662F));
        double stepX = dx / distance * speed;
        double stepZ = dz / distance * speed;
        var terrain = PsalmSite.terrainOf(player.level());
        if (!moveTo(terrain, x + stepX, z + stepZ) && !moveTo(terrain, x + stepX, z) && !moveTo(terrain, x, z + stepZ))
            speed = 0;

        float stride = (float) Math.min(speed * 4, 1);
        walkSpeed = Mth.lerp(0.4F, walkSpeed, stride);
        float before = walkPos;
        walkPos += walkSpeed;
        if (Mth.floor(before / Mth.PI) != Mth.floor(walkPos / Mth.PI))
            play(minecraft, SoundEvents.ZOMBIE_STEP, 0.5F, 0.8F, x, y, z);

        if (age - lookedAt >= nextGroan)
        {
            groan(minecraft, 0.9F);
            nextGroan = age - lookedAt + GROAN_MIN + random.nextInt(GROAN_MORE);
        }
    }

    private boolean moveTo(PsalmSite.Terrain terrain, double toX, double toZ)
    {
        int ground = PsalmSite.ground(terrain, Mth.floor(toX), Mth.floor(y + 0.5), Mth.floor(toZ));
        if (ground == Integer.MIN_VALUE || ground - y > STEP_UP)
            return false;
        x = toX;
        z = toZ;
        y = ground > y ? Math.min(ground, y + Math.max(RISE_RATE, ground - y)) : Math.max(ground, y - FALL_RATE);
        return true;
    }

    private void groan(Minecraft minecraft, float volume)
    {
        play(minecraft, SoundEvents.ZOMBIE_AMBIENT, volume, GROAN_PITCH + random.nextFloat() * 0.1F, x, y + 1.5, z);
    }

    private void play(Minecraft minecraft, SoundEvent sound, float volume, float pitch, double atX, double atY, double atZ)
    {
        minecraft.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE, volume, pitch, random, atX, atY, atZ));
    }

    private void settle()
    {
        stop();
        ClientPlayNetworking.send(new CursePayloads.Settled(seed));
    }

    private static float facing(double dx, double dz)
    {
        return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
    }

    @Override
    public void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        if (plot == null || minecraft.level == null || minecraft.player == null)
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);

        submitTomb(minecraft, poseStack, collector, camera);
        if (lookedAt >= 0)
            submitFigure(minecraft, poseStack, collector, camera, partialTicks);
    }

    private void submitTomb(Minecraft minecraft, PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera)
    {
        var atlas = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        int light = LightCoordsUtil.getLightCoords(minecraft.level, new BlockPos(plot.x() + plot.stepX(), plot.y(), plot.z() + plot.stepZ()));

        poseStack.pushPose();
        poseStack.translate((float) (plot.x() + 0.5 - camera.x), (float) (plot.y() - camera.y), (float) (plot.z() + 0.5 - camera.z));
        poseStack.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(plot.stepX(), plot.stepZ())));
        // Local +Z runs from the foot of the plot to its headstone, from the middle of the first cell
        var dirt = atlas.getSprite(DIRT);
        var top = atlas.getSprite(COARSE_DIRT);
        var rooted = atlas.getSprite(ROOTED_DIRT);
        collector.submitCustomGeometry(poseStack, TOMB_TYPE, (entry, buffer) ->
        {
            box(entry, buffer, light, -0.44F, 0, -0.42F, 0.44F, 0.13F, 1.48F, top, dirt);
            box(entry, buffer, light, -0.36F, 0.13F, -0.3F + lumpShift / 2, 0.35F, 0.25F, 1.36F + lumpShift / 2, rooted, dirt);
            box(entry, buffer, light, -0.26F, 0.25F, -0.12F + lumpShift, 0.24F, 0.34F, 1.15F + lumpShift, top, dirt);
            box(entry, buffer, light, -0.14F, 0.34F, 0.15F + lumpShift, 0.12F, 0.39F, 0.75F + lumpShift, rooted, dirt);
            box(entry, buffer, light, -0.46F, 0, 1.55F, 0.46F, 0.08F, 2.05F, atlas.getSprite(PLINTH), atlas.getSprite(PLINTH));
        });

        poseStack.translate(0, 0.08F, HEADSTONE_AT - 0.5F + HEADSTONE_DEPTH / 2);
        poseStack.rotateDegrees(Axis.YP, twist);
        poseStack.rotateDegrees(Axis.XP, tilt);
        var stone = atlas.getSprite(STONE);
        var moss = atlas.getSprite(MOSS);
        float halfWidth = HEADSTONE_WIDTH / 2;
        float halfDepth = HEADSTONE_DEPTH / 2;
        collector.submitCustomGeometry(poseStack, TOMB_TYPE, (entry, buffer) ->
        {
            box(entry, buffer, light, -halfWidth, 0, -halfDepth, halfWidth, HEADSTONE_TALL, halfDepth, stone, stone);
            box(entry, buffer, light, -halfWidth + 0.12F, HEADSTONE_TALL, -halfDepth + 0.01F, halfWidth - 0.12F, HEADSTONE_TALL + 0.1F, halfDepth - 0.01F, stone, stone);
            box(entry, buffer, light, -halfWidth + 0.12F, HEADSTONE_TALL + 0.1F, -halfDepth + 0.02F, halfWidth - 0.3F, HEADSTONE_TALL + 0.13F, halfDepth - 0.02F, moss, moss);
        });

        var font = minecraft.font;
        var text = Component.literal(name).getVisualOrderText();
        float width = Math.max(font.width(text), 1);
        float scale = Math.min(1 / 96F, NAME_WIDTH / width);
        poseStack.translate(0, NAME_HEIGHT, -halfDepth - 0.002F);
        poseStack.rotateDegrees(Axis.YP, 180);
        poseStack.scale(scale, -scale, scale);
        collector.submitText(poseStack, -width / 2, -font.lineHeight / 2F, text, false, Font.DisplayMode.POLYGON_OFFSET, light, NAME_COLOR, 0, 0);
        poseStack.popPose();
    }

    private void submitFigure(Minecraft minecraft, PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, float partialTicks)
    {
        var player = minecraft.player;
        float since = age - lookedAt - 1 + partialTicks;
        double fx = Mth.lerp(partialTicks, xO, x);
        double fy = Mth.lerp(partialTicks, yO, y) - PsalmTimeline.depth(since);
        double fz = Mth.lerp(partialTicks, zO, z);
        float figureYaw = Mth.rotLerp(partialTicks, yawO, yaw);
        float scale = 1;

        if (lungedAt >= 0)
        {
            float t = Mth.clamp((age - lungedAt - 1 + partialTicks) / PsalmTimeline.LUNGE_TICKS, 0, 1);
            var eye = player.getEyePosition(partialTicks);
            var face = eye.add(player.getViewVector(partialTicks).scale(LUNGE_NEAR)).subtract(0, 1.5, 0);
            fx = Mth.lerp(t * t, lungeFrom.x, face.x);
            fy = Mth.lerp(t * t, lungeFrom.y, face.y);
            fz = Mth.lerp(t * t, lungeFrom.z, face.z);
            figureYaw = facing(eye.x - fx, eye.z - fz);
            scale = 1 + 0.15F * t;
        }

        var skin = player.getSkin();
        boolean slimArms = skin.model() == PlayerModelType.SLIM;
        var model = model(minecraft, slimArms);
        state.skin = skin;
        state.ageInTicks = age + partialTicks;
        state.walkAnimationPos = Mth.lerp(partialTicks, walkPosO, walkPos);
        state.walkAnimationSpeed = PsalmTimeline.walking(since) ? walkSpeed : 0;
        state.xRot = HEAD_DROOP;
        state.yRot = 0;
        state.isCrouching = PsalmTimeline.walking(since) && lungedAt < 0;
        state.rightArmPitch = (lungedAt >= 0 ? LUNGE_ARMS : PsalmTimeline.armPitch(since, 0)) * Mth.DEG_TO_RAD;
        state.leftArmPitch = (lungedAt >= 0 ? LUNGE_ARMS : PsalmTimeline.armPitch(since, 1)) * Mth.DEG_TO_RAD;
        state.headTilt = HEAD_TILT;

        int light = LightCoordsUtil.getLightCoords(minecraft.level, BlockPos.containing(fx, Math.max(fy, plot.y()) + 1, fz));
        poseStack.pushPose();
        poseStack.translate((float) (fx - camera.x), (float) (fy - camera.y), (float) (fz - camera.z));
        poseStack.rotateDegrees(Axis.YP, 180 - figureYaw);
        // The model faces local -Z here, so leaning forward turns its top that way
        poseStack.rotateDegrees(Axis.XP, lungedAt >= 0 ? 0 : -(PsalmTimeline.lean(since) - (state.isCrouching ? PsalmTimeline.SLOUCH : 0)));
        poseStack.scale(scale, scale, scale);
        poseStack.scale(-1, -1, 1);
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        poseStack.translate(0, -1.501F, 0);
        collector.submitModel(model, state, poseStack, RenderTypes.entityTranslucent(skin.body().texturePath()), light, OverlayTexture.NO_OVERLAY,
                ROT_TINT, null, 0);
        collector.submitModel(decay(slimArms), state, poseStack, slimArms ? SLIM_DECAY : WIDE_DECAY, light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        poseStack.popPose();

        if (PsalmTimeline.depth(since) <= 0 && lungedAt < 0)
            submitShade(poseStack, collector, camera, fx, fy, fz);
    }

    /**
     * The same figure a little larger, so its rot and wounds lie over the skin and its outer layer without fighting either.
     */
    private PsalmFigureModel decay(boolean slimArms)
    {
        if (slimArms)
        {
            if (slimDecay == null)
                slimDecay = new PsalmFigureModel(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(DECAY_INFLATE), true), 64, 64).bakeRoot(), true);
            return slimDecay;
        }
        if (wideDecay == null)
            wideDecay = new PsalmFigureModel(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(DECAY_INFLATE), false), 64, 64).bakeRoot(), false);
        return wideDecay;
    }

    private PsalmFigureModel model(Minecraft minecraft, boolean slimArms)
    {
        if (slimArms)
        {
            if (slim == null)
                slim = new PsalmFigureModel(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
            return slim;
        }
        if (wide == null)
            wide = new PsalmFigureModel(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        return wide;
    }

    private static void submitShade(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, double x, double y, double z)
    {
        int color = ARGB.white(SHADE_ALPHA);
        poseStack.pushPose();
        poseStack.translate((float) (x - camera.x), (float) (y + 0.01 - camera.y), (float) (z - camera.z));
        collector.submitCustomGeometry(poseStack, SHADE_TYPE, (entry, buffer) ->
        {
            shadeVertex(entry, buffer, color, -SHADE_RADIUS, -SHADE_RADIUS, 0, 0);
            shadeVertex(entry, buffer, color, -SHADE_RADIUS, SHADE_RADIUS, 0, 1);
            shadeVertex(entry, buffer, color, SHADE_RADIUS, SHADE_RADIUS, 1, 1);
            shadeVertex(entry, buffer, color, SHADE_RADIUS, -SHADE_RADIUS, 1, 0);
        });
        poseStack.popPose();
    }

    private static void shadeVertex(PoseStack.Pose entry, VertexConsumer buffer, int color, float x, float z, float u, float v)
    {
        buffer.addVertex(entry, x, 0, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(entry, 0, 1, 0);
    }

    /**
     * A box textured as block models are, each face cut at the block grid so a sprite's pixel stays a sixteenth of a block however long the face. The
     * tomb's frame has its origin in the middle of a cell, hence the half-block shift across. Corners run counter-clockwise seen from outside.
     */
    private static void box(PoseStack.Pose entry, VertexConsumer buffer, int light, float x0, float y0, float z0, float x1, float y1, float z1,
                            TextureAtlasSprite top, TextureAtlasSprite side)
    {
        var xs = cuts(x0, x1, GRID_SHIFT);
        var zs = cuts(z0, z1, GRID_SHIFT);
        var ys = cuts(y0, y1, 0);
        for (var x : xs)
            for (var z : zs)
            {
                quad(entry, buffer, light, top, 0, 1, 0,
                        new float[] {x[0], y1, z[0], x[0], y1, z[1], x[1], y1, z[1], x[1], y1, z[0]},
                        new float[] {x[2], z[2], x[2], z[3], x[3], z[3], x[3], z[2]});
                // Closed below too, since a tilted stone lifts off what it stands on
                quad(entry, buffer, light, side, 0, -1, 0,
                        new float[] {x[0], y0, z[0], x[1], y0, z[0], x[1], y0, z[1], x[0], y0, z[1]},
                        new float[] {x[2], z[2], x[3], z[2], x[3], z[3], x[2], z[3]});
            }
        for (var x : xs)
            for (var y : ys)
            {
                quad(entry, buffer, light, side, 0, 0, -1,
                        new float[] {x[1], y[0], z0, x[0], y[0], z0, x[0], y[1], z0, x[1], y[1], z0},
                        new float[] {x[3], 1 - y[2], x[2], 1 - y[2], x[2], 1 - y[3], x[3], 1 - y[3]});
                quad(entry, buffer, light, side, 0, 0, 1,
                        new float[] {x[0], y[0], z1, x[1], y[0], z1, x[1], y[1], z1, x[0], y[1], z1},
                        new float[] {x[2], 1 - y[2], x[3], 1 - y[2], x[3], 1 - y[3], x[2], 1 - y[3]});
            }
        for (var z : zs)
            for (var y : ys)
            {
                quad(entry, buffer, light, side, -1, 0, 0,
                        new float[] {x0, y[0], z[0], x0, y[0], z[1], x0, y[1], z[1], x0, y[1], z[0]},
                        new float[] {z[2], 1 - y[2], z[3], 1 - y[2], z[3], 1 - y[3], z[2], 1 - y[3]});
                quad(entry, buffer, light, side, 1, 0, 0,
                        new float[] {x1, y[0], z[1], x1, y[0], z[0], x1, y[1], z[0], x1, y[1], z[1]},
                        new float[] {z[3], 1 - y[2], z[2], 1 - y[2], z[2], 1 - y[3], z[3], 1 - y[3]});
            }
    }

    /**
     * The span from {@code from} to {@code to} cut where {@code coordinate + shift} crosses a whole block, each piece as {start, end, its start and end
     * within its block}.
     */
    private static List<float[]> cuts(float from, float to, float shift)
    {
        var pieces = new ArrayList<float[]>();
        float start = from;
        while (start < to - 1.0E-4F)
        {
            float block = Mth.floor(start + shift + 1.0E-4F);
            float end = Math.min(to, block + 1 - shift);
            pieces.add(new float[] {start, end, start + shift - block, end + shift - block});
            start = end;
        }
        return pieces;
    }

    private static void quad(PoseStack.Pose entry, VertexConsumer buffer, int light, TextureAtlasSprite sprite, float nx, float ny, float nz, float[] corners,
                             float[] uvs)
    {
        for (int i = 0; i < 4; i++)
            vertex(entry, buffer, light, nx, ny, nz, corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2], sprite.getU(uvs[i * 2]), sprite.getV(uvs[i * 2 + 1]));
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, int light, float nx, float ny, float nz, float x, float y, float z, float u, float v)
    {
        buffer.addVertex(entry, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
    }
}
