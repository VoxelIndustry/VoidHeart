package net.voxelindustry.voidheart.api.rune;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Runes on items, from {@link net.voxelindustry.voidheart.api.VoidHeartApi#runes()}.
 */
@ApiStatus.NonExtendable
public interface RuneAccess
{
    /** The carrier the item is, VoidHeart's or an addon's, if a slate can be set into it. */
    Optional<Identifier> carrierOf(ItemStack stack);

    /** Whether a rune that reads on its carrier is set in the item. */
    boolean hasRune(ItemStack stack);

    /** The trigger the item's rune answers on, its own or its carrier's default, if it has a rune that reads. */
    Optional<Identifier> triggerOf(ItemStack stack);

    /** Whether a player knows a litany, taught by a research they finished, so that a staff of its arrangement answers as it for them. */
    boolean knowsLitany(Player player, Identifier litany);

    /**
     * Whether a Graven Mark in the creature's flesh answers as this graven litany: a player's own mark, a tamed creature's that its owner bears, or one in
     * an abomination's hide that its maker bears. Whoever bears it must know the litany, be online and still bear every mark they hold. Only the server
     * knows; on a client it is always false.
     */
    boolean carriesLitany(LivingEntity creature, Identifier litany);

    /** How much of its element the item holds now. */
    int charge(ItemStack stack);

    /** How much of its element the item holds at most. */
    int capacity(ItemStack stack);

    /**
     * Sets off the rune in an item of an addon's carrier on an addon's trigger, exactly as VoidHeart's hooks set off a weapon's or an armor piece's: the rune
     * must read on the carrier and answer on {@code trigger}, its holder must bear its weight, and the answer is paid from the item's charge, unless its
     * carrier holds none. Then it goes as its form carries it: a Touch lands on {@code foe} only within reach, a Bolt, Beam or Chain goes to {@code foe}, and a
     * Burst or Ward spreads around the holder; an Offering answers the ally most in need instead. What it lands answers no other rune.
     * <p>
     * It keeps no rest of its own: an addon setting it off on something frequent keeps its own.
     *
     * @param foe what it answers, or null for a rune that spreads around its holder
     * @return whether it answered, and was paid for
     * @throws IllegalArgumentException when {@code trigger} is one of VoidHeart's own, which only VoidHeart sets off
     */
    boolean fire(ServerPlayer holder, ItemStack stack, Identifier trigger, @Nullable LivingEntity foe);
}
