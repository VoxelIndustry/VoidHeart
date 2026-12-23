package net.voxelindustry.voidheart.common.content.athanor;

import com.mojang.serialization.Codec;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.glebe.Bowers;
import net.voxelindustry.voidheart.common.content.oil.Brew;
import net.voxelindustry.voidheart.common.content.oil.Brews;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.DrawCredit;
import net.voxelindustry.voidheart.common.energy.machine.MachineEnergy;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.machine.PowerMeter;
import net.voxelindustry.voidheart.common.recipe.AthanorRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import java.util.function.Consumer;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The seething steel furnace at the heart of an athanor. Its base sits inside it. Once the reagents of the crucibles beside it answer a recipe, the
 * intake below gathers the aspects it needs, then the brew runs and leaves its product where the base was. Once refinement is researched, an Azurium
 * or Rubrum shard in a crucible the recipe doesn't use strengthens or prolongs the brew, and a sin-metal flask can stand in for the glass bottle. A brew draws
 * void energy as it runs, slows on a weak supply and waits without one.
 */
public class AthanorTile extends TileBase implements net.voxelindustry.voidheart.common.energy.PulseStruck
{
    public static final int CHECK_INTERVAL = 10;
    /** Share of its fire and smoke a brew on a weak supply still shows. */
    private static final float WEAK_PARTICLE_SHARE = 0.5F;
    public static final Identifier REFINEMENT = Identifier.fromNamespaceAndPath(MODID, "refinement");

    private static final Codec<Map<Identifier, Integer>> GATHERED_CODEC = Codec.unboundedMap(Identifier.CODEC, Codec.INT);

    @Getter
    private ItemStack stack = ItemStack.EMPTY;
    /**
     * Who set the base, whose research decides which brews it may start.
     */
    @Nullable
    private UUID owner;

    private final Map<EssenceType, Integer> gathered = new LinkedHashMap<>();

    @Getter
    private boolean brewing;
    @Getter
    private int progress;
    @Nullable
    private Identifier recipeId;

    /** Marks a brew an Officiant laid out, so its result is told from a base a player set since; null for a player's own. */
    @Getter
    private @Nullable UUID ticket;
    /** The hoard whose essence reserve an Officiant's brew gathers its aspects from first; null for a player's own. */
    private @Nullable net.voxelindustry.voidheart.common.content.hoard.HoardKey reserveKey;
    /** The part of what is gathered that came out of the hoard's reserve, which goes back there should the Officiant's brew be taken back unbrewed. */
    private final Map<EssenceType, Integer> reserveDrawn = new LinkedHashMap<>();
    /** Whether the base is the product of the brew just finished, still waiting to be taken. */
    @Getter
    private boolean brewed;

    /** The locked brew whoever set the base was last told about, so the check every few ticks doesn't tell them again. */
    private @Nullable Identifier toldLocked;

    @Nullable
    private AthanorRecipe currentRecipe;
    private AthanorLayout layout = new AthanorLayout(false, List.of(), false);
    /**
     * Crucible of each reagent of the current recipe, in reagent order.
     */
    private List<BlockPos> reagentSources = List.of();
    /**
     * Shards and vessel of the current brew, or null until matched again after a reload, like the crucibles.
     */
    @Nullable
    private Brew brew;

    private final DrawCredit   brewCredit = new DrawCredit();
    private final PowerMeter   meter      = new PowerMeter();
    /**
     * How well the brew's draw is met, synced so the fire goes out while it waits.
     */
    @Getter
    private       MachinePower power      = MachinePower.IDLE;

    /**
     * Why an athanor with its base and reagents set starts no brew, told by Jade.
     */
    public enum Stall
    {
        NONE, NO_MATCH, LOCKED
    }

    /** Not saved, only told to Jade: why the last look found no brew to start. */
    @Getter
    private Stall stall = Stall.NONE;

