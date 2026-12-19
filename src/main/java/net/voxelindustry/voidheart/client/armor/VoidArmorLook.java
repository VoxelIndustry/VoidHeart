package net.voxelindustry.voidheart.client.armor;

import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.armor.AblativePlating;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.LoadShedding;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorItem;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;

/**
 * How a Void Armor frame is to be drawn this frame, worked out where its wearer, base or parked spot is known and handed to the model through its render
 * state.
 *
 * @param closed    0 standing open, 1 closed around its wearer; the plates close in stages as it rises
 * @param glow      how lit its lacing and slit are, 0 dark
 * @param tubes     battery tubes on its back, one for its own battery and one for each battery cell, up to three
 * @param litTubes  of those, how many still hold charge
 * @param armed     whether its Assault Staff is raised in place of its main arm
 * @param firing    how lit the staff's recoil cell is as it winds up and fires, 0 at rest
 * @param recoil    how far back its barrels have run, 1 the moment it fires
 * @param plating   whether it hangs ablative plating, and {@code platingLit} whether that plating can still pay
 * @param struckPlate the plate that last paid for a blow, as {@code PlatingPlate} numbers them, and {@code platingFlash} how bright its seam still flashes
 */
public record VoidArmorLook(boolean worn, float closed, float glow, boolean limp, boolean nightVision, boolean nightOn, boolean spectral, boolean spectralOn,
                            boolean exoskeleton, int tubes, int litTubes, boolean socket, boolean armed, float firing, float recoil, boolean plating,
                            boolean platingLit, int struckPlate, float platingFlash)
{
    public static final RenderStateDataKey<VoidArmorLook> KEY = RenderStateDataKey.create(() -> "voidheart:void_armor_look");

    public static final VoidArmorLook NONE = new VoidArmorLook(false, 0, 0, false, false, false, false, false, false, 0, 0, false, false, 0, 0, false, false, 0, 0);

    /** How long a plate's seam flashes after it pays, in ticks. */
    public static final float PLATING_FLASH_TICKS = 8;

    public static final int MOST_TUBES = 3;

    public boolean shown()
    {
        return this != NONE;
    }

    /**
     * Whether a render state is a player's inside a frame, which hides whatever else they wear.
     */
    public static boolean framed(EntityRenderState state)
    {
        return ((FabricRenderState) state).getDataOrDefault(KEY, NONE).shown();
    }

    /**
     * The frame a player has on, stepping in and out included, or {@link #NONE}.
     */
    public static VoidArmorLook of(Player player, float partialTicks)
    {
        var worn = ArmorWear.worn(player);
        if (worn == null)
            return NONE;

        float elapsed = player.level().getGameTime() - worn.since() + partialTicks;
        float closed;
        float glow;
        var stage = LoadShedding.stage(worn.charge(), VoidArmorItem.stats(worn.frame()).capacity());
        switch (worn.phase())
        {
            case STEPPING_IN ->
            {
                closed = Mth.clamp(elapsed / ArmorBalance.STEP_IN_TICKS, 0, 1);
                glow = stage.limp() ? 0 : Mth.clamp((closed - LACING_LIGHTS) / (1 - LACING_LIGHTS), 0, 1);
            }
            // Out, the lacing goes dark first and the plates open in the reverse order they closed
            case STEPPING_OUT ->
            {
                closed = 1 - Mth.clamp(elapsed / ArmorBalance.STEP_OUT_TICKS, 0, 1);
                glow = 0;
            }
            default ->
            {
                closed = 1;
                glow = stage.limp() ? 0 : 1;
            }
        }
        var look = of(worn.frame(), worn, closed, glow, stage.limp());
        var struck = player.getAttached(AblativePlating.STRUCK);
        if (struck != null && look.plating())
        {
            float age = player.level().getGameTime() - struck.at() + partialTicks;
            float flash = age < 0 ? 0 : Math.max(0, 1 - age / PLATING_FLASH_TICKS);
            look = new VoidArmorLook(look.worn(), look.closed(), look.glow(), look.limp(), look.nightVision(), look.nightOn(), look.spectral(),
                    look.spectralOn(), look.exoskeleton(), look.tubes(), look.litTubes(), look.socket(), false, 0, 0, true, look.platingLit(), struck.plate(),
                    flash * flash);
        }
        if (worn.phase() != WornArmor.Phase.WORN || !AssaultStaff.armed(player))
            return look;
        var shot = player.getAttached(AssaultStaff.SHOT);
        float firing = 0;
        float recoil = 0;
        if (shot != null)
        {
        // Winding up, the cell lights; fired, the barrels kick back at once and run out again over the recoil
            float age = player.level().getGameTime() - shot + partialTicks;
            float since = age - ArmorBalance.ASSAULT_WINDUP;
            firing = age < 0 ? 0 : since < 0 ? age / ArmorBalance.ASSAULT_WINDUP : Math.max(0, 1 - since / ArmorBalance.ASSAULT_RECOIL);
            recoil = since < 0 ? 0 : Mth.square(Math.max(0, 1 - since / ArmorBalance.ASSAULT_RECOIL));
        }
        return new VoidArmorLook(look.worn(), look.closed(), look.glow(), look.limp(), look.nightVision(), look.nightOn(), look.spectral(), look.spectralOn(),
                look.exoskeleton(), look.tubes(), look.litTubes(), look.socket(), true, firing, recoil, look.plating(), look.platingLit(), look.struckPlate(),
                look.platingFlash());
    }

    /** How far closed the frame is when its lacing starts to light. */
    public static final float LACING_LIGHTS = 0.93F;

    /**
     * A frame standing open on its base, its lacing lit by how full it is, or parked and dark.
     */
    public static VoidArmorLook standing(ItemStack frame, float glow)
    {
        return of(frame, null, 0, glow, false);
    }

    private static VoidArmorLook of(ItemStack frame, WornArmor worn, float closed, float glow, boolean limp)
    {
        var stats = VoidArmorItem.stats(frame);
        long capacity = stats.capacity();
        long charge = worn != null ? worn.charge() : VoidArmorItem.charge(frame);
        var stage = LoadShedding.stage(charge, capacity);
        int tubes = 1 + Math.min(MOST_TUBES - 1, stats.batteries());
        int lit = capacity <= 0 || charge <= 0 ? 0 : Mth.clamp((int) Math.ceil(tubes * charge / (double) capacity), 1, tubes);
        boolean nightOn = worn != null && worn.on().contains(ArmorModule.NIGHT_VISION) && stage.keeps(ArmorModule.NIGHT_VISION);
        boolean spectralOn = worn != null && worn.on().contains(ArmorModule.SPECTRAL_LENS) && stage.keeps(ArmorModule.SPECTRAL_LENS);
        boolean platingLit = stats.ablativePlating() && !limp && stage.keeps(ArmorModule.ABLATIVE_PLATING);
        return new VoidArmorLook(worn != null, closed, glow, limp, stats.nightVision(), nightOn, stats.spectralLens(), spectralOn, stats.exoskeleton(), tubes, lit,
                !VoidArmorItem.socketed(frame).isEmpty(), false, 0, 0, stats.ablativePlating(), platingLit, 0, 0);
    }
}
