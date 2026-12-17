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

import java.util.List;

/**
 * A coronal hole.
 *
 * @param id the identifier of the hole
 * @param outline the closed outline of the hole
 */
public record CoronalHole(String id, List<Position> outline) {
    public CoronalHole {
        outline = List.copyOf(outline);
    }

    /**
     * A position on the Sun, which does not depend on the time of observation.
     *
     * @param carringtonLongitude the Carrington longitude, in degrees
     * @param latitude the heliographic latitude, in degrees, positive towards north
     */
    public record Position(double carringtonLongitude, double latitude) {
    }
}
