package com.fongmi.syncplay;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * 这几项不是可调参数，是服务器的硬限制（参考客户端 constants.py）：
 * 超长会被静默丢弃，改小会截断用户输入，改大会导致消息发不出去。
 * 用一个显式断言把它们钉住，避免以后「顺手调大一点」。
 */
public class SyncTuningTest {

    @Test
    public void matchesServerLimits() {
        assertEquals(150, SyncTuning.CHAT_LIMIT);
        assertEquals(16, SyncTuning.USERNAME_LIMIT);
        assertEquals(35, SyncTuning.ROOM_LIMIT);
    }

    /**
     * 纠偏阈值是可调项，但默认值必须和参考客户端一致，否则两台设备的行为会跟
     * 官方客户端和其他第三方客户端对不上。改动这里要同时改客户端文档。
     */
    @Test
    public void matchesReferenceLadder() {
        assertEquals(4000, SyncTuning.REWIND_THRESHOLD_MS);
        assertEquals(5000, SyncTuning.FAST_FORWARD_THRESHOLD_MS);
        assertEquals(1750, SyncTuning.FAST_FORWARD_BEHIND_MS);
        assertEquals(250, SyncTuning.FAST_FORWARD_EXTRA_MS);
        assertEquals(3000, SyncTuning.FAST_FORWARD_RESET_MS);
        assertEquals(1500, SyncTuning.SLOWDOWN_THRESHOLD_MS);
        assertEquals(100, SyncTuning.SLOWDOWN_RESET_MS);
        assertEquals(0.95f, SyncTuning.SLOWDOWN_RATE, 0.0001f);
        assertEquals(0.005f, SyncTuning.NUDGE_RATE, 0.0001f);
        assertEquals(150, SyncTuning.NUDGE_START_MS);
        assertEquals(30, SyncTuning.NUDGE_STOP_MS);
        assertEquals(0.3f, SyncTuning.NUDGE_SMOOTHING, 0.0001f);
    }
}
