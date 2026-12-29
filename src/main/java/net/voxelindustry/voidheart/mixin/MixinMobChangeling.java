package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioBrood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Sleepwalkers;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A creature walked in its sleep, by a strain or after a Suitor, or hatched for a Nuncio does nothing of its own: it can't be milked, fed, led or traded with, and it is the
 * plant that sounds.
 */
@Mixin(Mob.class)
public abstract class MixinMobChangeling
{
    @Shadow
    private InteractionResult checkAndHandleImportantInteractions(Player player, InteractionHand hand)
    {
        throw new AssertionError();
    }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void voidheart$walkedInItsSleep(CallbackInfo info)
    {
        if (Sleepwalkers.walk((Mob) (Object) this) || Changelings.walk((Mob) (Object) this) || NuncioBrood.walk((Mob) (Object) this))
            info.cancel();
    }

    /** All but a name tag, which its host keeps; what is in the hand is still used on it. */
    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void voidheart$asleep(Player player, InteractionHand hand, Vec3 location, CallbackInfoReturnable<InteractionResult> info)
    {
        var self = (Mob) (Object) this;
        if (!self.isAlive() || !self.hasAttached(ChangelingGraft.GRAFT) && !Sleepwalkers.holds(self) && !NuncioBrood.holds(self))
            return;
        var named = checkAndHandleImportantInteractions(player, hand);
        info.setReturnValue(named.consumesAction() ? named : InteractionResult.PASS);
    }

    @Inject(method = "playAmbientSound", at = @At("HEAD"), cancellable = true)
    private void voidheart$creaks(CallbackInfo info)
    {
        var self = (Mob) (Object) this;
        // A brood is awake, and calls as its kinds do
        if (!Changelings.asleep(self) || NuncioBrood.holds(self))
            return;
        if (Changelings.holds(self))
            self.makeSound(VoidHeartSounds.CHANGELING_AMBIENT);
        info.cancel();
    }

    /** It takes up nothing it walks over. */
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;canPickUpLoot()Z"))
    private boolean voidheart$takesNothingUp(boolean picks)
    {
        return picks && !Changelings.asleep((Mob) (Object) this);
    }

    /** The plant shades a host the day would burn. */
    @Inject(method = "burnUndead", at = @At("HEAD"), cancellable = true)
    private void voidheart$shaded(CallbackInfo info)
    {
        if (Changelings.asleep((Mob) (Object) this))
            info.cancel();
    }

    /** A strain keeps its host, whose own kind may come and go. */
    @Inject(method = "requiresCustomPersistence", at = @At("HEAD"), cancellable = true)
    private void voidheart$rooted(CallbackInfoReturnable<Boolean> info)
    {
        if (Changelings.asleep((Mob) (Object) this))
            info.setReturnValue(true);
    }
}
