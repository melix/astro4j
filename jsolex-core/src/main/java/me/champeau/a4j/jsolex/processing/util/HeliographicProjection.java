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

import me.champeau.a4j.math.Point2D;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Converts between heliographic coordinates and positions on an image of the solar disk.
 * Latitudes are positive towards north and longitudes, measured from the central meridian,
 * positive towards west, as in the NOAA reports. Images are assumed to show the Sun with north
 * up and east left before the rotation by the P angle, which is the orientation given by the flips
 * of the processing parameters and the one used by the overlays.
 */
public final class HeliographicProjection {
    private static final double OUTLINE_STEP = Math.toRadians(2);

    private HeliographicProjection() {
    }

    /**
     * Heliographic coordinates.
     *
     * @param latitude the latitude, in degrees, positive towards north
     * @param longitude the longitude from the central meridian, in degrees, positive towards west
     */
    public record Coordinates(double latitude, double longitude) {
    }

    /**
     * Returns the position of a point of the Sun on the image, even if it is on the far side of the Sun.
     *
     * @param coordinates the heliographic coordinates of the point
     * @param centerX the x coordinate of the disk center
     * @param centerY the y coordinate of the disk center
     * @param radius the radius of the solar disk, in pixels
     * @param angleP the P angle, in radians, or 0 if the image is already P-corrected
     * @param b0 the B0 angle, in radians
     * @return the position
     */
    public static Point2D project(Coordinates coordinates, double centerX, double centerY, double radius,
                                  double angleP, double b0) {
        var v = toImageFrame(coordinates, b0, angleP);
        return new Point2D(centerX + v.x() * radius, centerY + v.y() * radius);
    }

    /**
     * Tells if a point of the Sun is on the side facing the observer.
     *
     * @param coordinates the heliographic coordinates of the point
     * @param b0 the B0 angle, in radians
     * @return true if the point is visible
     */
    public static boolean isVisible(Coordinates coordinates, double b0) {
        return toImageFrame(coordinates, b0, 0).z() > 0;
    }

    /**
     * Returns the position of a point of the Sun on the image.
     *
     * @param coordinates the heliographic coordinates of the point
     * @param centerX the x coordinate of the disk center
     * @param centerY the y coordinate of the disk center
     * @param radius the radius of the solar disk, in pixels
     * @param angleP the P angle, in radians, or 0 if the image is already P-corrected
     * @param b0 the B0 angle, in radians
     * @return the position, or empty if the point is on the far side of the Sun
     */
    public static Optional<Point2D> toImage(Coordinates coordinates, double centerX, double centerY, double radius,
                                            double angleP, double b0) {
        if (!isVisible(coordinates, b0)) {
            return Optional.empty();
        }
        return Optional.of(project(coordinates, centerX, centerY, radius, angleP, b0));
    }

    /**
     * Returns the heliographic coordinates of a position of the image.
     *
     * @param x the column
     * @param y the row
     * @param centerX the x coordinate of the disk center
     * @param centerY the y coordinate of the disk center
     * @param radius the radius of the solar disk, in pixels
     * @param angleP the P angle, in radians, or 0 if the image is already P-corrected
     * @param b0 the B0 angle, in radians
     * @return the coordinates, or empty if the position is outside of the disk
     */
    public static Optional<Coordinates> toHeliographic(double x, double y, double centerX, double centerY, double radius,
                                                       double angleP, double b0) {
        var mu = mu(x, y, centerX, centerY, radius);
        if (Double.isNaN(mu)) {
            return Optional.empty();
        }
        var v = new Vector((x - centerX) / radius, (y - centerY) / radius, mu).rotateZ(angleP).rotateX(b0);
        var latitude = -Math.toDegrees(Math.asin(Math.clamp(v.y(), -1, 1)));
        var longitude = Math.toDegrees(Math.atan2(v.x(), v.z()));
        return Optional.of(new Coordinates(latitude, longitude));
    }

    /**
     * Returns the cosine of the angle between the line of sight and the normal to the solar surface
     * at a position of the image, which is 1 at the disk center and 0 at the limb.
     *
     * @param x the column
     * @param y the row
     * @param centerX the x coordinate of the disk center
     * @param centerY the y coordinate of the disk center
     * @param radius the radius of the solar disk, in pixels
     * @return the cosine, or NaN if the position is outside of the disk
     */
    public static double mu(double x, double y, double centerX, double centerY, double radius) {
        var dx = (x - centerX) / radius;
        var dy = (y - centerY) / radius;
        var r2 = dx * dx + dy * dy;
        if (r2 > 1) {
            return Double.NaN;
        }
        return Math.sqrt(1 - r2);
    }

