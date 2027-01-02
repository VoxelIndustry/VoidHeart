package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.portal.GateLook;

/**
 * How far open a portal is and how far the land beyond it is steeped, eased from one telling to the next. A portal seen opening starts as a pinprick at its
 * core; one that shuts closes back to it, unless its landing fell: then it goes dark, and comes down in shards. Pure and unit tested.
 */
final class DoorLook
{
    static final float OPENS = GateLook.OPENS, CLOSES = 20, DARKENS = 5, FALLS = 46;

    private static final float PRICK = 0.16F, PRICKS_FOR = 0.2F;
    private static final float LANDING_REACHES = 24, WORLD_REACHES = 460;
    private static final float EASES = 0.03F, ALARMED = 0.09F;
    /** How much of its light a portal is short of while its landing may fall, always and at the worst of its flickers. */
    private static final float DIMS = 0.1F, GUTTERS = 0.55F;
    /** How long ago in ticks something may have happened and still be seen happening. */
    private static final long  SEEN_WITHIN = 60;

    enum Phase
    {
        SHUT,
        OPEN,
        CLOSING,
        DARK,
        FALLING
    }

    private boolean told;
    private long    openedAt, shutAt;
    private boolean open, fell;
    private float   ticks, wide, shutFor;
    private float   steeped, wasSteeped, day = 1, wasDay = 1, camp, wasCamp, alarm, wasAlarm;
    private long    beats;

    /** @return whether it opened just now, onto a world not seen yet */
    boolean tick(GateLook look, long gameTime)
    {
        boolean opened = look.world().isPresent() && look.open() && (!told || !open || openedAt != look.openedAt());
        if (opened)
        {
            openedAt = look.openedAt();
            // A client's own clock may trail the server's, so it is timed from when it is first seen
            ticks = gameTime - openedAt < SEEN_WITHIN ? 0 : OPENS;
            settle(look);
        }
        else if (!told)
            shutFor = look.shutAt() > gameTime - SEEN_WITHIN ? 0 : FALLS * 10;
        else if (open && !look.open())
            shutFor = 0;
        told = true;
        open = look.world().isPresent() && look.open();
        fell = look.fell();
        shutAt = look.shutAt();
        ticks++;
        shutFor++;
        wasSteeped = steeped;
        wasDay = day;
        wasCamp = camp;
        wasAlarm = alarm;
        beats++;
        alarm += ((open && look.storming().dire() ? 1 : 0) - alarm) * ALARMED;
        steeped += (steepedTo(look) - steeped) * EASES;
        day += (dayOf(look) - day) * EASES;
        camp += (campOf(look) - camp) * EASES;
        return opened;
    }

    private void settle(GateLook look)
    {
        steeped = wasSteeped = steepedTo(look);
        day = wasDay = dayOf(look);
        camp = wasCamp = campOf(look);
    }

    Phase phase(float partial)
    {
        if (!told || open)
            return open ? Phase.OPEN : Phase.SHUT;
        float since = shutFor + partial;
        if (!fell)
            return since < CLOSES ? Phase.CLOSING : Phase.SHUT;
        return since < DARKENS ? Phase.DARK : since < DARKENS + FALLS ? Phase.FALLING : Phase.SHUT;
    }

    /** How long its shards have been falling. */
    float falling(float partial)
    {
        return shutFor + partial - DARKENS;
    }

    /** How far round its core it is open, of the whole way across it. */
    float opened(float partial, float whole)
    {
        if (phase(partial) == Phase.CLOSING)
            return whole * (1 - eased((shutFor + partial) / CLOSES));
        return openedFor(ticks - 1 + partial, whole);
    }

    static float openedFor(float ticks, float whole)
    {
        float along = Math.clamp(ticks / OPENS, 0, 1);
        if (along >= 1)
            return whole * 2;
        return along < PRICKS_FOR ? PRICK * eased(along / PRICKS_FOR) : PRICK + (whole - PRICK) * eased((along - PRICKS_FOR) / (1 - PRICKS_FOR));
    }

    float steeped(float partial)
    {
        return wasSteeped + (steeped - wasSteeped) * partial;
    }

    float day(float partial)
    {
        return wasDay + (day - wasDay) * partial;
    }

    float camp(float partial)
    {
        return wasCamp + (camp - wasCamp) * partial;
    }

    /** How surely its landing may fall. */
    float alarm(float partial)
    {
        return wasAlarm + (alarm - wasAlarm) * partial;
    }

    /** How much of its light it is short of, guttering at no steady time as a flame in a draught does. */
    float dims(float partial)
    {
        float draught = 0.62F * waver(beats + partial, 11) + 0.38F * waver(beats + partial + 400, 3.7F);
        return alarm(partial) * (DIMS + GUTTERS * eased((draught - 0.48F) / 0.4F));
    }

    private static float waver(float ticks, float every)
    {
        int beat = (int) Math.floor(ticks / every);
        float into = eased(ticks / every - beat);
        return drawn(beat) * (1 - into) + drawn(beat + 1) * into;
    }

    private static float drawn(int beat)
    {
        double drawn = Math.sin(beat * 12.9898 + 4.1) * 43758.5453;
        return (float) (drawn - Math.floor(drawn));
    }

    /** How far out from the portal the land is steeped, in blocks: over the landing first, then on over the rest of the world. */
    static float steepedTo(GateLook look)
    {
        float landing = look.landing() / (float) GateLook.STEPS, taken = look.taken() / (float) GateLook.STEPS;
        return look.landing() < GateLook.STEPS ? landing * LANDING_REACHES : LANDING_REACHES + (float) Math.pow(taken, 1.6) * WORLD_REACHES;
    }

    static float dayOf(GateLook look)
    {
        return (float) Math.clamp(1 - look.gloom(), 0, 1);
    }

    static float campOf(GateLook look)
    {
        return Math.min(1, look.landing() * 1.6F / GateLook.STEPS);
    }

    static float eased(float share)
    {
        float clamped = Math.clamp(share, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }
}
