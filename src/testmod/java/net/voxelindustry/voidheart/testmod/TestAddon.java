package net.voxelindustry.voidheart.testmod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.voxelindustry.voidheart.api.VoidHeartAddon;
import net.voxelindustry.voidheart.api.VoidHeartRegistrar;
import net.voxelindustry.voidheart.api.essence.Essence;
import net.voxelindustry.voidheart.api.essence.EssenceDefinition;
import net.voxelindustry.voidheart.api.essence.EssenceIcon;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.api.rune.CarrierDefinition;
import net.voxelindustry.voidheart.api.rune.ElementGlyph;
import net.voxelindustry.voidheart.api.rune.FormDelivery;
import net.voxelindustry.voidheart.api.rune.FormGlyph;
import net.voxelindustry.voidheart.api.rune.GlyphDefinition;
import net.voxelindustry.voidheart.api.rune.LitanyCast;
import net.voxelindustry.voidheart.api.rune.RuneEffect;
import net.voxelindustry.voidheart.api.rune.RuneEffectHandler;
import net.voxelindustry.voidheart.api.rune.SlateSize;
import net.voxelindustry.voidheart.api.rune.Tempering;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.voxelindustry.voidheart.api.abomination.PartAbilities;
import net.voxelindustry.voidheart.api.abomination.PartDefinition;
import net.voxelindustry.voidheart.api.abomination.PartStats;
import net.voxelindustry.voidheart.api.abomination.FormDefinition;
import net.voxelindustry.voidheart.api.abomination.FormStats;
import net.voxelindustry.voidheart.api.abomination.FormVoice;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.api.glebe.TemperDefinition;
import net.voxelindustry.voidheart.api.glebe.TemperEffect;
import net.voxelindustry.voidheart.api.glebe.YieldAbilities;
import net.voxelindustry.voidheart.api.glebe.YieldDefinition;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * An addon built only against the API, as an outside mod would be, for the game tests to check the API against and for addon authors to read. It may use
 * nothing of VoidHeart's outside the api package, which ApiBoundaryTest checks.
 * <p>
 * Its constellation and researches are data alone, under data/voidheart_testmod/voidheart. Its essence, Brine, is registered here: a collector attuned with
 * a prismarine shard eats wet sponges for it, both named by tags, since an addon's own blocks and items may not be registered yet when this runs.
 * <p>
 * It has VoidHeart's own Azurium Lantern research give more, by data/voidheart_testmod/voidheart/research_addition: a recipe for sea lanterns, and Harpoon.
 * <p>
 * Its glyphs, taught by Deep Husk: Brine, an element graved with Brine that soaks what it reaches, an effect of its own, and slows it; and Harpoon, a form
 * carried as a Bolt that reaches twice as far and drags what it strikes back toward its caster; and Sound, a trigger.
 * <p>
 * Its rune carrier, the Conch, is any item of the conches tag, a nautilus shell: a slate set into it answers on Sound, which this addon sets off when its
 * holder blows it, at the nearest monster around them.
 * <p>
 * Its litany, the Tidal Call, is Brine and a Harpoon touching, taught by Tide Lore: a staff of it lets its caster breathe under water a while, and won't
 * answer one standing in fire. Its graven litany, the Brine Bond, is Brine, a Touch and Still, also taught by Tide Lore: a creature whose Graven Mark it
 * is breathes under water while near a player. Tide Lore also lets the owners of wolves and horses, the graven_pets tag, grave marks into them.
 * <p>
 * Its abomination part, the Barnacle Crust, taught by Crust Lore and paid for with prismarine crystals: a crust of barnacles that gives the body more health
 * and armor and slows it, crusts over whatever it strikes and slows it, and wets the body's fire out. Its look, plates of crust down the back and over the
 * head, is registered on the client.
 * <p>
 * Its frame form, Coral, draws Brine: hard and slow, mending a little and barely burning, it leaves prismarine shards, bursts into prismarine and speaks
 * as a guardian. The organ plays it the addon's own eight bars, under data/voidheart_testmod/voidheart/organ_score. Its skins are under
 * textures/entity/abomination, and its trims, branches of coral along the back, are registered on the client.
 * <p>
 * Its Glebe genes, both waiting on Tide Lore: Brackish, a temper forced by kelp that soaks and slows foes and lets the planter's side breathe under water;
 * and Pearl Dew, a yield forced by sea pickles whose ripe cells give prismarine shards, one to an empty hand and two to shears.
 */
public class TestAddon implements VoidHeartAddon
{
    public static final String MOD_ID = "voidheart_testmod";

    /** The id the registrar named, once VoidHeart has called this addon. */
    public static volatile String registeredAs;

    /** The tag a soaked creature carries, for the game tests to find. */
    public static final String SOAKED = MOD_ID + ".soaked";

