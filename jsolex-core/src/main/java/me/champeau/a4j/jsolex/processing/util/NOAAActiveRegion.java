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
package me.champeau.a4j.jsolex.processing.util;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;

/**
 * A region listed in a NOAA solar region summary.
 *
 * @param id the NOAA region number
 * @param latitudeDeg the heliographic latitude, in degrees, positive to the north
 * @param longitudeDeg the heliographic longitude from the central meridian, in degrees, positive to the west
 * @param extentDeg the longitudinal extent of the region, in degrees, or 0 if unknown
 * @param sunspots the description of the sunspot group, or null for a plage without spots
 */
public record NOAAActiveRegion(
    String id,
    double latitudeDeg,
    double longitudeDeg,
    int extentDeg,
    SunspotGroup sunspots
) {
    private static final double ROTATION_DAYS = 27.2753;
    private static final double ROTATION_DEGREES_PER_DAY = 360.0 / ROTATION_DAYS;
    private static final double ROTATION_DEGREES_PER_HOUR = ROTATION_DEGREES_PER_DAY / 24.0;
    private static final double MILLIS_PER_HOUR = 3_600_000.0;

    public boolean hasSunspots() {
        return sunspots != null;
    }

    /**
     * Moves the region to the position it has at a given time, following the rotation of the Sun.
     *
     * @param validAt the instant at which the position of this region is valid
     * @param time the time for which the position is wanted
     * @return the region at the requested time
     */
    public NOAAActiveRegion adjustForTime(Instant validAt, ZonedDateTime time) {
        var hours = Duration.between(validAt, time.toInstant()).toMillis() / MILLIS_PER_HOUR;
        return new NOAAActiveRegion(
            id,
            latitudeDeg,
            longitudeDeg + hours * ROTATION_DEGREES_PER_HOUR,
            extentDeg,
            sunspots
        );
    }

    /**
     * The description of a sunspot group.
     *
     * @param area the area of the group, in millionths of the solar hemisphere
     * @param mcIntoshClass the McIntosh classification of the group
     * @param spotCount the number of spots in the group
     * @param magneticType the magnetic classification of the group, or an empty string if unknown
     */
    public record SunspotGroup(
        int area,
        String mcIntoshClass,
        int spotCount,
        String magneticType
    ) {
    }
}
