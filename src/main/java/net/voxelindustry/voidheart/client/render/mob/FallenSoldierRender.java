package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.ApostleBalance;
import net.voxelindustry.voidheart.client.model.mob.FallenSoldierModel;
import net.voxelindustry.voidheart.client.model.mob.FallenSoldierModel.Rank;
import net.voxelindustry.voidheart.client.render.state.FallenSoldierRenderState;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keep's soldier, its rank's plate and arms in its own model and texture, its helm's slit lit amber through a glow layer. The guard and hallebardier
 * are drawn a man's height, the knight a fifth taller.
 */
public class FallenSoldierRender<T extends KeepTroop> extends MobRenderer<T, FallenSoldierRenderState, FallenSoldierModel>
{
    private static final float MAN_SCALE    = 0.975F;
    private static final float KNIGHT_SCALE = 1.2F;
    private static final float SHADOW       = 0.45F;
    // How slow a walk still counts as standing, so one shuffling into place keeps its weapon up
    private static final float STANDING     = 0.08F;
    // Fervour's twitch: how far and how often its head and body jerk, in degrees, and how far it lurches, in blocks
    private static final float TWITCH_HEAD  = 14;
    private static final float TWITCH_BODY  = 6;
    private static final float TWITCH_EVERY = 3;
    private static final float LURCH        = 0.04F;
    /** How flat and wide a false one struck spreads as it comes apart. */
    private static final float UNMADE_SPREAD = 0.4F;

    private final Identifier texture;
    private final float      scale;

    public FallenSoldierRender(EntityRendererProvider.Context context, Rank rank)
    {
        super(context, new FallenSoldierModel(context.bakeLayer(rank.layer), rank), SHADOW * (rank == Rank.KNIGHT ? KNIGHT_SCALE : 1));
        var name = "fallen_" + rank.name().toLowerCase(Locale.ROOT);
        texture = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/" + name + ".png");
        scale = rank == Rank.KNIGHT ? KNIGHT_SCALE : MAN_SCALE;
        addLayer(new VoidGlowLayer<>(this, Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/" + name + "_glow.png")));
        // Fervour's brighter, wider slits over the usual ones
        addLayer(new VoidGlowLayer<>(this, Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/" + name + "_fervent.png"))
        {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, FallenSoldierRenderState state, float yRot, float xRot)
            {
                if (state.fervent)
                    super.submit(poseStack, collector, lightCoords, state, yRot, xRot);
            }
        });
    }

    @Override
    public FallenSoldierRenderState createRenderState()
    {
        return new FallenSoldierRenderState();
    }

    @Override
    public void extractRenderState(T troop, FallenSoldierRenderState state, float partialTicks)
    {
        super.extractRenderState(troop, state, partialTicks);
        state.aggressive = troop.isAggressive();
        state.attack = troop.getSwingAnimation(partialTicks);
        state.guarding = troop.hasPose(KeepTroop.GUARDING);
        state.winding = troop.hasPose(KeepTroop.WINDING);
        state.rushing = troop.hasPose(KeepTroop.RUSHING);
        state.mounted = troop.getVehicle() instanceof net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern;
        state.atAttention = !state.aggressive && !state.guarding && state.walkAnimationSpeed < STANDING;
        state.fervent = troop.isFervent();
        if (state.fervent)
        {
            // Jerks on a beat of its own, held between jerks
            int beat = (int) (state.ageInTicks / TWITCH_EVERY) + troop.getId() * 7;
            float jerk = twitch(beat);
            state.yRot += jerk * TWITCH_HEAD;
            state.xRot += twitch(beat + 101) * TWITCH_HEAD * 0.5F;
            state.bodyRot += twitch(beat + 37) * TWITCH_BODY;
        }
        state.risen = troop.risingSeen < 0 ? 1 : Mth.clamp((troop.tickCount - troop.risingSeen + partialTicks) / ApostleBalance.RAISING_TICKS, 0, 1);
        state.unmade = troop.unmadeSeen < 0 ? 0
                : Mth.clamp((troop.tickCount - troop.unmadeSeen + partialTicks) / ApostleBalance.ILLUSION_UNMAKING, 0, 1);
    }

    /** A jerk from -1 to 1 for a beat, the same each time it is asked. */
    private static float twitch(int beat)
    {
        int hash = beat * 0x9E3779B1;
        hash ^= hash >>> 15;
        hash *= 0x85EBCA77;
        hash ^= hash >>> 13;
        return ((hash & 0xFFFF) / 65535F) * 2 - 1;
    }

    @Override
    protected void scale(FallenSoldierRenderState state, PoseStack poseStack)
    {
        // Climbing out of the floor it was raised from, the floor hiding what hasn't come out; the pose is already flipped here, so down is +y
        if (state.risen < 1)
            poseStack.translate(0, (1 - state.risen) * state.boundingBoxHeight, 0);
        if (state.fervent)
        {
            int beat = (int) (state.ageInTicks / TWITCH_EVERY);
            poseStack.translate(twitch(beat + 211) * LURCH, 0, twitch(beat + 307) * LURCH);
        }
        poseStack.scale(scale, scale, scale);
        if (state.unmade > 0)
        {
            float spread = 1 + state.unmade * UNMADE_SPREAD;
            poseStack.scale(spread, Math.max(0.02F, 1 - state.unmade), spread);
        }
    }

    @Override
    public Identifier getTextureLocation(FallenSoldierRenderState state)
    {
        return texture;
    }
}
