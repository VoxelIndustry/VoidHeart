package net.voxelindustry.voidheart.client.model.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteRig;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.function.Function;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The server lays each string's hit target from {@link MarionetteRig}'s anchors while the client draws the thread from the model's own limbs, so both must
 * agree on where a string ties while the puppet stands at rest.
 */
class MarionetteAnchorsTest
{
    private static final double TOLERANCE = 0.01;

    @ParameterizedTest
    @EnumSource(MarionetteRig.Kind.class)
    void rigAnchors_matchTheModelAtRest(MarionetteRig.Kind kind)
    {
        var model = model(kind);
        var anchors = kind.anchors();
        for (var anchor : anchors)
        {
            // Model space has y down and the puppet facing -z, with its feet 24 pixels below the root
            var point = model.anchor(anchor.limb(), new PoseStack());
            assertThat((double) -point.x).as("%s %s right", kind, anchor.limb()).isCloseTo(anchor.right(), within(TOLERANCE));
            assertThat(1.5 - (double) point.y).as("%s %s up", kind, anchor.limb()).isCloseTo(anchor.up(), within(TOLERANCE));
            assertThat((double) -point.z).as("%s %s forward", kind, anchor.limb()).isCloseTo(anchor.forward(), within(TOLERANCE));
        }
    }

    private static MarionetteModel model(MarionetteRig.Kind kind)
    {
        return switch (kind)
        {
            case SOLDIER -> bake(MarionetteSoldierModel::createBodyLayer, MarionetteSoldierModel::new);
            case DANCER -> bake(MarionetteDancerModel::createBodyLayer, MarionetteDancerModel::new);
            case JESTER -> bake(MarionetteJesterModel::createBodyLayer, MarionetteJesterModel::new);
        };
    }

    private static MarionetteModel bake(Supplier<LayerDefinition> layer, Function<ModelPart, MarionetteModel> model)
    {
        return model.apply(layer.get().bakeRoot());
    }
}
