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

import me.champeau.a4j.jsolex.processing.util.ImageWrapper32
import me.champeau.a4j.jsolex.processing.util.RGBImage
import me.champeau.a4j.math.regression.Ellipse
import me.champeau.a4j.math.tuples.DoubleSextuplet
import spock.lang.Specification

class CrossFadeAnimationTest extends Specification {

    private static Ellipse circle(double cx, double cy, double radius) {
        Ellipse.ofCartesian(new DoubleSextuplet(1, 0, 1, -2 * cx, -2 * cy, cx * cx + cy * cy - radius * radius))
    }

    private static ImageWrapper32 uniform(int width, int height, float value) {
        var data = new float[height][width]
        for (int y = 0; y < height; y++) {
            Arrays.fill(data[y], value)
        }
        new ImageWrapper32(width, height, data, new LinkedHashMap<Class<?>, Object>())
    }

    private static ImageWrapper32 disk(int width, int height, double cx, double cy, double radius) {
        var data = new float[height][width]
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                data[y][x] = ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= radius * radius) ? 30000f : 0f
            }
        }
        var metadata = new LinkedHashMap<Class<?>, Object>()
        metadata.put(Ellipse.class, circle(cx, cy, radius))
        new ImageWrapper32(width, height, data, metadata)
    }

    def "each image is displayed then blended into the next one, the last one into the first"() {
        given:
        def timeline = new CrossFadeAnimation.Timeline([2d, 1d], 1d)

        expect:
        timeline.totalSeconds() == 5d
        timeline.frameCount(10) == 50
        timeline.frameAt(0) == new CrossFadeAnimation.Frame(0, 0, 0)
        timeline.frameAt(1.9) == new CrossFadeAnimation.Frame(0, 0, 0)
        timeline.frameAt(2.5) == new CrossFadeAnimation.Frame(0, 1, 0.5)
        timeline.frameAt(3.5) == new CrossFadeAnimation.Frame(1, 1, 0)
        timeline.frameAt(4.25) == new CrossFadeAnimation.Frame(1, 0, 0.25)
        timeline.frameAt(5.5) == new CrossFadeAnimation.Frame(0, 0, 0)
    }

    def "without fade duration images follow each other directly"() {
        given:
        def timeline = new CrossFadeAnimation.Timeline([1d, 3d], 0d)

        expect:
        timeline.totalSeconds() == 4d
        timeline.frameAt(0.5) == new CrossFadeAnimation.Frame(0, 0, 0)
        timeline.frameAt(1) == new CrossFadeAnimation.Frame(1, 1, 0)
        timeline.frameAt(3.9) == new CrossFadeAnimation.Frame(1, 1, 0)
    }

    def "images of the same geometry are left untouched"() {
        given:
        def images = [disk(200, 200, 100, 100, 80), disk(200, 200, 100, 100, 80)]

        when:
        def layout = CrossFadeAnimation.computeLayout(images)

        then:
        layout.width() == 200
        layout.height() == 200
        layout.placements().every { it == new CrossFadeAnimation.Placement(1, 0, 0) }
    }

    def "disks are scaled to the largest one and centered on the largest canvas"() {
        given:
        def small = disk(180, 160, 90, 80, 50)
        def large = disk(400, 400, 200, 200, 100)

        when:
        def aligned = CrossFadeAnimation.align([small, large], 0)

        then:
        aligned*.width() == [400, 400]
        aligned*.height() == [400, 400]
        aligned.every { it.pixels().get(200, 200) == 30000f }
        aligned.every { it.pixels().get(200 + 95, 200) == 30000f }
        aligned.every { it.pixels().get(200 + 105, 200) == 0f }
        aligned.every { it.pixels().get(200, 200 - 95) == 30000f }
        aligned.every { it.pixels().get(200, 200 - 105) == 0f }
    }

    def "an off-center disk is centered when it is entirely visible"() {
        given:
        def image = disk(300, 200, 100, 90, 60)

        when:
        def layout = CrossFadeAnimation.computeLayout([image, image])

        then:
        layout.width() == 400
        layout.height() == 220
        layout.placements().every { it == new CrossFadeAnimation.Placement(1, 100, 20) }
    }

    def "partial views of the disk overlap without being moved to the center"() {
        given:
        def first = disk(100, 100, 250, 40, 200)
        def second = disk(120, 100, 260, 50, 200)

        when:
        def layout = CrossFadeAnimation.computeLayout([first, second])

        then:
        layout.width() == 120
        layout.height() == 110
        layout.placements() == [
                new CrossFadeAnimation.Placement(1, 10, 10),
                new CrossFadeAnimation.Placement(1, 0, 0)
        ]
    }

    def "images without a disk fill the largest canvas"() {
        given:
        def images = [uniform(100, 50, 1000f), uniform(400, 300, 2000f)]

        when:
        def layout = CrossFadeAnimation.computeLayout(images)

        then:
        layout.width() == 400
        layout.height() == 300
        layout.placements() == [
                new CrossFadeAnimation.Placement(4, 0, 50),
                new CrossFadeAnimation.Placement(1, 0, 0)
        ]
    }

    def "the canvas can be limited to a maximum size"() {
        given:
        def images = [disk(400, 400, 200, 200, 100), disk(400, 400, 200, 200, 100)]

        when:
        def aligned = CrossFadeAnimation.align(images, 100)

        then:
        aligned*.width() == [100, 100]
        aligned*.height() == [100, 100]
        aligned.every { it.pixels().get(50, 50) == 30000f }
        aligned.every { it.pixels().get(5, 5) == 0f }
    }

    def "mono images become color images when mixed with a color image"() {
        given:
        def mono = uniform(10, 10, 1000f)
        def color = RGBImage.toRGB(uniform(10, 10, 3000f))

        when:
        def aligned = CrossFadeAnimation.align([mono, color], 0)

        then:
        aligned.every { it instanceof RGBImage }
        aligned[0].green().get(4, 4) == 1000f
    }

    def "frames hold each image and blend between them"() {
        given:
        def aligned = [uniform(4, 4, 1000f), uniform(4, 4, 3000f)]
        def timeline = new CrossFadeAnimation.Timeline([1d, 1d], 1d)

        when:
        def frames = CrossFadeAnimation.frames(aligned, timeline, 4)

        then:
        frames.size() == 16
        frames[0].is(aligned[0])
        frames[3].is(aligned[0])
        frames[5].pixels().get(1, 1) == 1500f
        frames[6].pixels().get(1, 1) == 2000f
        frames[8].is(aligned[1])
        frames[14].pixels().get(1, 1) == 2000f
    }
}
