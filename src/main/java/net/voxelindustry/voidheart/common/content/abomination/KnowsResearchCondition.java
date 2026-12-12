package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import java.util.Set;

/**
 * Passes when whoever killed the mob, a player or the beast they made, knows a research, so a part's reagent only falls for a maker who would know what
 * to cut from the body.
 */
public record KnowsResearchCondition(Identifier research) implements LootItemCondition
{
    public static final MapCodec<KnowsResearchCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("research").forGetter(KnowsResearchCondition::research)
    ).apply(instance, KnowsResearchCondition::new));

    @Override
    public MapCodec<KnowsResearchCondition> codec()
    {
        return MAP_CODEC;
    }

    @Override
    public Set<ContextKey<?>> getReferencedContextParams()
    {
        return Set.of(LootContextParams.LAST_DAMAGE_PLAYER, LootContextParams.ATTACKING_ENTITY);
    }

    @Override
    public boolean test(LootContext context)
    {
        var server = context.getLevel().getServer();
        if (context.getOptional(LootContextParams.LAST_DAMAGE_PLAYER) instanceof ServerPlayer player)
            return Knowledge.hasCompleted(server, player.getUUID(), research);
        if (context.getOptional(LootContextParams.ATTACKING_ENTITY) instanceof Abomination beast && beast.makerId() != null)
            return Knowledge.hasCompleted(server, beast.makerId(), research);
        return false;
    }
}
