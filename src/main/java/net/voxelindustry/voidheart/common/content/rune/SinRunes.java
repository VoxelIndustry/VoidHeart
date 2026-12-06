package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sin.GreedDebts;
import net.voxelindustry.voidheart.common.content.sin.RuneTemperament;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.sin.SinBalance;
import net.voxelindustry.voidheart.common.content.sin.SinCombat;
import net.voxelindustry.voidheart.common.content.sin.SinProficiencies;
import net.voxelindustry.voidheart.common.content.sin.SinTemperament;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The game side of a sin colouring the rune on its weapon, at the proficiency of whoever wields it, as the blade itself fights. Pride strengthens each answer
 * in a row while its wielder is unhurt and, once devoted, falters after a blow, and folds longer with Void; Wrath answers harder the lower their health, and
 * burns longer with Fiery; Gluttony feeds an empty rune from their hunger, and with Suffering feeds them from the harm it does; Sloth refills a rune while
 * they stand still and costs more while they sprint, and holds longer with Stillness; Greed lets an empty rune answer on credit, repaid in weakness, and
 * with Contravoid hands them what it strips. Each answer teaches the sin as a hit would.
 */
public final class SinRunes
{
    private static final Map<UUID, Wielder> WIELDERS = new HashMap<>();

    private SinRunes()
    {
    }

    private static final class Wielder
    {
        int  prideStreak;
        long falterUntil = Long.MIN_VALUE;
        long creditReady = Long.MIN_VALUE;
        @Nullable Vec3 lastPosition;
        int  stillTicks;
    }

    /**
     * What a weapon's sin makes of one answer: how it is coloured and what it costs from the weapon's charge.
     */
    public record Answer(@Nullable Sin sin, float devotion, RuneColour colour, int cost)
    {
    }

    private static Wielder wielder(ServerPlayer player)
    {
        return WIELDERS.computeIfAbsent(player.getUUID(), uuid -> new Wielder());
    }

    private static long now(ServerPlayer player)
    {
        return player.level().getGameTime();
    }

    /**
     * How the weapon's sin colours this answer, or null while a pride rune falters after its wielder was struck.
     */
    public static @Nullable Answer prepare(ServerPlayer player, ItemStack weapon, Rune rune, RuneEffects.Cast cast)
    {
        int cost = RuneBalance.castCost(rune);
        var sin = SinProficiencies.combatSinOf(weapon);
        if (sin == null)
            return new Answer(null, 0, RuneColour.PLAIN, cost);
        var devotion = SinProficiencies.devotion(player, sin);
        // Hunger is kindred where Suffering, the ley element it doubles, would be
        boolean kindred = RuneTemperament.kindred(sin) == cast.element().ley();
        var wielder = wielder(player);
        return switch (sin)
        {
            case PRIDE -> now(player) < wielder.falterUntil ? null
                          : new Answer(sin, devotion, new RuneColour(RuneTemperament.prideStrength(wielder.prideStreak, devotion), 1, 1)
                                  .folding(kindred ? RuneTemperament.prideKindredFold(devotion) : 1), cost);
            case WRATH -> new Answer(sin, devotion, new RuneColour(RuneTemperament.wrathStrength(player.getHealth(), player.getMaxHealth(), devotion),
                    kindred ? RuneTemperament.wrathKindredBurn(devotion) : 1, 1).mending(RuneTemperament.wrathMending(devotion)), cost);
            case SLOTH -> new Answer(sin, devotion, new RuneColour(1, 1, kindred ? RuneTemperament.slothKindredHold(devotion) : 1),
                    RuneTemperament.slothCost(cost, player.isSprinting(), devotion));
            case GLUTTONY -> new Answer(sin, devotion, kindred ? RuneColour.feeding(RuneTemperament.gluttonyKindredFeed(devotion)) : RuneColour.PLAIN, cost);
            case GREED -> new Answer(sin, devotion, kindred ? RuneColour.seizing(RuneTemperament.greedKindredSeize(devotion)) : RuneColour.PLAIN, cost);
        };
    }

