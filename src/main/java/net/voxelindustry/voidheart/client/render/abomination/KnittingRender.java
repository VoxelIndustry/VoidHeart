package net.voxelindustry.voidheart.client.render.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.ForgePreviewRender;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The body an organ knits, rising out of its font as the hymn plays: its own seeded body, raw muscle until the last bars hand it to its skin in patches,
 * and at the close drawn as a streak of blood into the jar laid in the organ, which stands on the console's top. The jar's cork lifts over the hymn's
 * last beats, the body grows back to its size inside as the streak pours in, and the cork drops back on; a filled jar shows its creature stirring.
 * <p>
 * Raw and skin are two dissolve passes over complementary masks, so no texel is drawn twice. The basin's walls hide what is sunk, and a blood surface
 * drawn over the font's own covers it from above. The jar is the glass jar's item model cut in two, its glass and its cork, so the cork can move;
 * the body inside is drawn before the glass, as in the jar item. One knitted body, one jarred body and a few dozen drops of streak per organ.
 */
public class KnittingRender implements BlockEntityRenderer<AmalgamationOrganTile, KnittingRender.State>
{
    private static final Identifier RAW       = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/raw.png");
    private static final Identifier SKIN_MASK = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/knit_mask.png");
    private static final Identifier RAW_MASK  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/knit_mask_raw.png");
    private static final RenderType RAW_TYPE  = RenderTypes.entityCutoutDissolve(RAW, RAW_MASK);

    private static final Identifier SURFACE_MAKER     = Identifier.fromNamespaceAndPath(MODID, "textures/block/font_quickened.png");
    private static final Identifier SURFACE_QUICKENED = SURFACE_MAKER;
    private static final Identifier SURFACE_ICHOR     = Identifier.fromNamespaceAndPath(MODID, "textures/block/font_ichor.png");
    /** The maker's own blood is brighter and thinner than what is bottled. */
    private static final int        MAKER_TINT        = 0xFFE07070;

    // The font's basin, in blocks
    private static final float SURFACE_Y = OrganLayout.FONT_SURFACE;
    private static final float BASIN_LOW = 4 / 16F;
    private static final float BASIN_HIGH = 12 / 16F;

    // The body is shrunk to stand inside the basin, so its blood shows round it
    private static final float BODY_WIDTH  = 0.45F;
    private static final float BODY_HEIGHT = 0.8F;
    /** How much of the body shows when the hymn starts, and the share of the hymn after which it stands whole. */
    private static final float FIRST_RISE  = 0.15F;
    private static final float WHOLE_AT    = 0.9F;
    private static final int   SKIN_TICKS  = 2 * OrganHymn.BAR * OrganHymn.BEAT;
    private static final int   SKIN_STEPS  = 16;

    // Stirring as it knits: slower and heavier than a jarred body
    private static final float SHUFFLE_RATE  = 0.06F;
    private static final float SHUFFLE_SPEED = 0.12F;
    private static final float HEAD_TURN     = 18;
    private static final float HEAD_RATE     = 0.04F;
    private static final float HEAVE         = 0.6F / 16;
    private static final float HEAVE_RATE    = 0.11F;

    // The close: the body is drawn out of the font along an arc into the console's face
    private static final int   SHRINK_TICKS = 5;
    private static final int   HEAD_TICKS   = 10;
    private static final int   TAIL_LAG     = 5;
    private static final int   STREAK_TICKS = HEAD_TICKS + TAIL_LAG;
    private static final float ARC_HEIGHT   = 0.6F;
    private static final float DROP_STEP    = 1 / 16F;
    private static final float DROP_SIZE    = 2.2F / 16;
    private static final float TAIL_SIZE    = 0.8F / 16;

