package org.phoneblocker.android;

final class Deadline {
    static final long DAY = 24 * 60 * 60 * 1000L;
    static final long COOL = 2 * 60 * 60 * 1000L;
    static long checked(long duration) {
        if (duration != DAY && duration != COOL) throw new IllegalArgumentException("Invalid duration");
        return duration;
    }
    final int boot;
    final long duration;
    final long wallEnd;
    final long elapsedEnd;

    Deadline(int boot, long wallEnd, long elapsedEnd) {
        this(boot,wallEnd,elapsedEnd,DAY);
    }

    Deadline(int boot, long wallEnd, long elapsedEnd, long length) {
        duration = checked(length);
        this.boot = boot;
        this.wallEnd = wallEnd;
        this.elapsedEnd = elapsedEnd;
    }

    long remaining(int currentBoot, long now, long elapsed) {
        boolean sameBoot = currentBoot >= 0 && currentBoot == boot;
        long left = sameBoot ? elapsedEnd - elapsed : wallEnd - now;
        return Math.max(0, Math.min(duration, left));
    }
}
