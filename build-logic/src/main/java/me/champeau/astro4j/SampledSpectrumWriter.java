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
package me.champeau.astro4j;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Writes a spectrum sampled every hundredth of an angstrom in the binary format
 * which the application reads: the lowest and the highest wavelengths as doubles,
 * the number of samples as an integer, then the samples as shorts, in big-endian order.
 */
final class SampledSpectrumWriter {
    private final ByteArrayOutputStream samples = new ByteArrayOutputStream();
    private final DataOutputStream output = new DataOutputStream(samples);
    private double minWavelength = Double.MAX_VALUE;
    private double maxWavelength;
    private int count;

    void add(double wavelength, int value) throws IOException {
        if (value != (short) value) {
            throw new IllegalArgumentException("Sample " + value + " at " + wavelength + " doesn't fit in a short");
        }
        var rounded = Double.parseDouble(String.format(Locale.US, "%.2f", wavelength));
        minWavelength = Math.min(minWavelength, rounded);
        maxWavelength = Math.max(maxWavelength, rounded);
        output.writeShort(value);
        count++;
    }

    void writeTo(Path file) throws IOException {
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
            out.writeDouble(minWavelength);
            out.writeDouble(maxWavelength);
            out.writeInt(count);
            samples.writeTo(out);
        }
    }
}
