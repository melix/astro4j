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
package me.champeau.a4j.jsolex.processing.sun.tasks;

import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.jsolex.processing.params.ProcessParams;
import me.champeau.a4j.jsolex.processing.stretching.LinearStrechingStrategy;
import me.champeau.a4j.jsolex.processing.sun.BackgroundRemoval;
import me.champeau.a4j.jsolex.processing.sun.Broadcaster;
import me.champeau.a4j.jsolex.processing.sun.workflow.GeneratedImageKind;
import me.champeau.a4j.jsolex.processing.sun.workflow.ImageEmitter;
import me.champeau.a4j.jsolex.processing.util.Constants;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32;
import me.champeau.a4j.jsolex.processing.util.MutableMap;
import me.champeau.a4j.math.Point2D;
import me.champeau.a4j.math.RowStrips;
import me.champeau.a4j.math.image.BlurKernel;
import me.champeau.a4j.math.image.Image;
import me.champeau.a4j.math.image.ImageMath;
import me.champeau.a4j.math.image.Kernel;
import me.champeau.a4j.math.image.Kernel33;
import me.champeau.a4j.math.regression.Ellipse;
import me.champeau.a4j.math.regression.EllipseRegression;
import me.champeau.a4j.math.tuples.DoubleSextuplet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static me.champeau.a4j.jsolex.processing.util.Constants.message;
import static me.champeau.a4j.jsolex.processing.util.DebugImageHelper.plot;

/**
 * Fits an ellipse on the limb of the solar disk.
 */
public class EllipseFitter {
    private static final Logger LOGGER = LoggerFactory.getLogger(EllipseFitter.class);
    private static final int MINIMUM_SAMPLES = 32;
    private static final Kernel BLUR_8 = BlurKernel.of(8);
    private static final double STRONG_CHANGE_RATIO = 0.5;
    private static final double MIN_EDGE_STRENGTH_RATIO = 0.25;
    private final Broadcaster broadcaster;
    private final ProgressOperation operation;
    private final ProcessParams processParams;
    private final ImageEmitter debugImagesEmitter;
    private final UnaryOperator<Image> smoothing;

    /**
     * Creates an ellipse fitter which blurs the image before looking for the limb.
     *
     * @param broadcaster the broadcaster for progress events
     * @param operation the progress operation
     * @param processParams the process parameters, or null for the standard detection without debug images
     * @param debugImagesEmitter the emitter for debug images, or null if they are not needed
     */
    public EllipseFitter(Broadcaster broadcaster,
                         ProgressOperation operation,
                         ProcessParams processParams,
                         ImageEmitter debugImagesEmitter) {
        this(broadcaster, operation, processParams, debugImagesEmitter, source -> ImageMath.newInstance().convolve(source, BLUR_8));
    }

    /**
     * Creates an ellipse fitter.
     *
     * @param broadcaster the broadcaster for progress events
     * @param operation the progress operation
     * @param processParams the process parameters, or null for the standard detection without debug images
     * @param debugImagesEmitter the emitter for debug images, or null if they are not needed
     * @param smoothing the smoothing applied to the image before looking for the limb, whose result may be modified
     */
    public EllipseFitter(Broadcaster broadcaster,
                         ProgressOperation operation,
                         ProcessParams processParams,
                         ImageEmitter debugImagesEmitter,
                         UnaryOperator<Image> smoothing) {
        this.broadcaster = broadcaster;
        this.operation = operation;
        this.processParams = processParams;
        this.debugImagesEmitter = debugImagesEmitter;
        this.smoothing = smoothing;
    }

