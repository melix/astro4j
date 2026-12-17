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
package me.champeau.a4j.jsolex.processing.sun

import me.champeau.a4j.jsolex.processing.file.FileNamingStrategy
import me.champeau.a4j.jsolex.processing.sun.detection.RedshiftArea
import me.champeau.a4j.jsolex.processing.util.Constants
import me.champeau.a4j.ser.Header
import me.champeau.a4j.ser.ImageMetadata
import spock.lang.Specification

import java.time.LocalDateTime
import java.time.ZoneOffset

class RedshiftFrameNamingTest extends Specification {
    private static final String BASE_NAME = "Sun_20261213_193017"
    private static final LocalDateTime DATE = LocalDateTime.of(2026, 12, 13, 19, 30, 17)

    def "redshift frames follow the naming pattern #pattern"() {
        given:
        def strategy = namingStrategy(pattern)

        expect:
        ["A", "B"].collect { frameName(strategy, it) } == expected

        where:
        pattern                                     | expected
        "../JSolEx/%BASENAME%/%BASENAME%_%LABEL%"   | ["../JSolEx/$BASE_NAME/${BASE_NAME}_redshift-frame-A", "../JSolEx/$BASE_NAME/${BASE_NAME}_redshift-frame-B"]
        FileNamingStrategy.DEFAULT_TEMPLATE         | ["$BASE_NAME/processed/20261213_redshift-frame-A", "$BASE_NAME/processed/20261213_redshift-frame-B"]
        "%CATEGORY%/%BASENAME%_%LABEL%"             | ["redshift/${BASE_NAME}_redshift-frame-A", "redshift/${BASE_NAME}_redshift-frame-B"]
    }

    def "redshift frames do not overwrite the overview, panel and animation of the same video"() {
        given:
        def strategy = namingStrategy(FileNamingStrategy.DEFAULT_TEMPLATE)

        when:
        def others = ["redshift", "redshift-A"].collect {
            strategy.render(0, null, Constants.TYPE_PROCESSED, it, BASE_NAME, null)
        }

        then:
        !others.contains(frameName(strategy, "A"))
    }

    private static String frameName(FileNamingStrategy strategy, String id) {
        def redshift = new RedshiftArea(id, 10, 10, 50, 1, 0, 0, 10, 10, 5, 5)
        SolexVideoProcessor.renderRedshiftFrameName(strategy, 0, BASE_NAME, redshift, null)
    }

    private static FileNamingStrategy namingStrategy(String pattern) {
        def metadata = new ImageMetadata(null, null, null, true, DATE, DATE.atZone(ZoneOffset.UTC))
        def header = new Header(null, null, null, 0, metadata)
        new FileNamingStrategy(pattern, FileNamingStrategy.DEFAULT_DATETIME_FORMAT, FileNamingStrategy.DEFAULT_DATE_FORMAT, DATE, header)
    }
}
