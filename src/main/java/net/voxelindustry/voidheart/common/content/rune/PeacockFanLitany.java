package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.common.content.geode.PeacockGem;
import net.voxelindustry.voidheart.common.content.geode.PeacockTrain;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Peacock's Fan: Contravoid as a Bolt, Clear and Searing. Up to seven crystal shards leave the caster's pack and fly in a fan where they look, as the
 * Peacock's gems do, passing them and their allies by. Each stings as its habit would.
 */
public final class PeacockFanLitany implements LitanyCast
{
    public static final PeacockFanLitany INSTANCE = new PeacockFanLitany();

    // The Bolt beside the Contravoid, Clear off the Bolt's end and Searing under the Contravoid
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(CONTRAVOID, 0, 0, 0),
            new Placement(BOLT, 2, 0, 0),
            new Placement(CLEAR, 3, 1, 2),
            new Placement(SEARING, 0, 2, 0)));

    public static final int   COST     = 80;
    public static final int   COOLDOWN = 60;
    public static final int   SHARDS   = 7;
    // Halved as the shards stopped swallowing each other: all seven on one creature still land about seven times a single shard
    public static final float DAMAGE   = 2.5F;
    /** The stings: how long Searing burns, Still slows and Fouled withers, and how much charge Wrung drinks back for each point of harm. */
    public static final float BURNS    = 3;
    public static final int   SLOWS    = 60;
    public static final int   WITHERS  = 80;
    public static final int   DRINKS   = 2;
    /** How much faster Clear flies, and how many foes Deep runs on through. */
    public static final double CLEAR_SPEED = 2;
    public static final int    DEEP_RUNS   = 1;

    private PeacockFanLitany()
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

    private static @Nullable GeodeCrystal crystal(ItemStack stack)
    {
        if (stack.is(VoidHeartItems.AZURIUM_SHARD))
            return GeodeCrystal.AZURIUM;
        if (stack.is(VoidHeartItems.RUBRUM_SHARD))
            return GeodeCrystal.RUBRUM;
        return null;
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        var inventory = caster.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            if (crystal(inventory.getItem(slot)) != null)
                return null;
        }
        return "shardless";
    }

    private record Shard(GeodeCrystal crystal, CrystalHabit habit)
    {
    }

    /** Takes up to seven shards from the pack, one at a time from the first stacks found, keeping each one's habit. */
    private static List<Shard> take(Player caster)
    {
        var taken = new ArrayList<Shard>();
        var inventory = caster.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && taken.size() < SHARDS; slot++)
        {
            var stack = inventory.getItem(slot);
            var crystal = crystal(stack);
            if (crystal == null)
                continue;
            var habit = CrystalBundles.habitOf(stack);
            // In creative the stack stays whole, so it gives as many as it holds
            int left = stack.getCount();
            while (left-- > 0 && taken.size() < SHARDS)
            {
                taken.add(new Shard(crystal, habit));
                if (!caster.getAbilities().instabuild)
                    stack.shrink(1);
            }
        }
        return taken;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        if (act == null)
            return;
        var shards = take(caster);
        if (shards.isEmpty())
            return;
        var from = caster.getEyePosition().add(0, -0.2, 0);
        var toward = caster.getLookAngle();
        // Fanned across the view, about its own up, so it spreads looking straight up or down as it does looking ahead
        var up = Vec3.directionFromRotation(caster.getXRot() - 90, caster.getYRot());
        var across = up.cross(toward);
        var offsets = PeacockTrain.volleyYaws(shards.size());
        for (int i = 0; i < shards.size(); i++)
        {
            var shard = shards.get(i);
            double turn = Math.toRadians(offsets[i]);
            var direction = toward.scale(Math.cos(turn)).subtract(across.scale(Math.sin(turn))).normalize();
            double speed = PeacockTrain.GEM_SPEED * (shard.habit() == CrystalHabit.CLEAR ? CLEAR_SPEED : 1);
            level.addFreshEntity(new PeacockGem(level, caster, from.add(direction.scale(0.6)), direction, shard.crystal(), speed, new Sting(act, shard.habit())));
        }
        caster.playSound(VoidHeartSounds.PEACOCK_VOLLEY, 1.2F, 1.1F);
    }

    /** One shard's sting, by its habit. */
    private static final class Sting implements PeacockGem.Sting
    {
        private final RuneAct      act;
        private final CrystalHabit habit;
        private int                runs;

        Sting(RuneAct act, CrystalHabit habit)
        {
            this.act = act;
            this.habit = habit;
            runs = habit == CrystalHabit.DEEP ? DEEP_RUNS : 0;
        }

        @Override
        public boolean strikes(LivingEntity entity)
        {
            return !act.allied(entity) && act.reaches(entity);
        }

        @Override
        public boolean struck(ServerLevel level, PeacockGem gem, LivingEntity entity)
        {
            // Each shard is its own wound: one landing just after another on the same creature isn't swallowed by its hurt cooldown
            float[] dealt = new float[1];
            RuneAct.followingBlow(entity, () -> dealt[0] = act.hurt(entity, gem, DAMAGE));
            float lost = dealt[0];
            switch (habit)
            {
                case SEARING -> act.ignite(entity, BURNS);
                case STILL -> act.afflict(entity, new MobEffectInstance(MobEffects.SLOWNESS, SLOWS, 1));
                case WRUNG -> act.pourBack(Math.round(lost * DRINKS));
                case SCOURED -> act.strip(entity);
                case FOULED -> act.afflict(entity, new MobEffectInstance(MobEffects.WITHER, WITHERS, 0));
                default ->
                {
                }
            }
            return runs-- > 0;
        }
    }
}
