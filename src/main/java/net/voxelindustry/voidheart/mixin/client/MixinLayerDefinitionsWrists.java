package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.geom.LayerDefinitions;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.voxelindustry.voidheart.client.body.farhand.Wrists;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Done as the meshes are made rather than on the models, which a renderer mod may read once as they are built
@Mixin(LayerDefinitions.class)
public class MixinLayerDefinitionsWrists
{
    @WrapOperation(method = "createRoots", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/player/PlayerModel;createMesh(Lnet/minecraft/client/model/geom/builders/CubeDeformation;Z)Lnet/minecraft/client/model/geom/builders/MeshDefinition;"))
    private static MeshDefinition voidheart$cutWrists(CubeDeformation scale, boolean slim, Operation<MeshDefinition> original)
    {
        var mesh = original.call(scale, slim);
        Wrists.cut(mesh, slim);
        return mesh;
    }
}
