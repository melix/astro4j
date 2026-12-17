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

import me.champeau.a4j.jsolex.processing.expr.impl.OverlayLabels.Colors;
import me.champeau.a4j.jsolex.processing.expr.impl.OverlayLabels.Metrics;
import me.champeau.a4j.jsolex.processing.sun.detection.ActiveRegion;
import me.champeau.a4j.jsolex.processing.util.ActiveRegionMatcher;
import me.champeau.a4j.jsolex.processing.util.NOAAActiveRegion;
import me.champeau.a4j.math.Point2D;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

import static me.champeau.a4j.jsolex.processing.util.Constants.message;

/**
 * Annotates an image with the regions listed by NOAA: each region gets a label and,
 * optionally, an outline. The outline covers the extent reported by NOAA. When the
 * region was detected on the image, it is stretched to include the places where it
 * was detected, otherwise it is dashed.
 */
final class ActiveRegionOverlay {
    private static final String LABEL_PREFIX = "AR ";
    private static final String DETAILS_SEPARATOR = " · ";
    private static final double DEFAULT_EXTENT_DEG = 5;
    private static final double MIN_EXTENT_DEG = 3;
    private static final int EXTENT_SAMPLES = 90;
    private static final int MARGIN_SAMPLES = 8;
    private static final Comparator<Point2D> POINTS_COMPARATOR = Comparator.comparingDouble(Point2D::x).thenComparingDouble(Point2D::y);

    private ActiveRegionOverlay() {
    }

    /**
     * The area covered by a region on the image.
     *
     * @param shape the outline of the region
     * @param anchor the position reported by NOAA, which is inside the outline
     */
    record Footprint(Shape shape, Point2D anchor) {
    }

    /**
     * A region, ready to be drawn.
     *
     * @param region the NOAA region
     * @param detected if the region was detected on the image
     * @param footprint the area covered by the region
     * @param title the first line of the label
     * @param details the second line of the label, or null if there is none
     * @param label the position of the label
     */
    record Annotation(NOAAActiveRegion region,
                      boolean detected,
                      Footprint footprint,
                      String title,
                      String details,
                      Rectangle2D label) {
    }

    static void draw(Graphics2D g,
                     DiskGeometry geometry,
                     List<ActiveRegion> detectedRegions,
                     List<NOAAActiveRegion> noaaRegions,
                     ActiveRegionsStyle style) {
        OverlayLabels.render(g, () -> {
            var metrics = Metrics.of(g, geometry.radius());
            var annotations = layout(metrics, geometry, detectedRegions, noaaRegions, style);
            var colors = Colors.of(style.textColor(), style.backgroundColor(), style.borderColor(), null);
            for (var annotation : annotations) {
                OverlayLabels.drawLeader(g, annotation.label(), annotation.footprint().shape(), annotation.footprint().anchor(), metrics, colors.border());
            }
            for (var annotation : annotations) {
                drawFootprint(g, annotation, metrics, colors.border(), style.outlines());
            }
            for (var annotation : annotations) {
                OverlayLabels.drawLabel(g, annotation.label(), annotation.title(), annotation.detected(), annotation.details(), metrics, colors);
            }
        });
    }

    static List<Annotation> layout(Metrics metrics,
                                   DiskGeometry geometry,
                                   List<ActiveRegion> detectedRegions,
                                   List<NOAAActiveRegion> noaaRegions,
                                   ActiveRegionsStyle style) {
        var detectedParts = new HashMap<NOAAActiveRegion, List<ActiveRegion>>();
        ActiveRegionMatcher.match(detectedRegions, noaaRegions, geometry.centerX(), geometry.centerY(), geometry.radius(), geometry.angleP(), geometry.b0())
                .forEach((detected, noaaRegion) -> detectedParts.computeIfAbsent(noaaRegion, unused -> new ArrayList<>()).add(detected));
        var unplaced = new ArrayList<Annotation>();
        for (var region : noaaRegions) {
            var anchor = ActiveRegionMatcher.project(region, geometry.centerX(), geometry.centerY(), geometry.radius(), geometry.angleP(), geometry.b0()).orElse(null);
            if (anchor == null) {
                continue;
            }
            var parts = detectedParts.getOrDefault(region, List.of());
            var footprint = footprintOf(region, anchor, parts, geometry.radius(), metrics, style.outlines());
            var details = style.details() ? describe(region) : null;
            unplaced.add(new Annotation(region, !parts.isEmpty(), footprint, LABEL_PREFIX + region.id(), details, null));
        }
        var footprints = unplaced.stream().map(annotation -> annotation.footprint().shape().getBounds2D()).toList();
        var labels = new ArrayList<Rectangle2D>();
        var annotations = new ArrayList<Annotation>();
        for (int i = 0; i < unplaced.size(); i++) {
            var annotation = unplaced.get(i);
            var obstacles = new ArrayList<>(footprints);
            obstacles.remove(i);
            var label = OverlayLabels.placeBeside(annotation.footprint().shape().getBounds2D(), metrics.labelSize(annotation.title(), annotation.details()), obstacles, labels, geometry, metrics);
            labels.add(label);
            annotations.add(new Annotation(annotation.region(), annotation.detected(), annotation.footprint(), annotation.title(), annotation.details(), label));
        }
        return annotations;
    }

