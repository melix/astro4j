/*
 * Copyright 2023-2023 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package me.champeau.a4j.jsolex.processing.sun;

import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.jsolex.processing.util.ParallelExecutor;
import me.champeau.a4j.jsolex.processing.util.ProcessingLogContext;
import me.champeau.a4j.jsolex.processing.util.ProcessingException;
import me.champeau.a4j.math.image.ImageMath;
import me.champeau.a4j.ser.ImageGeometry;
import me.champeau.a4j.ser.SerFileReader;
import me.champeau.a4j.ser.bayer.ImageConverter;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.locks.ReentrantLock;

import static me.champeau.a4j.jsolex.processing.util.Constants.message;

/**
 * Computes an average image from multiple frames in a SER file.
 * This class processes frames in parallel, filters out frames that are too dark,
 * and computes an incremental average to produce a single averaged image.
 */
public class AverageImageCreator {
    /**
     * Fraction of the brightest frame mean below which a frame is excluded from the average.
     */
    public static final float FRAME_INCLUSION_THRESHOLD = 0.5f;
    /**
     * Fraction of the brightest column mean below which the disk is considered to be off the slit.
     */
    private static final float OFF_DISK_THRESHOLD = 0.5f;

    private static final int IO_PARALLELISM = Runtime.getRuntime().availableProcessors();

    private final ImageConverter<float[][]> imageConverter;
    private final ProgressOperation rootOperation;
    private final Broadcaster broadcaster;
    private final boolean computeOffDiskAverage;

    private float[][] averageImage;
    private OffDiskAverage offDiskAverage;

    /**
     * Creates a new average image creator.
     *
     * @param imageConverter the converter for processing raw frame data
     * @param rootOperation  the root progress operation for reporting progress
     * @param broadcaster    the broadcaster for publishing progress events
     */
    public AverageImageCreator(ImageConverter<float[][]> imageConverter,
                               ProgressOperation rootOperation,
                               Broadcaster broadcaster) {
        this(imageConverter, rootOperation, broadcaster, false);
    }

    /**
     * Creates a new average image creator.
     *
     * @param imageConverter        the converter for processing raw frame data
     * @param rootOperation         the root progress operation for reporting progress
     * @param broadcaster           the broadcaster for publishing progress events
     * @param computeOffDiskAverage whether to also average the frames where the disk is off the slit
     */
    public AverageImageCreator(ImageConverter<float[][]> imageConverter,
                               ProgressOperation rootOperation,
                               Broadcaster broadcaster,
                               boolean computeOffDiskAverage) {
        this.imageConverter = imageConverter;
        this.rootOperation = rootOperation;
        this.broadcaster = broadcaster;
        this.computeOffDiskAverage = computeOffDiskAverage;
    }

