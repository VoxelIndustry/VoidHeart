package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Folded out of step by Void: it can neither move nor strike, nor shoot, and a mob loses its way and its quarry until the fold lets go. Attribute modifiers
 * hold the step and the blow; the tick keeps a mob from walking on or aiming and lets go of a bow drawn, and a folded player can't loose a loaded crossbow or
 * throw a trident either.
 */
public class FoldedEffect extends MobEffect
{
    /** Mobs folded now, held again once their own AI has run each tick, since a goal may take back a quarry the effect's tick let go. */
    private static final Set<Mob> FOLDED_MOBS = Collections.newSetFromMap(new WeakHashMap<>());

    public FoldedEffect(int color)
    {
        super(MobEffectCategory.HARMFUL, color);
    }

    public static void register()
    {
        UseItemCallback.EVENT.register((player, level, hand) -> shoots(player.getItemInHand(hand)) && player.hasEffect(RuneContent.FOLDED)
                                                                ? InteractionResult.FAIL : InteractionResult.PASS);
        // The blow's modifier leaves an enchantment's bonus, so a folded player's attack is refused outright, before it can deal or set off anything
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> player.hasEffect(RuneContent.FOLDED) ? InteractionResult.FAIL
                                                                                                                       : InteractionResult.PASS);
        ServerTickEvents.END_LEVEL_TICK.register(FoldedEffect::afterAi);
    }

    /**
     * Once every mob has thought this tick, a folded one lets go of the quarry it took back and of whatever it set about, so an attack it winds up starts over
     * each tick and never lands.
     */
    private static void afterAi(ServerLevel level)
    {
        FOLDED_MOBS.removeIf(mob -> mob.isRemoved() || !mob.hasEffect(RuneContent.FOLDED));
        for (var mob : FOLDED_MOBS)
        {
            if (mob.level() != level)
                continue;
            mob.setTarget(null);
            mob.getNavigation().stop();
            mob.getGoalSelector().getAvailableGoals().stream()
                    .filter(WrappedGoal::isRunning)
                    .filter(WrappedGoal::isInterruptable)
                    .forEach(WrappedGoal::stop);
        }
    }

    private static boolean shoots(ItemStack stack)
    {
        return stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof TridentItem;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int remainingDuration, int amplifier)
    {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier)
    {
        if (entity.isSprinting())
            entity.setSprinting(false);
        // No bow drawn, crossbow wound or shield raised while folded, by a player or a mob, as a sin's stagger lets go of them
        if (entity.isUsingItem())
            entity.stopUsingItem();
        if (entity instanceof Mob mob)
        {
            mob.getNavigation().stop();
            mob.setTarget(null);
            FOLDED_MOBS.add(mob);
        }
        return true;
    }
}
