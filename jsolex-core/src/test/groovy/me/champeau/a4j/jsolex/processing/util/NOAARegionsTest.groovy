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
package me.champeau.a4j.jsolex.processing.util

import spock.lang.Specification

class NOAARegionsTest extends Specification {
    private static final String REPORT = """:Product: 0527SRS.txt
:Issued: 2026 May 27 0030 UTC
# Prepared jointly by the U.S. Dept. of Commerce, NOAA,
# Space Weather Prediction Center and the U.S. Air Force.
#
Joint USAF/NOAA Solar Region Summary
SRS Number 147 Issued at 0030Z on 27 May 2026
Report compiled from data received at SWO on 26 May
I.  Regions with Sunspots.  Locations Valid at 26/2400Z 
Nmbr Location  Lo  Area  Z   LL   NN Mag Type
4443 S16W57   231  0030 Cso  05   03 Beta
4446 S16E43   130  0400 Fho  23   16 Beta-Gamma
4451 N12W88   262  0010 Axx  01   01
IA. H-alpha Plages without Spots.  Locations Valid at 26/2400Z May
Nmbr  Location  Lo
4439  N06W73   246
4442  S15W84   257
II. Regions Due to Return 27 May to 29 May
Nmbr Lat    Lo
4433 S17    068
"""

    def "reads the description of sunspot groups"() {
        when:
        def regions = NOAARegions.parseRegions(REPORT)

        then:
        def region = regions.find { it.id() == "4446" }
        region.latitudeDeg() == -16
        region.longitudeDeg() == -43
        region.extentDeg() == 23
        region.hasSunspots()
        region.sunspots().area() == 400
        region.sunspots().mcIntoshClass() == "Fho"
        region.sunspots().spotCount() == 16
        region.sunspots().magneticType() == "Beta-Gamma"
    }

    def "keeps sunspot groups which have no magnetic classification"() {
        when:
        def regions = NOAARegions.parseRegions(REPORT)

        then:
        def region = regions.find { it.id() == "4451" }
        region.longitudeDeg() == 88
        region.sunspots().spotCount() == 1
        region.sunspots().magneticType() == ""
    }

    def "includes plages without spots"() {
        when:
        def regions = NOAARegions.parseRegions(REPORT)

        then:
        def plage = regions.find { it.id() == "4439" }
        plage.latitudeDeg() == 6
        plage.longitudeDeg() == 73
        !plage.hasSunspots()
    }

    def "ignores regions which are due to return"() {
        when:
        def regions = NOAARegions.parseRegions(REPORT)

        then:
        regions*.id() == ["4443", "4446", "4451", "4439", "4442"]
    }

    def "returns nothing when no region is reported"() {
        expect:
        NOAARegions.parseRegions("""I.  Regions with Sunspots.  Locations Valid at 26/2400Z
Nmbr Location  Lo  Area  Z   LL   NN Mag Type
None
IA. H-alpha Plages without Spots.  Locations Valid at 26/2400Z May
Nmbr  Location  Lo
None
""").empty
    }
}
