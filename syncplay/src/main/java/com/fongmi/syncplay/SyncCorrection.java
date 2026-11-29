package com.fongmi.syncplay;

/**
 * 漂移纠偏的四级阶梯。
 *
 * <p>对照参考客户端的 {@code client.py::_changePlayerStateAccordingToGlobalState} 实现，
 * 按「代价从大到小」逐级收敛：
 *
 * <ol>
 *   <li>回退：本机超前 4 秒以上，直接 seek 回房间位置；</li>
 *   <li>快进：落后 5 秒以上且已持续 3 秒多，seek 到房间位置 +250ms；</li>
 *   <li>降速：超前 1.5 秒以上，降到 0.95 倍速让房间追上，收敛到 0.1 秒内恢复；</li>
 *   <li>微调：残余偏差超过 0.15 秒，用 ±0.5% 的速率慢慢磨，0.03 秒内停手。</li>
 * </ol>
 *
 * <p>原来「超过 1.5 秒就 seek」的做法每秒都在硬跳，画面卡顿、音频断裂，
 * 两台设备还会互相拉扯：这次修改把它换成上面这套逐级收敛。
 *
 * <p>约定 {@code diff = 本机位置 − 房间位置}，正数表示自己跑在前面。
 * 本类只做决策、不碰播放器，时间由调用方传入，因此可以完全用单测覆盖。
 */
public final class SyncCorrection {

    /** 一次纠偏动作：要么 seek，要么改速率，二者互斥。 */
    public static final class Outcome {

        public enum Kind {NONE, SEEK, RATE}

        static final Outcome NONE = new Outcome(Kind.NONE, 0, 1f);

        private final Kind kind;
        private final long seekToMs;
        private final float rate;

        private Outcome(Kind kind, long seekToMs, float rate) {
            this.kind = kind;
            this.seekToMs = seekToMs;
            this.rate = rate;
        }

        static Outcome seek(long seekToMs) {
            return new Outcome(Kind.SEEK, seekToMs, 1f);
        }

        static Outcome rate(float rate) {
            return new Outcome(Kind.RATE, 0, rate);
        }

        public Kind getKind() {
            return kind;
        }

        public boolean isSeek() {
            return kind == Kind.SEEK;
        }

        public boolean isRate() {
            return kind == Kind.RATE;
        }

        /** 仅 {@link Kind#SEEK} 有意义。 */
        public long getSeekToMs() {
            return seekToMs;
        }

        /** 仅 {@link Kind#RATE} 有意义：相对用户自己速度的倍率，1.0 表示还原。 */
        public float getRate() {
            return rate;
        }
    }

    /** 已把速度改掉，需要记得还原，否则用户会一直停在 0.95x。 */
    private boolean speedChanged;
    /** 微调档位：0 不动，-1 略慢，1 略快。 */
    private int nudgeLevel;
    private double smoothedDiff;
    private boolean hasSmoothed;
    /** 落后计时起点；见 {@link SyncTuning#FAST_FORWARD_RESET_MS}。 */
    private long behindSince;
    private boolean trackingBehind;

    /** 断开连接或换片时清空，下个房间从正常速度开始。 */
    public void reset() {
        speedChanged = false;
        nudgeLevel = 0;
        smoothedDiff = 0;
        hasSmoothed = false;
        behindSince = 0;
        trackingBehind = false;
    }

    /** 是否正处于被本类改过速度的状态。 */
    public boolean isSpeedChanged() {
        return speedChanged;
    }

    /**
     * @param diffMs        本机位置 − 房间位置，正数表示超前
     * @param targetMs      房间位置（毫秒）
     * @param paused        房间是否暂停
     * @param doSeek        远端是否显式发起了 seek
     * @param rateSupported 播放器是否支持变速
     * @param now           当前时间戳，用于落后计时
     */
    public Outcome decide(long diffMs, long targetMs, boolean paused, boolean doSeek, boolean rateSupported, long now) {
        if (doSeek) {
            clearSpeedState();
            trackingBehind = false;
            // 自己刚拖完进度也会被服务器回显一次，误差很小就不要再跳一下
            if (Math.abs(diffMs) <= SyncTuning.SEEK_GUARD_MS) return Outcome.NONE;
            return Outcome.seek(targetMs);
        }

        if (paused) {
            // 画面停住时没有「追」的概念，变速只会让人莫名其妙；
            // 先把速度还回去，恢复播放后阶梯会重新判定
            boolean restore = speedChanged;
            clearSpeedState();
            trackingBehind = false;
            return restore && rateSupported ? Outcome.rate(1f) : Outcome.NONE;
        }

        // 第一级：超前太多，回退
        if (diffMs > SyncTuning.REWIND_THRESHOLD_MS) {
            clearSpeedState();
            trackingBehind = false;
            return Outcome.seek(targetMs);
        }

        // 第二级：落后，且持续够久才快进，避免网络抖动导致的误跳
        long behind = -diffMs;
        if (behind > SyncTuning.FAST_FORWARD_BEHIND_MS) {
            if (!trackingBehind) {
                trackingBehind = true;
                behindSince = now;
            } else if (now - behindSince >= SyncTuning.FAST_FORWARD_THRESHOLD_MS - SyncTuning.FAST_FORWARD_BEHIND_MS
                    && behind > SyncTuning.FAST_FORWARD_THRESHOLD_MS) {
                // 和参考实现一致：快进后把计时点推到未来，形成一次冷却
                behindSince = now + SyncTuning.FAST_FORWARD_RESET_MS;
                clearSpeedState();
                return Outcome.seek(targetMs + SyncTuning.FAST_FORWARD_EXTRA_MS);
            }
        } else {
            trackingBehind = false;
        }

        // 播放器不支持变速（例如某些硬解 / 直播源）：只能靠上面的 seek 两级
        if (!rateSupported) return Outcome.NONE;

        // 第三级：超前一点，降速让房间追上
        if (diffMs > SyncTuning.SLOWDOWN_THRESHOLD_MS && !speedChanged) {
            speedChanged = true;
            nudgeLevel = 0;
            hasSmoothed = false;
            return Outcome.rate(SyncTuning.SLOWDOWN_RATE);
        }
        if (speedChanged && diffMs < SyncTuning.SLOWDOWN_RESET_MS) {
            clearSpeedState();
            return Outcome.rate(1f);
        }
        // 降速期间不再叠加微调，否则两层速率互相干扰
        if (speedChanged) return Outcome.NONE;

        // 第四级：残余偏差用 ±0.5% 磨平
        return nudge(diffMs);
    }

    private Outcome nudge(long diffMs) {
        double diff = diffMs / 1000.0;
        smoothedDiff = hasSmoothed ? smoothedDiff + SyncTuning.NUDGE_SMOOTHING * (diff - smoothedDiff) : diff;
        hasSmoothed = true;
        int level = nudgeLevel;
        if (level == 0) {
            if (smoothedDiff > SyncTuning.NUDGE_START_MS / 1000.0) level = -1;
            else if (smoothedDiff < -SyncTuning.NUDGE_START_MS / 1000.0) level = 1;
        } else if (level < 0) {
            if (smoothedDiff < SyncTuning.NUDGE_STOP_MS / 1000.0) level = 0;
        } else {
            if (smoothedDiff > -SyncTuning.NUDGE_STOP_MS / 1000.0) level = 0;
        }
        if (level == nudgeLevel) return Outcome.NONE;
        nudgeLevel = level;
        return Outcome.rate(1f + level * SyncTuning.NUDGE_RATE);
    }

    private void clearSpeedState() {
        speedChanged = false;
        nudgeLevel = 0;
        hasSmoothed = false;
    }
}
