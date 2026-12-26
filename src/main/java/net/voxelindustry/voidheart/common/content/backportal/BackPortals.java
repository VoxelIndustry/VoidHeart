package net.voxelindustry.voidheart.common.content.backportal;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the Emergency Back Portal does. A death, one no second heart, totem or reincarnation turned aside since those never reach the death's drops, sets
 * every back portal its player carried aside before anything drops: one unbound is spent and comes back bound to where they fell, and the rest come back
 * as they were, bound ones included, so each death before the last is fetched spends one more and binds one more. A bound portal used opens over
 * {@link BackPortalRules#OPENING_TICKS} and takes its user back to the spot, or to safe ground near it, steadied there as a lesser totem would.
 */
public final class BackPortals
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "emergency_back_portal");

    /**
     * The portals a death set aside, given back once the player stands again. Kept on the dead player and read from it at respawn, never copied across:
     * Fabric copies attachments in a respawn listener of its own, which may run before or after this one.
     */
    public static final AttachmentType<List<ItemStack>> KEPT = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "back_portals_kept"),
            builder -> builder.persistent(ItemStack.OPTIONAL_CODEC.listOf()));

    /** The portals opening, by who used them. Never saved: one left half open closes. */
    private static final Map<UUID, Opening> OPENING = new HashMap<>();

    private record Opening(BackPortalMark mark, long start)
    {
    }

    private BackPortals()
    {
    }

    public static void register()
    {
        ServerPlayerEvents.AFTER_RESPAWN.register(BackPortals::restore);
        ServerTickEvents.END_SERVER_TICK.register(BackPortals::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> OPENING.remove(entity.getUUID()));
        ServerPlayerEvents.LEAVE.register(player -> OPENING.remove(player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> OPENING.clear());
    }

    public static @Nullable BackPortalMark mark(ItemStack stack)
    {
        return stack.is(BackPortalContent.EMERGENCY_BACK_PORTAL) ? stack.get(VoidHeartDataComponents.BACK_PORTAL_MARK) : null;
    }

    public static ItemStack bound(BackPortalMark mark)
    {
        var stack = new ItemStack(BackPortalContent.EMERGENCY_BACK_PORTAL);
        stack.set(VoidHeartDataComponents.BACK_PORTAL_MARK, mark);
        return stack;
    }

    /** Called as a death takes its player's things, before anything drops. One cursed to vanish vanishes as it would have. */
    public static void stow(Player player)
    {
        var inventory = player.getInventory();
        int unbound = 0;
        var kept = new ArrayList<ItemStack>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (!stack.is(BackPortalContent.EMERGENCY_BACK_PORTAL) || EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP))
                continue;
            if (mark(stack) == null)
                unbound += stack.getCount();
            else
                kept.add(stack.copy());
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        var after = BackPortalRules.Kept.after(unbound);
        if (!after.binds() && kept.isEmpty())
            return;
        for (int left = after.kept(); left > 0; left -= BackPortalRules.STACK_SIZE)
            kept.add(new ItemStack(BackPortalContent.EMERGENCY_BACK_PORTAL, Math.min(left, BackPortalRules.STACK_SIZE)));
        if (after.binds())
            kept.add(bound(markHere(player)));
        player.setAttached(KEPT, List.copyOf(kept));
    }

    private static BackPortalMark markHere(Player player)
    {
        var death = player.position();
        boolean belowWorld = death.y < player.level().getMinY();
        var lastSafe = Optional.ofNullable(SecondHeart.lastSafe(player))
                .filter(safe -> BackPortalRules.nearEnough(safe.x - death.x, safe.y - death.y, safe.z - death.z, belowWorld));
        return new BackPortalMark(player.level().dimension(), death, lastSafe);
    }

    /** Gives back what a death set aside, in the pack, or at the player's feet where it is full. */
    public static void restore(ServerPlayer dead, ServerPlayer player, boolean alive)
    {
        var kept = dead.getAttached(KEPT);
        dead.removeAttached(KEPT);
        if (kept == null)
            return;
        boolean bound = false;
        for (var stack : kept)
        {
            if (stack.isEmpty())
                continue;
            bound |= mark(stack) != null;
            // A partial add still answers true, so drop whatever is left rather than trusting it
            var copy = stack.copy();
            player.getInventory().add(copy);
            if (!copy.isEmpty())
                player.spawnAtLocation(player.level(), copy);
        }
        if (bound)
            player.sendSystemMessage(Component.translatable(MODID + ".emergency_back_portal.kept"));
    }

    /** Starts the portal opening, or closes it again if it is already opening. */
    public static void open(ServerPlayer player, BackPortalMark mark)
    {
        var level = player.level();
        var current = OPENING.get(player.getUUID());
        if (current != null && current.mark().equals(mark))
        {
            OPENING.remove(player.getUUID());
            player.sendOverlayMessage(Component.translatable(MODID + ".emergency_back_portal.closed"));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
            return;
        }
        if (level.getServer().getLevel(mark.dimension()) == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".emergency_back_portal.lost"));
            return;
        }
        OPENING.put(player.getUUID(), new Opening(mark, level.getServer().getTickCount()));
        player.sendOverlayMessage(Component.translatable(MODID + ".emergency_back_portal.opening"));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.5F, 1.2F);
    }

    /** Whether the player has a portal opening, for tests. */
    public static boolean opening(Player player)
    {
        return OPENING.containsKey(player.getUUID());
    }

    private static void tick(MinecraftServer server)
    {
        if (OPENING.isEmpty())
            return;
        long now = server.getTickCount();
        var iterator = OPENING.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            var player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || !player.isAlive())
            {
                iterator.remove();
                continue;
            }
            var opening = entry.getValue();
            int elapsed = (int) (now - opening.start());
            if (elapsed < BackPortalRules.OPENING_TICKS)
            {
                swirl(player, BackPortalRules.opening(elapsed));
                continue;
            }
            iterator.remove();
            pass(player, opening.mark());
        }
    }

    /** The way back gathering round its user, thicker as it opens. */
    private static void swirl(ServerPlayer player, float opening)
    {
        var level = player.level();
        int count = 2 + Math.round(opening * 10);
        level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(), count, 0.4, 0.8, 0.4, 0.6 + opening);
        if (opening > 0.6F)
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 0.1, player.getZ(), count / 3, 0.5, 0.05, 0.5, 0.02);
    }

    /** Spends a portal bound to this mark from the player's pack and takes them through it. */
    private static void pass(ServerPlayer player, BackPortalMark mark)
    {
        var level = player.level().getServer().getLevel(mark.dimension());
        if (level == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".emergency_back_portal.lost"));
            return;
        }
        if (!spend(player, mark))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".emergency_back_portal.closed"));
            return;
        }
        var from = player.position();
        player.level().sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1, from.z, 60, 0.3, 0.8, 0.3, 0.2);
        player.level().playSound(null, from.x, from.y, from.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 0.8F);

        var spot = landing(player, level, mark);
        player.stopRiding();
        player.teleport(new TeleportTransition(level, spot, Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 1, spot.z, 60, 0.3, 0.8, 0.3, 0.2);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1.1F);
        steady(player, level, spot);
        Milestone.BACK_PORTAL.reach(player);
    }

    /** A lesser totem's mending on arrival, so whatever killed them there doesn't at once again. Unlike a totem, it clears nothing. */
    private static void steady(ServerPlayer player, ServerLevel level, Vec3 spot)
    {
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, BackPortalRules.REGENERATION_TICKS, 0));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, BackPortalRules.ABSORPTION_TICKS, 0));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, BackPortalRules.FIRE_RESISTANCE_TICKS, 0));
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, spot.x, spot.y + 1, spot.z, 25, 0.4, 0.6, 0.4, 0.3);
    }

    /** Where the portal sets its user down: as a second heart would reform them at the death spot. */
    public static Vec3 landing(ServerPlayer player, ServerLevel level, BackPortalMark mark)
    {
        return SecondHeart.safeSpot(player, level, mark.death(), mark.lastSafe().orElse(null));
    }

    private static boolean spend(ServerPlayer player, BackPortalMark mark)
    {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (mark.equals(mark(stack)))
            {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}
