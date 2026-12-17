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
import me.champeau.a4j.jsolex.processing.util.CoronalHole;
import me.champeau.a4j.jsolex.processing.util.HeliographicProjection;
import me.champeau.a4j.math.Point2D;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Annotates an image with coronal holes: each hole is outlined and gets a label, placed
 * inside the hole when there is enough room and next to it otherwise. The outlines are
 * dashed when they come from a detection which is older than the image.
 */
final class CoronalHoleOverlay {
    private static final Color DEFAULT_OUTLINE = new Color(96, 220, 120);
    private static final int FILL_ALPHA = 56;
    private static final String LABEL = "CH";
    private static final int MIN_VERTICES = 3;

    private CoronalHoleOverlay() {
    }

    /**
     * A coronal hole, ready to be drawn.
     *
     * @param polygon the vertices of the visible part of the hole
     * @param shape the outline of the visible part of the hole
     * @param label the position of the label
     */
    record Annotation(List<Point2D> polygon, Path2D shape, Rectangle2D label) {
        Point2D anchor() {
            var center = centroid(polygon);
            if (shape.contains(center.x(), center.y())) {
                return center;
            }
            return polygon.stream()
                    .min(Comparator.comparingDouble(vertex -> Math.hypot(vertex.x() - label.getCenterX(), vertex.y() - label.getCenterY())))
                    .orElse(center);
        }
    }

    static void draw(Graphics2D g, DiskGeometry geometry, double l0, List<CoronalHole> holes, boolean earlier, CoronalHolesStyle style) {
        OverlayLabels.render(g, () -> {
            var metrics = Metrics.of(g, geometry.radius());
            var colors = Colors.of(style.textColor(), style.backgroundColor(), style.color(), DEFAULT_OUTLINE);
            var annotations = layout(metrics, geometry, l0, holes);
            float haloWidth = 2 * metrics.strokeWidth();
            var stroke = earlier ? metrics.dashedStroke(0) : metrics.solidStroke(0);
            var haloStroke = earlier ? metrics.dashedStroke(haloWidth) : metrics.solidStroke(haloWidth);
            for (var annotation : annotations) {
                if (style.fill()) {
                    g.setColor(OverlayLabels.withAlpha(colors.border(), FILL_ALPHA));
                    g.fill(annotation.shape());
                }
                OverlayLabels.strokeWithHalo(g, annotation.shape(), stroke, haloStroke, colors.border());
            }
            for (var annotation : annotations) {
                OverlayLabels.drawLeader(g, annotation.label(), annotation.shape(), annotation.anchor(), metrics, colors.border());
            }
            for (var annotation : annotations) {
                OverlayLabels.drawLabel(g, annotation.label(), LABEL, true, null, metrics, colors);
            }
        });
    }

    static List<Annotation> layout(Metrics metrics, DiskGeometry geometry, double l0, List<CoronalHole> holes) {
        var size = metrics.labelSize(LABEL, null);
        var polygons = holes.stream()
                .map(hole -> project(hole, geometry, l0))
                .filter(polygon -> polygon.size() >= MIN_VERTICES)
                .toList();
        var shapes = polygons.stream().map(CoronalHoleOverlay::toShape).toList();
        var labels = new ArrayList<Rectangle2D>();
        var inside = new ArrayList<Rectangle2D>();
        for (int i = 0; i < polygons.size(); i++) {
            var center = centroid(polygons.get(i));
            var label = new Rectangle2D.Double(center.x() - size.getWidth() / 2, center.y() - size.getHeight() / 2, size.getWidth(), size.getHeight());
            if (shapes.get(i).contains(label)) {
                inside.add(label);
                labels.add(label);
            } else {
                inside.add(null);
            }
        }
        var annotations = new ArrayList<Annotation>();
        for (int i = 0; i < polygons.size(); i++) {
            var label = inside.get(i);
            if (label == null) {
                label = OverlayLabels.placeBeside(shapes.get(i).getBounds2D(), size, List.of(), labels, geometry, metrics);
                labels.add(label);
            }
            annotations.add(new Annotation(polygons.get(i), shapes.get(i), label));
        }
        return annotations;
    }

    private static List<Point2D> project(CoronalHole hole, DiskGeometry geometry, double l0) {
        double l0Degrees = Math.toDegrees(l0);
        var outline = hole.outline().stream()
                .map(position -> new HeliographicProjection.Coordinates(position.latitude(), position.carringtonLongitude() - l0Degrees))
                .toList();
        return HeliographicProjection.projectOutline(outline, geometry.centerX(), geometry.centerY(), geometry.radius(), geometry.angleP(), geometry.b0());
    }

    private static Path2D toShape(List<Point2D> polygon) {
        var shape = new Path2D.Double();
        shape.moveTo(polygon.getFirst().x(), polygon.getFirst().y());
        for (var vertex : polygon.subList(1, polygon.size())) {
            shape.lineTo(vertex.x(), vertex.y());
        }
        shape.closePath();
        return shape;
    }

    private static Point2D centroid(List<Point2D> polygon) {
        double area = 0;
        double x = 0;
        double y = 0;
        for (int i = 0; i < polygon.size(); i++) {
            var a = polygon.get(i);
            var b = polygon.get((i + 1) % polygon.size());
            double cross = a.x() * b.y() - b.x() * a.y();
            area += cross;
            x += (a.x() + b.x()) * cross;
            y += (a.y() + b.y()) * cross;
        }
        if (Math.abs(area) < 1e-9) {
            return polygon.getFirst();
        }
        return new Point2D(x / (3 * area), y / (3 * area));
    }
}
