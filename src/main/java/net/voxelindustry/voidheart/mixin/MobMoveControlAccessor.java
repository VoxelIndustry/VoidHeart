package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * What moves a mob, changed for one moved in place of its own goals.
 */
@Mixin(Mob.class)
public interface MobMoveControlAccessor
{
    @Accessor("moveControl")
    void voidheart$moveControl(MoveControl<?> control);
}
