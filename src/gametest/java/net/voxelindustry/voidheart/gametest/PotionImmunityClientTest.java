package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What isn't alive can't be poisoned, and no potion of Healing or Harming mends or hurts a boss, thrown or not, while other mobs answer as ever.
 */
public class PotionImmunityClientTest implements FabricClientGameTest
{
    private static final List<Holder<MobEffect>> INSTANT = List.of(MobEffects.INSTANT_HEALTH, MobEffects.INSTANT_DAMAGE);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set midnight");

            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var thrower = player(minecraft);
                for (var type : List.of(VoidHeartEntities.AUTOMATON, VoidHeartEntities.STOKER, VoidHeartEntities.MARIONETTE_SOLDIER, VoidHeartEntities.WRECK_ENGINE,
                        VoidHeartEntities.KEEP_SIEGE_RAM, VoidHeartEntities.UNRAISED_HUSK, VoidHeartEntities.SANDCLAD, VoidHeartEntities.WYVERN))
                    expect(!make(level, type).addEffect(new MobEffectInstance(MobEffects.POISON, 100)), type + " should not be poisoned");
                expect(make(level, VoidHeartEntities.INGROWN).addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "A living mob should still be poisoned");

                int bosses = 0;
                for (var holder : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(VoidHeartTags.IGNORES_HEALING_AND_HARM))
                {
                    bosses++;
                    for (var effect : INSTANT)
                    {
                        float moved = moved(level, thrower, holder.value(), effect);
                        expect(moved == 0, holder.value() + " should ignore " + effect.getRegisteredName() + ", its health moved by " + moved);
                    }
                }
                expect(bosses >= 20, "The tag should hold every boss, got " + bosses);
                expect(moved(level, thrower, EntityTypes.PIG, MobEffects.INSTANT_DAMAGE) < 0, "Harming should still hurt a pig");
                expect(moved(level, thrower, EntityTypes.ZOMBIE, MobEffects.INSTANT_DAMAGE) > 0, "Harming should still mend a zombie");
            });

            // One bottle over a boss and a zombie, both undead
            server.runOnServer(minecraft ->
            {
                for (var mob : List.of(spawn(minecraft, VoidHeartEntities.APOSTLE, 6, FLAT_FEET, 0.5), spawn(minecraft, EntityTypes.ZOMBIE, 7.5, FLAT_FEET, 0.5)))
                {
                    mob.setNoAi(true);
                    mob.setHealth(5);
                }
            });
            server.runCommand("summon splash_potion 6.8 " + (FLAT_FEET + 4) + " 0.5 {Item:{id:\"minecraft:splash_potion\",components:{\"minecraft:potion_contents\":\"minecraft:strong_harming\"}}}");
            waitFor(context, server, 100, "The bottle should mend the zombie", minecraft -> first(minecraft, EntityTypes.ZOMBIE).getHealth() > 5);
            float health = server.computeOnServer(minecraft -> first(minecraft, VoidHeartEntities.APOSTLE).getHealth());
            expect(health == 5, "The same bottle should leave the boss as it was, got " + health);
        }
    }

    private static LivingEntity make(ServerLevel level, EntityType<?> type)
    {
        var entity = type.create(level, EntitySpawnReason.COMMAND);
        entity.setPos(0.5, FLAT_FEET, 0.5);
        return (LivingEntity) entity;
    }

    /** How far the effect moves a half healthy mob's health, given as a drink or an arrow does and as the player's splash does, since pilgrims take no other blow. */
    private static float moved(ServerLevel level, ServerPlayer thrower, EntityType<?> type, Holder<MobEffect> effect)
    {
        var mob = make(level, type);
        mob.setHealth(mob.getMaxHealth() / 2);
        float before = mob.getHealth();
        effect.value().applyEffectTick(level, mob, 0);
        float ticked = mob.getHealth() - before;
        if (ticked != 0)
            return ticked;
        effect.value().applyInstantaneousEffect(level, thrower, thrower, mob, 0, 1);
        return mob.getHealth() - before;
    }
}
