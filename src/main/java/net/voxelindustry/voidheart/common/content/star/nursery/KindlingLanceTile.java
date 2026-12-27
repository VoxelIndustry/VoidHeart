package net.voxelindustry.voidheart.common.content.star.nursery;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarBalance;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarBurstPayload;
import net.voxelindustry.voidheart.common.content.kleinstar.RadiantCover;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarBalance;
import net.voxelindustry.voidheart.common.content.star.StarIgnition;
import net.voxelindustry.voidheart.common.content.star.StarLook;
import net.voxelindustry.voidheart.common.content.star.StarMurmur;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.voxelindustry.voidheart.common.content.star.litany.StarDraw;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The lance of a nursery, which the rest of it works by. Every few ticks it looks for the nursery round it, setting its blocks to their pieces and
 * opening its mouth when all stand, and undoing both when one goes. Over a seed it keeps up a beam of Fiery and void energy, which falters as soon as
 * either runs short; over a star it takes in what its sluices pass and what is dropped into its mouth. The star itself is kept in {@link Stars}.
 */
public class KindlingLanceTile extends TileBase implements IEssenceReceiver
{
    /** What the beam wants for, the first that stops it. */
    public enum Lack
    {
        NOTHING,
        ENERGY,
        FIERY,
        /** Another lance tends the seed already. */
        OTHER_LANCE
    }

    /** The research that teaches what a lit star is fed, asked of its owner whoever feeds it. */
    public static final Identifier BREEDING = Identifier.fromNamespaceAndPath(MODID, "per_aspera");

    private static final int STRUCTURE_INTERVAL = 10;
    private static final int PREVIEW_TICKS      = 30 * 20;
    private static final int DROP_INTERVAL      = 5;
    private static final int HUM_TICKS          = 80;
    /** How often what its star looks like is looked over for the clients. */
    private static final int LOOK_INTERVAL      = 5;
    private static final int EVENT_FLARE        = 1;
    /** How long a sluice is shown pouring after it last passed anything: relays bring it in gulps. */
    private static final int POUR_LINGERS       = 25;
    /** Most Fiery it holds, for the beam at its hungriest. */
    private static final int FIERY_KEPT         = StarBalance.KINDLING_FIERY_MAX * StarBalance.LANCE_KEPT_TICKS;
    private static final int MILESTONE_REACH    = 16;

    private @Nullable UUID starOwner;
    private boolean formed;
    private long    previewUntil;
    private long    energyKept;
    private int     fieryKept;
    private boolean beam;
    /** What its star or seed looks like, while it is formed over one. */
    private @Nullable StarLook look;
    /** What each sluice pours into the star, by its {@link NurseryLayout#corner}, {@link EssenceRegistry#EMPTY} for nothing. */
    private final EssenceType[] pouring = nothing();
    /** How wide each of those runs, see {@link SluiceFlow}. */
    private final int[] widths = new int[NurseryLayout.CORNERS];

    // Client only
    private long flaredAt = Long.MIN_VALUE;

    // Server only
    private Lack    lack = Lack.NOTHING;
    private boolean checkRequested = true;
    /** When each sluice last passed what it is shown pouring. */
    private final long[] pouredAt = new long[NurseryLayout.CORNERS];
    private final SluiceFlow[] flows = new SluiceFlow[NurseryLayout.CORNERS];
    /** When the star kindled under it opens, or 0 once it has: until then its mouth stays as dark as the seed left it. */
    private long    opensAt;
    /** When its star next thuds, choking, and whether it was last seen shut by a flare. */
    private long    thudsAt;
    private boolean choked;
    /** For review: its beam costs nothing until it is next loaded. */
    private boolean free;

    public KindlingLanceTile(BlockPos pos, BlockState state)
    {
        super(NurseryContent.KINDLING_LANCE_TILE, pos, state);
        Arrays.setAll(flows, corner -> new SluiceFlow());
    }

    public boolean isFormed()
    {
        return formed;
    }

