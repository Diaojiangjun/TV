package com.fongmi.syncplay;

/**
 * 协议相关的数值约定集中在这里，避免散落在会话类里。
 *
 * <p>带「官方」注释的几项来自参考客户端的 {@code constants.py}，其中长度限制
 * （{@code MAX_CHAT_MESSAGE_LENGTH}/{@code MAX_USERNAME_LENGTH}/{@code MAX_ROOM_NAME_LENGTH}）
 * 超出会被服务器静默丢弃，不是可调参数，改动前必须先确认服务器行为。
 *
 * <p>纠偏阈值同样取自官方原值（{@code DEFAULT_REWIND_THRESHOLD} 等），但它们是调参项：
 * 参考客户端允许用户在设置里改，我们没开放，就固定成默认值。
 * 单位统一用毫秒，和播放器 API 对齐，避免在会话里到处做秒/毫秒换算。
 */
public final class SyncTuning {

    private SyncTuning() {
    }

    /** 官方限制：单条聊天消息 150 字符。 */
    public static final int CHAT_LIMIT = 150;

    /** 官方限制：用户名 16 字符。 */
    public static final int USERNAME_LIMIT = 16;

    /** 官方限制：房间名 35 字符。 */
    public static final int ROOM_LIMIT = 35;

    /** 本地策略：seek 后允许的误差，用于吞掉「自己 seek 被服务器回显」的那一次。 */
    public static final long SEEK_GUARD_MS = 400;

    /** 官方 {@code DEFAULT_REWIND_THRESHOLD}：本机比房间超前 4 秒才回退。 */
    public static final long REWIND_THRESHOLD_MS = 4000;

    /** 官方 {@code DEFAULT_FASTFORWARD_THRESHOLD}：落后 5 秒才考虑快进。 */
    public static final long FAST_FORWARD_THRESHOLD_MS = 5000;

    /** 官方 {@code FASTFORWARD_BEHIND_THRESHOLD}：落后超过这里才开始计时，等到持续够久才真的快进。 */
    public static final long FAST_FORWARD_BEHIND_MS = 1750;

    /** 官方 {@code FASTFORWARD_EXTRA_TIME}：快进多给 250ms，补偿这次 seek 本身的耗时。 */
    public static final long FAST_FORWARD_EXTRA_MS = 250;

    /** 官方 {@code FASTFORWARD_RESET_THRESHOLD}：快进一次后，下一次判定的冷却。 */
    public static final long FAST_FORWARD_RESET_MS = 3000;

    /** 官方 {@code SLOWDOWN_RATE}：超前时降到 0.95 倍速追，不硬跳。 */
    public static final float SLOWDOWN_RATE = 0.95f;

    /** 官方 {@code DEFAULT_SLOWDOWN_KICKIN_THRESHOLD}：超前 1.5 秒开始降速。 */
    public static final long SLOWDOWN_THRESHOLD_MS = 1500;

    /** 官方 {@code SLOWDOWN_RESET_THRESHOLD}：收敛到 0.1 秒以内就恢复正常速度。 */
    public static final long SLOWDOWN_RESET_MS = 100;

    /** 官方 {@code NUDGE_RATE}：最后一级微调只有千分之五。 */
    public static final float NUDGE_RATE = 0.005f;

    /** 官方 {@code NUDGE_START}：平滑后的偏差超过 0.15 秒才启用微调。 */
    public static final long NUDGE_START_MS = 150;

    /** 官方 {@code NUDGE_STOP}：回到 0.03 秒以内就停止微调，避免来回切。 */
    public static final long NUDGE_STOP_MS = 30;

    /** 官方 {@code NUDGE_SMOOTHING}：偏差的一阶低通系数，滤掉网络抖动。 */
    public static final float NUDGE_SMOOTHING = 0.3f;

    /** 本地策略：聊天只保留最近 200 条，纯内存，不落盘。 */
    public static final int MESSAGE_LIMIT = 200;

    /** 本地策略：连续重连次数上限。 */
    public static final int RECONNECT_LIMIT = 5;

    /** 本地策略：重连间隔。 */
    public static final long RECONNECT_DELAY_MS = 3000;

    /** 本地策略：握手超时。 */
    public static final long CONNECT_TIMEOUT_MS = 12000;
}
