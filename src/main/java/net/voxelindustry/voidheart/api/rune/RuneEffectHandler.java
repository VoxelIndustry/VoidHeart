package net.voxelindustry.voidheart.api.rune;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Does an addon's {@link RuneEffect.Custom} effect, registered through {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#runeEffect}.
 */
@ApiStatus.Experimental
public interface RuneEffectHandler
{
    /**
     * Where and on whom it lands.
     *
     * @param caster    who the rune answered for, or null for a rune laid in the world with no one at hand
     * @param direct    what struck: a bolt, a ward, or the caster
     * @param heading   which way the rune was going
     * @param tempering how its tempers stretch it, the rune's sin not counted
     */
    record Landing(ServerLevel level, @Nullable LivingEntity caster, LivingEntity target, Entity direct, Vec3 heading, Tempering tempering)
    {
    }

    void apply(Landing landing, CompoundTag args);

    /** A short phrase for the Graving Table's foretelling, such as "soaks it through". */
    Component describe(CompoundTag args);
}
