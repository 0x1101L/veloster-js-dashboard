package com.veloster.dashboard.engine.canvas.widget;


/** Immutable data and validity mask for one time-series graph. */
public final class GraphWidget {
    private static final long MAX_EXACT_FLOAT_MILLIS = 1L << 24;
    public final float x;
    public final float y;
    public final float width;
    public final float height;
    private final float[] samplesX;
    private final float[] samplesY;
    private final boolean[] valid;
    private final boolean[] breakBefore;
    private final boolean timestampGapPolicy;
    private final float timestampWindowDuration;

    public GraphWidget(float x, float y, float width, float height,
                       float[] samplesX, float[] samplesY, boolean[] valid) {
        this(x, y, width, height, samplesX, samplesY, valid, null, false, 0);
    }

    public GraphWidget(float x, float y, float width, float height,
                       float[] samplesX, float[] samplesY, boolean[] valid, boolean[] breakBefore) {
        this(x, y, width, height, samplesX, samplesY, valid, breakBefore, false, 0);
    }

    private GraphWidget(float x, float y, float width, float height,
                        float[] samplesX, float[] samplesY, boolean[] valid, boolean[] breakBefore,
                        boolean timestampGapPolicy, float timestampWindowDuration) {
        if (!finite(x) || !finite(y) || !finite(width) || !finite(height)
                || width <= 0 || height <= 0 || !finite(x + width) || !finite(y + height)) {
            throw new IllegalArgumentException("graph bounds must be finite and positive");
        }
        if (samplesX == null || samplesY == null || samplesX.length != samplesY.length
                || (valid != null && valid.length != samplesX.length)
                || (breakBefore != null && breakBefore.length != samplesX.length)) {
            throw new IllegalArgumentException("graph sample arrays must be present and aligned");
        }
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.samplesX = samplesX.clone();
        this.samplesY = samplesY.clone();
        this.valid = valid == null ? new boolean[samplesX.length] : valid.clone();
        this.breakBefore = breakBefore == null ? new boolean[samplesX.length] : breakBefore.clone();
        this.timestampGapPolicy = timestampGapPolicy;
        this.timestampWindowDuration = timestampWindowDuration;
        if (valid == null) {
            for (int i = 0; i < this.valid.length; i++) {
                this.valid[i] = finite(this.samplesX[i]) && finite(this.samplesY[i]);
            }
        }
        for (int i = 0; i < this.valid.length; i++) {
            if (this.valid[i] && (!finite(this.samplesX[i]) || !finite(this.samplesY[i]))) {
                throw new IllegalArgumentException("valid graph samples must be finite");
            }
        }
    }

    /** Converts timestamped semantic samples into graph coordinates without filling gaps. */
    public static GraphWidget fromSeries(float x, float y, float width, float height,
                                         GraphSeries series) {
        if (series == null) throw new IllegalArgumentException("graph series is required");
        int count = series.size();
        float[] times = new float[count];
        float[] values = new float[count];
        boolean[] valid = new boolean[count];
        boolean[] breakBefore = new boolean[count];
        long origin = count == 0 ? 0 : series.sample(0).timestampMillis;
        for (int i = 0; i < count; i++) {
            GraphSample sample = series.sample(i);
            if (sample.timestampMillis < origin
                    || sample.timestampMillis - origin > MAX_EXACT_FLOAT_MILLIS) {
                throw new IllegalArgumentException("timestamp range exceeds supported graph span");
            }
            long delta = sample.timestampMillis - origin;
            times[i] = (float) delta;
            values[i] = sample.value;
            valid[i] = sample.isValid();
            breakBefore[i] = sample.breakBefore;
        }
        return new GraphWidget(x, y, width, height, times, values, valid, breakBefore, true, 0);
    }

    /** Maps absolute timestamps onto a fixed [now-duration, now] viewport. */
    public static GraphWidget fromWindowSeries(float x, float y, float width, float height,
                                                long nowMillis, long durationMillis,
                                                GraphSeries series) {
        if (series == null) throw new IllegalArgumentException("graph series is required");
        if (nowMillis < 0 || durationMillis <= 0) {
            throw new IllegalArgumentException("graph window requires non-negative now and positive duration");
        }
        // Negative while uptime is shorter than the window; the axis must keep its labelled span.
        long left = nowMillis - durationMillis;
        int low = 0;
        int high = series.size();
        while (low < high) {
            int middle = low + (high - low) / 2;
            if (series.sample(middle).timestampMillis < left) low = middle + 1;
            else high = middle;
        }
        int lowerBound = low;
        int firstInside = lowerBound;
        int boundaryPredecessor = lowerBound;
        low = lowerBound;
        high = series.size();
        while (low < high) {
            int middle = low + (high - low) / 2;
            if (series.sample(middle).timestampMillis <= nowMillis) low = middle + 1;
            else high = middle;
        }
        int endExclusive = low;
        int lastBefore = boundaryPredecessor - 1;
        int kept = endExclusive - boundaryPredecessor;
        boolean includePrevious = lastBefore >= 0 && boundaryPredecessor < endExclusive && series.sample(lastBefore).isValid()
                && series.sample(boundaryPredecessor).isValid() && !series.sample(boundaryPredecessor).breakBefore
                && series.sample(boundaryPredecessor).timestampMillis - series.sample(lastBefore).timestampMillis <= 2000;
        if (includePrevious) kept++;
        if (durationMillis > MAX_EXACT_FLOAT_MILLIS) {
            throw new IllegalArgumentException("timestamp range exceeds supported graph span");
        }
        float[] times = new float[kept];
        float[] values = new float[kept];
        boolean[] valid = new boolean[kept];
        boolean[] breaks = new boolean[kept];
        int index = 0;
        if (includePrevious) {
            GraphSample sample = series.sample(lastBefore);
            times[index] = (float) (sample.timestampMillis - left);
            values[index] = sample.value;
            valid[index] = true;
            breaks[index] = sample.breakBefore;
            index++;
        }
        for (int i = boundaryPredecessor; i < endExclusive; i++) {
            GraphSample sample = series.sample(i);
            long delta = sample.timestampMillis - left;
            if (delta > MAX_EXACT_FLOAT_MILLIS) {
                throw new IllegalArgumentException("timestamp range exceeds supported graph span");
            }
            times[index] = (float) delta;
            values[index] = sample.value;
            valid[index] = sample.isValid();
            breaks[index] = sample.breakBefore;
            index++;
        }
        return new GraphWidget(x, y, width, height, times, values, valid, breaks, true,
                (float) durationMillis);
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    public int sampleCount() { return samplesX.length; }
    public float xAt(int index) { return samplesX[index]; }
    public float yAt(int index) { return samplesY[index]; }
    public boolean isValid(int index) { return valid[index]; }
    public boolean breaksBefore(int index) { return breakBefore[index]; }
    public boolean hasTimestampGapPolicy() { return timestampGapPolicy; }
    public float timestampWindowDuration() { return timestampWindowDuration; }
    public float[] samplesX() { return samplesX.clone(); }
    public float[] samplesY() { return samplesY.clone(); }
    public boolean[] validity() { return valid.clone(); }
    public boolean[] breaksBefore() { return breakBefore.clone(); }
}
