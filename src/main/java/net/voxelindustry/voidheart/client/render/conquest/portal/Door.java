package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import net.voxelindustry.voidheart.common.content.conquest.portal.GatePayloads;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateLook;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape;
import net.voxelindustry.voidheart.common.content.conquest.portal.Storming;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.sounds.SoundEvent;
import net.voxelindustry.voidheart.common.content.conquest.haul.Haul;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulClock;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;

/** One portal as a client sees it: how open it is, whoever is beyond it, and what touches it. */
final class Door
{
    static final int RINGS = 4;
    static final float RING_TICKS = 10;
    /** In how many steps its bodies are told how much of the day is left, the rest of that number being how far its light has dimmed. */
    private static final int DAYS = 200;

    /** How near its plane it is no longer drawn, seen edge on. */
    private static final double EDGE_ON = 0.02;
    /** How far behind its plane all that is seen through it may lie, as a share of how far off it is and in blocks at most. */
    private static final double SLACK_SHARE = 0.02, SLACK_MOST = 0.4, NEAR = 0.05;

    private static final int    HEARD_EVERY = 5;

    private record Ring(Vec3 at, long since)
    {
    }

    /** Where it lies for one eye: its own space, x to the right as that eye looks in, y up from its sill, z out toward the eye. */
    record Seen(Matrix4f fromDoor, float half, float tall, float slack, Vec3 sill, Vec3 right)
    {
        /** Where a place in the world lies on its surface, by how far right and how high. */
        float[] on(Vec3 at)
        {
            var off = at.subtract(sill);
            return new float[] { (float) off.dot(right), (float) off.y };
        }
    }

    /** The world beyond it and how much of that its opening lets see. */
    record Beyond(WorldSpec world, int wide, int tall)
    {
    }

    /** Shards on their way out, on the side they were seen from. */
    record Leaving(int shards, Vec3 sill, Vec3 right, Vec3 out, float half, float tall, float[] core)
    {
        Vec3 at(int shard, float along)
        {
            var at = DriftingLight.at(shard, along, half, tall, core);
            return sill.add(right.scale(at.x)).add(out.scale(at.z)).add(0, at.y, 0);
        }
    }

    final DoorLook look   = new DoorLook();
    final Ghosts   ghosts = new Ghosts();
    final Fray     fray;
    /** What a world that gave in before this client's eyes leaves, until the last of it is in the core. */
    @Nullable Leaving leaving;

    private final List<Ring>  rings = new ArrayList<>();
    private ConquestCoreTile  core;
    private GateLook          told  = GateLook.DARK;
    private @Nullable GateShape shape;
    private Vec3              set   = Vec3.ZERO;
    private boolean           gone, stormed;
    private @Nullable Shards  shards;
    /** Who is seen to come whatever the war says, for tests. */
    @Nullable Storming        staged;
    private long              ticks, heard, left;
    private final HaulClock   pulls = new HaulClock();

    Door(ConquestCoreTile core)
    {
        this.core = core;
        fray = new Fray(core.getBlockPos().asLong());
    }

    void stands(ConquestCoreTile core)
    {
        this.core = core;
        gone = false;
    }

    /** Its core is gone. One broken while open is seen to shatter all the same. */
    void lost(boolean broken, long gameTime)
    {
        gone = true;
        if (broken && told.open() && told.world().isPresent())
            told = new GateLook(told.world(), told.landing(), told.taken(), Storming.NONE, told.openedAt(), gameTime, true, told.garrison(), told.pulled());
        else if (!broken)
            shape = null;
    }

