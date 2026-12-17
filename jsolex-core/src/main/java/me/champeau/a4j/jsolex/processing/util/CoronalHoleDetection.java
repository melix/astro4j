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
package me.champeau.a4j.jsolex.processing.util;

import java.time.Instant;
import java.util.List;

/**
 * The coronal holes found by a detection run.
 *
 * @param validFrom the start of the run
 * @param validTo the end of the run
 * @param holes the coronal holes
 */
public record CoronalHoleDetection(Instant validFrom, Instant validTo, List<CoronalHole> holes) {
    public CoronalHoleDetection {
        holes = List.copyOf(holes);
    }

    /**
     * Tells if an instant is within the run.
     *
     * @param instant the instant
     * @return true if the run covers the instant
     */
    public boolean covers(Instant instant) {
        return !instant.isBefore(validFrom) && !instant.isAfter(validTo);
    }
}
