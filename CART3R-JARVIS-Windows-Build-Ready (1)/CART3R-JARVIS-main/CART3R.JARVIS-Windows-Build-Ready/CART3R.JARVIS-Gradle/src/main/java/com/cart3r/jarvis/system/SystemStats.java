package com.cart3r.jarvis.system;

import com.sun.management.OperatingSystemMXBean;

import java.lang.management.ManagementFactory;

/** Read-only machine telemetry for the HUD and the "system status" voice command. */
public final class SystemStats {

    /** cpu and memory are fractions between 0 and 1. */
    public record Snapshot(double cpu, double memory, long usedMb, long totalMb) {
    }

    private SystemStats() {
    }

    public static Snapshot snapshot() {
        OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        double cpu = clamp(os.getCpuLoad());
        long total = os.getTotalMemorySize();
        long used = total - os.getFreeMemorySize();
        double memory = total > 0 ? clamp((double) used / total) : 0;
        return new Snapshot(cpu, memory, used / (1024 * 1024), total / (1024 * 1024));
    }

    public static String spoken(Snapshot s) {
        return "Processor load is " + Math.round(s.cpu() * 100) + " percent, and memory is "
                + Math.round(s.memory() * 100) + " percent in use.";
    }

    /** The JVM reports -1 while it has no reading yet. */
    private static double clamp(double value) {
        if (Double.isNaN(value) || value < 0) {
            return 0;
        }
        return Math.min(value, 1);
    }
}