    /**
     * Computes the average image from all frames in the SER file.
     * Frames with mean intensity below 50% of the maximum are excluded.
     * Processing is performed in parallel for efficiency.
     *
     * @param reader the SER file reader containing the frames to average
     */
    public void computeAverageImage(SerFileReader reader) {
        int frameCount = reader.header().frameCount();
        ImageGeometry geometry = reader.header().geometry();
        var limbDetectionMessage = message("computing.average.image.limb.detect");
        var imageMath = ImageMath.newCpuInstance();
        int height = geometry.height();
        int width = geometry.width();
        var progressOperation = rootOperation.createChild(limbDetectionMessage);
        var sampleFrameIds = sampleFrameIds(frameCount);
        int sampleCount = sampleFrameIds.size();
        double totalFrames = sampleCount + frameCount;
        var maxima = findMaximaBySampling(reader, sampleFrameIds, totalFrames, progressOperation, geometry, imageMath);
        var threshold = FRAME_INCLUSION_THRESHOLD * maxima.frameMean();
        var offDiskThreshold = OFF_DISK_THRESHOLD * maxima.columnMean();

        // Per-thread sum accumulators (double precision to avoid overflow) to eliminate lock contention
        var accumulators = new ConcurrentLinkedQueue<double[][]>();
        var counters = new ConcurrentLinkedQueue<int[]>();
        var localAccumulator = ThreadLocal.withInitial(() -> {
            var sum = new double[height][width];
            accumulators.add(sum);
            var count = new int[]{0};
            counters.add(count);
            return new Object[]{sum, count};
        });

        // Per-lane pre-allocated conversion buffer: each lane in a batch owns
        // buffers[k] for its conversion. The next batch reuses the same buffers.
        int laneCount = IO_PARALLELISM;
        var buffers = new float[laneCount][][];
        for (int k = 0; k < laneCount; k++) {
            buffers[k] = new float[height][width];
        }
        // Each lane also owns its off-disk accumulator
        var offDiskSums = computeOffDiskAverage ? new double[laneCount][height][width] : null;
        var offDiskCounts = new int[laneCount];
        var columnSums = new double[laneCount][width];
        try (var ioExecutor = ParallelExecutor.newExecutor(IO_PARALLELISM)) {
            reader.seekFrame(0);
            for (int batchStart = 0; batchStart < frameCount; batchStart += laneCount) {
                int batchEnd = Math.min(batchStart + laneCount, frameCount);
                int batchSize = batchEnd - batchStart;
                var frameDataBatch = new ByteBuffer[batchSize];
                for (int k = 0; k < batchSize; k++) {
                    int frameId = batchStart + k;
                    broadcaster.broadcast(progressOperation.update((sampleCount + frameId) / totalFrames));
                    frameDataBatch[k] = reader.currentFrame().data();
                    reader.nextFrame();
                }
                var latch = new CountDownLatch(batchSize);
                for (int k = 0; k < batchSize; k++) {
                    int lane = k;
                    int frameId = batchStart + k;
                    ProcessingLogContext.submit(ioExecutor, () -> {
                        try {
                            var buffer = buffers[lane];
                            imageConverter.convert(frameId, frameDataBatch[lane], geometry, buffer);
                            var frameAvg = imageMath.averageOf(buffer);
                            if (frameAvg > threshold) {
                                var local = localAccumulator.get();
                                var count = (int[]) local[1];
                                accumulate((double[][]) local[0], buffer);
                                count[0]++;
                            }
                            if (offDiskSums != null && maxColumnMean(buffer, columnSums[lane]) < offDiskThreshold) {
                                accumulate(offDiskSums[lane], buffer);
                                offDiskCounts[lane]++;
                            }
                        } finally {
                            latch.countDown();
                        }
                    });
                }
                latch.await();
            }
        } catch (Exception ex) {
            throw ProcessingException.wrap(ex);
        } finally {
            broadcaster.broadcast(progressOperation.complete());
        }

        int totalCount = 0;
        for (var count : counters) {
            totalCount += count[0];
        }
        averageImage = totalCount > 0 ? merge(accumulators, totalCount, width, height) : new float[height][width];
        if (offDiskSums != null) {
            int offDiskCount = Arrays.stream(offDiskCounts).sum();
            offDiskAverage = offDiskCount > 0 ? new OffDiskAverage(merge(Arrays.asList(offDiskSums), offDiskCount, width, height), offDiskCount) : null;
        }
    }

    private static void accumulate(double[][] sum, float[][] frame) {
        for (int y = 0; y < frame.length; y++) {
            var sumRow = sum[y];
            var frameRow = frame[y];
            for (int x = 0; x < frameRow.length; x++) {
                sumRow[x] += frameRow[x];
            }
        }
    }

    private static float[][] merge(Iterable<double[][]> sums, int count, int width, int height) {
        var merged = new double[height][width];
        for (var sum : sums) {
            for (int y = 0; y < height; y++) {
                var mergedRow = merged[y];
                var sumRow = sum[y];
                for (int x = 0; x < width; x++) {
                    mergedRow[x] += sumRow[x];
                }
            }
        }
        var average = new float[height][width];
        double invCount = 1.0 / count;
        for (int y = 0; y < height; y++) {
            var averageRow = average[y];
            var mergedRow = merged[y];
            for (int x = 0; x < width; x++) {
                averageRow[x] = (float) (mergedRow[x] * invCount);
            }
        }
        return average;
    }