    public static Essence brine;
    public static Identifier brineGlyph;
    public static Identifier harpoonGlyph;
    public static Identifier soak;
    public static Identifier soundGlyph;
    public static Identifier conch;
    public static Identifier tidalCall;
    public static Identifier brineBond;
    public static Identifier barnacleCrust;
    public static Identifier coral;
    public static Identifier brackish;
    public static Identifier pearlDew;

    /** What a Coral body's numbers are bent by. */
    public static final FormStats CORAL_STATS = new FormStats(1.4, 1.1, 0.85, 2, 0.004, 0.2, 1, 0.9);

    /** The tag a creature struck by a crusted body carries, and the tag the crust leaves on its body as it ticks, for the game tests to find. */
    public static final String ENCRUSTED   = MOD_ID + ".encrusted";
    public static final String CRUST_WORKS = MOD_ID + ".crust_works";

    /** The tag the Tidal Call leaves on its caster, for the game tests to find. */
    public static final String TIDE_CALLED = MOD_ID + ".tide_called";

    /** What has brought Brackish to a creature so far, and how often a ripe cell of Pearl Dew was tended, for the game tests to read. */
    public static final java.util.Set<TemperContact.Source> BRACKISH_FROM = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static final java.util.concurrent.atomic.AtomicInteger DEW_TENDED = new java.util.concurrent.atomic.AtomicInteger();

    /** How often the Brine Bond is renewed on the creatures carrying it, and how far from a player they are looked for. */
    public static final int    BOND_PERIOD = 20;
    public static final double BOND_REACH  = 16;

    /** How far a conch is heard, and the rest between blowing it. */
    public static final double CONCH_REACH = 12;
    public static final int    CONCH_REST  = 20;

