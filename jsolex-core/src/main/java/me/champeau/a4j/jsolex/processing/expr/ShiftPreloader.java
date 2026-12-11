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
package me.champeau.a4j.jsolex.processing.expr;

import me.champeau.a4j.jsolex.processing.sun.workflow.PixelShift;

import java.util.Collection;

/**
 * Makes the images at several pixel shifts available at once: the ones which
 * are missing are reconstructed in a single pass over the video file.
 */
@FunctionalInterface
public interface ShiftPreloader {
    /**
     * Reconstructs the images which are not available yet.
     *
     * @param shifts the pixel shifts a script is about to use
     */
    void preload(Collection<PixelShift> shifts);
}
