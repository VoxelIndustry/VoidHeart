package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Set;

/**
 * Passes when the player opening a container knows a research, so a chest only holds what its opener would know what to do with. A container opened by
 * no player, a hopper's say, passes nothing.
 */
public record OpenerKnowsResearchCondition(Identifier research) implements LootItemCondition
{
    public static final MapCodec<OpenerKnowsResearchCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("research").forGetter(OpenerKnowsResearchCondition::research)
    ).apply(instance, OpenerKnowsResearchCondition::new));

    @Override
    public MapCodec<OpenerKnowsResearchCondition> codec()
    {
        return MAP_CODEC;
    }

    @Override
    public Set<ContextKey<?>> getReferencedContextParams()
    {
        return Set.of(LootContextParams.THIS_ENTITY);
    }

    @Override
    public boolean test(LootContext context)
    {
        return context.getOptional(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player
               && Knowledge.hasCompleted(context.getLevel().getServer(), player.getUUID(), research);
    }
}
