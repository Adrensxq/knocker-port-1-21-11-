package com.knockerhorror.knocker.logic;

import java.util.PriorityQueue;

/**
 * Замена system.runTimeout из Bedrock Script API: выполнить действие через N тиков сервера.
 * Работает только в главном потоке сервера (вызывается из END_SERVER_TICK).
 */
public final class Scheduler {
    private Scheduler() {}

    private record Task(long at, long seq, Runnable run) {}

    private static final PriorityQueue<Task> QUEUE = new PriorityQueue<>(
            (a, b) -> a.at != b.at ? Long.compare(a.at, b.at) : Long.compare(a.seq, b.seq));
    private static long now = 0;
    private static long seq = 0;

    public static long now() { return now; }

    public static void runLater(int ticks, Runnable r) {
        QUEUE.add(new Task(now + Math.max(0, ticks), seq++, r));
    }

    /** Вызывать один раз за тик сервера. */
    public static void tick() {
        now++;
        Task t;
        while ((t = QUEUE.peek()) != null && t.at <= now) {
            QUEUE.poll();
            try {
                t.run.run();
            } catch (RuntimeException e) {
                com.knockerhorror.knocker.KnockerMod.LOGGER.warn("Ошибка в отложенной задаче Knocker", e);
            }
        }
    }

    public static void clear() { QUEUE.clear(); }
}
