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
package me.champeau.a4j.jsolex.processing.util

import spock.lang.Specification

import java.time.LocalDateTime

class SolarParametersUtilsTest extends Specification {

    def "computes Julian date correctly"() {
        when:
        def jd = SolarParametersUtils.localDateTimeToJulianDate(LocalDateTime.of(2025, 11, 12, 12, 10, 36, 609269000))

        then:
        Math.abs(jd - 2460992.00736816) < 0.00001
    }

    def "computes Carrington rotation number correctly"() {
        when:
        def jd = SolarParametersUtils.localDateTimeToJulianDate(LocalDateTime.of(2025, 11, 12, 12, 10, 36, 609269000))
        def rotation = SolarParametersUtils.computeCarringtonRotationNumber(jd)

        then:
        rotation == 2304
    }

    def "computes L0 matching BASS2000 ephemeris data"() {
        when:
        def params = SolarParametersUtils.computeSolarParams(LocalDateTime.of(2025, 11, 12, 12, 10, 36, 609269000))
        def l0Degrees = Math.toDegrees(params.l0())

        then:
        Math.abs(l0Degrees - 231.59) < 0.5
    }

    def "computes B0 correctly"() {
        when:
        def params = SolarParametersUtils.computeSolarParams(LocalDateTime.of(2025, 11, 12, 12, 10, 36, 609269000))
        def b0Degrees = Math.toDegrees(params.b0())

        then:
        Math.abs(b0Degrees - 3.14) < 0.1
    }

    def "computes L0 as published for physical observations of the Sun"() {
        when:
        def l0Degrees = Math.toDegrees(SolarParametersUtils.computeSolarParams(julianDate).l0())

        then:
        Math.abs(l0Degrees - expected) < 0.05

        where: "the example of Meeus, Astronomical Algorithms, and Carrington longitudes of the central meridian seen by SDO"
        julianDate                                                                           | expected
        2448908.50068d                                                                       | 238.63d
        SolarParametersUtils.localDateTimeToJulianDate(LocalDateTime.of(2023, 4, 18, 20, 51, 41)) | 23.64d
        SolarParametersUtils.localDateTimeToJulianDate(LocalDateTime.of(2023, 4, 19, 8, 51, 41))  | 17.04d
    }

    def "the Carrington rotation number changes when L0 goes back to 360 degrees"() {
        given:
        def start = SolarParametersUtils.localDateTimeToJulianDate(LocalDateTime.of(2023, 4, 1, 0, 0, 0))

        when:
        def params = (0..<(60 * 24)).collect { SolarParametersUtils.computeSolarParams(start + it / 24d) }

        then:
        (1..<params.size()).every { i ->
            boolean wraps = params[i].l0() > params[i - 1].l0()
            params[i].carringtonRotation() - params[i - 1].carringtonRotation() == (wraps ? 1 : 0)
        }
        params.first.carringtonRotation() == 2269
        params.last.carringtonRotation() == 2271
    }

    def "L0 decreases as time progresses within a rotation"() {
        given:
        def time1 = LocalDateTime.of(2025, 11, 12, 12, 0, 0)
        def time2 = LocalDateTime.of(2025, 11, 13, 12, 0, 0)

        when:
        def l0_1 = Math.toDegrees(SolarParametersUtils.computeSolarParams(time1).l0())
        def l0_2 = Math.toDegrees(SolarParametersUtils.computeSolarParams(time2).l0())
        def expectedDecrease = 360.0 / SolarParametersUtils.CARRINGTON_ROTATION_PERIOD

        then:
        def actualDecrease = l0_1 - l0_2
        if (actualDecrease < 0) {
            actualDecrease += 360.0
        }
        Math.abs(actualDecrease - expectedDecrease) < 0.1
    }

    def "L0 is always in range [0, 360)"() {
        when:
        def params = SolarParametersUtils.computeSolarParams(dateTime)
        def l0Degrees = Math.toDegrees(params.l0())

        then:
        l0Degrees >= 0
        l0Degrees < 360

        where:
        dateTime << [
            LocalDateTime.of(2020, 1, 1, 12, 0, 0),
            LocalDateTime.of(2021, 6, 15, 0, 0, 0),
            LocalDateTime.of(2022, 12, 31, 23, 59, 59),
            LocalDateTime.of(2025, 11, 12, 12, 10, 36, 609269000)
        ]
    }

    def "apparent solar radius follows the Earth-Sun distance over the year"() {
        given:
        def radiusArcsec = { LocalDateTime date ->
            Math.toDegrees(SolarParametersUtils.computeSolarParams(date).apparentSize()) * 1800
        }

        when:
        def atPerihelion = radiusArcsec(LocalDateTime.of(2026, 1, 3, 0, 0))
        def atAphelion = radiusArcsec(LocalDateTime.of(2026, 7, 6, 0, 0))

        then: "the Sun is largest at perihelion and smallest at aphelion"
        Math.abs(atPerihelion - 975.9) < 1.0
        Math.abs(atAphelion - 944.0) < 1.0

        and: "the peak to peak variation is about 3.4%"
        Math.abs((atPerihelion / atAphelion - 1) * 100 - 3.4) < 0.2
    }

    def "apparent solar radius stays within the physical bounds all year long"() {
        when:
        def radii = (0..364).collect {
            Math.toDegrees(SolarParametersUtils.computeSolarParams(LocalDateTime.of(2026, 1, 1, 0, 0).plusDays(it)).apparentSize()) * 1800
        }

        then:
        radii.min() > 943.0
        radii.max() < 977.0
    }

    def "Carrington rotation increments correctly"() {
        given:
        def startOfRotation = SolarParametersUtils.CARRINGTON_ROTATION_1_START + (2303 * SolarParametersUtils.CARRINGTON_ROTATION_PERIOD)

        when:
        def rotationAtStart = SolarParametersUtils.computeCarringtonRotationNumber(startOfRotation)
        def rotationJustBefore = SolarParametersUtils.computeCarringtonRotationNumber(startOfRotation - 0.001)
        def rotationJustAfter = SolarParametersUtils.computeCarringtonRotationNumber(startOfRotation + 0.001)

        then:
        rotationAtStart == 2304
        rotationJustBefore == 2303
        rotationJustAfter == 2304
    }
}