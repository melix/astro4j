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
 * The coronal holes of a detection run served by SpectroSolHub.
 *
 * @param source the origin of the detection
 * @param status tells if the run covers the requested instant, is an earlier one, or if there is none
 * @param validFrom the start of the run, in ISO-8601 format, absent when there is no run
 * @param validTo the end of the run, in ISO-8601 format, absent when there is no run
 * @param holes the coronal holes of the run
 */
public record CoronalHolesResponse(
        String source,
        String status,
        String validFrom,
        String validTo,
        List<Hole> holes
) {
    /**
     * A coronal hole.
     *
     * @param id the identifier of the hole, stable from a run to the next
     * @param outline the closed outline of the hole, as pairs of Carrington longitude and latitude, in degrees
     */
    public record Hole(String id, double[][] outline) {
    }
}