    /**
     * Fits an ellipse on the limb of the solar disk.
     *
     * @param source the image to analyze, which is not modified
     * @return the ellipse and the samples it was fitted on, or null if there are not enough samples
     */
    public Result fit(ImageWrapper32 source) {
        broadcaster.broadcast(operation.update(0, message("analyzing.disk.geometry")));
        var imageMath = ImageMath.newInstance();
        var truncated = truncate(source.asImage());
        var tmp = imageMath.convolve(truncated, Kernel33.GAUSSIAN_BLUR);
        var height = truncated.height();
        var width = truncated.width();
        if (height == 0 || width == 0) {
            return new Result(Ellipse.ofCartesian(new DoubleSextuplet(0, 0, 0, 0, 0, 0)), List.of());
        }
        tmp = smoothing.apply(tmp);
        // Perform background neutralization to reduce impact of reflections,
        // particularly visible close to UV. We perform multiple iterations
        // because some gradients are particularly difficult to remove. The
        // working buffer is allocated once and reused across all iterations:
        // each pass reads the result of the previous one from the buffer and
        // writes back into it.
        var buffer = new float[height][width];
        var current = tmp.data();
        double previous;
        double level = Constants.MAX_PIXEL_VALUE;
        int iterations = 0;
        do {
            previous = level;
            var averageBackground = BackgroundRemoval.blindBackgroundNeutralization(current, buffer, null);
            if (averageBackground.isPresent()) {
                current = buffer;
            }
            level = averageBackground.orElse(0);
            LOGGER.debug("Background level was {}", level);
        } while (Math.abs(previous - level) / Math.max(previous, level) > 0.02 && iterations++ < 16);
        LinearStrechingStrategy.DEFAULT.stretch(current);
        return fitEllipse(current);
    }

    /**
     * Returns a list of points, sorted by their distance to the center of the
     * image.
     *
     * @return
     */
    private static List<Point2D> sortByDistanceToEdges(List<Point2D> points, Point2D center) {
        points.sort(Comparator.<Point2D>comparingDouble(p -> p.distanceTo(center)).reversed());
        return points;
    }

    /**
     * Only keeps 80% of the points, sorted by their distance to the edges.
     * This helps with eclipse images, where sample points can be found at the moon
     * limb, which are not relevant for the ellipse fitting.
     *
     * @param points the initial list of points
     * @param center the center of the image
     * @return the decimated list of points
     */
    private static List<Point2D> decimate(List<Point2D> points, Point2D center) {
        return sortByDistanceToEdges(points, center)
                .stream()
                .limit((long) (0.8 * points.size()))
                .collect(Collectors.toList());
    }

    private Result fitEllipse(float[][] magnitudes) {
        var height = magnitudes.length;
        var width = magnitudes[0].length;
        var center = new Point2D(width / 2d, height / 2d);
        broadcaster.broadcast(operation.update(0, message("fitting.ellipse")));
        var samples = isSaturatedDiskMode() ? findSamplesAtStrongestChange(magnitudes) : findSamplesUsingDynamicSensitivity(magnitudes);
        samples = decimate(samples, center);

        int pSize = 0;
        while (samples.size() != pSize) {
            var prevSamples = List.copyOf(samples);
            pSize = samples.size();
            if (!filterOutliersByDistanceToEllipse(samples, 2.5f, 5) || samples.size() < MINIMUM_SAMPLES) {
                samples = prevSamples;
                break;
            }
        }
        if (notEnoughSamples(samples)) {
            return null;
        }
        Ellipse ellipse = null;
        while (ellipse == null) {
            try {
                ellipse = new EllipseRegression(samples).solve();
            } catch (Exception e) {
                if (samples.size() > 2 * MINIMUM_SAMPLES) {
                    samples = decimate(new ArrayList<>(samples), center);
                } else {
                    // not enough samples, we cannot fit an ellipse
                    return null;
                }
            }
        }
        LOGGER.debug("{}", ellipse);
        broadcaster.broadcast(operation.complete());
        var result = new Result(ellipse, samples);
        if (processParams != null && processParams.extraParams().generateDebugImages()) {
            produceEdgeDetectionImage(result, new ImageWrapper32(width, height, magnitudes, MutableMap.of()));
        }
        return result;
    }

