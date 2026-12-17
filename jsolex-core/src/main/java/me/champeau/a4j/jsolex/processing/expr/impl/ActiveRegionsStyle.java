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
package me.champeau.a4j.jsolex.processing.expr.impl;

import java.awt.Color;

/**
 * How the regions listed by NOAA are drawn on an image.
 *
 * @param textColor the color of the text of the labels, or null for the default one
 * @param backgroundColor the color of the background of the labels, or null for the default one
 * @param borderColor the color of the border of the labels and of the outline of the regions, or null to use the color of the text
 * @param outlines if the outline of the regions must be drawn
 * @param details if the labels must describe the regions
 */
public record ActiveRegionsStyle(Color textColor, Color backgroundColor, Color borderColor, boolean outlines, boolean details) {
    public static final ActiveRegionsStyle DEFAULT = new ActiveRegionsStyle(null, null, null, false, false);
}
