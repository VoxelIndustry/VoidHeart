package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.Courts;
import net.voxelindustry.voidheart.common.world.palatine.ForgeHall;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The {@link ScorpionBook}, kept in the overworld's saved data, and what stands a scorpion somewhere or takes it from there. */
public final class Scorpions extends SavedData
{
    public static final SavedDataType<Scorpions> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "kernacian_scorpions"),
            Scorpions::new,
            ScorpionBook.Kept.CODEC.listOf().xmap(Scorpions::new, scorpions -> scorpions.book.all()),
            null);

    private final ScorpionBook book;

    public Scorpions()
    {
        this(List.of());
    }

    private Scorpions(List<ScorpionBook.Kept> kept)
    {
        this.book = new ScorpionBook(kept);
    }

    public static Scorpions get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The book to read; whatever writes in it goes through {@link #write}. */
    public ScorpionBook book()
    {
        return book;
    }

    public ScorpionBook write()
    {
        setDirty();
        return book;
    }

    // Places ----------------------------------------------------------------------------------------------------------

    /** Whether it kneels here and can't be stood here: in the forge, at the Seat's foot, and in the court of a statue that woke. */
    public static boolean barred(ServerLevel level, Vec3 at)
    {
        return level.dimension() == VoidPalatine.WORLD_KEY
               && (ForgeHall.holds(at.x, at.y, at.z) || SeatFoot.holds(at.x, at.y, at.z) || Courts.holds(level, at));
    }

    /** Whether a scorpion could stand here, with nothing in its way and no other there. */
    public static boolean hasRoom(ServerLevel level, Vec3 at)
    {
        var box = ScorpionContent.SCORPION.getDimensions().makeBoundingBox(at).deflate(1e-3);
        return level.noBlockCollision(null, box) && level.getWorldBorder().isWithinBounds(box) && level.getEntitiesOfClass(KernacianScorpion.class, box).isEmpty();
    }

    /** The advancement for entering the palatine halls, which the game keeps whenever that was. */
    private static final Identifier ENTERED = Identifier.fromNamespaceAndPath(MODID, "palatine");

    /** Whether this player is in the palatine halls or has ever been. */
    public static boolean knowsTheHalls(ServerPlayer player)
    {
        if (player.level().dimension() == VoidPalatine.WORLD_KEY)
            return true;
        var entered = player.level().getServer().getAdvancements().get(ENTERED);
        return entered != null && player.getAdvancements().getOrStartProgress(entered).isDone();
    }

    // Standing and taking ---------------------------------------------------------------------------------------------

    /** Stands a scorpion here folded, to unfold where it is, with a body of its own from now on. */
    public static KernacianScorpion stand(ServerLevel level, Vec3 at, float yaw, @Nullable UUID owner, int charge)
    {
        var scorpion = ScorpionContent.SCORPION.create(level, EntitySpawnReason.MOB_SUMMONED);
        scorpion.snapTo(at.x, at.y, at.z, yaw, 0);
        scorpion.setOwner(owner);
        scorpion.setCharge(charge);
        scorpion.unfold();
        if (owner != null)
            get(level.getServer()).write().embody(owner, scorpion.getUUID());
        level.addFreshEntity(scorpion);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.SCORPION_UNFOLD, SoundSource.NEUTRAL, 1, 1);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.6, at.z, 40, 0.4, 0.4, 0.4, 0.05);
        return scorpion;
    }

    /** The body standing in the world and loaded, or null. */
    public static @Nullable KernacianScorpion standing(MinecraftServer server, UUID body)
    {
        for (var level : server.getAllLevels())
            if (level.getEntity(body) instanceof KernacianScorpion scorpion && !scorpion.isRemoved())
                return scorpion;
        return null;
    }

    /** Whether a dock still stands there, looking even where nobody is near; asked only as somebody calls or sets one down. */
    private static boolean stillDock(MinecraftServer server, GlobalPos dock)
    {
        var level = server.getLevel(dock.dimension());
        return level != null && level.getBlockState(dock.pos()).is(ScorpionContent.DOCK);
    }

    private void forgetRuined(MinecraftServer server, UUID owner)
    {
        var one = book.of(owner);
        if (one != null && one.dock().isPresent() && !stillDock(server, one.dock().get()))
            write().undocked(one.dock().get());
    }

    /** Somebody set a dock down, which one of theirs waiting for one stands on. */
    static void docked(ServerLevel level, BlockPos dock, UUID by)
    {
        var scorpions = get(level.getServer());
        scorpions.forgetRuined(level.getServer(), by);
        if (scorpions.book.docked(by, GlobalPos.of(level.dimension(), dock)))
            scorpions.setDirty();
    }

    static void undocked(ServerLevel level, BlockPos dock)
    {
        var scorpions = get(level.getServer());
        if (scorpions.book.undocked(GlobalPos.of(level.dimension(), dock)))
            scorpions.setDirty();
    }

    /** What keeps a dock from calling a scorpion for somebody, or null when it may, along with whose it would be. */
    record Call(ScorpionBook.@Nullable Kept kept, @Nullable String refusal) {}

    static Call mayCall(ServerLevel level, BlockPos dock, net.minecraft.world.entity.player.Player caller)
    {
        var server = level.getServer();
        var scorpions = get(server);
        scorpions.forgetRuined(server, caller.getUUID());
        var called = scorpions.book.called(GlobalPos.of(level.dimension(), dock), caller.getUUID(),
                owner -> net.voxelindustry.voidheart.common.content.covenant.Allies.allied(caller, owner));
        if (called == null)
            return new Call(null, scorpions.book.of(caller.getUUID()) == null ? "none" : "elsewhere");
        var at = ScorpionDockBlock.standAt(dock);
        if (barred(level, at))
            return new Call(called, "barred");
        var body = standing(server, called.body());
        if (body != null && !called.lost() && body.isVehicle())
            return new Call(called, "aboard");
        return new Call(called, hasRoom(level, at) ? null : "no_room");
    }

    /** Has a scorpion stand on a dock, its core dark, wherever it was. */
    static KernacianScorpion bringHome(ServerLevel level, BlockPos dock, ScorpionBook.Kept kept)
    {
        var old = kept.lost() ? null : standing(level.getServer(), kept.body());
        var scorpion = stand(level, ScorpionDockBlock.standAt(dock), ScorpionDockBlock.yaw(level.getBlockState(dock)), kept.owner(), 0);
        get(level.getServer()).write().settle(kept.owner(), scorpion.getUUID(), GlobalPos.of(level.dimension(), dock));
        if (old != null)
            old.vanish();
        return scorpion;
    }

    static void tell(ServerLevel level, UUID owner, String what)
    {
        var player = level.getServer().getPlayerList().getPlayer(owner);
        if (player != null)
            player.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion." + what));
    }
}
