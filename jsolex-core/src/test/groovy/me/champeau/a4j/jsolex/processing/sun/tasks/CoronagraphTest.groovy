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
package me.champeau.a4j.jsolex.processing.sun.tasks

import me.champeau.a4j.jsolex.processing.util.Constants
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32
import me.champeau.a4j.jsolex.processing.util.MutableMap
import me.champeau.a4j.math.regression.Ellipse
import me.champeau.a4j.math.regression.EllipseRegression
import me.champeau.a4j.math.Point2D
import spock.lang.Specification

class CoronagraphTest extends Specification {
    private static final int SIZE = 400
    private static final double CENTER = SIZE / 2d
    private static final double RADIUS = 120
    private static final int PROMINENCE_X = (int) (CENTER + RADIUS + 12)
    private static final int PROMINENCE_Y = (int) CENTER

    def "masks the disk so that a prominence becomes brighter than the disk"() {
        given:
        def disk = disk()
        def image = diskWithProminence(disk)

        when:
        def coronagraph = Coronagraph.create(image, disk)
        def pixels = coronagraph.pixels().toArray()

        then:
        coronagraph.width() == SIZE
        coronagraph.height() == SIZE
        pixels[PROMINENCE_Y][PROMINENCE_X] > pixels[(int) CENTER][(int) CENTER]
    }

    def "leaves the source image untouched"() {
        given:
        def disk = disk()
        def image = diskWithProminence(disk)
        def pixels = image.pixels().toArray()
        def metadata = new HashMap<>(image.metadata())

        when:
        def coronagraph = Coronagraph.create(image, disk)

        then:
        Arrays.deepEquals(pixels, image.pixels().toArray())
        image.metadata() == metadata
        coronagraph.metadata() == metadata
        !coronagraph.metadata().is(image.metadata())
    }

    private static Ellipse disk() {
        def limb = (0..<64).collect {
            def angle = 2 * Math.PI * it / 64
            new Point2D(CENTER + RADIUS * Math.cos(angle), CENTER + RADIUS * Math.sin(angle))
        }
        new EllipseRegression(limb).solve()
    }

    private static ImageWrapper32 diskWithProminence(Ellipse disk) {
        def data = new float[SIZE][SIZE]
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                def level = 0.01d
                if (Math.hypot(x - CENTER, y - CENTER) <= RADIUS) {
                    level = 0.6d
                } else if (Math.hypot(x - PROMINENCE_X, y - PROMINENCE_Y) <= 8) {
                    level = 0.1d
                }
                data[y][x] = (float) (level * Constants.MAX_PIXEL_VALUE)
            }
        }
        new ImageWrapper32(SIZE, SIZE, data, MutableMap.of(Ellipse, disk))
    }
}