    void tick(long gameTime)
    {
        if (!gone)
        {
            told = staged == null ? core.look() : core.look().storming(staged);
            if (core.shape() != null)
                shape = core.shape();
            set = Vec3.atCenterOf(core.getBlockPos());
        }
        ticks++;
        pulls.hear(told.open() ? told.pulled() : Haul.NOT_BEGUN, 1);
        pulls.tick(false, 1);
        if (look.tick(told, gameTime))
        {
            ghosts.settle(told);
            fray.clear();
            shards = null;
        }
        var storming = told.storming();
        ghosts.rank(storming.dire() || storming.here());
        stormed |= storming.here();
        if (stormed && !fray.closes())
        {
            ghosts.lose(told.garrison().size());
            stormed = storming.here() || ghosts.standing().size() > told.garrison().size();
        }
        ghosts.tick();
        if (shape != null && told.open())
            fray.tick(storming, ghosts, ghosts.road, shape.wide() / 2F);
        else
            fray.shut(look.phase(0) == DoorLook.Phase.SHUT);
        rings.removeIf(ring -> ticks - ring.since > RING_TICKS);
    }

    /** Sounds the blows struck this tick, and has those on the portal itself seen on it. */
    void fight(Minecraft client)
    {
        if (shape == null || client.level == null || client.player == null)
            return;
        var middle = shape.middle();
        if (fray.blows > 0 && ticks - heard > HEARD_EVERY)
        {
            heard = ticks;
            client.level.playLocalSound(middle.x, middle.y, middle.z, VoidHeartSounds.GATE_FRAY, SoundSource.BLOCKS, 0.7F, 0.85F + client.level.getRandom().nextFloat() * 0.3F, false);
        }
        var out = shape.outward(shape.out(client.player.position()));
        for (var beating : fray.beatings)
        {
            var at = shape.at(shape.wide() / 2D, 0, 0).add(rightOf(out).scale(beating.x())).add(0, beating.y(), 0);
            ring(at);
            client.level.playLocalSound(at.x, at.y, at.z, VoidHeartSounds.GATE_BEATEN, SoundSource.BLOCKS, 0.9F, 0.85F + client.level.getRandom().nextFloat() * 0.3F, false);
        }
    }

    /** Sounds its chains, and has what the world leaves drift out once it gives. */
    void haul(Minecraft client)
    {
        if (shape == null || client.level == null || client.player == null)
            return;
        var middle = shape.middle();
        var cue = pulls.begun() ? HaulFold.cue(pulls.was(), pulls.now()) : null;
        if (cue != null)
            sound(client, middle, VoidHeartSounds.haul(cue));
        if (cue == HaulFold.Cue.PULL || cue == HaulFold.Cue.SLIP)
            sound(client, middle, VoidHeartSounds.HAUL_GROAN);
        if (cue == HaulFold.Cue.GIVE)
        {
            var out = shape.outward(shape.out(client.player.position()));
            var right = rightOf(out);
            var sill = shape.at(shape.wide() / 2D, 0, 0);
            var core = set.subtract(sill);
            left = ticks;
            leaving = new Leaving(told.world().map(world -> HaulBalance.gives(world.size())).orElse(0), sill, right, out, shape.wide() / 2F, shape.tall(),
                    new float[] { (float) core.dot(right), (float) core.y });
        }
        if (leaving == null)
            return;
        for (int shard = 0; shard < leaving.shards; shard++)
            if (DriftingLight.along(shard, leftFor(0)) <= 0 && DriftingLight.along(shard, leftFor(1)) > 0)
                sound(client, leaving.at(shard, 0), VoidHeartSounds.HAUL_SHARD);
        if (DriftingLight.over(leaving.shards, leftFor(0)))
            leaving = null;
    }

