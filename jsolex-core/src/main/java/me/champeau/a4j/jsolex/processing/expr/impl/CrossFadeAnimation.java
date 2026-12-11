/*
 * Copyright 2026 the original author or authors.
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
package me.champeau.a4j.jsolex.processing.expr.impl;

import me.champeau.a4j.jsolex.processing.util.ImageWrapper;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32;
import me.champeau.a4j.jsolex.processing.util.RGBImage;
import me.champeau.a4j.math.image.ImageMath;
import me.champeau.a4j.math.image.ImagePlane;
import me.champeau.a4j.math.regression.Ellipse;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

/**
 * Builds the frames of an animation which shows images one after the other,
 * each one being progressively blended into the next one. The last image is
 * blended into the first one, so that the animation can be played in a loop.
 */
public final class CrossFadeAnimation {
    private static final double SAME_SCALE_TOLERANCE = 1e-3;

    private CrossFadeAnimation() {
    }

    /**
     * What is displayed at a given time of the animation.
     *
     * @param from the index of the image which is being left
     * @param to the index of the image which is appearing
     * @param weight the weight of the appearing image, 0 when only the first one is visible
     */
    public record Frame(int from, int to, double weight) {
    }

    /**
     * The timing of an animation.
     *
     * @param displaySeconds how long each image is displayed on its own, in seconds
     * @param fadeSeconds how long it takes to blend an image into the next one, in seconds
     */
    public record Timeline(List<Double> displaySeconds, double fadeSeconds) {
        public Timeline {
            displaySeconds = List.copyOf(displaySeconds);
        }

        private boolean hasFades() {
            return fadeSeconds > 0 && displaySeconds.size() > 1;
        }

        /**
         * Computes the duration of one loop of the animation.
         *
         * @return the duration in seconds
         */
        public double totalSeconds() {
            var total = displaySeconds.stream().mapToDouble(Double::doubleValue).sum();
            return hasFades() ? total + fadeSeconds * displaySeconds.size() : total;
        }

        /**
         * Computes what is displayed at a given time. Times beyond the end of the
         * animation wrap around.
         *
         * @param seconds the time since the beginning of the animation
         * @return the frame to display
         */
        public Frame frameAt(double seconds) {
            var count = displaySeconds.size();
            var total = totalSeconds();
            var remaining = total > 0 ? seconds % total : 0;
            for (int i = 0; i < count; i++) {
                var display = displaySeconds.get(i);
                if (remaining < display) {
                    return new Frame(i, i, 0);
                }
                remaining -= display;
                if (hasFades()) {
                    if (remaining < fadeSeconds) {
                        return new Frame(i, (i + 1) % count, remaining / fadeSeconds);
                    }
                    remaining -= fadeSeconds;
                }
            }
            return new Frame(0, 0, 0);
        }

        /**
         * Computes the number of frames of one loop of the animation.
         *
         * @param framesPerSecond the frame rate
         * @return the number of frames
         */
        public int frameCount(int framesPerSecond) {
            return Math.max(1, (int) Math.round(totalSeconds() * framesPerSecond));
        }
    }

    /**
     * Where an image goes on the common canvas.
     *
     * @param scale the scaling factor applied to the image
     * @param offsetX the horizontal position of the scaled image on the canvas
     * @param offsetY the vertical position of the scaled image on the canvas
     */
    public record Placement(double scale, double offsetX, double offsetY) {
    }

    /**
     * The common canvas of the images of an animation.
     *
     * @param width the width of the canvas
     * @param height the height of the canvas
     * @param placements the placement of each image, in the order of the images
     */
    public record Layout(int width, int height, List<Placement> placements) {
        /**
         * Shrinks the canvas so that it is not larger than the given size.
         *
         * @param maxSize the maximum width and height, or 0 for no limit
         * @return a layout which fits in the given size
         */
        public Layout fitWithin(int maxSize) {
            if (maxSize <= 0 || (width <= maxSize && height <= maxSize)) {
                return this;
            }
            var ratio = (double) maxSize / Math.max(width, height);
            return new Layout(
                    Math.max(1, (int) Math.round(width * ratio)),
                    Math.max(1, (int) Math.round(height * ratio)),
                    placements.stream()
                            .map(p -> new Placement(p.scale() * ratio, p.offsetX() * ratio, p.offsetY() * ratio))
                            .toList()
            );
        }
    }

