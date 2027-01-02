package net.voxelindustry.voidheart.client.body.shedskin;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.mixin.client.CubeListBuilderAccessor;

import java.util.EnumSet;
import java.util.Set;

/** The strips of an empty skin's back that were over its split, each swung out on the edge it still hangs by. Shut, they close the split without a gap. */
public class HuskFlaps extends EntityModel<HuskState>
{
    /** A strip's first row down the back, how many it has, and how wide it is from the split's edge to its middle. */
    private record Strip(int row, int rows, int width, float swing, float droop)
    {
    }

    private static final Strip[] STRIPS = {
            new Strip(1, 2, 1, 2.1F, 0.1F), new Strip(3, 3, 2, 2.35F, 0.22F), new Strip(6, 2, 2, 1.9F, 0.34F), new Strip(8, 2, 1, 2.3F, 0.2F)};

    private static final Set<Direction> BACK = EnumSet.of(Direction.SOUTH);
    private static final int   SKIN = 64, BACK_V = 20, MIDDLE = 36;
    /** A hair off the back, so that a shut strip never shares its plane. */
    private static final float OFF  = 2.02F;
    /** How much less the left side's strips swing, or the two read as a pair of doors. */
    private static final float UNEVEN = 0.82F;

    private final ModelPart   body;
    private final ModelPart[] strips = new ModelPart[STRIPS.length * 2];

    public HuskFlaps()
    {
        this(LayerDefinition.create(mesh(), SKIN, SKIN).bakeRoot());
    }

    private HuskFlaps(ModelPart root)
    {
        super(root, RenderTypes::entityCutout);
        body = root.getChild("body");
        for (int index = 0; index < strips.length; index++)
            strips[index] = body.getChild("strip_" + index);
    }

    private static MeshDefinition mesh()
    {
        var mesh = new MeshDefinition();
        var body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        for (int index = 0; index < STRIPS.length * 2; index++)
        {
            var strip = STRIPS[index / 2];
            boolean left = index % 2 == 0;
            // A flat box's back face is laid after its front one, as wide again along the sheet, and the back's columns run from the body's left
            int column = left ? MIDDLE - strip.width() : MIDDLE;
            var cubes = CubeListBuilder.create();
            ((CubeListBuilderAccessor) cubes).voidheart$cubes()
                    .add(new CubeDefinition(null, column - strip.width(), BACK_V + strip.row(), left ? -strip.width() : 0, 0, 0, strip.width(), strip.rows(), 0,
                            new CubeDeformation(0), false, 1, 1, BACK));
            body.addOrReplaceChild("strip_" + index, cubes, PartPose.offset(left ? strip.width() : -strip.width(), strip.row(), OFF));
        }
        return mesh;
    }

    @Override
    public void setupAnim(HuskState state)
    {
        super.setupAnim(state);
        HuskModel.hang(body, state.slump.body());
        for (int index = 0; index < strips.length; index++)
        {
            var strip = STRIPS[index / 2];
            boolean left = index % 2 == 0;
            float swing = state.peeled * strip.swing() * (left ? UNEVEN : 1);
            strips[index].yRot = left ? swing : -swing;
            strips[index].zRot = (left ? -1 : 1) * state.peeled * strip.droop();
        }
    }
}
