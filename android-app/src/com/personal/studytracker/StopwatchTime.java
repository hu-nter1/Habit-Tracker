package com.personal.studytracker;

final class StopwatchTime {
    static long elapsedMillis(long accumulatedMillis, long startedAtMillis,
            long startedAtElapsedMillis, long nowMillis, long nowElapsedMillis,
            boolean running) {
        if (!running) return accumulatedMillis;
        long segment = startedAtElapsedMillis > 0L && nowElapsedMillis >= startedAtElapsedMillis
                ? nowElapsedMillis - startedAtElapsedMillis
                : Math.max(0L, nowMillis - startedAtMillis);
        return accumulatedMillis + segment;
    }

    static long notificationStartTime(long elapsedMillis, long nowMillis) {
        return nowMillis - elapsedMillis;
    }

    private StopwatchTime() {}
}
