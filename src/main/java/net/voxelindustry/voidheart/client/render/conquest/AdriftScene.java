package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.oculus.OculusRenderer;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The worlds adrift over one table, as its client was told of them. */
final class AdriftScene implements AutoCloseable
{
    private static final Vec3  RISES     = new Vec3(0, 1, 0);
    private static final float CALL_EASE = 0.08F;

    private final AdriftGlobe[]     hanging = new AdriftGlobe[Adrift.WORLDS];
    private final List<AdriftGlobe> leaving = new ArrayList<>();

    private int     version = -1;
    private boolean yours;
    private int     callColour;
    private float   call;
    private float   called;

    int version()
    {
        return version;
    }

    boolean yours()
    {
        return yours;
    }

    int callColour()
    {
        return callColour;
    }

    /** How much of what draws the next world is poured, following what was last heard. */
    float call()
    {
        return call;
    }

    /** The globe that came since it was last told of them, or null, also when it is told for the first time. */
    @Nullable AdriftGlobe hear(AdriftPayloads.Shown told)
    {
        boolean first = version < 0;
        AdriftGlobe came = null;
        version = told.version();
        yours = told.yours();
        called = told.called();
        if (told.colour() != 0)
            callColour = told.colour();
        for (int place = 0; place < hanging.length; place++)
        {
            var world = place < told.worlds().size() ? told.worlds().get(place).orElse(null) : null;
            var globe = hanging[place];
            if (globe != null && (world == null || globe.number != world.number()))
                release(place, RISES);
            if (world == null)
                continue;
            if (hanging[place] == null)
                came = hanging[place] = new AdriftGlobe(place, world);
            else
                hanging[place].hear(world);
        }
        return first ? null : came;
    }

    /** Sends one off at once, before the server says it is gone. */
    void letGo(AdriftGlobe globe, Vec3 away)
    {
        if (hanging[globe.place] == globe)
            release(globe.place, away);
    }

    private void release(int place, Vec3 away)
    {
        hanging[place].sendOff(away);
        leaving.add(hanging[place]);
        hanging[place] = null;
    }

    void tick(@Nullable AdriftGlobe lookedAt, FrontScene fronts)
    {
        for (var globe : hanging)
            if (globe != null)
                globe.steep(fronts.on(globe.number) instanceof FrontPayloads.Front front ? front.steeped() : 0);
        call += (called - call) * CALL_EASE;
        for (var globe : globes())
            globe.tick(globe == lookedAt);
        leaving.removeIf(globe ->
        {
            if (globe.gone())
                globe.close();
            return globe.gone();
        });
    }

    List<AdriftGlobe> globes()
    {
        var globes = new ArrayList<>(leaving);
        for (var globe : hanging)
            if (globe != null)
                globes.add(globe);
        return globes;
    }

    /** In the world, where a globe's middle is as seen from an eye. */
    static Vec3 middle(OculusFootprint footprint, AdriftGlobe globe, Vec3 eye, double seconds, float partial)
    {
        return globe.at(OculusRenderer.surface(footprint).add(AdriftPlaces.at(footprint, globe.place, seconds)), eye, partial);
    }

    static float radius(OculusFootprint footprint, AdriftGlobe globe)
    {
        return AdriftPlaces.radius(globe.world.size()) * AdriftPlaces.scale(footprint);
    }

    @Override
    public void close()
    {
        globes().forEach(AdriftGlobe::close);
        leaving.clear();
        Arrays.fill(hanging, null);
        version = -1;
    }
}