    public boolean isPreviewActive()
    {
        return !formed && level != null && level.getGameTime() < previewUntil;
    }

    /** Whether its beam is up. */
    public boolean isBeaming()
    {
        return beam;
    }

    /** When its star last flared here, on this client. */
    public long flaredAt()
    {
        return flaredAt;
    }

    public @Nullable StarLook look()
    {
        return look;
    }

    private static EssenceType[] nothing()
    {
        var nothing = new EssenceType[NurseryLayout.CORNERS];
        Arrays.fill(nothing, EssenceRegistry.EMPTY);
        return nothing;
    }

    /** What the sluice on this corner pours into the star, {@link EssenceRegistry#EMPTY} for nothing. */
    public EssenceType pouring(int corner)
    {
        return pouring[corner];
    }

    /** How wide what that sluice pours runs, 1 to {@link SluiceFlow#WIDEST}, or 0 for nothing. */
    public int pouringWidth(int corner)
    {
        return widths[corner];
    }

    public Lack lack()
    {
        return lack;
    }

    /** Whose star its mouth opens onto. */
    public @Nullable UUID starOwner()
    {
        return starOwner;
    }

    public void setStarOwner(UUID owner)
    {
        starOwner = owner;
        setChanged();
    }

    public void setFree(boolean free)
    {
        this.free = free;
    }

    public void requestCheck()
    {
        checkRequested = true;
    }

    private void changed()
    {
        setChanged();
        sync();
    }

    /** The middle of the mouth's surface. */
    public Vec3 mouth()
    {
        return Vec3.atBottomCenterOf(worldPosition.below(NurseryLayout.HEIGHT)).add(0, NurseryGeometry.SURFACE / 16.0, 0);
    }

    private void play(SoundEvent sound)
    {
        play(sound, 1);
    }

    private void play(SoundEvent sound, float pitch)
    {
        var mouth = mouth();
        level.playSound(null, mouth.x, mouth.y, mouth.z, sound, SoundSource.BLOCKS, 1, pitch);
    }

    // Use