    private static void sound(Minecraft client, Vec3 at, SoundEvent sound)
    {
        client.level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, 1, 0.95F + client.level.getRandom().nextFloat() * 0.1F, false);
    }

    /** How many seconds ago its world gave in. */
    float leftFor(float partial)
    {
        return (ticks - 1 - left + partial) / 20F;
    }

    /** How many seconds the chains of a haul have pulled, or under none. */
    double pulled(float partial)
    {
        return pulls.at(partial);
    }

    void landing(FarLanding landing)
    {
        ghosts.road = landing::track;
    }

    private void ring(Vec3 at)
    {
        rings.add(new Ring(at, ticks));
        if (rings.size() > RINGS)
            rings.removeFirst();
    }

    boolean over()
    {
        return gone && (shape == null || look.phase(0) == DoorLook.Phase.SHUT);
    }

    GateLook told()
    {
        return told;
    }

    Optional<Beyond> beyond()
    {
        return shape == null ? Optional.empty() : told.world().map(world -> new Beyond(world, shape.wide(), shape.tall()));
    }

    @Nullable GateShape shape()
    {
        return shape;
    }

    Shards shards()
    {
        if (shards == null)
            shards = new Shards(shape.wide(), shape.tall(), told.openedAt());
        return shards;
    }

    void touched(GatePayloads.Through through)
    {
        ring(through.at());
        if (through.body().isEmpty() || shape == null)
            return;
        // It is told of from just past the plane, on the side it went out to
        double past = shape.out(through.at());
        var from = shape.outward(-past);
        var sill = shape.at(shape.wide() / 2D, 0, 0);
        ghosts.enter(through.body().get(), (float) through.at().subtract(sill).dot(rightOf(from)), (float) -Math.abs(past));
    }

    void met(Crosser crosser)
    {
        if (shape != null)
            ghosts.arrive(crosser, shape.wide() / 2F);
    }

    private static Vec3 rightOf(Vec3 out)
    {
        return new Vec3(out.z, 0, -out.x);
    }

    /** Null seen edge on. */
    @Nullable Seen seen(Vec3 camera)
    {
        double side = shape.out(camera);
        if (Math.abs(side) < EDGE_ON)
            return null;
        var out = shape.outward(side);
        var right = rightOf(out);
        var sill = shape.at(shape.wide() / 2D, 0, 0);
        var to = sill.subtract(camera);
        var fromDoor = new Matrix4f((float) right.x, 0, (float) right.z, 0, 0, 1, 0, 0, (float) out.x, 0, (float) out.z, 0, (float) to.x, (float) to.y, (float) to.z, 1);
        double slack = NEAR * Math.min(SLACK_SHARE, SLACK_MOST / Math.max(1, shape.middle().distanceTo(camera)));
        return new Seen(fromDoor, shape.wide() / 2F, shape.tall(), (float) slack, sill, right);
    }

    /** Where its core lies on its surface, at the edge it is set in. */
    float[] heart(Seen seen)
    {
        float[] on = seen.on(set);
        return new float[] { Math.clamp(on[0], -seen.half, seen.half), Math.clamp(on[1], 0, seen.tall) };
    }

    /** What touches it, each by where on it, how far through its ring is, and how strong. */
    float[][] rings(Seen seen, float partial)
    {
        var shown = new float[rings.size()][];
        for (int i = 0; i < shown.length; i++)
        {
            float along = Math.clamp((ticks - 1 - rings.get(i).since + partial) / RING_TICKS, 0, 1);
            float[] on = seen.on(rings.get(i).at);
            shown[i] = new float[] { on[0], on[1], along, 1 - along * along };
        }
        return shown;
    }

    /** What its bodies are told of it: the way from a place seen from the camera to its own space, with the rest in the row that leaves free. */
    Matrix4f told(Seen seen, float partial)
    {
        var toDoor = new Matrix4f(seen.fromDoor).invertAffine();
        return new Matrix4f(toDoor.m00(), toDoor.m01(), toDoor.m02(), seen.half, toDoor.m10(), toDoor.m11(), toDoor.m12(), seen.tall,
                toDoor.m20(), toDoor.m21(), toDoor.m22(), seen.slack, toDoor.m30(), toDoor.m31(), toDoor.m32(),
                Math.round(look.day(partial) * DAYS) + Math.min(0.98F, look.dims(partial)));
    }

    static Vector3f corner(Seen seen, int corner)
    {
        return new Vector3f((corner & 1) == 0 ? -seen.half : seen.half, (corner & 2) == 0 ? 0 : seen.tall, 0);
    }
}
