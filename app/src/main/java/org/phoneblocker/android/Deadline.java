package org.phoneblocker.android;

final class Deadline {
    static final long DAY = 24 * 60 * 60 * 1000L;
    final int boot;
    final long wallEnd;
    final long elapsedEnd;

    Deadline(int boot, long wallEnd, long elapsedEnd) {
        this.boot = boot;
        this.wallEnd = wallEnd;
        this.elapsedEnd = elapsedEnd;
    }

    long remaining(int currentBoot, long now, long elapsed) {
        boolean sameBoot = currentBoot >= 0 && currentBoot == boot;
        long left = sameBoot ? elapsedEnd - elapsed : wallEnd - now;
        return Math.max(0, Math.min(DAY, left));
    }
}