    /**
     * Tells how the star fares, or used on its mouth shows it; sneaking, its owner opens it to their covenant or shuts it again. An unfinished nursery
     * shows what is missing.
     *
     * @param mouth whether it was used on its mouth
     */
    public InteractionResult use(Player player, boolean mouth)
    {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel))
            return InteractionResult.SUCCESS;
        checkStructure();
        if (!formed)
        {
            previewUntil = level.getGameTime() + PREVIEW_TICKS;
            sync();
        }
        else if (player.isShiftKeyDown() && Stars.get(serverLevel.getServer()).of(starOwner) != null)
        {
            toggleSharing(serverPlayer);
            return InteractionResult.SUCCESS;
        }
        else if (mouth && show(serverPlayer, true))
            return InteractionResult.SUCCESS;
        var told = Component.empty();
        var lines = tell(serverLevel);
        for (int line = 0; line < lines.size(); line++)
            told.append(line == 0 ? "" : ". ").append(lines.get(line));
        serverPlayer.sendOverlayMessage(told);
        return InteractionResult.SUCCESS;
    }

    void toggleSharing(ServerPlayer player)
    {
        if (formed && starOwner != null)
            Stars.get(player.level().getServer()).toggleSharing(player, starOwner);
    }

    /** Sends a player how the star or seed in its mouth fares, for their screen. @return whether there is anything to look at */
    boolean show(ServerPlayer player, boolean opens)
    {
        var server = player.level().getServer();
        var stars = Stars.get(server);
        if (!formed || starOwner == null || stars.of(starOwner) == null || !(level instanceof ServerLevel serverLevel))
            return false;
        boolean theirs = starOwner.equals(player.getUUID()), opened = stars.openedTo(starOwner) != null;
        var sharing = !theirs ? StarPayloads.Sharing.NOT_THEIRS : opened ? StarPayloads.Sharing.OPENED
                : Covenants.matesOf(server, starOwner).isEmpty() ? StarPayloads.Sharing.NO_COVENANT : StarPayloads.Sharing.KEPT;
        var whose = theirs ? line(opened ? "star.whose.opened" : "star.whose.yours") : line("star.whose.theirs", CovenantPayloads.nameOf(server, starOwner));
        var lines = new ArrayList<>(tell(serverLevel));
        lines.addAll(tellStaves(server));
        ServerPlayNetworking.send(player, new StarPayloads.Told(worldPosition, opens, whose, sharing, lines));
        return true;
    }

    /** Whether the star's owner has learned to breed one, without which it is only lit. */
    private boolean bred(ServerLevel level)
    {
        return starOwner != null && Knowledge.hasCompleted(level.getServer(), starOwner, BREEDING);
    }

    /** Whether a sluice would pass essence into a lit star, had its owner only learned to breed it. */
    boolean awaitsBreeding(ServerLevel level)
    {
        var star = Stars.get(level.getServer()).of(starOwner);
        return formed && star != null && star.lit() && !bred(level);
    }

    /** Feeds it one of what is held, if it is anything a star is fed. */
    public InteractionResult useWith(Player player, ItemStack stack)
    {
        if (StarDraw.links(stack))
            return link(player, stack);
        if (!stack.is(NurseryContent.STAR_SEED) && !stack.is(VoidHeartItems.SALT) && NurseryContent.sinOf(stack) == null)
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel))
            return InteractionResult.SUCCESS;
        int taken = offer(serverLevel, serverPlayer.getUUID(), stack, 1);
        if (taken == 0)
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".nursery." + refusal(serverLevel, serverPlayer.getUUID(), stack)));
        else
            stack.consume(taken, player);
        return InteractionResult.SUCCESS;
    }

    /** Links a staff to the lit star in its mouth, for whoever may draw on it. */
    private InteractionResult link(Player player, ItemStack staff)
    {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel))
            return InteractionResult.SUCCESS;
        var server = serverLevel.getServer();
        var stars = Stars.get(server);
        var star = formed ? stars.of(starOwner) : null;
        var linked = staff.get(VoidHeartDataComponents.STAR_LINK);
        String told;
        if (star == null || starOwner == null)
            told = formed ? "empty" : "incomplete";
        else if (!stars.mayUse(server, player.getUUID(), starOwner))
            told = "not_yours";
        else if (!star.lit())
            told = "link.unlit";
        else if (linked != null && linked.owner().equals(starOwner))
            told = "link.already";
        else
        {
            staff.set(VoidHeartDataComponents.STAR_LINK, new StarLink(starOwner, CovenantPayloads.nameOf(server, starOwner)));
            play(VoidHeartSounds.STAR_LINKED);
            told = "link.linked";
        }
        serverPlayer.sendOverlayMessage(line("nursery." + told));
        return InteractionResult.SUCCESS;
    }

    /** Who carries staves that answer to its star, its owner and their mates in the game now, each in a line of their own, or none. */
    private List<Component> tellStaves(MinecraftServer server)
    {
        var lines = new ArrayList<Component>();
        for (var bearer : server.getPlayerList().getPlayers())
        {
            if (Stars.get(server).mayUse(server, bearer.getUUID(), starOwner) && carriesLinked(bearer))
                lines.add(line("star.staff", CovenantPayloads.nameOf(server, bearer.getUUID())).withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }

    private boolean carriesLinked(ServerPlayer bearer)
    {
        var cannon = AssaultStaff.staff(bearer);
        return cannon != null && answers(cannon.star()) || bearer.getInventory().contains(stack -> answers(stack.get(VoidHeartDataComponents.STAR_LINK)));
    }

    private boolean answers(@Nullable StarLink link)
    {
        return link != null && link.owner().equals(starOwner);
    }

    /** Why it takes nothing of a stack from a player. */
    private String refusal(ServerLevel level, UUID player, ItemStack stack)
    {
        var stars = Stars.get(level.getServer());
        var star = stars.of(starOwner);
        if (starOwner != null && !stars.mayUse(level.getServer(), player, starOwner))
            return "not_yours";
        if (stack.is(NurseryContent.STAR_SEED))
            return "holds_one";
        if (star == null)
            return "empty";
        if (!starOwner.equals(player))
            return "owner_only";
        return !star.lit() ? "unlit" : !bred(level) ? "unlearned" : star.shut(Stars.now(level.getServer())) ? "flared" : "wants_none";
    }

    /**
     * Gives the star what it wants of a stack.
     *
     * @return how many it took
     */
    private int offer(ServerLevel level, UUID player, ItemStack stack, int most)
    {
        if (!formed)
            return 0;
        var stars = Stars.get(level.getServer());
        if (starOwner == null && stack.is(NurseryContent.STAR_SEED))
            setStarOwner(player);
        if (starOwner == null || !stars.mayUse(level.getServer(), player, starOwner))
            return 0;
        if (stack.is(NurseryContent.STAR_SEED))
        {
            if (!stars.seed(starOwner))
                return 0;
            // Told at once, or its screen opened right after would find nothing to look at
            lookOver(stars.of(starOwner), Stars.now(level.getServer()));
            play(VoidHeartSounds.STAR_SEEDED);
            return 1;
        }
        var star = stars.of(starOwner);
        // Sins and salt both undo what somebody else bred it for, so they are its owner's alone to give
        if (star == null || !star.lit() || !starOwner.equals(player) || !bred(level) || star.shut(Stars.now(level.getServer())))
            return 0;
        var sin = NurseryContent.sinOf(stack);
        int taken = sin != null ? star.feedSin(sin, most) : stack.is(VoidHeartItems.SALT) ? star.wash(most) : 0;
        if (taken > 0)
        {
            stars.setDirty();
            play(VoidHeartSounds.STAR_SWALLOWS);
        }
        return taken;
    }

    // What is told

    private static MutableComponent line(String key, Object... with)
    {
        return Component.translatable(MODID + "." + key, with);
    }

    /** How the nursery and its star fare, in words, a line for each thing. Never a number: what a star is made of is read off it. */
    public List<Component> tell(ServerLevel level)
    {
        if (!formed)
            return List.of(line("nursery.incomplete").withStyle(ChatFormatting.RED));
        var star = Stars.get(level.getServer()).of(starOwner);
        if (star == null)
            return List.of(line("nursery.empty"));
        return star.lit() ? tellStar(star, Stars.now(level.getServer())) : tellSeed(star);
    }

    private List<Component> tellSeed(Star star)
    {
        double kindled = star.kindled();
        var lines = new ArrayList<Component>();
        lines.add(line("nursery.seed." + (kindled <= 0 ? "cold" : kindled < 1 / 3.0 ? "smoulders" : kindled < 2 / 3.0 ? "glows" : "blazes")));
        switch (lack)
        {
            case ENERGY -> lines.add(line("nursery.lacks_energy").withStyle(ChatFormatting.RED));
            case FIERY -> lines.add(line("nursery.lacks_fiery").withStyle(ChatFormatting.RED));
            case OTHER_LANCE -> lines.add(line("nursery.other_lance"));
            case NOTHING ->
            {
            }
        }
        return lines;
    }

    private static List<Component> tellStar(Star star, long now)
    {
        var lines = new ArrayList<Component>();
        var words = star.words();
        var traits = words.isEmpty() ? line("star.even")
                : line("star.traits." + words.size(), words.stream().map(word -> (Object) line("star.trait." + word)).toArray());
        lines.add(line("star.told", line("star.size." + star.size()), traits));
        for (var borne : star.sins())
            lines.add(line("star.sin." + borne.step(), Component.translatable(borne.sin().translationKey()).withColor(borne.sin().color())));
        double bright = star.brightness(now);
        if (bright < 0.5)
            lines.add(line(bright < 0.1 ? "star.spent" : "star.dimmed"));
        if (star.shut(now))
            lines.add(line("nursery.flared").withStyle(ChatFormatting.RED));
        else if (star.tremble(now) > 0)
            lines.add(line("star.trembles").withStyle(ChatFormatting.GOLD));
        return lines;
    }

    // Ticking

    public void tickServer()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return;
        long time = serverLevel.getGameTime();
        if (checkRequested || time % STRUCTURE_INTERVAL == 0)
            checkStructure();
        var stars = Stars.get(serverLevel.getServer());
        if (formed && time % DROP_INTERVAL == 0)
            takeDrops(serverLevel);
        var star = stars.of(starOwner);
        if (time % LOOK_INTERVAL == 0)
        {
            lookOver(star, Stars.now(serverLevel.getServer()));
            letUp(time);
        }
        if (star != null && !star.lit())
            kindle(serverLevel, stars, star);
        else
        {
            lack = Lack.NOTHING;
            setBeam(false);
            if (star != null && formed && opensAt == 0)
                sound(star, time, Stars.now(serverLevel.getServer()));
        }
    }

    /** What a lit star is heard doing. */
    private void sound(Star star, long time, long now)
    {
        float pitch = StarMurmur.pitch(star.size(), star.trait(StarTrait.WEIGHT));
        // Each nursery on a beat of its own
        long beat = time + worldPosition.asLong();
        int voice = star.way(StarTrait.VOICE);
        if (Math.floorMod(beat, StarMurmur.MURMURS_EVERY) == 0)
            play(voice > 0 ? VoidHeartSounds.STAR_SEETHES : voice < 0 ? VoidHeartSounds.STAR_SINGS : VoidHeartSounds.STAR_BURNS, pitch);
        if (Math.floorMod(beat, StarMurmur.GULPS_EVERY) == 0 && Arrays.stream(pouring).anyMatch(type -> type != EssenceRegistry.EMPTY))
            play(VoidHeartSounds.STAR_FED, pitch);
        double tremble = star.tremble(now);
        if (tremble > 0 && time >= thudsAt)
        {
            thudsAt = time + StarMurmur.thudsEvery(tremble);
            play(VoidHeartSounds.STAR_TREMBLES, StarMurmur.thudPitch(tremble));
        }
        boolean shut = star.shut(now);
        if (choked && !shut)
            play(VoidHeartSounds.STAR_SETTLES);
        choked = shut;
    }

    /** Shows no longer pouring what has not for a while, and the rest as wide as it runs now. */
    private void letUp(long time)
    {
        boolean changes = false;
        for (int corner = 0; corner < pouring.length; corner++)
        {
            if (pouring[corner] == EssenceRegistry.EMPTY)
                continue;
            if (time - pouredAt[corner] > POUR_LINGERS)
            {
                pouring[corner] = EssenceRegistry.EMPTY;
                flows[corner].stop();
            }
            int width = flows[corner].width(time);
            changes |= width != widths[corner];
            widths[corner] = width;
        }
        if (changes)
            changed();
    }

    /**
     * Shows a sluice pouring an essence. Given several, it goes on showing the first until that lets up, rather than flicker between them, as wide as all
     * of them together.
     */
    private void pour(BlockPos sluice, EssenceType type, int amount)
    {
        int corner = NurseryLayout.corner(sluice.getX() - worldPosition.getX(), sluice.getZ() - worldPosition.getZ());
        long time = level.getGameTime();
        flows[corner].pass(amount, time);
        if (pouring[corner] != type && pouring[corner] != EssenceRegistry.EMPTY && time - pouredAt[corner] <= POUR_LINGERS)
            return;
        pouredAt[corner] = time;
        if (pouring[corner] == type)
            return;
        pouring[corner] = type;
        widths[corner] = flows[corner].width(time);
        changed();
    }

    private void lookOver(@Nullable Star star, long now)
    {
        var seen = formed && star != null ? StarLook.of(star, now) : null;
        if (opensAt != 0 && level.getGameTime() >= opensAt)
        {
            opensAt = 0;
            checkRequested = true;
            play(VoidHeartSounds.STAR_KINDLED);
        }
        if (Objects.equals(seen, look))
            return;
        if (seen != null && seen.lit() && look != null && !look.lit())
            opensAt = level.getGameTime() + StarIgnition.OPENS;
        look = seen;
        changed();
    }

    private void kindle(ServerLevel level, Stars stars, Star star)
    {
        long now = Stars.now(level.getServer());
        if (!stars.claim(starOwner, GlobalPos.of(level.dimension(), worldPosition), formed, now))
        {
            lack = Lack.OTHER_LANCE;
            setBeam(false);
            return;
        }
        boolean fed = formed && pay(level, star.kindled());
        if (beam && !fed)
            play(VoidHeartSounds.KINDLING_LANCE_FALTERS);
        else if (fed && !beam)
            play(VoidHeartSounds.KINDLING_LANCE_FIRES);
        setBeam(fed);
        if (fed || star.kindled() > 0)
            stars.setDirty();
        boolean lit = star.kindle(fed, now);
        if (fed)
            hum(level, star.kindled());
        if (!lit)
            return;
        // Told together, so that its beam is seen to end in the star rather than falter
        lookOver(star, now);
        setBeam(false);
        Milestone.STAR_KINDLED.reach(level.getServer(), starOwner);
        Milestone.STAR_KINDLED.reachNear(level, mouth(), MILESTONE_REACH);
    }

    /**
     * Pays a tick of beam from what it holds, topping its void energy up from the grid. Once it has faltered it waits for a second's worth of both
     * before it lights again, so a supply too weak for it gutters rather than flickers.
     */
    private boolean pay(ServerLevel level, double share)
    {
        lack = Lack.NOTHING;
        if (free)
            return true;
        long energy = StarBalance.kindlingEnergy(share);
        int fiery = StarBalance.kindlingFiery(share);
        long wanted = energy * StarBalance.LANCE_KEPT_TICKS - energyKept;
        if (wanted > 0)
            energyKept += VoidEnergy.draw(level, worldPosition, wanted);
        int ticks = beam ? 1 : StarBalance.LANCE_KEPT_TICKS / 2;
        setChanged();
        if (energyKept < energy * ticks)
            lack = Lack.ENERGY;
        else if (fieryKept < fiery * ticks)
            lack = Lack.FIERY;
        if (lack != Lack.NOTHING)
            return false;
        energyKept -= energy;
        fieryKept -= fiery;
        return true;
    }

    private void setBeam(boolean beam)
    {
        if (this.beam == beam)
            return;
        this.beam = beam;
        changed();
    }

    private void hum(ServerLevel level, double kindled)
    {
        if (level.getGameTime() % HUM_TICKS == 0)
            play(VoidHeartSounds.KINDLING_LANCE_HUM, StarMurmur.humPitch(kindled));
    }

    /** What the star's owner and whoever they share it with let fall on the mouth sinks into it, if it is anything the star wants. */
    private void takeDrops(ServerLevel level)
    {
        var mouth = mouth();
        double reach = NurseryLayout.MOUTH / 2.0;
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(mouth.x - reach, mouth.y - 0.1, mouth.z - reach, mouth.x + reach, mouth.y + 0.6, mouth.z + reach), ItemEntity::isAlive))
        {
            if (!(drop.getOwner() instanceof Player thrower))
                continue;
            var stack = drop.getItem();
            int taken = offer(level, thrower.getUUID(), stack, stack.getCount());
            if (taken <= 0)
                continue;
            level.sendParticles(VoidHeart.VOID_FLAME_PARTICLE, drop.getX(), drop.getY() + 0.1, drop.getZ(), 6, 0.1, 0.05, 0.1, 0.01);
            if (taken == stack.getCount())
                drop.discard();
            else
                drop.setItem(stack.copyWithCount(stack.getCount() - taken));
        }
    }

    // Feeding

    /** How much of an essence its star would take now. */
    int appetiteFor(EssenceType type)
    {
        var pull = StarTrait.of(type);
        if (pull == null || !(level instanceof ServerLevel serverLevel) || !bred(serverLevel))
            return 0;
        var star = Stars.get(serverLevel.getServer()).of(starOwner);
        return star == null ? 0 : star.spaceFor(pull, Stars.now(serverLevel.getServer()));
    }

    /** Feeds its star essence from a sluice, and has it flare at whoever stands near if that was too much. @return how much it took */
    int feed(EssenceType type, int amount, BlockPos sluice)
    {
        var pull = StarTrait.of(type);
        if (pull == null || !(level instanceof ServerLevel serverLevel) || !bred(serverLevel))
            return 0;
        var stars = Stars.get(serverLevel.getServer());
        var star = stars.of(starOwner);
        if (star == null)
            return 0;
        var fed = star.feed(pull, amount, Stars.now(serverLevel.getServer()));
        if (fed.taken() > 0)
        {
            stars.setDirty();
            pour(sluice, type, fed.taken());
        }
        if (fed.flared())
            flare(serverLevel);
        return fed.taken();
    }

    /** The star throws back what it was choked with: light that burns whoever stands near the mouth, and breaks nothing. */
    public void flare(ServerLevel level)
    {
        var center = mouth().add(0, 1, 0);
        double reach = StarBalance.FLARE_REACH;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, reach * 2, reach * 2, reach * 2), LivingEntity::isAlive))
        {
            if (living.getBoundingBox().distanceToSqr(center) <= reach * reach)
                living.addEffect(new MobEffectInstance(VoidHeartEffects.RADIANT, KleinStarBalance.RADIANT_TICKS));
        }
        RadiantCover.add(level, center, reach);
        var payload = new KleinStarBurstPayload(center, (float) reach, KleinStarBalance.COVER_TICKS, false);
        PlayerLookup.around(level, center, KleinStarBalance.SEEN_RANGE).forEach(viewer -> ServerPlayNetworking.send(viewer, payload));
        play(VoidHeartSounds.STAR_FLARES);
        // Its sluices are shut
        Arrays.fill(pouring, EssenceRegistry.EMPTY);
        Arrays.fill(widths, 0);
        for (var flow : flows)
            flow.stop();
        changed();
        level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_FLARE, 0);
    }

    @Override
    public boolean triggerEvent(int id, int param)
    {
        if (id != EVENT_FLARE)
            return super.triggerEvent(id, param);
        if (level != null && level.isClientSide())
            flaredAt = level.getGameTime();
        return true;
    }

    // The lance itself takes Fiery for its beam, and nothing once the star is lit

    @Override
    public int spaceFor(EssenceType type)
    {
        if (type != EssenceRegistry.FIERY || !formed || !(level instanceof ServerLevel serverLevel))
            return 0;
        var star = Stars.get(serverLevel.getServer()).of(starOwner);
        return star == null || star.lit() ? 0 : FIERY_KEPT - fieryKept;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        fieryKept += taken;
        setChanged();
        return taken;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return type == EssenceRegistry.FIERY ? fieryKept : 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    // Structure

    /** Whether all of it is loaded, so that what isn't there is truly gone. */
    private boolean isWholeLoaded()
    {
        return level.hasChunksAt(worldPosition.offset(-NurseryLayout.REACH, -NurseryLayout.HEIGHT, -NurseryLayout.REACH), worldPosition.offset(NurseryLayout.REACH, 0, NurseryLayout.REACH));
    }

    private void checkStructure()
    {
        checkRequested = false;
        if (!isWholeLoaded())
            return;
        boolean complete = isComplete();
        if (complete)
            setParts(true);
        if (complete == formed)
            return;
        formed = complete;
        previewUntil = 0;
        if (!formed)
            setParts(false);
        play(formed ? VoidHeartSounds.NURSERY_FORMS : VoidHeartSounds.NURSERY_FAILS);
        changed();
    }

    private boolean isComplete()
    {
        for (var placed : NurseryLayout.parts())
        {
            var pos = worldPosition.offset(placed.offset());
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof NurseryPartBlock block) || block.kind() != placed.part().kind())
                return false;
            var holder = NurseryPartBlock.lanceOf(level, pos, state);
            if (holder != null && holder != this)
                return false;
        }
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
        {
            var state = level.getBlockState(worldPosition.offset(NurseryLayout.mouth(spot)));
            if (!isMouthClear(state))
                return false;
        }
        return true;
    }

    /** Whether the mouth may open where this is: its own blocks, or anything a block could be set in. */
    public static boolean isMouthClear(BlockState state)
    {
        return state.is(NurseryContent.NURSERY_MOUTH) || state.canBeReplaced();
    }

    /** Shows each block as its piece and opens the mouth while formed, or undoes both. Only blocks whose state changes are touched. */
    private void setParts(boolean formed)
    {
        for (var placed : NurseryLayout.parts())
        {
            var pos = worldPosition.offset(placed.offset());
            if (!level.isLoaded(pos))
                continue;
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof NurseryPartBlock block) || block.kind() != placed.part().kind())
                continue;
            var shown = formed ? block.formed(placed.part().spot(), placed.side()) : block.defaultBlockState();
            if (state != shown)
                level.setBlock(pos, shown, Block.UPDATE_CLIENTS);
        }
        int glow = formed ? glow() : 0;
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
        {
            var pos = worldPosition.offset(NurseryLayout.mouth(spot));
            if (!level.isLoaded(pos))
                continue;
            var state = level.getBlockState(pos);
            if (!formed)
            {
                if (state.is(NurseryContent.NURSERY_MOUTH))
                    level.removeBlock(pos, false);
                continue;
            }
            var shown = NurseryContent.NURSERY_MOUTH.defaultBlockState().setValue(NurseryMouthBlock.SPOT, spot).setValue(NurseryMouthBlock.GLOW, glow);
            if (state != shown)
                level.setBlock(pos, shown, Block.UPDATE_ALL);
        }
    }

    private int glow()
    {
        var star = level instanceof ServerLevel server ? Stars.get(server.getServer()).of(starOwner) : null;
        return star == null ? 0 : star.lit() && opensAt == 0 && (look == null || look.lit()) ? 2 : 1;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel && formed)
        {
            formed = false;
            setParts(false);
        }
        super.preRemoveSideEffects(pos, state);
    }

    // Saving

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        starOwner = tag.read("star_owner", UUIDUtil.CODEC).orElse(null);
        formed = tag.getBooleanOr("formed", false);
        previewUntil = tag.getLongOr("preview_until", 0);
        energyKept = Math.clamp(tag.getLongOr("energy", 0), 0, StarBalance.KINDLING_ENERGY_MAX * StarBalance.LANCE_KEPT_TICKS);
        fieryKept = Math.clamp(tag.getIntOr("fiery", 0), 0, FIERY_KEPT);
        beam = tag.getBooleanOr("beam", false);
        look = tag.read("look", StarLook.CODEC).orElse(null);
        var poured = tag.read("pouring", EssenceRegistry.ASPECT_CODEC.listOf()).orElse(List.of());
        var wide = tag.getIntArray("pouring_widths").orElse(new int[0]);
        for (int corner = 0; corner < pouring.length; corner++)
        {
            pouring[corner] = corner < poured.size() ? poured.get(corner) : EssenceRegistry.EMPTY;
            widths[corner] = corner < wide.length ? Math.clamp(wide[corner], 0, SluiceFlow.WIDEST) : 0;
        }
        checkRequested = true;
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.storeNullable("star_owner", UUIDUtil.CODEC, starOwner);
        tag.putBoolean("formed", formed);
        tag.putLong("preview_until", previewUntil);
        tag.putLong("energy", energyKept);
        tag.putInt("fiery", fieryKept);
        tag.putBoolean("beam", beam);
        tag.storeNullable("look", StarLook.CODEC, look);
        tag.store("pouring", EssenceRegistry.ASPECT_CODEC.listOf(), List.of(pouring));
        tag.putIntArray("pouring_widths", widths);
    }
}
