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

import me.champeau.a4j.math.Point2D;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Comparator;
import java.util.List;

/**
 * Draws the labels of the features annotated on the solar disk: a text on a translucent
 * rounded background, placed next to the feature it names.
 */
final class OverlayLabels {
    private static final int BACKGROUND_ALPHA = 176;
    private static final Color HALO = new Color(0, 0, 0, 144);
    private static final int DETAILS_ALPHA = 215;
    private static final List<Side> SIDES = List.of(
            new Side(0, -1), new Side(1, 0), new Side(0, 1), new Side(-1, 0),
            new Side(1, -1), new Side(1, 1), new Side(-1, 1), new Side(-1, -1));
    private static final int PLACEMENT_RINGS = 4;
    private static final int BOUNDARY_SEARCH_STEPS = 20;

    private OverlayLabels() {
    }

    /**
     * The sizes of the annotations, which scale with the solar disk.
     */
    record Metrics(Font titleFont,
                   Font detailsFont,
                   FontMetrics titleMetrics,
                   FontMetrics detailsMetrics,
                   double paddingX,
                   double paddingY,
                   double gap,
                   double markerRadius,
                   float strokeWidth) {
        static Metrics of(Graphics2D g, double radius) {
            var titleFont = g.getFont().deriveFont(Font.BOLD, (float) (radius / 30));
            var detailsFont = titleFont.deriveFont(Font.PLAIN, titleFont.getSize2D() * 0.8f);
            double fontSize = titleFont.getSize2D();
            return new Metrics(titleFont,
                    detailsFont,
                    g.getFontMetrics(titleFont),
                    g.getFontMetrics(detailsFont),
                    0.6 * fontSize,
                    0.2 * fontSize,
                    Math.max(2, radius / 100),
                    Math.max(2, radius / 130),
                    Math.max(1f, (float) (radius / 400)));
        }

        double titleHeight() {
            return titleMetrics.getAscent() + titleMetrics.getDescent();
        }

        double detailsHeight() {
            return detailsMetrics.getAscent() + detailsMetrics.getDescent();
        }

        Stroke solidStroke(float extraWidth) {
            return new BasicStroke(strokeWidth + extraWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        }

        Stroke dashedStroke(float extraWidth) {
            return new BasicStroke(strokeWidth + extraWidth, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f,
                    new float[]{4 * strokeWidth, 3 * strokeWidth}, 0f);
        }

        Rectangle2D labelSize(String title, String details) {
            double width = titleMetrics.stringWidth(title);
            double height = titleHeight();
            if (details != null) {
                width = Math.max(width, detailsMetrics.stringWidth(details));
                height += detailsHeight();
            }
            return new Rectangle2D.Double(0, 0, width + 2 * paddingX, height + 2 * paddingY);
        }
    }

    /**
     * The colors of the annotations.
     *
     * @param text the color of the text
     * @param background the color of the background of the labels
     * @param border the color of the border of the labels and of the lines
     */
    record Colors(Color text, Color background, Color border) {
        static Colors of(Color text, Color background, Color border, Color defaultBorder) {
            var textColor = text != null ? text : Color.WHITE;
            var fallbackBorder = defaultBorder != null ? defaultBorder : textColor;
            return new Colors(textColor,
                    withAlpha(background != null ? background : Color.BLACK, BACKGROUND_ALPHA),
                    border != null ? border : fallbackBorder);
        }
    }

    /**
     * A side of a feature where its label can be placed.
     *
     * @param dx the horizontal direction: -1 on the left, 0 if centered, 1 on the right
     * @param dy the vertical direction: -1 above, 0 if centered, 1 below
     */
    private record Side(int dx, int dy) {
        boolean isDiagonal() {
            return dx != 0 && dy != 0;
        }

        double alignmentWith(double x, double y) {
            return (dx * x + dy * y) / Math.hypot(dx, dy);
        }
    }

    static void render(Graphics2D g, Runnable drawing) {
        var savedColor = g.getColor();
        var savedFont = g.getFont();
        var savedStroke = g.getStroke();
        var savedAntialiasing = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        var savedTextAntialiasing = g.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            drawing.run();
        } finally {
            g.setColor(savedColor);
            g.setFont(savedFont);
            g.setStroke(savedStroke);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, savedAntialiasing);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, savedTextAntialiasing);
        }
    }

    /**
     * Finds where to put the label of a feature. The label is preferably placed next to the feature,
     * on the side which faces away from the disk center, where it hides the least. Other sides, then
     * the corners, then positions which are farther away, are tried when the label would leave the
     * image or overlap another annotation.
     */
    static Rectangle2D placeBeside(Rectangle2D bounds,
                                   Rectangle2D size,
                                   List<Rectangle2D> obstacles,
                                   List<Rectangle2D> labels,
                                   DiskGeometry geometry,
                                   Metrics metrics) {
        double width = size.getWidth();
        double height = size.getHeight();
        double outwardX = bounds.getCenterX() - geometry.centerX();
        double outwardY = bounds.getCenterY() - geometry.centerY();
        double distance = Math.hypot(outwardX, outwardY);
        if (distance < 1) {
            outwardX = 0;
            outwardY = -1;
        } else {
            outwardX /= distance;
            outwardY /= distance;
        }
        double reachX = (bounds.getWidth() + width) / 2 + metrics.gap();
        double reachY = (bounds.getHeight() + height) / 2 + metrics.gap();
        var sides = sidesFacing(outwardX, outwardY);
        Rectangle2D preferred = null;
        for (int ring = 0; ring < PLACEMENT_RINGS; ring++) {
            for (var side : sides) {
                var candidate = new Rectangle2D.Double(
                        bounds.getCenterX() + side.dx() * (reachX + ring * height) - width / 2,
                        bounds.getCenterY() + side.dy() * (reachY + ring * height) - height / 2,
                        width,
                        height);
                if (preferred == null) {
                    preferred = candidate;
                }
                if (isFree(candidate, obstacles, labels, geometry, metrics.gap())) {
                    return candidate;
                }
            }
        }
        return new Rectangle2D.Double(
                Math.max(metrics.gap(), Math.min(preferred.getX(), geometry.width() - width - metrics.gap())),
                Math.max(metrics.gap(), Math.min(preferred.getY(), geometry.height() - height - metrics.gap())),
                width,
                height);
    }

    private static List<Side> sidesFacing(double outwardX, double outwardY) {
        return SIDES.stream()
                .sorted(Comparator.comparing(Side::isDiagonal)
                        .thenComparing(Comparator.comparingDouble((Side side) -> side.alignmentWith(outwardX, outwardY)).reversed()))
                .toList();
    }

    private static boolean isFree(Rectangle2D candidate,
                                  List<Rectangle2D> obstacles,
                                  List<Rectangle2D> labels,
                                  DiskGeometry geometry,
                                  double gap) {
        if (candidate.getMinX() < gap || candidate.getMinY() < gap
                || candidate.getMaxX() > geometry.width() - gap || candidate.getMaxY() > geometry.height() - gap) {
            return false;
        }
        var spaced = new Rectangle2D.Double(candidate.getX() - gap / 2, candidate.getY() - gap / 2, candidate.getWidth() + gap, candidate.getHeight() + gap);
        return obstacles.stream().noneMatch(spaced::intersects) && labels.stream().noneMatch(spaced::intersects);
    }

    /**
     * Draws a line from a label to the feature it names, when they are far from each other.
     *
     * @param g the graphics
     * @param label the position of the label
     * @param shape the outline of the feature
     * @param anchor a point of the feature
     * @param metrics the sizes of the annotations
     * @param color the color of the line
     */
    static void drawLeader(Graphics2D g, Rectangle2D label, Shape shape, Point2D anchor, Metrics metrics, Color color) {
        var bounds = shape.getBounds2D();
        double gapX = Math.max(0, Math.max(bounds.getMinX() - label.getMaxX(), label.getMinX() - bounds.getMaxX()));
        double gapY = Math.max(0, Math.max(bounds.getMinY() - label.getMaxY(), label.getMinY() - bounds.getMaxY()));
        if (Math.hypot(gapX, gapY) <= 2 * metrics.gap()) {
            return;
        }
        double dx = anchor.x() - label.getCenterX();
        double dy = anchor.y() - label.getCenterY();
        double toBorder = Math.min(label.getWidth() / 2 / Math.abs(dx), label.getHeight() / 2 / Math.abs(dy));
        double startX = label.getCenterX() + toBorder * dx;
        double startY = label.getCenterY() + toBorder * dy;
        if (toBorder >= 1 || shape.contains(startX, startY)) {
            return;
        }
        double inside = 0;
        double outside = 1;
        for (int i = 0; i < BOUNDARY_SEARCH_STEPS; i++) {
            double middle = (inside + outside) / 2;
            if (shape.contains(anchor.x() + middle * (startX - anchor.x()), anchor.y() + middle * (startY - anchor.y()))) {
                inside = middle;
            } else {
                outside = middle;
            }
        }
        var leader = new Line2D.Double(startX, startY, anchor.x() + outside * (startX - anchor.x()), anchor.y() + outside * (startY - anchor.y()));
        strokeWithHalo(g, leader, metrics.solidStroke(0), metrics.solidStroke(2 * metrics.strokeWidth()), color);
    }

    static void strokeWithHalo(Graphics2D g, Shape shape, Stroke stroke, Stroke haloStroke, Color color) {
        g.setStroke(haloStroke);
        g.setColor(HALO);
        g.draw(shape);
        g.setStroke(stroke);
        g.setColor(color);
        g.draw(shape);
    }

    static void fillWithHalo(Graphics2D g, Shape shape, Metrics metrics, Color color) {
        g.setColor(color);
        g.fill(shape);
        g.setStroke(metrics.solidStroke(0));
        g.setColor(HALO);
        g.draw(shape);
    }

    static void drawLabel(Graphics2D g, Rectangle2D label, String title, boolean boldTitle, String details, Metrics metrics, Colors colors) {
        double arc = metrics.titleHeight() + 2 * metrics.paddingY();
        var pill = new RoundRectangle2D.Double(label.getX(), label.getY(), label.getWidth(), label.getHeight(), arc, arc);
        g.setColor(colors.background());
        g.fill(pill);
        g.setColor(colors.border());
        g.setStroke(metrics.solidStroke(0));
        g.draw(pill);
        double baseline = label.getY() + metrics.paddingY() + metrics.titleMetrics().getAscent();
        var titleFont = boldTitle ? metrics.titleFont() : metrics.titleFont().deriveFont(Font.PLAIN);
        g.setFont(titleFont);
        g.setColor(colors.text());
        g.drawString(title, (float) (label.getCenterX() - g.getFontMetrics(titleFont).stringWidth(title) / 2.0), (float) baseline);
        if (details != null) {
            baseline += metrics.titleMetrics().getDescent() + metrics.detailsMetrics().getAscent();
            g.setFont(metrics.detailsFont());
            g.setColor(withAlpha(colors.text(), DETAILS_ALPHA));
            g.drawString(details, (float) (label.getCenterX() - metrics.detailsMetrics().stringWidth(details) / 2.0), (float) baseline);
        }
    }

    static Color withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }
}
