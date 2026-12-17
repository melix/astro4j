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

/**
 * Describes the solar disk on an image.
 *
 * @param width the width of the image
 * @param height the height of the image
 * @param centerX the x coordinate of the disk center
 * @param centerY the y coordinate of the disk center
 * @param radius the radius of the disk, in pixels
 * @param angleP the P angle, in radians, or 0 if the image is already P-corrected
 * @param b0 the B0 angle, in radians
 */
record DiskGeometry(int width, int height, double centerX, double centerY, double radius, double angleP, double b0) {
}