    @Override
    public void register(VoidHeartRegistrar registrar)
    {
        registeredAs = registrar.addonId();
        brine = registrar.essence("brine", new EssenceDefinition(MOD_ID + ".essence.brine", 0x3FA7A0, 0x7FD8D0,
                TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "brine_sources")),
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "brine_catalysts")),
                new EssenceIcon("≈", EssenceIcon.DEFAULT_FONT)));

        soak = registrar.runeEffect("soak", new RuneEffectHandler()
        {
            @Override
            public void apply(Landing landing, CompoundTag args)
            {
                var target = landing.target();
                target.clearFire();
                target.addTag(SOAKED);
            }

            @Override
            public Component describe(CompoundTag args)
            {
                return Component.translatable(MOD_ID + ".rune.effect.soak");
            }
        });
        brineGlyph = registrar.glyph("brine", GlyphDefinition.element(5, new Brine(), ".#.", "###"));
        harpoonGlyph = registrar.glyph("harpoon", GlyphDefinition.form(5, FormDelivery.BOLT, new Harpoon(), "#..", ".##"));
        soundGlyph = registrar.glyph("sound", GlyphDefinition.trigger(2, "#.#", "###"));

        conch = registrar.runeCarrier("conch", CarrierDefinition.of(SlateSize.LESSER, 60,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "conches")), soundGlyph));
        tidalCall = registrar.litanyCast("tidal_call", new TidalCall());
        barnacleCrust = registrar.abominationPart("barnacle_crust", PartDefinition.of(1, Identifier.fromNamespaceAndPath(MOD_ID, "crust_lore"),
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "barnacle_crusts")), new PartStats(1.25, 1, 0.9, 4, 0.1))
                .withAbilities(new BarnacleCrust()));
        coral = registrar.frameForm("coral", new FormDefinition(brine, CORAL_STATS, () -> Items.PRISMARINE_SHARD, Blocks.PRISMARINE::defaultBlockState,
                new FormVoice(SoundEvents.GUARDIAN_AMBIENT, SoundEvents.GUARDIAN_HURT, SoundEvents.GUARDIAN_DEATH, SoundEvents.CORAL_BLOCK_STEP),
                Identifier.fromNamespaceAndPath(MOD_ID, "coral")));
        var tideLore = Identifier.fromNamespaceAndPath(MOD_ID, "tide_lore");
        brackish = registrar.glebeTemper("brackish", new TemperDefinition(2, tideLore,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "brackish_mutagens")), 0x3FA7A0, new Brackish()));
        pearlDew = registrar.glebeYield("pearl_dew", new YieldDefinition(2, tideLore,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "pearl_dew_mutagens")), 0xCFE8E4, new PearlDew()));
        registrar.markBearers(TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "graven_pets")), tideLore);
        brineBond = registrar.gravenLitany("brine_bond");
        ServerTickEvents.END_SERVER_TICK.register(TestAddon::keepBound);
        UseItemCallback.EVENT.register((player, level, hand) ->
        {
            var stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer holder) || !conch.equals(VoidHeartApi.runes().carrierOf(stack).orElse(null)))
                return InteractionResult.PASS;
            if (player.getCooldowns().isOnCooldown(stack))
                return InteractionResult.FAIL;
            blow(holder, stack);
            return InteractionResult.SUCCESS;
        });
    }

    /** Once a second, each creature near a player whose mark is the Brine Bond breathes under water. */
    private static void keepBound(net.minecraft.server.MinecraftServer server)
    {
        if (server.getTickCount() % BOND_PERIOD != 0)
            return;
        for (var player : server.getPlayerList().getPlayers())
            for (var creature : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.blockPosition()).inflate(BOND_REACH),
                    creature -> VoidHeartApi.runes().carriesLitany(creature, brineBond)))
                creature.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, BOND_PERIOD * 2, 0, true, false));
    }

    /**
     * Blows a conch: its rune answers on Sound at the nearest monster around them.
     *
     * @return whether its rune answered
     */
    public static boolean blow(ServerPlayer holder, ItemStack stack)
    {
        var foe = holder.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(holder.blockPosition()).inflate(CONCH_REACH),
                        entity -> entity instanceof Enemy && entity.isAlive())
                .stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(holder))).orElse(null);
        holder.level().playSound(null, holder.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), SoundSource.PLAYERS, 1, 1.4F);
        holder.getCooldowns().addCooldown(stack, CONCH_REST);
        return VoidHeartApi.runes().fire(holder, stack, soundGlyph, foe);
    }

    private static final class Brine implements ElementGlyph
    {
        @Override
        public Essence essence()
        {
            return brine;
        }

        @Override
        public List<RuneEffect> landing(FormDelivery delivery, Tempering tempering, int link)
        {
            return List.of(new RuneEffect.Custom(soak, new CompoundTag()),
                    new RuneEffect.Afflict(RuneEffect.Status.SLOWNESS, tempering.ticks(delivery == FormDelivery.BEAM ? 60 : 100), 1, RuneEffect.Who.ANY));
        }

        @Override
        public List<RuneEffect> pulse(Tempering tempering)
        {
            return List.of(new RuneEffect.Custom(soak, new CompoundTag()));
        }

        @Override
        public boolean undo(LivingEntity target)
        {
            return target.removeTag(SOAKED);
        }
    }

    private static final class TidalCall implements LitanyCast
    {
        @Override
        public int cost()
        {
            return 30;
        }

        @Override
        public int cooldown()
        {
            return 60;
        }

        @Override
        public void cast(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.player.Player caster, net.minecraft.world.InteractionHand hand)
        {
            caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 600));
            caster.addTag(TIDE_CALLED);
            level.playSound(null, caster.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1, 1.2F);
        }

        @Override
        public Component refusal(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.player.Player caster)
        {
            return caster.isOnFire() ? Component.translatable(MOD_ID + ".litany.tidal_call.refusal") : null;
        }
    }

    private static final class BarnacleCrust implements PartAbilities
    {
        @Override
        public void tick(PathfinderMob body)
        {
            body.addTag(CRUST_WORKS);
            if (body.isOnFire() && body.tickCount % 20 == 0)
                body.clearFire();
        }

        @Override
        public void struck(PathfinderMob body, LivingEntity target)
        {
            target.addTag(ENCRUSTED);
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 60));
        }
    }

    private static final class Brackish implements TemperEffect
    {
        @Override
        public void touch(TemperContact contact)
        {
            BRACKISH_FROM.add(contact.source());
            var creature = contact.creature();
            if (contact.ally())
            {
                creature.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 60));
                return;
            }
            creature.clearFire();
            creature.addTag(SOAKED);
            creature.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 40, contact.ripe() ? 1 : 0));
        }
    }

    private static final class PearlDew implements YieldAbilities
    {
        @Override
        public void ripe(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos cell)
        {
            DEW_TENDED.incrementAndGet();
        }

        @Override
        public List<ItemStack> harvest(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos cell,
                                       net.minecraft.world.entity.player.Player player, ItemStack held)
        {
            if (held.isEmpty())
                return List.of(new ItemStack(Items.PRISMARINE_SHARD));
            return held.is(Items.SHEARS) ? List.of(new ItemStack(Items.PRISMARINE_SHARD, 2)) : List.of();
        }
    }

    private static final class Harpoon implements FormGlyph
    {
        @Override
        public Tempering temper(Tempering tempering)
        {
            return tempering.withRange(tempering.range() * 2);
        }

        @Override
        public List<RuneEffect> amend(List<RuneEffect> effects)
        {
            var amended = new ArrayList<>(effects);
            amended.add(new RuneEffect.Push(-0.8));
            return amended;
        }
    }
}
