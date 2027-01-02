package net.voxelindustry.voidheart.common.setup;

import net.voxelindustry.voidheart.common.content.blight.BlueprintOwner;
import com.mojang.serialization.Codec;
import net.minecraft.world.entity.EntityType;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetite;
import net.voxelindustry.voidheart.common.content.sin.appetite.RubbedSap;
import net.voxelindustry.voidheart.common.content.crystal.ScouredSoak;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.apparatus.GrudgeWard;
import net.voxelindustry.voidheart.common.content.crystal.CrystalRecordings;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.content.apparatus.ApparatusGrid;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.MultiEssenceStorage;
import net.voxelindustry.voidheart.common.content.oil.Brew;
import net.voxelindustry.voidheart.common.content.oil.WeaponOil;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCharge;
import net.voxelindustry.voidheart.common.content.tormenter.TormenterSouls;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartDataComponents
{
    /**
     * First portal frame selected with a portal core, waiting for its pair.
     */
    public record PortalLinkStart(GlobalPos firstPos, Direction firstFacing, UUID owner, String ownerName)
    {
        public static final Codec<PortalLinkStart> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("first_pos").forGetter(PortalLinkStart::firstPos),
                Direction.CODEC.fieldOf("first_facing").forGetter(PortalLinkStart::firstFacing),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(PortalLinkStart::owner),
                Codec.STRING.fieldOf("owner_name").forGetter(PortalLinkStart::ownerName)
        ).apply(instance, PortalLinkStart::new));
    }

    /**
     * Player a void heart was taken from.
     */
    public record HeartOwner(UUID player, String playerName)
    {
        public static final Codec<HeartOwner> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(HeartOwner::player),
                Codec.STRING.fieldOf("player_name").forGetter(HeartOwner::playerName)
        ).apply(instance, HeartOwner::new));
    }

    /**
     * Void door a key is bound to, inside the pocket dimension.
     */
    public record DoorLink(BlockPos doorPos, UUID doorId)
    {
        public static final Codec<DoorLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("door_pos").forGetter(DoorLink::doorPos),
                UUIDUtil.CODEC.fieldOf("door_id").forGetter(DoorLink::doorId)
        ).apply(instance, DoorLink::new));
    }

    /**
     * Void door of its owner's pocket a Rift Key opens onto, holding one of that owner's flexions.
     */
    public record RiftKeyLink(BlockPos doorPos, UUID doorId, UUID owner, String ownerName)
    {
        public static final Codec<RiftKeyLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("door_pos").forGetter(RiftKeyLink::doorPos),
                UUIDUtil.CODEC.fieldOf("door_id").forGetter(RiftKeyLink::doorId),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(RiftKeyLink::owner),
                Codec.STRING.fieldOf("owner_name").forGetter(RiftKeyLink::ownerName)
        ).apply(instance, RiftKeyLink::new));
    }

    public static DataComponentType<PortalLinkStart> PORTAL_LINK;
    public static DataComponentType<HeartOwner>      HEART_OWNER;
    public static DataComponentType<DoorLink>        DOOR_LINK;
    public static DataComponentType<RiftKeyLink>     RIFT_KEY_LINK;
    /** The star a staff answers to. */
    public static DataComponentType<StarLink>        STAR_LINK;
    public static DataComponentType<Integer>         CORRUPTION;
    public static DataComponentType<Integer>         EXPERIENCE;
    public static DataComponentType<EssenceStorage>  ESSENCE_STORAGE;
    public static DataComponentType<MultiEssenceStorage> MULTI_ESSENCE_STORAGE;
    public static DataComponentType<BlockPos>        BARRIER_FIRST_POINT;
    public static DataComponentType<TormenterSouls>  TORMENTER_SOULS;
    public static DataComponentType<WeaponOil>       WEAPON_OIL;
    public static DataComponentType<Brew>            BREW;
    /** Seconds of strained research a Meat Proxy can still bear. */
    public static DataComponentType<Double>          PROXY_ENDURANCE;
    public static DataComponentType<ApparatusGrid>   APPARATUS_GRID;
    /** The sin fused into a weapon. It holds no level: the wielder's proficiency decides. */
    public static DataComponentType<Sin>             SIN;
    /** What a Ravenous tool has eaten and the upgrades it took. Kept through salt, dormant without the sin. */
    public static DataComponentType<Appetite>        APPETITE;
    /** Hungry sap rubbed on a Ravenous tool, which it eats before its wielder's hunger. */
    public static DataComponentType<RubbedSap>       RUBBED_SAP;
    /** The designs a blessed contraption drew, kept so that opening it again rerolls nothing. */
    public static DataComponentType<List<Identifier>> BLUEPRINT_DRAW;
    /** The design a boss's contraption always shows until it is learned: that boss's own litany. */
    public static DataComponentType<Identifier>      BLUEPRINT_FAVOUR;
    /** Whom a boss's contraption was kept for, the only one it unfolds for. */
    public static DataComponentType<BlueprintOwner>  BLUEPRINT_OWNER;
    /** How a crystal grew. Absent on crystal as the world made it, and on shards grown without a habit. */
    public static DataComponentType<CrystalHabit>    CRYSTAL_HABIT;
    /** Taint a Scoured rubrum bundle has drawn off a node, kept while it is carried so it can't start over. */
    public static DataComponentType<Integer>         CRYSTAL_SOAK;
    /** The creature kind a Scoured memoriam bundle was imprinted with, which a Ley Ward it is set in keeps out. */
    public static DataComponentType<EntityType<?>>   CRYSTAL_IMPRINT;
    /** The kind of hit an apparatus's Grudge Ward holds against: whatever last broke its shield. */
    public static DataComponentType<DragoonAdaptation.Kind> APPARATUS_GRUDGE;
    /** The place a Deep memoriam recorded when it finished growing, which an Oculus Table can show. */
    public static DataComponentType<CrystalRecordings.Ref> CRYSTAL_RECORDING;
    /** Where a memoriam bundle grew in a cradle, whatever its habit, which a Reverse Field Fold reaches. */
    public static DataComponentType<net.voxelindustry.voidheart.common.content.crystal.CrystalPlace> CRYSTAL_PLACE;
    /** The glyphs inscribed on a slate, or copied from one onto what carries the rune. */
    public static DataComponentType<Rune>            RUNE;
    /** The essence a Rune Staff holds for its rune's element. */
    public static DataComponentType<RuneCharge>      RUNE_CHARGE;
    /** The complex a Graven Tablet holds: the rune of each slate set into it and the edges between them. */
    public static DataComponentType<ComplexDesign>   RUNE_COMPLEX;
    /** The complex a Graven Tablet holds a rubbing of, graved on it only at the Graving Table. */
    public static DataComponentType<ComplexDesign>   RUNE_RUBBING;
    /** Contravoid the removed Klein Star item held. Still registered so saved stacks that carry it load; nothing reads it. */
    public static DataComponentType<Integer>         CONTRAVOID_CHARGE;
    /** The game time a Rune Staff answers again after its last cast, kept on the staff itself so no other staff waits with it. */
    public static DataComponentType<Long>            RUNE_REST;
    /** Which carrier an item is, by id, a bare name being the mod's own; read before the carriers' own items and tags, see {@code RuneHolders.carrierOf}. */
    public static DataComponentType<Identifier>      RUNE_CARRIER;
    /** A creature kept in a glass jar. */
    public static DataComponentType<net.voxelindustry.voidheart.common.content.abomination.jar.JarredAbomination> JARRED;
    public static DataComponentType<net.voxelindustry.voidheart.common.content.abomination.bell.BellNote> BELL_NOTE;
    /** On a Perennial Seed: the creature it grows back. */
    public static DataComponentType<net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialSeed> PERENNIAL_SEED;
    /** On a Soldier's Score: the design written on it. */
    public static DataComponentType<net.voxelindustry.voidheart.common.content.abomination.AbominationDesign> SOLDIER_SCORE;
    /** On a Portolan whose holder has read the Shores mosaic, so its rings show they have found the way. */
    public static DataComponentType<Unit>            PORTOLAN_WAY;
    public static DataComponentType<ShoresFolio>     FOLIO;
    /** Which leaf of the palatine halls' steles a rubbing is of. */
    public static DataComponentType<net.voxelindustry.voidheart.common.content.palatine.stele.SteleLeaf> STELE_LEAF;
    /** On an Emergency Back Portal a death handed back, where it opens. */
    public static DataComponentType<net.voxelindustry.voidheart.common.content.backportal.BackPortalMark> BACK_PORTAL_MARK;

    public static void registerComponents()
    {
        PORTAL_LINK = register("portal_link", PortalLinkStart.CODEC);
        HEART_OWNER = register("heart_owner", HeartOwner.CODEC);
        DOOR_LINK = register("door_link", DoorLink.CODEC);
        RIFT_KEY_LINK = register("rift_key_link", RiftKeyLink.CODEC);
        STAR_LINK = register("star_link", StarLink.CODEC);
        CORRUPTION = register("corruption", Codec.INT);
        EXPERIENCE = register("experience", Codec.INT);
        ESSENCE_STORAGE = register("essence_storage", EssenceStorage.CODEC);
        MULTI_ESSENCE_STORAGE = register("multi_essence_storage", MultiEssenceStorage.CODEC);
        BARRIER_FIRST_POINT = register("barrier_first_point", BlockPos.CODEC);
        TORMENTER_SOULS = register("tormenter_souls", TormenterSouls.CODEC);
        WEAPON_OIL = register("weapon_oil", WeaponOil.CODEC);
        BREW = register("brew", Brew.CODEC);
        PROXY_ENDURANCE = register("proxy_endurance", Codec.DOUBLE);
        APPARATUS_GRID = register("apparatus_grid", ApparatusGrid.CODEC);
        SIN = register("sin", Sin.CODEC);
        // Rewritten on every block the tool eats, so it must not make the held tool play its swap animation
        APPETITE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "appetite"),
                DataComponentType.<Appetite>builder()
                        .persistent(Appetite.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(Appetite.CODEC))
                        .ignoreSwapAnimation()
                        .build());
        // Paid out of on every block the tool bites
        RUBBED_SAP = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, "rubbed_sap"),
                DataComponentType.<RubbedSap>builder()
                        .persistent(RubbedSap.CODEC)
                        .networkSynchronized(ByteBufCodecs.fromCodec(RubbedSap.CODEC))
                        .ignoreSwapAnimation()
                        .build());
        BLUEPRINT_DRAW = register("blueprint_draw", Identifier.CODEC.listOf());
        BLUEPRINT_FAVOUR = register("blueprint_favour", Identifier.CODEC);
        BLUEPRINT_OWNER = register("blueprint_owner", BlueprintOwner.CODEC);
        CRYSTAL_HABIT = register("crystal_habit", CrystalHabit.CODEC);
        CRYSTAL_SOAK = register("crystal_soak", Codec.intRange(0, ScouredSoak.MAX));
        CRYSTAL_IMPRINT = register("crystal_imprint", BuiltInRegistries.ENTITY_TYPE.byNameCodec());
        APPARATUS_GRUDGE = register("apparatus_grudge", GrudgeWard.KIND_CODEC);
        CRYSTAL_RECORDING = register("crystal_recording", CrystalRecordings.Ref.CODEC);
        CRYSTAL_PLACE = register("crystal_place", net.voxelindustry.voidheart.common.content.crystal.CrystalPlace.CODEC);
        RUNE = register("rune", Rune.CODEC);
        RUNE_CHARGE = register("rune_charge", RuneCharge.CODEC);
        RUNE_COMPLEX = register("rune_complex", ComplexDesign.CODEC);
        RUNE_RUBBING = register("rune_rubbing", ComplexDesign.CODEC);
        RUNE_REST = register("rune_rest", Codec.LONG);
        RUNE_CARRIER = register("rune_carrier", net.voxelindustry.voidheart.common.content.rune.RuneHolders.CARRIER_ID_CODEC);
        CONTRAVOID_CHARGE = register("contravoid_charge", Codec.INT);
        JARRED = register("jarred", net.voxelindustry.voidheart.common.content.abomination.jar.JarredAbomination.CODEC);
        BELL_NOTE = register("bell_note", net.voxelindustry.voidheart.common.content.abomination.bell.BellNote.CODEC);
        PERENNIAL_SEED = register("perennial_seed", net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialSeed.CODEC);
        SOLDIER_SCORE = register("soldier_score", net.voxelindustry.voidheart.common.content.abomination.AbominationDesign.CODEC);
        PORTOLAN_WAY = register("portolan_way", Unit.CODEC);
        FOLIO = register("folio", ShoresFolio.CODEC);
        STELE_LEAF = register("stele_leaf", net.voxelindustry.voidheart.common.content.palatine.stele.SteleLeaf.CODEC);
        BACK_PORTAL_MARK = register("back_portal_mark", net.voxelindustry.voidheart.common.content.backportal.BackPortalMark.CODEC);
    }

    private static <T> DataComponentType<T> register(String name, Codec<T> codec)
    {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Identifier.fromNamespaceAndPath(MODID, name),
                DataComponentType.<T>builder()
                        .persistent(codec)
                        .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(codec))
                        .build());
    }
}
