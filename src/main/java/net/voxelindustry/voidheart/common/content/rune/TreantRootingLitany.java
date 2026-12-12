package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Treant's Rooting: Offering as a Ward, Still and Deep. Its caster takes root where they stand: roots spread on the ground under them, they mend, nothing
 * knocks them back, and the roots snare the foes that come near. It holds until they step off it or its time runs out.
 */
public final class TreantRootingLitany implements LitanyCast
{
    public static final TreantRootingLitany INSTANCE = new TreantRootingLitany();

    // Deep beside the Offering, the Ward under them and Still down the Ward's arm
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(OFFERING, 1, 0, 0),
            new Placement(WARD, 2, 1, 1),
            new Placement(STILL, 2, 4, 0),
            new Placement(DEEP, 0, 0, 1)));

    public static final int    COST       = 120;
    public static final int    COOLDOWN   = 200;
    /** How long it holds at most, and how far its caster may sway off the spot before it lets go. */
    public static final int    HOLDS      = 300;
    public static final double SWAY       = 0.25;
    /** What it mends every so many ticks. */
    public static final float  MENDS      = 1.5F;
    public static final int    MEND_EVERY = 20;
    /** How far its roots reach for foes, how often, and how long they hold one each time. */
    public static final double SNARE_REACH = 3;
    public static final int    SNARE_EVERY = 10;
    public static final int    SNARE_TICKS = 20;

    private static final Identifier ROOTED = Identifier.fromNamespaceAndPath(MODID, "treant_rooting");
    /** Who stands rooted, and the work that keeps them so. */
    private static final Map<UUID, Rooting> ROOTINGS = new HashMap<>();

    private TreantRootingLitany()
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

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return caster.onGround() ? null : "unrooted";
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        if (act == null || !caster.onGround())
            return;
        var before = ROOTINGS.remove(caster.getUUID());
        if (before != null)
            before.end();
        var rooting = new Rooting(level, act, caster);
        ROOTINGS.put(caster.getUUID(), rooting);
        LitanyWorks.start(rooting);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.ROOTED_DIRT_PLACE, SoundSource.PLAYERS, 1, 0.7F);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    /** Lets every rooting go with the server, as {@link LitanyWorks} drops their works, so none holds a stopped world. */
    static void forgetAll()
    {
        ROOTINGS.clear();
    }

    /** Whether the player stands rooted. */
    public static boolean rooted(Player player)
    {
        return ROOTINGS.containsKey(player.getUUID());
    }

    private static final class Rooting implements LitanyWorks.Work
    {
        private final ServerLevel level;
        private final RuneAct     act;
        private final Player      caster;
        private final Vec3        spot;
        private final RootSpread  roots;
        private int               age;
        private boolean           ended;

        Rooting(ServerLevel level, RuneAct act, Player caster)
        {
            this.level = level;
            this.act = act;
            this.caster = caster;
            spot = caster.position();
            roots = RootSpread.spread(level, spot.x, spot.y, spot.z);
            var resistance = caster.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (resistance != null)
            {
                resistance.removeModifier(ROOTED);
                resistance.addTransientModifier(new AttributeModifier(ROOTED, 1, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        @Override
        public boolean tick()
        {
            if (ended)
                return false;
            age++;
            double dx = caster.getX() - spot.x, dy = caster.getY() - spot.y, dz = caster.getZ() - spot.z;
            if (age > HOLDS || !caster.isAlive() || caster.isRemoved() || caster.level() != level || dx * dx + dy * dy + dz * dz > SWAY * SWAY)
            {
                ROOTINGS.remove(caster.getUUID(), this);
                end();
                return false;
            }
            if (age % MEND_EVERY == 0)
                act.heal(caster, MENDS);
            if (age % SNARE_EVERY == 0)
                snare();
            return true;
        }

        private void snare()
        {
            var bark = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState());
            for (var foe : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SNARE_REACH, 1, SNARE_REACH),
                    entity -> act.foe(entity) && entity.distanceToSqr(caster) <= SNARE_REACH * SNARE_REACH))
            {
                act.hold(foe, RuneContent.PINNED, SNARE_TICKS);
                // Roots running out along the ground to its feet
                var from = caster.position();
                var to = foe.position();
                int steps = (int) Math.ceil(from.distanceTo(to) * 3);
                for (int i = 1; i <= steps; i++)
                {
                    var at = from.lerp(to, i / (double) steps);
                    level.sendParticles(bark, at.x, at.y + 0.05, at.z, 1, 0.05, 0, 0.05, 0);
                }
                level.sendParticles(bark, to.x, to.y + 0.2, to.z, 8, foe.getBbWidth() * 0.4, 0.2, foe.getBbWidth() * 0.4, 0);
            }
        }

        void end()
        {
            if (ended)
                return;
            ended = true;
            roots.wither();
            var resistance = caster.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (resistance != null)
                resistance.removeModifier(ROOTED);
            level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 0.8F, 0.8F);
        }
    }
}
