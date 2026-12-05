package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What a rune of a complex touched when it acted, which every rune its edges point to is aimed at: the creature it went at, the blocks and items it acted on,
 * and the point it all happened around.
 */
public record Touched(@Nullable LivingEntity creature, List<BlockPos> blocks, List<ItemEntity> items, Vec3 point)
{
    public Touched
    {
        blocks = List.copyOf(blocks);
        items = List.copyOf(items);
    }

    public static Touched creature(@Nullable LivingEntity creature, Vec3 point)
    {
        return new Touched(creature, List.of(), List.of(), creature == null ? point : creature.getBoundingBox().getCenter());
    }
}
