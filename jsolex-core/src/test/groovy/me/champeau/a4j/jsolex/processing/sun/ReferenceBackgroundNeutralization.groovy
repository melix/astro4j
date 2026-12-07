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

import groovy.transform.CompileStatic
import me.champeau.a4j.jsolex.processing.sun.workflow.AnalysisUtils
import me.champeau.a4j.math.regression.Ellipse
import org.apache.commons.math3.stat.regression.OLSMultipleLinearRegression

/**
 * The blind background neutralization as it was first written: null pixels are replaced
 * in a first pass, the samples of the regression are stored, and the model is fitted by
 * a QR decomposition of all the samples.
 */
@CompileStatic
final class ReferenceBackgroundNeutralization {
    private ReferenceBackgroundNeutralization() {
    }

    static OptionalDouble neutralize(float[][] source, float[][] output, Ellipse ellipse) {
        int bins = 64
        def level = neutralize(source, output, ellipse, bins)
        while (level.isEmpty() && bins < 1024) {
            bins *= 2
            level = neutralize(source, output, ellipse, bins)
        }
        level
    }

    private static OptionalDouble neutralize(float[][] source, float[][] data, Ellipse ellipse, int bins) {
        replaceZeroPixels(source, data)
        double background = 0.8d * AnalysisUtils.estimateBackgroundLevel(data, bins)
        if (ellipse != null) {
            background = 0.8d * AnalysisUtils.estimateBackground(source, ellipse)
        }
        int height = data.length
        int width = data[0].length
        List<double[]> samples = []
        List<Double> values = []
        int iterations = 10
        while (samples.size() < 16 && iterations-- > 0) {
            for (int y = 0; y < height; y += 8) {
                for (int x = 0; x < width; x += 8) {
                    if (ellipse == null || !ellipse.isWithin(x, y)) {
                        float value = data[y][x]
                        if (value < background && value > 0) {
                            samples.add([x, y, (double) x * x, (double) y * y, (double) x * y] as double[])
                            values.add((double) value)
                        }
                    }
                }
            }
            background = 1.2d * background
        }
        if (samples.size() < 16) {
            return OptionalDouble.of(background)
        }
        def regression = new OLSMultipleLinearRegression()
        regression.newSampleData(values as double[], samples as double[][])
        double[] coefficients = regression.estimateRegressionParameters()
        double total = 0
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double estimated = coefficients[0] + coefficients[1] * x + coefficients[2] * y + coefficients[3] * x * x + coefficients[4] * y * y + coefficients[5] * x * y
                total += estimated
                data[y][x] = (float) Math.max(0d, data[y][x] - estimated)
            }
        }
        double average = total / ((double) width * height)
        average > 8 * background ? OptionalDouble.empty() : OptionalDouble.of(average)
    }

    private static void replaceZeroPixels(float[][] source, float[][] output) {
        float lowest = Float.MAX_VALUE
        for (float[] line : source) {
            for (float v : line) {
                if (v >= 1 && v < lowest) {
                    lowest = v
                }
            }
        }
        for (int y = 0; y < source.length; y++) {
            for (int x = 0; x < source[y].length; x++) {
                output[y][x] = source[y][x] == 0 ? lowest : source[y][x]
            }
        }
    }
}
