package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.voxelindustry.voidheart.client.model.mob.UnderstudyModel;
import net.voxelindustry.voidheart.common.content.theatre.Understudy;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Understudy, a dummy a little larger than a player, dressed in the copy of its foe's armour it took on sight. The copy is only a look: it is
 * drawn by the armour layer from what the entity syncs, and never worn as equipment.
 */
public class UnderstudyRender extends HumanoidMobRenderer<Understudy, UnderstudyRenderState, UnderstudyModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/understudy.png");

    public UnderstudyRender(EntityRendererProvider.Context context)
    {
        super(context, new UnderstudyModel(context.bakeLayer(UnderstudyModel.LAYER)), 0.55F);
        addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
                context.getEquipmentRenderer()));
    }

    @Override
    public UnderstudyRenderState createRenderState()
    {
        return new UnderstudyRenderState();
    }

    @Override
    public void extractRenderState(Understudy understudy, UnderstudyRenderState state, float partialTicks)
    {
        super.extractRenderState(understudy, state, partialTicks);
        state.headEquipment = understudy.costume(EquipmentSlot.HEAD);
        state.chestEquipment = understudy.costume(EquipmentSlot.CHEST);
        state.legsEquipment = understudy.costume(EquipmentSlot.LEGS);
        state.feetEquipment = understudy.costume(EquipmentSlot.FEET);
        state.act = understudy.act();
        state.actTicks = state.act == null ? 0 : understudy.actTicks() + partialTicks;
        state.performing = understudy.isPerforming();
        state.prop = understudy.prop();
        state.lit = understudy.isLit();
        state.learnTicks = understudy.learnTicks() == 0 ? 0 : understudy.learnTicks() + partialTicks;
        state.airborne = !understudy.onGround();
    }

    @Override
    protected void scale(UnderstudyRenderState state, PoseStack poseStack)
    {
        poseStack.scale(Understudy.SCALE, Understudy.SCALE, Understudy.SCALE);
    }

    @Override
    public Identifier getTextureLocation(UnderstudyRenderState state)
    {
        return TEXTURE;
    }
}
