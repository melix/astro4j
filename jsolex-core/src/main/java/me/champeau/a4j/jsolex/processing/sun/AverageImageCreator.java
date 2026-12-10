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
import me.champeau.a4j.math.RowStrips;
import me.champeau.a4j.math.image.ImageMath;
import me.champeau.a4j.ser.ImageGeometry;
import me.champeau.a4j.ser.SerFileReader;
import me.champeau.a4j.ser.bayer.ImageConverter;

import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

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
        int height = geometry.height();
        int width = geometry.width();
        var progressOperation = rootOperation.createChild(message("computing.average.image.limb.detect"));
        var sampleFrameIds = sampleFrameIds(frameCount);
        var allFrameIds = IntStream.range(0, frameCount).toArray();
        double totalFrames = sampleFrameIds.length + frameCount;
        var average = new FrameSum(width, height);
        var offDisk = computeOffDiskAverage ? new FrameSum(width, height) : null;
        try (var executor = ParallelExecutor.newExecutor(IO_PARALLELISM)) {
            var batch = new FrameBatch(reader, executor, progressOperation, totalFrames);
            float maxFrameMean = 0f;
            float maxColumnMean = 0f;
            for (int start = 0; start < sampleFrameIds.length; start += IO_PARALLELISM) {
                batch.convert(sampleFrameIds, start, 0);
                maxFrameMean = Math.max(maxFrameMean, batch.maxFrameMean());
                maxColumnMean = Math.max(maxColumnMean, batch.maxColumnMean());
            }
            var threshold = FRAME_INCLUSION_THRESHOLD * maxFrameMean;
            var offDiskThreshold = OFF_DISK_THRESHOLD * maxColumnMean;
            for (int start = 0; start < frameCount; start += IO_PARALLELISM) {
                batch.convert(allFrameIds, start, sampleFrameIds.length);
                average.add(batch, lane -> batch.frameMeans[lane] > threshold);
                if (offDisk != null) {
                    offDisk.add(batch, lane -> batch.maxColumnMeans[lane] < offDiskThreshold);
                }
            }
            reader.seekFirst();
        } catch (Exception ex) {
            throw ProcessingException.wrap(ex);
        } finally {
            broadcaster.broadcast(progressOperation.complete());
        }
        averageImage = average.toAverage();
        if (offDisk != null) {
            offDiskAverage = offDisk.count > 0 ? new OffDiskAverage(offDisk.toAverage(), offDisk.count) : null;
        }
    }

    private static float computeMaxColumnMean(float[][] frame, double[] columnSums) {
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

    private static int[] sampleFrameIds(int frameCount) {
        var sampling = Math.max(10, frameCount / 100);
        return IntStream.iterate(0, i -> i < frameCount, i -> i + sampling).toArray();
    }

    /**
     * A group of frames which are converted in parallel, each one in its own buffer.
     * The buffers are reused from one group to the next.
     */
    private final class FrameBatch {
        private final SerFileReader reader;
        private final ParallelExecutor executor;
        private final ProgressOperation progressOperation;
        private final double totalFrames;
        private final ImageGeometry geometry;
        private final ImageMath imageMath = ImageMath.newCpuInstance();
        private final float[][][] frames;
        private final double[][] columnSums;
        private final float[] frameMeans = new float[IO_PARALLELISM];
        private final float[] maxColumnMeans = new float[IO_PARALLELISM];
        private final boolean[] converted = new boolean[IO_PARALLELISM];
        private int size;

        private FrameBatch(SerFileReader reader, ParallelExecutor executor, ProgressOperation progressOperation, double totalFrames) {
            this.reader = reader;
            this.executor = executor;
            this.progressOperation = progressOperation;
            this.totalFrames = totalFrames;
            this.geometry = reader.header().geometry();
            this.frames = new float[IO_PARALLELISM][geometry.height()][geometry.width()];
            this.columnSums = computeOffDiskAverage ? new double[IO_PARALLELISM][geometry.width()] : null;
        }

        private void convert(int[] frameIds, int start, int progressOffset) throws InterruptedException {
            size = Math.min(IO_PARALLELISM, frameIds.length - start);
            var latch = new CountDownLatch(size);
            for (int k = 0; k < size; k++) {
                int lane = k;
                int frameId = frameIds[start + k];
                broadcaster.broadcast(progressOperation.update((progressOffset + start + k) / totalFrames));
                reader.seekFrame(frameId);
                var frameData = reader.currentFrame().data();
                converted[lane] = false;
                ProcessingLogContext.submit(executor, () -> {
                    try {
                        var frame = frames[lane];
                        imageConverter.convert(frameId, frameData, geometry, frame);
                        frameMeans[lane] = imageMath.averageOf(frame);
                        if (columnSums != null) {
                            maxColumnMeans[lane] = computeMaxColumnMean(frame, columnSums[lane]);
                        }
                        converted[lane] = true;
                    } finally {
                        latch.countDown();
                    }
                });
            }
            latch.await();
        }

        private float maxFrameMean() {
            return max(frameMeans);
        }

        private float maxColumnMean() {
            return max(maxColumnMeans);
        }

        private float max(float[] values) {
            float max = 0f;
            for (var lane : convertedLanes()) {
                max = Math.max(max, values[lane]);
            }
            return max;
        }

        private int[] convertedLanes() {
            return IntStream.range(0, size).filter(lane -> converted[lane]).toArray();
        }
    }

    /**
     * The sum of a selection of frames. Each worker adds a strip of rows of all the selected
     * frames, so that the part of the sum it updates stays in the CPU cache.
     */
    private static final class FrameSum {
        private final double[][] sums;
        private int count;

        private FrameSum(int width, int height) {
            this.sums = new double[height][width];
        }

        private void add(FrameBatch batch, IntPredicate selection) {
            var selected = Arrays.stream(batch.convertedLanes()).filter(selection).toArray();
            if (selected.length == 0) {
                return;
            }
            RowStrips.forEach(sums.length, (yStart, yEnd) -> {
                for (var lane : selected) {
                    var frame = batch.frames[lane];
                    for (int y = yStart; y < yEnd; y++) {
                        var sumRow = sums[y];
                        var frameRow = frame[y];
                        for (int x = 0; x < frameRow.length; x++) {
                            sumRow[x] += frameRow[x];
                        }
                    }
                }
            });
            count += selected.length;
        }

        private float[][] toAverage() {
            var average = new float[sums.length][];
            double invCount = count > 0 ? 1.0 / count : 0;
            for (int y = 0; y < sums.length; y++) {
                var sumRow = sums[y];
                var averageRow = new float[sumRow.length];
                for (int x = 0; x < sumRow.length; x++) {
                    averageRow[x] = (float) (sumRow[x] * invCount);
                }
                average[y] = averageRow;
            }
            return average;
        }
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
