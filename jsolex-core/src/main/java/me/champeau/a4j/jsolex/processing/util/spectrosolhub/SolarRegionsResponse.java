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
package me.champeau.a4j.jsolex.processing.util.spectrosolhub;

import java.util.List;

/**
 * The regions listed in a solar region report served by SpectroSolHub.
 *
 * @param source the origin of the report
 * @param status tells if the report is the one of the requested day, an earlier one, or if there is none
 * @param validAt the instant at which the positions are valid, in ISO-8601 format, absent when there is no report
 * @param regions the regions of the report
 */
public record SolarRegionsResponse(
        String source,
        String status,
        String validAt,
        List<Region> regions
) {
    public static final String KIND_SUNSPOTS = "SUNSPOTS";

    /**
     * A region of a report. The fields describing the sunspot group are absent for a plage without spots.
     *
     * @param number the NOAA region number
     * @param kind the kind of region, a sunspot group or a plage
     * @param latitude the heliographic latitude, in degrees, positive to the north
     * @param cmOffset the longitude from the central meridian, in degrees, positive to the west
     * @param carringtonLongitude the Carrington longitude, in degrees
     * @param area the area of the sunspot group, in millionths of the solar hemisphere
     * @param mcIntoshClass the McIntosh class of the sunspot group
     * @param extent the longitudinal extent of the sunspot group, in degrees
     * @param spots the number of spots in the group
     * @param magneticType the magnetic class of the group
     */
    public record Region(
            String number,
            String kind,
            double latitude,
            double cmOffset,
            Double carringtonLongitude,
            Integer area,
            String mcIntoshClass,
            Integer extent,
            Integer spots,
            String magneticType
    ) {
    }
}
