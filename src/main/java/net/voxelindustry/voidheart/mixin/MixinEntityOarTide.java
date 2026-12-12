package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymansOar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * A player striding with the Ferryman's Oar over the tide of nothing collides with a floor at its surface, laid beside what other entities give, so they
 * land, stand and step on it. Worked out on both sides, so the server's own check of the move finds them standing on something.
 */
@Mixin(Entity.class)
public abstract class MixinEntityOarTide
{
    @WrapOperation(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> voidheart$tideFloor(Level level, Entity source, AABB area, Operation<List<VoxelShape>> original)
    {
        var colliders = original.call(level, source, area);
        var floor = FerrymansOar.tideFloor((Entity) (Object) this, area);
        if (floor == null)
            return colliders;
        var with = new ArrayList<VoxelShape>(colliders.size() + 1);
        with.addAll(colliders);
        with.add(floor);
        return with;
    }
}