    private static float maxColumnMean(float[][] frame, double[] columnSums) {
        Arrays.fill(columnSums, 0);
        for (var row : frame) {
            for (int x = 0; x < row.length; x++) {
                columnSums[x] += row[x];
            }
        }
        double max = 0;
        for (var sum : columnSums) {
            max = Math.max(max, sum);
        }
        return (float) (max / frame.length);
    }

    private static List<Integer> sampleFrameIds(int frameCount) {
        var sampling = Math.max(10, frameCount / 100);
        var sampleFrameIds = new ArrayList<Integer>();
        for (int i = 0; i < frameCount; i += sampling) {
            sampleFrameIds.add(i);
        }
        return sampleFrameIds;
    }

    private SampledMaxima findMaximaBySampling(SerFileReader reader, List<Integer> sampleFrameIds, double totalFrames, ProgressOperation progressOperation, ImageGeometry geometry, ImageMath imageMath) {
        var maxMean = new float[]{0f};
        var maxColumnMean = new float[]{0f};
        var maxLock = new ReentrantLock();
        int height = geometry.height();
        int width = geometry.width();
        int sampleCount = sampleFrameIds.size();
        int laneCount = IO_PARALLELISM;
        var buffers = new float[laneCount][][];
        for (int k = 0; k < laneCount; k++) {
            buffers[k] = new float[height][width];
        }
        var columnSums = new double[laneCount][width];
        try (var executor = ParallelExecutor.newExecutor(IO_PARALLELISM)) {
            for (int batchStart = 0; batchStart < sampleCount; batchStart += laneCount) {
                int batchEnd = Math.min(batchStart + laneCount, sampleCount);
                int batchSize = batchEnd - batchStart;
                var frameDataBatch = new ByteBuffer[batchSize];
                var frameIdBatch = new int[batchSize];
                for (int k = 0; k < batchSize; k++) {
                    broadcaster.broadcast(progressOperation.update((batchStart + k) / totalFrames));
                    int frameId = sampleFrameIds.get(batchStart + k);
                    reader.seekFrame(frameId);
                    frameDataBatch[k] = reader.currentFrame().data();
                    frameIdBatch[k] = frameId;
                }
                var latch = new CountDownLatch(batchSize);
                for (int k = 0; k < batchSize; k++) {
                    int lane = k;
                    int frameId = frameIdBatch[k];
                    ProcessingLogContext.submit(executor, () -> {
                        try {
                            var img = buffers[lane];
                            imageConverter.convert(frameId, frameDataBatch[lane], geometry, img);
                            var mean = imageMath.averageOf(img);
                            var columnMean = computeOffDiskAverage ? maxColumnMean(img, columnSums[lane]) : 0f;
                            maxLock.lock();
                            try {
                                if (mean > maxMean[0]) {
                                    maxMean[0] = mean;
                                }
                                if (columnMean > maxColumnMean[0]) {
                                    maxColumnMean[0] = columnMean;
                                }
                            } finally {
                                maxLock.unlock();
                            }
                        } finally {
                            latch.countDown();
                        }
                    });
                }
                latch.await();
            }
        } catch (Exception e) {
            throw new ProcessingException(e);
        }
        return new SampledMaxima(maxMean[0], maxColumnMean[0]);
    }

    private record SampledMaxima(float frameMean, float columnMean) {
    }

    /**
     * Returns the computed average image.
     *
     * @return the average image as a 2D float array
     */
    public float[][] getAverageImage() {
        return averageImage;
    }

    /**
     * Returns the average of the frames where the disk is off the slit. These frames only
     * contain scattered light, which shows the spectral lines even when the disk is saturated.
     * <p>
     * Inspired by the corona mode of INTI 7.1 by Valérie Desnoux, which measures the spectral
     * line on the frames preceding the disk.
     *
     * @return the off-disk average, empty if it was not requested or no such frame exists
     */
    public Optional<OffDiskAverage> getOffDiskAverage() {
        return Optional.ofNullable(offDiskAverage);
    }

    /**
     * The average of the frames where the disk is off the slit.
     *
     * @param image      the average image
     * @param frameCount the number of frames which were averaged
     */
    public record OffDiskAverage(float[][] image, int frameCount) {
    }
}
