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
package me.champeau.a4j.jsolex.processing.sun;

import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.ser.ColorMode;
import me.champeau.a4j.ser.SerFileReader;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.TimeUnit;

/**
 * Measures the computation of the average image of a scan. By default a synthetic
 * mono 16-bit scan is generated, where the disk crosses the slit in the middle of
 * the sequence. A real file can be used instead with {@code -p ser=<file>}.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 8, time = 2)
@Fork(value = 1, jvmArgsAppend = {
        "--add-modules", "jdk.incubator.vector"
})
@State(Scope.Benchmark)
public class AverageImageCreatorBenchmark {
    private static final int HEADER_SIZE = 178;
    private static final double SKY_FRACTION = 0.15;

    @Param({""})
    private String ser;

    @Param({"2048"})
    private int width;

    @Param({"200"})
    private int height;

    @Param({"3000"})
    private int frameCount;

    @Param({"false"})
    private boolean offDisk;

    private File file;
    private boolean generated;

    @Setup(Level.Trial)
    public void setup() throws IOException {
        if (ser.isEmpty()) {
            file = Files.createTempFile("average-image-benchmark", ".ser").toFile();
            generated = true;
            writeSyntheticScan();
        } else {
            file = new File(ser);
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() throws IOException {
        if (generated) {
            Files.deleteIfExists(file.toPath());
        }
    }

    @Benchmark
    public float[][] averageImage() throws Exception {
        try (var reader = SerFileReader.of(file, true)) {
            var creator = new AverageImageCreator(
                    ImageUtils.createImageConverter(ColorMode.MONO, false),
                    ProgressOperation.root("benchmark", _ -> {
                    }),
                    Broadcaster.NO_OP,
                    offDisk);
            creator.computeAverageImage(reader);
            return creator.getAverageImage();
        }
    }

    private void writeSyntheticScan() throws IOException {
        try (var channel = FileChannel.open(file.toPath(), StandardOpenOption.WRITE)) {
            channel.write(header());
            var frame = ByteBuffer.allocate(2 * width * height).order(ByteOrder.LITTLE_ENDIAN);
            long seed = 42;
            double radius = (1 - 2 * SKY_FRACTION) * frameCount / 2d;
            double center = frameCount / 2d;
            double scale = 0.45 * width / radius;
            for (int i = 0; i < frameCount; i++) {
                frame.clear();
                double distance = Math.abs(i - center);
                double halfChord = distance < radius ? scale * Math.sqrt(radius * radius - distance * distance) : 0;
                int left = (int) (width / 2d - halfChord);
                int right = (int) (width / 2d + halfChord);
                for (int y = 0; y < height; y++) {
                    double offset = y - height / 2d;
                    double line = 1 - 0.8 * Math.exp(-offset * offset / 18d);
                    int disk = (int) (30000 * line);
                    for (int x = 0; x < width; x++) {
                        seed = seed * 6364136223846793005L + 1442695040888963407L;
                        int noise = (int) (seed >>> 55);
                        frame.putShort((short) ((x >= left && x < right ? disk : 600) + noise));
                    }
                }
                frame.flip();
                channel.write(frame);
            }
        }
    }

    private ByteBuffer header() {
        var header = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN);
        header.put("LUCAM-RECORDER".getBytes());
        header.putInt(0);
        header.putInt(0);
        header.putInt(1);
        header.putInt(width);
        header.putInt(height);
        header.putInt(16);
        header.putInt(frameCount);
        header.position(HEADER_SIZE);
        header.flip();
        return header;
    }
}
