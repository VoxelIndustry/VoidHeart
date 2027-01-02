package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.model.geom.builders.CubeDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

// Its own ways of adding a box take either a growth or the faces to keep, never both
@Mixin(CubeListBuilder.class)
public interface CubeListBuilderAccessor
{
    @Accessor("cubes")
    List<CubeDefinition> voidheart$cubes();
}
