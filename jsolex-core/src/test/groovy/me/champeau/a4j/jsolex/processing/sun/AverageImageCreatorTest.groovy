/*
 * Copyright 2026-2026 the original author or authors.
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
package me.champeau.a4j.jsolex.processing.sun

import groovy.transform.CompileStatic
import me.champeau.a4j.jsolex.processing.event.ProgressOperation
import me.champeau.a4j.ser.ColorMode
import me.champeau.a4j.ser.SerFileReader
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class AverageImageCreatorTest extends Specification {
    private static final int WIDTH = 96
    private static final int HEIGHT = 45
    private static final int HEADER_SIZE = 178

    @TempDir
    File tempDir

    def "averages the frames which are bright enough"() {
        given:
        def levels = (0..<frameCount).collect { level(it, frameCount) }
        def scan = writeScan(levels)
        def sampling = Math.max(10, frameCount.intdiv(100))
        def brightest = (0..<frameCount).step(sampling).collect { frameMean(levels[it]) }.max()
        def included = levels.findAll { frameMean(it) > 0.5d * brightest }

        when:
        def average = computeAverage(scan, vflip)

        then:
        included.size() == includedCount
        average == expectedAverage(included, vflip)

        where:
        frameCount | vflip | includedCount
        7          | false | 7
        150        | false | 104
        150        | true  | 104
        1300       | false | 900
    }

    def "produces a black image when the scan is empty"() {
        given:
        def scan = writeScan([0] * 20)

        when:
        def average = computeAverage(scan, false)

        then:
        average.length == HEIGHT
        average.every { row -> row.length == WIDTH && row.every { it == 0f } }
    }

    private static float[][] computeAverage(File scan, boolean vflip) {
        def reader = SerFileReader.of(scan, true)
        try {
            def creator = new AverageImageCreator(ImageUtils.createImageConverter(ColorMode.MONO, vflip),
                    ProgressOperation.root('test', {}),
                    Broadcaster.NO_OP)
            creator.computeAverageImage(reader)
            return creator.getAverageImage()
        } finally {
            reader.close()
        }
    }

    private static int level(int frame, int frameCount) {
        double position = (frame + 0.5d) / frameCount
        (int) (40000d * Math.sin(Math.PI * position))
    }

    private static int pixel(int level, int x, int y) {
        level == 0 ? 0 : level + 13 * x + 101 * y
    }

    private static double frameMean(int level) {
        level == 0 ? 0d : level + 13 * (WIDTH - 1) / 2d + 101 * (HEIGHT - 1) / 2d
    }

    @CompileStatic
    private static float[][] expectedAverage(List<Integer> levels, boolean vflip) {
        long levelSum = 0
        for (int level : levels) {
            levelSum += level
        }
        int count = levels.size()
        double invCount = 1d / count
        def average = new float[HEIGHT][WIDTH]
        for (int y = 0; y < HEIGHT; y++) {
            int sourceRow = vflip ? HEIGHT - 1 - y : y
            for (int x = 0; x < WIDTH; x++) {
                average[y][x] = (float) ((levelSum + (long) count * (13 * x + 101 * sourceRow)) * invCount)
            }
        }
        average
    }

    @CompileStatic
    private File writeScan(List<Integer> levels) {
        def file = new File(tempDir, "scan-${levels.size()}.ser")
        def buffer = ByteBuffer.allocate(HEADER_SIZE + 2 * WIDTH * HEIGHT * levels.size()).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("LUCAM-RECORDER".bytes)
        buffer.putInt(0)
        buffer.putInt(0)
        buffer.putInt(1)
        buffer.putInt(WIDTH)
        buffer.putInt(HEIGHT)
        buffer.putInt(16)
        buffer.putInt(levels.size())
        buffer.position(HEADER_SIZE)
        for (int level : levels) {
            for (int y = 0; y < HEIGHT; y++) {
                for (int x = 0; x < WIDTH; x++) {
                    buffer.putShort((short) pixel(level, x, y))
                }
            }
        }
        Files.write(file.toPath(), buffer.array())
        file
    }
}
