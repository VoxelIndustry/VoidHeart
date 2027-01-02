package net.voxelindustry.voidheart.common.content.armor;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls;
import net.voxelindustry.voidheart.common.content.mob.DiverHold;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenHold;
import net.voxelindustry.voidheart.common.content.trawler.visitation.UsherSeats;

import java.util.List;

/**
 * A player out of any frame rides the left shoulder of a covenant mate wearing the Void Armor, climbing up by a use with an empty hand and down by sneaking.
 * The right shoulder is left to the cannon an Assault Staff raises. The frame's legs take falls for both, and the rider is set down once the frame opens, its
 * wearer falls, the two part from their covenant, or a ceiling comes too low for them.
 */
public final class ShoulderRide
{
    /** How far the shoulder's middle lies from the wearer's, in blocks. */
    private static final double SIDE = 0.74;
    /** How far under the top of the wearer's box the shoulder lies, standing or crouched. */
    private static final double UNDER_TOP = 0.5;
    /** Room left between the wearer and a rider set down beside them. */
    private static final double BESIDE = 0.1;

    private ShoulderRide()
    {
    }

    static void register()
    {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> entity instanceof Player carrier ? climb(player, level, hand, carrier) : InteractionResult.PASS);
        // A sword sweeping at a foe beside the wearer would catch whoever is on their shoulder every time
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof Player rider && rider.getVehicle() instanceof Player carrier && source.getDirectEntity() == carrier));
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            for (var player : List.copyOf(level.players()))
                // Asked after the level moved them and before their connection ticks them, so a low ceiling never gets to hurt them
                if (player.getVehicle() instanceof Player carrier && (!carries(carrier) || !Allies.allied(player, carrier.getUUID()) || player.isInWall()))
                    player.stopRiding();
        });
    }

    private static InteractionResult climb(Player player, Level level, InteractionHand hand, Player carrier)
    {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || player.isSecondaryUseActive() || player.isSpectator()
            || player.isPassenger() || ArmorWear.wearing(player) || !carries(carrier) || carrier.isVehicle()
            || held(player) || !Allies.allied(player, carrier.getUUID()))
            return InteractionResult.PASS;
        if (!level.isClientSide())
            player.startRiding(carrier);
        return InteractionResult.SUCCESS;
    }

    /** Whether something has hold of the player, which being carried off would tear them out of. */
    public static boolean held(Player player)
    {
        return UsherSeats.isSeated(player) || HandmaidenHold.isHeld(player) || DiverHold.isHeld(player) || WrithingWalls.isHeld(player);
    }

    /** Whether the player's frame is closed around them, so its shoulder can be ridden. */
    public static boolean carries(Player player)
    {
        var worn = ArmorWear.worn(player);
        return worn != null && worn.phase() == WornArmor.Phase.WORN && player.isAlive() && !player.isSpectator();
    }

    /** Where a rider sits, from the wearer's feet. */
    public static Vec3 seat(Player carrier, double height)
    {
        return left(carrier).scale(SIDE).add(0, height - UNDER_TOP, 0);
    }

    private static Vec3 left(Player carrier)
    {
        return Vec3.directionFromRotation(0, carrier.yBodyRot - 90);
    }

    /** On the floor beside the wearer, their left first. With none near, as in flight, where the rider sits, or in the wearer's place if that is walled in. */
    public static Vec3 setDown(Player carrier, LivingEntity rider)
    {
        var level = carrier.level();
        var left = left(carrier);
        var ahead = Vec3.directionFromRotation(0, carrier.yBodyRot);
        double away = (carrier.getBbWidth() + rider.getBbWidth()) / 2 + BESIDE;
        for (var way : new Vec3[] { left, left.reverse(), ahead.reverse(), ahead })
        {
            var beside = carrier.position().add(way.scale(away));
            for (var pos : new BlockPos[] { BlockPos.containing(beside), BlockPos.containing(beside).above(), BlockPos.containing(beside).below() })
            {
                double floor = level.getBlockFloorHeight(pos);
                if (!DismountHelper.isBlockFloorValid(floor))
                    continue;
                var spot = new Vec3(beside.x, pos.getY() + floor, beside.z);
                if (DismountHelper.canDismountTo(level, rider, rider.getLocalBoundsForPose(rider.getPose()).move(spot)))
                    return spot;
            }
        }
        return level.noCollision(rider, rider.getBoundingBox()) ? rider.position() : carrier.position();
    }

    /** What the frame's legs leave of a fall strikes its rider as it does its wearer. */
    public static void passFall(LivingEntity carrier, int damage, DamageSource source)
    {
        if (damage > 0 && carrier instanceof ServerPlayer player && ArmorWear.wearing(player))
            for (Entity rider : player.getPassengers())
                rider.hurt(source, damage);
    }
}
