package net.voxelindustry.voidheart.common.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Standing in one of VoidHeart's biomes, named by id. The vanilla location trigger needs the biome in datagen's registries, which the mod's
 * hand-written biomes are not.
 */
public class BiomeVisitTrigger extends SimpleCriterionTrigger<BiomeVisitTrigger.Conditions>
{
    public static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "biome_visit");

    private static final int INTERVAL = 20;

    @Override
    public Codec<Conditions> codec()
    {
        return Conditions.CODEC;
    }

    public static void tick(MinecraftServer server)
    {
        if (server.getTickCount() % INTERVAL != 0 || VoidHeart.BIOME_VISIT_TRIGGER == null)
            return;
        for (var player : server.getPlayerList().getPlayers())
            player.level().getBiome(player.blockPosition()).unwrapKey()
                    .map(key -> key.identifier())
                    .filter(biome -> biome.getNamespace().equals(MODID))
                    .filter(biome -> standsIn(player, biome))
                    .ifPresent(biome -> VoidHeart.BIOME_VISIT_TRIGGER.trigger(player, biome));
    }

    /**
     * Biome lookups blur across 4-block cells, so the biomes under the Daedalus answer a player standing on its floor, and the maze's answer one at the
     * top of the Underway. Those are only counted where the visit discoveries place the player too.
     */
    private static boolean standsIn(ServerPlayer player, Identifier biome)
    {
        var path = biome.getPath();
        var place = switch (path)
        {
            case "underway" -> DiscoveryPlaces.UNDERWAY;
            case "atelier" -> DiscoveryPlaces.ATELIER;
            default -> path.startsWith("daedalus_") ? DiscoveryPlaces.DAEDALUS : null;
        };
        return place == null || DiscoveryPlaces.at(player).contains(place);
    }

    public void trigger(ServerPlayer player, Identifier biome)
    {
        trigger(player, conditions -> conditions.biome().equals(biome));
    }

    public record Conditions(Optional<Holder<LootItemCondition>> player, Identifier biome) implements SimpleCriterionTrigger.SimpleInstance
    {
        public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                Identifier.CODEC.fieldOf("biome").forGetter(Conditions::biome)
        ).apply(instance, Conditions::new));

        public static Criterion<Conditions> in(String biome)
        {
            return VoidHeart.BIOME_VISIT_TRIGGER.createCriterion(new Conditions(Optional.empty(), Identifier.fromNamespaceAndPath(MODID, biome)));
        }
    }
}
