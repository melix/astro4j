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
package me.champeau.a4j.jsolex.processing.sun.tasks;

import me.champeau.a4j.jsolex.processing.expr.impl.DiskFill;
import me.champeau.a4j.jsolex.processing.stretching.ArcsinhStretchingStrategy;
import me.champeau.a4j.jsolex.processing.sun.BackgroundRemoval;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32;
import me.champeau.a4j.math.regression.Ellipse;

import java.util.LinkedHashMap;

/**
 * Produces virtual eclipse images, where the solar disk is masked
 * so that the prominences become visible.
 */
public final class Coronagraph {
    private Coronagraph() {
    }

    /**
     * Creates a virtual eclipse image.
     *
     * @param image the source image, which is not modified
     * @param disk the solar disk to mask
     * @return a new image
     */
    public static ImageWrapper32 create(ImageWrapper32 image, Ellipse disk) {
        var width = image.width();
        var height = image.height();
        var data = image.pixels().toArray();
        DiskFill.doFillWithGradient(disk, data, 0);
        var ellipse = image.findMetadata(Ellipse.class).orElse(null);
        var neutralized = new float[height][width];
        for (int i = 0; i < 2; i++) {
            if (BackgroundRemoval.blindBackgroundNeutralization(data, neutralized, ellipse).isPresent()) {
                var previous = data;
                data = neutralized;
                neutralized = previous;
            }
        }
        var coronagraph = new ImageWrapper32(width, height, data, new LinkedHashMap<>(image.metadata()));
        new ArcsinhStretchingStrategy(0, 50, 50).stretch(coronagraph);
        return coronagraph;
    }
}
