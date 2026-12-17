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

import me.champeau.a4j.jsolex.processing.util.CoronalHole
import spock.lang.Specification

import java.awt.Color
import java.awt.image.BufferedImage

class CoronalHoleOverlayTest extends Specification {
    private static final int SIZE = 1000
    private static final double RADIUS = 400
    private static final DiskGeometry GEOMETRY = new DiskGeometry(SIZE, SIZE, 500, 500, RADIUS, 0, 0)
    private static final double L0 = Math.toRadians(350)

    private final OverlayLabels.Metrics metrics = OverlayLabels.Metrics.of(new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB).createGraphics(), RADIUS)

    private static CoronalHole hole(List<List<Double>> outline) {
        new CoronalHole("test", outline.collect { new CoronalHole.Position(it[0], it[1]) })
    }

    private static CoronalHole square(double longitude, double latitude, double halfSize) {
        hole([[longitude - halfSize, latitude - halfSize], [longitude + halfSize, latitude - halfSize],
              [longitude + halfSize, latitude + halfSize], [longitude - halfSize, latitude + halfSize],
              [longitude - halfSize, latitude - halfSize]])
    }

    def "a hole which crosses the 0/360 meridian is placed from the L0 of the image"() {
        given:
        def crossing = hole([[340.0d, -10.0d], [0.0d, -10.0d], [0.0d, 10.0d], [340.0d, 10.0d], [340.0d, -10.0d]])

        when:
        def annotations = CoronalHoleOverlay.layout(metrics, GEOMETRY, L0, [crossing])
        def shape = annotations.first.shape()
        def bounds = shape.bounds2D

        then:
        annotations.size() == 1
        shape.contains(500, 500)
        Math.abs(bounds.centerX - 500) < 1
        Math.abs(bounds.width - 2 * RADIUS * Math.sin(Math.toRadians(10))) < 2
    }

    def "the label is inside a large hole and next to a small one"() {
        when:
        def annotations = CoronalHoleOverlay.layout(metrics, GEOMETRY, L0, [square(350, 0, 15), square(30, 40, 1)])
        def large = annotations[0]
        def small = annotations[1]

        then:
        large.shape().contains(large.label())
        !small.shape().intersects(small.label())
        !large.label().intersects(small.label())
        annotations.every { it.label().minX >= 0 && it.label().minY >= 0 && it.label().maxX <= SIZE && it.label().maxY <= SIZE }
    }

    def "a hole behind the limb is cut at the limb and a hole on the far side is not drawn"() {
        when:
        def annotations = CoronalHoleOverlay.layout(metrics, GEOMETRY, L0, [square(350 + 90, 0, 20), square(350 + 180, 0, 20)])
        def polygon = annotations.first.polygon()

        then:
        annotations.size() == 1
        polygon.every { Math.hypot(it.x() - 500, it.y() - 500) <= RADIUS + 1e-6 }
        polygon.count { Math.abs(Math.hypot(it.x() - 500, it.y() - 500) - RADIUS) < 1e-6 } > 10
        polygon.every { it.x() > 500 }
    }

    def "holes are drawn with the selected colors and filled on request"() {
        given:
        def image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB)
        def g = image.createGraphics()
        def style = new CoronalHolesStyle(Color.GREEN, Color.RED, Color.BLUE, filled)
        def holes = [square(350, 0, 15)]
        def annotation = CoronalHoleOverlay.layout(metrics, GEOMETRY, L0, holes).first
        def bounds = annotation.shape().bounds2D

        when:
        CoronalHoleOverlay.draw(g, GEOMETRY, L0, holes, false, style)
        def border = new Color(image.getRGB((int) Math.round(bounds.minX), 500))
        def interior = new Color(image.getRGB((int) (bounds.minX + 20), (int) (bounds.minY + 20)))
        def label = new Color(image.getRGB((int) (annotation.label().minX + metrics.paddingX() / 2), (int) annotation.label().centerY))

        then:
        border.blue > 150 && border.red == 0 && border.green == 0
        label.red > 100 && label.green == 0
        (interior.blue > 20) == filled
        interior.red == 0 && interior.green == 0

        where:
        filled << [true, false]
    }

    def "outlines of an earlier detection are dashed"() {
        given:
        def holes = [square(350, 0, 15)]
        def bounds = CoronalHoleOverlay.layout(metrics, GEOMETRY, L0, holes).first.shape().bounds2D
        def images = [false, true].collect { earlier ->
            def image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB)
            CoronalHoleOverlay.draw(image.createGraphics(), GEOMETRY, L0, holes, earlier, new CoronalHolesStyle(null, null, Color.BLUE, false))
            image
        }
        def colored = { BufferedImage image ->
            ((int) bounds.minY + 5..(int) bounds.maxY - 5).count { y -> new Color(image.getRGB((int) Math.round(bounds.minX), y)).blue > 150 }
        }

        expect:
        colored(images[1]) < 0.8 * colored(images[0])
        colored(images[1]) > 0.3 * colored(images[0])
    }
}
