package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.RetypingCollector;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBodies;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import org.joml.Matrix4f;

/** Draws whoever is beyond a portal: those that went through, on their models, and those halfway through it, whose front half would else be missing. */
final class GhostRender
{
    private static final double HALFWAY = 1.6, BARELY = -0.25;
    private static final float  SINKS = 1.6F;

    private GhostRender()
    {
    }

    static void submit(Door door, Door.Seen seen, FarLanding landing, int slot, SubmitNodeCollector collector, CameraRenderState camera, float partial)
    {
        GatePipelines.tell(slot, door.told(seen, partial));
        var beyond = new RetypingCollector(collector, true, type -> GatePipelines.body(RetypingCollector.textureOf(type), slot));
        var fold = FarFold.of(door.pulled(partial));
        if (!fold.gone())
            for (var ghost : door.ghosts.all)
                ghost(ghost, seen, landing, fold, beyond, partial);
        FoeRender.submit(door.fray, seen, landing, slot, collector, camera, partial);
        HaulRender.chains(door, seen, landing, slot, collector, partial);
        halfway(door, beyond, camera, partial);
    }

    private static void ghost(Ghosts.Ghost ghost, Door.Seen seen, FarLanding landing, FarFold fold, SubmitNodeCollector collector, float partial)
    {
        var design = ghost.crosser.design();
        var model = AbominationRender.model(design);
        var state = new AbominationRenderState();
        state.design = design;
        state.ageInTicks = (Minecraft.getInstance().level.getGameTime() % 24_000) + ghost.number * 37 + partial;
        state.walkAnimationPos = ghost.strode(partial);
        state.walkAnimationSpeed = ghost.stride;
        state.attackTime = ghost.blow(partial);
        state.ready = ghost.faces != null && !ghost.crosser.arms().weaponStack().isEmpty();
        int overlay = OverlayTexture.pack(0F, ghost.flinches());
        float x = ghost.x(partial), z = ghost.z(partial);

        var poseStack = new PoseStack();
        poseStack.mulPose(seen.fromDoor());
        var at = fold.at(x, stands(landing, x, z) - ghost.sunk(partial) * SINKS * ghost.half, z);
        poseStack.translate(at.x, at.y, at.z);
        poseStack.rotate(fold.leans(x, z));
        poseStack.rotateDegrees(Axis.YP, 180 - ghost.yaw(partial));
        poseStack.rotateDegrees(Axis.ZP, ghost.tipped(partial));
        var feet = new Matrix4f(poseStack.last().pose());
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        collector.submitModel(model, state, poseStack, RenderTypes.entityCutout(AbominationRender.texture(design.form(), design.blood())), LightCoordsUtil.FULL_BRIGHT,
                overlay, -1, null, 0);
        AbominationRender.submitEyes(model, state, poseStack, collector, LightCoordsUtil.FULL_BRIGHT, 0);
        if (design.blood() == BloodTier.ICHOR)
            AbominationRender.submitGlow(model, state, poseStack, collector, LightCoordsUtil.FULL_BRIGHT, 0);
        AbominationRender.submitGraft(model, state, poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, 0);
        if (!design.biped())
            return;
        held(ghost.crosser.arms().weaponStack(), HumanoidArm.RIGHT, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, feet, LineBodies.hand(model, state, HumanoidArm.RIGHT), collector);
        held(ghost.crosser.arms().shieldStack(), HumanoidArm.LEFT, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, feet, LineBodies.hand(model, state, HumanoidArm.LEFT), collector);
    }

    /** The ground under a place, smoothed so that whoever climbs it doesn't jump from block to block. */
    static float stands(FarLanding landing, float x, float z)
    {
        return (landing.height(x, z - 0.6) + landing.height(x, z) + landing.height(x, z + 0.6)) / 3F;
    }

    private static void held(ItemStack stack, HumanoidArm arm, ItemDisplayContext how, Matrix4f feet, Matrix4f hand, SubmitNodeCollector collector)
    {
        if (stack.isEmpty())
            return;
        var minecraft = Minecraft.getInstance();
        var item = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(item, stack, how, minecraft.level, null, 0);
        var poseStack = new PoseStack();
        poseStack.mulPose(feet);
        poseStack.mulPose(hand);
        item.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }

    private static void halfway(Door door, SubmitNodeCollector collector, CameraRenderState camera, float partial)
    {
        var minecraft = Minecraft.getInstance();
        var shape = door.shape();
        double side = Math.signum(shape.out(camera.pos));
        for (var soldier : minecraft.level.getEntitiesOfClass(Soldier.class, shape.box(HALFWAY)))
        {
            double before = shape.out(soldier.getPosition(partial)) * side;
            if (before < BARELY || before > soldier.getBbWidth())
                continue;
            var dispatcher = minecraft.getEntityRenderDispatcher();
            var state = dispatcher.extractEntity(soldier, partial);
            dispatcher.submit(state, camera, state.x - camera.pos.x, state.y - camera.pos.y, state.z - camera.pos.z, new PoseStack(), collector);
        }
    }
}
