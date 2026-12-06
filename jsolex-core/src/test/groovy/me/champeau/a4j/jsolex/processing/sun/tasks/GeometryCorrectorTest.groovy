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

import me.champeau.a4j.jsolex.processing.event.ProgressOperation
import me.champeau.a4j.jsolex.processing.params.ProcessParamsIO
import me.champeau.a4j.jsolex.processing.sun.Broadcaster
import me.champeau.a4j.jsolex.processing.util.Constants
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32
import me.champeau.a4j.jsolex.processing.util.MutableMap
import me.champeau.a4j.math.regression.Ellipse
import spock.lang.Specification

class GeometryCorrectorTest extends Specification {
    private static final int WIDTH = 600
    private static final int HEIGHT = 400
    private static final double SEMI_AXIS_X = 220
    private static final double SEMI_AXIS_Y = 140

    def "turns an elliptical disk into a circle"() {
        given:
        def image = ellipticalDisk()
        def ellipse = fitEllipse(image)
        def corrector = new GeometryCorrector(Broadcaster.NO_OP, ProgressOperation.root("test", {}), ProcessParamsIO.createNewDefaults(), null)

        when:
        def result = corrector.correct(image, ellipse, null, null, 0f)
        def semiAxis = result.correctedCircle().semiAxis()
        def corrected = (ImageWrapper32) result.corrected()

        then:
        Math.abs(semiAxis.a() - semiAxis.b()) < 1
        result.originalEllipse() == ellipse
        corrected.findMetadata(Ellipse).get() == result.correctedCircle()
    }

    def "leaves the source image untouched"() {
        given:
        def image = ellipticalDisk()
        def ellipse = fitEllipse(image)
        image.metadata().put(Ellipse, ellipse)
        def pixels = image.pixels().toArray()
        def metadata = new HashMap<>(image.metadata())
        def corrector = new GeometryCorrector(Broadcaster.NO_OP, ProgressOperation.root("test", {}), ProcessParamsIO.createNewDefaults(), null)

        when:
        corrector.correct(image, ellipse, null, null, 0f)

        then:
        Arrays.deepEquals(pixels, image.pixels().toArray())
        image.metadata() == metadata
    }

    private static Ellipse fitEllipse(ImageWrapper32 image) {
        new EllipseFitter(Broadcaster.NO_OP, ProgressOperation.root("test", {}), null, null).fit(image).ellipse()
    }

    private static ImageWrapper32 ellipticalDisk() {
        def data = new float[HEIGHT][WIDTH]
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                def dx = (x - WIDTH / 2d) / SEMI_AXIS_X
                def dy = (y - HEIGHT / 2d) / SEMI_AXIS_Y
                data[y][x] = (float) ((dx * dx + dy * dy <= 1 ? 0.6d : 0.02d) * Constants.MAX_PIXEL_VALUE)
            }
        }
        new ImageWrapper32(WIDTH, HEIGHT, data, MutableMap.of())
    }
}