    /**
     * Performs filtering of samples by computing their distance to the
     * detected ellipse.
     *
     * @param samples the samples to be filtered
     */
    private static boolean filterOutliersByDistanceToEllipse(Collection<Point2D> samples, double sigma, double cutoff) {
        Ellipse initialEllipse;
        try {
            initialEllipse = new EllipseRegression(samples.stream().toList()).solve();
        } catch (Exception e) {
            // ignore, this will be caught later
            return false;
        }
        samples.removeIf(p -> initialEllipse.findY(p.x()).isEmpty() || initialEllipse.findX(p.y()).isEmpty());
        var avgDistanceToEllipse = samples.stream()
                .mapToDouble(p -> distanceToEllipse(p, initialEllipse))
                .average()
                .orElse(10);
        var stddev = samples.stream()
                .mapToDouble(p -> distanceToEllipse(p, initialEllipse))
                .map(d -> (d - avgDistanceToEllipse) * (d - avgDistanceToEllipse))
                .sum();
        stddev = (float) Math.sqrt(stddev / samples.size());
        if (stddev < cutoff) {
            return true;
        }
        var threshold = sigma * stddev + avgDistanceToEllipse;
        samples.removeIf(p -> distanceToEllipse(p, initialEllipse) > threshold);
        return true;
    }

    private static double distanceToEllipse(Point2D p, Ellipse initialEllipse) {
        var maybeY = initialEllipse.findY(p.x());
        if (maybeY.isEmpty()) {
            var doublePair = initialEllipse.findX(p.y()).get();
            return Math.min(Math.abs(p.x() - doublePair.a()), Math.abs(p.x() - doublePair.b()));
        }
        var doublePair = maybeY.get();
        return Math.min(Math.abs(p.y() - doublePair.a()), Math.abs(p.y() - doublePair.b()));
    }

    private List<Point2D> findSamplesUsingDynamicSensitivity(float[][] magnitudes) {
        var height = magnitudes.length;
        var width = magnitudes[0].length;
        Set<Point2D> samples = new LinkedHashSet<>();
        var stats = statsOf(magnitudes);
        var maxMagnitude = stats.max();
        double sensitivity = 0.5 * (stats.min() + stats.stddev()) / Constants.MAX_PIXEL_VALUE;
        var minX = 0;
        var minY = 0;
        var maxX = width;
        var maxY = height;
        LOGGER.debug("Sensitivity {}", sensitivity);
        var minLimit = sensitivity * maxMagnitude;
        scan(samples, minLimit, width, height, magnitudes, true, minX, maxX, minY, maxY);
        scan(samples, minLimit, width, height, magnitudes, false, minX, maxX, minY, maxY);
        filterOutliersByDetectingLines(samples);
        return new ArrayList<>(samples.stream().toList());
    }

    /**
     * Finds the edge of a saturated disk on each row and column as the
     * position of the strongest change in brightness, coming from the outside.
     * Unlike a brightness threshold, this finds the limb whether the disk is
     * saturated up to the limb (then the glow around it fades smoothly and the
     * strongest change is the edge of the saturated area) or only in its
     * center (then the strongest change is the limb itself).
     */
    private List<Point2D> findSamplesAtStrongestChange(float[][] magnitudes) {
        var candidates = new ArrayList<EdgeCandidate>();
        scanStrongestChange(candidates, magnitudes, true);
        scanStrongestChange(candidates, magnitudes, false);
        var maxStrength = candidates.stream().mapToDouble(EdgeCandidate::strength).max().orElse(0);
        Set<Point2D> samples = candidates.stream()
                .filter(c -> c.strength() >= MIN_EDGE_STRENGTH_RATIO * maxStrength)
                .map(EdgeCandidate::point)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        filterOutliersByDetectingLines(samples);
        return new ArrayList<>(samples);
    }