    // The jar on the console's top, in blocks above it and in ticks
    private static final Identifier JAR_GLASS        = Identifier.fromNamespaceAndPath(MODID, "glass_jar_open");
    private static final Identifier JAR_CORK         = Identifier.fromNamespaceAndPath(MODID, "glass_jar_cork");
    private static final float      JAR_MOUTH        = 13 / 16F;
    private static final float      CORK_MIDDLE      = 14.25F / 16;
    private static final float      CORK_RISE        = 5 / 16F;
    private static final float      CORK_ASIDE       = 3 / 16F;
    private static final float      CORK_TILT        = 35;
    /** Over the hymn's last beat the cork lifts off. */
    private static final int        CORK_OPEN_TICKS  = OrganHymn.BEAT;
    private static final int        CORK_DROP_TICKS  = 4;
    private static final int        CORK_HOP_TICKS   = 4;
    private static final float      CORK_HOP         = 1 / 16F;
    /** Ticks into the close by which the cork has settled and the jar shows its creature as any filled jar does. */
    public static final  int        JAR_SETTLED      = STREAK_TICKS + CORK_DROP_TICKS + CORK_HOP_TICKS;

    public static class State extends BlockEntityRenderState
    {
        public       Direction              facing   = Direction.NORTH;
        public final AbominationRenderState body     = new AbominationRenderState();
        public @Nullable AbominationDesign  design;
        /** How far the body stands out of the blood, from 0 to 1, and how much of it wears its skin. */
        public       float                  rise;
        public       float                  skin;
        /** Ticks into the close, or below 0 outside it. */
        public       float                  closing  = -1;
        public       boolean                surface;
        public       BloodTier              blood    = BloodTier.MAKER;
        public final List<HintDraw>         hints    = new ArrayList<>();

        /** Whether a jar stands on the console, and the creature in it with how much of its size it has. */
        public       boolean                jar;
        public final ItemStackRenderState   jarGlass = new ItemStackRenderState();
        public final ItemStackRenderState   jarCork  = new ItemStackRenderState();
        public       int                    jarLight = LightCoordsUtil.FULL_BRIGHT;
        public @Nullable AbominationDesign  jarred;
        public final AbominationRenderState jarredBody = new AbominationRenderState();
        public       float                  jarredGrown;
        /** How far the cork is off, from 0 seated to 1 lifted aside, and how high it hops as it lands, in blocks. */
        public       float                  corkLift;
        public       float                  corkHop;
    }

    private final @Nullable ItemModelResolver contextModels;
    // Made on first use: a research scene's renderer is made before items have their components
    private @Nullable       ItemStack         jarGlass;
    private @Nullable       ItemStack         jarCork;

    /** With no context, as a research scene makes it, it takes the game's own item models. */
    public KnittingRender(BlockEntityRendererProvider.@Nullable Context context)
    {
        contextModels = context != null ? context.itemModelResolver() : null;
    }

