package net.voxelindustry.voidheart.common.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.voxelindustry.voidheart.VoidHeart;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class MilestoneTrigger extends SimpleCriterionTrigger<MilestoneTrigger.Conditions>
{
    public static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "milestone");

    @Override
    public Codec<Conditions> codec()
    {
        return Conditions.CODEC;
    }

    public void trigger(ServerPlayer player, Milestone milestone)
    {
        trigger(player, conditions -> conditions.milestone() == milestone);
    }

    public record Conditions(Optional<Holder<LootItemCondition>> player, Milestone milestone) implements SimpleCriterionTrigger.SimpleInstance
    {
        public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                Milestone.CODEC.fieldOf("milestone").forGetter(Conditions::milestone)
        ).apply(instance, Conditions::new));

        public static Criterion<Conditions> reached(Milestone milestone)
        {
            return VoidHeart.MILESTONE_TRIGGER.createCriterion(new Conditions(Optional.empty(), milestone));
        }
    }
}
