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

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.jsolex.processing.sun.Broadcaster;
import me.champeau.a4j.jsolex.processing.util.spectrosolhub.CoronalHolesResponse;
import me.champeau.a4j.jsolex.processing.util.spectrosolhub.SolarDataStatus;
import me.champeau.a4j.jsolex.processing.util.spectrosolhub.SpectroSolHubException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import static me.champeau.a4j.jsolex.processing.util.Constants.message;
import static me.champeau.a4j.jsolex.processing.util.FilesUtils.createDirectoriesIfNeeded;

/**
 * Finds the coronal holes known at a given time. They come from SpectroSolHub, which serves
 * the detection run in progress at that time or, if there is none yet, the most recent one.
 * Runs which can no longer be revised are kept on disk.
 */
public final class CoronalHoleDetections {
    private static final Logger LOGGER = LoggerFactory.getLogger(CoronalHoleDetections.class);
    private static final Duration REVISION_PERIOD = Duration.ofDays(8);
    private static final DateTimeFormatter FILE_NAME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);
    private static final String FILE_EXTENSION = ".json";
    private static final Lock LOCK = new ReentrantLock();
    private static final List<Answer> ANSWERS = new ArrayList<>();
    private static final Set<Instant> UNAVAILABLE = new HashSet<>();
    private static final Gson GSON = new Gson();

    private CoronalHoleDetections() {
    }

    /**
     * Finds the coronal holes known at a given time.
     *
     * @param date the time of the observation
     * @param broadcaster used to report the download
     * @return the detection run in progress at that time or the most recent earlier one, or empty if there is none
     */
    public static Optional<CoronalHoleDetection> findDetection(ZonedDateTime date, Broadcaster broadcaster) {
        return findDetection(date.toInstant(), VersionUtil.getJsolexDir().resolve("coronal-holes"), broadcaster, Clock.systemUTC());
    }

    static Optional<CoronalHoleDetection> findDetection(Instant time, Path folder, Broadcaster broadcaster, Clock clock) {
        var instant = time.truncatedTo(ChronoUnit.SECONDS);
        LOCK.lock();
        try {
            if (UNAVAILABLE.contains(instant)) {
                return Optional.empty();
            }
            var known = ANSWERS.stream()
                .filter(answer -> answer.answers(instant))
                .map(Answer::detection)
                .findFirst()
                .or(() -> readSaved(instant, folder));
            if (known.isPresent()) {
                return known;
            }
            return download(instant, folder, broadcaster, clock);
        } finally {
            LOCK.unlock();
        }
    }

    private static Optional<CoronalHoleDetection> readSaved(Instant instant, Path folder) {
        if (!Files.isDirectory(folder)) {
            return Optional.empty();
        }
        var latestName = FILE_NAME.format(instant) + FILE_EXTENSION;
        try (var files = Files.list(folder)) {
            var detection = files
                .map(file -> file.getFileName().toString())
                .filter(name -> name.endsWith(FILE_EXTENSION) && name.compareTo(latestName) <= 0)
                .max(Comparator.naturalOrder())
                .flatMap(name -> readFile(folder.resolve(name)))
                .filter(saved -> saved.covers(instant));
            detection.ifPresent(saved -> ANSWERS.add(new Answer(saved.validTo(), saved)));
            return detection;
        } catch (IOException e) {
            LOGGER.warn(message("read.coronal.holes.failed"), e);
            return Optional.empty();
        }
    }

    private static Optional<CoronalHoleDetection> readFile(Path file) {
        try {
            return toDetection(GSON.fromJson(Files.readString(file), CoronalHolesResponse.class));
        } catch (IOException | JsonParseException e) {
            LOGGER.warn(message("read.coronal.holes.failed"), e);
            return Optional.empty();
        }
    }

    private static Optional<CoronalHoleDetection> download(Instant instant, Path folder, Broadcaster broadcaster, Clock clock) {
        var displayTime = DISPLAY_TIME.format(instant);
        var operation = ProgressOperation.root(String.format(message("download.coronal.holes"), displayTime), unused -> {});
        broadcaster.broadcast(operation);
        try {
            var response = SpectroSolHubClient.fetchCoronalHoles(instant);
            var detection = toDetection(response);
            if (detection.isPresent()) {
                ANSWERS.add(new Answer(instant, detection.get()));
                if (detection.get().validTo().isBefore(clock.instant().minus(REVISION_PERIOD))) {
                    save(folder, detection.get(), response);
                }
            } else {
                LOGGER.info(String.format(message("coronal.holes.unavailable"), displayTime));
                UNAVAILABLE.add(instant);
            }
            operation.complete();
            broadcaster.broadcast(operation);
            return detection;
        } catch (SpectroSolHubException e) {
            var failure = String.format(message("download.coronal.holes.failed"), displayTime);
            LOGGER.warn("{} ({})", failure, e.getMessage());
            UNAVAILABLE.add(instant);
            operation.complete(failure);
            broadcaster.broadcast(operation);
            return Optional.empty();
        }
    }

    private static void save(Path folder, CoronalHoleDetection detection, CoronalHolesResponse response) {
        try {
            createDirectoriesIfNeeded(folder);
            Files.writeString(folder.resolve(FILE_NAME.format(detection.validFrom()) + FILE_EXTENSION), GSON.toJson(response));
        } catch (IOException e) {
            LOGGER.warn(message("save.coronal.holes.failed"), e);
        }
    }

    private static Optional<CoronalHoleDetection> toDetection(CoronalHolesResponse response) {
        if (response == null || response.validFrom() == null || response.validTo() == null || response.holes() == null) {
            return Optional.empty();
        }
        if (!SolarDataStatus.OK.equals(response.status()) && !SolarDataStatus.LATEST_AVAILABLE.equals(response.status())) {
            return Optional.empty();
        }
        try {
            var holes = response.holes().stream()
                .filter(hole -> hole.outline() != null)
                .map(CoronalHoleDetections::toHole)
                .toList();
            return Optional.of(new CoronalHoleDetection(Instant.parse(response.validFrom()), Instant.parse(response.validTo()), holes));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private static CoronalHole toHole(CoronalHolesResponse.Hole hole) {
        var outline = Arrays.stream(hole.outline())
            .filter(point -> point != null && point.length >= 2)
            .map(point -> new CoronalHole.Position(point[0], point[1]))
            .toList();
        return new CoronalHole(hole.id(), outline);
    }

    /**
     * An answer of the server, which gives the run started most recently at or before the requested instant.
     * It is therefore also the answer for any instant between the start of the run and the requested instant.
     */
    private record Answer(Instant requestedAt, CoronalHoleDetection detection) {
        boolean answers(Instant instant) {
            var latest = requestedAt.isAfter(detection.validTo()) ? requestedAt : detection.validTo();
            return !instant.isBefore(detection.validFrom()) && !instant.isAfter(latest);
        }
    }
}
