package net.voxelindustry.voidheart.common.content.abomination;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.EnumSet;

/**
 * What an upright body holds and how it fights with it. Its maker, or the mate it is lent to, hands it a weapon or a shield by using it on the body, and an
 * empty hand takes them back. It strikes at its weapon's own pace, raises its shield between blows, and looses a bow or crossbow with arrows of its
 * own that never harm its maker's side. What it holds never wears, and falls whole when it dies.
 */
public final class BipedArms
{
    /** The attack speed a hand swings at before a weapon slows it. */
    private static final double HAND_SPEED     = 4;
    /** An arrow's pace from either bow, which vanilla's aim for a mob is worked out for. */
    private static final float  ARROW_SPEED    = 1.6F;
    /** How much higher an arrow is aimed for each block of its flight, as a skeleton's is. */
    private static final double ARROW_ARC      = 0.2;
    private static final float  INACCURACY     = 4;

    private BipedArms()
    {
    }

    public static void register()
    {
        // Its arrows fly past whoever its blows would spare
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(source.getDirectEntity() instanceof Projectile
                && source.getEntity() instanceof Abomination body && body.design().biped() && !body.wantsToAttack(entity)));
    }

    /** How much room an upright body of this size takes: narrow, and tall for its frame. */
    static EntityDimensions dimensions(AbominationDesign design)
    {
        // A top heavy body looks out of its chest
        float eyes = BipedBuild.of(design.seed()) == BipedBuild.TOP_HEAVY ? 0.72F : 0.88F;
        var room = switch (design.size())
        {
            case SMALL -> EntityDimensions.scalable(0.6F, 1.3F);
            case MEDIUM -> EntityDimensions.scalable(0.8F, 1.95F);
            case LARGE -> EntityDimensions.scalable(1.15F, 2.6F);
        };
        return room.withEyeHeight(room.height() * eyes);
    }

    // Holding ---------------------------------------------------------------------------------------------------------

    public static boolean isShield(ItemStack stack)
    {
        return stack.has(DataComponents.BLOCKS_ATTACKS) && !isMelee(stack);
    }

    public static boolean isBow(ItemStack stack)
    {
        return stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem;
    }

    /** Anything that strikes harder than a bare hand. */
    public static boolean isMelee(ItemStack stack)
    {
        return weaponDamage(stack) > 0;
    }

    /** What a weapon adds to the blow of whoever holds it. */
    public static double weaponDamage(ItemStack stack)
    {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(Attributes.ATTACK_DAMAGE, 0, EquipmentSlot.MAINHAND);
    }

    /** Hands the body what its maker holds, the piece it held before going back to them; whether it was anything it takes. */
    static boolean give(Abomination body, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        var slot = isShield(stack) ? EquipmentSlot.OFFHAND : isBow(stack) || isMelee(stack) ? EquipmentSlot.MAINHAND : null;
        if (slot == null)
            return false;
        if (body.level().isClientSide())
            return true;
        body.stopUsingItem();
        var before = body.getItemBySlot(slot);
        body.setItemSlot(slot, stack.consumeAndReturn(1, player));
        body.setGuaranteedDrop(slot);
        body.remember(AbominationMemoir.Moment.ARMED, body.getItemBySlot(slot).getHoverName());
        handBack(player, hand, before);
        body.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1, body.getVoicePitch());
        return true;
    }

    /** An empty main hand takes back its weapon, then its shield; whether it held either. */
    static boolean take(Abomination body, Player player, InteractionHand hand)
    {
        // An off hand is most often empty, and is tried whenever the main hand's item does nothing here
        if (hand != InteractionHand.MAIN_HAND)
            return false;
        for (var slot : new EquipmentSlot[] { EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND })
        {
            var held = body.getItemBySlot(slot);
            if (held.isEmpty())
                continue;
            if (!body.level().isClientSide())
            {
                body.stopUsingItem();
                body.setItemSlot(slot, ItemStack.EMPTY);
                handBack(player, hand, held);
                body.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1, body.getVoicePitch() * 0.8F);
            }
            return true;
        }
        return false;
    }

    private static void handBack(Player player, InteractionHand hand, ItemStack stack)
    {
        if (stack.isEmpty())
            return;
        if (player.getItemInHand(hand).isEmpty())
            player.setItemInHand(hand, stack);
        else
            player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }

    // Striking --------------------------------------------------------------------------------------------------------

    /** Ticks between its blows with this weapon, a heavy one slower than its own fists. */
    public static int blowInterval(ItemStack weapon)
    {
        var modifiers = weapon.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return blowInterval(isMelee(weapon) ? modifiers.compute(Attributes.ATTACK_SPEED, HAND_SPEED, EquipmentSlot.MAINHAND) : 1);
    }

    /** Ticks between this body's blows: a beast's at vanilla's pace, an upright one's at its weapon's, and a Wraith's longer. */
    public static int blowInterval(Abomination body)
    {
        return paced(body, body.design().biped() ? blowInterval(body.getMainHandItem()) : AbominationBalance.BEAST_BLOW);
    }

    private static int paced(Abomination body, int ticks)
    {
        return body.design().form() == FrameForm.WRAITH ? (int) Math.ceil(ticks * AbominationBalance.WRAITH_INTERVAL) : ticks;
    }

    /** Ticks between blows at this many a second. */
    public static int blowInterval(double perSecond)
    {
        return perSecond <= 0 ? AbominationBalance.BIPED_BLOW_MAX
                : Math.clamp((int) Math.ceil(20 / perSecond), AbominationBalance.BIPED_BLOW_MIN, AbominationBalance.BIPED_BLOW_MAX);
    }

    /** Every body's plain blows: a beast's at vanilla's pace, an upright body's at its weapon's, behind its shield between them, and a Wraith's slower. */
    static final class Strike extends MeleeAttackGoal
    {
        private final Abomination body;
        /** The tick of its body its next blow may land on, which comes whether or not it fights meanwhile. */
        private       int         nextBlow;

        Strike(Abomination body)
        {
            super(body, 1.2, true);
            this.body = body;
        }

        @Override
        public void tick()
        {
            if (body.design().biped())
                guard();
            super.tick();
        }

        /** Holds the shield up while a foe is near, and lowers it in time to strike. */
        private void guard()
        {
            if (!isShield(body.getOffhandItem()))
                return;
            var target = body.getTarget();
            boolean raise = target != null && nextBlow - body.tickCount > AbominationBalance.BIPED_SHIELD_DROP && body.distanceTo(target) <= AbominationBalance.BIPED_SHIELD_RANGE
                            || target != null && !body.isWithinMeleeAttackRange(target) && body.distanceTo(target) <= AbominationBalance.BIPED_SHIELD_RANGE;
            if (raise && !body.isUsingItem())
                body.startUsingItem(InteractionHand.OFF_HAND);
            else if (!raise && body.isUsingItem())
                body.stopUsingItem();
        }

        @Override
        protected void resetAttackCooldown()
        {
            super.resetAttackCooldown();
            nextBlow = body.tickCount + blowInterval(body);
        }

        @Override
        protected boolean isTimeToAttack()
        {
            // A Wraith's blows come slower than vanilla's own count between them
            if (body.design().biped() || body.design().form() == FrameForm.WRAITH)
                return body.tickCount >= nextBlow && !body.isUsingItem();
            return super.isTimeToAttack();
        }

        @Override
        public void stop()
        {
            super.stop();
            if (body.design().biped())
                body.stopUsingItem();
        }
    }

    // Shooting --------------------------------------------------------------------------------------------------------

    /** Draws a bow or winds a crossbow at a foe it sees from afar, and lets go; a foe that closes on it is struck instead. */
    static final class Shoot extends Goal
    {
        private final Abomination body;
        private       int         rest;
        private       int         repath;

        Shoot(Abomination body)
        {
            this.body = body;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            return shootsAt(AbominationBalance.BIPED_OPEN);
        }

        @Override
        public boolean canContinueToUse()
        {
            return shootsAt(AbominationBalance.BIPED_CLOSE);
        }

        private boolean shootsAt(double nearest)
        {
            var target = body.getTarget();
            return body.design().biped() && isBow(body.getMainHandItem()) && target != null && target.isAlive() && body.distanceTo(target) > nearest;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            body.stopUsingItem();
            body.setAggressive(true);
            repath = 0;
        }

        @Override
        public void stop()
        {
            body.stopUsingItem();
            body.setAggressive(false);
            body.getNavigation().stop();
        }

        @Override
        public void tick()
        {
            var target = body.getTarget();
            if (target == null || !(body.level() instanceof ServerLevel level))
                return;
            if (rest > 0)
                rest--;
            body.getLookControl().setLookAt(target, 30, 30);
            boolean sees = body.getSensing().hasLineOfSight(target);
            if (sees && body.distanceTo(target) <= AbominationBalance.BIPED_BOW_RANGE)
                body.getNavigation().stop();
            else if (--repath <= 0)
            {
                repath = 10;
                body.getNavigation().moveTo(target, 1.1);
            }
            var weapon = body.getMainHandItem();
            if (!sees || body.isStunned())
            {
                body.stopUsingItem();
                return;
            }
            if (weapon.getItem() instanceof CrossbowItem crossbow)
                crossbow(level, crossbow, weapon, target);
            else if (!body.isUsingItem())
            {
                if (rest == 0)
                    body.startUsingItem(InteractionHand.MAIN_HAND);
            }
            else if (body.getTicksUsingItem() >= paced(body, AbominationBalance.BIPED_BOW_DRAW))
            {
                body.stopUsingItem();
                loose(level, weapon, target);
                rest = paced(body, AbominationBalance.BIPED_BOW_REST);
            }
        }

        private void crossbow(ServerLevel level, CrossbowItem crossbow, ItemStack weapon, LivingEntity target)
        {
            if (CrossbowItem.isCharged(weapon))
            {
                if (body.isUsingItem())
                {
                    body.releaseUsingItem();
                    // A moment to level it once wound
                    rest = paced(body, AbominationBalance.BIPED_BOW_REST / 2);
                }
                else if (rest == 0)
                {
                    // Shot as if new, since one about to break would be gone before its wear could be put back
                    int worn = weapon.getDamageValue();
                    if (weapon.isDamageableItem())
                        weapon.setDamageValue(0);
                    crossbow.performShooting(level, body, InteractionHand.MAIN_HAND, weapon, ARROW_SPEED, INACCURACY, target);
                    if (weapon.isDamageableItem())
                        weapon.setDamageValue(worn);
                    // The crossbow makes its own bolts, more than one with Multishot, so they are found as they leave it
                    for (var bolt : level.getEntitiesOfClass(AbstractArrow.class, body.getBoundingBox().inflate(4),
                            bolt -> bolt.getOwner() == body && bolt.tickCount == 0))
                        strengthen(bolt, 3);
                    // Winding takes what the crossbow asks, so a slower body makes up for it after
                    int winding = CrossbowItem.getChargeDuration(weapon, body);
                    rest = paced(body, AbominationBalance.BIPED_BOW_REST) + paced(body, winding) - winding;
                }
            }
            else if (!body.isUsingItem() && rest == 0)
                body.startUsingItem(InteractionHand.MAIN_HAND);
        }

        private void loose(ServerLevel level, ItemStack weapon, LivingEntity target)
        {
            var arrow = ProjectileUtil.getMobArrow(body, new ItemStack(Items.ARROW), 1, weapon);
            strengthen(arrow, 2);
            double dx = target.getX() - body.getX();
            double dz = target.getZ() - body.getZ();
            double dy = target.getY(1 / 3D) - arrow.getY() + Math.sqrt(dx * dx + dz * dz) * ARROW_ARC;
            Projectile.spawnProjectileUsingShoot(arrow, level, new ItemStack(Items.ARROW), dx, dy, dz, ARROW_SPEED, INACCURACY);
            body.playSound(SoundEvents.SKELETON_SHOOT, 1, 1 / (body.getRandom().nextFloat() * 0.4F + 0.8F) * Mth.sqrt(body.getVoicePitch()));
        }

        /** Puts part of the body's own strength behind an arrow, on top of a plain one's. */
        private void strengthen(AbstractArrow arrow, double plain)
        {
            arrow.setBaseDamage(plain + body.stats().damage() * AbominationBalance.BIPED_ARROW_SHARE);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        }
    }
}
