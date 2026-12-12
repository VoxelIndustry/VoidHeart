package net.voxelindustry.voidheart.common.world.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Set;

/**
 * Passes for loot rolled inside a void dungeon of the given depth, so one chest table can give more the deeper it is found.
 */
public record DungeonDepthCondition(int depth) implements LootItemCondition
{
    public static final MapCodec<DungeonDepthCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY).fieldOf("depth").forGetter(DungeonDepthCondition::depth)
    ).apply(instance, DungeonDepthCondition::new));

    @Override
    public MapCodec<DungeonDepthCondition> codec()
    {
        return MAP_CODEC;
    }

    @Override
    public Set<ContextKey<?>> getReferencedContextParams()
    {
        return Set.of(LootContextParams.ORIGIN);
    }

    @Override
    public boolean test(LootContext context)
    {
        var origin = context.getOptional(LootContextParams.ORIGIN);
        if (origin == null || !context.getLevel().dimension().equals(VoidDungeons.WORLD_KEY))
            return false;

        var address = DungeonAddress.at(Mth.floor(origin.x), Mth.floor(origin.z));
        return address != null && address.difficulty() == depth;
    }
}
