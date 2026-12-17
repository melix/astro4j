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

/**
 * The status of an answer of SpectroSolHub to a request for solar data at a given instant.
 */
public final class SolarDataStatus {
    /**
     * The data covers the requested instant.
     */
    public static final String OK = "OK";
    /**
     * There is no data for the requested instant, the most recent earlier data is returned.
     */
    public static final String LATEST_AVAILABLE = "LATEST_AVAILABLE";
    /**
     * There is no data close to the requested instant.
     */
    public static final String NO_DATA = "NO_DATA";

    private SolarDataStatus() {
    }
}
