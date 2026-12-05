package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.state.CocoonRenderState;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A cocoon's sac: an egg of veined flesh in four slabs, stretched thin between its veins and drawn see-through over the core. Where two slabs meet only
 * one of them has a face, so nothing inside the sac fights for depth.
 */
public class CocoonSacModel extends EntityModel<CocoonRenderState>
{
    public static final ModelLayerLocation SAC = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "breach_cocoon"), "sac");

    private final ModelPart body;

    public CocoonSacModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
    }

    public static LayerDefinition createSacLayer()
    {
        var mesh = new MeshDefinition();
        var all = EnumSet.allOf(Direction.class);
        // In model space y runs down: Direction.DOWN is a box's top face and UP its bottom
        var noTop = EnumSet.complementOf(EnumSet.of(Direction.DOWN));
        var noBottom = EnumSet.complementOf(EnumSet.of(Direction.UP));
        mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7, -12, -7, 14, 9, 14, all)
                        .texOffs(0, 23).addBox(-6, -15, -6, 12, 3, 12, noBottom)
                        .texOffs(0, 38).addBox(-5, -3, -5, 10, 3, 10, noTop)
                        .texOffs(0, 51).addBox(-3.5F, -17, -3.5F, 7, 2, 7, noBottom),
                PartPose.offset(0, 24, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(CocoonRenderState state)
    {
        super.setupAnim(state);
        CocoonModel.heave(body, state);
    }
}