    private void scanStrongestChange(List<EdgeCandidate> candidates, float[][] magnitudes, boolean alongRows) {
        var height = magnitudes.length;
        var width = magnitudes[0].length;
        var lineCount = alongRows ? height : width;
        var length = alongRows ? width : height;
        if (length < 3) {
            return;
        }
        var profile = new double[length];
        var gradient = new double[length];
        for (int i = 0; i < lineCount; i++) {
            for (int j = 0; j < length; j++) {
                profile[j] = alongRows ? magnitudes[i][j] : magnitudes[j][i];
            }
            for (int j = 1; j < length - 1; j++) {
                gradient[j] = (profile[j + 1] - profile[j - 1]) / 2;
            }
            var rising = findFirstStrongChange(gradient, 1);
            var falling = findFirstStrongChange(gradient, -1);
            if (rising == null || falling == null || rising.position() >= falling.position()) {
                continue;
            }
            for (var edge : List.of(rising, falling)) {
                var point = alongRows ? new Point2D(edge.position(), i) : new Point2D(i, edge.position());
                candidates.add(new EdgeCandidate(point, edge.strength()));
            }
        }
    }

    /**
     * Walks a gradient profile from one end (start for a rising edge, end for a
     * falling edge) and returns the first peak which reaches a significant
     * fraction of the strongest change of the profile, refined to sub-pixel
     * precision.
     */
    private static Edge findFirstStrongChange(double[] gradient, int sign) {
        var length = gradient.length;
        double lineMax = 0;
        for (int j = 1; j < length - 1; j++) {
            lineMax = Math.max(lineMax, sign * gradient[j]);
        }
        if (lineMax <= 0) {
            return null;
        }
        var threshold = STRONG_CHANGE_RATIO * lineMax;
        var step = sign > 0 ? 1 : -1;
        var j = sign > 0 ? 1 : length - 2;
        while (sign * gradient[j] < threshold) {
            j += step;
        }
        while (j + step > 0 && j + step < length - 1 && sign * gradient[j + step] > sign * gradient[j]) {
            j += step;
        }
        var before = gradient[j - 1];
        var peak = gradient[j];
        var after = gradient[j + 1];
        var curvature = before - 2 * peak + after;
        var offset = curvature == 0 ? 0 : 0.5 * (before - after) / curvature;
        return new Edge(j + Math.max(-0.5, Math.min(0.5, offset)), sign * peak);
    }

    private boolean isSaturatedDiskMode() {
        return processParams != null && processParams.geometryParams().isSaturatedDiskMode();
    }

    private void filterOutliersByDetectingLines(Set<Point2D> samples) {
        var restore = new ArrayList<>(samples);
        var byX = samples.stream()
                .collect(Collectors.groupingBy(p -> (int) p.x()));
        var byY = samples.stream()
                .collect(Collectors.groupingBy(p -> (int) p.y()));
        var sX = 8 + Math.sqrt(byX.size() / 2d);
        var sY = 8 + Math.sqrt(byY.size() / 2d);
        // remove samples when they are too many of them in a single column or row, because it usually means we have
        // detected a line instead of a disk
        var removedX = new HashSet<Integer>();
        var removedY = new HashSet<Integer>();
        byX.forEach((x, points) -> {
            if (points.size() > sX) {
                for (int i = x - 2; i < x + 2; i++) {
                    removedX.add(i);
                }
            }
        });
        byY.forEach((y, points) -> {
            if (points.size() > sY) {
                for (int i = y - 2; i < y + 2; i++) {
                    removedY.add(i);
                }
            }
        });
        samples.removeIf(p -> removedX.contains((int) p.x()) || removedY.contains((int) p.y()));
        if (samples.size() < MINIMUM_SAMPLES && restore.size() > 2 * MINIMUM_SAMPLES) {
            // special case for very "flat" disks
            var size = restore.size();
            if (size > 512) {
                int step = size / 512;
                IntStream.range(0, size)
                        .filter(i -> (i % step) == 0)
                        .forEach(i -> samples.add(restore.get(i)));
            } else {
                samples.addAll(restore);
            }
        }
    }

