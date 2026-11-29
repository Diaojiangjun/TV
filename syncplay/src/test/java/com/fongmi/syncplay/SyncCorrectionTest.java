package com.fongmi.syncplay;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 纠偏阶梯的边界行为。阈值来自参考客户端，测试的意义是防止「顺手调一下」把
 * 每秒硬跳的老毛病改回来——每个用例都对应一个真实场景。
 */
public class SyncCorrectionTest {

    private static final long NOW = 1_000_000;

    private SyncCorrection.Outcome decide(SyncCorrection correction, long diffMs, boolean paused, boolean doSeek) {
        return correction.decide(diffMs, 60_000, paused, doSeek, true, NOW);
    }

    @Test
    public void ignoresDriftBelowNudgeStart() {
        SyncCorrection correction = new SyncCorrection();
        assertFalse(decide(correction, 100, false, false).isRate());
    }

    @Test
    public void slowsDownWhenAhead() {
        SyncCorrection.Outcome outcome = decide(new SyncCorrection(), 1_600, false, false);
        assertTrue(outcome.isRate());
        assertEquals(SyncTuning.SLOWDOWN_RATE, outcome.getRate(), 0.0001f);
    }

    @Test
    public void rewindsOnlyPastFourSeconds() {
        SyncCorrection quiet = new SyncCorrection();
        assertFalse(decide(quiet, 3_900, false, false).isSeek());
        SyncCorrection.Outcome outcome = decide(new SyncCorrection(), 4_100, false, false);
        assertTrue(outcome.isSeek());
        assertEquals(60_000, outcome.getSeekToMs());
    }

    @Test
    public void appliesRemoteSeekImmediately() {
        SyncCorrection.Outcome outcome = decide(new SyncCorrection(), 2_000, false, true);
        assertTrue(outcome.isSeek());
        assertEquals(60_000, outcome.getSeekToMs());
    }

    @Test
    public void ignoresEchoOfOwnSeek() {
        // 自己拖完进度，服务器会带着 doSeek 回显一次；误差很小就不要再跳一下
        assertFalse(decide(new SyncCorrection(), 300, false, true).isSeek());
    }

    @Test
    public void fastForwardWaitsForSustainedLag() {
        SyncCorrection correction = new SyncCorrection();
        // 落后 2 秒：只走微调，不跳
        assertFalse(decide(correction, -2_000, false, false).isSeek());
        // 落后 5.2 秒但只持续了 2 秒：仍然不跳
        assertFalse(correction.decide(-5_200, 60_000, false, false, true, NOW + 2_000).isSeek());
        // 持续超过 3.25 秒且落后 > 5 秒：快进，并多给 250ms
        SyncCorrection.Outcome outcome = correction.decide(-5_200, 60_000, false, false, true, NOW + 3_400);
        assertTrue(outcome.isSeek());
        assertEquals(60_000 + SyncTuning.FAST_FORWARD_EXTRA_MS, outcome.getSeekToMs());
    }

    @Test
    public void fastForwardResetsLagClock() {
        SyncCorrection correction = new SyncCorrection();
        assertFalse(correction.decide(-5_200, 60_000, false, false, true, NOW).isSeek());
        assertTrue(correction.decide(-5_200, 60_000, false, false, true, NOW + 3_400).isSeek());
        // 刚快进过，紧接着的一次不重复跳
        assertFalse(correction.decide(-5_200, 60_000, false, false, true, NOW + 4_000).isSeek());
    }

    @Test
    public void restoresSpeedOnceConverged() {
        SyncCorrection correction = new SyncCorrection();
        assertEquals(SyncTuning.SLOWDOWN_RATE, decide(correction, 1_600, false, false).getRate(), 0.0001f);
        SyncCorrection.Outcome outcome = decide(correction, 50, false, false);
        assertTrue(outcome.isRate());
        assertEquals(1f, outcome.getRate(), 0.0001f);
        assertFalse(correction.isSpeedChanged());
    }

    @Test
    public void nudgesWithHalfPercent() {
        SyncCorrection slow = new SyncCorrection();
        assertEquals(1f - SyncTuning.NUDGE_RATE, decide(slow, 200, false, false).getRate(), 0.0001f);
        SyncCorrection fast = new SyncCorrection();
        assertEquals(1f + SyncTuning.NUDGE_RATE, decide(fast, -200, false, false).getRate(), 0.0001f);
    }

    @Test
    public void nudgeStopsInsideStopBand() {
        SyncCorrection correction = new SyncCorrection();
        assertEquals(1f - SyncTuning.NUDGE_RATE, decide(correction, 200, false, false).getRate(), 0.0001f);
        // 偏差归零后，平滑值需要几次才落回 0.03 秒以内
        boolean restored = false;
        for (int i = 0; i < 30 && !restored; i++) {
            SyncCorrection.Outcome outcome = decide(correction, 0, false, false);
            restored = outcome.isRate() && Math.abs(outcome.getRate() - 1f) < 0.0001f;
        }
        assertTrue(restored);
    }

    @Test
    public void pauseRestoresSpeedWithoutSeeking() {
        SyncCorrection correction = new SyncCorrection();
        assertEquals(SyncTuning.SLOWDOWN_RATE, decide(correction, 1_600, false, false).getRate(), 0.0001f);
        SyncCorrection.Outcome outcome = decide(correction, 3_000, true, false);
        assertFalse(outcome.isSeek());
        assertEquals(1f, outcome.getRate(), 0.0001f);
    }

    @Test
    public void fallsBackToSeekWhenRateUnsupported() {
        SyncCorrection correction = new SyncCorrection();
        assertFalse(correction.decide(2_000, 60_000, false, false, false, NOW).isRate());
        assertTrue(correction.decide(4_500, 60_000, false, false, false, NOW).isSeek());
    }

    @Test
    public void resetClearsSpeedState() {
        SyncCorrection correction = new SyncCorrection();
        decide(correction, 1_600, false, false);
        assertTrue(correction.isSpeedChanged());
        correction.reset();
        assertFalse(correction.isSpeedChanged());
        assertEquals(SyncTuning.SLOWDOWN_RATE, decide(correction, 1_600, false, false).getRate(), 0.0001f);
    }
}
