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
package me.champeau.a4j.jsolex.processing.expr.impl

import me.champeau.a4j.jsolex.processing.sun.detection.ActiveRegion
import me.champeau.a4j.jsolex.processing.util.NOAAActiveRegion
import me.champeau.a4j.math.Point2D
import spock.lang.Specification

import java.awt.Color
import java.awt.image.BufferedImage

class ActiveRegionOverlayTest extends Specification {
    private static final int SIZE = 1000
    private static final double RADIUS = 400
    private static final DiskGeometry GEOMETRY = new DiskGeometry(SIZE, SIZE, 500, 500, RADIUS, 0, 0)
    private static final ActiveRegionsStyle OUTLINES = new ActiveRegionsStyle(null, null, null, true, true)

    private final OverlayLabels.Metrics metrics = OverlayLabels.Metrics.of(new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB).createGraphics(), RADIUS)

    def "convex hull only keeps the outer points"() {
        given:
        def points = [new Point2D(0, 0), new Point2D(10, 0), new Point2D(10, 10), new Point2D(0, 10), new Point2D(5, 5), new Point2D(5, 0)]

        when:
        def hull = ActiveRegionOverlay.convexHull(points)

        then:
        hull as Set == [new Point2D(0, 0), new Point2D(10, 0), new Point2D(10, 10), new Point2D(0, 10)] as Set
    }

    def "outline of a detected region covers its reported extent and the places where it was detected"() {
        given:
        def points = [new Point2D(480, 470), new Point2D(530, 490), new Point2D(510, 540), new Point2D(470, 520)]
        def region = new NOAAActiveRegion("4410", 0, 0, 5, null)
        double extentRadius = 5 * RADIUS * Math.PI / 360

        when:
        def annotations = ActiveRegionOverlay.layout(metrics, GEOMETRY, [ActiveRegion.of(points)], [region], OUTLINES)

        then:
        def outline = annotations.first.footprint().shape()
        annotations.size() == 1
        annotations.first.detected()
        points.every { outline.contains(it.x(), it.y()) }
        outline.contains(500 - 0.95 * extentRadius, 500)
        outline.contains(500, 500 + 0.95 * extentRadius)
        !outline.contains(500, 500 - 3 * extentRadius)
    }

    def "region which was not detected is outlined from its reported extent"() {
        given:
        def region = new NOAAActiveRegion("4410", 0, 0, 10, null)

        when:
        def annotations = ActiveRegionOverlay.layout(metrics, GEOMETRY, [], [region], OUTLINES)

        then:
        def bounds = annotations.first.footprint().shape().bounds2D
        !annotations.first.detected()
        Math.abs(bounds.width - 10 * RADIUS * Math.PI / 180) < 1e-6
        Math.abs(bounds.centerX - 500) < 1e-6
    }

    def "labels stay inside the image and do not overlap"() {
        given:
        def regions = [
                new NOAAActiveRegion("4446", -16, -43, 23, null),
                new NOAAActiveRegion("4448", -8, -42, 8, null),
                new NOAAActiveRegion("4449", -11, -37, 4, null),
                new NOAAActiveRegion("4450", 9, -36, 5, null),
                new NOAAActiveRegion("4442", -15, 84, 0, null),
                new NOAAActiveRegion("4439", 6, 73, 0, null)
        ]
        def geometry = new DiskGeometry(820, 820, 410, 410, RADIUS, 0, 0)

        when:
        def labels = ActiveRegionOverlay.layout(metrics, geometry, [], regions, OUTLINES)*.label()

        then:
        labels.size() == regions.size()
        labels.every { it.minX >= 0 && it.minY >= 0 && it.maxX <= 820 && it.maxY <= 820 }
        [labels, labels].combinations().every { a, b -> a.is(b) || !a.intersects(b) }
    }

    def "label of a region near the limb is placed away from the disk center"() {
        given:
        def region = new NOAAActiveRegion("4410", 0, 60, 5, null)

        when:
        def annotation = ActiveRegionOverlay.layout(metrics, GEOMETRY, [], [region], OUTLINES).first

        then:
        annotation.label().minX > annotation.footprint().shape().bounds2D.maxX
    }

    def "labels use the selected colors"() {
        given:
        int size = 3000
        double radius = 1200
        def image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
        def g = image.createGraphics()
        def geometry = new DiskGeometry(size, size, 1500, 1500, radius, 0, 0)
        def style = new ActiveRegionsStyle(Color.GREEN, Color.RED, Color.BLUE, false, false)
        def regions = [new NOAAActiveRegion("4410", 0, 0, 5, null)]
        def largeMetrics = OverlayLabels.Metrics.of(g, radius)
        def label = ActiveRegionOverlay.layout(largeMetrics, geometry, [], regions, style).first.label()

        when:
        ActiveRegionOverlay.draw(g, geometry, [], regions, style)
        def background = new Color(image.getRGB((int) (label.minX + largeMetrics.paddingX() / 2), (int) label.centerY))
        def border = new Color(image.getRGB((int) label.minX, (int) label.centerY))
        def textPixels = 0
        for (int x = (int) (label.minX + largeMetrics.paddingX()); x < label.maxX - largeMetrics.paddingX(); x++) {
            for (int y = (int) label.minY + 3; y < label.maxY - 3; y++) {
                def pixel = new Color(image.getRGB(x, y))
                if (pixel.green > 200 && pixel.red < 100 && pixel.blue < 100) {
                    textPixels++
                }
            }
        }

        then:
        background.red > 150 && background.green == 0 && background.blue == 0
        border.blue > 150 && border.green == 0
        textPixels > 50
    }

    def "regions on the far side are not annotated"() {
        expect:
        ActiveRegionOverlay.layout(metrics, GEOMETRY, [], [new NOAAActiveRegion("4410", 0, 180, 5, null)], OUTLINES).empty
    }
}