    private static void filterOutliersByMinDistanceBetweenSamples(Collection<Point2D> samples) {
        var minDistanceToSamples = new HashMap<Point2D, Double>();
        samples.forEach(p -> {
            var x = p.x();
            var y = p.y();
            var avg = samples.stream().mapToDouble(p2 -> {
                var x2 = p2.x();
                var y2 = p2.y();
                return Math.sqrt((x - x2) * (x - x2) + (y - y2) * (y - y2));
            }).filter(d -> d > 0).min().orElse(0);
            minDistanceToSamples.put(p, avg);
        });
        var avg = minDistanceToSamples.values().stream().mapToDouble(d -> d).average().orElse(0);
        var threshold = 2 * avg;
        samples.removeIf(p -> minDistanceToSamples.get(p) > threshold);
    }

    private void scan(Collection<Point2D> samples, double minLimit, int width, int height, float[][] magnitudes, boolean scanInYDirection, int minX, int maxX, int minY, int maxY) {
        var first = scanInYDirection ? minX : minY;
        var last = scanInYDirection ? maxX : maxY;
        var start = scanInYDirection ? minY : minX;
        var count = (scanInYDirection ? maxY : maxX) - start;
        var mins = new double[count];
        var maxs = new double[count];
        RowStrips.forEach(count, (from, to) -> {
            for (int k = from; k < to; k++) {
                int i = start + k;
                double min = -1;
                double max = -1;
                for (int j = first; j < last; j++) {
                    int x = scanInYDirection ? j : i;
                    int y = scanInYDirection ? i : j;
                    var mag = magnitudes[y][x];
                    if (min < 0 && mag > minLimit) {
                        var index = scanInYDirection ? x : y;
                        if (j > first) {
                            var previous = scanInYDirection ? magnitudes[y][x - 1] : magnitudes[y - 1][x];
                            min = interpolateCrossing(index - 1, previous, index, mag, minLimit);
                        } else {
                            min = index;
                        }
                    }
                    mag = scanInYDirection ? magnitudes[y][(width - x - 1)] : magnitudes[(height - y - 1)][x];
                    if (max < 0 && mag > minLimit) {
                        var index = scanInYDirection ? (width - x - 1) : (height - y - 1);
                        if (j > first) {
                            var previous = scanInYDirection ? magnitudes[y][index + 1] : magnitudes[index + 1][x];
                            max = interpolateCrossing(index + 1, previous, index, mag, minLimit);
                        } else {
                            max = index;
                        }
                    }
                    if (min >= 0 && max >= 0) {
                        break;
                    }
                }
                mins[k] = min;
                maxs[k] = max;
            }
        });
        for (int k = 0; k < count; k++) {
            int i = start + k;
            if (mins[k] >= 0) {
                samples.add(scanInYDirection ? new Point2D(mins[k], i) : new Point2D(i, mins[k]));
            }
            if (maxs[k] >= 0) {
                samples.add(scanInYDirection ? new Point2D(maxs[k], i) : new Point2D(i, maxs[k]));
            }
        }
    }

    /**
     * Interpolates the position at which the magnitude crosses the given limit,
     * between the last sample below the limit and the first sample above it.
     */
    private static double interpolateCrossing(int previousIndex, float previousMagnitude, int index, float magnitude, double minLimit) {
        var delta = magnitude - previousMagnitude;
        if (delta <= 0) {
            return index;
        }
        return previousIndex + (minLimit - previousMagnitude) * (index - previousIndex) / delta;
    }

    private boolean notEnoughSamples(List<Point2D> filteredSamples) {
        if (filteredSamples.size() < MINIMUM_SAMPLES) {
            return true;
        }
        return false;
    }

