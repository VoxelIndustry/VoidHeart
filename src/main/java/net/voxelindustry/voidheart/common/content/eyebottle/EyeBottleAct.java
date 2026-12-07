package net.voxelindustry.voidheart.common.content.eyebottle;

import com.geckolib.animation.RawAnimation;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * What the eye in a bottle does next. Each act starts and ends on the eye at rest, so any may follow any other. Calm ones fill most of the time and a lively
 * one comes now and then, never twice running, and no act repeats right after itself, so the bottle never settles into a loop a player could learn.
 */
public enum EyeBottleAct
{
    DRIFT("drift", 4, false),
    SINK("sink", 2, false),
    GLANCE("glance", 3, false),
    GAZE_UP("gaze_up", 2, false),
    KNOCK("knock", 1, true),
    TUMBLE("tumble", 1, true);

    private final RawAnimation animation;
    private final int          weight;
    private final boolean      lively;

    EyeBottleAct(String name, int weight, boolean lively)
    {
        animation = RawAnimation.begin().thenPlay(name);
        this.weight = weight;
        this.lively = lively;
    }

    public RawAnimation animation()
    {
        return animation;
    }

    public boolean isLively()
    {
        return lively;
    }

    public static EyeBottleAct next(@Nullable EyeBottleAct last, RandomGenerator random)
    {
        var choices = followers(last);
        int roll = random.nextInt(choices.stream().mapToInt(act -> act.weight).sum());
        for (var act : choices)
        {
            roll -= act.weight;
            if (roll < 0)
                return act;
        }
        return choices.getLast();
    }

    static List<EyeBottleAct> followers(@Nullable EyeBottleAct last)
    {
        return Arrays.stream(values())
                .filter(act -> act != last)
                .filter(act -> last == null || !last.lively || !act.lively)
                .toList();
    }
}
