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
package me.champeau.a4j.jsolex.processing.sun.workflow

import me.champeau.a4j.jsolex.processing.event.GeneratedImage
import me.champeau.a4j.jsolex.processing.event.ImageGeneratedEvent
import me.champeau.a4j.jsolex.processing.sun.Broadcaster
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32
import me.champeau.a4j.jsolex.processing.util.MutableMap
import me.champeau.a4j.jsolex.processing.util.RGBImage
import spock.lang.Specification
import spock.lang.TempDir

import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Function
import java.util.function.Supplier

class DefaultImageEmitterTest extends Specification {
    private static final int WIDTH = 4
    private static final int HEIGHT = 3

    @TempDir
    File outputDir

    private final List<GeneratedImage> generated = new CopyOnWriteArrayList<>()
    private DefaultImageEmitter emitter

    def setup() {
        Broadcaster broadcaster = { event ->
            if (event instanceof ImageGeneratedEvent) {
                generated << event.payload
            }
        }
        emitter = new DefaultImageEmitter(broadcaster, outputDir)
    }

    def "emits a mono image sharing the pixels of its source"() {
        given:
        def image = monoImage()

        when:
        emitter.newMonoImage(GeneratedImageKind.RAW, null, "Raw", "raw", "A raw image", image)
        emitter.await()
        def emitted = generated.first()
        def mono = (ImageWrapper32) emitted.image()

        then:
        generated.size() == 1
        emitted.kind() == GeneratedImageKind.RAW
        emitted.title() == "Raw"
        emitted.description() == "A raw image"
        emitted.path() == new File(outputDir, "raw").toPath()
        mono.pixels().is(image.pixels())
        mono.findMetadata(String).get() == "source"
        mono.findMetadata(GeneratedImageMetadata).get() == new GeneratedImageMetadata(GeneratedImageKind.RAW, "Raw", "raw")

        and: "the metadata of the source is left untouched"
        image.metadata() == [(String): "source"]
    }

    def "emits a color image converted from a mono image"() {
        given:
        def image = monoImage()
        def converted = []
        Function<ImageWrapper32, float[][][]> converter = { ImageWrapper32 mono ->
            converted << mono
            [plane(1f), plane(2f), plane(3f)] as float[][][]
        }

        when:
        emitter.newColorImage(GeneratedImageKind.COLORIZED, null, "Colorized", "colorized", "A colorized image", image, converter)
        emitter.await()
        def emitted = generated.first()
        def rgb = (RGBImage) emitted.image()

        then:
        generated.size() == 1
        emitted.kind() == GeneratedImageKind.COLORIZED
        emitted.path() == new File(outputDir, "colorized").toPath()
        converted.size() == 1
        converted.first().pixels().is(image.pixels())
        rgb.width() == WIDTH
        rgb.height() == HEIGHT
        rgb.red().toArray() == plane(1f)
        rgb.green().toArray() == plane(2f)
        rgb.blue().toArray() == plane(3f)
        rgb.findMetadata(GeneratedImageMetadata).get() == new GeneratedImageMetadata(GeneratedImageKind.COLORIZED, "Colorized", "colorized")
    }

    def "emits a color image built from its channels"() {
        given:
        Supplier<float[][][]> channels = { [plane(1f), plane(2f), plane(3f)] as float[][][] }
        def metadata = [(String): "source"]

        when:
        emitter.newColorImage(GeneratedImageKind.MIXED, null, "Mixed", "mixed", "A mixed image", WIDTH, HEIGHT, metadata, channels)
        emitter.await()
        def emitted = generated.first()
        def rgb = (RGBImage) emitted.image()

        then:
        generated.size() == 1
        emitted.kind() == GeneratedImageKind.MIXED
        emitted.path() == new File(outputDir, "mixed").toPath()
        rgb.width() == WIDTH
        rgb.height() == HEIGHT
        rgb.red().toArray() == plane(1f)
        rgb.green().toArray() == plane(2f)
        rgb.blue().toArray() == plane(3f)
        rgb.findMetadata(String).get() == "source"
        rgb.findMetadata(GeneratedImageMetadata).get() == new GeneratedImageMetadata(GeneratedImageKind.MIXED, "Mixed", "mixed")

        and: "the metadata given by the caller is left untouched"
        metadata == [(String): "source"]
    }

    private static ImageWrapper32 monoImage() {
        new ImageWrapper32(WIDTH, HEIGHT, plane(5f), MutableMap.of(String, "source"))
    }

    private static float[][] plane(float value) {
        def data = new float[HEIGHT][WIDTH]
        for (float[] row : data) {
            Arrays.fill(row, value)
        }
        data
    }
}
