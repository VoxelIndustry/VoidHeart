package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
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

    private final Identifier texture;
    private final float      scale;

    public FallenSoldierRender(EntityRendererProvider.Context context, Rank rank)
    {
        super(context, new FallenSoldierModel(context.bakeLayer(rank.layer), rank), SHADOW * (rank == Rank.KNIGHT ? KNIGHT_SCALE : 1));
        var name = "fallen_" + rank.name().toLowerCase(Locale.ROOT);
        texture = Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/" + name + ".png");
        scale = rank == Rank.KNIGHT ? KNIGHT_SCALE : MAN_SCALE;
        addLayer(new VoidGlowLayer<>(this, Identifier.fromNamespaceAndPath(MODID, "textures/entity/keep/" + name + "_glow.png")));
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
        state.atAttention = !state.aggressive && !state.guarding && state.walkAnimationSpeed < STANDING;
    }

    @Override
    protected void scale(FallenSoldierRenderState state, PoseStack poseStack)
    {
        poseStack.scale(scale, scale, scale);
    }

    @Override
    public Identifier getTextureLocation(FallenSoldierRenderState state)
    {
        return texture;
    }
}