    // How often the athanor is heard gathering essence, and the chance each tick of a brew that it bubbles
    private static final int   GATHER_SOUND_TICKS = 20;
    private static final float BUBBLE_CHANCE      = 1 / 40F;
    private long gatheredSoundAt = -GATHER_SOUND_TICKS;

    /**
     * The client's sounds, installed by the client registrar so the server never loads them.
     */
    public static Consumer<AthanorTile> clientSounds = tile ->
    {
    };

    public AthanorTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.ATHANOR, pos, state);
    }

    @Override
    public void setLevel(Level world)
    {
        super.setLevel(world);

        // Called on world load
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);

        stack = tag.read("stack", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        brewing = tag.getBooleanOr("brewing", false);
        progress = tag.getIntOr("progress", 0);
        recipeId = tag.read("recipe", Identifier.CODEC).orElse(null);
        ticket = tag.read("works_ticket", UUIDUtil.CODEC).orElse(null);
        brewed = tag.getBooleanOr("brewed", false);
        power = MachinePower.byOrdinal(tag.getIntOr("power", 0));
        meter.restore(power);

        gathered.clear();
        tag.read("gathered", GATHERED_CODEC).orElse(Map.of()).forEach((id, amount) ->
        {
            if (EssenceRegistry.ESSENCE_REGISTRY != null && EssenceRegistry.ESSENCE_REGISTRY.containsKey(id) && amount > 0)
                gathered.put(EssenceRegistry.ESSENCE_REGISTRY.getValue(id), amount);
        });

        // Kept before the brew's ticket too, so a reload while an Officiant lays the crucibles keeps it
        reserveKey = tag.read("reserve_key", net.voxelindustry.voidheart.common.content.hoard.HoardKey.CODEC).orElse(null);
        reserveDrawn.clear();
        if (ticket != null)
            tag.read("reserve_drawn", GATHERED_CODEC).orElse(Map.of()).forEach((id, amount) ->
            {
                if (EssenceRegistry.ESSENCE_REGISTRY != null && EssenceRegistry.ESSENCE_REGISTRY.containsKey(id) && amount > 0)
                    reserveDrawn.put(EssenceRegistry.ESSENCE_REGISTRY.getValue(id), amount);
            });

        currentRecipe = null;
        brew = null;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.store("stack", ItemStack.OPTIONAL_CODEC, stack);
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        tag.putBoolean("brewing", brewing);
        tag.putInt("progress", progress);
        if (recipeId != null)
            tag.store("recipe", Identifier.CODEC, recipeId);
        tag.putInt("power", power.ordinal());
        if (ticket != null)
            tag.store("works_ticket", UUIDUtil.CODEC, ticket);
        tag.putBoolean("brewed", brewed);

        var gatheredIds = new LinkedHashMap<Identifier, Integer>();
        gathered.forEach((type, amount) -> gatheredIds.put(type.identifier(), amount));
        tag.store("gathered", GATHERED_CODEC, gatheredIds);
        if (reserveKey != null)
            tag.store("reserve_key", net.voxelindustry.voidheart.common.content.hoard.HoardKey.CODEC, reserveKey);
        if (ticket != null && !reserveDrawn.isEmpty())
        {
            var drawnIds = new LinkedHashMap<Identifier, Integer>();
            reserveDrawn.forEach((type, amount) -> drawnIds.put(type.identifier(), amount));
            tag.store("reserve_drawn", GATHERED_CODEC, drawnIds);
        }

        super.saveAdditional(tag);
    }

    public static void tick(Level world, BlockPos pos, BlockState state, AthanorTile athanor)
    {
        if (athanor.isClient())
        {
            athanor.clientTick();
            return;
        }
        athanor.serverTick();
    }

    /**
     * Sets the base, or takes it back with an empty stack, which stops any brew. Aspects already gathered stay for the next one.
     */
    public void setStack(@Nullable ServerPlayer player, ItemStack stack)
    {
        // An Officiant's brew taken over by hand gives back what it drew from the hoard
        returnReserve();
        this.stack = stack;
        if (player != null)
            owner = player.getUUID();
        // A base set or taken by hand is the player's own, whatever an Officiant laid before
        ticket = null;
        brewed = false;
        // A new base, perhaps set by someone else, is told about afresh
        toldLocked = null;

        failBrewing();
        stall = Stall.NONE;
        if (!stack.isEmpty())
            evaluate();

        setChanged();
        sync();
    }

    /**
     * Sets the base an Officiant lays out last, once its reagents lie in the crucibles, brewing for the owner it works for.
     *
     * @return whether it was set: the athanor must hold no base and run no brew
     */
    public boolean lay(UUID owner, ItemStack base, UUID ticket)
    {
        if (!stack.isEmpty() || brewing)
            return false;
        this.owner = owner;
        this.ticket = ticket;
        brewed = false;
        stack = base;
        toldLocked = null;
        stall = Stall.NONE;
        evaluate();
        setChanged();
        sync();
        return true;
    }

    /**
     * Takes back the product of a finished brew, or nothing while there is none.
     */
    public ItemStack takeBrewed()
    {
        if (!brewed)
            return ItemStack.EMPTY;
        return takeBase();
    }

    /**
     * Takes back whatever base lies inside, stopping any brew, and lets go of the Officiant's mark.
     */
    public ItemStack takeBase()
    {
        returnReserve();
        var taken = stack;
        stack = ItemStack.EMPTY;
        ticket = null;
        brewed = false;
        failBrewing();
        setRecipe(null);
        stall = Stall.NONE;
        setChanged();
        sync();
        return taken;
    }

    /**
     * Whether the base is the finished brew of an Officiant standing under the intake, still waiting for it to take it back to the hoard.
     */
    public boolean isOfficiantsBrew()
    {
        return brewed && ticket != null && level != null
                && level.getBlockEntity(worldPosition.below(2)) instanceof net.voxelindustry.voidheart.common.content.works.OfficiantTile officiant
                && officiant.holds(ticket);
    }

    /**
     * @return the crucibles beside the core, in the order of its sides
     */
    public List<CrucibleTile> crucibles()
    {
        layout = scanLayout();
        var crucibles = new ArrayList<CrucibleTile>();
        for (var side : layout.crucibles())
            if (level.getBlockEntity(worldPosition.relative(side)) instanceof CrucibleTile crucible)
                crucibles.add(crucible);
        return crucibles;
    }

    /**
     * Sets the hoard whose essence reserve the brew an Officiant is about to lay gathers its aspects from first.
     */
    public void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey key)
    {
        if (ticket != null)
            return;
        reserveKey = key;
        reserveDrawn.clear();
        setChanged();
    }

    private net.voxelindustry.voidheart.common.content.hoard.PocketHoard.@Nullable Hoard reserveHoard()
    {
        if (ticket == null || reserveKey == null || !(level instanceof ServerLevel server) || net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(server))
            return null;
        return net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(server.getServer()).of(reserveKey);
    }

    /**
     * Gathers what the brew still lacks out of the hoard's reserve, as far as it holds it.
     */
    private void drawFromReserve()
    {
        var hoard = reserveHoard();
        if (hoard == null || !(level instanceof ServerLevel server))
            return;
        for (var need : AthanorMath.missing(currentRecipe.getAspects(), gathered).entrySet())
        {
            int taken = (int) Math.min(need.getValue(), hoard.extractEssence(need.getKey(), need.getValue()));
            if (taken <= 0)
                continue;
            gathered.merge(need.getKey(), taken, Integer::sum);
            reserveDrawn.merge(need.getKey(), taken, Integer::sum);
            net.voxelindustry.voidheart.common.content.hoard.HoardLogs.essence(server.getServer(), reserveKey, owner, net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.TOOK, need.getKey(), taken);
            gatheredAloud();
            setChanged();
        }
    }

    /**
     * An Officiant's brew taken back unbrewed gives what it drew from the hoard's reserve back there, as far as it is still gathered, and lets go of it.
     */
    private void returnReserve()
    {
        var hoard = brewed ? null : reserveHoard();
        if (hoard != null && level instanceof ServerLevel server)
        {
            reserveDrawn.forEach((aspect, amount) ->
            {
                int back = Math.min(amount, gathered.getOrDefault(aspect, 0));
                if (back <= 0)
                    return;
                hoard.restoreEssence(aspect, back);
                net.voxelindustry.voidheart.common.content.hoard.HoardLogs.essence(server.getServer(), reserveKey, owner, net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.PUT, aspect, back);
                gathered.merge(aspect, -back, Integer::sum);
            });
            gathered.values().removeIf(amount -> amount <= 0);
        }
        reserveDrawn.clear();
        reserveKey = null;
    }

    /**
     * @return whether a brew of the recipe could run now with the reserve of the hoard an Officiant would draw on as well
     */
    public boolean canSupply(AthanorRecipe recipe, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
    {
        var hoard = level instanceof ServerLevel server && !net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(server)
                ? net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(server.getServer()).of(scope) : null;
        return canSupply(recipe, hoard);
    }

    /**
     * Whether a brew of the recipe could run now: void energy reaches the core, and the storages and collectors the intake's and the alembic's relays
     * reach hold the aspects still lacking.
     */
    public boolean canSupply(AthanorRecipe recipe)
    {
        return canSupply(recipe, (net.voxelindustry.voidheart.common.content.hoard.PocketHoard.Hoard) null);
    }

    private boolean canSupply(AthanorRecipe recipe, net.voxelindustry.voidheart.common.content.hoard.PocketHoard.@Nullable Hoard hoard)
    {
        if (!(level instanceof ServerLevel serverLevel) || VoidEnergy.available(serverLevel, worldPosition) <= 0)
            return false;
        var receivers = new ArrayList<BlockPos>(2);
        if (level.getBlockState(worldPosition.below()).is(VoidHeartBlocks.ASPECT_INTAKE))
            receivers.add(worldPosition.below());
        if (level.getBlockState(worldPosition.above()).is(VoidHeartBlocks.ALEMBIC))
            receivers.add(worldPosition.above());
        for (var need : AthanorMath.missing(recipe.getAspects(), gathered).entrySet())
        {
            var storages = new LinkedHashMap<BlockPos, IEssenceReceiver>();
            var collectors = new LinkedHashMap<BlockPos, Long>();
            for (var receiver : receivers)
            {
                RelayNetwork.suppliersOfReceiver(level, receiver, need.getKey()).forEach(storages::putIfAbsent);
                RelayNetwork.collectorsOfReceiver(level, receiver, need.getKey()).forEach((pos, collector) -> collectors.putIfAbsent(pos, (long) collector.storage().amount()));
            }
            long held = RelayNetwork.heldBy(storages.values(), need.getKey()) + collectors.values().stream().mapToLong(Long::longValue).sum();
            if (hoard != null)
                held += hoard.reserve().amountOf(need.getKey());
            if (held < need.getValue())
                return false;
        }
        return true;
    }

    private void serverTick()
    {
        if (brewing)
        {
            if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), CHECK_INTERVAL) == 0 && !stillMatches())
            {
                failBrewing();
                sync();
                return;
            }

            var recipe = getCurrentRecipe();
            if (recipe == null)
            {
                failBrewing();
                sync();
                return;
            }

            long need = MachineEnergy.shareOfTick(brewCost(), recipe.getTime(), progress);
            boolean paid = brewCredit.pay(need, amount -> VoidEnergy.draw((ServerLevel) level, worldPosition, amount));
            recordPower(need, brewCredit.lastDrawn());
            if (!paid)
            {
                setChanged();
                return;
            }

            progress++;
            if (level.getRandom().nextFloat() < BUBBLE_CHANCE)
                play(VoidHeartSounds.ATHANOR_BUBBLE, 0.8F + level.getRandom().nextFloat() * 0.4F);
            if (progress >= recipe.getTime())
            {
                // The crucibles to empty are only known once matched again, as after a reload
                if (stillMatches())
                    finishBrewing();
                else
                {
                    failBrewing();
                    sync();
                }
            }
            setChanged();
            return;
        }

        recordPower(0, 0);
        if (stack.isEmpty() || Math.floorMod(level.getGameTime() + worldPosition.asLong(), CHECK_INTERVAL) != 0)
            return;
        evaluate();
    }

    private void recordPower(long want, long got)
    {
        if (!meter.record(want, got))
            return;
        power = meter.state();
        if (brewing)
            setLit(power != MachinePower.UNPOWERED);
        setChanged();
        sync();
    }

    /**
     * Void energy the whole of the current brew draws, more for each refinement. Nothing without a recipe.
     */
    public long brewCost()
    {
        var recipe = getCurrentRecipe();
        if (recipe == null)
            return 0;
        int aspects = recipe.getAspects().values().stream().mapToInt(Integer::intValue).sum();
        var brew = getBrew();
        int refinements = (brew.empowered() ? 1 : 0) + (brew.prolonged() ? 1 : 0) + (brew.remembering() ? 1 : 0);
        return MachineEnergy.brew(aspects, refinements);
    }

    /**
     * What the brew under way draws each tick, on average, or nothing while it isn't brewing.
     */
    public long drawRate()
    {
        var recipe = getCurrentRecipe();
        if (!brewing || recipe == null || recipe.getTime() <= 0)
            return 0;
        return Math.round(brewCost() / (double) recipe.getTime());
    }

    private void clientTick()
    {
        clientSounds.accept(this);
        if (!brewing || power == MachinePower.UNPOWERED)
            return;

        var random = level.getRandom();
        // A weak supply gutters the fire, so a slow brew shows without looking closer
        if (power == MachinePower.WEAK && random.nextFloat() >= WEAK_PARTICLE_SHARE)
            return;
        if (random.nextInt(4) == 0)
            level.addParticle(ParticleTypes.SMOKE, worldPosition.getX() + 0.5 + random.nextGaussian() * 0.06, worldPosition.getY() + 2.0,
                    worldPosition.getZ() + 0.5 + random.nextGaussian() * 0.06, 0, 0.03, 0);
        if (random.nextInt(8) == 0)
            level.addParticle(ParticleTypes.FLAME, worldPosition.getX() + 0.5 + random.nextGaussian() * 0.12, worldPosition.getY() + 0.2,
                    worldPosition.getZ() + 0.5 + random.nextGaussian() * 0.12, 0, 0.01, 0);
    }

    /**
     * The parts around the core as they stand now.
     */
    public AthanorLayout getLayout()
    {
        return layout = scanLayout();
    }

    private AthanorLayout scanLayout()
    {
        return AthanorLayout.scan(worldPosition, pos ->
        {
            var block = level.getBlockState(pos).getBlock();
            if (block == VoidHeartBlocks.ALEMBIC)
                return AthanorLayout.Part.ALEMBIC;
            if (block == VoidHeartBlocks.CRUCIBLE)
                return AthanorLayout.Part.CRUCIBLE;
            if (block == VoidHeartBlocks.ASPECT_INTAKE)
                return AthanorLayout.Part.INTAKE;
            return AthanorLayout.Part.NONE;
        });
    }

    /**
     * @param sources the crucibles the brew empties: one per reagent, in reagent order, then the shards set aside
     */
    private record Match(AthanorRecipe recipe, List<BlockPos> sources, Brew brew)
    {
    }

    @Nullable
    private Match findMatch()
    {
        if (!layout.canBrew() || stack.isEmpty())
            return null;

        var crucibles = new ArrayList<CrucibleTile>();
        for (var side : layout.crucibles())
        {
            if (level.getBlockEntity(worldPosition.relative(side)) instanceof CrucibleTile crucible)
                crucibles.add(crucible);
        }

        boolean refining = mayRefine();
        var vessel = Brews.vesselOf(stack);
        if (vessel != null && !refining)
            return null;
        // A sin-metal flask is a bottle to every recipe, and decides after whether it can hold what that recipe makes
        var base = vessel == null ? stack : new ItemStack(Items.GLASS_BOTTLE);
        var asides = refining
                ? AthanorMath.<CrucibleTile>asides(crucibles, crucible -> crucible.getStack().is(VoidHeartItems.AZURIUM_SHARD),
                crucible -> crucible.getStack().is(VoidHeartItems.RUBRUM_SHARD), crucible -> crucible.getStack().is(VoidHeartItems.MEMORIAM_SHARD))
                : List.of(new int[0]);

        for (var aside : asides)
        {
            var reagents = new ArrayList<>(crucibles);
            var setAside = new ArrayList<CrucibleTile>();
            for (int index : aside)
                setAside.add(crucibles.get(index));
            reagents.removeAll(setAside);
            boolean empowered = setAside.stream().anyMatch(crucible -> crucible.getStack().is(VoidHeartItems.AZURIUM_SHARD));
            boolean prolonged = setAside.stream().anyMatch(crucible -> crucible.getStack().is(VoidHeartItems.RUBRUM_SHARD));
            boolean remembering = setAside.stream().anyMatch(crucible -> crucible.getStack().is(VoidHeartItems.MEMORIAM_SHARD));

            for (var recipe : allRecipes())
            {
                if (!recipe.getBase().match(base))
                    continue;

                var assignment = AthanorMath.matchUnordered(recipe.getReagents(), reagents, crucible -> !crucible.getStack().isEmpty(),
                        (ingredient, crucible) -> ingredient.match(crucible.getStack()));
                if (assignment == null)
                    continue;

                var brew = Brews.brewFor(recipe.getOutput(), empowered, prolonged, remembering, vessel);
                if (brew.isEmpty())
                    continue;

                var sources = new ArrayList<BlockPos>();
                for (int index : assignment)
                    sources.add(reagents.get(index).getBlockPos());
                for (var crucible : setAside)
                    sources.add(crucible.getBlockPos());
                return new Match(recipe, sources, brew.get());
            }
        }
        return null;
    }

    /**
     * Whether whoever set the base knows how to refine a brew.
     */
    private boolean mayRefine()
    {
        if (owner == null || !(level instanceof ServerLevel serverLevel))
            return false;
        return Knowledge.hasCompleted(serverLevel.getServer(), owner, REFINEMENT);
    }

    public Brew getBrew()
    {
        return brew == null ? Brew.PLAIN : brew;
    }

    /**
     * Recipes from data packs live apart from those added in code.
     */
    private static List<AthanorRecipe> allRecipes()
    {
        var recipes = new ArrayList<AthanorRecipe>(VoidHeartRecipes.ATHANOR_CATEGORY.getVanillaRecipes());
        recipes.addAll(VoidHeartRecipes.ATHANOR_CATEGORY.getRecipes());
        return recipes;
    }

    /** Brewing goes on while whoever set the base is away, so their research is read whether or not they are online. */
    private boolean allowed(AthanorRecipe recipe)
    {
        if (Knowledge.lockOf(level.registryAccess(), recipe.getId()).isEmpty())
            return true;
        if (owner == null || !(level instanceof ServerLevel serverLevel))
            return false;
        return Knowledge.canUse(serverLevel.getServer(), owner, recipe.getId());
    }

    /** Tells whoever set the base, if they are about, what a brew still waits for, once each time it becomes the brew that waits. */
    private void tellLocked(AthanorRecipe recipe)
    {
        if (recipe.getId().equals(toldLocked))
            return;
        // Only counted as told once someone heard it, so an owner away when it locked is told on their return
        if (owner != null && level instanceof ServerLevel serverLevel && serverLevel.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer player)
        {
            Knowledge.canUse(player, recipe.getId());
            toldLocked = recipe.getId();
        }
    }

    private void evaluate()
    {
        layout = scanLayout();
        var match = findMatch();
        if (match == null || !allowed(match.recipe()))
        {
            if (match != null)
                tellLocked(match.recipe());
            else
                toldLocked = null;
            stall = match != null ? Stall.LOCKED : unmatchedStall();
            setRecipe(null);
            return;
        }
        toldLocked = null;
        stall = Stall.NONE;

        setRecipe(match.recipe());
        reagentSources = match.sources();
        brew = match.brew();

        if (!AthanorMath.missing(match.recipe().getAspects(), gathered).isEmpty())
            drawFromReserve();
        if (!AthanorMath.missing(match.recipe().getAspects(), gathered).isEmpty())
            drawFromStorages();

        if (AthanorMath.missing(match.recipe().getAspects(), gathered).isEmpty())
            startBrewing();
    }

    /**
     * A sin-metal flask needs the refinement research before any brew matches it; otherwise reagents in a crucible answer no brew.
     */
    private Stall unmatchedStall()
    {
        if (!layout.canBrew() || stack.isEmpty())
            return Stall.NONE;
        if (Brews.vesselOf(stack) != null && !mayRefine())
            return Stall.LOCKED;
        for (var side : layout.crucibles())
        {
            if (level.getBlockEntity(worldPosition.relative(side)) instanceof CrucibleTile crucible && !crucible.getStack().isEmpty())
                return Stall.NO_MATCH;
        }
        return Stall.NONE;
    }

    private void setRecipe(@Nullable AthanorRecipe recipe)
    {
        var id = recipe == null ? null : recipe.getId();
        currentRecipe = recipe;
        if (id == null ? recipeId != null : !id.equals(recipeId))
        {
            recipeId = id;
            setChanged();
            sync();
        }
    }

    /**
     * Storages the relays of the intake or the alembic reach make up what the collectors haven't brought yet.
     */
    private void drawFromStorages()
    {
        var receivers = new ArrayList<BlockPos>(2);
        if (level.getBlockState(worldPosition.below()).is(VoidHeartBlocks.ASPECT_INTAKE))
            receivers.add(worldPosition.below());
        if (level.getBlockState(worldPosition.above()).is(VoidHeartBlocks.ALEMBIC))
            receivers.add(worldPosition.above());
        AthanorMath.missing(currentRecipe.getAspects(), gathered).forEach((aspect, missing) ->
        {
            int needed = Math.min(missing, RelayNetwork.TRANSFER_AMOUNT);
            var storages = new LinkedHashMap<BlockPos, IEssenceReceiver>();
            for (var receiver : receivers)
                RelayNetwork.suppliersOfReceiver(level, receiver, aspect).forEach(storages::putIfAbsent);
            for (var storage : storages.values())
            {
                int taken = storage.extract(aspect, needed);
                if (taken > 0)
                {
                    gathered.merge(aspect, taken, Integer::sum);
                    gatheredAloud();
                }
                needed -= taken;
                if (needed <= 0)
                    break;
            }
        });
        setChanged();
    }

    /**
     * @return how much of the aspect the recipe waiting for its aspects still lacks
     */
    public int missingAspect(EssenceType type)
    {
        if (brewing || currentRecipe == null)
            return 0;
        return AthanorMath.missing(currentRecipe.getAspects(), gathered).getOrDefault(type, 0);
    }

    public int receiveAspect(EssenceType type, int amount)
    {
        int taken = Math.min(amount, missingAspect(type));
        if (taken <= 0)
            return 0;

        gathered.merge(type, taken, Integer::sum);
        gatheredAloud();
        setChanged();
        return taken;
    }

    public Map<EssenceType, Integer> getGathered()
    {
        return Map.copyOf(gathered);
    }

    @Nullable
    public AthanorRecipe getCurrentRecipe()
    {
        if (currentRecipe == null && recipeId != null)
            currentRecipe = VoidHeartRecipes.ATHANOR_CATEGORY.getRecipe(recipeId).orElse(null);
        return currentRecipe;
    }

    private void startBrewing()
    {
        brewing = true;
        progress = 0;
        setLit(power != MachinePower.UNPOWERED);
        play(VoidHeartSounds.ATHANOR_IGNITE, 1);
        setChanged();
        sync();
    }

    /**
     * Stops a brew under way that can't go on, and lets its fire be heard dying. Does nothing while not brewing.
     */
    private void failBrewing()
    {
        if (brewing)
            play(VoidHeartSounds.ATHANOR_FAIL, 1);
        stopBrewing();
    }

    /**
     * Lets essence be heard dripping in as it arrives, at most once a second.
     */
    private void gatheredAloud()
    {
        if (level == null || level.getGameTime() - gatheredSoundAt < GATHER_SOUND_TICKS)
            return;
        gatheredSoundAt = level.getGameTime();
        play(VoidHeartSounds.ATHANOR_GATHER, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    private void play(SoundEvent sound, float pitch)
    {
        if (level instanceof ServerLevel)
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1, pitch);
    }

    private void stopBrewing()
    {
        if (!brewing)
            return;
        brewing = false;
        progress = 0;
        setLit(false);
        setChanged();
    }

    private boolean stillMatches()
    {
        if (getCurrentRecipe() == null)
            return false;

        layout = scanLayout();
        var match = findMatch();
        if (match == null || !match.recipe().getId().equals(currentRecipe.getId()))
            return false;
        // A shard taken away or added mid-brew makes it another brew, which has to start over
        if (brew != null && !match.brew().equals(brew))
            return false;
        reagentSources = match.sources();
        brew = match.brew();
        return true;
    }

    private void finishBrewing()
    {
        var recipe = currentRecipe;
        for (var source : reagentSources)
        {
            if (level.getBlockEntity(source) instanceof CrucibleTile crucible)
                crucible.setStack(ItemStack.EMPTY);
        }

        var left = AthanorMath.consume(gathered, recipe.getAspects());
        gathered.clear();
        gathered.putAll(left);
        // Drunk by the brew, so none of it goes back
        reserveDrawn.clear();
        reserveKey = null;

        var product = recipe.getOutput().copy();
        stack = Brews.apply(product, level instanceof ServerLevel server ? Bowers.steep(server, worldPosition, owner, product, getBrew()) : getBrew());
        brewed = true;
        brew = null;
        brewing = false;
        progress = 0;
        setRecipe(null);
        reagentSources = List.of();
        setLit(false);

        if (level instanceof ServerLevel serverLevel)
        {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 2.0, worldPosition.getZ() + 0.5,
                    12, 0.1, 0.1, 0.1, 0.02);
            play(VoidHeartSounds.ATHANOR_FINISH, 1);
            play(VoidHeartSounds.ATHANOR_FINISH_HISS, 1);
        }

        setChanged();
        sync();
    }

    private void setLit(boolean lit)
    {
        var state = getBlockState();
        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) != lit)
            level.setBlockAndUpdate(worldPosition, state.setValue(BlockStateProperties.LIT, lit));
    }

    /**
     * @return 0 to 1 through the current brew
     */
    public float brewProgress()
    {
        var recipe = getCurrentRecipe();
        return !brewing || recipe == null || recipe.getTime() <= 0 ? 0 : Math.min(1, progress / (float) recipe.getTime());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        // The finished brew of an Officiant's order goes back to it rather than to the ground, so the brew isn't made again
        if (brewed && net.voxelindustry.voidheart.common.content.works.OfficiantTile.handOver(level, pos.below(2), ticket, stack))
            stack = ItemStack.EMPTY;
        else if (level instanceof ServerLevel)
            returnReserve();
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * A failed reactor's pulse undoes the brew so far, which begins again once it has power.
     */
    @Override
    public void struckByPulse()
    {
        if (progress == 0)
            return;
        progress = 0;
        setChanged();
        sync();
    }
}
