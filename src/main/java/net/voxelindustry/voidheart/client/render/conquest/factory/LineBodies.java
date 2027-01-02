package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.client.model.abomination.PartsGrown;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The bodies hanging on lines, baked once for each number of parts set on each design, with where each hangs from and the skin each stage leaves it. */
public final class LineBodies
{
    private record Key(AbominationDesign design, int parts)
    {
    }

    private record Pressed(AbominationDesign design, boolean east)
    {
    }

    private static final Map<Key, AbominationModel>             MODELS = new HashMap<>();
    private static final Map<AbominationDesign, HungShape>      SHAPES = new HashMap<>();
    private static final Map<Pressed, Mould>                    MOULDS = new HashMap<>();
    private static final Map<FrameForm, RenderType>             BLANKS = new HashMap<>();
    private static final RenderType                             RAW    = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/raw.png"));

    private LineBodies()
    {
    }

    public static void register()
    {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(LineBodies::clear));
    }

    private static void clear()
    {
        MODELS.clear();
        SHAPES.clear();
        MOULDS.clear();
    }

    static HungShape shape(AbominationDesign design)
    {
        return SHAPES.computeIfAbsent(design, HungShape::of);
    }

    static Mould mould(AbominationDesign design, boolean east)
    {
        return MOULDS.computeIfAbsent(new Pressed(design, east), key -> Mould.of(design, east));
    }

    static AbominationModel model(AbominationDesign design, int parts)
    {
        return MODELS.computeIfAbsent(new Key(design, parts), key -> AbominationModel.of(PartsGrown.with(design, design.parts().subList(0, parts))));
    }

    /** Where what a hand holds lies, from under the middle of a body, as vanilla's own hands hold it. Poses the model. */
    public static Matrix4f hand(AbominationModel model, AbominationRenderState pose, HumanoidArm arm)
    {
        var hand = new PoseStack();
        hand.scale(-1, -1, 1);
        hand.translate(0, -1.501F, 0);
        model.setupAnim(pose);
        model.translateToHand(pose, arm, hand);
        hand.rotateDegrees(Axis.XP, -90);
        hand.rotateDegrees(Axis.YP, 180);
        hand.translate((arm == HumanoidArm.LEFT ? -1 : 1) / 16F, 0.125F, -0.625F);
        return new Matrix4f(hand.last().pose());
    }

    static RenderType raw()
    {
        return RAW;
    }

    static RenderType blank(AbominationDesign design)
    {
        return BLANKS.computeIfAbsent(design.form(), form ->
        {
            var kind = form.kind();
            // An addon's form has no pale skin of its own
            var name = kind == null ? "flesh" : form.id().getPath();
            return RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/abomination/blank/" + name + ".png"));
        });
    }
}
