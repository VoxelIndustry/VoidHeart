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
import net.voxelindustry.voidheart.common.content.abomination.organ.KeptPayloads;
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
        body.remember(AbominationMemoir.Moment.SEED);
        var seed = new ItemStack(AbominationContent.PERENNIAL_SEED);
        seed.set(VoidHeartDataComponents.PERENNIAL_SEED, new PerennialSeed(makerId, body.getUUID(), design, number,
                Optional.ofNullable(body.getCustomName()).map(Component::getString)));
        seed.set(DataComponents.MAX_STACK_SIZE, 1);
        player.getInventory().placeItemBackInInventory(seed, net.minecraft.util.Prediction.SERVER_ONLY);
        level.playSound(null, body.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1, 0.7F);
        level.playSound(null, body.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.7F, 0.8F);
        return InteractionResult.SUCCESS;
    }

    /** Whether the creature could climb out here now: it still lies fallow under this seed and its body has room over the cabbage. */
    public static boolean canRegrow(ServerLevel level, PerennialSeed seed, net.minecraft.core.BlockPos pos)
    {
        var roster = AbominationRoster.get(level.getServer());
        if (roster.fallowBody(seed.body()).isEmpty() || !roster.seedLives(seed.body(), seed.number()) || level.getEntity(seed.body()) != null)
            return false;
        // An upright body needs its own height
        var dimensions = roster.fallowBody(seed.body()).flatMap(whole -> whole.copyTag().read("Design", AbominationDesign.CODEC)).map(Abomination::dimensionsOf)
                .orElseGet(() -> Abomination.typeOf(seed.size()).getDimensions());
        var room = dimensions.makeBoundingBox(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        for (var at : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.util.Mth.floor(room.minX), net.minecraft.util.Mth.floor(room.minY),
                net.minecraft.util.Mth.floor(room.minZ), net.minecraft.util.Mth.floor(room.maxX - 1E-4), net.minecraft.util.Mth.floor(room.maxY - 1E-4),
                net.minecraft.util.Mth.floor(room.maxZ - 1E-4)))
        {
            if (!at.equals(pos) && !level.getBlockState(at).getCollisionShape(level, at).isEmpty())
                return false;
        }
        return true;
    }

    /**
     * Opens a ripe cabbage on the creature it grows back, at full health with its wounds gone, waiting where it stands; whether it could. It keeps its
     * design, name and stances, and loses its chime, any loan and its seed, its hide grown back unmarked. A body that would not fit stays inside.
     */
    public static boolean regrow(ServerLevel level, PerennialSeed seed, net.minecraft.core.BlockPos pos)
    {
        if (!canRegrow(level, seed, pos))
            return false;
        var roster = AbominationRoster.get(level.getServer());
        var whole = roster.fallowBody(seed.body());
        var type = Abomination.typeOf(seed.size());
        var loaded = net.minecraft.world.entity.EntityType.loadEntityRecursive(type, whole.get().copyTag(), level,
                net.minecraft.world.entity.EntitySpawnReason.BUCKET, entity ->
                {
                    entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
                    return entity;
                });
        if (!(loaded instanceof Abomination body))
            return false;
        body.setHealth(body.getMaxHealth());
        body.deathTime = 0;
        body.removeAllEffects();
        body.clearFire();
        body.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        body.setTarget(null);
        body.forgetChime();
        body.lendTo(null);
        body.setMovement(MovementStance.STAY);
        // The cabbage stays, its seed in it, until the body is surely in the world
        if (!level.addFreshEntity(body))
            return false;
        level.removeBlock(pos, false);
        roster.regrown(seed.body());
        body.remember(AbominationMemoir.Moment.REGROWN);
        if (body.makerId() != null)
        {
            AbominationLegacy.get(level.getServer()).forget(body.makerId(), seed.body());
            KeptPayloads.refreshLegacy(level.getServer(), body.makerId());
        }
        body.settle(level);
        level.playSound(null, pos, SoundEvents.CHORUS_FLOWER_GROW, SoundSource.BLOCKS, 1, 0.6F);
        level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1, 0.6F);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                        AbominationContent.PERENNIAL_CABBAGE.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.5, 0.4, 0.5, 0.1);
        return true;
    }
}
