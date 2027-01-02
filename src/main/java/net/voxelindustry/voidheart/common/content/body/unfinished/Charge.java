package net.voxelindustry.voidheart.common.content.body.unfinished;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.LitanyWorks;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/** A horned player's charge: head down the way they face, until a wall, its end, or whatever it throws. */
final class Charge implements LitanyWorks.Work
{
    private static final double PACE = OrganBalance.CHARGE_BLOCKS / OrganBalance.CHARGE_TICKS;
    private static final double WIDER = 0.35, AHEAD = 0.9, PULLS_UP = 0.2;

    private final ServerPlayer player;
    private final ServerLevel  level;
    private final Vec3         way;
    private       int          age;

    Charge(ServerPlayer player)
    {
        this.player = player;
        level = player.level();
        way = Vec3.directionFromRotation(0, player.getYRot());
    }

    @Override
    public boolean tick()
    {
        if (!player.isAlive() || player.isRemoved() || player.level() != level || player.isPassenger())
            return false;
        age++;
        boolean walled = age > 2 && player.horizontalCollision;
        if (walled || age > OrganBalance.CHARGE_TICKS || gores())
        {
            move(way.scale(PACE * PULLS_UP));
            return false;
        }
        move(way.scale(PACE));
        kickUp();
        return true;
    }

    private void move(Vec3 along)
    {
        player.setDeltaMovement(along.x, Math.min(0, player.getDeltaMovement().y), along.z);
        player.syncVelocity = true;
    }

    private void kickUp()
    {
        var under = level.getBlockState(BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ()));
        if (player.onGround() && !under.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), player.getX(), player.getY() + 0.1, player.getZ(), 5, 0.25, 0.05, 0.25, 0.1);
    }

    private boolean gores()
    {
        var reach = player.getBoundingBox().inflate(WIDER, 0, WIDER).expandTowards(way.scale(AHEAD));
        var met = level.getEntitiesOfClass(LivingEntity.class, reach, entity -> RuneAllies.mayStrike(level, player, entity));
        for (var foe : met)
            gore(foe);
        return !met.isEmpty();
    }

    private void gore(LivingEntity foe)
    {
        var source = player.damageSources().playerAttack(player);
        if (foe.hurtServer(level, source, OrganBalance.GORES))
        {
            foe.knockback(OrganBalance.THROWS, -way.x, -way.z, source, OrganBalance.GORES);
            foe.push(0, OrganBalance.LIFTS * (1 - foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)), 0);
            foe.needsSync = true;
            player.setLastHurtMob(foe);
        }
        Unfinished.sound(player, VoidHeartSounds.UNFINISHED_FLESH_GORES);
    }
}