    /** Readies the jar's two parts to be drawn on the console, lit as the block over it is. */
    public void showJar(State state, @Nullable Level level, int light)
    {
        if (jarGlass == null || jarCork == null)
        {
            jarGlass = new ItemStack(AbominationContent.GLASS_JAR);
            jarGlass.set(DataComponents.ITEM_MODEL, JAR_GLASS);
            jarCork = new ItemStack(AbominationContent.GLASS_JAR);
            jarCork.set(DataComponents.ITEM_MODEL, JAR_CORK);
        }
        var itemModels = contextModels != null ? contextModels : Minecraft.getInstance().getItemModelResolver();
        state.jar = true;
        state.jarLight = light;
        itemModels.updateForTopItem(state.jarGlass, jarGlass, ItemDisplayContext.FIXED, level, null, 0);
        itemModels.updateForTopItem(state.jarCork, jarCork, ItemDisplayContext.FIXED, level, null, 0);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public void extractRenderState(AmalgamationOrganTile organ, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(organ, state, partialTicks, cameraPosition, breakProgress);
        state.facing = organ.getBlockState().getValue(AmalgamationOrganBlock.FACING);
        var level = organ.getLevel();
        state.design = null;
        state.closing = -1;
        state.surface = false;
        state.hints.clear();
        state.jar = false;
        state.jarred = null;
        state.corkLift = 0;
        state.corkHop = 0;
        if (level == null)
            return;
        var jarStack = organ.getItem(AmalgamationOrganTile.JAR);
        var top = organ.getBlockPos().above();
        if (!jarStack.isEmpty() && !level.getBlockState(top).isSolidRender())
        {
            showJar(state, level, LightCoordsUtil.getLightCoords(level, top));
            var held = GlassJarItem.jarred(jarStack);
            if (held != null)
                state.jarred = held.design();
            state.jarredGrown = 1;
        }
        OrganPreviewRender.collectHints(organ, state.facing, state.hints);
        state.lightCoords = LightCoordsUtil.getLightCoords(level, OrganLayout.font(organ.getBlockPos(), state.facing).above());
        double now = GameClock.exact(level.getGameTime(), partialTicks);
        float age = GameClock.looping(level.getGameTime(), partialTicks);

        if (organ.isPlaying() && organ.total() > 0)
        {
            state.surface = true;
            state.blood = organ.playingBlood();
            if (organ.making() == null)
                return;
            // The tick only crosses at each beat, so the rise runs on from the last one until the next arrives
            float since = organ.isHolding() ? 0 : Math.clamp((float) (now - organ.syncedAt()), 0, OrganHymn.BEAT);
            knit(state, organ.making(), Math.min(organ.total(), organ.tick() + since), organ.total(), age);
        }
        else if (organ.closing() != null && state.jar)
        {
            // Without a jar the body rises out of the font itself, and nothing is drawn in
            state.blood = organ.closing().blood();
            close(state, organ.closing(), Math.max(0, (float) (now - organ.closedAt())), age);
        }
    }

    /** A making played this many ticks into a hymn of total: risen out of the blood and taking its skin as the hymn leaves it. */
    public static void knit(State state, AbominationDesign design, float played, float total, float age)
    {
        state.design = design;
        state.closing = -1;
        state.rise = Math.min(1, FIRST_RISE + (1 - FIRST_RISE) * played / (total * WHOLE_AT));
        float skin = Math.clamp((played - (total - SKIN_TICKS)) / SKIN_TICKS, 0, 1);
        state.skin = Mth.floor(skin * SKIN_STEPS) / (float) SKIN_STEPS;
        pose(state.body, design, age);
        state.corkLift = ease(Math.clamp((played - (total - CORK_OPEN_TICKS)) / CORK_OPEN_TICKS, 0, 1));
    }

    /**
     * The made body this many ticks into its close, drawn out of the font into the jar, growing back inside it as the streak pours in until the cork
     * drops back on.
     */
    public static void close(State state, AbominationDesign design, float since, float age)
    {
        if (since < JAR_SETTLED)
        {
            state.jarred = design;
            state.jarredGrown = Math.clamp((since - HEAD_TICKS) / TAIL_LAG, 0, 1);
            float dropping = (since - STREAK_TICKS) / CORK_DROP_TICKS;
            state.corkLift = dropping <= 0 ? 1 : 1 - Math.min(1, dropping * dropping);
            float hopping = (since - STREAK_TICKS - CORK_DROP_TICKS) / CORK_HOP_TICKS;
            state.corkHop = hopping > 0 && hopping < 1 ? Mth.sin(hopping * Mth.PI) * CORK_HOP : 0;
        }
        if (since >= STREAK_TICKS)
        {
            state.design = null;
            return;
        }
        state.design = design;
        state.closing = since;
        state.rise = 1;
        state.skin = 1;
        pose(state.body, design, age);
    }

    private static float ease(float t)
    {
        return t * t * (3 - 2 * t);
    }

    private static void pose(AbominationRenderState body, AbominationDesign design, float age)
    {
        age += design.seed() & 0xFF;
        body.design = design;
        body.ageInTicks = age;
        body.walkAnimationPos = age * SHUFFLE_RATE;
        body.walkAnimationSpeed = SHUFFLE_SPEED;
        body.yRot = Mth.sin(age * HEAD_RATE) * HEAD_TURN;
        body.xRot = 0;
        body.attackTime = 0;
        body.wingSpread = 0;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        ForgePreviewRender.submitHints(state.hints, poseStack, collector, camera);
        if (state.jar)
            submitJar(state, poseStack, collector);
        if (state.design == null && !state.surface)
            return;
        var font = Vec3.atLowerCornerOf(state.facing.getUnitVec3i()).scale(OrganLayout.FONT_OUT);
        poseStack.pushPose();
        poseStack.translate(font.x, font.y, font.z);
        if (state.surface)
            submitSurface(state, poseStack, collector);
        if (state.design == null)
        {
            poseStack.popPose();
            return;
        }

        var dimensions = Abomination.dimensionsOf(state.design);
        float scale = Math.min(BODY_WIDTH / dimensions.width(), BODY_HEIGHT / dimensions.height());
        float height = dimensions.height() * scale;
        if (state.closing < 0)
            submitBody(state, poseStack, collector, scale, SURFACE_Y - height * (1 - state.rise) + heave(state));
        else
        {
            float shrink = 1 - Math.min(1, state.closing / SHRINK_TICKS);
            if (shrink > 0)
                submitBody(state, poseStack, collector, scale * shrink, SURFACE_Y + height * (1 - shrink) * 0.5F);
            submitStreak(state, poseStack, collector, height);
        }
        poseStack.popPose();
    }

    /**
     * The jar standing on the console's top: the creature first, then its glass and cork, so the glass is laid over the body. The item models are
     * centred on the pose, so they are stood half a block up.
     */
    private static void submitJar(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        poseStack.pushPose();
        poseStack.translate(0, 1, 0);
        if (state.jarred != null && state.jarredGrown > 0)
            JarredAbominationItemRender.submitInJar(state.jarred, poseStack, collector, state.jarLight, OverlayTexture.NO_OVERLAY, 0,
                    180 - state.facing.toYRot(), state.jarredGrown);

        poseStack.translate(0.5F, 0.5F, 0.5F);
        // Turned with the console, so the cork lifts off toward one side of its face
        poseStack.rotate(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        state.jarGlass.submit(poseStack, collector, state.jarLight, OverlayTexture.NO_OVERLAY, 0);
        float middle = CORK_MIDDLE - 0.5F;
        poseStack.translate(state.corkLift * CORK_ASIDE, middle + state.corkLift * CORK_RISE + state.corkHop, 0);
        poseStack.rotate(Axis.ZP.rotationDegrees(-state.corkLift * CORK_TILT));
        poseStack.translate(0, -middle, 0);
        state.jarCork.submit(poseStack, collector, state.jarLight, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    private static float heave(State state)
    {
        return Mth.sin(state.body.ageInTicks * HEAVE_RATE) * HEAVE * state.rise;
    }

    private static void submitBody(State state, PoseStack poseStack, SubmitNodeCollector collector, float scale, float feet)
    {
        var design = state.design;
        var model = AbominationRender.model(design);
        var skin = AbominationRender.texture(design.form(), design.blood());
        int shown = Math.round(state.skin * 255);

        poseStack.pushPose();
        poseStack.translate(0.5F, feet, 0.5F);
        poseStack.scale(scale, scale, scale);
        // Facing the console, where its maker plays
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.facing.getOpposite().toYRot()));
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        if (shown < 255)
            collector.submitModel(model, state.body, poseStack, RAW_TYPE, state.lightCoords, OverlayTexture.NO_OVERLAY, ARGB.white(255 - shown), null, 0);
        if (shown > 0)
            collector.submitModel(model, state.body, poseStack, RenderTypes.entityCutoutDissolve(skin, SKIN_MASK), state.lightCoords,
                    OverlayTexture.NO_OVERLAY, ARGB.white(shown), null, 0);
        // Its graft grows out once its skin has, as its glow shows
        if (shown == 255)
            AbominationRender.submitGraft(model, state.body, poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, 0);
        if (shown == 255)
            AbominationRender.submitEyes(model, state.body, poseStack, collector, state.lightCoords, 0);
        if (shown == 255 && design.blood() == BloodTier.ICHOR)
            AbominationRender.submitGlow(model, state.body, poseStack, collector, state.lightCoords, 0);
        poseStack.popPose();
    }

    private static Identifier surfaceTexture(BloodTier blood)
    {
        return switch (blood)
        {
            case MAKER -> SURFACE_MAKER;
            case QUICKENED -> SURFACE_QUICKENED;
            case ICHOR -> SURFACE_ICHOR;
        };
    }

    private static void submitSurface(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        int tint = state.blood == BloodTier.MAKER ? MAKER_TINT : 0xFFFFFFFF;
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(surfaceTexture(state.blood)), (pose, buffer) ->
        {
            vertex(pose, buffer, BASIN_LOW, SURFACE_Y, BASIN_LOW, BASIN_LOW, BASIN_LOW, tint, light, 0, 1, 0);
            vertex(pose, buffer, BASIN_LOW, SURFACE_Y, BASIN_HIGH, BASIN_LOW, BASIN_HIGH, tint, light, 0, 1, 0);
            vertex(pose, buffer, BASIN_HIGH, SURFACE_Y, BASIN_HIGH, BASIN_HIGH, BASIN_HIGH, tint, light, 0, 1, 0);
            vertex(pose, buffer, BASIN_HIGH, SURFACE_Y, BASIN_LOW, BASIN_HIGH, BASIN_LOW, tint, light, 0, 1, 0);
        });
    }

    /**
     * Drops of blood strung along an arc from the font into the mouth of the jar on the console, the head running ahead and the tail following it in, smaller toward
     * the tail.
     */
    private static void submitStreak(State state, PoseStack poseStack, SubmitNodeCollector collector, float height)
    {
        float head = Math.min(1, state.closing / HEAD_TICKS);
        float tail = Math.clamp((state.closing - TAIL_LAG) / HEAD_TICKS, 0, 1);
        if (head <= tail)
            return;
        var from = new Vec3(0.5, SURFACE_Y + height * 0.5, 0.5);
        var back = Vec3.atLowerCornerOf(state.facing.getOpposite().getUnitVec3i());
        var to = new Vec3(0.5, 1 + JAR_MOUTH, 0.5).add(back.scale(OrganLayout.FONT_OUT));
        double length = from.distanceTo(to) + ARC_HEIGHT;
        int drops = Math.max(1, (int) ((head - tail) * length / DROP_STEP));
        int tint = state.blood == BloodTier.MAKER ? MAKER_TINT : 0xFFFFFFFF;
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(surfaceTexture(state.blood)), (pose, buffer) ->
        {
            for (int drop = 0; drop <= drops; drop++)
            {
                float along = drop / (float) drops;
                float at = Mth.lerp(along, tail, head);
                var point = from.lerp(to, at).add(0, Mth.sin(at * Mth.PI) * ARC_HEIGHT, 0);
                float size = Mth.lerp(along, TAIL_SIZE, DROP_SIZE) * 0.5F;
                float u = (drop * 5 % 14) / 16F;
                cube(pose, buffer, (float) point.x, (float) point.y, (float) point.z, size, u, tint, light);
            }
        });
    }