    private void produceEdgeDetectionImage(Result result, ImageWrapper32 image) {
        if (debugImagesEmitter != null) {
            debugImagesEmitter.newColorImage(GeneratedImageKind.DEBUG, null, message("edge.detection"), "edge-detection", message("edge.detection.description"), image, debugImage -> {
                float[][][] rgb = new float[3][][];
                var mono = debugImage.pixels().toArray();
                float[][] overlay = ImageWrapper.copyData(mono);
                rgb[0] = overlay;
                rgb[1] = mono;
                rgb[2] = mono;
                var samples = result.samples();
                for (Point2D sample : samples) {
                    var x = sample.x();
                    var y = sample.y();
                    plot((int) x, (int) y, image.width(), image.height(), overlay);
                }
                var boundingBox = result.ellipse.boundingBox();
                var x1 = boundingBox.a();
                var y1 = boundingBox.c();
                var x2 = boundingBox.b();
                var y2 = boundingBox.d();
                for (int x = (int) x1; x < x2; x++) {
                    plot(x, (int) y1, image.width(), image.height(), overlay);
                    plot(x, (int) y2, image.width(), image.height(), overlay);
                }
                for (int y = (int) y1; y < y2; y++) {
                    plot((int) x1, y, image.width(), image.height(), overlay);
                    plot((int) x2, y, image.width(), image.height(), overlay);
                }
                return rgb;
            });
        }
    }

    private static Image truncate(Image image) {
        var data = image.data();
        var height = image.height();
        var width = image.width();
        var minNonZero = (float) RowStrips.min(height, (yStart, yEnd) -> {
            var min = Float.MAX_VALUE;
            for (int y = yStart; y < yEnd; y++) {
                for (float v : data[y]) {
                    if (v > 0) {
                        min = Math.min(min, v);
                    }
                }
            }
            return min;
        });
        RowStrips.forEach(height, (yStart, yEnd) -> {
            for (int y = yStart; y < yEnd; y++) {
                var line = data[y];
                for (int x = 0; x < width; x++) {
                    if (line[x] == 0) {
                        line[x] = minNonZero;
                    }
                }
            }
        });
        return image;
    }

    static Stats statsOf(float[][] array) {
        var height = array.length;
        var lineTotals = new double[height];
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        float minNonZero = Float.MAX_VALUE;
        for (var strip : RowStrips.map(height, (yStart, yEnd) -> extremesOf(array, yStart, yEnd, lineTotals))) {
            min = Math.min(min, strip.min());
            max = Math.max(max, strip.max());
            minNonZero = Math.min(minNonZero, strip.minNonZero());
        }
        long n = 0;
        double sum = 0;
        for (int y = 0; y < height; y++) {
            n += array[y].length;
            sum += lineTotals[y];
        }
        double average = sum / n;
        RowStrips.forEach(height, (yStart, yEnd) -> {
            for (int y = yStart; y < yEnd; y++) {
                double lineSquares = 0;
                for (float v : array[y]) {
                    lineSquares += (v - average) * (v - average);
                }
                lineTotals[y] = lineSquares;
            }
        });
        double squares = 0;
        for (int y = 0; y < height; y++) {
            squares += lineTotals[y];
        }
        return new Stats((float) average, (float) Math.sqrt(squares / (n - 1)), min, max, minNonZero);
    }

    private static Extremes extremesOf(float[][] array, int yStart, int yEnd, double[] lineSums) {
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        float minNonZero = Float.MAX_VALUE;
        for (int y = yStart; y < yEnd; y++) {
            double lineSum = 0;
            for (float v : array[y]) {
                lineSum += v;
                min = Math.min(min, v);
                max = Math.max(max, v);
                if (v > 0) {
                    minNonZero = Math.min(minNonZero, v);
                }
            }
            lineSums[y] = lineSum;
        }
        return new Extremes(min, max, minNonZero);
    }

    private record Extremes(float min, float max, float minNonZero) {
    }

    record Stats(float avg, float stddev, float min, float max, float minNonZero) {

    }

    private record Edge(double position, double strength) {
    }

    private record EdgeCandidate(Point2D point, double strength) {
    }

    public record Result(
            Ellipse ellipse,
            List<Point2D> samples
    ) {

    }
}
