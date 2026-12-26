package net.voxelindustry.voidheart.common.content.kleinstar;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.LitanyCast;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * The Klein Star as a litany: Contravoid and a Burst, tempered Deep so it reaches and steers and Still so it grows on the staff before it flies. Cast, a star
 * grows on the end of the staff, is aimed by its caster's gaze and bursts where it lands, burning Contravoid. Only a Rune Staff or an
 * Assault Staff holding the arrangement casts it, and only for a holder who knows the litany and bears its weight.
 */
public final class KleinStarLitany implements LitanyCast
{
    public static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "klein_star");

    public static final KleinStarLitany INSTANCE = new KleinStarLitany();

    // As the litany is first shown, on a Greater slate: Deep reaching off the Contravoid, the Burst under it and Still against the Burst
    //   C D D D D
    //   C C C . .
    //   . . B . S
    //   . B B B S
    //   . . B . S
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(CONTRAVOID, 0, 0, 0),
            new Placement(DEEP, 1, 0, 0),
            new Placement(BURST, 1, 2, 0),
            new Placement(STILL, 4, 2, 1)));

    private KleinStarLitany()
    {
    }

    public static void register()
    {
        Litanies.cast(ID, INSTANCE);
        // Klein Stars from older saves load as empty Rune Staves rather than being dropped
        BuiltInRegistries.ITEM.addAlias(ID, Identifier.fromNamespaceAndPath(MODID, "rune_staff"));
    }

    /**
     * Contravoid each star burns, as the server of this level has it.
     */
    @Override
    public int cost(Level level)
    {
        return KleinStarSettings.cost(level);
    }

    @Override
    public int demand()
    {
        return KleinStarSettings.shownCost();
    }

    @Override
    public Rune example()
    {
        return ARRANGEMENT;
    }

    @Override
    public int cooldown()
    {
        return Math.round(VoidHeartConfig.get().kleinStarCooldownSeconds * 20);
    }

    /**
     * Calls a star onto the end of the staff in that hand, or the muzzle of the Assault Staff casting it.
     */
    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        boolean right = (hand == InteractionHand.MAIN_HAND) == (caster.getMainArm() == HumanoidArm.RIGHT);
        var star = new KleinStar(level, caster, right, AssaultStaff.firing(caster) != null);
        level.addFreshEntity(star);
        level.playSound(null, star.getX(), star.getY(), star.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5F, 1.8F);
        if (caster instanceof ServerPlayer player)
            Milestone.KLEIN_STAR.reach(player);
    }

    /**
     * Whether a stack would call a star for its holder at this cost: a Rune Staff whose rune answers them as this litany, charged enough. Cooldowns are left to
     * the caller.
     */
    public static boolean calls(Player holder, ItemStack stack, int cost)
    {
        if (!(stack.getItem() instanceof RuneStaffItem))
            return false;
        var rune = RuneHolders.rune(stack);
        if (rune == null)
            return false;
        var answer = Litanies.answering(holder, rune, RuneCarrier.STAFF);
        return answer != null && answer.cast() == INSTANCE && RuneHolders.charge(stack) >= cost;
    }
}
