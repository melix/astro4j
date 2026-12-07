/*
 * Copyright 2023-2023 the original author or authors.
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

import me.champeau.a4j.jsolex.processing.util.Wavelen;

public class ReferenceIntensities {
    public static final ReferenceIntensities INSTANCE = new ReferenceIntensities();

    private final double minWavelength;
    private final double maxWavelength;
    private final short[] intensities;

    private ReferenceIntensities() {
        var atlas = SampledSpectrum.load("/atlasvi.bin");
        this.minWavelength = atlas.minWavelength();
        this.maxWavelength = atlas.maxWavelength();
        this.intensities = atlas.samples();
    }

    public double getMinWavelength() {
        return minWavelength;
    }

    public double getMaxWavelength() {
        return maxWavelength;
    }

    public double getStep() {
        return (maxWavelength-minWavelength) / intensities.length;
    }

    private short intensity(double wavelength) {
        if (wavelength < minWavelength) {
            return 0;
        }

        // Calculate the exact index position
        var exactIndex = (wavelength - minWavelength) * 100;

        // Find the indices for interpolation
        var lowerIndex = (int) Math.floor(exactIndex);
        var upperIndex = (int) Math.ceil(exactIndex);

        if (lowerIndex < 0) {
            return intensities[0];
        }

        if (upperIndex >= intensities.length) {
            return intensities[intensities.length - 1];
        }

        if (lowerIndex == upperIndex) {
            return intensities[lowerIndex];
        }

        // Interpolation
        var lowerIntensity = intensities[lowerIndex];
        var upperIntensity = intensities[upperIndex];
        var interpolation = lowerIntensity + (upperIntensity - lowerIntensity) * (exactIndex - lowerIndex);

        return (short) interpolation;
    }

    public static double intensityAt(Wavelen wavelength) {
        return INSTANCE.intensity(wavelength.angstroms());
    }
}
