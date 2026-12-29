package net.voxelindustry.voidheart.common.setup;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.glebe.DrowsyEffect;
import net.voxelindustry.voidheart.common.content.kleinstar.RadiantEffect;
import net.voxelindustry.voidheart.common.energy.fissure.VoidSicknessEffect;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class VoidHeartEffects
{
    private static final int INFECTION_COLOR = 0x277D63;

    // Only shows the state of the infection, which lives on the player
    public static final Holder<MobEffect> BARNACLE_INFECTION = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "barnacle_infection"),
            new DisplayEffect(MobEffectCategory.HARMFUL, INFECTION_COLOR));

    private static final int EMBER_WARD_COLOR = 0xFF8A3D;
    private static final int STILLWATER_COLOR = 0x7FB8FF;

    /**
     * Ember Draught: the Kernacian Dragoon's void fire does less, though it still sets the drinker alight.
     */
    public static final Holder<MobEffect> EMBER_WARD = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "ember_ward"),
            new DisplayEffect(MobEffectCategory.BENEFICIAL, EMBER_WARD_COLOR));

    /**
     * Stillwater: the jets of the Still Depths' smokers do less.
     */
    public static final Holder<MobEffect> STILLWATER = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "stillwater"),
            new DisplayEffect(MobEffectCategory.BENEFICIAL, STILLWATER_COLOR));

    private static final int CLOTTING_COLOR = 0x7A1A28;

    /**
     * Clotting: a share of each blow's lost health clots and flows back, and food heals nothing meanwhile.
     */
    public static final Holder<MobEffect> CLOTTING = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "clotting"),
            new DisplayEffect(MobEffectCategory.BENEFICIAL, CLOTTING_COLOR));

    private static final int INSIGHT_COLOR = 0x8A3DF0;
    private static final int CLARITY_COLOR = 0x6BDBC0;

    /**
     * Insight: wall-crossers show through stone, a Bishop about to cast its lance gathers light first, and a Dragoon's adaptation can be read. All drawn on
     * the drinker's client.
     */
    public static final Holder<MobEffect> INSIGHT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "insight"),
            new DisplayEffect(MobEffectCategory.BENEFICIAL, INSIGHT_COLOR));

    /**
     * Clarity: the fog of the dungeons and the Daedalus starts and ends farther away.
     */
    public static final Holder<MobEffect> CLARITY = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "clarity"),
            new DisplayEffect(MobEffectCategory.BENEFICIAL, CLARITY_COLOR));

    private static final int RECOLLECTION_COLOR = 0xBFA9E8;

    /**
     * Recollection, from Insight brewed with Memoriam: a hostile mob seen in plain view stays marked for a while after it goes out of sight.
     */
    public static final Holder<MobEffect> RECOLLECTION = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "recollection"),
            new DisplayEffect(MobEffectCategory.BENEFICIAL, RECOLLECTION_COLOR));

    private static final int RADIANT_COLOR = 0xFFE9A8;

    /**
     * Radiant: what a Klein Star leaves on all it reaches, and its lit blocks on all that comes near. It burns on through armor.
     */
    public static final Holder<MobEffect> RADIANT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "radiant"),
            new RadiantEffect(RADIANT_COLOR));

    private static final int VOID_SICKNESS_COLOR = 0x4B2A6E;

    /**
     * Void Sickness: what a creature come through a fissure outside the void wastes away of.
     */
    public static final Holder<MobEffect> VOID_SICKNESS = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "void_sickness"),
            new VoidSicknessEffect(VOID_SICKNESS_COLOR));

    private static final int DEAFENED_COLOR = 0x8F78B8;

    /**
     * Deafened, by the Crier's cry: on the deafened player's client the world goes muffled under a ringing, and no creature can be heard at all.
     */
    public static final Holder<MobEffect> DEAFENED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "deafened"),
            new DisplayEffect(MobEffectCategory.HARMFUL, DEAFENED_COLOR));

    private static final int VOID_STALL_COLOR = 0xC8323A;

    /**
     * Void Stall, from a failed reactor's pulse: its bearer's void-powered gear draws nothing and runs nothing until it wears off.
     */
    public static final Holder<MobEffect> VOID_STALL = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "void_stall"),
            new DisplayEffect(MobEffectCategory.HARMFUL, VOID_STALL_COLOR));

    private static final int CORRODED_COLOR = 0xB4C23C;

    public static final Holder<MobEffect> CORRODED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "corroded"),
            new DisplayEffect(MobEffectCategory.HARMFUL, CORRODED_COLOR).addAttributeModifier(Attributes.ARMOR,
                    Identifier.fromNamespaceAndPath(MODID, "effect.corroded"), -AbominationBalance.CORRODE_SHARE, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    private static final int ROOTED_COLOR = 0x8FA34A;

    /**
     * Rooted, by Rooting Oil: held where it stands, neither walking, flying nor jumping, a moment.
     */
    public static final Holder<MobEffect> ROOTED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "rooted"),
            new DisplayEffect(MobEffectCategory.HARMFUL, ROOTED_COLOR)
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath(MODID, "effect.rooted"), -1,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.FLYING_SPEED, Identifier.fromNamespaceAndPath(MODID, "effect.rooted"), -1,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.JUMP_STRENGTH, Identifier.fromNamespaceAndPath(MODID, "effect.rooted"), -1,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    private static final int STOLEN_LIFT_COLOR = 0x4A3A66;

    /**
     * Stolen Lift, by a Nightjar's pass: whoever flies is weighed down by as many thirds as it is strong, and with the last gone nothing holds them up.
     */
    public static final Holder<MobEffect> STOLEN_LIFT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "stolen_lift"),
            new DisplayEffect(MobEffectCategory.HARMFUL, STOLEN_LIFT_COLOR));

    private static final int DROWSY_COLOR = 0x9AA8E8;

    /**
     * Drowsy, from a ripe Soporific glebe: a mob sees nobody past a few blocks and loses whoever it hunted from further.
     */
    public static final Holder<MobEffect> DROWSY = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "drowsy"),
            new DrowsyEffect(DROWSY_COLOR));

    private static final int BARBED_COLOR = 0xC8A98A;

    /**
     * Barbed, by Barbed Oil: thorns left in the wound hurt their bearer as it moves.
     */
    public static final Holder<MobEffect> BARBED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "barbed"),
            new net.voxelindustry.voidheart.common.content.oil.BarbedEffect(BARBED_COLOR));

    private static final int BLESSED_COLOR = 0xD8CBB0;

    /**
     * Blessed, by a Nuncio's palm: each blow its bearer lands on the Nuncio has something hatch of it.
     */
    public static final Holder<MobEffect> BLESSED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath(MODID, "blessed"),
            new DisplayEffect(MobEffectCategory.HARMFUL, BLESSED_COLOR));

    private VoidHeartEffects()
    {
    }

    public static void register()
    {
        // Touching the class is enough to register the effects
    }

    private static final class DisplayEffect extends MobEffect
    {
        private DisplayEffect(MobEffectCategory category, int color)
        {
            super(category, color);
        }
    }
}
