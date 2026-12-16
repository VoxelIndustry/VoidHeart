package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialSeed;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Perennial creatures: with the Perennial research, an earth or flesh creature's maker or a mate cuts a seed of it with the sickle, paying a clot of its
 * blood's tier. Killed while a living seed of it stands, it lies fallow in its maker's roster, its place held and the whole of it kept, until the seed,
 * planted, grows a cabbage that opens on it remade. Each regrowth spends the seed; a burst for its player withers it; releasing it frees its place.
 */
public final class Perennials
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "perennial");

    private Perennials()
    {
    }

    /** Whether a body of this design can grow back: earth and flesh, never metal or an addon's form. */
    public static boolean regrows(AbominationDesign design)
    {
        var kind = design.form().kind();
        return kind == BuiltInForm.EARTH || kind == BuiltInForm.FLESH;
    }

    /** The clot a seed of a body of this blood costs: a Void Clot for the maker's own or Quickened Blood, a Gilded Clot for Ichor. */
    public static Item clotFor(BloodTier blood)
    {
        return blood == BloodTier.ICHOR ? AbominationContent.GILDED_CLOT : AbominationContent.VOID_CLOT;
    }

    /** Cuts a seed of the creature with the sickle, for its maker or a mate who knows Perennial and pays its clot. */
    public static InteractionResult cut(Player player, Abomination body)
    {
        var makerId = body.makerId();
        if (makerId == null || !body.isAlive())
            return InteractionResult.PASS;
        if (!(player.level() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        if (!Allies.allied(player, makerId) || !Knowledge.hasCompleted(level.getServer(), player.getUUID(), RESEARCH))
            return InteractionResult.PASS;
        var design = body.design();
        if (!regrows(design))
        {
            player.sendOverlayMessage(Component.translatable("voidheart.perennial.never_regrows"));
            return InteractionResult.FAIL;
        }
        var clot = clotFor(design.blood());
        if (!player.hasInfiniteMaterials())
        {
            int slot = player.getInventory().findSlotMatchingItem(new ItemStack(clot));
            if (slot < 0)
            {
                player.sendOverlayMessage(Component.translatable("voidheart.perennial.needs_clot", new ItemStack(clot).getHoverName()));
                return InteractionResult.FAIL;
            }
            player.getInventory().removeItem(slot, 1);
        }
        int number = AbominationRoster.get(level.getServer()).cutSeed(body.getUUID());
        var seed = new ItemStack(AbominationContent.PERENNIAL_SEED);
        seed.set(VoidHeartDataComponents.PERENNIAL_SEED, new PerennialSeed(makerId, body.getUUID(), design.size(), design.form(), number,
                Optional.ofNullable(body.getCustomName()).map(Component::getString)));
        seed.set(DataComponents.MAX_STACK_SIZE, 1);
        player.getInventory().placeItemBackInInventory(seed, net.minecraft.util.Prediction.SERVER_ONLY);
        level.playSound(null, body.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1, 0.7F);
        level.playSound(null, body.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.7F, 0.8F);
        return InteractionResult.SUCCESS;
    }
}
