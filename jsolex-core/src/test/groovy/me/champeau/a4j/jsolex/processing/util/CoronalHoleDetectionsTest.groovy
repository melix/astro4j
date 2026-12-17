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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList

class CoronalHoleDetectionsTest extends Specification {
    private static final String RECORDED = CoronalHoleDetectionsTest.getResource("coronal-holes-20230419.json").text

    @TempDir
    Path folder

    HttpServer server
    List<String> queries = new CopyOnWriteArrayList<>()
    int status = 200
    String answer = ""
    Clock clock = Clock.fixed(Instant.parse("2026-12-12T00:00:00Z"), ZoneOffset.UTC)

    def setup() {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/solar/coronal-holes") { exchange ->
            queries << exchange.requestURI.query
            def bytes = answer.getBytes("UTF-8")
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length)
            if (bytes.length > 0) {
                exchange.responseBody.write(bytes)
            }
            exchange.close()
        }
        server.start()
        System.setProperty(SpectroSolHubClient.URL_PROPERTY, "http://127.0.0.1:${server.address.port}")
    }

    def cleanup() {
        System.clearProperty(SpectroSolHubClient.URL_PROPERTY)
        server.stop(0)
    }

    private Optional<CoronalHoleDetection> find(String time) {
        CoronalHoleDetections.findDetection(Instant.parse(time), folder, Broadcaster.NO_OP, clock)
    }

    private static String run(String status, String from, String to) {
        """{"source":"HEK_SPOCA","status":"${status}","validFrom":"${from}","validTo":"${to}","holes":[
 {"id":"H1","centroid":{"carringtonLongitude":350.0,"latitude":10.0},"areaKm2":1000,
  "outline":[[355.0,5.0],[5.0,5.0],[5.0,15.0],[355.0,15.0],[355.0,5.0]]}]}"""
    }

    def "reads the holes of the run in progress and keeps old runs on disk"() {
        given:
        answer = RECORDED

        when:
        def detection = find("2023-04-19T11:06:30.250Z").get()
        def later = find("2023-04-19T13:00:00Z").get()
        def earlier = find("2023-04-19T09:00:00Z").get()

        then:
        detection.validFrom() == Instant.parse("2023-04-19T08:51:41Z")
        detection.validTo() == Instant.parse("2023-04-19T13:51:41Z")
        detection.covers(Instant.parse("2023-04-19T11:06:30Z"))
        detection.holes()*.id() == ["SPoCA_v1.0_CH_0000039142", "SPoCA_v1.0_CH_0000039214", "SPoCA_v1.0_CH_0000039248", "SPoCA_v1.0_CH_0000039274", "SPoCA_v1.0_CH_0000039275"]
        detection.holes()[2].outline().size() == 30
        detection.holes()[2].outline().first == detection.holes()[2].outline().last
        later.is(detection)
        earlier.is(detection)

        and:
        queries == ["at=2023-04-19T11:06:30Z"]
        Files.exists(folder.resolve("20230419T085141Z.json"))
    }

    def "a run saved on disk is used without any request"() {
        given:
        Files.writeString(folder.resolve("20220301T040000Z.json"), run("OK", "2022-03-01T04:00:00Z", "2022-03-01T08:00:00Z"))
        Files.writeString(folder.resolve("20220301T080000Z.json"), run("OK", "2022-03-01T08:00:00Z", "2022-03-01T12:00:00Z"))

        when:
        def detection = find("2022-03-01T07:30:00Z").get()

        then:
        detection.validFrom() == Instant.parse("2022-03-01T04:00:00Z")
        detection.holes().first.outline().first == new CoronalHole.Position(355.0d, 5.0d)
        queries.empty
    }

    def "an earlier run is returned when none covers the requested time"() {
        given:
        answer = run("LATEST_AVAILABLE", "2026-12-10T02:00:00Z", "2026-12-10T06:00:00Z")

        when:
        def detection = find("2026-12-11T10:00:00Z").get()
        def between = find("2026-12-10T20:00:00Z").get()
        find("2026-12-11T10:00:01Z")

        then:
        !detection.covers(Instant.parse("2026-12-11T10:00:00Z"))
        between.is(detection)
        queries == ["at=2026-12-11T10:00:00Z", "at=2026-12-11T10:00:01Z"]
        Files.list(folder).withCloseable { it.count() } == 0
    }

    def "nothing is returned when #problem and the request is not repeated"() {
        given:
        status = httpStatus
        answer = body

        when:
        def first = find(time)
        def second = find(time)

        then:
        first.empty
        second.empty
        queries.size() == 1

        where:
        problem                      | httpStatus | body                                               | time
        "there is no run"            | 200        | '{"source":"HEK_SPOCA","status":"NO_DATA","holes":[]}' | "2016-08-09T12:00:00Z"
        "the hub fails"              | 500        | ""                                                 | "2016-08-09T12:00:01Z"
        "the answer is not readable" | 200        | "<html>maintenance</html>"                          | "2016-08-09T12:00:02Z"
        "the status is not known"    | 200        | run("SOMETHING", "2016-08-09T10:00:00Z", "2016-08-09T14:00:00Z") | "2016-08-09T12:00:03Z"
    }
}
