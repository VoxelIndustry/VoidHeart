package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.RamCart;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.Set;
import java.util.UUID;

/**
 * A creature's bellows at work: while a foe stands within its reach and it isn't passive, it bellows every {@value AbominationBalance#BELLOWS_INTERVAL}
 * ticks, drawing onto itself every monster in reach that hunts its maker, a mate or their creatures, or stands idle and sees it. It holds them, turning them
 * back onto itself every {@value AbominationBalance#BELLOWS_HOLD_EVERY} ticks, until they stray {@value AbominationBalance#BELLOWS_LETS_GO} blocks past its
 * reach. Bosses, pilgrims, head units and the Underway's mounted and railed units are never drawn, and a unit whose section's Marshal marked someone keeps
 * to them.
 */
public final class Bellows
{
    /** The entity event telling clients it bellowed, so the sac swells and the ring runs out. */
    public static final byte EVENT = 72;

    private Bellows()
    {
    }

    static void tick(Abomination creature, ServerLevel level, Set<Integer> held)
    {
        var makerId = creature.makerId();
        double reach = AbominationBalance.bellowsReach(creature.design().size());
        // A passive creature, or one with its player inside, lets go of what it drew
        if (makerId == null || creature.combat() == CombatStance.PASSIVE || creature.indwelt())
        {
            release(creature, level, held);
            return;
        }
        if (creature.tickCount % AbominationBalance.BELLOWS_HOLD_EVERY == 0)
            hold(creature, level, held, reach);
        if (creature.bellowCooldown > 0)
        {
            creature.bellowCooldown--;
            return;
        }
        if (creature.isStunned() || !foeInReach(creature, level, reach))
            return;
        creature.bellowCooldown = AbominationBalance.BELLOWS_INTERVAL;
        level.broadcastEntityEvent(creature, EVENT);
        level.playSound(null, creature.getX(), creature.getY(), creature.getZ(), VoidHeartSounds.ABOMINATION_BELLOW, SoundSource.NEUTRAL, 2,
                creature.getVoicePitch());
        for (var mob : level.getEntitiesOfClass(Mob.class, creature.getBoundingBox().inflate(reach), mob -> drawn(creature, level, mob, makerId, reach)))
        {
            mob.setTarget(creature);
            held.add(mob.getId());
        }
    }

    /** Whether a monster it would fight stands within its reach, so it has cause to bellow. */
    private static boolean foeInReach(Abomination creature, ServerLevel level, double reach)
    {
        return !level.getEntitiesOfClass(Mob.class, creature.getBoundingBox().inflate(reach),
                mob -> mob instanceof Enemy && mob.isAlive() && Abomination.stirring(mob) && mob.distanceTo(creature) <= reach && creature.wantsToAttack(mob))
                .isEmpty();
    }

    /** Whether a lure draws this monster as a bellow does: one it may draw, within reach, hunting one of the side of who laid it, or idle and seeing it. */
    public static boolean drawn(LivingEntity lure, ServerLevel level, Mob mob, UUID makerId, double reach)
    {
        if (!drawable(level, mob) || mob.distanceTo(lure) > reach)
            return false;
        var target = mob.getTarget();
        if (target == lure)
            return false;
        if (target != null)
            return target.isAlive() && RuneAllies.allied(level, makerId, target);
        return mob.hasLineOfSight(lure);
    }

    /** Whether a bellow may turn this monster at all. */
    public static boolean drawable(ServerLevel level, Mob mob)
    {
        if (!(mob instanceof Enemy) || !mob.isAlive() || mob.isNoAi() || !Abomination.stirring(mob))
            return false;
        if (RuneAct.boss(mob) || mob instanceof PartyBoss || mob instanceof MountedUnit || mob instanceof RamCart)
            return false;
        return !(mob instanceof SecurityMob unit) || unit.link().marked(level) == null;
    }

    /** Turns the monsters it drew back onto itself, and lets go of those gone, strayed or no longer to be drawn. */
    private static void hold(Abomination creature, ServerLevel level, Set<Integer> held, double reach)
    {
        var iterator = held.iterator();
        while (iterator.hasNext())
        {
            var entity = level.getEntity(iterator.next());
            if (!(entity instanceof Mob mob) || !drawable(level, mob) || mob.distanceTo(creature) > reach + AbominationBalance.BELLOWS_LETS_GO)
            {
                iterator.remove();
                continue;
            }
            if (mob.getTarget() != creature)
                mob.setTarget(creature);
        }
    }

    static void release(Abomination creature, ServerLevel level, Set<Integer> held)
    {
        for (int id : held)
            if (level.getEntity(id) instanceof Mob mob && mob.getTarget() == creature)
                mob.setTarget(null);
        held.clear();
    }
}