    /** A drop as a cube, wound counter-clockwise seen from outside, textured from a small patch of the blood's surface. */
    private static void cube(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float r, float u, int tint, int light)
    {
        float u1 = u + 2 / 16F;
        float x0 = x - r, x1 = x + r, y0 = y - r, y1 = y + r, z0 = z - r, z1 = z + r;
        quad(pose, buffer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u, u1, tint, light, 0, 1, 0);
        quad(pose, buffer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u, u1, tint, light, 0, -1, 0);
        quad(pose, buffer, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, u, u1, tint, light, 0, 0, 1);
        quad(pose, buffer, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, u, u1, tint, light, 0, 0, -1);
        quad(pose, buffer, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, u, u1, tint, light, 1, 0, 0);
        quad(pose, buffer, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, u, u1, tint, light, -1, 0, 0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy,
                             float cz, float dx, float dy, float dz, float u0, float u1, int tint, int light, float nx, float ny, float nz)
    {
        vertex(pose, buffer, ax, ay, az, u0, u0, tint, light, nx, ny, nz);
        vertex(pose, buffer, bx, by, bz, u0, u1, tint, light, nx, ny, nz);
        vertex(pose, buffer, cx, cy, cz, u1, u1, tint, light, nx, ny, nz);
        vertex(pose, buffer, dx, dy, dz, u1, u0, tint, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int tint, int light, float nx,
                               float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z).setColor(tint).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
