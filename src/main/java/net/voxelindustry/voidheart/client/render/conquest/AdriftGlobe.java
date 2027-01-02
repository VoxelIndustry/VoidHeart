package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** One world adrift over a table: it grows out of the dark once its land is worked out, comes nearer while looked at and shrinks away once let go. */
final class AdriftGlobe implements AutoCloseable
{
    static final float COMING_TICKS = 60;
    static final float NEAR_TICKS   = 10;

    private static final double DRAWN     = 0.35;
    private static final double MOST_NEAR = 0.5;
    /** Blocks from the eye it never comes within. */
    private static final double KEPT_OFF  = 0.95;
    private static final double SENT_OFF  = 0.7;

    final int                    place;
    final int                    number;
    final WorldSpec              world;
    private final CompletableFuture<AdriftLand> building;

    private Optional<Account>    account;
    private @Nullable AdriftLand land;
    private @Nullable GpuBuffer  mesh;
    private int                  quads;
    private float                there;
    private float                wasThere;
    private float                near;
    private float                wasNear;
    private @Nullable Vec3       sentOff;
    private final float          coming;
    private float                steeped;

    AdriftGlobe(int place, Adrift.Drifting drifting)
    {
        this(place, drifting, COMING_TICKS);
    }

    AdriftGlobe(int place, Adrift.Drifting drifting, float coming)
    {
        this.coming = coming;
        this.place = place;
        this.number = drifting.number();
        this.world = drifting.world();
        this.account = drifting.past().account();
        this.building = CompletableFuture.supplyAsync(() -> new AdriftLand(new WarLand(WorldPlan.of(world))), Util.backgroundExecutor());
    }

    /** A war over it may have been lost since it was last told of. */
    void hear(Adrift.Drifting drifting)
    {
        account = drifting.past().account();
    }

    /** How the last war over it went, once it has thrown one back and its places can be named. */
    List<WarWords.Line> account()
    {
        return land == null ? List.of() : account.map(told -> WarWords.account(land.plan, told)).orElse(List.of());
    }

    /** Shows how much of its land a war over it has steeped. */
    void steep(float steeped)
    {
        this.steeped = steeped;
    }

    float steeped()
    {
        return steeped;
    }

    void tick(boolean lookedAt)
    {
        wasThere = there;
        wasNear = near;
        if (mesh != null)
            there = Math.clamp(there + (sentOff == null ? 1 : -1) / coming, 0, 1);
        near = Math.clamp(near + (lookedAt && sentOff == null ? 1 : -1) / NEAR_TICKS, 0, 1);
    }

    /** Has it stand as a scene has it, {@code there} and {@code near} from 0 to 1, drifting off {@code away} while it goes. */
    void stand(float there, float near, @Nullable Vec3 away)
    {
        this.there = wasThere = there;
        this.near = wasNear = near;
        sentOff = away;
    }

    /** @param away the way it drifts off, level or rising */
    void sendOff(Vec3 away)
    {
        if (sentOff == null)
            sentOff = away;
    }

    boolean leaving()
    {
        return sentOff != null;
    }

    boolean gone()
    {
        return sentOff != null && (mesh == null || there <= 0 && wasThere <= 0);
    }

    /** No render pass may be open. */
    void upload()
    {
        if (mesh != null || !building.isDone())
            return;
        land = building.join();
        mesh = WarGround.buffer(land.mesh, "Conquest world adrift");
        quads = land.mesh.length / Voxels.INTS_PER_QUAD;
    }

    float there(float partial)
    {
        float share = Mth.lerp(partial, wasThere, there);
        return share * share * (3 - 2 * share);
    }

    /** Whether it has come as near as it does and its lines can be read. */
    boolean near()
    {
        return near >= 1;
    }

    float near(float partial)
    {
        float share = Mth.lerp(partial, wasNear, near);
        return share * share * (3 - 2 * share);
    }

    /** Where its middle is, given where it hangs when nobody looks. */
    Vec3 at(Vec3 rest, Vec3 eye, float partial)
    {
        double away = rest.distanceTo(eye);
        double nearer = Math.clamp(away - KEPT_OFF, 0, Math.min(MOST_NEAR, away * DRAWN)) * near(partial);
        var at = away < 1.0E-3 ? rest : rest.lerp(eye, nearer / away);
        return sentOff == null ? at : at.add(sentOff.scale(SENT_OFF * (1 - there(partial))));
    }

    @Nullable AdriftLand land()
    {
        return land;
    }

    @Nullable GpuBuffer mesh()
    {
        return mesh;
    }

    int quads()
    {
        return quads;
    }

    @Override
    public void close()
    {
        if (mesh != null)
            mesh.close();
        mesh = null;
    }
}
