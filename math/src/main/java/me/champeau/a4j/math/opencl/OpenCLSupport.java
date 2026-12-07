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
package me.champeau.a4j.math.opencl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Provides runtime detection and management of OpenCL support.
 * Unlike {@link me.champeau.a4j.math.VectorApiSupport}, OpenCL acceleration
 * is only used when the environment variable {@code OPENCL_ENABLED=true} or
 * the system property {@code opencl.enabled=true} is set. Applications turn it
 * on by default with {@link #configureDefault(boolean)}.
 */
public class OpenCLSupport {
    private static final Logger LOGGER = LoggerFactory.getLogger(OpenCLSupport.class);

    /**
     * Environment variable name for enabling OpenCL.
     */
    public static final String OPENCL_ENV_VAR = "OPENCL_ENABLED";

    /**
     * System property name for enabling OpenCL.
     */
    public static final String OPENCL_SYSTEM_PROPERTY = "opencl.enabled";

    private static final long PROBE_TIMEOUT_SECONDS = 15;
    private static final String CRASH_MARKER_FILENAME = "opencl-init.marker";

    private static final AtomicReference<CompletableFuture<Boolean>> AVAILABILITY_PROBE = new AtomicReference<>();
    private static final AtomicReference<Path> CRASH_MARKER_DIR = new AtomicReference<>();
    private static final AtomicReference<OpenCLContext> SHARED_CONTEXT = new AtomicReference<>();
    private static final AtomicBoolean PREVIOUS_CRASH_DETECTED = new AtomicBoolean();
    private static final ReentrantLock CONTEXT_LOCK = new ReentrantLock();

    private static boolean isExplicitlyEnabled() {
        var propEnabled = System.getProperty(OPENCL_SYSTEM_PROPERTY);
        var enabled = propEnabled != null ? propEnabled : System.getenv(OPENCL_ENV_VAR);
        return Boolean.parseBoolean(enabled);
    }

    private static boolean probeAvailability() {
        var probe = AVAILABILITY_PROBE.get();
        if (probe == null) {
            var newProbe = new CompletableFuture<Boolean>();
            if (AVAILABILITY_PROBE.compareAndSet(null, newProbe)) {
                var thread = new Thread(() -> {
                    try {
                        newProbe.complete(checkOpenCLAvailable());
                    } catch (Throwable t) {
                        LOGGER.warn("OpenCL initialization failed, disabling GPU acceleration", t);
                        newProbe.complete(false);
                    }
                }, "opencl-availability-probe");
                thread.setDaemon(true);
                thread.start();
                probe = newProbe;
            } else {
                probe = AVAILABILITY_PROBE.get();
            }
        }
        try {
            return probe.get(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            LOGGER.warn("OpenCL initialization did not complete within {} seconds, disabling GPU acceleration", PROBE_TIMEOUT_SECONDS);
            probe.complete(false);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException e) {
            return false;
        }
    }

    private static boolean checkOpenCLAvailable() {
        var marker = crashMarkerPath();
        if (marker != null && Files.exists(marker)) {
            PREVIOUS_CRASH_DETECTED.set(true);
            LOGGER.warn("OpenCL initialization previously crashed the application, GPU acceleration is disabled. Re-enable GPU acceleration in the settings to retry");
            return false;
        }
        writeCrashMarker(marker);
        try {
            // Try to access a class from the LWJGL OpenCL module
            // This will fail if LWJGL is not on the module path
            // Ensure native libraries are extracted and available
            NativeLibraryLoader.ensureNativesLoaded();
            // Test that we can actually create a context and run a simple kernel
            return testOpenCLExecution();
        } catch (NoClassDefFoundError | UnsatisfiedLinkError e) {
            // LWJGL OpenCL not available
            return false;
        } finally {
            deleteCrashMarker();
        }
    }

    private static Path crashMarkerPath() {
        var dir = CRASH_MARKER_DIR.get();
        return dir == null ? null : dir.resolve(CRASH_MARKER_FILENAME);
    }

    private static void writeCrashMarker(Path marker) {
        if (marker == null) {
            return;
        }
        try {
            Files.createDirectories(marker.getParent());
            Files.createFile(marker);
        } catch (IOException e) {
            LOGGER.warn("Could not create OpenCL crash marker file: {}", e.getMessage());
        }
    }

    /**
     * Returns whether the probe found the marker left by a previous probe which
     * crashed the JVM, in which case OpenCL is disabled until {@link #retry()}.
     *
     * @return true if a previous crash was detected
     */
    public static boolean isPreviousCrashDetected() {
        return PREVIOUS_CRASH_DETECTED.get();
    }

    /**
     * Enables OpenCL unless it is disabled, or was already configured with the
     * {@value #OPENCL_SYSTEM_PROPERTY} system property or the
     * {@value #OPENCL_ENV_VAR} environment variable.
     *
     * @param gpuDisabled true to disable OpenCL
     */
    public static void configureDefault(boolean gpuDisabled) {
        if (gpuDisabled) {
            System.setProperty(OPENCL_SYSTEM_PROPERTY, "false");
        } else if (System.getProperty(OPENCL_SYSTEM_PROPERTY) == null && System.getenv(OPENCL_ENV_VAR) == null) {
            System.setProperty(OPENCL_SYSTEM_PROPERTY, "true");
        }
    }

    /**
     * Deletes the marker left by a crashed probe and probes OpenCL again.
     * Blocks until the probe completes.
     *
     * @return true if OpenCL is now available and enabled
     */
    public static boolean retry() {
        PREVIOUS_CRASH_DETECTED.set(false);
        deleteCrashMarker();
        AVAILABILITY_PROBE.set(null);
        return isEnabled();
    }

    /**
     * Sets the directory in which the crash marker file is written. The marker
     * exists only while the OpenCL probe is running, so finding one at startup
     * means the previous probe crashed the JVM and must not be retried unless
     * the user asks to.
     * When no directory is set, no crash detection is performed.
     *
     * @param directory the directory for the marker file
     */
    public static void setCrashMarkerDirectory(Path directory) {
        CRASH_MARKER_DIR.set(directory);
    }

    /**
     * Removes the marker left behind by a crashed probe, allowing OpenCL
     * to be probed again on next use.
     */
    public static void deleteCrashMarker() {
        var marker = crashMarkerPath();
        if (marker == null) {
            return;
        }
        try {
            Files.deleteIfExists(marker);
        } catch (IOException e) {
            LOGGER.warn("Could not delete OpenCL crash marker file: {}", e.getMessage());
        }
    }

    private static boolean testOpenCLExecution() {
        OpenCLContext ctx = null;
        try {
            ctx = OpenCLContext.tryCreate();
            if (ctx == null) {
                return false;
            }
            // Run a simple test kernel to verify the full pipeline works
            return ctx.runSelfTest();
        } catch (Exception e) {
            LOGGER.error("Self-test failed", e);
            return false;
        } finally {
            if (ctx != null) {
                ctx.close();
            }
        }
    }

    private OpenCLSupport() {
    }

    /**
     * Checks if OpenCL acceleration is enabled.
     * OpenCL must be both available AND explicitly enabled by the user.
     *
     * @return true if OpenCL is available and enabled
     */
    public static boolean isEnabled() {
        return isExplicitlyEnabled() && getContext() != null;
    }

    /**
     * Checks if OpenCL libraries are available (but not necessarily enabled).
     *
     * @return true if LWJGL OpenCL bindings are present
     */
    public static boolean isAvailable() {
        return probeAvailability();
    }

    /**
     * Starts the initialization of OpenCL in the background, so that the first
     * operation which needs the GPU doesn't have to wait for it. Does nothing
     * if OpenCL is disabled or was already probed.
     */
    public static void initializeInBackground() {
        if (isExplicitlyEnabled() && AVAILABILITY_PROBE.get() == null) {
            Thread.ofPlatform().daemon().name("opencl-initializer").start(OpenCLSupport::getContext);
        }
    }

    /**
     * Returns the shared OpenCL context, creating it if necessary.
     * Returns null if OpenCL is not available or context creation fails.
     * Threads which ask for the context while it is being created wait
     * for it, so it is only created once.
     *
     * @return the shared context or null
     */
    public static OpenCLContext getContext() {
        if (!isExplicitlyEnabled() || !probeAvailability()) {
            return null;
        }
        var ctx = SHARED_CONTEXT.get();
        if (ctx == null) {
            CONTEXT_LOCK.lock();
            try {
                ctx = SHARED_CONTEXT.get();
                if (ctx == null) {
                    ctx = OpenCLContext.tryCreate();
                    if (ctx != null) {
                        SHARED_CONTEXT.set(ctx);
                        LOGGER.info("Using GPU: {}", ctx.getCapabilities().deviceName());
                    }
                }
            } finally {
                CONTEXT_LOCK.unlock();
            }
        }
        return ctx;
    }

    /**
     * Returns the name of the OpenCL device being used, or null if not available.
     *
     * @return the device name or null
     */
    public static String getDeviceName() {
        var ctx = getContext();
        if (ctx != null) {
            return ctx.getCapabilities().deviceName();
        }
        return null;
    }

    /**
     * Releases the shared OpenCL context if it exists.
     * This should be called during application shutdown.
     */
    public static void releaseContext() {
        var ctx = SHARED_CONTEXT.getAndSet(null);
        if (ctx != null) {
            ctx.close();
        }
    }
}
