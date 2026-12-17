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
package me.champeau.a4j.jsolex.processing.util;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.jsolex.processing.sun.Broadcaster;
import me.champeau.a4j.jsolex.processing.util.spectrosolhub.SolarDataStatus;
import me.champeau.a4j.jsolex.processing.util.spectrosolhub.SolarRegionsResponse;
import me.champeau.a4j.jsolex.processing.util.spectrosolhub.SpectroSolHubException;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

import static me.champeau.a4j.jsolex.processing.util.Constants.message;
import static me.champeau.a4j.jsolex.processing.util.FilesUtils.createDirectoriesIfNeeded;

public class NOAARegions {

    private static final Logger LOGGER = LoggerFactory.getLogger(NOAARegions.class);
    private static final String WAREHOUSE_BASE_URL = "ftp://ftp.swpc.noaa.gov/pub/warehouse/";
    private static final String SRS_BASE_URL = "ftp://ftp.swpc.noaa.gov/pub/forecasts/SRS";
    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 30_000;
    private static final Lock LOCK = new ReentrantLock();
    private static final Set<LocalDate> FAILED_DATES = new HashSet<>();
    private static final Map<LocalDate, Report> EARLIER_REPORTS = new HashMap<>();
    private static final Gson GSON = new Gson();
    private static final Pattern LOCATION = Pattern.compile("([NS])(\\d{2})([EW])(\\d{2,3})");
    private static final String RETURNING_REGIONS_SECTION = "II.";
    private static final int SUNSPOT_GROUP_MIN_COLUMNS = 7;

    public static List<NOAAActiveRegion> findActiveRegions(ZonedDateTime date, Broadcaster broadcaster) {
        return findActiveRegions(date, VersionUtil.getJsolexDir().resolve("srs"), broadcaster, NOAARegions::downloadSRSData);
    }

    static List<NOAAActiveRegion> findActiveRegions(ZonedDateTime date, Path targetFolder, Broadcaster broadcaster, SrsDownloader downloader) {
        LOCK.lock();
        try {
            return findReport(date.withZoneSameInstant(ZoneOffset.UTC), targetFolder, broadcaster, downloader)
                .map(report -> report.regions().stream().map(r -> r.adjustForTime(report.validAt(), date)).toList())
                .orElse(List.of());
        } finally {
            LOCK.unlock();
        }
    }

    static List<NOAAActiveRegion> parseRegions(String data) {
        var regions = new ArrayList<NOAAActiveRegion>();
        for (var line : data.split("\n")) {
            var normalized = line.trim().replaceAll("\\s+", " ");
            if (normalized.startsWith(RETURNING_REGIONS_SECTION)) {
                break;
            }
            var parts = normalized.split(" ");
            if (parts.length < 2) {
                continue;
            }
            var location = LOCATION.matcher(parts[1]);
            if (!location.matches()) {
                continue;
            }
            int latDeg = Integer.parseInt(location.group(2));
            int lonDeg = Integer.parseInt(location.group(4));
            if ("S".equals(location.group(1))) {
                latDeg = -latDeg;
            }
            if ("E".equals(location.group(3))) {
                lonDeg = -lonDeg;
            }
            var sunspots = parts.length >= SUNSPOT_GROUP_MIN_COLUMNS
                ? new NOAAActiveRegion.SunspotGroup(parseIntOrZero(parts[3]), parts[4], parseIntOrZero(parts[6]), parts.length > 7 ? parts[7] : "")
                : null;
            int extentDeg = sunspots != null ? parseIntOrZero(parts[5]) : 0;
            regions.add(new NOAAActiveRegion(parts[0], latDeg, lonDeg, extentDeg, sunspots));
        }
        return Collections.unmodifiableList(regions);
    }

