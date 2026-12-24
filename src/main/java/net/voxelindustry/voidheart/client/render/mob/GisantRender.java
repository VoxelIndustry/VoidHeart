package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.GisantModel;
import net.voxelindustry.voidheart.client.render.state.GisantRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant.Phase;
import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantBalance;
import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantForms;
import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantForms.Form;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.Sleeper;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Gisant. Still among the halls' figures it is drawn as that figure's own blocks, lit as they are, so nothing tells the two apart until its head
 * turns; opened, as its model.
 */
public class GisantRender extends MobRenderer<Gisant, GisantRenderState, GisantModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/gisant.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/gisant_glow.png");

    private static final RenderType FADING = RenderTypes.entityCutoutDissolve(TEXTURE, PallbearerRender.KEEPER_FADE);
    private static final double REACH = 11;
    // How far it turns its head from its body, in radians
    private static final float YAW_MOST = 1.3F, PITCH_MOST = 0.7F;
    private static final double MASK_UP = 7;
    // Kneeling it leans on its glaive, stood up before it
    private static final float KNEEL_ROUND = 0.35F, KNEEL_UP = 1.52F;

    /** A block of a figure, which knows the rest of it, so that it shades and hides its faces as the figure standing there does. */
    private static final class FigureBlock extends MovingBlockRenderState
    {
        private final Sleeper figure;

        private FigureBlock(Sleeper figure)
        {
            this.figure = figure;
        }

        @Override
        public BlockState getBlockState(BlockPos pos)
        {
            return !pos.equals(blockPos) && figure.holds(pos.getX(), pos.getY(), pos.getZ()) ? PalatineBlocks.state(PalatineMaterial.METAL, pos.getX(), pos.getY(), pos.getZ()) : super.getBlockState(pos);
        }
    }

    public GisantRender(EntityRendererProvider.Context context)
    {
        super(context, new GisantModel(context.bakeLayer(GisantModel.LAYER)), 1.4F);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> state.presence > 0.5F && state.stones.isEmpty()));
    }

    @Override
    public GisantRenderState createRenderState()
    {
        return new GisantRenderState();
    }

    @Override
    public void extractRenderState(Gisant gisant, GisantRenderState state, float partialTicks)
    {
        super.extractRenderState(gisant, state, partialTicks);
        state.shown = gisant.isDrawn();
        state.presence = gisant.presence(partialTicks);
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        state.open = gisant.open(partialTicks);
        state.drawn = gisant.drawn(partialTicks);
        state.kneel = gisant.kneeling(partialTicks);
        state.stride = gisant.stride(partialTicks);
        state.pace = gisant.pace(partialTicks);
        glaive(gisant, state, partialTicks);
        head(gisant, state, partialTicks);
        state.stones.clear();
        if (state.shown && gisant.isStill() && gisant.isFigure())
            stones(gisant, state);
    }

    private static void glaive(Gisant gisant, GisantRenderState state, float partialTicks)
    {
        var aim = GisantForms.CARRIED;
        float roll = 0;
        if (gisant.phase() == Phase.FORM)
        {
            float time = gisant.phaseTime(partialTicks);
            var form = gisant.form();
            aim = GisantForms.aim(form, gisant.side(), time);
            // Its edge leads whichever way it goes: down for a cleave, round for a sweep, turned over between two
            if (form != Form.CLEAVE)
            {
                float flat = Mth.clamp((float) (GisantForms.CARRIED.up() - aim.up()) / 60, 0, 1);
                float over = form == Form.BOTH ? Mth.clamp((time - form.windup - GisantBalance.SWEEP_TICKS) / (form.blow - 2F * GisantBalance.SWEEP_TICKS), 0, 1) : 0;
                roll = gisant.side() * flat * Mth.HALF_PI * (1 - 2 * over);
            }
        }
        float kneel = Mth.smoothstep(state.kneel);
        state.round = Mth.lerp(kneel, (float) aim.round() * Mth.DEG_TO_RAD, KNEEL_ROUND);
        state.up = Mth.lerp(kneel, (float) aim.up() * Mth.DEG_TO_RAD, KNEEL_UP);
        state.roll = roll;
    }

    /** It turns its head to whoever it watches, or fights. */
    private static void head(Gisant gisant, GisantRenderState state, float partialTicks)
    {
        var watched = gisant.watched();
        float yaw = 0, pitch = 0;
        if (watched != null && gisant.phase() != Phase.CLOSE)
        {
            var way = watched.getEyePosition(partialTicks).subtract(gisant.getPosition(partialTicks).add(0, MASK_UP, 0));
            yaw = Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - state.bodyRot) * Mth.DEG_TO_RAD, -YAW_MOST, YAW_MOST);
            pitch = Mth.clamp((float) -Math.atan2(way.y, way.horizontalDistance()), -PITCH_MOST, PITCH_MOST);
        }
        else if (!gisant.isStill() && gisant.phase() != Phase.CLOSE)
            pitch = 0.3F;
        // Turned slowly, stone grinding on stone
        float ease = Mth.clamp(gisant.phaseTime(partialTicks) / 24, 0, 1);
        ease = gisant.isStill() ? Mth.smoothstep(ease) : 1;
        state.headYaw = yaw * ease;
        state.headPitch = pitch * ease;
    }

    private static void stones(Gisant gisant, GisantRenderState state)
    {
        if (!(gisant.level() instanceof ClientLevel level))
            return;
        var facing = gisant.getDirection();
        var middle = gisant.position();
        var figure = new Sleeper(Mth.floor(middle.x + facing.getStepX() * 0.5), Mth.floor(middle.y + 0.01), Mth.floor(middle.z + facing.getStepZ() * 0.5), facing.getStepX(), facing.getStepZ(), false);
        figure.cells((x, y, z) ->
        {
            var block = new FigureBlock(figure);
            block.blockPos = block.randomSeedPos = new BlockPos(x, y, z);
            block.blockState = PalatineBlocks.state(PalatineMaterial.METAL, x, y, z);
            block.biome = level.getBiome(block.blockPos);
            block.cardinalLighting = level.cardinalLighting();
            block.lightEngine = level.getLightEngine();
            state.stones.add(new GisantRenderState.Stone(new Vec3(x, y, z).subtract(middle), y >= figure.y() + Sleeper.ROBE, block));
        });
    }

    @Override
    public void submit(GisantRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.shown)
            return;
        if (state.stones.isEmpty())
        {
            super.submit(state, poseStack, collector, camera);
            return;
        }
        for (var stone : state.stones)
        {
            poseStack.pushPose();
            if (stone.head())
                poseStack.rotate(Axis.YP.rotation(-state.headYaw));
            poseStack.translate(stone.at().x, stone.at().y, stone.at().z);
            collector.submitMovingBlock(poseStack, stone.block(), 0);
            poseStack.popPose();
        }
    }

    /** Lit by what stands before it: where it stepped out of its steel, the light has yet to come in. */
    @Override
    protected int getBlockLightLevel(Gisant gisant, BlockPos pos)
    {
        return Math.max(super.getBlockLightLevel(gisant, pos), super.getBlockLightLevel(gisant, pos.relative(gisant.getDirection(), 2)));
    }

    @Override
    protected int getSkyLightLevel(Gisant gisant, BlockPos pos)
    {
        return Math.max(super.getSkyLightLevel(gisant, pos), super.getSkyLightLevel(gisant, pos.relative(gisant.getDirection(), 2)));
    }

    @Override
    protected @Nullable RenderType getRenderType(GisantRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(GisantRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected float getFlipDegrees()
    {
        return 0;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Gisant gisant, float partialTicks)
    {
        return super.getBoundingBoxForCulling(gisant, partialTicks).inflate(REACH, 4, REACH);
    }

    @Override
    protected float getShadowRadius(GisantRenderState state)
    {
        return state.stones.isEmpty() && state.shown ? super.getShadowRadius(state) * state.presence : 0;
    }

    @Override
    public Identifier getTextureLocation(GisantRenderState state)
    {
        return TEXTURE;
    }
}
