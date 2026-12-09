package net.voxelindustry.voidheart.common.content.carving;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.Set;

/**
 * Sets a stack to the number of carving fragments the dungeon chest it is rolled in holds, which is none for every chest but those its plan dealt them to.
 * A dungeon's fragments are fixed by its size and depth, so no luck brings more or fewer.
 */
public final class CarvingFragmentsFunction implements LootItemFunction
{
    public static final CarvingFragmentsFunction INSTANCE = new CarvingFragmentsFunction();
    public static final MapCodec<CarvingFragmentsFunction> MAP_CODEC = MapCodec.unit(INSTANCE);

    private CarvingFragmentsFunction()
    {
    }

    @Override
    public MapCodec<CarvingFragmentsFunction> codec()
    {
        return MAP_CODEC;
    }

    @Override
    public Set<ContextKey<?>> getReferencedContextParams()
    {
        return Set.of(LootContextParams.ORIGIN);
    }

    @Override
    public ItemStack apply(ItemStack stack, LootContext context)
    {
        var origin = context.getOptional(LootContextParams.ORIGIN);
        if (origin == null || !context.getLevel().dimension().equals(VoidDungeons.WORLD_KEY))
            return ItemStack.EMPTY;
        int x = Mth.floor(origin.x);
        int y = Mth.floor(origin.y);
        int z = Mth.floor(origin.z);
        var address = DungeonAddress.at(x, z);
        if (address == null)
            return ItemStack.EMPTY;

        var corner = address.origin();
        int count = VoidDungeons.plan(context.getLevel().getSeed(), address).fragmentsAt(x - corner.getX(), y - corner.getY(), z - corner.getZ());
        if (count <= 0)
            return ItemStack.EMPTY;
        stack.setCount(count);
        return stack;
    }
}
