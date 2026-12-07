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
package me.champeau.a4j.jsolex.processing.spectrum;

import me.champeau.a4j.jsolex.processing.util.ProcessingException;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * A spectrum sampled every hundredth of an angstrom, read from a binary resource
 * generated when the application is built: the lowest and the highest wavelengths
 * as doubles, the number of samples as an integer, then the samples as shorts,
 * in big-endian order.
 *
 * @param minWavelength the wavelength of the first sample, in angstroms
 * @param maxWavelength the wavelength of the last sample, in angstroms
 * @param samples the samples
 */
record SampledSpectrum(double minWavelength, double maxWavelength, short[] samples) {
    static SampledSpectrum load(String resource) {
        try (var input = new DataInputStream(new BufferedInputStream(SampledSpectrum.class.getResourceAsStream(resource)))) {
            var minWavelength = input.readDouble();
            var maxWavelength = input.readDouble();
            var bytes = new byte[Short.BYTES * input.readInt()];
            input.readFully(bytes);
            var samples = new short[bytes.length / Short.BYTES];
            ByteBuffer.wrap(bytes).asShortBuffer().get(samples);
            return new SampledSpectrum(minWavelength, maxWavelength, samples);
        } catch (IOException e) {
            throw new ProcessingException(e);
        }
    }
}
