package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.armor.ArmorDrain;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Void Armor's runes, each on a slate set in a Rune Mount in the frame's core. A Cast mount lets its rune go on its key after the racks', aimed where the
 * wearer looks as a staff casts; a Wound mount answers a creature that hurts the wearer, as an armor piece does. Each answer is paid in void energy from the
 * frame's battery, {@value net.voxelindustry.voidheart.common.content.armor.ArmorBalance#RUNE_DRAIN_PER_CHARGE} for each point of essence a staff would
 * spend, so every rune is sortie time given up. An Offering is still paid in experience, and a Void rune still answers only where the void reaches.
 * <p>
 * Only a frame fully on answers, and it cuts its runes with the arc as it runs low. A rune heavier than its wearer bears doesn't answer them. Each mount
 * rests after answering: a Cast as long as a staff would, a Wound as long as an armor piece.
 */
public final class FrameRunes
{
    /** When each wearer's mounts may answer again. */
    private static final Map<UUID, Map<Placement, Long>> READY_AT = new HashMap<>();

    private FrameRunes()
    {
    }

    /**
     * Lets a Cast mount's rune go, if the frame is on and can pay for it and the mount has rested.
     *
     * @return whether it was cast
     */
    public static boolean cast(ServerPlayer player, Placement mount)
    {
        var rune = mount.rune();
        if (rune == null || rune.single(GlyphRole.TRIGGER).orElse(null) != Glyph.CAST || !on(player))
            return false;
        var level = player.level();
        if (!ArmorWear.stage(player).keeps(ArmorModule.RUNE_MOUNT))
            return refuse(player, "void_armor.rune.cut");
        long now = level.getGameTime();
        if (now < readyAt(player, mount))
            return false;
        var cast = RuneEffects.resolve(rune, RuneCarrier.VOID_ARMOR);
        if (cast == null)
            return refuse(player, "rune_staff.silent");
        var refusal = pay(player, rune, cast.element());
        if (refusal != null)
            return refuse(player, refusal);
        rest(player, mount, now + RuneBalance.cooldown(rune));
        RuneCasting.cast(level, player, ArmorModuleItem.stackOf(mount), cast);
        return true;
    }

    /**
     * Answers a creature that hurt the wearer with every Wound mount that has rested.
     */
    static void wound(ServerLevel level, ServerPlayer wearer, LivingEntity attacker)
    {
        if (!on(wearer))
            return;
        var grids = ArmorWear.worn(wearer).frame().getOrDefault(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY);
        long now = level.getGameTime();
        for (var mount : grids.mounts())
        {
            var rune = mount.rune();
            if (rune.single(GlyphRole.TRIGGER).orElse(null) != Glyph.WOUND || now < readyAt(wearer, mount))
                continue;
            // An earlier mount's answer may have drawn the frame low enough to cut them
            if (!ArmorWear.stage(wearer).keeps(ArmorModule.RUNE_MOUNT))
                return;
            var cast = RuneEffects.resolve(rune, RuneCarrier.VOID_ARMOR);
            if (cast == null)
                continue;
            if (!GearRunes.answerFoe(level, wearer, ArmorModuleItem.stackOf(mount), cast, attacker, () -> pay(wearer, rune, cast.element()) == null))
                continue;
            int rest = GearTriggers.rest(Glyph.WOUND);
            // A Searing rune lets go all at once and rests the longer for it, as on any armor
            rest(wearer, mount, now + (rune.has(Glyph.SEARING) ? Math.round(rest * RuneBalance.SEARING_REST) : rest));
        }
    }

    private static boolean on(ServerPlayer player)
    {
        var worn = ArmorWear.worn(player);
        return worn != null && worn.phase() == WornArmor.Phase.WORN;
    }

    /**
     * Takes the answer's price from the frame, or for an Offering from the wearer's experience, and the corruption a Fouled rune asks.
     *
     * @return null once paid, else the key of what the wearer is told, empty when they were already told
     */
    private static @Nullable String pay(ServerPlayer wearer, Rune rune, Glyph element)
    {
        if (!GearRunes.bears(wearer, rune))
            return "";
        int cost = RuneBalance.castCost(rune);
        if (element == Glyph.VOID && !RunePayment.voidReaches(wearer.level(), wearer.blockPosition()))
            return "rune_staff.unfolded";
        if (element == Glyph.OFFERING)
            return RunePayment.pay(wearer, ItemStack.EMPTY, rune, element, cost) ? null : "rune_staff.ungiven";
        long drain = ArmorDrain.runeCost(cost);
        if (!wearer.hasInfiniteMaterials())
        {
            if (ArmorWear.charge(wearer) < drain)
                return "void_armor.rune.spent";
            ArmorWear.draw(wearer, drain);
        }
        RunePayment.foul(wearer, rune);
        return null;
    }

    private static boolean refuse(ServerPlayer player, String key)
    {
        if (!key.isEmpty())
            player.sendOverlayMessage(Component.translatable(MODID + "." + key));
        player.level().playSound(null, player.getX(), player.getY() + 1.5, player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.6F);
        return false;
    }

    private static long readyAt(ServerPlayer player, Placement mount)
    {
        var ready = READY_AT.get(player.getUUID());
        return ready == null ? Long.MIN_VALUE : ready.getOrDefault(mount, Long.MIN_VALUE);
    }

    private static void rest(ServerPlayer player, Placement mount, long until)
    {
        READY_AT.computeIfAbsent(player.getUUID(), uuid -> new HashMap<>()).put(mount, until);
    }

    static void onLeave(ServerPlayer player)
    {
        READY_AT.remove(player.getUUID());
    }

    static void clear()
    {
        READY_AT.clear();
    }
}
