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
package me.champeau.a4j.jsolex.app.jfx

import me.champeau.a4j.jsolex.processing.sun.workflow.GeneratedImageKind
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32
import me.champeau.a4j.math.regression.Ellipse
import me.champeau.a4j.math.tuples.DoubleSextuplet
import spock.lang.Specification

class ImageSelectionSupportTest extends Specification {
    private static MultipleImagesViewer.ImageInfo image(String title, Map<Class<?>, Object> metadata) {
        new MultipleImagesViewer.ImageInfo(new ImageWrapper32(4, 4, new float[4][4], metadata), title, GeneratedImageKind.IMAGE_MATH, null, false)
    }

    def "keeps the images which have a solar disk"() {
        given:
        def disk = Ellipse.ofCartesian(new DoubleSextuplet(1, 0, 1, -4, -4, 4))
        def images = [
                image("with disk", [(Ellipse): disk]),
                image("without disk", [:]),
                image("another with disk", [(Ellipse): disk]),
        ]

        expect:
        ImageSelectionSupport.withSolarDisk(images)*.title() == ["with disk", "another with disk"]
    }
}