    /**
     * Returns the visible part of a closed outline drawn on the Sun, as a polygon on the image.
     * Consecutive points of the outline are joined by the shortest path on the sphere. The part
     * of the outline which is on the far side of the Sun is replaced with the limb, following
     * the shortest way between the place where the outline leaves the visible side and the
     * place where it comes back.
     *
     * @param outline the heliographic coordinates of the points of the outline
     * @param centerX the x coordinate of the disk center
     * @param centerY the y coordinate of the disk center
     * @param radius the radius of the solar disk, in pixels
     * @param angleP the P angle, in radians, or 0 if the image is already P-corrected
     * @param b0 the B0 angle, in radians
     * @return the vertices of the polygon, which is empty if the outline is entirely on the far side
     */
    public static List<Point2D> projectOutline(List<Coordinates> outline, double centerX, double centerY, double radius,
                                               double angleP, double b0) {
        var path = subdivide(outline.stream().map(coordinates -> toImageFrame(coordinates, b0, angleP)).toList());
        int start = -1;
        for (int i = 0; i < path.size() && start < 0; i++) {
            if (path.get(i).z() >= 0) {
                start = i;
            }
        }
        if (start < 0) {
            return List.of();
        }
        var visible = new ArrayList<Vector>();
        Vector exit = null;
        for (int i = 0; i < path.size(); i++) {
            var current = path.get((start + i) % path.size());
            var next = path.get((start + i + 1) % path.size());
            if (current.z() >= 0) {
                visible.add(current);
            }
            if ((current.z() >= 0) != (next.z() >= 0)) {
                var crossing = current.limbCrossing(next);
                if (exit != null) {
                    visible.addAll(exit.limbArcTo(crossing));
                    exit = null;
                } else {
                    exit = crossing;
                }
                visible.add(crossing);
            }
        }
        return visible.stream()
                .map(v -> new Point2D(centerX + v.x() * radius, centerY + v.y() * radius))
                .toList();
    }

    private static List<Vector> subdivide(List<Vector> vertices) {
        var path = new ArrayList<Vector>();
        for (int i = 0; i < vertices.size(); i++) {
            var from = vertices.get(i);
            var to = vertices.get((i + 1) % vertices.size());
            double angle = from.angleTo(to);
            int steps = (int) Math.ceil(angle / OUTLINE_STEP);
            for (int step = 0; step < steps; step++) {
                path.add(from.towards(to, angle, (double) step / steps));
            }
        }
        return path;
    }

    private static Vector toImageFrame(Coordinates coordinates, double b0, double angleP) {
        var latitude = Math.toRadians(coordinates.latitude());
        var longitude = Math.toRadians(coordinates.longitude());
        return new Vector(Math.sin(longitude) * Math.cos(latitude), -Math.sin(latitude), Math.cos(longitude) * Math.cos(latitude))
                .rotateX(-b0)
                .rotateZ(-angleP);
    }

    private record Vector(double x, double y, double z) {
        Vector rotateX(double angle) {
            return new Vector(x, Math.cos(angle) * y - Math.sin(angle) * z, Math.sin(angle) * y + Math.cos(angle) * z);
        }

        Vector rotateZ(double angle) {
            return new Vector(Math.cos(angle) * x - Math.sin(angle) * y, Math.sin(angle) * x + Math.cos(angle) * y, z);
        }

        double angleTo(Vector other) {
            return Math.acos(Math.clamp(x * other.x + y * other.y + z * other.z, -1, 1));
        }

        Vector towards(Vector other, double angle, double fraction) {
            double sin = Math.sin(angle);
            if (sin < 1e-9) {
                return this;
            }
            double a = Math.sin((1 - fraction) * angle) / sin;
            double b = Math.sin(fraction * angle) / sin;
            return new Vector(a * x + b * other.x, a * y + b * other.y, a * z + b * other.z);
        }

        Vector limbCrossing(Vector other) {
            double fraction = z / (z - other.z);
            double cx = x + fraction * (other.x - x);
            double cy = y + fraction * (other.y - y);
            double norm = Math.hypot(cx, cy);
            return new Vector(cx / norm, cy / norm, 0);
        }

        List<Vector> limbArcTo(Vector other) {
            double from = Math.atan2(y, x);
            double sweep = Math.atan2(other.y, other.x) - from;
            if (sweep > Math.PI) {
                sweep -= 2 * Math.PI;
            } else if (sweep < -Math.PI) {
                sweep += 2 * Math.PI;
            }
            int steps = (int) Math.ceil(Math.abs(sweep) / OUTLINE_STEP);
            var arc = new ArrayList<Vector>();
            for (int step = 1; step < steps; step++) {
                double angle = from + sweep * step / steps;
                arc.add(new Vector(Math.cos(angle), Math.sin(angle), 0));
            }
            return arc;
        }
    }
}