    private static int parseIntOrZero(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static URLConnection openConnection(String url) throws URISyntaxException, IOException {
        var conn = new URI(url).toURL().openConnection();
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.connect();
        return conn;
    }

    public static void downloadArchive(int year, Path targetFolder) throws URISyntaxException, IOException {
        var fileName = year + "_SRS.tar.gz";
        var url = WAREHOUSE_BASE_URL + year + "/" + fileName;
        var conn = openConnection(url);
        try (var in = conn.getInputStream()) {
            var target = targetFolder.resolve(year + "_SRS.tar.gz");
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        untar(targetFolder.resolve(year + "_SRS.tar.gz"), targetFolder);
    }

    private static Optional<Report> findReport(ZonedDateTime utcDate, Path targetFolder, Broadcaster broadcaster, SrsDownloader downloader) {
        var localDate = utcDate.toLocalDate();
        if (FAILED_DATES.contains(localDate)) {
            return Optional.empty();
        }
        var year = localDate.getYear();
        var month = localDate.getMonthValue();
        var day = localDate.getDayOfMonth();
        var srsDir = targetFolder.resolve(year + "_SRS");
        var reportName = DateTimeFormatter.BASIC_ISO_DATE.format(localDate) + "SRS";
        var srsFile = srsDir.resolve(reportName + ".txt");
        var hubFile = srsDir.resolve(reportName + ".json");
        var known = readTextReport(localDate, srsFile)
            .or(() -> readHubReport(localDate, hubFile))
            .or(() -> Optional.ofNullable(EARLIER_REPORTS.get(localDate)));
        if (known.isPresent()) {
            return known;
        }
        var operation = ProgressOperation.root(String.format(message("download.srs.data"), year, month, day), unused -> {});
        broadcaster.broadcast(operation);
        try {
            createDirectoriesIfNeeded(srsDir);
            var report = downloadReport(utcDate, targetFolder, srsFile, hubFile, downloader);
            if (report.isEmpty()) {
                LOGGER.info(String.format(message("srs.unavailable"), year, month, day));
                FAILED_DATES.add(localDate);
            }
            operation.complete();
            broadcaster.broadcast(operation);
            return report;
        } catch (FileNotFoundException ex) {
            LOGGER.info(String.format(message("srs.unavailable"), year, month, day));
            operation.complete();
        } catch (Exception ex) {
            LOGGER.warn(String.format(message("download.srs.failed"), year, month, day), ex);
            operation.complete(String.format(message("download.srs.failed"), year, month, day));
        }
        broadcaster.broadcast(operation);
        FAILED_DATES.add(localDate);
        return Optional.empty();
    }

    private static Optional<Report> readTextReport(LocalDate localDate, Path srsFile) {
        if (Files.exists(srsFile)) {
            try {
                return Optional.of(textReport(localDate, Files.readString(srsFile)));
            } catch (IOException e) {
                logUnreadableReport(localDate, e);
            }
        }
        return Optional.empty();
    }

    private static Optional<Report> readHubReport(LocalDate localDate, Path hubFile) {
        if (Files.exists(hubFile)) {
            try {
                return toReport(GSON.fromJson(Files.readString(hubFile), SolarRegionsResponse.class));
            } catch (IOException | JsonParseException e) {
                logUnreadableReport(localDate, e);
            }
        }
        return Optional.empty();
    }

    private static void logUnreadableReport(LocalDate localDate, Exception cause) {
        LOGGER.warn(String.format(message("read.srs.failed"), localDate.getYear(), localDate.getMonthValue(), localDate.getDayOfMonth()), cause);
    }

    private static Optional<Report> downloadReport(ZonedDateTime utcDate, Path targetFolder, Path srsFile, Path hubFile, SrsDownloader downloader) throws IOException, URISyntaxException {
        var localDate = utcDate.toLocalDate();
        try {
            var response = SpectroSolHubClient.fetchSolarRegions(utcDate.toInstant());
            if (SolarDataStatus.NO_DATA.equals(response.status())) {
                return Optional.empty();
            }
            var report = toReport(response);
            if (report.isPresent() && SolarDataStatus.OK.equals(response.status())) {
                Files.writeString(hubFile, GSON.toJson(response));
                return report;
            }
            if (report.isPresent() && SolarDataStatus.LATEST_AVAILABLE.equals(response.status())) {
                EARLIER_REPORTS.put(localDate, report.get());
                return report;
            }
            LOGGER.info("Unexpected answer from SpectroSolHub for solar regions, falling back to NOAA");
        } catch (SpectroSolHubException e) {
            LOGGER.info("Solar regions are not available from SpectroSolHub ({}), falling back to NOAA", e.getMessage());
        }
        downloader.download(targetFolder, utcDate);
        return Optional.of(textReport(localDate, Files.readString(srsFile)));
    }

    private static Report textReport(LocalDate localDate, String data) {
        return new Report(localDate.atStartOfDay(ZoneOffset.UTC).toInstant(), parseRegions(data));
    }

    private static Optional<Report> toReport(SolarRegionsResponse response) {
        if (response == null || response.validAt() == null || response.regions() == null) {
            return Optional.empty();
        }
        try {
            var regions = response.regions().stream().map(NOAARegions::toRegion).toList();
            return Optional.of(new Report(Instant.parse(response.validAt()), regions));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private static NOAAActiveRegion toRegion(SolarRegionsResponse.Region region) {
        if (!SolarRegionsResponse.KIND_SUNSPOTS.equals(region.kind())) {
            return new NOAAActiveRegion(region.number(), region.latitude(), region.cmOffset(), 0, null);
        }
        var sunspots = new NOAAActiveRegion.SunspotGroup(
            orZero(region.area()),
            region.mcIntoshClass() != null ? region.mcIntoshClass() : "",
            orZero(region.spots()),
            region.magneticType() != null ? region.magneticType() : ""
        );
        return new NOAAActiveRegion(region.number(), region.latitude(), region.cmOffset(), orZero(region.extent()), sunspots);
    }

    private static int orZero(Integer value) {
        return value != null ? value : 0;
    }

    private static void downloadSRSData(Path targetFolder, ZonedDateTime utcDate) throws IOException, URISyntaxException {
        var year = utcDate.getYear();
        var month = utcDate.getMonthValue();
        var day = utcDate.getDayOfMonth();
        LOGGER.info(String.format(message("download.srs.data"), year, month, day));
        // Recent files are kept in /pub/forecasts/SRS/ with a sliding window; older ones
        // must be fetched from /pub/warehouse/. If the recent endpoint returns 404 for a
        // date older than 7 days, fall back to the warehouse.
        var now = ZonedDateTime.now(ZoneOffset.UTC);
        var days = Duration.between(utcDate, now).toDays();
        if (days < 75) {
            try {
                downloadSingleRecentFile(year, month, day, targetFolder);
                LOGGER.info(message("download.srs.data.done"));
                return;
            } catch (FileNotFoundException e) {
                if (days <= 7) {
                    throw e;
                }
                LOGGER.info("SRS file not found in recent folder, falling back to warehouse for {}-{}-{}", year, month, day);
            }
        }
        if (year == now.getYear()) {
            downloadSingleSameYearFile(year, month, day, targetFolder);
        } else {
            downloadArchive(year, targetFolder);
        }
        LOGGER.info(message("download.srs.data.done"));
    }

    private static void untar(Path tarGzFile, Path targetFolder) throws IOException {
        try (var fileInputStream = Files.newInputStream(tarGzFile);
             var gzipInputStream = new GZIPInputStream(fileInputStream);
             var tarArchiveInputStream = new TarArchiveInputStream(gzipInputStream)) {

            TarArchiveEntry entry;
            while ((entry = tarArchiveInputStream.getNextEntry()) != null) {
                var entryPath = targetFolder.resolve(entry.getName());
                if (entry.isDirectory()) {
                    createDirectoriesIfNeeded(entryPath);
                } else {
                    createDirectoriesIfNeeded(entryPath.getParent());
                    Files.copy(tarArchiveInputStream, entryPath);
                }
            }
        }
    }

    private static void downloadSingleRecentFile(int year, int month, int day, Path targetFolder) throws IOException, URISyntaxException {
        var url = String.format(SRS_BASE_URL + "/%02d%02dSRS.txt", month, day);
        var conn = openConnection(url);
        var yearFolder = targetFolder.resolve(String.valueOf(year) + "_SRS");
        createDirectoriesIfNeeded(yearFolder);
        try (var in = conn.getInputStream()) {
            var target = yearFolder.resolve(String.format("%02d%02d%02dSRS.txt", year, month, day));
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void downloadSingleSameYearFile(int year, int month, int day, Path targetFolder) throws IOException, URISyntaxException {
        var url = String.format(WAREHOUSE_BASE_URL + "/%02d/SRS/%02d%02d%02dSRS.txt", year, year, month, day);
        var conn = openConnection(url);
        var yearFolder = targetFolder.resolve(year + "_SRS");
        createDirectoriesIfNeeded(yearFolder);
        try (var in = conn.getInputStream()) {
            var target = yearFolder.resolve(String.format("%02d%02d%02dSRS.txt", year, month, day));
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private record Report(Instant validAt, List<NOAAActiveRegion> regions) {
    }

    @FunctionalInterface
    interface SrsDownloader {
        void download(Path targetFolder, ZonedDateTime utcDate) throws IOException, URISyntaxException;
    }

}
