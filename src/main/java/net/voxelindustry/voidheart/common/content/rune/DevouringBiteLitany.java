package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * The devouring bite: Hunger as a Touch, Teeth and Wrung. Jaws of flesh rise round the creature the caster looks at, close by, and snap shut on it; what
 * the bite leaves under a quarter of its health is devoured whole, the jaws shrinking away with it, and its flesh mends the caster. Bosses and players are
 * only ever bitten.
 */
public final class DevouringBiteLitany implements LitanyCast
{
    public static final DevouringBiteLitany INSTANCE = new DevouringBiteLitany();

    // The Touch and the Teeth down the Hunger's left, Wrung off its right
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(HUNGER, 1, 0, 0),
            new Placement(TOUCH, 0, 1, 0),
            new Placement(TEETH, 0, 2, 0),
            new Placement(WRUNG, 3, 1, 1)));

    public static final int    COST        = 100;
    public static final int    COOLDOWN    = 80;
    public static final double REACH       = 4.5;
    public static final float  DAMAGE      = 6;
    /** What share of its health a creature may keep after the bite and still be devoured, and how much a devouring mends the caster. */
    public static final float  DEVOURS_UNDER = 0.25F;
    public static final float  DEVOUR_HEAL   = 8;
    private static final float DEVOUR_BLOW   = 1000;

    private DevouringBiteLitany()
    {
    }

    @Override
    public int cost(Level level)
    {
        return COST;
    }

    @Override
    public int demand()
    {
        return COST;
    }

    @Override
    public int cooldown()
    {
        return COOLDOWN;
    }

    @Override
    public Rune example()
    {
        return ARRANGEMENT;
    }

    private static @Nullable LivingEntity prey(ServerLevel level, Player caster)
    {
        var creature = BossLitanies.sight(level, caster, REACH).creature();
        return creature == null || !creature.isAlive() ? null : creature;
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        // Refused before it is paid for when the rune could never reach what it would bite
        var act = BossLitanies.act(level, caster, caster.getUsedItemHand());
        var target = prey(level, caster);
        return target == null || act != null && !act.reaches(target) ? "no_prey" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var target = prey(level, caster);
        if (act == null || target == null)
            return;
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 0.8F, 0.6F);
        DevouringMaw.open(level, caster, target, prey -> bite(level, act, caster, prey));
    }

    /**
     * The jaws shut: the bite lands, and if it leaves too little behind the creature is gone. Tells whether it was devoured.
     */
    static boolean bite(ServerLevel level, RuneAct act, Player caster, LivingEntity prey)
    {
        if (!act.reaches(prey) || caster.distanceToSqr(prey) > (REACH + 3) * (REACH + 3))
            return false;
        level.playSound(null, prey.getX(), prey.getY(), prey.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, 0.5F);
        float lost = act.hurt(prey, caster, DAMAGE);
        act.devoured(lost);
        if (lost <= 0 || !prey.isAlive() || !devourable(prey))
            return false;
        float before = prey.getHealth();
        // Enough to see it through any armour, and past the grace the bite just left it
        prey.hurtServer(level, level.damageSources().indirectMagic(caster, caster), before * 10 + DEVOUR_BLOW);
        if (prey.isAlive())
            return false;
        act.heal(caster, Math.min(DEVOUR_HEAL, before + lost));
        swallow(level, caster, prey);
        return true;
    }

    /** What the bite may devour: what it left under a quarter of its health, never a boss nor a player. */
    static boolean devourable(LivingEntity prey)
    {
        return !(prey instanceof Player) && !RuneAct.boss(prey) && prey.getHealth() < prey.getMaxHealth() * DEVOURS_UNDER;
    }

    /**
     * Takes the body inside the shut jaws at once, rather than leaving it to topple. Its death already dropped its loot and experience.
     */
    private static void swallow(ServerLevel level, Player caster, LivingEntity prey)
    {
        var center = prey.getBoundingBox().getCenter();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState()), center.x, center.y, center.z,
                24, prey.getBbWidth() * 0.4, prey.getBbHeight() * 0.3, prey.getBbWidth() * 0.4, 0.1);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1, 0.6F);
        prey.discard();
    }
}
