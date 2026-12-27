package net.voxelindustry.voidheart.common.content.altar;

import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.mojang.serialization.Codec;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.steamlayer.math.interpolator.Interpolators;
import net.voxelindustry.steamlayer.network.tilesync.PartialSyncedTile;
import net.voxelindustry.steamlayer.network.tilesync.PartialTileSync;
import net.voxelindustry.steamlayer.network.tilesync.TileSyncElement;
import net.voxelindustry.steamlayer.recipe.state.RecipeState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.altar.ring.AccretionRingBlock;
import net.voxelindustry.voidheart.common.content.altar.ring.RingBalance;
import net.voxelindustry.voidheart.common.content.altar.ring.RingLayout;
import net.voxelindustry.voidheart.common.content.athanor.AthanorMath;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.DrawCredit;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.OfferingHarvest;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.pillar.PillarLinkedTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import net.voxelindustry.voidheart.common.content.creation.CreationStrandItem;
import java.util.Objects;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.Random;
import java.util.UUID;

import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidAltarTile extends TileBase implements PartialSyncedTile, PillarLinkedTile, IEssenceReceiver
{
    private static final Codec<Map<EssenceType, Integer>> ASPECTS_CODEC = Codec.unboundedMap(EssenceRegistry.ASPECT_CODEC, Codec.INT);

    public static final int WARMING_TIME = 80;
    public static final int COOLING_TIME = 60;
    public static final int ITEM_EATING_TIME = 60;
    public static final int IDLE_RETRY_TICKS = 10;
    // Shards of an offering thrown up its stream each tick, and how long an ended stream is kept for the client to draw it drawing back
    private static final int STREAM_SHARDS        = 2;
    public static final int  RIBBON_LINGER_TICKS = 12;

    // Fixes Minecraft world.getRandom() being too coherent in certain conditions
    private final Random actualRandom = new Random();

    private AltarRecipe currentRecipe;
    @Getter
    private RecipeState recipeState;

    private int recipeProgress;
    @Getter
    private boolean isCrafting;

    @Getter
    private int warmProgress;
    @Getter
    private int coolProgress;
    private int consumeProgress;

    private int consumingPillarIndex = -1;
    private BlockPos consumingPillarPos = BlockPos.ZERO;
    private ItemStack cachedToConsume = ItemStack.EMPTY;


    /**
     * Essence the rite has drunk so far, given back to the stores it can reach if the rite stops.
     */
    private final Map<EssenceType, Integer> drunk = new HashMap<>();
    /**
     * The part of what the rite has drunk that came out of the hoard's reserve, so only that goes back there if the rite stops.
     */
    private final Map<EssenceType, Integer> reserveDrunk = new HashMap<>();
    /**
     * Essence a stopped rite drank that no store could take back yet. It is offered to the stores again every second and no later rite drinks it;
     * should the altar be broken first, it goes to its owner's pocket reserve if that has room.
     */
    private final Map<EssenceType, Integer> refund = new HashMap<>();
    /** Whose rite the refund was drunk for, kept apart from the altar's owner, which taking the catalyst off clears. */
    private UUID refundOwner;
    /**
     * Whether every ingredient is eaten and the rite waits on its essence, the only time relays may feed the altar.
     */
    private boolean drinking;
    /**
     * The essence the rite drinks, kept on the client, which doesn't know the recipe.
     */
    private Map<EssenceType, Integer> clientDraught = Map.of();
    /**
     * The aspects a drinking rite still needs that no store or collector in its reach holds enough of, worked out every second and told to clients, so
     * a rite waiting on essence that will never come is shown and said, not only seen in the rift's hue.
     */
    @Getter
    private List<EssenceType> thirst = List.of();
    // Far enough back that a rite found thirsting on load is told at once, without the subtraction from game time overflowing as Long.MIN_VALUE would
    private long thirstToldAt = -THIRST_TELL_TICKS;
    private List<EssenceType> thirstLabelOf = List.of();
    private @Nullable Component thirstLabel;

    @Getter
    private ItemStack stack = ItemStack.EMPTY;
    /**
     * Who set the item down, whose research decides whether a recipe can start, online or not.
     */
    @Getter
    @Nullable
    private UUID owner;
    /**
     * The only recipe the altar may run on the item set down, so a rite laid out for one recipe never becomes another sharing its catalyst.
     */
    @Getter
    @Nullable
    private Identifier pinned;
    /**
     * Marks an Officiant's craft laid out here, so its result is told from an item a player set down. Cleared when a hand takes or sets the item.
     */
    @Getter
    @Nullable
    private UUID ticket;

    /**
     * The hoard an Officiant's craft drinks its essence from, beside the stores the relays reach. Cleared with the ticket.
     */
    @Nullable
    private net.voxelindustry.voidheart.common.content.hoard.HoardKey reserveKey;

    private final List<VoidPillarTile> pillars = new ArrayList<>();

    // Only told to Jade: whether the item on the altar is a rite's result, kept so a reload leaves it unblamed
    private boolean resultLying;

    /**
     * How high the Accretion Ring this altar works under stands over it, or 0 for none.
     */
    @Getter
    private int     ringHeight;
    /**
     * Whether its ring gets no void energy at all for a rite under way, which waits until some comes.
     */
    @Getter
    private boolean ringStarved;
    // Whether the ring was paid for on the last tick, so a weak supply slows the essence it draws as it slows the rest
    private boolean ringPaid;
    // Whether the ring's blocks were last set lit
    private boolean ringLit;
    private final DrawCredit ringCredit = new DrawCredit();

    // How often the altar looks for a ring over it
    private static final int RING_CHECK_TICKS = 10;

    private final Collection<Identifier> syncElements = singletonList(AltarCraftingSyncElement.IDENTIFIER);

    // How often the altar is heard drinking while relays feed it, and when it last was, in server game time
    private static final int DRINK_SOUND_TICKS = 20;
    // How often a drinking rite looks for its essence, how often its owner is told again while none is found, and from how far
    private static final int    THIRST_CHECK_TICKS    = 20;
    private static final int    THIRST_TELL_TICKS     = 200;
    private static final double THIRST_TELL_DISTANCE  = 32;
    private long drankSoundAt = -DRINK_SOUND_TICKS;

    /**
     * The client's hum and the lamps it turns, called on each client tick and installed by the client registrar so the server never loads them.
     */
    public static Consumer<VoidAltarTile> clientWork = tile ->
    {
    };

    ////////////
    // CLIENT //
    ////////////

    // How far the ring's light has turned, in radians, and how awake it is from 0 to 1, now and a tick ago
    private static final float RING_IDLE_TURN = 0.006F;
    private static final float RING_WORK_TURN = 0.11F;
    private static final float RING_WAKE_STEP = 0.04F;
    private float ringTurn;
    private float ringTurnBefore;
    private float ringWake;
    private float ringWakeBefore;

    private Vector3f bezierFirstPoint;
    private Vector3f bezierSecondPoint;

    // The streams drawn up into the rift, when it last swallowed one and when it last closed on a finished rite, in client game time
    @Getter
    private final List<AltarRibbon> ribbons = new ArrayList<>();
    @Getter
    private long swallowedAt = -1;
    @Getter
    private long closedAt = -1;
    // What the rite under way, or the last one, drinks most of, kept through its closing so the rift keeps its hue to the end
    @Getter
    @Nullable
    private EssenceType riteAspect;

    @Getter
    private ItemStack clientRecipeOutput = ItemStack.EMPTY;
    @Getter
    private List<ItemStack> clientRecipeToConsume = emptyList();
    /**
     * How many rites the item set down could become that its owner may choose among by sneaking, or zero when it can't be changed any more.
     */
    @Getter
    private int clientChoices;

    public VoidAltarTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.VOID_ALTAR, pos, state);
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
        recipeProgress = tag.getIntOr("recipeProgress", 0);
        warmProgress = tag.getIntOr("warmProgress", 0);
        int previousCoolProgress = coolProgress;
        coolProgress = tag.getIntOr("coolProgress", 0);
        isCrafting = tag.getBooleanOr("isCrafting", false);
        resultLying = tag.getBooleanOr("resultLying", false);
        ringHeight = tag.getIntOr("ring_height", 0);
        ringStarved = tag.getBooleanOr("ring_starved", false);
        // A sync can land on the end of the cooling before the client's own count reaches it, and the rift still closes in its flash
        if (isClient() && previousCoolProgress > 0 && coolProgress == 0 && !isCrafting)
            closedAt = clientTime();

        if (isClient() && tag.read("consumingPillarIndex", Codec.PASSTHROUGH).isPresent())
        {
            int previousConsumingPillarIndex = consumingPillarIndex;

            consumingPillarIndex = tag.getIntOr("consumingPillarIndex", 0);
            consumingPillarPos = BlockPos.of(tag.getLongOr("consumingPillarPos", 0L));
            cachedToConsume = tag.read("cachedToConsumeStack", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);

            boolean changed = previousConsumingPillarIndex != consumingPillarIndex;
            long now = clientTime();
            if (changed && previousConsumingPillarIndex != -1)
            {
                swallowedAt = now;
                endRibbons(now);
            }
            // A new offering gets its stream, and so does one a stopped rite resumes on, whose stream ended when it stopped
            boolean streaming = ribbons.stream().anyMatch(ribbon -> ribbon.endedAt() < 0);
            if (consumingPillarIndex != -1 && isCrafting && (changed || !streaming))
            {
                computeBezier();
                ribbons.add(new AltarRibbon(pillarStreamStart(), bezierFirstPoint, bezierSecondPoint, AltarStreams.riftCenter(getBlockPos()), now, -1));
            }
        }

        if (isClient() && !isCrafting)
            endRibbons(clientTime());

        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        pinned = tag.read("pinned", Identifier.CODEC).orElse(null);
        ticket = tag.read("works_ticket", UUIDUtil.CODEC).orElse(null);
        reserveKey = tag.read("reserve_key", net.voxelindustry.voidheart.common.content.hoard.HoardKey.CODEC).orElse(null);
        drunk.clear();
        drunk.putAll(tag.read("drunk", ASPECTS_CODEC).orElse(Map.of()));
        reserveDrunk.clear();
        reserveDrunk.putAll(tag.read("reserve_drunk", ASPECTS_CODEC).orElse(Map.of()));
        refund.clear();
        refund.putAll(tag.read("refund", ASPECTS_CODEC).orElse(Map.of()));
        refundOwner = tag.read("refund_owner", UUIDUtil.CODEC).orElse(null);
        // A rite saved while it drained skulls, before recipes took Offering instead of experience, counts what it drained as Offering drunk
        int legacyExperience = tag.getIntOr("experienceConsumed", 0);
        if (legacyExperience > 0 && EssenceRegistry.OFFERING != null)
            drunk.merge(EssenceRegistry.OFFERING, (int) OfferingHarvest.priceOf(legacyExperience), Integer::sum);
        clientDraught = tag.read("draught", ASPECTS_CODEC).orElse(Map.of());
        thirst = tag.read("thirst", EssenceRegistry.ASPECT_CODEC.listOf()).orElse(List.of());
        // Sent while it cools, so a client that comes upon the rift closing still sees it in its rite's hue
        tag.read("rite_aspect", EssenceRegistry.ASPECT_CODEC).ifPresent(aspect -> riteAspect = aspect);

        if (isServer())
        {
            if (isCrafting)
            {
                // The saved state names its recipe, since several can share a catalyst
                var savedState = RecipeState.load(VoidHeartRecipes.ALTAR_CATEGORY, tag.childOrEmpty("recipeState"));
                if (savedState != null && savedState.getRecipe() instanceof AltarRecipe savedRecipe)
                {
                    currentRecipe = savedRecipe;
                    recipeState = savedState;
                }
                else
                {
                    if (currentRecipe == null)
                        retrieveCurrentRecipe();

                    if (currentRecipe != null)
                    {
                        RecipeState recipeState = currentRecipe.createState();
                        recipeState.load(tag.childOrEmpty("recipeState"));
                        this.recipeState = recipeState;
                    }
                    else
                        stopCrafting();
                }
            }
            else if (recipeState != null)
                recipeState = null;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.store("stack", ItemStack.OPTIONAL_CODEC, stack);
        tag.putInt("recipeProgress", recipeProgress);
        tag.putInt("warmProgress", warmProgress);
        tag.putInt("coolProgress", coolProgress);
        tag.putBoolean("isCrafting", isCrafting);
        tag.putBoolean("resultLying", resultLying);
        tag.putInt("ring_height", ringHeight);
        tag.putBoolean("ring_starved", ringStarved);

        if (isServer())
        {
            tag.putInt("consumingPillarIndex", consumingPillarIndex);
            tag.putLong("consumingPillarPos", consumingPillarPos.asLong());
            tag.store("cachedToConsumeStack", ItemStack.OPTIONAL_CODEC, cachedToConsume);
        }
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        if (pinned != null)
            tag.store("pinned", Identifier.CODEC, pinned);
        if (ticket != null)
            tag.store("works_ticket", UUIDUtil.CODEC, ticket);
        if (reserveKey != null)
            tag.store("reserve_key", net.voxelindustry.voidheart.common.content.hoard.HoardKey.CODEC, reserveKey);
        if (!drunk.isEmpty())
            tag.store("drunk", ASPECTS_CODEC, Map.copyOf(drunk));
        if (!reserveDrunk.isEmpty())
            tag.store("reserve_drunk", ASPECTS_CODEC, Map.copyOf(reserveDrunk));
        if (!refund.isEmpty())
            tag.store("refund", ASPECTS_CODEC, Map.copyOf(refund));
        if (!refund.isEmpty() && refundOwner != null)
            tag.store("refund_owner", UUIDUtil.CODEC, refundOwner);
        if (isServer() && currentRecipe != null && !currentRecipe.getAspects().isEmpty())
            tag.store("draught", ASPECTS_CODEC, currentRecipe.getAspects());
        if (!thirst.isEmpty())
            tag.store("thirst", EssenceRegistry.ASPECT_CODEC.listOf(), thirst);
        if (!isCrafting && coolProgress > 0 && riteAspect != null)
            tag.store("rite_aspect", EssenceRegistry.ASPECT_CODEC, riteAspect);

        if (isCrafting && recipeState != null)
            recipeState.save(tag.child("recipeState"));

        super.saveAdditional(tag);
    }

    /**
     * The client doesn't know what its player researched, so on locked recipes it waits for the server to start the craft rather than predict it.
     *
     * @param player the hand setting the item down, told what research is missing, or null for a quiet check of the owner's research
     */
    private boolean canStart(@Nullable Player player, AltarRecipe recipe)
    {
        if (player instanceof ServerPlayer serverPlayer)
            return Knowledge.canUse(serverPlayer, recipe.getId());
        if (getLevel() instanceof ServerLevel serverLevel)
            return owner != null && Knowledge.canUse(serverLevel.getServer(), owner, recipe.getId());
        return Knowledge.lockOf(getLevel().registryAccess(), recipe.getId()).isEmpty();
    }

    public void setStack(Player player, ItemStack stack)
    {
        // A rite stopped by taking its catalyst off settles while the altar still knows whose it was
        if (stack.isEmpty() && isCrafting)
            failCrafting();
        this.stack = stack;
        owner = stack.isEmpty() ? null : player.getUUID();
        pinned = null;
        ticket = null;
        reserveKey = null;
        resultLying = false;

        if (!stack.isEmpty())
        {
            searchPillars();
            if (pillars.size() == 8)
                tryStart(player);
            else
                player.sendOverlayMessage(Component.translatable(MODID + ".altar.missing_pillars", 8 - pillars.size()));
        }

        setChanged();
        sync();
        if (isServer())
            PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
    }

    /**
     * Every rite the item set down could become, in a fixed order. Where a rite asks for this exact item, components and all, such as a Fouled bundle, the
     * rites taking the plain item are left out, so its habit is never lost to them.
     */
    public List<AltarRecipe> choices()
    {
        if (stack.isEmpty())
            return List.of();
        var candidates = AltarIngredients.recipesFor(stack).filter(recipe -> recipe.changes(stack)).toList();
        boolean exact = candidates.stream().anyMatch(AltarRecipe::hasComponentCatalyst);
        return candidates.stream()
                .filter(recipe -> !exact || recipe.hasComponentCatalyst() || recipe.hasTagCatalyst())
                .sorted(java.util.Comparator.comparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    /**
     * The rite's own name when it gives back the same item changed, such as a sin infused into a weapon, else the name of what it makes.
     */
    private Component riteName(AltarRecipe recipe)
    {
        var result = recipe.resultFor(stack);
        if (result.is(stack.getItem()))
            return Component.translatable(MODID + ".altar.rite." + recipe.getId().getPath().replaceFirst("^altar/", ""));
        // Not its hover name: a result made from the catalyst keeps the name a player gave it
        return result.getItemName();
    }

    /**
     * Whether the rite may still be changed: a player's item, nothing yet eaten, drunk or drained for it.
     */
    private boolean canChoose()
    {
        return !stack.isEmpty() && ticket == null && consumingPillarIndex == -1 && cachedToConsume.isEmpty()
                && drunk.isEmpty() && (recipeState == null || recipeState.getIngredientsConsumed(ItemStack.class).isEmpty());
    }

    /**
     * Turns the altar to the next rite its item could become that its owner may perform, and keeps it to that one until the item is taken off.
     *
     * @return false when there is nothing to choose between, or the player isn't the one who set the item down
     */
    public boolean chooseNext(Player player)
    {
        if (!canChoose() || !player.getUUID().equals(owner))
            return false;
        var usable = choices().stream().filter(recipe -> canStart(player, recipe)).toList();
        if (usable.size() < 2)
            return false;

        var current = currentRecipe != null ? currentRecipe.getId() : pinned;
        int index = -1;
        for (int i = 0; i < usable.size(); i++)
        {
            if (usable.get(i).getId().equals(current))
                index = i;
        }
        var next = usable.get((index + 1) % usable.size());
        pinned = next.getId();

        if (isCrafting)
        {
            currentRecipe = next;
            recipeState = next.createState();
        }
        else
        {
            searchPillars();
            if (pillars.size() == 8)
                tryStart(player);
        }

        player.sendOverlayMessage(Component.translatable(MODID + ".altar.rite_chosen", riteName(next)));
        setChanged();
        sync();
        PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
        return true;
    }

    /**
     * @return the essence a stopped rite drank that no store has taken back yet, for tests
     */
    public Map<EssenceType, Integer> pendingRefund()
    {
        return Map.copyOf(refund);
    }

    /**
     * Whether nothing is set on the altar, so a rite can be laid out on it.
     */
    public boolean isVacant()
    {
        return stack.isEmpty() && !isCrafting;
    }

    /**
     * Sets an item down in someone's name with no hand involved, for one recipe only. The rite starts at once and waits for any ingredients not yet laid,
     * even one whose catalyst is a whole tag.
     *
     * @return false when the altar already holds something
     */
    public boolean layCatalyst(UUID owner, ItemStack catalyst, Identifier recipe)
    {
        return layCatalyst(owner, catalyst, recipe, null);
    }

    /**
     * @param ticket marks an Officiant's craft, kept with its result until taken
     */
    public boolean layCatalyst(UUID owner, ItemStack catalyst, Identifier recipe, @Nullable UUID ticket)
    {
        if (!isVacant() || catalyst.isEmpty())
            return false;

        stack = catalyst.copyWithCount(1);
        this.owner = owner;
        pinned = recipe;
        this.ticket = ticket;
        resultLying = false;

        searchPillars();
        if (pillars.size() == 8)
            tryStart(null);

        setChanged();
        sync();
        return true;
    }

    /**
     * @return what the altar holds once no rite runs on it, its result or an item that never started, now taken off
     */
    public ItemStack takeResult()
    {
        if (isCrafting || stack.isEmpty())
            return ItemStack.EMPTY;

        var taken = stack;
        stack = ItemStack.EMPTY;
        owner = null;
        pinned = null;
        ticket = null;
        reserveKey = null;
        resultLying = false;
        setChanged();
        sync();
        return taken;
    }

    private boolean tryStart(@Nullable Player player)
    {
        retrieveCurrentRecipe();
        if (currentRecipe != null && !canStart(player, currentRecipe))
            currentRecipe = null;

        if (currentRecipe == null)
            return false;

        startCrafting();
        recipeState = currentRecipe.createState();

        if (isServer())
            PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
        return true;
    }

    /**
     * A recipe still waiting for its first ingredient gives way to another recipe for the same item whose ingredients are all laid, such as a sword set down
     * for the Avenging Reach before the ingots of a sin were laid.
     */
    private void yieldToLaidRecipe()
    {
        if (owner == null || pinned != null || getLevel().getGameTime() % IDLE_RETRY_TICKS != 0 || consumingPillarIndex != -1 || !cachedToConsume.isEmpty())
            return;
        if (recipeState == null || !recipeState.getIngredientsConsumed(ItemStack.class).isEmpty())
            return;

        var pillarStacks = pillars.stream().map(VoidPillarTile::getStack).toList();
        if (ingredientsLaid(currentRecipe, pillarStacks))
            return;

        var laid = AltarIngredients.recipesFor(stack)
                .filter(recipe -> recipe != currentRecipe && recipe.changes(stack) && ingredientsLaid(recipe, pillarStacks) && canStart(null, recipe))
                .findFirst();
        if (laid.isEmpty())
            return;

        currentRecipe = laid.get();
        recipeState = currentRecipe.createState();
        PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
        setChanged();
    }

    /**
     * An idle altar holding an item wakes once the ingredients of a recipe for it are laid on the pillars, as if the item were set down again.
     */
    private void retryIdleStart()
    {
        if (owner == null || stack.isEmpty() || coolProgress > 0 || getLevel().getGameTime() % IDLE_RETRY_TICKS != 0)
            return;

        searchPillars();
        if (pillars.size() != 8)
            return;

        var pillarStacks = pillars.stream().map(VoidPillarTile::getStack).toList();
        var laid = pinnedTo(AltarIngredients.recipesFor(stack).toList(), pinned).stream()
                .filter(recipe -> recipe.changes(stack) && ingredientsLaid(recipe, pillarStacks))
                .findFirst();
        if (laid.isEmpty() || !tryStart(null))
            return;

        setChanged();
        sync();
    }

    public static void tick(Level world, BlockPos pos, BlockState state, VoidAltarTile altar)
    {
        if (altar.isClient())
        {
            altar.playParticleEffects();
            altar.turnRing();
            clientWork.accept(altar);

            if (altar.isCrafting && !altar.ringStarved && altar.warmProgress < WARMING_TIME)
                altar.warmProgress++;
            if (altar.isCrafting)
                altar.riteAspect = altar.drinkAspect();

            if (altar.coolProgress > 0)
            {
                altar.coolProgress--;
                if (altar.coolProgress == 0 && !altar.isCrafting)
                    altar.closedAt = world.getGameTime();
            }
            altar.ribbons.removeIf(ribbon -> ribbon.endedAt() >= 0 && world.getGameTime() - ribbon.endedAt() > RIBBON_LINGER_TICKS);

            return;
        }

        if (altar.coolProgress > 0)
        {
            altar.coolProgress--;
            if (altar.coolProgress == 0 && !altar.isCrafting)
                altar.play(VoidHeartSounds.ALTAR_CLOSE, 1);
        }

        if (!altar.refund.isEmpty() && world.getGameTime() % 20 == 0)
            altar.returnRefund();

        if (world.getGameTime() % 20 == 0)
            altar.settleStrands(world.getGameTime());

        if (world.getGameTime() % RING_CHECK_TICKS == 0)
            altar.checkRing();
        altar.lightRing();

        if (!altar.isCrafting)
        {
            altar.setRingStarved(false);
            altar.retryIdleStart();
            return;
        }

        if (altar.currentRecipe == null)
        {
            altar.failCrafting();
            altar.sync();
            return;
        }

        if (!altar.payRing())
        {
            // The client counts the warming by itself, and would run ahead of a rite a weak supply slows
            if (!altar.ringStarved && altar.warmProgress < WARMING_TIME)
                altar.sync();
            return;
        }

        if (altar.warmProgress < WARMING_TIME)
        {
            altar.warmProgress++;
            altar.setChanged();
            return;
        }

        if (altar.consumeProgress == 0 && altar.pillars.size() != 8)
            altar.refreshPillars();

        altar.yieldToLaidRecipe();

        altar.computeConsumeAction();
        altar.computeCraftFinalization();
        altar.sync();
    }

    /**
     * Looks for an Accretion Ring over the altar, taking the one it finds and letting go of one no longer whole. A ring whose chunks aren't all loaded
     * is left as it was.
     */
    public void checkRing()
    {
        if (!(getLevel() instanceof ServerLevel server) || isRemoved()
                || !server.hasChunksAt(getBlockPos().offset(-RingLayout.REACH, 0, -RingLayout.REACH), getBlockPos().offset(RingLayout.REACH, 0, RingLayout.REACH)))
            return;
        int found = RingLayout.find(ringHeight, this::isRingPart, offset -> server.getBlockState(getBlockPos().offset(offset)).is(VoidHeartBlocks.VOID_ALTAR));
        if (found == ringHeight)
        {
            // A block put in another's place within the ring, or a light left on over a reload, takes its part again
            if (found > 0)
                setRing(true);
            return;
        }

        releaseRing();
        ringHeight = found;
        if (found > 0)
        {
            setRing(true);
            playAtRing(VoidHeartSounds.ACCRETION_RING_FORM, found);
        }
        setChanged();
        sync();
    }

    /**
     * Whether a ring block stands there that no other altar's ring holds.
     */
    private boolean isRingPart(BlockPos offset)
    {
        var pos = getBlockPos().offset(offset);
        var state = getLevel().getBlockState(pos);
        if (!(state.getBlock() instanceof AccretionRingBlock))
            return false;
        var holder = AccretionRingBlock.holder(getLevel(), pos, state);
        return holder == null || holder == this;
    }

    private void releaseRing()
    {
        if (ringHeight == 0)
            return;
        setRing(false);
        playAtRing(VoidHeartSounds.ACCRETION_RING_PART, ringHeight);
        ringHeight = 0;
        ringPaid = false;
        ringLit = false;
        // With no ring left to power, the rite goes on at the altar's own pace
        ringStarved = false;
    }

    private void setRing(boolean formed)
    {
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
        {
            var pos = getBlockPos().offset(RingLayout.offset(piece)).above(ringHeight);
            if (!getLevel().isLoaded(pos))
                continue;
            var state = getLevel().getBlockState(pos);
            if (!(state.getBlock() instanceof AccretionRingBlock))
                continue;
            var shown = state.setValue(AccretionRingBlock.PIECE, formed ? piece : 0).setValue(BlockStateProperties.LIT, formed && ringLit);
            if (shown != state)
                getLevel().setBlock(pos, shown, Block.UPDATE_CLIENTS);
        }
    }

    private void playAtRing(SoundEvent sound, int height)
    {
        getLevel().playSound(null, getBlockPos().above(height), sound, SoundSource.BLOCKS, 1, 1);
    }

    /**
     * The ring is lit while a rite runs under it on power.
     */
    private void lightRing()
    {
        boolean lit = ringHeight > 0 && isCrafting && !ringStarved;
        if (lit == ringLit)
            return;
        ringLit = lit;
        setRing(true);
    }

    /**
     * Pays the ring's void energy for this tick, as long as the rite is moving on. One waiting pays nothing, and so gets nothing of the ring's pull.
     *
     * @return whether the rite may go on this tick, always so without a ring
     */
    private boolean payRing()
    {
        if (ringHeight == 0 || !(getLevel() instanceof ServerLevel server))
            return true;
        boolean moving = warmProgress < WARMING_TIME || consumingPillarIndex != -1 || (drinking && thirst.isEmpty());
        if (!moving)
        {
            ringPaid = false;
            setRingStarved(false);
            return true;
        }
        ringPaid = ringCredit.pay(RingBalance.DRAW_PER_TICK, amount -> VoidEnergy.draw(server, getBlockPos(), amount));
        // A weak supply only slows the rite; starved means nothing came at all
        setRingStarved(!ringPaid && ringCredit.lastDrawn() == 0);
        return ringPaid;
    }

    private void setRingStarved(boolean starved)
    {
        if (starved == ringStarved)
            return;
        ringStarved = starved;
        setChanged();
        sync();
    }

    /**
     * Whether the ring over the altar, if any, has void energy to draw on.
     */
    private boolean hasRingPower()
    {
        return ringHeight == 0 || (getLevel() instanceof ServerLevel server && VoidEnergy.available(server, getBlockPos()) > 0);
    }

    private void turnRing()
    {
        boolean working = ringHeight > 0 && isCrafting && !ringStarved;
        ringWakeBefore = ringWake;
        ringWake = Math.clamp(ringWake + (working ? RING_WAKE_STEP : -RING_WAKE_STEP), 0, 1);
        ringTurnBefore = ringTurn;
        ringTurn += RING_IDLE_TURN + (RING_WORK_TURN - RING_IDLE_TURN) * ringWake;
        if (ringTurn > Mth.TWO_PI)
        {
            ringTurn -= Mth.TWO_PI;
            ringTurnBefore -= Mth.TWO_PI;
        }
    }

    /**
     * @return how far the ring's light has turned, in radians, on the client
     */
    public float ringTurn(float partialTicks)
    {
        return Mth.lerp(partialTicks, ringTurnBefore, ringTurn);
    }

    /**
     * @return how awake the ring is, from 0 at rest to 1 at work, on the client
     */
    public float ringWake(float partialTicks)
    {
        return Mth.lerp(partialTicks, ringWakeBefore, ringWake);
    }

    private void computeCraftFinalization()
    {
        if (consumingPillarIndex != -1 || !cachedToConsume.isEmpty())
            return;

        ItemStack toConsume = getNextItemToEat();

        if (toConsume.isEmpty())
        {
            if (!computeDrink())
                return;

            finishCrafting();
            PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
        }
        else
            cachedToConsume = findItemToConsume(toConsume);
    }

    private void computeConsumeAction()
    {
        if (consumingPillarIndex == -1)
            return;

        if (!AltarIngredients.accepts(pillars.get(consumingPillarIndex).getStack(), cachedToConsume))
        {
            consumeProgress = 0;
            consumingPillarIndex = -1;
            consumingPillarPos = BlockPos.ZERO;
            cachedToConsume = ItemStack.EMPTY;
        }

        if (consumeProgress < RingBalance.eatingTime(ITEM_EATING_TIME, ringHeight > 0))
            consumeProgress++;
        else
        {
            consumeItemStack();
            play(VoidHeartSounds.ALTAR_SWALLOW, varied());
            play(VoidHeartSounds.ALTAR_SWALLOW_GLINT, varied());

            consumeProgress = 0;
            consumingPillarIndex = -1;
            consumingPillarPos = BlockPos.ZERO;
            cachedToConsume = ItemStack.EMPTY;
        }
    }

    /**
     * Once every ingredient is eaten, the relays reaching the altar feed it the rite's essence. Relays route only to a receiver with room, so the altar
     * has room only now.
     *
     * @return true once the recipe's essence is all drunk
     */
    private boolean computeDrink()
    {
        drinkFromReserve();
        drinking = !AthanorMath.missing(currentRecipe.getAspects(), drunk).isEmpty();
        if (!drinking)
            thirst = List.of();
        else if (getLevel().getGameTime() % THIRST_CHECK_TICKS == 0)
            updateThirst();
        return !drinking;
    }

    /**
     * Sets the hoard an Officiant's craft draws its essence from.
     */
    public void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey key)
    {
        reserveKey = key;
        setChanged();
    }

    private net.voxelindustry.voidheart.common.content.hoard.PocketHoard.@Nullable Hoard reserveHoard()
    {
        if (reserveKey == null || !(getLevel() instanceof ServerLevel server) || net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(server))
            return null;
        return net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(server.getServer()).of(reserveKey);
    }

    /**
     * Drinks what the rite still needs out of the hoard's reserve, as far as it holds it.
     */
    private void drinkFromReserve()
    {
        var hoard = reserveHoard();
        if (hoard == null || !(getLevel() instanceof ServerLevel server))
            return;
        for (var need : AthanorMath.missing(currentRecipe.getAspects(), drunk).entrySet())
        {
            int taken = (int) Math.min(need.getValue(), hoard.extractEssence(need.getKey(), need.getValue()));
            if (taken <= 0)
                continue;
            drunk.merge(need.getKey(), taken, Integer::sum);
            reserveDrunk.merge(need.getKey(), taken, Integer::sum);
            net.voxelindustry.voidheart.common.content.hoard.HoardLogs.essence(server.getServer(), reserveKey, owner, net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.TOOK, need.getKey(), taken);
            setChanged();
        }
    }

    /**
     * Looks again for the essence the rite still needs. When none in reach holds enough, the altar is heard drawing on nothing and its owner, if near, is
     * told which essence it lacks, again every few seconds while it waits.
     */
    private void updateThirst()
    {
        var lacking = lacking(currentRecipe, reserveHoard());
        boolean began = thirst.isEmpty() && !lacking.isEmpty();
        if (!lacking.equals(thirst))
        {
            thirst = List.copyOf(lacking);
            setChanged();
        }
        if (thirst.isEmpty())
            return;

        long now = getLevel().getGameTime();
        if (!began && now - thirstToldAt < THIRST_TELL_TICKS)
            return;
        thirstToldAt = now;
        play(VoidHeartSounds.ALTAR_DRAW, 0.5F);
        if (owner != null && getLevel().getPlayerByUUID(owner) instanceof ServerPlayer player
                && player.distanceToSqr(Vec3.atCenterOf(getBlockPos())) <= THIRST_TELL_DISTANCE * THIRST_TELL_DISTANCE)
            player.sendOverlayMessage(Component.translatable(MODID + ".altar.thirst", thirstNames(thirst)).withStyle(ChatFormatting.RED));
    }

    /**
     * @return the line naming what a drinking rite lacks, made again only when that changes so a renderer may ask every frame, or null while it lacks
     * nothing
     */
    @Nullable
    public Component thirstLabel()
    {
        if (thirst.isEmpty())
            return null;
        if (thirstLabel == null || !thirst.equals(thirstLabelOf))
        {
            thirstLabelOf = thirst;
            thirstLabel = Component.translatable(MODID + ".altar.thirst_label", thirstNames(thirst));
        }
        return thirstLabel;
    }

    /**
     * @return the names of some aspects, joined for a line of text
     */
    public static Component thirstNames(List<EssenceType> aspects)
    {
        var names = Component.empty();
        for (int i = 0; i < aspects.size(); i++)
        {
            if (i > 0)
                names.append(", ");
            names.append(aspects.get(i).named());
        }
        return names;
    }

    /**
     * Essence drunk for a rite that did not complete goes back to the stores the altar's relays reach, as far as they have room.
     */
    private void giveBackDrink()
    {
        drinking = false;
        thirst = List.of();
        if (!drunk.isEmpty() && owner != null)
        {
            // Another player's pending refund is settled to their reserve first, so each gets back what their own rite drank. Where no reserve
            // can be reached it stays in the refund, which only ever goes back to the stores around the altar there
            if (!refund.isEmpty() && refundOwner != null && !refundOwner.equals(owner)
                    && !net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(getLevel()))
                refundToReserve();
            refundOwner = owner;
        }
        var hoard = reserveHoard();
        if (hoard != null && getLevel() instanceof ServerLevel server)
        {
            // Only what the reserve gave goes back to it, the rest to the stores it was drunk from
            reserveDrunk.forEach((aspect, amount) ->
            {
                var back = Math.min(amount, drunk.getOrDefault(aspect, 0));
                if (back <= 0)
                    return;
                hoard.restoreEssence(aspect, back);
                net.voxelindustry.voidheart.common.content.hoard.HoardLogs.essence(server.getServer(), reserveKey, owner,
                        net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.PUT, aspect, back);
                drunk.merge(aspect, -back, Integer::sum);
            });
            drunk.values().removeIf(amount -> amount <= 0);
        }
        reserveDrunk.clear();
        drunk.forEach((aspect, amount) -> refund.merge(aspect, amount, Integer::sum));
        drunk.clear();
        returnRefund();
    }

    /**
     * Gives what a stopped rite drank back to the stores the altar's relays reach, keeping what none of them can take for later.
     */
    private void returnRefund()
    {
        if (refund.isEmpty() || !(getLevel() instanceof ServerLevel))
            return;
        var entries = refund.entrySet().iterator();
        while (entries.hasNext())
        {
            var entry = entries.next();
            var aspect = entry.getKey();
            int left = entry.getValue();
            for (var store : RelayNetwork.storesWithRoomOfReceiver(getLevel(), getBlockPos(), aspect).values())
            {
                left -= store.receive(aspect, Math.min(left, store.spaceFor(aspect)));
                if (left <= 0)
                    break;
            }
            if (left <= 0)
                entries.remove();
            else
                entry.setValue(left);
        }
        setChanged();
    }

    /**
     * The altar is going: what is still owed goes to the pocket reserve of whoever's rite drank it, all of it.
     */
    private void refundToReserve()
    {
        var to = refundOwner != null ? refundOwner : owner;
        if (!refund.isEmpty() && to != null && getLevel() instanceof ServerLevel server
                && !net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(server))
        {
            // All of it, past the reserve's room if need be: the reserve keeps it and only refuses more until there is room
            var hoard = net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(server.getServer()).of(to);
            refund.forEach((aspect, amount) -> hoard.restoreEssence(aspect, amount));
        }
        refund.clear();
        refundOwner = null;
    }

    /**
     * Whether the stores and collectors the altar's relays reach, or that see it straight, hold the essence a rite still needs, so its ingredients are never laid for a rite that would wait.
     */
    public boolean canSupply(AltarRecipe recipe)
    {
        return hasRingPower() && lacking(recipe, reserveHoard()).isEmpty();
    }

    /**
     * @return whether the rite could be paid with the reserve of a hoard an Officiant would draw on as well
     */
    public boolean canSupply(AltarRecipe recipe, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
    {
        return hasRingPower() && lacking(recipe, getLevel() instanceof ServerLevel server && !net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(server)
                ? net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(server.getServer()).of(scope) : null).isEmpty();
    }

    /**
     * @return the aspects a rite still needs that the stores and collectors in the altar's reach don't hold enough of together
     */
    private List<EssenceType> lacking(AltarRecipe recipe, net.voxelindustry.voidheart.common.content.hoard.PocketHoard.@Nullable Hoard hoard)
    {
        var already = recipe == currentRecipe ? drunk : Map.<EssenceType, Integer>of();
        var lacking = new ArrayList<EssenceType>();
        for (var need : AthanorMath.missing(recipe.getAspects(), already).entrySet())
        {
            long held = RelayNetwork.heldBy(RelayNetwork.suppliersOfReceiver(getLevel(), getBlockPos(), need.getKey()).values(), need.getKey());
            for (var collector : RelayNetwork.collectorsOfReceiver(getLevel(), getBlockPos(), need.getKey()).values())
                held += collector.storage().amount();
            if (hoard != null)
                held += hoard.reserve().amountOf(need.getKey());
            if (held < need.getValue())
                lacking.add(need.getKey());
        }
        lacking.sort(java.util.Comparator.comparing(aspect -> aspect.identifier().toString()));
        return lacking;
    }

    /**
     * @return the essence the rite drinks, on either side
     */
    public Map<EssenceType, Integer> getDraught()
    {
        if (isClient())
            return clientDraught;
        return currentRecipe == null ? Map.of() : currentRecipe.getAspects();
    }

    public Map<EssenceType, Integer> getDrunk()
    {
        return Map.copyOf(drunk);
    }

    /**
     * @return how much of the rite's essence is drunk, from 0 to 1
     */
    public float drinkFill()
    {
        var draught = getDraught();
        var needed = draught.values().stream().mapToInt(Integer::intValue).sum();
        if (needed == 0)
            return 0;
        var had = draught.entrySet().stream().mapToInt(entry -> Math.min(entry.getValue(), drunk.getOrDefault(entry.getKey(), 0))).sum();
        return had / (float) needed;
    }

    /**
     * @return the aspect the rite drinks most of, or null when it drinks none
     */
    @Nullable
    public EssenceType drinkAspect()
    {
        return getDraught().entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        if (!drinking || currentRecipe == null || ringStarved)
            return 0;
        return AthanorMath.missing(currentRecipe.getAspects(), drunk).getOrDefault(type, 0);
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;

        drunk.merge(type, taken, Integer::sum);
        setChanged();
        if (level != null && level.getGameTime() - drankSoundAt >= DRINK_SOUND_TICKS)
        {
            drankSoundAt = level.getGameTime();
            play(VoidHeartSounds.ALTAR_DRINK, varied());
        }
        return taken;
    }

    @Override
    public int pull()
    {
        return ringHeight > 0 && ringPaid ? RingBalance.SPEED : 1;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    private void playParticleEffects()
    {
        if (!stack.isEmpty() && isCrafting)
        {
            if (warmProgress < WARMING_TIME)
            {
                getLevel().addParticle(new AltarVoidParticleEffect(0.05 + 0.05 * Interpolators.EXP_IN.apply(warmProgress / (float) WARMING_TIME)),
                        getBlockPos().getX() + 0.5 + this.actualRandom.nextGaussian(),
                        getBlockPos().getY() + 3 + this.actualRandom.nextGaussian(),
                        getBlockPos().getZ() + 0.5 + this.actualRandom.nextGaussian(),
                        getBlockPos().getX() + 0.5,
                        getBlockPos().getY() + 3,
                        getBlockPos().getZ() + 0.5);
            }

            var rift = AltarStreams.riftCenter(getBlockPos());

            // The curve is only worked out once a sync shows the rite eating, which may come a tick after the client starts it
            if (consumingPillarIndex != -1 && bezierFirstPoint != null)
            {
                for (int index = 0; index < STREAM_SHARDS; index++)
                {
                    getLevel().addParticle(new AltarItemParticleEffect(cachedToConsume, bezierFirstPoint, bezierSecondPoint),
                            consumingPillarPos.getX() + 0.5,
                            consumingPillarPos.getY() + 1 + 4 / 16D,
                            consumingPillarPos.getZ() + 0.5,
                            rift.x(), rift.y(), rift.z());
                }
            }

        }

        if (coolProgress == 1)
        {
            for (int index = 0; index < 16; index++)
            {
                getLevel().addParticle(new AltarVoidParticleEffect(0.08),
                        getBlockPos().getX() + 0.5,
                        getBlockPos().getY() + 3,
                        getBlockPos().getZ() + 0.5,
                        getBlockPos().getX() + 0.5 + getLevel().getRandom().nextGaussian(),
                        getBlockPos().getY() + 3 + getLevel().getRandom().nextGaussian(),
                        getBlockPos().getZ() + 0.5 + getLevel().getRandom().nextGaussian());
            }
        }
    }

    /**
     * Strands of creation laid on the pillars, or set on the altar before a rite takes them, come undone there as anywhere, so a pillar is no shelf
     * that keeps them.
     */
    private void settleStrands(long now)
    {
        if (!isCrafting && pillars.size() != 8)
            searchPillars();
        for (var pillar : pillars)
        {
            var laid = pillar.getStack();
            if (CreationStrandItem.isSpent(laid, now))
                pillar.setStack(CreationStrandItem.settle(laid, now));
        }
        if (!isCrafting && CreationStrandItem.isSpent(stack, now))
        {
            stack = CreationStrandItem.settle(stack, now);
            setChanged();
            sync();
        }
    }

    private void retrieveCurrentRecipe()
    {
        var pillarStacks = pillars.stream().map(VoidPillarTile::getStack).toList();
        var candidates = pinnedTo(AltarIngredients.recipesFor(stack).toList(), pinned);
        // A rite chosen by name waits for its ingredients even when it takes a whole tag of catalysts
        if (pinned != null && candidates.size() == 1 && candidates.getFirst().changes(stack))
            currentRecipe = candidates.getFirst();
        else
            currentRecipe = chooseRecipe(candidates, stack, pillarStacks);
    }

    /**
     * @return only the pinned recipe among the candidates, or all of them when nothing is pinned
     */
    public static List<AltarRecipe> pinnedTo(List<AltarRecipe> candidates, @Nullable Identifier pinned)
    {
        if (pinned == null)
            return candidates;
        return candidates.stream().filter(recipe -> recipe.getId().equals(pinned)).toList();
    }

    /**
     * Several recipes can take the same catalyst, so the one whose ingredients all wait on the pillars is chosen. Without one, a recipe for that exact catalyst
     * starts and waits for its ingredients, while a recipe taking a whole tag of catalysts, such as a sin for any weapon, waits until its ingredients are laid.
     * A recipe that would give back its catalyst unchanged never starts. A recipe asking for a catalyst with exact components, such as a Fouled bundle, is
     * tried before one taking that item however it is, so the bundle's habit isn't lost to the plain recipe.
     */
    public static AltarRecipe chooseRecipe(List<AltarRecipe> candidates, ItemStack catalyst, List<ItemStack> pillarStacks)
    {
        var ordered = new java.util.ArrayList<>(candidates);
        ordered.sort(java.util.Comparator.comparing(recipe -> !recipe.hasComponentCatalyst()));
        AltarRecipe waiting = null;
        for (var recipe : ordered)
        {
            if (!recipe.changes(catalyst))
                continue;
            if (ingredientsLaid(recipe, pillarStacks))
                return recipe;
            if (waiting == null && !recipe.hasTagCatalyst())
                waiting = recipe;
        }
        return waiting;
    }

    private static boolean ingredientsLaid(AltarRecipe recipe, List<ItemStack> pillarStacks)
    {
        var inputs = recipe.getRecipeInputs(ItemStack.class);
        var used = new boolean[pillarStacks.size()];
        for (int index = 1; index < inputs.size(); index++)
        {
            var wanted = inputs.get(index).getRaw();
            var found = false;
            for (int pillar = 0; pillar < pillarStacks.size() && !found; pillar++)
            {
                if (!used[pillar] && AltarIngredients.accepts(pillarStacks.get(pillar), wanted))
                {
                    used[pillar] = true;
                    found = true;
                }
            }
            if (!found)
                return false;
        }
        return true;
    }

    public int foundPillars()
    {
        return pillars.size();
    }

    /**
     * Why an item set on the altar does nothing, told by Jade.
     */
    public enum Stall
    {
        NONE, PILLARS, NO_RITE, RESEARCH, INGREDIENTS, ITEM, ESSENCE, POWER
    }

    /**
     * @return why the item on the altar waits, worked out on the server from what the last tick left
     */
    public Stall stall()
    {
        if (stack.isEmpty() || coolProgress > 0 || !(getLevel() instanceof ServerLevel))
            return Stall.NONE;

        if (isCrafting)
        {
            if (ringStarved)
                return Stall.POWER;
            if (currentRecipe == null || recipeState == null || warmProgress < WARMING_TIME)
                return Stall.NONE;
            var next = getNextItemToEat();
            if (!next.isEmpty())
                return consumingPillarIndex == -1 && cachedToConsume.isEmpty() ? Stall.ITEM : Stall.NONE;
            return drinking && !thirst.isEmpty() ? Stall.ESSENCE : Stall.NONE;
        }

        if (resultLying)
            return Stall.NONE;
        if (pillars.size() != 8)
            return Stall.PILLARS;
        var candidates = pinnedTo(choices(), pinned);
        if (candidates.isEmpty())
            return Stall.NO_RITE;
        if (candidates.stream().noneMatch(recipe -> canStart(null, recipe)))
            return Stall.RESEARCH;
        return Stall.INGREDIENTS;
    }

    /**
     * @return the ingredient the rite waits to find on a pillar, or empty when it waits for none
     */
    public ItemStack awaitedItem()
    {
        if (!isCrafting || recipeState == null)
            return ItemStack.EMPTY;
        return getNextItemToEat();
    }

    /**
     * @return the pillars standing around the altar now, looked for afresh
     */
    public List<VoidPillarTile> pillarsAround()
    {
        searchPillars();
        return List.copyOf(pillars);
    }

    public void searchPillars()
    {
        pillars.clear();
        BlockPos.MutableBlockPos searchPos = getBlockPos().mutable();

        searchPos.setWithOffset(getBlockPos(), -1, 0, 3);
        findPillar(searchPos);

        searchPos.setWithOffset(getBlockPos(), 1, 0, 3);
        findPillar(searchPos);

        searchPos.setWithOffset(getBlockPos(), 1, 0, -3);
        findPillar(searchPos);

        searchPos.setWithOffset(getBlockPos(), -1, 0, -3);
        findPillar(searchPos);


        searchPos.setWithOffset(getBlockPos(), 3, 0, -1);
        findPillar(searchPos);

        searchPos.setWithOffset(getBlockPos(), 3, 0, 1);
        findPillar(searchPos);

        searchPos.setWithOffset(getBlockPos(), -3, 0, -1);
        findPillar(searchPos);

        searchPos.setWithOffset(getBlockPos(), -3, 0, 1);
        findPillar(searchPos);
    }

    private void findPillar(BlockPos pos)
    {
        if (level.getBlockState(pos).getBlock() != VoidHeartBlocks.VOID_PILLAR)
            return;

        var pillar = level.getBlockEntity(pos, VoidHeartTiles.VOID_PILLAR);
        if (pillar.isEmpty())
            return;

        if (isCrafting)
            pillar.get().addAltar(getBlockPos());

        pillars.add(pillar.get());
    }

    @Override
    public void removePillar(VoidPillarTile pillar)
    {
        if (consumingPillarIndex == pillars.indexOf(pillar))
        {
            consumingPillarIndex = -1;
            cachedToConsume = ItemStack.EMPTY;
        }

        pillars.remove(pillar);
    }

    private void startCrafting()
    {
        isCrafting = true;
        play(VoidHeartSounds.ALTAR_IGNITE, 1);

        if (!getBlockState().getValue(BlockStateProperties.LIT))
            getLevel().setBlockAndUpdate(getBlockPos(), getBlockState().setValue(BlockStateProperties.LIT, true));

        pillars.forEach(pillar -> pillar.addAltar(getBlockPos()));

        warmProgress = 0;
        resultLying = false;
    }

    /**
     * Stops a rite that could not finish, and lets it be heard guttering out.
     */
    private void failCrafting()
    {
        play(VoidHeartSounds.ALTAR_FAIL, 1);
        stopCrafting();
    }

    private void play(SoundEvent sound, float pitch)
    {
        if (getLevel() instanceof ServerLevel)
            getLevel().playSound(null, getBlockPos(), sound, SoundSource.BLOCKS, 1, pitch);
    }

    /**
     * A pitch a little off from one, so a sound heard over and over through a rite doesn't drone.
     */
    private float varied()
    {
        return 0.9F + actualRandom.nextFloat() * 0.2F;
    }

    private void stopCrafting()
    {
        dropAteItems();
        giveBackDrink();
        recipeState = null;
        recipeProgress = 0;
        isCrafting = false;

        if (getBlockState().getValue(BlockStateProperties.LIT))
            getLevel().setBlockAndUpdate(getBlockPos(), getBlockState().setValue(BlockStateProperties.LIT, false));

        pillars.forEach(pillar -> pillar.removeAltar(getBlockPos()));
        PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
    }

    private void finishCrafting()
    {
        // A recipe that transforms its catalyst gives it back changed, enchantments and all
        var result = currentRecipe.resultFor(stack);
        if (getLevel() instanceof ServerLevel server && result.has(VoidHeartDataComponents.SIN)
                && !Objects.equals(result.get(VoidHeartDataComponents.SIN), stack.get(VoidHeartDataComponents.SIN)))
        {
            Milestone.SIN_INFUSION.reach(server.getServer(), owner);
            play(VoidHeartSounds.ALTAR_INFUSE, 1);
        }
        play(VoidHeartSounds.ALTAR_COMPLETE, 1);
        play(VoidHeartSounds.ALTAR_COMPLETE_RING, 1);
        recipeState.consumeSlotted(ItemStack.class, stack, 0);
        stack = result;
        recipeState.complete(getLevel(), getBlockPos(), null);
        recipeState = null;
        recipeProgress = 0;
        coolProgress = COOLING_TIME;
        riteAspect = drinkAspect();
        currentRecipe = null;
        pinned = null;
        drunk.clear();
        reserveDrunk.clear();
        drinking = false;
        thirst = List.of();
        isCrafting = false;
        resultLying = true;
        sync();

        if (getBlockState().getValue(BlockStateProperties.LIT))
            getLevel().setBlockAndUpdate(getBlockPos(), getBlockState().setValue(BlockStateProperties.LIT, false));

        pillars.forEach(pillar -> pillar.removeAltar(getBlockPos()));
        PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
    }

    public void dropAteItems()
    {
        if (recipeState == null)
            return;

        List<ItemStack> ingredientsConsumed = recipeState.getIngredientsConsumed(ItemStack.class);

        for (ItemStack stack : ingredientsConsumed)
        {
            // A coalesced essence left its vessel on the pillar when eaten, so only what it held comes back, into an empty vessel still there.
            // With none left there, the vessel was already taken back and the essence is spent, so the vessel is never given twice
            if (stack.getItem() instanceof net.voxelindustry.voidheart.common.content.coalescence.CoalescedEssenceItem)
            {
                refillVessels(stack);
                continue;
            }
            Containers.dropItemStack(
                    getLevel(),
                    getBlockPos().getX(),
                    getBlockPos().getY(),
                    getBlockPos().getZ(),
                    stack);
        }
    }

    /**
     * Puts a coalesced essence the rite ate back into the empty Boundless Vessels it left on the pillars, one each.
     */
    private void refillVessels(ItemStack coalesced)
    {
        int left = coalesced.getCount();
        for (VoidPillarTile pillar : pillars)
        {
            if (left <= 0)
                return;
            var held = pillar.getStack();
            if (pillar.isRemoved() || held.getCount() != 1 || !held.is(net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent.BOUNDLESS_VESSEL.asItem()))
                continue;
            pillar.setStack(coalesced.copyWithCount(1));
            left--;
        }
    }

    private void refreshPillars()
    {
        pillars.removeIf(BlockEntity::isRemoved);

        if (pillars.size() != 8)
            searchPillars();
    }

    private ItemStack findItemToConsume(ItemStack toConsume)
    {
        if (toConsume.isEmpty())
            return ItemStack.EMPTY;

        refreshPillars();

        for (VoidPillarTile pillar : pillars)
        {
            if (AltarIngredients.accepts(pillar.getStack(), toConsume))
            {
                consumingPillarIndex = pillars.indexOf(pillar);
                consumingPillarPos = pillar.getBlockPos();
                play(VoidHeartSounds.ALTAR_DRAW, varied());
                return toConsume;
            }
        }
        return ItemStack.EMPTY;
    }

    private void consumeItemStack()
    {
        VoidPillarTile pillar = pillars.get(consumingPillarIndex);
        // Into a pillar's slot, never the catalyst's: a rite whose catalyst is also laid on a pillar would otherwise count the pillar's toward the
        // catalyst, which is only taken at the end, and wait on one more
        int slot = pillarSlotFor(pillar.getStack());
        var eaten = pillar.getStack();
        if (slot > 0)
            recipeState.consumeSlotted(ItemStack.class, eaten, slot);
        // A coalesced essence is its vessel: the rite takes what it holds and leaves the vessel empty on the pillar
        pillar.setStack(eaten.getItem() instanceof net.voxelindustry.voidheart.common.content.coalescence.CoalescedEssenceItem
                ? new ItemStack(net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent.BOUNDLESS_VESSEL) : ItemStack.EMPTY);
        PartialTileSync.syncPart(this, AltarCraftingSyncElement.IDENTIFIER);
        setChanged();
    }

    /**
     * @return the first pillar slot, past the catalyst's, still waiting on this item, or -1
     */
    private int pillarSlotFor(ItemStack eaten)
    {
        var left = recipeState.getIngredientsLeft(ItemStack.class);
        for (int index = 1; index < left.size(); index++)
        {
            if (!left.get(index).isEmpty() && AltarIngredients.accepts(eaten, left.get(index)))
                return index;
        }
        return -1;
    }

    private ItemStack getNextItemToEat()
    {
        List<ItemStack> ingredientsLeft = recipeState.getIngredientsLeft(ItemStack.class);

        if (ingredientsLeft.size() == 1)
            return ItemStack.EMPTY;

        for (int index = 1; index < ingredientsLeft.size(); index++)
        {
            if (ingredientsLeft.get(index).isEmpty())
                continue;

            return ingredientsLeft.get(index);
        }
        return ItemStack.EMPTY;
    }

    public void removeItself()
    {
        pillars.forEach(pillar -> pillar.removeAltar(getBlockPos()));
    }

    private Vector3f pillarStreamStart()
    {
        return new Vector3f(consumingPillarPos.getX() + 0.5F, consumingPillarPos.getY() + 1 + 4 / 16F, consumingPillarPos.getZ() + 0.5F);
    }

    private long clientTime()
    {
        return getLevel() == null ? 0 : getLevel().getGameTime();
    }

    private void endRibbons(long time)
    {
        ribbons.replaceAll(ribbon -> ribbon.ended(time));
    }

    private void computeBezier()
    {
        var points = computeBezier(pillarStreamStart());
        bezierFirstPoint = points[0];
        bezierSecondPoint = points[1];
    }

    /**
     * @return both inner control points of a stream from the given start to the rift
     */
    private Vector3f[] computeBezier(Vector3f start)
    {
        return AltarStreams.controlPoints(getLevel().getRandom(), start, AltarStreams.riftCenter(getBlockPos()));
    }

    @Override
    public Optional<TileSyncElement<?>> getSyncElement(Identifier identifier)
    {
        if (identifier.equals(AltarCraftingSyncElement.IDENTIFIER))
        {
            int choices = canChoose() ? (int) choices().stream().filter(recipe -> canStart(null, recipe)).count() : 0;
            if (recipeState != null)
                return Optional.of(new AltarCraftingSyncElement(currentRecipe != null ? currentRecipe.resultFor(stack) : ItemStack.EMPTY, recipeState.getIngredientsLeft(ItemStack.class), choices));
            else
                return Optional.of(new AltarCraftingSyncElement(ItemStack.EMPTY, emptyList(), choices));
        }
        return Optional.empty();
    }

    @Override
    public void receiveSyncElement(TileSyncElement<?> element)
    {
        if (element.getIdentifier().equals(AltarCraftingSyncElement.IDENTIFIER))
        {
            AltarCraftingSyncElement altarCrafting = (AltarCraftingSyncElement) element;

            clientRecipeOutput = altarCrafting.result();
            clientRecipeToConsume = altarCrafting.toConsume();
            clientChoices = altarCrafting.choices();
        }
    }

    @Override
    public Codec<?> getSyncElementCodec(Identifier identifier)
    {
        if (identifier.equals(AltarCraftingSyncElement.IDENTIFIER))
            return AltarCraftingSyncElement.CODEC;
        return null;
    }

    @Override
    public Collection<Identifier> getAllSyncElements()
    {
        return syncElements;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        removeItself();
        if (isServer())
            releaseRing();
        // The finished result of an Officiant's craft goes back to it rather than to the ground, so the craft isn't made again
        if (!isCrafting && pinned == null && net.voxelindustry.voidheart.common.content.works.OfficiantTile.handOver(level, pos.below(), ticket, stack))
            stack = ItemStack.EMPTY;
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, getStack());
        dropAteItems();
        giveBackDrink();
        refundToReserve();
        super.preRemoveSideEffects(pos, state);
    }
}
