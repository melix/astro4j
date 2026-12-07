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
package me.champeau.a4j.jsolex.processing.spectrum

import me.champeau.a4j.jsolex.processing.util.Wavelen
import spock.lang.Specification

class ReferenceSpectraTest extends Specification {

    def "the solar atlas covers the visible spectrum every hundredth of an angstrom"() {
        expect:
        ReferenceIntensities.INSTANCE.minWavelength == 2991.0d
        ReferenceIntensities.INSTANCE.maxWavelength == 9999.99d
        Math.abs(ReferenceIntensities.INSTANCE.step - 0.01d) < 1e-6d
    }

    def "the solar atlas gives the intensity at #wavelength angstroms"() {
        expect:
        Math.abs(ReferenceIntensities.intensityAt(Wavelen.ofAngstroms(wavelength)) - intensity) <= 1

        where:
        wavelength | intensity
        2991.00d   | 7445
        2991.02d   | 5716
        5895.92d   | 505
        6562.81d   | 1605
        9999.99d   | 9844
    }

    def "the telluric spectrum gives the transmission at #wavelength angstroms"() {
        expect:
        Math.abs(TelluricTransmission.transmissionAt(Wavelen.ofAngstroms(wavelength)) - transmission) < 1e-3d

        where:
        wavelength | transmission
        4000.00d   | 1d
        4997.87d   | 1d
        6562.81d   | 0.9946d
        6868.10d   | 0.3672d
        7407.00d   | 0.9989d
        8000.00d   | 1d
    }
}
