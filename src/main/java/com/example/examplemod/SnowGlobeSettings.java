package com.example.examplemod;

public record SnowGlobeSettings(
        String recordingName,
        long recordedAtEpochMs,
        double widthBlocks,
        double heightBlocks,
        String playbackMode,
        float speed,
        int startOffsetTicks,
        boolean mirror,
        int tintRgb,
        float opacity,
        boolean showPlayer,
        boolean showBlocks,
        boolean showLookVector,
        boolean locked
) {
    // 4 chunks = 4 * 16 * 16 = 1024 blocks max area
    public static final double MAX_AREA_BLOCKS = 4.0 * 16.0 * 16.0;
    public static final double MIN_DIMENSION_BLOCKS = 1.0;

    public static SnowGlobeSettings defaults() {
        return new SnowGlobeSettings(
                "Untitled Recording",
                0L,
                16.0,
                16.0,
                "ONCE",
                1.0f,
                0,
                false,
                0x55CCFF,
                0.65f,
                true,
                true,
                true,
                false
        );
    }

    public SnowGlobeSettings clamped() {
        String safeName = (recordingName == null || recordingName.isBlank())
                ? "Untitled Recording"
                : recordingName.substring(0, Math.min(recordingName.length(), 32));

        double w = clampDim(widthBlocks);
        double maxH = Math.max(MIN_DIMENSION_BLOCKS, MAX_AREA_BLOCKS / w);
        double h = Math.min(clampDim(heightBlocks), maxH);

        return new SnowGlobeSettings(
                safeName,
                Math.max(0L, recordedAtEpochMs),
                w,
                h,
                playbackMode == null ? "ONCE" : playbackMode,
                speed <= 0f ? 1.0f : speed,
                Math.max(0, startOffsetTicks),
                mirror,
                tintRgb,
                Math.clamp(opacity, 0.05f, 1.0f),
                showPlayer,
                showBlocks,
                showLookVector,
                locked
        );
    }

    private static double clampDim(double v) {
        if (!Double.isFinite(v) || v < MIN_DIMENSION_BLOCKS) return MIN_DIMENSION_BLOCKS;
        return Math.min(v, MAX_AREA_BLOCKS);
    }
}