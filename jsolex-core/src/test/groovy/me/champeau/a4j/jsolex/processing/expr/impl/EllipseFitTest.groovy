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

import me.champeau.a4j.jsolex.processing.sun.Broadcaster
import me.champeau.a4j.jsolex.processing.util.Constants
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32
import me.champeau.a4j.jsolex.processing.util.MutableMap
import me.champeau.a4j.jsolex.processing.util.ProcessingException
import me.champeau.a4j.jsolex.processing.util.RGBImage
import me.champeau.a4j.math.regression.Ellipse
import me.champeau.a4j.math.tuples.DoubleSextuplet
import spock.lang.Specification

class EllipseFitTest extends Specification {
    private static final int SIZE = 400
    private static final double CENTER = SIZE / 2d
    private static final double RADIUS = 120
    private static final int TOO_SMALL = 8

    private final Map<Class<?>, Object> context = new HashMap<>()
    private final EllipseFit ellipseFit = new EllipseFit(context, Broadcaster.NO_OP)

    def "ellipse_fit adds the solar disk to a mono image"() {
        when:
        def fitted = (ImageWrapper32) ellipseFit.fit(Map.of("img", disk()))
        def ellipse = fitted.findMetadata(Ellipse).get()

        then:
        Math.abs(ellipse.center().a() - CENTER) < 2
        Math.abs(ellipse.center().b() - CENTER) < 2
        Math.abs(ellipse.semiAxis().a() - RADIUS) < 4
    }

    def "ellipse_fit adds the solar disk to a color image"() {
        when:
        def fitted = (RGBImage) ellipseFit.fit(Map.of("img", RGBImage.toRGB(disk())))
        def ellipse = fitted.findMetadata(Ellipse).get()

        then:
        Math.abs(ellipse.center().a() - CENTER) < 2
        Math.abs(ellipse.center().b() - CENTER) < 2
        Math.abs(ellipse.semiAxis().a() - RADIUS) < 4
    }

    def "ellipse_fit returns a mono image without a solar disk when none is found"() {
        when:
        def fitted = (ImageWrapper32) ellipseFit.fit(Map.of("img", withoutDisk(metadata)))

        then:
        fitted.width() == TOO_SMALL
        fitted.findMetadata(Ellipse).isEmpty()

        where:
        metadata << [MutableMap.of(), MutableMap.of(Ellipse, outdatedDisk())]
    }

    def "ellipse_fit returns a color image without a solar disk when none is found"() {
        when:
        def fitted = (RGBImage) ellipseFit.fit(Map.of("img", RGBImage.toRGB(withoutDisk(metadata))))

        then:
        fitted.width() == TOO_SMALL
        fitted.findMetadata(Ellipse).isEmpty()

        where:
        metadata << [MutableMap.of(), MutableMap.of(Ellipse, outdatedDisk())]
    }

    def "fix_geometry explains that the solar disk was not found"() {
        given:
        def geometryCorrection = new GeometryCorrection(context, Broadcaster.NO_OP, ellipseFit)

        when:
        geometryCorrection.fixGeometry(Map.of("img", withoutDisk(MutableMap.of())))

        then:
        def e = thrown(ProcessingException)
        e.message == Constants.message("ellipse.fitting.failed")
    }

    def "radius_rescale explains that the solar disk was not found"() {
        given:
        def scaling = new Scaling(context, Broadcaster.NO_OP, new Crop(context, Broadcaster.NO_OP))

        when:
        scaling.performRadiusRescale([disk(), withoutDisk(MutableMap.of())])

        then:
        def e = thrown(IllegalArgumentException)
        e.message == "Unable to determine ellipse fitting for the image"
    }

    private static ImageWrapper32 disk() {
        def data = new float[SIZE][SIZE]
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                def level = Math.hypot(x - CENTER, y - CENTER) <= RADIUS ? 0.6d : 0.02d
                data[y][x] = (float) (level * Constants.MAX_PIXEL_VALUE)
            }
        }
        new ImageWrapper32(SIZE, SIZE, data, MutableMap.of())
    }

    private static ImageWrapper32 withoutDisk(Map<Class<?>, Object> metadata) {
        def data = new float[TOO_SMALL][TOO_SMALL]
        for (float[] row : data) {
            Arrays.fill(row, 1000f)
        }
        new ImageWrapper32(TOO_SMALL, TOO_SMALL, data, metadata)
    }

    private static Ellipse outdatedDisk() {
        Ellipse.ofCartesian(new DoubleSextuplet(1d, 0d, 1d, -8d, -8d, 23d))
    }
}