    private record Disk(double x, double y, double radius) {
    }

    private record Extent(double left, double right, double top, double bottom) {
        static final Extent NONE = new Extent(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);

        Extent union(Extent other) {
            return new Extent(Math.max(left, other.left), Math.max(right, other.right), Math.max(top, other.top), Math.max(bottom, other.bottom));
        }

        boolean contains(double radius) {
            return left >= radius && right >= radius && top >= radius && bottom >= radius;
        }

        Extent symmetric() {
            var horizontal = Math.max(left, right);
            var vertical = Math.max(top, bottom);
            return new Extent(horizontal, horizontal, vertical, vertical);
        }

        double width() {
            return left + right;
        }

        double height() {
            return top + bottom;
        }
    }

    private static Optional<Disk> diskOf(ImageWrapper image) {
        return image.findMetadata(Ellipse.class)
                .map(ellipse -> {
                    var center = ellipse.center();
                    var semiAxis = ellipse.semiAxis();
                    return new Disk(center.a(), center.b(), (semiAxis.a() + semiAxis.b()) / 2);
                })
                .filter(disk -> Double.isFinite(disk.x()) && Double.isFinite(disk.y()) && Double.isFinite(disk.radius()) && disk.radius() > 0);
    }

    private static double scaleTo(double targetRadius, double radius) {
        var scale = targetRadius / radius;
        return Math.abs(scale - 1) < SAME_SCALE_TOLERANCE ? 1 : scale;
    }

    /**
     * Computes a canvas which is common to all images. Images with a known solar
     * disk are scaled to the largest disk and placed so that their disks overlap.
     * The disk is centered on the canvas when it is entirely visible. Images without
     * a known disk are scaled to fill the canvas and centered.
     *
     * @param images the images
     * @return the layout of the images
     */
    public static Layout computeLayout(List<? extends ImageWrapper> images) {
        var disks = images.stream().map(CrossFadeAnimation::diskOf).toList();
        var targetRadius = disks.stream().flatMap(Optional::stream).mapToDouble(Disk::radius).max().orElse(0);
        var extent = Extent.NONE;
        var otherWidth = 0;
        var otherHeight = 0;
        for (int i = 0; i < images.size(); i++) {
            var image = images.get(i);
            var disk = disks.get(i).orElse(null);
            if (disk == null) {
                otherWidth = Math.max(otherWidth, image.width());
                otherHeight = Math.max(otherHeight, image.height());
            } else {
                var scale = scaleTo(targetRadius, disk.radius());
                extent = extent.union(new Extent(
                        disk.x() * scale,
                        (image.width() - disk.x()) * scale,
                        disk.y() * scale,
                        (image.height() - disk.y()) * scale
                ));
            }
        }
        var hasDisk = targetRadius > 0;
        if (hasDisk && extent.contains(targetRadius)) {
            extent = extent.symmetric();
        }
        var width = Math.max(otherWidth, hasDisk ? (int) Math.ceil(extent.width()) : 0);
        var height = Math.max(otherHeight, hasDisk ? (int) Math.ceil(extent.height()) : 0);
        var diskX = hasDisk ? extent.left() + (width - extent.width()) / 2 : 0;
        var diskY = hasDisk ? extent.top() + (height - extent.height()) / 2 : 0;
        var placements = new ArrayList<Placement>();
        for (int i = 0; i < images.size(); i++) {
            var image = images.get(i);
            var disk = disks.get(i).orElse(null);
            if (disk == null) {
                var scale = Math.min((double) width / image.width(), (double) height / image.height());
                placements.add(new Placement(scale, (width - image.width() * scale) / 2, (height - image.height() * scale) / 2));
            } else {
                var scale = scaleTo(targetRadius, disk.radius());
                placements.add(new Placement(scale, diskX - disk.x() * scale, diskY - disk.y() * scale));
            }
        }
        return new Layout(width, height, placements);
    }

