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

import com.sun.net.httpserver.HttpServer
import me.champeau.a4j.jsolex.processing.sun.Broadcaster
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CopyOnWriteArrayList

class NOAARegionsHubTest extends Specification {
    private static final double DEGREES_PER_HOUR = 360.0d / 27.2753d / 24.0d
    private static final String REPORT = """:Product: 0419SRS.txt
I.  Regions with Sunspots.  Locations Valid at 18/2400Z
Nmbr Location  Lo  Area  Z   LL   NN Mag Type
3282 N11W03   024  0410 Eki  15   16 Beta
IA. H-alpha Plages without Spots.  Locations Valid at 18/2400Z Apr
Nmbr  Location  Lo
None
"""

    @TempDir
    Path folder

    HttpServer server
    List<Map> requests = new CopyOnWriteArrayList<>()
    int status = 200
    String answer = ""
    int downloads = 0

    def setup() {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/solar/regions") { exchange ->
            requests << [
                    query        : exchange.requestURI.query,
                    userAgent    : exchange.requestHeaders.getFirst("User-Agent"),
                    authorization: exchange.requestHeaders.getFirst("Authorization")
            ]
            def bytes = answer.getBytes("UTF-8")
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length)
            if (bytes.length > 0) {
                exchange.responseBody.write(bytes)
            }
            exchange.close()
        }
        server.start()
        System.setProperty(SpectroSolHubClient.URL_PROPERTY, "http://127.0.0.1:${server.address.port}/")
    }

    def cleanup() {
        System.clearProperty(SpectroSolHubClient.URL_PROPERTY)
        server.stop(0)
    }

    private List<NOAAActiveRegion> find(String time) {
        NOAARegions.findActiveRegions(ZonedDateTime.parse(time), folder, Broadcaster.NO_OP) { Path target, ZonedDateTime utcDate ->
            downloads++
            def dir = target.resolve("${utcDate.year}_SRS")
            Files.createDirectories(dir)
            Files.writeString(dir.resolve(DateTimeFormatter.BASIC_ISO_DATE.format(utcDate.toLocalDate()) + "SRS.txt"), REPORT)
        }
    }

    def "regions come from the hub and the answer is kept"() {
        given:
        answer = """{"source":"NOAA_SRS","status":"OK","validAt":"2023-04-19T00:00:00Z","regions":[
 {"number":"3282","kind":"SUNSPOTS","latitude":11.0,"cmOffset":3.0,"carringtonLongitude":24.0,"area":410,"mcIntoshClass":"Eki","extent":15,"spots":16,"magneticType":"Beta"},
 {"number":"3284","kind":"SUNSPOTS","latitude":-8.0,"cmOffset":-40.0,"carringtonLongitude":67.0,"area":20,"mcIntoshClass":"Bxo","extent":4},
 {"number":"3277","kind":"PLAGE","latitude":10.0,"cmOffset":72.0,"carringtonLongitude":94.0}]}"""

        when:
        def regions = find("2023-04-19T12:00:00+02:00[Europe/Paris]")
        def again = find("2023-04-19T12:00:00+02:00[Europe/Paris]")

        then:
        regions*.id() == ["3282", "3284", "3277"]
        Math.abs(regions[0].longitudeDeg() - (3.0d + 10 * DEGREES_PER_HOUR)) < 1e-9
        regions[0].latitudeDeg() == 11.0d
        regions[0].extentDeg() == 15
        regions[0].sunspots().area() == 410
        regions[0].sunspots().mcIntoshClass() == "Eki"
        regions[0].sunspots().spotCount() == 16
        regions[0].sunspots().magneticType() == "Beta"
        regions[1].sunspots().spotCount() == 0
        regions[1].sunspots().magneticType() == ""
        !regions[2].hasSunspots()
        regions[2].extentDeg() == 0
        again == regions

        and:
        requests.size() == 1
        requests[0].query == "at=2023-04-19T10:00:00Z"
        requests[0].userAgent.startsWith("JSolEx/")
        requests[0].authorization == null
        downloads == 0
        Files.exists(folder.resolve("2023_SRS/20230419SRS.json"))
    }

    def "an earlier report is moved from its own date and asked again in a later run"() {
        given:
        answer = """{"source":"NOAA_SRS","status":"LATEST_AVAILABLE","validAt":"2023-05-08T00:00:00Z","regions":[
 {"number":"3299","kind":"PLAGE","latitude":5.0,"cmOffset":-20.0,"carringtonLongitude":120.0}]}"""

        when:
        def regions = find("2023-05-10T06:00:00Z")
        find("2023-05-10T06:00:00Z")

        then:
        Math.abs(regions[0].longitudeDeg() - (-20.0d + 54 * DEGREES_PER_HOUR)) < 1e-9
        requests.size() == 1
        downloads == 0
        !Files.exists(folder.resolve("2023_SRS/20230510SRS.json"))
    }

    def "nothing is shown when the hub has no report"() {
        given:
        answer = '{"source":"NOAA_SRS","status":"NO_DATA","regions":[]}'

        when:
        def regions = find("2023-06-01T08:00:00Z")
        find("2023-06-01T09:00:00Z")

        then:
        regions.empty
        requests.size() == 1
        downloads == 0
    }

    def "falls back to NOAA when the hub #problem"() {
        given:
        status = httpStatus
        answer = body

        when:
        def regions = find(time)
        find(time)

        then:
        regions*.id() == ["3282"]
        Math.abs(regions[0].longitudeDeg() - (3.0d + 6 * DEGREES_PER_HOUR)) < 1e-9
        requests.size() == 1
        downloads == 1

        where:
        problem                    | httpStatus | body                                  | time
        "fails"                    | 500        | ""                                    | "2023-07-01T06:00:00Z"
        "does not know the request" | 404        | ""                                    | "2023-07-02T06:00:00Z"
        "answers something else"   | 200        | "<html>maintenance</html>"            | "2023-07-03T06:00:00Z"
        "omits the validity"       | 200        | '{"status":"OK","regions":[]}'        | "2023-07-04T06:00:00Z"
    }

    def "falls back to NOAA when the hub cannot be reached"() {
        given:
        server.stop(0)

        when:
        def regions = find("2023-07-05T06:00:00Z")

        then:
        regions*.id() == ["3282"]
        downloads == 1
    }

    def "a report already downloaded from NOAA is used without any request"() {
        given:
        def dir = Files.createDirectories(folder.resolve("2023_SRS"))
        Files.writeString(dir.resolve("20230801SRS.txt"), REPORT)

        when:
        def regions = find("2023-08-01T06:00:00Z")

        then:
        regions*.id() == ["3282"]
        requests.empty
        downloads == 0
    }
}
