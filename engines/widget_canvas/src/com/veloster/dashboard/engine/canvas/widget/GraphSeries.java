package com.veloster.dashboard.engine.canvas.widget;


import java.util.Arrays;
import java.util.Comparator;

/** Immutable sorted time series; duplicate timestamps retain the last supplied sample. */
public final class GraphSeries {
    private final GraphSample[] samples;

    public GraphSeries(GraphSample[] input) {
        if (input == null) throw new IllegalArgumentException("samples are required");
        GraphSample[] sorted = input.clone();
        for (int i = 0; i < sorted.length; i++) {
            if (sorted[i] == null) throw new IllegalArgumentException("samples cannot contain null");
        }
        Arrays.sort(sorted, new Comparator<GraphSample>() {
            public int compare(GraphSample left, GraphSample right) {
                return left.timestampMillis < right.timestampMillis ? -1
                        : left.timestampMillis == right.timestampMillis ? 0 : 1;
            }
        });
        int size = 0;
        for (int i = 0; i < sorted.length; i++) {
            if (size > 0 && sorted[size - 1].timestampMillis == sorted[i].timestampMillis)
                sorted[size - 1] = sorted[i];
            else sorted[size++] = sorted[i];
        }
        samples = new GraphSample[size];
        System.arraycopy(sorted, 0, samples, 0, size);
    }

    public int size() { return samples.length; }

    public GraphSample sample(int index) { return samples[index]; }

    public GraphSample[] toArray() { return samples.clone(); }
}
