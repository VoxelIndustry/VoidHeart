package net.voxelindustry.voidheart.common.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VoiceQueueTest
{
    @Test
    void anUnheldLineGoesOutAtOnce()
    {
        var queue = new VoiceQueue<String>();
        assertThat(queue.offer("near", 10)).isEqualTo("near");
        assertThat(queue.flush(10)).isNull();
    }

    @Test
    void aHeldLineWaitsAndOnlyTheLatestComesAfter()
    {
        var queue = new VoiceQueue<String>();
        queue.hold(100, 60);
        assertThat(queue.offer("near", 120)).isNull();
        assertThat(queue.offer("past", 130)).isNull();
        assertThat(queue.flush(159)).isNull();
        assertThat(queue.flush(160)).isEqualTo("past");
        assertThat(queue.flush(161)).isNull();
        assertThat(queue.isIdle(161)).isTrue();
    }

    @Test
    void aLineSpokenTheTickTheHoldEndsIsNeverCoveredByTheOlderOne()
    {
        var queue = new VoiceQueue<String>();
        queue.hold(100, 60);
        assertThat(queue.offer("near", 120)).isNull();
        // The newer line is spoken before the tick's flush runs
        assertThat(queue.offer("past", 160)).isEqualTo("past");
        assertThat(queue.flush(160)).isNull();
    }

    @Test
    void aNewUrgentMessageExtendsTheHold()
    {
        var queue = new VoiceQueue<String>();
        queue.hold(100, 60);
        queue.hold(140, 60);
        assertThat(queue.offer("near", 170)).isNull();
        assertThat(queue.flush(170)).isNull();
        assertThat(queue.flush(200)).isEqualTo("near");
    }
}
