/*
 * Copyright 2023-2023 the original author or authors.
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
package me.champeau.a4j.jsolex.processing.sun.workflow;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.Set;

/**
 * The different kinds of images that this software
 * supports.
 */
public enum GeneratedImageKind {
    RECONSTRUCTION(DisplayCategory.RECONSTRUCTION, DirectoryKind.RAW),
    RAW(DisplayCategory.RAW, DirectoryKind.RAW),
    DEBUG(DisplayCategory.DEBUG, DirectoryKind.DEBUG),
    GEOMETRY_CORRECTED(DisplayCategory.PROCESSED, DirectoryKind.PROCESSED),
    GEOMETRY_CORRECTED_PROCESSED(DisplayCategory.PROCESSED, DirectoryKind.PROCESSED),
    VIRTUAL_ECLIPSE(DisplayCategory.MISC, DirectoryKind.PROCESSED),
    DOPPLER_ECLIPSE(DisplayCategory.MISC, DirectoryKind.PROCESSED),
    DOPPLER_ROTATION_CORRECTED(DisplayCategory.COLORIZED, DirectoryKind.PROCESSED),
    COLORIZED(DisplayCategory.COLORIZED, DirectoryKind.PROCESSED),
    CONTINUUM(DisplayCategory.PROCESSED, DirectoryKind.PROCESSED),
    MIXED(DisplayCategory.COLORIZED, DirectoryKind.PROCESSED),
    DOPPLER(DisplayCategory.COLORIZED, DirectoryKind.PROCESSED),
    NEGATIVE(DisplayCategory.COLORIZED, DirectoryKind.PROCESSED),
    IMAGE_MATH(DisplayCategory.IMAGE_MATH, DirectoryKind.CUSTOM),
    COMPOSITION(DisplayCategory.PROCESSED, DirectoryKind.PROCESSED),
    COLLAGE(DisplayCategory.MISC, DirectoryKind.PROCESSED),
    CROSSFADE(DisplayCategory.MISC, DirectoryKind.PROCESSED),
    CROPPED(DisplayCategory.MISC, DirectoryKind.PROCESSED),
    REDSHIFT(DisplayCategory.PHENOMENA, DirectoryKind.PROCESSED),
    ACTIVE_REGIONS(DisplayCategory.COLORIZED, DirectoryKind.PROCESSED),
    ELLERMAN_BOMBS(DisplayCategory.PHENOMENA, DirectoryKind.PROCESSED),
    FLARES(DisplayCategory.PHENOMENA, DirectoryKind.PROCESSED),
    CLOUD_MODEL(DisplayCategory.CLOUD_MODEL, DirectoryKind.PROCESSED),
    ;

    private final DisplayCategory displayCategory;
    private final DirectoryKind directoryKind;

    GeneratedImageKind(DisplayCategory displayCategory, DirectoryKind directoryKind) {
        this.displayCategory = displayCategory;
        this.directoryKind = directoryKind;
    }

    public DisplayCategory displayCategory() {
        return displayCategory;
    }

    public DirectoryKind directoryKind() {
        return directoryKind;
    }

    public boolean cannotPerformManualRotation() {
        return this == GeneratedImageKind.IMAGE_MATH
                || this == GeneratedImageKind.DEBUG
                || this == GeneratedImageKind.CROPPED
                || this == GeneratedImageKind.COLLAGE
                || this == GeneratedImageKind.REDSHIFT
                || this == GeneratedImageKind.ELLERMAN_BOMBS
                || this == GeneratedImageKind.FLARES
                || this == GeneratedImageKind.CLOUD_MODEL;
    }

    /**
     * Returns the set of image kinds implied by this kind. When a kind
     * is requested, all its implied kinds should also be generated.
     */
    public Set<GeneratedImageKind> impliedKinds() {
        if (this == ELLERMAN_BOMBS) {
            return EnumSet.of(FLARES);
        }
        return EnumSet.noneOf(GeneratedImageKind.class);
    }

    /**
     * Returns whether this image kind requires the continuum pixel shift
     * to be available during processing.
     */
    public boolean requiresContinuumShift() {
        return switch (this) {
            case CONTINUUM, ACTIVE_REGIONS, REDSHIFT, ELLERMAN_BOMBS, FLARES -> true;
            default -> false;
        };
    }

    /**
     * Expands a set of image kinds by adding all transitively implied kinds.
     */
    public static Set<GeneratedImageKind> expandImplied(Set<GeneratedImageKind> kinds) {
        var expanded = EnumSet.noneOf(GeneratedImageKind.class);
        var worklist = new ArrayDeque<>(kinds);
        while (!worklist.isEmpty()) {
            var kind = worklist.poll();
            if (expanded.add(kind)) {
                worklist.addAll(kind.impliedKinds());
            }
        }
        return expanded;
    }
}