    /**
     * Pays for an answer the weapon's charge can't cover, as its sin allows: Gluttony from the wielder's hunger, Greed on credit once its wait is over.
     *
     * @return whether the answer was paid
     */
    public static boolean payShort(ServerPlayer player, Answer answer)
    {
        if (answer.sin() == Sin.GLUTTONY)
        {
            var food = player.getFoodData();
            var meal = SinTemperament.gluttonyEat(food.getSaturationLevel(), food.getFoodLevel(), RuneTemperament.gluttonyFood(answer.devotion()));
            food.setSaturation(meal.saturation());
            food.setFoodLevel(meal.food());
            if (meal.healthCost() > 0)
                player.hurtServer(player.level(), player.damageSources().starve(), meal.healthCost());
            return true;
        }
        if (answer.sin() == Sin.GREED)
        {
            var wielder = wielder(player);
            long now = now(player);
            if (now < wielder.creditReady)
                return false;
            wielder.creditReady = now + RuneTemperament.greedCreditCooldown(answer.devotion());
            // Each debt waits for the weakness before it to end, so credit taken in a row is repaid in a row
            GreedDebts.owe(player, new GreedDebts.Debt(MobEffects.WEAKNESS, MobEffects.WEAKNESS, RuneTemperament.greedDebtTicks(answer.devotion()), 0));
            return true;
        }
        return false;
    }

    /**
     * The rune is paid for and about to answer: a pride streak grows. Grown before it lands, so a hurt the answer deals its own wielder breaks it again.
     */
    public static void answering(ServerPlayer player, Answer answer)
    {
        if (answer.sin() == Sin.PRIDE)
            wielder(player).prideStreak++;
    }

    /**
     * The rune answered: the sin learns from it as from a hit on the foe it answered, if it answered one.
     */
    public static void answered(ServerPlayer player, Answer answer, @Nullable LivingEntity foe)
    {
        if (answer.sin() == null)
            return;
        // A rune that spread over a place or gave to an ally answered no one foe to learn from
        if (foe != null)
            SinCombat.teachFromRune(player, answer.sin(), foe, SinBalance.RUNE_POINTS);
    }

    /**
     * The wielder was hurt: a pride streak breaks, and once devoted, a pride rune in hand falters for a while.
     */
    public static void onHurt(ServerPlayer player)
    {
        var wielder = wielder(player);
        wielder.prideStreak = 0;
        var weapon = player.getMainHandItem();
        if (SinProficiencies.combatSinOf(weapon) != Sin.PRIDE || RuneHolders.carrierOf(weapon) != RuneCarrier.WEAPON || RuneHolders.rune(weapon) == null)
            return;
        int falter = RuneTemperament.prideFalterTicks(SinProficiencies.devotion(player, Sin.PRIDE));
        if (falter > 0)
            wielder.falterUntil = now(player) + falter;
    }

    /**
     * A sloth rune in hand refills each second its wielder has stood still, on the ground.
     */
    public static void tickServer(MinecraftServer server)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            var wielder = wielder(player);
            var position = player.position();
            double moved = wielder.lastPosition == null ? 0 : position.subtract(wielder.lastPosition).horizontalDistance();
            wielder.lastPosition = position;
            var weapon = player.getMainHandItem();
            var element = RuneHolders.element(weapon);
            boolean still = player.onGround() && moved < SinBalance.SLOTH_STILL_DISTANCE;
            if (!still || element == null || RuneHolders.carrierOf(weapon) != RuneCarrier.WEAPON || SinProficiencies.combatSinOf(weapon) != Sin.SLOTH)
            {
                wielder.stillTicks = 0;
                continue;
            }
            if (++wielder.stillTicks % 20 != 0)
                continue;
            int charge = RuneHolders.charge(weapon);
            int capacity = RuneHolders.capacity(weapon);
            if (charge < capacity)
                RuneHolders.setCharge(weapon, element, charge + RuneTemperament.slothRefill(SinProficiencies.devotion(player, Sin.SLOTH)));
        }
    }

    public static void onLeave(ServerPlayer player)
    {
        WIELDERS.remove(player.getUUID());
    }

    public static void clear()
    {
        WIELDERS.clear();
    }
}
