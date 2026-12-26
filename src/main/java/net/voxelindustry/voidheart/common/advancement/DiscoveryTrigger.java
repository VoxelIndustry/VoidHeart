package net.voxelindustry.voidheart.common.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Fires for each discovery a player makes. A creature slain is a discovery of everyone who hurt it, unlike vanilla's kill, which is its last striker's
 * alone, and a player's discoveries are saved, so what they made while away or before an advancement asked for it counts as they join.
 */
public class DiscoveryTrigger extends SimpleCriterionTrigger<DiscoveryTrigger.Conditions>
{
    public static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "discovery");

    public static void register()
    {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
        {
            var player = handler.getPlayer();
            for (var discovery : List.copyOf(Knowledge.of(server, player.getUUID()).getDiscovered()))
                VoidHeart.DISCOVERY_TRIGGER.trigger(player, discovery);
        });
    }

    @Override
    public Codec<Conditions> codec()
    {
        return Conditions.CODEC;
    }

    public void trigger(ServerPlayer player, Identifier discovery)
    {
        trigger(player, conditions -> conditions.discovery().equals(discovery));
    }

    public record Conditions(Optional<Holder<LootItemCondition>> player, Identifier discovery) implements SimpleCriterionTrigger.SimpleInstance
    {
        public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                Identifier.CODEC.fieldOf("discovery").forGetter(Conditions::discovery)
        ).apply(instance, Conditions::new));

        public static Criterion<Conditions> made(String discovery)
        {
            return VoidHeart.DISCOVERY_TRIGGER.createCriterion(new Conditions(Optional.empty(), Identifier.fromNamespaceAndPath(MODID, discovery)));
        }
    }
}
