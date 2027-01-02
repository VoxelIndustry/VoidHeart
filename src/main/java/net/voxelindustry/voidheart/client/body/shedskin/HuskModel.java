package net.voxelindustry.voidheart.client.body.shedskin;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.EnumMap;
import java.util.Map;

/** A player's own boxes, stood as an empty skin stands. */
public class HuskModel extends EntityModel<HuskState>
{
    private final ModelPart body, head, rightArm, leftArm, rightLeg, leftLeg;
    private final Map<PlayerModelPart, ModelPart> worn = new EnumMap<>(PlayerModelPart.class);

    public HuskModel(ModelPart player)
    {
        super(player, RenderTypes::entityCutout);
        body = player.getChild("body");
        head = player.getChild("head");
        rightArm = player.getChild("right_arm");
        leftArm = player.getChild("left_arm");
        rightLeg = player.getChild("right_leg");
        leftLeg = player.getChild("left_leg");
        worn.put(PlayerModelPart.HAT, head.getChild("hat"));
        worn.put(PlayerModelPart.JACKET, body.getChild("jacket"));
        worn.put(PlayerModelPart.RIGHT_SLEEVE, rightArm.getChild("right_sleeve"));
        worn.put(PlayerModelPart.LEFT_SLEEVE, leftArm.getChild("left_sleeve"));
        worn.put(PlayerModelPart.RIGHT_PANTS_LEG, rightLeg.getChild("right_pants"));
        worn.put(PlayerModelPart.LEFT_PANTS_LEG, leftLeg.getChild("left_pants"));
    }

    @Override
    public void setupAnim(HuskState state)
    {
        super.setupAnim(state);
        worn.forEach((part, box) -> box.visible = state.shown.contains(part));
        var slump = state.slump;
        hang(body, slump.body());
        hang(head, slump.head());
        hang(rightArm, slump.rightArm());
        hang(leftArm, slump.leftArm());
        hang(rightLeg, slump.rightLeg());
        hang(leftLeg, slump.leftLeg());
    }

    static void hang(ModelPart part, HuskSlump.Joint joint)
    {
        part.setPos(joint.x(), joint.y(), joint.z());
        part.setRotation(joint.xRot(), joint.yRot(), joint.zRot());
    }
}