    /**
     * Brings images onto a common canvas, as described in {@link #computeLayout(List)}.
     * The resulting images all have the same dimensions. They are all color images
     * as soon as one of the source images is a color image.
     *
     * @param images the images
     * @param maxSize the maximum width and height of the resulting images, or 0 for no limit
     * @return the aligned images, in the same order
     */
    public static List<ImageWrapper> align(List<? extends ImageWrapper> images, int maxSize) {
        var layout = computeLayout(images).fitWithin(maxSize);
        var color = images.stream().anyMatch(RGBImage.class::isInstance);
        var imageMath = ImageMath.newInstance();
        var aligned = new ArrayList<ImageWrapper>();
        for (int i = 0; i < images.size(); i++) {
            var placed = place(images.get(i), layout.placements().get(i), layout, imageMath);
            if (color && placed instanceof ImageWrapper32 mono) {
                aligned.add(RGBImage.toRGB(mono));
            } else {
                aligned.add(placed);
            }
        }
        return List.copyOf(aligned);
    }

    private static ImageWrapper place(ImageWrapper image, Placement placement, Layout layout, ImageMath imageMath) {
        return switch (image) {
            case ImageWrapper32 mono -> new ImageWrapper32(place(mono.pixels(), placement, layout, imageMath), new LinkedHashMap<>());
            case RGBImage rgb -> new RGBImage(
                    place(rgb.red(), placement, layout, imageMath),
                    place(rgb.green(), placement, layout, imageMath),
                    place(rgb.blue(), placement, layout, imageMath),
                    new LinkedHashMap<>()
            );
        };
    }

    private static ImagePlane place(ImagePlane source, Placement placement, Layout layout, ImageMath imageMath) {
        var width = Math.max(1, (int) Math.round(source.width() * placement.scale()));
        var height = Math.max(1, (int) Math.round(source.height() * placement.scale()));
        var scaled = width == source.width() && height == source.height() ? source : imageMath.rescale(source, width, height);
        return Scaling.placeInCanvas(scaled, layout.width(), layout.height(), (int) Math.round(placement.offsetX()), (int) Math.round(placement.offsetY()));
    }

    /**
     * Blends two images of the same dimensions and kind.
     *
     * @param from the first image
     * @param to the second image
     * @param weight the weight of the second image, between 0 and 1
     * @return the blended image
     */
    public static ImageWrapper blend(ImageWrapper from, ImageWrapper to, double weight) {
        if (from.width() != to.width() || from.height() != to.height()) {
            throw new IllegalArgumentException("Images must have the same dimensions");
        }
        if (from instanceof ImageWrapper32 mono1 && to instanceof ImageWrapper32 mono2) {
            return new ImageWrapper32(blend(mono1.pixels(), mono2.pixels(), weight), new LinkedHashMap<>());
        }
        if (from instanceof RGBImage rgb1 && to instanceof RGBImage rgb2) {
            return new RGBImage(
                    blend(rgb1.red(), rgb2.red(), weight),
                    blend(rgb1.green(), rgb2.green(), weight),
                    blend(rgb1.blue(), rgb2.blue(), weight),
                    new LinkedHashMap<>()
            );
        }
        throw new IllegalArgumentException("Images must be of the same kind");
    }

    private static ImagePlane blend(ImagePlane from, ImagePlane to, double weight) {
        var width = from.width();
        var height = from.height();
        var result = ImagePlane.allocate(width, height);
        var row = new float[width];
        var other = new float[width];
        var w = (float) weight;
        for (int y = 0; y < height; y++) {
            from.getRow(y, row);
            to.getRow(y, other);
            for (int x = 0; x < width; x++) {
                row[x] += w * (other[x] - row[x]);
            }
            result.setRow(y, row);
        }
        return result;
    }

    /**
     * Returns the frames of the animation. Blended frames are computed when they
     * are read and are not retained, so that long animations do not need to fit
     * in memory.
     *
     * @param aligned the images, as returned by {@link #align(List, int)}
     * @param timeline the timing of the animation
     * @param framesPerSecond the frame rate
     * @return the frames
     */
    public static List<ImageWrapper> frames(List<? extends ImageWrapper> aligned, Timeline timeline, int framesPerSecond) {
        if (aligned.size() != timeline.displaySeconds().size()) {
            throw new IllegalArgumentException("The timeline must have one duration per image");
        }
        var count = timeline.frameCount(framesPerSecond);
        return new AbstractList<>() {
            @Override
            public ImageWrapper get(int index) {
                var frame = timeline.frameAt((double) index / framesPerSecond);
                var from = aligned.get(frame.from());
                if (frame.weight() <= 0) {
                    return from;
                }
                return blend(from, aligned.get(frame.to()), frame.weight());
            }

            @Override
            public int size() {
                return count;
            }
        };
    }
}