    private static Footprint footprintOf(NOAAActiveRegion region,
                                         Point2D anchor,
                                         List<ActiveRegion> detectedParts,
                                         double radius,
                                         Metrics metrics,
                                         boolean outlines) {
        if (!outlines) {
            return new Footprint(circle(anchor, metrics.markerRadius()), anchor);
        }
        double extentDeg = Math.max(MIN_EXTENT_DEG, region.extentDeg() > 0 ? region.extentDeg() : DEFAULT_EXTENT_DEG);
        double extentRadius = extentDeg * radius * Math.PI / 360;
        if (detectedParts.isEmpty()) {
            return new Footprint(circle(anchor, extentRadius), anchor);
        }
        var detectedHull = convexHull(detectedParts.stream().flatMap(part -> part.points().stream()).toList());
        var points = new ArrayList<>(pointsAround(anchor, extentRadius, EXTENT_SAMPLES));
        for (var vertex : detectedHull) {
            points.addAll(pointsAround(vertex, metrics.gap(), MARGIN_SAMPLES));
        }
        var hull = convexHull(points);
        var outline = new Path2D.Double();
        outline.moveTo(hull.getFirst().x(), hull.getFirst().y());
        for (var point : hull.subList(1, hull.size())) {
            outline.lineTo(point.x(), point.y());
        }
        outline.closePath();
        return new Footprint(outline, anchor);
    }

    private static List<Point2D> pointsAround(Point2D center, double radius, int count) {
        var points = new ArrayList<Point2D>(count);
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            points.add(new Point2D(center.x() + radius * Math.cos(angle), center.y() + radius * Math.sin(angle)));
        }
        return points;
    }

    static List<Point2D> convexHull(List<Point2D> points) {
        var sorted = points.stream().sorted(POINTS_COMPARATOR).distinct().toList();
        if (sorted.size() < 3) {
            return sorted;
        }
        var hull = new ArrayList<Point2D>();
        for (var point : sorted) {
            appendToHull(hull, point, 2);
        }
        int minSize = hull.size() + 1;
        for (int i = sorted.size() - 2; i >= 0; i--) {
            appendToHull(hull, sorted.get(i), minSize);
        }
        hull.removeLast();
        return hull;
    }

    private static void appendToHull(List<Point2D> hull, Point2D point, int minSize) {
        while (hull.size() >= minSize && !turnsLeft(hull.get(hull.size() - 2), hull.getLast(), point)) {
            hull.removeLast();
        }
        hull.add(point);
    }

    private static boolean turnsLeft(Point2D a, Point2D b, Point2D c) {
        return (b.x() - a.x()) * (c.y() - a.y()) - (b.y() - a.y()) * (c.x() - a.x()) > 0;
    }

    private static Shape circle(Point2D center, double radius) {
        return new Ellipse2D.Double(center.x() - radius, center.y() - radius, 2 * radius, 2 * radius);
    }

    private static String describe(NOAAActiveRegion region) {
        if (!region.hasSunspots()) {
            return message("active.region.plage");
        }
        var spots = String.format(message("active.region.spots"), region.sunspots().spotCount());
        var magneticClass = region.sunspots().magneticType()
                .replace("Alpha", "α")
                .replace("Beta", "β")
                .replace("Gamma", "γ")
                .replace("Delta", "δ")
                .replace("-", "");
        return magneticClass.isEmpty() ? spots : magneticClass + DETAILS_SEPARATOR + spots;
    }

    private static void drawFootprint(Graphics2D g, Annotation annotation, Metrics metrics, Color color, boolean outlines) {
        var shape = annotation.footprint().shape();
        if (annotation.detected() && !outlines) {
            OverlayLabels.fillWithHalo(g, shape, metrics, color);
            return;
        }
        float haloWidth = 2 * metrics.strokeWidth();
        if (outlines && !annotation.detected()) {
            OverlayLabels.strokeWithHalo(g, shape, metrics.dashedStroke(0), metrics.dashedStroke(haloWidth), color);
        } else {
            OverlayLabels.strokeWithHalo(g, shape, metrics.solidStroke(0), metrics.solidStroke(haloWidth), color);
        }
    }
}
