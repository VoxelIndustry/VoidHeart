package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What a rune of a complex touched when it acted, which every rune its edges point to is aimed at: the creature it went at, the blocks and items it acted on,
 * the point it all happened around, and what it carried into the containers at other runes' places.
 */
public record Touched(@Nullable LivingEntity creature, List<BlockPos> blocks, List<ItemEntity> items, Vec3 point, List<Stored> stored)
{
    /** Items a rune carried into the container at a place, so the rune there passes on only those, never what else it holds. */
    public record Stored(Carrying.Place place, ItemStack stack)
    {
        public Stored
        {
            stack = stack.copy();
        }
    }

    public Touched
    {
        blocks = List.copyOf(blocks);
        items = List.copyOf(items);
        stored = List.copyOf(stored);
    }

    public Touched(@Nullable LivingEntity creature, List<BlockPos> blocks, List<ItemEntity> items, Vec3 point)
    {
        this(creature, blocks, items, point, List.of());
    }

    public static Touched creature(@Nullable LivingEntity creature, Vec3 point)
    {
        return new Touched(creature, List.of(), List.of(), creature == null ? point : creature.getBoundingBox().getCenter());
    }
}
