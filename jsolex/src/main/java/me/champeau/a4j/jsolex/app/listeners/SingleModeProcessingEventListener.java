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
package me.champeau.a4j.jsolex.app.listeners;

import javafx.application.Platform;
import me.champeau.a4j.jsolex.app.util.FxUtils;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tab;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.image.WritablePixelFormat;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;
import me.champeau.a4j.jsolex.app.AlertFactory;
import me.champeau.a4j.jsolex.app.Configuration;
import me.champeau.a4j.jsolex.app.JSolEx;
import me.champeau.a4j.jsolex.app.jfx.ApplyUserRotation;
import me.champeau.a4j.jsolex.app.jfx.BatchOperations;
import me.champeau.a4j.jsolex.app.jfx.CustomAnimationCreator;
import me.champeau.a4j.jsolex.app.jfx.DifferentialRotationConfigDialog;
import me.champeau.a4j.jsolex.app.jfx.DifferentialVelocityHelpOverlay;
import me.champeau.a4j.jsolex.app.jfx.I18N;
import me.champeau.a4j.jsolex.app.jfx.ImageHelpOverlay;
import me.champeau.a4j.jsolex.app.jfx.ImageViewer;
import me.champeau.a4j.jsolex.app.jfx.OpenGLAvailability;
import me.champeau.a4j.jsolex.app.jfx.ReconstructionView;
import me.champeau.a4j.jsolex.app.jfx.RectangleSelectionListener;
import me.champeau.a4j.jsolex.app.jfx.ScriptErrorDialog;
import me.champeau.a4j.jsolex.app.jfx.ZoomableImageView;
import me.champeau.a4j.jsolex.app.script.JSolExScriptExecutor;
import me.champeau.a4j.jsolex.processing.event.AverageImageComputedEvent;
import me.champeau.a4j.jsolex.processing.event.EllipseFittingRequestEvent;
import me.champeau.a4j.jsolex.processing.event.FileGeneratedEvent;
import me.champeau.a4j.jsolex.processing.event.GeneratedImage;
import me.champeau.a4j.jsolex.processing.event.GenericMessage;
import me.champeau.a4j.jsolex.processing.event.GeometryDetectedEvent;
import me.champeau.a4j.jsolex.processing.event.ImageGeneratedEvent;
import me.champeau.a4j.jsolex.processing.event.Notification;
import me.champeau.a4j.jsolex.processing.event.NotificationEvent;
import me.champeau.a4j.jsolex.processing.event.OutputImageDimensionsDeterminedEvent;
import me.champeau.a4j.jsolex.processing.event.PartialReconstructionEvent;
import me.champeau.a4j.jsolex.processing.event.ProcessingDoneEvent;
import me.champeau.a4j.jsolex.processing.event.ProcessingEvent;
import me.champeau.a4j.jsolex.processing.event.ProcessingEventListener;
import me.champeau.a4j.jsolex.processing.event.ProcessingStartEvent;
import me.champeau.a4j.jsolex.processing.event.ProgressEvent;
import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.jsolex.processing.event.ReconstructionDoneEvent;
import me.champeau.a4j.jsolex.processing.event.ScriptExecutionResultEvent;
import me.champeau.a4j.jsolex.processing.event.SpectralLineDetectedEvent;
import me.champeau.a4j.jsolex.processing.event.SuggestionEvent;
import me.champeau.a4j.jsolex.processing.event.TrimmingParametersDeterminedEvent;
import me.champeau.a4j.jsolex.processing.event.VideoMetadataEvent;
import me.champeau.a4j.jsolex.processing.expr.DefaultImageScriptExecutor;
import me.champeau.a4j.jsolex.processing.expr.FileOutputResult;
import me.champeau.a4j.jsolex.processing.expr.ImageMathScriptExecutor;
import me.champeau.a4j.jsolex.processing.expr.ImageMathScriptResult;
import me.champeau.a4j.jsolex.processing.expr.ScriptExecutionContext;
import me.champeau.a4j.jsolex.processing.expr.ShiftCollectingImageExpressionEvaluator;
import me.champeau.a4j.jsolex.processing.expr.impl.Animate;
import me.champeau.a4j.jsolex.processing.expr.impl.Crop;
import me.champeau.a4j.jsolex.processing.file.FileNamingStrategy;
import me.champeau.a4j.jsolex.processing.params.ImageMathParams;
import me.champeau.a4j.jsolex.processing.params.OutputMetadata;
import me.champeau.a4j.jsolex.processing.params.ProcessParams;
import me.champeau.a4j.jsolex.processing.params.RequestedImages;
import me.champeau.a4j.jsolex.processing.params.SpectralRay;
import me.champeau.a4j.jsolex.processing.spectrum.SpectralLineAnalysis;
import me.champeau.a4j.jsolex.processing.spectrum.SpectralLineCatalog;
import me.champeau.a4j.jsolex.processing.spectrum.SpectrumAnalyzer;
import me.champeau.a4j.jsolex.processing.spectrum.cloud.CloudInversion;
import me.champeau.a4j.jsolex.processing.spectrum.cloud.CloudInversionResult;
import me.champeau.a4j.jsolex.processing.spectrum.cloud.CloudMap;
import me.champeau.a4j.jsolex.processing.sun.Broadcaster;
import me.champeau.a4j.jsolex.processing.sun.ImageUtils;
import me.champeau.a4j.jsolex.processing.sun.SolexVideoProcessor;
import me.champeau.a4j.jsolex.processing.sun.TrimmingParameters;
import me.champeau.a4j.jsolex.processing.sun.workflow.AverageImage;
import me.champeau.a4j.jsolex.processing.sun.workflow.CloudModelProcessor;
import me.champeau.a4j.jsolex.processing.sun.workflow.GeneratedImageKind;
import me.champeau.a4j.jsolex.processing.sun.workflow.ImageEmitter;
import me.champeau.a4j.jsolex.processing.sun.workflow.PixelShift;
import me.champeau.a4j.jsolex.processing.sun.workflow.PixelShiftRange;
import me.champeau.a4j.jsolex.processing.sun.workflow.ReferenceCoords;
import me.champeau.a4j.jsolex.processing.sun.workflow.SpectralLinePolynomial;
import me.champeau.a4j.jsolex.processing.sun.workflow.SpectroSolHubImageKind;
import me.champeau.a4j.jsolex.processing.util.AnimationFormat;
import me.champeau.a4j.jsolex.processing.util.BackgroundOperations;
import me.champeau.a4j.jsolex.processing.util.CancellationSupport;
import me.champeau.a4j.jsolex.processing.util.Constants;
import me.champeau.a4j.jsolex.processing.util.Dispersion;
import me.champeau.a4j.jsolex.processing.util.DurationFormatter;
import me.champeau.a4j.jsolex.processing.util.FilesUtils;
import me.champeau.a4j.jsolex.processing.util.Histogram;
import me.champeau.a4j.math.image.ImagePlane;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper32;
import me.champeau.a4j.jsolex.processing.util.LocaleUtils;
import me.champeau.a4j.jsolex.processing.util.ProcessingException;
import me.champeau.a4j.jsolex.processing.util.RGBImage;
import me.champeau.a4j.jsolex.processing.util.SolarParameters;
import me.champeau.a4j.jsolex.processing.util.Wavelen;
import me.champeau.a4j.math.Point2D;
import me.champeau.a4j.math.image.Image;
import me.champeau.a4j.math.regression.Ellipse;
import me.champeau.a4j.ser.Header;
import me.champeau.a4j.ser.SerFileReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.WeakHashMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static me.champeau.a4j.jsolex.app.JSolEx.message;
import static me.champeau.a4j.jsolex.app.jfx.FXUtils.newModalStage;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.ROTATION_PROFILE_MAX_LAT_DEG;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.ROTATION_PROFILE_MIN_LAT_DEG;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.ROTATION_PROFILE_MIN_RETAINED_FRACTION;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.SNODGRASS_A;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.SNODGRASS_B;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.SNODGRASS_C;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.snodgrassAngularVelocity;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.snodgrassVelocity;
import static me.champeau.a4j.jsolex.app.listeners.DifferentialRotationMeasurement.velocityToAngularVelocity;
import static me.champeau.a4j.jsolex.processing.sun.CaptureSoftwareMetadataHelper.computeSerFileBasename;

/**
 * Event listener for single mode processing that handles processing events,
 * image generation, and user interface updates during Sol'Ex video file processing.
 * This listener manages the visualization of processed images, histograms, spectral profiles,
 * and provides script execution capabilities through the ImageMath language.
 */
public class SingleModeProcessingEventListener implements ProcessingEventListener, ImageMathScriptExecutor, Broadcaster, Spectral3DVisualizationHelper.DataProvider, CloudModelFitDisplay {
    private static final Logger LOGGER = LoggerFactory.getLogger(SingleModeProcessingEventListener.class);
    static final String STATISTICS_PANEL_STYLE = "-fx-background-color: #f0f0f0; -fx-border-color: #cccccc; -fx-border-width: 1 0 0 0;";
    private static final double TAB_TEXT_WIDTH = 500;
    private static final String ITALIC_STYLE = "-fx-font-style: italic;";
    private static final String CLOUD_MODEL_HELP_ID = "cloud-model-help";
    static final String WARNING_STYLE = "-fx-text-fill: #856404; -fx-font-weight: bold;";
    private static final String[] RGB_COLORS = {"red", "green", "blue"};
    private static final String[] CHART_SERIES_PALETTE = {
            "#f3622d", "#fba71b", "#57b757", "#41a9c9", "#4258c9", "#9a42c8", "#c84164", "#888888"
    };
    private static final String COLOR_FRAME = "#9a42c8";
    private static final String COLOR_LINE = "#c84164";
    private static final int BINS = 256;

    private final Map<SuggestionEvent.SuggestionKind, String> suggestions = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<Double, ReconstructionView> imageViews;
    private final Map<Double, byte[]> solarImageBuffers = new ConcurrentHashMap<>();
    private final Set<Double> pendingViewCreation = ConcurrentHashMap.newKeySet();
    private final JSolExInterface owner;
    private final ProgressOperation rootOperation;
    private final String baseName;
    private final File serFile;
    private final Path outputDirectory;
    private final Map<String, ImageViewer> popupViews;
    private final AtomicInteger concurrentNotifications = new AtomicInteger();
    private final Tab profileTab;
    private final Tab statsTab;
    private final Tab analysisTab;
    private final Tab cloudModelTab;
    private final WeakHashMap<ImageWrapper, List<CachedHistogram>> cachedHistograms = new WeakHashMap<>();
    private final LocalDateTime processingDate;
    private float[][] averageImage;

    private ProcessParams params;
    private ProcessParams adjustedParams;
    private Header header;
    private PixelShiftRange pixelShiftRange;
    private DoubleUnaryOperator polynomial;
    private ScriptExecutionContext scriptExecutionContext;
    private ImageEmitter imageEmitter;
    private ImageMathScriptExecutor imageScriptExecutor;
    private final Map<String, Object> pendingVariables = new HashMap<>();
    private ImageHelpOverlay cloudModelHelpOverlay;
    private long sd;
    private final Map<PixelShift, ImageWrapper> shiftImages;
    private Ellipse mainEllipse;
    private ProgressOperation reconstructionProgress;

    private final AtomicInteger cropCount = new AtomicInteger();
    private final AtomicBoolean showCloudVelocityMap = new AtomicBoolean();
    private final AtomicInteger animCount = new AtomicInteger();
    private final Map<String, List<ImageWrapper>> scriptImagesByLabel = new HashMap<>();
    private final Map<String, List<Object>> scriptValuesByLabel = new HashMap<>();

    private static final long MIN_UI_UPDATE_INTERVAL_MS = 50;
    private final AtomicLong lastUIUpdateTime = new AtomicLong(0);

    private Supplier<Parent> profileViewFactory;
    private SpectralLineAnalysis.LineStatistics currentLineStatistics;
    private boolean absoluteSpectralValues;
    private boolean profileLegendExpanded = true;
    private Integer currentColumn;
    private Integer currentFrameNumber;
    private float[][] currentSpectrumFrameData;
    private AverageImageComputedEvent.AverageImage cachedAverageImagePayload;
    private TrimmingParameters cachedTrimmingParameters;
    private Button show3DButton;
    private Button showEvolutionButton;
    private Button showTomographyButton;
    private Button measureVelocityButton;
    private Button customMeasurementButton;
    private DifferentialRotationConfig differentialRotationConfig = DifferentialRotationConfig.defaultConfig();
    private List<File> additionalRotationScans = List.of();
    private final Spectral3DVisualizationHelper spectral3DHelper;

    /**
     * Creates a new single mode processing event listener.
     *
     * @param owner           the JSol'Ex interface that owns this listener
     * @param rootOperation   the root progress operation for tracking overall processing progress
     * @param baseName        the base name for generated files
     * @param serFile         the SER video file being processed, or null if processing other formats
     * @param outputDirectory the directory where processed images will be saved
     * @param params          the processing parameters
     * @param processingDate  the date and time when processing started
     * @param popupViews      map of image viewer popup windows
     */
    public SingleModeProcessingEventListener(JSolExInterface owner,
                                             ProgressOperation rootOperation,
                                             String baseName,
                                             File serFile,
                                             Path outputDirectory,
                                             ProcessParams params,
                                             LocalDateTime processingDate,
                                             Map<String, ImageViewer> popupViews) {
        this.owner = owner;
        this.rootOperation = rootOperation;
        this.baseName = baseName;
        this.serFile = serFile;
        this.outputDirectory = outputDirectory;
        this.params = params;
        this.statsTab = owner.getStatsTab();
        this.profileTab = owner.getProfileTab();
        this.analysisTab = owner.getAnalysisTab();
        this.cloudModelTab = owner.getCloudModelTab();
        this.popupViews = popupViews;
        this.shiftImages = new HashMap<>();
        this.processingDate = processingDate;
        this.spectral3DHelper = new Spectral3DVisualizationHelper(this);
        imageViews = new ConcurrentHashMap<>();
        sd = 0;
    }

    // DataProvider interface implementation
    @Override
    public JSolExInterface getOwner() {
        return owner;
    }

    @Override
    public File getSerFile() {
        return serFile;
    }

    @Override
    public Path getOutputDirectory() {
        return outputDirectory;
    }

    @Override
    public ProcessParams getParams() {
        return params;
    }

    @Override
    public ProcessParams getAdjustedParams() {
        return adjustedParams;
    }

    @Override
    public ProgressOperation getRootOperation() {
        return rootOperation;
    }

    @Override
    public Map<PixelShift, ImageWrapper> getShiftImages() {
        return shiftImages;
    }

    @Override
    public DoubleUnaryOperator getPolynomial() {
        return polynomial;
    }

    @Override
    public float[][] getAverageImage() {
        return averageImage;
    }

    @Override
    public Ellipse getMainEllipse() {
        return mainEllipse;
    }

    @Override
    public AverageImageComputedEvent.AverageImage getCachedAverageImagePayload() {
        return cachedAverageImagePayload;
    }

    @Override
    public TrimmingParameters getCachedTrimmingParameters() {
        return cachedTrimmingParameters;
    }

    @Override
    public PixelShiftRange getPixelShiftRange() {
        return pixelShiftRange;
    }

    @Override
    public RedshiftImagesProcessor createRedshiftProcessor() {
        return new RedshiftImagesProcessor(
                shiftImages,
                adjustedParams,
                serFile,
                outputDirectory,
                owner,
                this,
                imageEmitter,
                List.of(),
                polynomial,
                averageImage,
                rootOperation,
                createNamingStrategy(),
                0,
                computeSerFileBasename(serFile),
                mainEllipse
        );
    }

    @Override
    public void onOutputImageDimensionsDetermined(OutputImageDimensionsDeterminedEvent event) {
        LOGGER.info(message("dimensions.determined"), event.getLabel(), event.getWidth(), event.getHeight());
        event.getWidth();
        event.getHeight();
    }

    private ReconstructionView createImageViewOnFx(double pixelShift, byte[] buffer, int bufferWidth, int bufferHeight,
                                                   int spectrumWidth, int spectrumHeight) {
        var reconstructionView = owner.getImagesViewer().addImage(this,
                rootOperation,
                message("image.reconstruction"), baseName,
                GeneratedImageKind.RECONSTRUCTION, null, null, null, params, popupViews, new PixelShift(pixelShift),
                viewer -> new ReconstructionView(viewer.getImageView(), buffer, bufferWidth, bufferHeight),
                viewer -> {

                });
        var imageView = reconstructionView.getSolarView();
        imageView.setImage(new WritableImage(bufferWidth, bufferHeight));
        imageView.resetZoom();
        reconstructionView.getSpectrumView().setImage(new WritableImage(spectrumWidth, spectrumHeight));
        return reconstructionView;
    }

    public void onPartialReconstruction(PartialReconstructionEvent event) {
        var payload = event.getPayload();
        var y = payload.line();
        var totalLines = payload.totalLines();
        if (reconstructionProgress == null) {
            reconstructionProgress = rootOperation.createChild(message("reconstructing"));
        }
        // Use totalLines from the payload, not the height field which can be overwritten
        // by geometry correction events during reconstruction
        var progress = totalLines > 0 ? (y + 1d) / totalLines : 0;
        onProgress(ProgressEvent.of(reconstructionProgress.update(progress, message("reconstructing"))));

        if (!payload.display()) {
            return;
        }

        var pixelShift = payload.pixelShift();
        var line = payload.data();
        var lineWidth = line.length;
        var bufferHeight = totalLines;
        var rgb = solarImageBuffer(pixelShift, lineWidth, bufferHeight);

        // Update the current row in the BGRA buffer (alpha already 0xFF from initialization).
        for (var x = 0; x < lineWidth; x++) {
            var v = (int) Math.round(line[x]);
            var c = (byte) (v >> 8);
            var offset = 4 * (y * lineWidth + x);
            rgb[offset] = c;
            rgb[offset + 1] = c;
            rgb[offset + 2] = c;
        }

        var spectrum = payload.spectrum();
        var spectrumWidth = spectrum.width();
        var spectrumHeight = spectrum.height();
        var reconstructionView = imageViews.get(pixelShift);
        if (reconstructionView == null) {
            // View not ready yet — schedule async creation and skip this UI flush.
            // The rgb buffer is already up to date; the next periodic flush (or the
            // final flush in onReconstructionDone) will pick up everything.
            if (pendingViewCreation.add(pixelShift)) {
                FxUtils.runLater(() -> {
                    try {
                        // Another scheduled task may already have created the view; all
                        // creation happens here on the FX thread, so a containsKey check
                        // is enough to avoid two views for the same pixel shift.
                        if (!imageViews.containsKey(pixelShift)) {
                            imageViews.put(pixelShift, createImageViewOnFx(pixelShift, rgb, lineWidth, bufferHeight, spectrumWidth, spectrumHeight));
                        }
                    } finally {
                        pendingViewCreation.remove(pixelShift);
                    }
                });
            }
            return;
        }
        var imageView = reconstructionView.getSolarView();
        var image = (WritableImage) imageView.getImage();
        var pixelformat = PixelFormat.getByteBgraPreInstance();
        var spectrumImage = (WritableImage) reconstructionView.getSpectrumView().getImage();

        var currentTime = System.currentTimeMillis();
        var lastUpdate = lastUIUpdateTime.get();

        if (currentTime - lastUpdate >= MIN_UI_UPDATE_INTERVAL_MS) {
            if (lastUIUpdateTime.compareAndSet(lastUpdate, currentTime)) {
                var lock = reconstructionView.getLock();
                if (lock.tryAcquire()) {
                    Thread.startVirtualThread(() -> {
                        var spectrumBuffer = SpectrumImageConverter.convertSpectrumImage(spectrum);
                        FxUtils.runLater(() -> {
                            try {
                                imageView.resetZoom();
                                spectrumImage.getPixelWriter().setPixels(
                                        0, 0,
                                        spectrum.width(), spectrum.height(),
                                        pixelformat,
                                        spectrumBuffer,
                                        0,
                                        4 * spectrum.width()
                                );
                                image.getPixelWriter().setPixels(
                                        0, 0,
                                        lineWidth, y + 1,
                                        pixelformat,
                                        rgb,
                                        0,
                                        4 * lineWidth
                                );
                            } finally {
                                lock.release();
                            }
                        });
                    });
                }
            }
        }
    }

    private byte[] solarImageBuffer(Double pixelShift, int lineWidth, int bufferHeight) {
        var rgb = solarImageBuffers.get(pixelShift);
        if (rgb == null) {
            // benign race: a losing thread's buffer only contains the alpha fill and can be discarded
            var buf = new byte[4 * lineWidth * bufferHeight];
            for (int i = 3; i < buf.length; i += 4) {
                buf[i] = (byte) 0xFF;
            }
            var existing = solarImageBuffers.putIfAbsent(pixelShift, buf);
            rgb = existing != null ? existing : buf;
        }
        return rgb;
    }

    private void forceFinalUIUpdate(ReconstructionView reconstructionView) {
        var lock = reconstructionView.getLock();
        Thread.startVirtualThread(() -> {
            try {
                lock.acquire();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            FxUtils.runLater(() -> {
                try {
                    var solarView = reconstructionView.getSolarView();
                    var solarImage = (WritableImage) solarView.getImage();
                    if (solarImage == null) {
                        return;
                    }
                    var rgb = reconstructionView.getSolarImageData();
                    var bufferWidth = reconstructionView.getSolarImageWidth();
                    var bufferHeight = reconstructionView.getSolarImageHeight();
                    solarImage.getPixelWriter().setPixels(
                            0, 0,
                            bufferWidth, bufferHeight,
                            PixelFormat.getByteBgraPreInstance(),
                            rgb,
                            0,
                            4 * bufferWidth
                    );
                    // Stretch only once the complete reconstruction image has been
                    // written, otherwise it would normalize a partially-filled image.
                    stretchReconstructionView(solarView);
                } finally {
                    lock.release();
                }
            });
        });
    }

    @Override
    public void onReconstructionDone(ReconstructionDoneEvent e) {
        var serFileReader = e.getPayload().reader();
        var frameCount = serFileReader.header().frameCount();
        var converter = ImageUtils.createImageConverter(params.videoParams().colorMode(), params.geometryParams().isSpectrumVFlip());
        var pixelformat = PixelFormat.getByteBgraPreInstance();
        if (reconstructionProgress != null) {
            onProgress(ProgressEvent.of(reconstructionProgress.complete()));
        }
        reconstructionProgress = null;

        // Force final UI updates for all reconstruction views to ensure complete display.
        // Iterate the rgb buffers (populated synchronously) rather than imageViews, then
        // defer to the FX thread so any pending view-creation tasks have completed first.
        var pixelShifts = List.copyOf(solarImageBuffers.keySet());
        FxUtils.runLater(() -> pixelShifts.forEach(pixelShift -> {
            var view = imageViews.get(pixelShift);
            if (view != null) {
                forceFinalUIUpdate(view);
            }
        }));

        FxUtils.runLater(() -> pixelShifts.forEach(pixelShift -> {
            var view = imageViews.get(pixelShift);
            if (view == null) {
                return;
            }
            var solarViewOverlay = view.getSolarViewOverlay();
            var solarView = view.getSolarView();
            var lastMarkerPosition = new double[]{Double.NaN, Double.NaN};
            BiConsumer<Double, Double> drawMarkers = (imageX, frameNbObj) -> {
                var gso = solarViewOverlay.getGraphicsContext2D();
                var spectrumViewOverlay = view.getSpectrumViewOverlay();
                var gsp = spectrumViewOverlay.getGraphicsContext2D();
                gso.clearRect(0, 0, solarViewOverlay.getWidth(), solarViewOverlay.getHeight());
                gsp.clearRect(0, 0, spectrumViewOverlay.getWidth(), spectrumViewOverlay.getHeight());
                double frameNb = frameNbObj;
                if (frameNb < 0 || frameNb >= frameCount) {
                    return;
                }
                var zoom = solarView.getZoom();
                var yOffset = view.getOffsetY();
                var xOffset = view.getOffsetX();
                var screenX = imageX * zoom - xOffset;
                var screenY = frameNb * zoom - yOffset;
                var xIndex = (int) Math.round(imageX);
                gso.setFill(Color.RED);
                gso.fillRect(0, screenY, solarViewOverlay.getWidth(), 1);
                gso.fillRect(screenX, 0, 1, solarViewOverlay.getHeight());
                gso.fillText(xIndex + "," + (int) Math.round(frameNb), screenX + 20, screenY + 20);
                gso.setFill(Color.GREEN);
                gso.setFont(Font.font(gso.getFont().getFamily(), FontWeight.BOLD, 24));
                gso.fillText(String.format(Locale.US, "Frame %.0f", frameNb), 10, 30);
                if (polynomial != null) {
                    var spectrumY = (polynomial.applyAsDouble(imageX) + pixelShift) * zoom;
                    gsp.setFill(Color.RED);
                    var cw = Math.max(4, 4 * zoom);
                    gsp.fillRect(screenX - cw, spectrumY, 2 * cw, 1);
                    gsp.fillRect(screenX, spectrumY - cw, 1, 2 * cw);
                }
            };
            Runnable redrawMarkers = () -> {
                if (!Double.isNaN(lastMarkerPosition[0])) {
                    drawMarkers.accept(lastMarkerPosition[0], lastMarkerPosition[1]);
                }
            };
            solarView.getImageView().layoutBoundsProperty().addListener((obs, old, bounds) -> redrawMarkers.run());
            solarView.getScrollPane().hvalueProperty().addListener((obs, old, value) -> redrawMarkers.run());
            solarView.getScrollPane().vvalueProperty().addListener((obs, old, value) -> redrawMarkers.run());
            BiConsumer<Double, Double> triggerAt = (imageX, frameNbObj) -> {
                lastMarkerPosition[0] = imageX;
                lastMarkerPosition[1] = frameNbObj;
                drawMarkers.accept(imageX, frameNbObj);
                double frameNb = frameNbObj;
                if (frameNb < 0 || frameNb >= frameCount) {
                    return;
                }
                var xIndex = (int) Math.round(imageX);
                try (var reader = serFileReader.reopen()) {
                    reader.seekFrame((int) frameNb);
                    var currentFrame = reader.currentFrame().data();
                    var geometry = reader.header().geometry();
                    var buffer = converter.createBuffer(geometry);
                    converter.convert((int) frameNb, currentFrame, geometry, buffer);
                    var spectrum = new Image(geometry.width(), geometry.height(), buffer);
                    var imageBytes = SpectrumImageConverter.convertSpectrumImage(spectrum);
                    view.setSpectrumImage(spectrum);
                    FxUtils.runLater(() -> {
                        var pixelWriter = ((WritableImage) view.getSpectrumView().getImage()).getPixelWriter();
                        pixelWriter.setPixels(0, 0, geometry.width(), geometry.height(), pixelformat, imageBytes, 0, 4 * geometry.width());
                    });
                    if (polynomial != null) {
                        currentColumn = xIndex;
                        currentFrameNumber = (int) frameNb;
                        currentSpectrumFrameData = spectrum.data();
                        if (profileViewFactory != null) {
                            FxUtils.runLater(() -> enableTab(profileTab, profileViewFactory.get()));
                        }
                    }
                } catch (Exception ex) {
                    throw new ProcessingException(ex);
                }
                var spectral4DViewer = spectral3DHelper.getSpectral4DViewer();
                LOGGER.info("Checking 4D viewer sync: spectral4DViewer={}", spectral4DViewer);
                if (spectral4DViewer != null) {
                    var clickedFrame = (int) Math.round(frameNb);
                    var clickedSlit = xIndex;
                    double clickedPixelShift = pixelShift;
                    LOGGER.info("Calling setPositionFromClick({}, {}, {})", clickedFrame, clickedSlit, clickedPixelShift);
                    FxUtils.runLater(() -> {
                        spectral4DViewer.setPositionFromClick(clickedFrame, clickedSlit, clickedPixelShift);
                        spectral4DViewer.bringToFront();
                    });
                }
            };
            solarView.setOnMouseClicked(evt -> {
                if (evt.getButton() != MouseButton.PRIMARY) {
                    return;
                }
                var zoom = solarView.getZoom();
                var imageX = (evt.getX() + view.getOffsetX()) / zoom;
                var frameNb = (evt.getY() + view.getOffsetY()) / zoom;
                solarView.requestFocus();
                triggerAt.accept(imageX, frameNb);
            });
            solarView.setFocusTraversable(true);
            solarView.addEventHandler(KeyEvent.KEY_PRESSED, evt -> {
                var code = evt.getCode();
                if (code != KeyCode.UP && code != KeyCode.DOWN && code != KeyCode.LEFT && code != KeyCode.RIGHT) {
                    return;
                }
                var step = evt.isShiftDown() ? 10 : 1;
                var x = Double.isNaN(lastMarkerPosition[0]) ? 0 : Math.round(lastMarkerPosition[0]);
                var y = Double.isNaN(lastMarkerPosition[1]) ? 0 : Math.round(lastMarkerPosition[1]);
                switch (code) {
                    case UP -> y -= step;
                    case DOWN -> y += step;
                    case LEFT -> x -= step;
                    case RIGHT -> x += step;
                    default -> {
                        return;
                    }
                }
                var image = solarView.getImage();
                var maxX = image != null ? (long) image.getWidth() - 1 : 0;
                x = Math.max(0, Math.min(maxX, x));
                y = Math.max(0, Math.min(frameCount - 1L, y));
                evt.consume();
                scrollToCenter(solarView, x, y);
                triggerAt.accept((double) x, (double) y);
            });
            var goToItem = new MenuItem(message("recon.goto"));
            goToItem.setOnAction(ev -> showGoToDialog(solarView, frameCount, triggerAt));
            solarView.getCtxMenu().getItems().add(goToItem);
        }));
    }

    private void showGoToDialog(ZoomableImageView solarView, int frameCount, BiConsumer<Double, Double> triggerAt) {
        var dialog = AlertFactory.<int[]>dialog();
        dialog.setTitle(message("recon.goto.title"));
        dialog.initOwner(solarView.getScene().getWindow());
        var okType = ButtonType.OK;
        dialog.getDialogPane().getButtonTypes().addAll(okType, ButtonType.CANCEL);

        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        var image = solarView.getImage();
        var imageWidth = image != null ? (int) image.getWidth() : 0;

        var xField = new TextField();
        xField.setPromptText("0 - " + Math.max(0, imageWidth - 1));
        var yField = new TextField();
        yField.setPromptText("0 - " + Math.max(0, frameCount - 1));

        grid.add(new Label(message("recon.goto.x")), 0, 0);
        grid.add(xField, 1, 0);
        grid.add(new Label(message("recon.goto.y")), 0, 1);
        grid.add(yField, 1, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.setOnShown(ev -> FxUtils.runLater(xField::requestFocus));

        dialog.setResultConverter(bt -> bt == okType ? new int[]{0} : null);

        var result = dialog.showAndWait();
        if (result.isEmpty()) {
            return;
        }
        try {
            var x = Integer.parseInt(xField.getText().trim());
            var y = Integer.parseInt(yField.getText().trim());
            scrollToCenter(solarView, x, y);
            FxUtils.runLater(() -> triggerAt.accept((double) x, (double) y));
        } catch (NumberFormatException ex) {
            var alert = AlertFactory.of(Alert.AlertType.WARNING, message("recon.goto.invalid"));
            alert.initOwner(solarView.getScene().getWindow());
            alert.showAndWait();
        }
    }

    private static void scrollToCenter(ZoomableImageView solarView, double imageX, double imageY) {
        var image = solarView.getImage();
        if (image == null) {
            return;
        }
        var zoom = solarView.getZoom();
        var scrollPane = solarView.getScrollPane();
        var content = (Region) scrollPane.getContent();
        var viewportBounds = scrollPane.getViewportBounds();
        var viewportWidth = viewportBounds.getWidth();
        var viewportHeight = viewportBounds.getHeight();
        var contentWidth = content.getWidth();
        var contentHeight = content.getHeight();
        if (contentWidth > viewportWidth) {
            var targetX = imageX * zoom - viewportWidth / 2;
            scrollPane.setHvalue(Math.max(0, Math.min(1, targetX / (contentWidth - viewportWidth))));
        }
        if (contentHeight > viewportHeight) {
            var targetY = imageY * zoom - viewportHeight / 2;
            scrollPane.setVvalue(Math.max(0, Math.min(1, targetY / (contentHeight - viewportHeight))));
        }
    }

    private void stretchReconstructionView(ZoomableImageView solarView) {
        var image = (WritableImage) solarView.getImage();
        var pixelReader = image.getPixelReader();
        // Use the image's own dimensions: the width/height fields are mutated
        // during processing and may not match the size this WritableImage was
        // created with, which would read past the end of its pixel buffer.
        var imageWidth = (int) image.getWidth();
        var imageHeight = (int) image.getHeight();
        BackgroundOperations.async(() -> {
            try {
                var pixels = new int[imageWidth * imageHeight];
                pixelReader.getPixels(0, 0, imageWidth, imageHeight, WritablePixelFormat.getIntArgbInstance(), pixels, 0, imageWidth);

                // find max value
                var max = 0;
                for (var pixel : pixels) {
                    var v = pixel & 0xFF;
                    if (v > max) {
                        max = v;
                    }
                }

                if (max > 0) {
                    for (var i = 0; i < pixels.length; i++) {
                        var v = (255 * (pixels[i] & 0xFF)) / max;
                        pixels[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
                    }
                }

                FxUtils.runLater(() -> image.getPixelWriter().setPixels(0, 0, imageWidth, imageHeight, WritablePixelFormat.getIntArgbInstance(), pixels, 0, imageWidth));
            } catch (IndexOutOfBoundsException e) {
            }
        });
    }


    @Override
    public void onImageGenerated(ImageGeneratedEvent event) {
        var payload = event.getPayload();
        var title = payload.displayTitle() != null ? payload.displayTitle() : payload.title();
        var generatedImageKind = payload.kind();
        var imageWrapper = payload.image();
        var pixelShift = imageWrapper.findMetadata(PixelShift.class);
        var runNumber = owner.currentScriptRunNumber();
        var runStartTime = owner.currentScriptRunStartTime();
        FxUtils.runLater(() -> {
            var addedImageViewer = owner.getImagesViewer().addImage(this,
                    rootOperation,
                    title,
                    baseName,
                    generatedImageKind,
                    payload.description(),
                    imageWrapper,
                    payload.path().toAbsolutePath().toFile(),
                    adjustedParams != null ? adjustedParams : params,
                    popupViews,
                    pixelShift.orElse(null),
                    runNumber,
                    runStartTime,
                    viewer -> viewer,
                    viewer -> viewer.setOnStretchedImageUpdate(stretchedImage -> {
                        BackgroundOperations.async(() -> {
                            var histogram = showHistogram(stretchedImage);
                            FxUtils.runLater(() -> enableTab(statsTab, histogram));
                        });
                    }));
            if (imageWrapper.findMetadata(CloudMap.class).filter(CloudMap.MASS_FLUX_VELOCITY::equals).isPresent() && showCloudVelocityMap.compareAndSet(true, false)) {
                owner.getImagesViewer().show(addedImageViewer);
            }
            var pixelShiftRange = imageWrapper.findMetadata(PixelShiftRange.class).orElse(new PixelShiftRange(-15, 15, .25));
            var imageWidth = imageWrapper.width();
            var imageHeight = imageWrapper.height();
            var imagePath = event.getPayload().path();
            addedImageViewer.getImageView().setRectangleSelectionListener(new RectangleSelectionListener() {
                @Override
                public boolean supports(ActionKind kind) {
                    if (kind.isCrop()) {
                        if (kind == ActionKind.IMAGEMATH_CROP) {
                            return addedImageViewer.getImage().findMetadata(ReferenceCoords.class).isPresent();
                        }
                        return true;
                    }
                    if (kind == ActionKind.EXTRACT_SER_FRAMES) {
                        // Only available if we have reference coordinates and a SER file
                        return addedImageViewer.getImage().findMetadata(ReferenceCoords.class).isPresent() && serFile != null;
                    }
                    return adjustedParams != null && imageEmitter != null;
                }

                @Override
                public void onSelectRegion(ActionKind kind, int x, int y, int width, int height) {
                    BackgroundOperations.async(() -> {
                        var stretchedImage = kind == ActionKind.CROP
                                ? addedImageViewer.getStretchedImageWithOverlays()
                                : addedImageViewer.getStretchedImage();
                        stretchedImage.findMetadata(ReferenceCoords.class).ifPresentOrElse(coord -> {
                            var cx = x + width / 2d;
                            var cy = y + height / 2d;
                            var orig = coord.determineOriginalCoordinates(new Point2D(cx, cy), ReferenceCoords.GEO_CORRECTION);
                            var xx = Math.max(0, (int) orig.x() - width / 2);
                            var yy = Math.max(0, (int) orig.y() - height / 2);
                            if (kind == ActionKind.IMAGEMATH_CROP) {
                                LOGGER.info(JSolEx.message("info.script.crop"), xx, yy, width, height);
                            } else if (kind == ActionKind.CROP) {
                                performCropping(stretchedImage, x, y, width, height);
                            } else if (kind == ActionKind.CREATE_ANIM_OR_PANEL) {
                                createAnimationOrPanel(xx, yy, width, height);
                            } else if (kind == ActionKind.EXTRACT_SER_FRAMES) {
                                extractSerFramesToMp4(x, y, width, height, coord);
                            }
                        }, () -> {
                            if (kind == ActionKind.CROP) {
                                performCropping(stretchedImage, x, y, width, height);
                            }
                        });
                    });
                }

                private void createAnimationOrPanel(int x, int y, int width, int height) {
                    var redshiftProcessor = new RedshiftImagesProcessor(
                            shiftImages,
                            adjustedParams,
                            serFile,
                            outputDirectory,
                            owner,
                            SingleModeProcessingEventListener.this,
                            imageEmitter,
                            List.of(),
                            polynomial,
                            averageImage,
                            rootOperation,
                            createNamingStrategy(),
                            0,
                            computeSerFileBasename(serFile),
                            mainEllipse
                    );
                    FxUtils.runLater(() -> {
                        var fxmlLoader = I18N.fxmlLoader(JSolEx.class, "custom-anim-panel");
                        Parent node;
                        try {
                            node = fxmlLoader.load();
                        } catch (IOException e) {
                            throw new ProcessingException(e);
                        }
                        var controller = fxmlLoader.<CustomAnimationCreator>getController();
                        var stage = newModalStage(owner.getMainStage(), node);
                        controller.setup(stage, adjustedParams, pixelShiftRange, imageWidth, imageHeight, x, y, width, height, redshiftProcessor, animCount.getAndIncrement());
                        stage.setTitle(I18N.string(JSolEx.class, "custom-anim-panel", "frame.title"));
                        stage.showAndWait();
                    });
                }

                private void performCropping(ImageWrapper stretchedImage, int x, int y, int width, int height) {
                    BackgroundOperations.async(() -> {
                        var crop = new Crop(Map.of(), SingleModeProcessingEventListener.this);
                        var cropped = crop.crop(Map.of("img", stretchedImage, "left", x, "top", y, "width", width, "height", height));
                        if (cropped instanceof ImageWrapper croppedImage) {
                            var id = cropCount.getAndIncrement();
                            var imageName = "cropped-" + id;
                            var title = String.format(message("cropped.image"), id);
                            var path = adjustedParams != null
                                    ? outputDirectory.resolve(createNamingStrategy().render(0, null, Constants.TYPE_CUSTOM, imageName, computeSerFileBasename(serFile), croppedImage))
                                    : imagePath.getParent().resolve("cropped-" + id);
                            broadcast(new ImageGeneratedEvent(
                                    new GeneratedImage(
                                            GeneratedImageKind.CROPPED,
                                            title,
                                            path,
                                            croppedImage,
                                            null
                                    )
                            ));
                        }
                    });
                }

                private void extractSerFramesToMp4(int x, int y, int width, int height, ReferenceCoords coord) {
                    BackgroundOperations.async(() -> {
                        try {
                            var topLeft = coord.determineOriginalCoordinates(new Point2D(x, y), ReferenceCoords.NO_LIMIT);
                            var bottomRight = coord.determineOriginalCoordinates(new Point2D(x + width, y + height), ReferenceCoords.NO_LIMIT);

                            try (var serReader = SerFileReader.of(serFile)) {
                                var header = serReader.header();
                                var originalWidth = header.geometry().width();
                                var originalHeight = header.geometry().height();

                                var totalFrames = header.frameCount();
                                var minY = Math.min(topLeft.y(), bottomRight.y());
                                var maxY = Math.max(topLeft.y(), bottomRight.y());
                                var minX = Math.min(topLeft.x(), bottomRight.x());
                                var maxX = Math.max(topLeft.x(), bottomRight.x());

                                var startFrame = Math.max(0, (int) Math.round(minY));
                                var endFrame = Math.min(totalFrames - 1, (int) Math.round(maxY));
                                var frameCount = Math.max(1, endFrame - startFrame + 1);
                                var cropLeft = Math.max(0, (int) Math.round(minX));
                                var cropRight = Math.min(originalWidth - 1, (int) Math.round(maxX));

                                if (cropLeft > cropRight) {
                                    var temp = cropLeft;
                                    cropLeft = cropRight;
                                    cropRight = temp;
                                }

                                var cropWidth = Math.max(1, cropRight - cropLeft + 1);

                                // Validate bounds
                                if (startFrame >= totalFrames || endFrame < 0 || frameCount <= 0) {
                                    LOGGER.error(JSolEx.message("error.invalid.frame.bounds"), startFrame, endFrame, totalFrames, frameCount);
                                    throw new IllegalArgumentException(common("ser.extract.invalid.frame.bounds"));
                                }
                                if (cropLeft >= originalWidth || cropRight < 0 || cropWidth <= 0) {
                                    LOGGER.error(JSolEx.message("error.invalid.crop.bounds"), cropLeft, cropRight, originalWidth, cropWidth);
                                    throw new IllegalArgumentException(common("ser.extract.invalid.crop.bounds"));
                                }

                                // Create a list to hold the extracted frames
                                var frames = new ArrayList<ImageWrapper>();
                                var totalFramesToExtract = endFrame - startFrame + 1;
                                var extractionOp = rootOperation.createChild(common("progress.extracting.frames"));

                                // Extract frames from the selected frame range with width-only cropping (preserve full height)
                                for (var frameIndex = startFrame; frameIndex <= endFrame; frameIndex++) {
                                    serReader.seekFrame(frameIndex);
                                    var frame = serReader.currentFrame();

                                    // Convert frame data to ImageWrapper
                                    var converter = ImageUtils.createImageConverter(header.geometry().colorMode());
                                    var buffer = converter.createBuffer(header.geometry());
                                    converter.convert(frameIndex, frame.data(), header.geometry(), buffer);
                                    var frameImage = new ImageWrapper32(header.geometry().width(), originalHeight, buffer, Map.of());

                                    // Crop the frame: width-only cropping, preserve full height
                                    var cropFunction = new Crop(Map.of(), SingleModeProcessingEventListener.this);
                                    var croppedFrame = (ImageWrapper) cropFunction.crop(Map.of(
                                            "img", frameImage,
                                            "left", cropLeft,
                                            "top", 0,  // Start from top (preserve full height)
                                            "width", cropWidth,
                                            "height", originalHeight  // Use full height
                                    ));

                                    frames.add(croppedFrame);

                                    // Update progress every 10 frames
                                    if ((frameIndex - startFrame) % 10 == 0) {
                                        var currentFrame = frameIndex - startFrame + 1;
                                        var progressText = common("progress.extracting.frame")
                                                .replace("{0}", Integer.toString(currentFrame))
                                                .replace("{1}", Integer.toString(totalFramesToExtract));
                                        broadcast(extractionOp.update(currentFrame / (double) totalFramesToExtract, progressText));
                                    }
                                }
                                broadcast(extractionOp.complete());

                                if (frames.isEmpty()) {
                                    throw new IllegalStateException(common("ser.extract.no.frames"));
                                }

                                var animate = new Animate(Map.of(AnimationFormat.class, Configuration.getInstance().getAnimationFormats()), SingleModeProcessingEventListener.this);
                                Object animationResult;
                                try {
                                    animationResult = animate.createAnimation(Map.of("images", frames, "delay", 25));
                                } catch (Exception e) {
                                    throw new RuntimeException(common("ser.extract.animation.failed")
                                            .replace("{0}", String.valueOf(e.getMessage())), e);
                                }
                                if (animationResult instanceof FileOutputResult fileOutput) {
                                    var baseFilename = createNamingStrategy().render(0, null, Constants.TYPE_CUSTOM,
                                            "ser-extract-" + System.currentTimeMillis(),
                                            computeSerFileBasename(serFile), null);

                                    var filesToMove = fileOutput.allFiles();
                                    var displayFile = fileOutput.displayFile();
                                    Path displayOutputPath = null;

                                    for (var sourceFile : filesToMove) {
                                        var extension = sourceFile.getFileName().toString().substring(sourceFile.getFileName().toString().lastIndexOf('.'));
                                        var outputPath = outputDirectory.resolve(baseFilename + extension);
                                        Files.createDirectories(outputPath.getParent());
                                        Files.move(sourceFile, outputPath, StandardCopyOption.REPLACE_EXISTING);

                                        if (sourceFile.equals(displayFile)) {
                                            displayOutputPath = outputPath;
                                        }
                                    }

                                    if (displayOutputPath != null) {
                                        broadcast(FileGeneratedEvent.of(GeneratedImageKind.IMAGE_MATH,
                                                common("ser.extract.output.title"), displayOutputPath));
                                    }
                                } else {
                                    var resultType = animationResult != null ? animationResult.getClass().getName() : "null";
                                    throw new RuntimeException(common("ser.extract.unexpected.result")
                                            .replace("{0}", resultType));
                                }
                            }

                        } catch (Exception e) {
                            broadcast(new NotificationEvent(new Notification(
                                    Notification.AlertType.ERROR,
                                    common("ser.extract.notification.title"),
                                    common("ser.extract.notification.header"),
                                    common("ser.extract.notification.message")
                                            .replace("{0}", String.valueOf(e.getMessage()))
                            )));
                        }
                    });
                }
            });
            var imageViewer = popupViews.get(title);
            if (imageViewer != null) {
                imageViewer.setImage(baseName, adjustedParams != null ? adjustedParams : params, imageWrapper, payload.path());
            }
        });
    }

    private void generateRotationProfileChart(DifferentialRotationMeasurement.Scan currentScan, List<File> additionalSerFiles) {
        var currentParams = currentScan.averageImage().adjustedParams();
        var baseParams = params;
        var popup = ProgressPopup.show(message("doppler.rotation.profile"), message("doppler.computing.rotation.profile"));
        var progressBar = popup.progressBar();
        var progressLabel = popup.label();

        var config = differentialRotationConfig;
        var serFiles = new ArrayList<File>();
        serFiles.add(currentScan.serFile());
        serFiles.addAll(additionalSerFiles);
        Thread.startVirtualThread(() -> {
            var scans = new ArrayList<List<double[]>>();
            var ignoredScans = new ArrayList<String>();
            var orientationIssue = false;
            for (int i = 0; i < serFiles.size(); i++) {
                var index = i;
                var serFile = serFiles.get(i);
                if (serFiles.size() > 1) {
                    FxUtils.runLater(() -> {
                        progressLabel.setText(String.format(message("doppler.computing.rotation.profile.scan"), index + 1, serFiles.size(), serFile.getName()));
                        progressBar.setProgress((double) index / serFiles.size());
                    });
                }
                var scan = i == 0 ? Optional.of(currentScan) : DifferentialRotationMeasurement.processScan(serFile, baseParams, outputDirectory, rootOperation, this::onEllipseFittingRequest);
                var points = scan.map(s -> DifferentialRotationMeasurement.measure(s, config,
                                progress -> FxUtils.runLater(() -> progressBar.setProgress((index + progress) / serFiles.size()))))
                        .orElse(List.of());
                if (scan.isPresent() && !points.isEmpty()) {
                    logScanRotationProfile(scan.get(), points, config);
                }
                if (points.isEmpty()) {
                    ignoredScans.add(serFile.getName());
                } else if (DifferentialRotationMeasurement.computeRetainedRotationFraction(points) < ROTATION_PROFILE_MIN_RETAINED_FRACTION) {
                    orientationIssue = true;
                    ignoredScans.add(serFile.getName());
                } else {
                    scans.add(points);
                }
            }
            var singleScanOrientationIssue = serFiles.size() == 1 && orientationIssue;
            FxUtils.runLater(() -> {
                popup.stage().close();
                if (singleScanOrientationIssue) {
                    AlertFactory.of(Alert.AlertType.WARNING, message("doppler.rotation.scan.orientation")).showAndWait();
                } else if (serFiles.size() > 1 && !ignoredScans.isEmpty()) {
                    AlertFactory.of(Alert.AlertType.WARNING, String.format(message("doppler.rotation.scans.ignored"), String.join(", ", ignoredScans))).showAndWait();
                }
                if (!scans.isEmpty()) {
                    showRotationProfileChart(scans, currentParams, config);
                }
            });
        });
    }

    private static void logScanRotationProfile(DifferentialRotationMeasurement.Scan scan, List<double[]> points, DifferentialRotationConfig config) {
        var coeffs = DifferentialRotationMeasurement.fit(List.of(points), config);
        var solarParams = scan.solarParameters();
        LOGGER.info(String.format(Locale.US, "Rotation profile of %s (%s): P = %.2f°, B0 = %.2f°, retained fraction = %.3f, A = %.3f ± %.3f, B = %.3f ± %.3f, C = %.3f ± %.3f",
                scan.serFile().getName(),
                scan.averageImage().adjustedParams().observationDetails().date(),
                Math.toDegrees(solarParams.p()),
                Math.toDegrees(solarParams.b0()),
                DifferentialRotationMeasurement.computeRetainedRotationFraction(points),
                coeffs.a(), coeffs.aError(), coeffs.b(), coeffs.bError(), coeffs.c(), coeffs.cError()));
    }

    private void showRotationProfileChart(List<List<double[]>> scans, ProcessParams processParams, DifferentialRotationConfig config) {
        var chartTitle = scans.size() > 1
                ? buildRotationProfileTitle(processParams) + " - " + String.format(message("doppler.rotation.scans.combined"), scans.size())
                : buildRotationProfileTitle(processParams);
        var fittedCoeffs = DifferentialRotationMeasurement.fit(scans, config);
        var velocityData = DifferentialRotationMeasurement.combineCorrected(scans, fittedCoeffs);
        var velocityChart = createSingleRotationChart(velocityData, false, fittedCoeffs);
        var angularChart = createSingleRotationChart(velocityData, true, fittedCoeffs);
        var layout = createDualRotationLayout(chartTitle, velocityChart, angularChart, fittedCoeffs);

        // Register save/export actions
        Consumer<? super PrintWriter> csvWriter = writer -> {
            writer.println("latitude;tangential_velocity;mad_tangential;theoretical_tangential;fit_tangential;measured_omega;mad_omega;theoretical_omega;fit_omega");
            for (var point : velocityData) {
                var latDeg = point[0];
                var vEq = point[1];
                var madEq = point[2];
                var cosLat = Math.cos(Math.toRadians(latDeg));
                var theoreticalVEq = snodgrassVelocity(latDeg);
                writer.printf(Locale.US, "%.2f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f;%.4f%n",
                        latDeg, vEq * cosLat, madEq * cosLat, theoreticalVEq * cosLat, fittedCoeffs.tangentialVelocity(latDeg),
                        velocityToAngularVelocity(vEq), velocityToAngularVelocity(madEq),
                        snodgrassAngularVelocity(latDeg), fittedCoeffs.angularVelocity(latDeg));
            }
            // Add fitted coefficients as a comment at the end
            writer.printf(Locale.US, "%n# Fitted coefficients: A=%.4f+-%.4f, B=%.4f+-%.4f, C=%.4f+-%.4f%n",
                    fittedCoeffs.a(), fittedCoeffs.aError(), fittedCoeffs.b(), fittedCoeffs.bError(), fittedCoeffs.c(), fittedCoeffs.cError());
            writer.printf(Locale.US, "# Snodgrass & Ulrich (1990): A=%.4f, B=%.4f, C=%.4f%n", SNODGRASS_A, SNODGRASS_B, SNODGRASS_C);
        };
        Supplier<VBox> dualLayoutFactory = () -> {
            var vc = createSingleRotationChart(velocityData, false, fittedCoeffs);
            var ac = createSingleRotationChart(velocityData, true, fittedCoeffs);
            return createDualRotationLayout(chartTitle, vc, ac, fittedCoeffs);
        };
        registerSaveChartAction(new GraphData.DifferentialVelocityData(
                velocityChart, dualLayoutFactory, csvWriter));
        registerSaveChartAction(new GraphData.DifferentialVelocityData(
                angularChart, dualLayoutFactory, csvWriter));

        // Display in a new window
        var stage = new Stage();
        stage.setTitle(message("doppler.rotation.profile"));
        var scene = JSolEx.newScene(layout, 1400, 580);
        stage.setScene(scene);
        stage.setOnShown(e -> FxUtils.runLater(() -> {
            addErrorBarsToChart(velocityChart, velocityData, false);
            addErrorBarsToChart(angularChart, velocityData, true);
        }));
        stage.show();
    }

    private static String buildRotationProfileTitle(ProcessParams processParams) {
        var sb = new StringBuilder();
        var ray = processParams.spectrumParams().ray();
        sb.append(ray.label());
        if (ray.wavelength().angstroms() > 0) {
            sb.append(String.format(Locale.US, " - %.2f\u212B", ray.wavelength().angstroms()));
        }
        var obs = processParams.observationDetails();
        if (obs.date() != null) {
            var utcDate = obs.date().withZoneSameInstant(java.time.ZoneOffset.UTC);
            sb.append(" - ").append(utcDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'")));
        }
        if (obs.instrument() != null && obs.instrument().label() != null && !obs.instrument().label().isBlank()) {
            sb.append(" - ").append(obs.instrument().label());
        }
        if (obs.observer() != null && !obs.observer().isBlank()) {
            sb.append(" - ").append(obs.observer());
        }
        return sb.toString();
    }

    private static VBox createDualRotationLayout(String title, LineChart<Number, Number> velocityChart, LineChart<Number, Number> angularChart, DifferentialRotationMeasurement.DifferentialRotationCoefficients fittedCoeffs) {
        var titleLabel = new Label(title);
        titleLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        titleLabel.setAlignment(Pos.CENTER);

        // Display fitted coefficients compared to reference (Snodgrass & Ulrich 1990)
        var coeffsLabel = new Label(String.format(Locale.US,
                common("rotation.profile.coefficients"),
                fittedCoeffs.a(), fittedCoeffs.aError(), fittedCoeffs.b(), fittedCoeffs.bError(), fittedCoeffs.c(), fittedCoeffs.cError(),
                SNODGRASS_A, SNODGRASS_B, SNODGRASS_C));
        coeffsLabel.setStyle("-fx-font-size: 12px; -fx-font-family: monospace;");
        coeffsLabel.setMaxWidth(Double.MAX_VALUE);
        coeffsLabel.setAlignment(Pos.CENTER);
        coeffsLabel.setTextAlignment(TextAlignment.CENTER);

        var hbox = new HBox(10, velocityChart, angularChart);
        HBox.setHgrow(velocityChart, Priority.ALWAYS);
        HBox.setHgrow(angularChart, Priority.ALWAYS);
        var vbox = new VBox(5, titleLabel, coeffsLabel, hbox);
        VBox.setVgrow(hbox, Priority.ALWAYS);
        return vbox;
    }

    private record ErrorBarParts(Line stem, Line topCap, Line bottomCap, double mad) {
    }

    private static void addErrorBarsToChart(LineChart<Number, Number> chart, List<double[]> velocityData, boolean angularVelocity) {
        var yAxis = (NumberAxis) chart.getYAxis();
        var measuredSeries = chart.getData().getFirst();
        var dataList = measuredSeries.getData();
        javafx.scene.Group plotArea = null;
        for (var dataItem : dataList) {
            if (dataItem.getNode() != null && dataItem.getNode().getParent() instanceof javafx.scene.Group g) {
                plotArea = g;
                break;
            }
        }
        if (plotArea == null) {
            return;
        }
        var capWidth = 4.0;
        var allParts = new ArrayList<ErrorBarParts>();
        var newChildren = new ArrayList<Node>();
        for (int i = 0; i < dataList.size(); i++) {
            var dataItem = dataList.get(i);
            var node = dataItem.getNode();
            if (node == null || i >= velocityData.size()) {
                continue;
            }
            var mad = velocityData.get(i)[2];
            if (angularVelocity) {
                mad = velocityToAngularVelocity(mad);
            } else {
                mad = mad * Math.cos(Math.toRadians(velocityData.get(i)[0]));
            }
            if (mad <= 0) {
                continue;
            }
            var stem = new Line();
            stem.setStroke(Color.rgb(40, 40, 40, 0.6));
            stem.setStrokeWidth(1.5);
            var topCap = new Line();
            topCap.setStroke(Color.rgb(40, 40, 40, 0.6));
            topCap.setStrokeWidth(1.5);
            var bottomCap = new Line();
            bottomCap.setStroke(Color.rgb(40, 40, 40, 0.6));
            bottomCap.setStrokeWidth(1.5);
            allParts.add(new ErrorBarParts(stem, topCap, bottomCap, mad));
            var errorBarGroup = new javafx.scene.Group(stem, topCap, bottomCap);
            errorBarGroup.setMouseTransparent(true);
            var nodeW = node.getBoundsInLocal().getWidth();
            var nodeH = node.getBoundsInLocal().getHeight();
            errorBarGroup.layoutXProperty().bind(node.layoutXProperty().add(nodeW / 2));
            errorBarGroup.layoutYProperty().bind(node.layoutYProperty().add(nodeH / 2));
            newChildren.add(errorBarGroup);
        }
        plotArea.getChildren().addAll(newChildren);
        Runnable updateHeights = () -> {
            var scale = Math.abs(yAxis.getScale());
            if (scale == 0) {
                return;
            }
            for (var parts : allParts) {
                var h = parts.mad() * scale;
                parts.stem().setStartY(-h);
                parts.stem().setEndY(h);
                parts.topCap().setStartX(-capWidth);
                parts.topCap().setEndX(capWidth);
                parts.topCap().setStartY(-h);
                parts.topCap().setEndY(-h);
                parts.bottomCap().setStartX(-capWidth);
                parts.bottomCap().setEndX(capWidth);
                parts.bottomCap().setStartY(h);
                parts.bottomCap().setEndY(h);
            }
        };
        updateHeights.run();
        yAxis.scaleProperty().addListener((obs, oldVal, newVal) -> updateHeights.run());
    }

    private LineChart<Number, Number> createSingleRotationChart(List<double[]> velocityData, boolean angularVelocity, DifferentialRotationMeasurement.DifferentialRotationCoefficients fittedCoeffs) {
        var xAxis = new NumberAxis();
        var yAxis = new NumberAxis();
        xAxis.setLabel(message("doppler.latitude"));
        yAxis.setLabel(angularVelocity ? message("doppler.angular.velocity") : message("doppler.tangential.velocity"));

        var lineChart = new LineChart<>(xAxis, yAxis);
        lineChart.setCreateSymbols(true);
        lineChart.setLegendVisible(true);

        var measuredSeries = new XYChart.Series<Number, Number>();
        measuredSeries.setName(message("doppler.measured"));
        var yMin = Double.MAX_VALUE;
        var yMax = -Double.MAX_VALUE;
        for (var point : velocityData) {
            var latDeg = point[0];
            var vEq = point[1];
            var mad = point[2];
            double value;
            double madConverted;
            if (angularVelocity) {
                value = velocityToAngularVelocity(vEq);
                madConverted = velocityToAngularVelocity(mad);
            } else {
                var cosLat = Math.cos(Math.toRadians(latDeg));
                value = vEq * cosLat;
                madConverted = mad * cosLat;
            }
            yMin = Math.min(yMin, value - madConverted);
            yMax = Math.max(yMax, value + madConverted);
            measuredSeries.getData().add(new XYChart.Data<>(latDeg, value));
        }
        var theoreticalSeries = new XYChart.Series<Number, Number>();
        theoreticalSeries.setName(message("doppler.theoretical"));
        var fitSeries = new XYChart.Series<Number, Number>();
        fitSeries.setName(message("doppler.fit"));
        for (double lat = ROTATION_PROFILE_MIN_LAT_DEG; lat <= ROTATION_PROFILE_MAX_LAT_DEG; lat += 1.0) {
            double theoreticalValue;
            double fitValue;
            if (angularVelocity) {
                theoreticalValue = snodgrassAngularVelocity(lat);
                fitValue = fittedCoeffs.angularVelocity(lat);
            } else {
                theoreticalValue = snodgrassVelocity(lat) * Math.cos(Math.toRadians(lat));
                fitValue = fittedCoeffs.tangentialVelocity(lat);
            }
            yMin = Math.min(yMin, Math.min(theoreticalValue, fitValue));
            yMax = Math.max(yMax, Math.max(theoreticalValue, fitValue));
            theoreticalSeries.getData().add(new XYChart.Data<>(lat, theoreticalValue));
            fitSeries.getData().add(new XYChart.Data<>(lat, fitValue));
        }
        var rawRange = yMax - yMin;
        var tickUnit = niceTickUnit(rawRange / 8);
        var lowerBound = Math.max(0, Math.floor((yMin - rawRange * 0.05) / tickUnit) * tickUnit);
        var upperBound = Math.ceil((yMax + rawRange * 0.05) / tickUnit) * tickUnit;
        yAxis.setAutoRanging(false);
        yAxis.setLowerBound(lowerBound);
        yAxis.setUpperBound(upperBound);
        yAxis.setTickUnit(tickUnit);
        lineChart.getData().add(measuredSeries);
        lineChart.getData().add(theoreticalSeries);
        lineChart.getData().add(fitSeries);

        lineChart.setStyle("CHART_COLOR_1: #3498db; CHART_COLOR_2: #e74c3c; CHART_COLOR_3: #2ecc71;");
        FxUtils.runLater(() -> {
            if (theoreticalSeries.getNode() != null) {
                theoreticalSeries.getNode().setStyle("-fx-stroke-dash-array: 6 3;");
            }
            for (var data : theoreticalSeries.getData()) {
                if (data.getNode() != null) {
                    data.getNode().setVisible(false);
                }
            }
            for (var data : fitSeries.getData()) {
                if (data.getNode() != null) {
                    data.getNode().setVisible(false);
                }
            }
        });

        return lineChart;
    }

    private static double niceTickUnit(double roughUnit) {
        var exponent = Math.floor(Math.log10(roughUnit));
        var fraction = roughUnit / Math.pow(10, exponent);
        double niceFraction;
        if (fraction <= 1.5) {
            niceFraction = 1;
        } else if (fraction <= 3) {
            niceFraction = 2;
        } else if (fraction <= 7) {
            niceFraction = 5;
        } else {
            niceFraction = 10;
        }
        return niceFraction * Math.pow(10, exponent);
    }

    private BarChart<String, Number> showHistogram(ImageWrapper imageWrapper) {
        var histogram = prepareHistogram(imageWrapper);
        var histograms = cachedHistograms.computeIfAbsent(imageWrapper, unused -> {
            if (imageWrapper instanceof ImageWrapper32 mono) {
                return List.of(new CachedHistogram(Histogram.of(
                        mono.asImage(), BINS
                ), "grey"));
            } else if (imageWrapper instanceof RGBImage rgbImage) {
                var rgb = new ImagePlane[]{rgbImage.red(), rgbImage.green(), rgbImage.blue()};
                List<CachedHistogram> result = new ArrayList<>(rgb.length);
                for (var i = 0; i < rgb.length; i++) {
                    var channel = rgb[i];
                    result.add(new CachedHistogram(Histogram.of(
                            new Image(rgbImage.width(), rgbImage.height(), channel.toArray()), BINS
                    ), RGB_COLORS[i]));
                }
                return result;
            }
            return List.of();
        });
        histograms.forEach(c -> addSeries(histogram, c.histogram, c.color));
        return histogram;
    }

    private BarChart<String, Number> prepareHistogram(ImageWrapper imageWrapper) {
        var histogram = createHistogramChart();
        registerSaveChartAction(new GraphData.HistogramData(histogram, () -> showHistogram(imageWrapper)));
        return histogram;
    }

    @Override
    public void showCloudModelFit(CloudInversionResult result, int x, int y) {
        BackgroundOperations.async(() -> result.fitAt(x, y).ifPresent(fit -> FxUtils.runLater(() -> {
            Supplier<LineChart<Number, Number>> chartSupplier = () -> CloudModelFitChart.create(fit);
            var chart = chartSupplier.get();
            var content = new VBox(8, chart, CloudModelFitChart.summary(fit, result.heliographicAt(x, y)));
            content.setPadding(new Insets(8));
            VBox.setVgrow(chart, Priority.ALWAYS);
            registerSaveChartAction(new GraphData.CloudModelFitData(chart, chartSupplier, writer -> CloudModelFitChart.writeCsv(fit, writer), x, y));
            enableTab(profileTab, content);
            var tabPane = profileTab.getTabPane();
            if (tabPane != null) {
                tabPane.getSelectionModel().select(profileTab);
            }
        })));
    }

    private static void enableTab(Tab tab, Node content) {
        tab.setContent(content);
        tab.setDisable(false);
    }

    private static final ObservableList<String> HISTOGRAM_CATEGORIES;

    static {
        var list = new ArrayList<String>(BINS);
        for (int i = 0; i < BINS; i++) {
            list.add(String.valueOf(i));
        }
        HISTOGRAM_CATEGORIES = FXCollections.unmodifiableObservableList(
                FXCollections.observableArrayList(list));
    }

    private static BarChart<String, Number> createHistogramChart() {
        // Pre-populating categories disables auto-range and avoids the
        // O(N^2) CategoryAxis.checkAndRemoveDuplicates that fires on every
        // per-bar add when the axis discovers new categories one by one.
        var xAxis = new CategoryAxis(FXCollections.observableArrayList(HISTOGRAM_CATEGORIES));
        var yAxis = new NumberAxis();
        xAxis.setLabel(message("pixel.value"));
        yAxis.setLabel(message("pixel.count"));
        var histogramChart = new BarChart<>(xAxis, yAxis);
        histogramChart.setTitle(message("image.histogram"));
        histogramChart.setBarGap(0);
        histogramChart.setLegendVisible(false);
        return histogramChart;
    }

    private static void addSeries(BarChart<String, Number> chart, Histogram histogram, String color) {
        var series = new XYChart.Series<String, Number>();
        var data = new ArrayList<XYChart.Data<String, Number>>(histogram.values().length);
        for (var i = 0; i < histogram.values().length; i++) {
            data.add(new XYChart.Data<>(String.valueOf(i), histogram.values()[i]));
        }
        // Bulk add fires a single change event instead of N events.
        series.getData().setAll(data);
        chart.getData().add(series);
        for (var d : series.getData()) {
            d.getNode().setStyle("-fx-bar-fill: " + color + ";");
        }
    }

    @Override
    public void onFileGenerated(FileGeneratedEvent event) {
        var payload = event.getPayload();
        var filePath = payload.path();
        var fileName = filePath.toFile().getName();
        var displayTitle = payload.displayTitle() != null ? payload.displayTitle() : payload.title();
        var description = payload.description();
        var runNumber = owner.currentScriptRunNumber();
        var runStartTime = owner.currentScriptRunStartTime();
        if (fileName.endsWith(".mp4")) {
            FxUtils.runLater(() -> owner.getImagesViewer().addVideo(payload.kind(), displayTitle, filePath, description, runNumber, runStartTime));
        } else if (fileName.endsWith(".gif")) {
            FxUtils.runLater(() -> owner.getImagesViewer().addAnimatedGif(payload.kind(), displayTitle, filePath, description, runNumber, runStartTime));
        }
    }

    @Override
    public void onNotification(NotificationEvent e) {
        if (concurrentNotifications.incrementAndGet() > 3) {
            // If there are too many events,
            // there's probably a big problem
            // like many exceptons being thrown
            // so let's not overwhelm the user
            return;
        }
        FxUtils.runLater(() -> {
            var alert = AlertFactory.of(Alert.AlertType.valueOf(e.type().name()));
            alert.setResizable(true);
            alert.getDialogPane().setPrefSize(480, 320);
            alert.setTitle(e.title());
            alert.setHeaderText(e.header());
            alert.setContentText(e.message());
            alert.showAndWait();
            concurrentNotifications.decrementAndGet();
        });
    }

    @Override
    public void onSuggestion(SuggestionEvent e) {
        if (!suggestions.containsKey(e.kind())) {
            suggestions.put(e.kind(), e.getPayload());
        }
    }

    @Override
    public void onProcessingStart(ProcessingStartEvent e) {
        var payload = e.getPayload();
        sd = payload.timestamp();
        scriptImagesByLabel.clear();
        scriptValuesByLabel.clear();
        var spectralRay = params.spectrumParams().ray();
        if (spectralRay != null && !params.spectrumParams().detectionMode().requiresDetection()) {
            owner.updateSpectralLineIndicator(spectralRay, false);
        }
        var geometryParams = params.geometryParams();
        owner.updatePolynomialIndicator(geometryParams.isSaturatedDiskMode(), geometryParams.isForcePolynomial() && geometryParams.forcedPolynomial().isPresent());
        FxUtils.runLater(() -> {
            owner.getRedshiftTab().setDisable(true);
            owner.revealConsole();
        });
    }

    @Override
    public void onSpectralLineDetected(SpectralLineDetectedEvent e) {
        var detectedRay = e.getPayload().spectralRay();
        owner.updateSpectralLineIndicator(detectedRay, true);
    }

    @Override
    public void onGeometryDetected(GeometryDetectedEvent e) {
        var geometry = e.getPayload();
        owner.updateGeometryIndicators(geometry.tiltDegrees(), geometry.xyRatio());
    }

    @Override
    public void onProcessingDone(ProcessingDoneEvent e) {
        var payload = e.getPayload();
        imageEmitter = payload.customImageEmitter();
        scriptExecutionContext = prepareExecutionContext(payload);
        shiftImages.putAll(payload.shiftImages());
        FxUtils.runLater(() -> {
            updateSpectral3DButtonsState();
            measureVelocityButton.setDisable(false);
            customMeasurementButton.setDisable(false);
        });
        owner.enableSpectroSolHubSubmission(null);
        pixelShiftRange = payload.pixelShiftRange();
        mainEllipse = payload.mainEllipse();
        if (adjustedParams != null && CloudModelProcessor.canInvert(adjustedParams)) {
            FxUtils.runLater(() -> enableTab(cloudModelTab, buildCloudModelTabContent()));
        }
        imageScriptExecutor = new JSolExScriptExecutor(
                this::lazyReconstructMissingImage,
                scriptExecutionContext,
                this,
                null
        );
        for (var entry : pendingVariables.entrySet()) {
            imageScriptExecutor.putVariable(entry.getKey(), entry.getValue());
        }
        var sb = new StringBuilder();
        if (!suggestions.isEmpty()) {
            sb.append(message("suggestions") + " :\n");
            for (var suggestion : suggestions.values()) {
                sb.append("    - ").append(suggestion).append("\n");
            }
        }
        owner.prepareForScriptExecution(this, params, rootOperation, SectionKind.SINGLE);
        suggestions.clear();
        System.gc();
        var redshifts = payload.redshifts();
        var polynomial = payload.polynomial();
        var averageImage = payload.averageImage();
        var processParams = payload.processParams();
        owner.prepareForRedshiftImages(new RedshiftImagesProcessor(
                shiftImages,
                processParams,
                serFile,
                outputDirectory,
                owner,
                this,
                imageEmitter,
                redshifts,
                polynomial,
                averageImage,
                rootOperation,
                createNamingStrategy(),
                0,
                computeSerFileBasename(serFile),
                mainEllipse
        ));
        owner.prepareForGongImageDownload(processParams);
        executeSingleFileBatchScripts();
        // Calculate duration after all work is done (including scripts)
        var finishedString = String.format(message("finished.in"), DurationFormatter.formatNanos(System.nanoTime() - sd));
        LOGGER.info(message("processing.done"));
        LOGGER.info(finishedString);
        broadcast(rootOperation.update(1, finishedString));
        FxUtils.runLater(owner::revealProfilePanel);
    }

    private ScriptExecutionContext prepareExecutionContext(ProcessingDoneEvent.Outcome payload) {
        return ScriptExecutionContext.forProcessing(payload.processParams(), serFile.toPath(), payload.pixelShiftRange(), header)
                .ellipse(payload.ellipse())
                .imageStats(payload.imageStats())
                .imageEmitter(payload.customImageEmitter())
                .animationFormats(Configuration.getInstance().getAnimationFormats())
                .progressOperation(rootOperation)
                .serFileReader(payload.serFileReader())
                .shiftPreloader(this::reconstructMissingImages)
                .spectralLinePolynomial(payload.polynomialCoefficients() != null ? new SpectralLinePolynomial(payload.polynomialCoefficients()) : null)
                .averageImage(payload.averageImage() != null ? new AverageImage(payload.averageImage()[0].length, payload.averageImage().length, payload.averageImage()) : null)
                .build();
    }

    @Override
    public void onProgress(ProgressEvent e) {
        owner.updateProgress(e.getPayload());
    }

    @Override
    public void onVideoMetadataAvailable(VideoMetadataEvent event) {
        this.header = event.getPayload();
    }

    @Override
    public void onGenericMessage(GenericMessage<?> e) {
        if (e.getPayload() instanceof ApplyUserRotation params) {
            owner.applyUserRotation(params);
        }
    }

    @Override
    public void setIncludesDir(Path includesDir) {
        imageScriptExecutor.setIncludesDir(includesDir);
    }

    @Override
    public ImageMathScriptResult executeWithoutRendering(String script, SectionKind kind) {
        // perform a first pass just to check if they are missing image shifts
        var missingShifts = determineShiftsRequiredInScript(script);
        shiftImages.keySet().stream().map(PixelShift::pixelShift).toList().forEach(missingShifts::remove);
        if (!missingShifts.isEmpty()) {
            restartProcessForMissingShifts(missingShifts);
        }
        var result = imageScriptExecutor.execute(script, kind);
        var invalidExpressions = result.invalidExpressions();
        if (!invalidExpressions.isEmpty()) {
            FxUtils.runLater(() -> ScriptErrorDialog.showErrors(invalidExpressions));
        }
        return result;
    }

    @Override
    public ImageMathScriptResult execute(String script, SectionKind kind) {
        var result = executeWithoutRendering(script, kind);
        var namingStrategy = createNamingStrategy();
        var outputsMetadata = ScriptExecutionHelper.extractOutputsMetadata(script);
        var language = LocaleUtils.getConfiguredLocale().getLanguage();
        ImageMathScriptExecutor.render(result, imageEmitter, (outputLabel, fileOutput) -> {
            var baseName = namingStrategy.render(0, null, Constants.TYPE_CUSTOM, outputLabel, computeSerFileBasename(serFile), null);
            try {
                var displayPath = FilesUtils.saveAllFilesAndGetDisplayPath(fileOutput, outputDirectory, baseName);
                if (displayPath != null) {
                    var metadata = outputsMetadata.get(outputLabel);
                    var displayTitle = metadata != null ? metadata.getDisplayTitle(language) : null;
                    var description = metadata != null ? metadata.getDisplayDescription(language) : null;
                    onFileGenerated(FileGeneratedEvent.of(GeneratedImageKind.IMAGE_MATH, outputLabel, displayPath, description, displayTitle));
                }
            } catch (IOException e) {
                throw new ProcessingException(e);
            }
        }, outputsMetadata, language);
        return result;
    }

    @Override
    public ImageMathScriptResult executePythonScript(String script, SectionKind kind) {
        var result = imageScriptExecutor.executePythonScript(script, kind);
        var namingStrategy = createNamingStrategy();
        var outputsMetadata = ScriptExecutionHelper.extractOutputsMetadata(script, "script.py");
        var language = LocaleUtils.getConfiguredLocale().getLanguage();
        ImageMathScriptExecutor.render(result, imageEmitter, (outputLabel, fileOutput) -> {
            var baseName = namingStrategy.render(0, null, Constants.TYPE_CUSTOM, outputLabel, computeSerFileBasename(serFile), null);
            try {
                var displayPath = FilesUtils.saveAllFilesAndGetDisplayPath(fileOutput, outputDirectory, baseName);
                if (displayPath != null) {
                    var metadata = outputsMetadata.get(outputLabel);
                    var displayTitle = metadata != null ? metadata.getDisplayTitle(language) : null;
                    var description = metadata != null ? metadata.getDisplayDescription(language) : null;
                    onFileGenerated(FileGeneratedEvent.of(GeneratedImageKind.IMAGE_MATH, outputLabel, displayPath, description, displayTitle));
                }
            } catch (IOException e) {
                throw new ProcessingException(e);
            }
        }, outputsMetadata, language);
        var invalidExpressions = result.invalidExpressions();
        if (!invalidExpressions.isEmpty()) {
            FxUtils.runLater(() -> ScriptErrorDialog.showErrors(invalidExpressions));
        }
        return result;
    }

    @Override
    public void removeVariable(String variable) {
        if (imageScriptExecutor != null) {
            imageScriptExecutor.removeVariable(variable);
        }
    }

    private ImageWrapper lazyReconstructMissingImage(PixelShift shift) {
        reconstructMissingImages(List.of(shift));
        return shiftImages.get(shift);
    }

    private void reconstructMissingImages(Collection<PixelShift> shifts) {
        var missingShifts = shifts.stream()
                .filter(shift -> !shiftImages.containsKey(shift))
                .map(PixelShift::pixelShift)
                .collect(Collectors.toCollection(TreeSet::new));
        if (!missingShifts.isEmpty()) {
            restartProcessForMissingShifts(missingShifts);
        }
    }

    /**
     * Prepares this listener to reconstruct images on demand from its SER file when a
     * session is re-run after import. The SER file, parameters and output directory are
     * provided at construction time; this supplies the remaining state needed by
     * {@link #reconstructForReRun(PixelShift)}.
     *
     * @param range   the valid pixel-shift range (must not be {@code null})
     * @param ellipse the fitted solar disk ellipse (may be {@code null})
     */
    public void prepareForReRun(PixelShiftRange range, Ellipse ellipse) {
        pixelShiftRange = range;
        mainEllipse = ellipse;
    }

    /**
     * Reconstructs the image at the given pixel shift from the SER file, reusing the
     * same on-demand reconstruction path as a live processing session. Returns
     * {@code null} if reconstruction is not possible (e.g. the SER file is missing).
     *
     * @param shift the requested pixel shift
     * @return the reconstructed image, or {@code null}
     */
    public ImageWrapper reconstructForReRun(PixelShift shift) {
        if (serFile == null || pixelShiftRange == null) {
            LOGGER.error("Cannot reconstruct image for re-run: SER file or pixel shift range is missing");
            return null;
        }
        return lazyReconstructMissingImage(shift);
    }

    private void restartProcessForMissingShifts(Set<Double> missingShifts) {
        restartProcessForMissingShifts(missingShifts, operation -> {
        });
    }

    private void restartProcessForMissingShifts(Set<Double> missingShifts, Consumer<ProgressOperation> progressListener) {
        var outOfRange = missingShifts.stream()
                .filter(s -> s > pixelShiftRange.maxPixelShift())
                .findAny();
        if (outOfRange.isPresent()) {
            missingShifts.add(pixelShiftRange.maxPixelShift());
        }
        outOfRange = missingShifts.stream()
                .filter(s -> s < pixelShiftRange.minPixelShift())
                .findAny();
        if (outOfRange.isPresent()) {
            missingShifts.add(pixelShiftRange.minPixelShift());
        }
        missingShifts.removeIf(s -> !pixelShiftRange.includes(s));
        LOGGER.warn(message("restarting.process.missing.shifts"), missingShifts.stream().map(d -> String.format("%.2f", d)).toList());
        // restart processing to include missing images
        var tmpParams = params.withRequestedImages(
                new RequestedImages(Set.of(GeneratedImageKind.GEOMETRY_CORRECTED),
                        Stream.concat(params.requestedImages().pixelShifts().stream(), missingShifts.stream()).toList(),
                        missingShifts,
                        Set.of(),
                        ImageMathParams.NONE,
                        false,
                        false)
        ).withExtraParams(params.extraParams().withAutosave(false));
        var solexVideoProcessor = new SolexVideoProcessor(serFile, outputDirectory, 0, tmpParams, LocalDateTime.now(), false, rootOperation);
        solexVideoProcessor.addEventListener(new ProcessingEventListener() {
            @Override
            public void onProcessingDone(ProcessingDoneEvent e) {
                shiftImages.putAll(e.getPayload().shiftImages());
            }

            @Override
            public void onProgress(ProgressEvent e) {
                BatchOperations.submitOneOfAKind("progress", () -> owner.updateProgress(e.getPayload()));
                progressListener.accept(e.getPayload());
            }
        });
        solexVideoProcessor.setForceDetectActiveRegions(params.requestedImages().isEnabled(GeneratedImageKind.ACTIVE_REGIONS));
        if (mainEllipse != null) {
            solexVideoProcessor.setCachedEllipse(mainEllipse);
        }
        solexVideoProcessor.process();
    }

    @Override
    public <T> Optional<T> getVariable(String name) {
        return imageScriptExecutor.getVariable(name);
    }

    @Override
    public <T> void putInContext(Class<T> key, Object value) {
        if (imageScriptExecutor != null) {
            imageScriptExecutor.putInContext(key, value);
        }
    }

    @Override
    public void putVariable(String name, Object value) {
        if (imageScriptExecutor != null) {
            imageScriptExecutor.putVariable(name, value);
        } else {
            pendingVariables.put(name, value);
        }
    }

    @Override
    public Map<String, Object> getVariables() {
        if (imageScriptExecutor != null) {
            return imageScriptExecutor.getVariables();
        }
        return pendingVariables;
    }

    private Set<Double> determineShiftsRequiredInScript(String script) {
        var collectingExecutor = new DefaultImageScriptExecutor(
                ShiftCollectingImageExpressionEvaluator.zeroImages(),
                scriptExecutionContext
        );
        getVariables().forEach(collectingExecutor::putVariable);
        return new TreeSet<>(collectingExecutor.execute(script, SectionKind.SINGLE).pixelShifts());
    }

    @Override
    public void broadcast(ProcessingEvent<?> event) {
        if (event instanceof OutputImageDimensionsDeterminedEvent e) {
            onOutputImageDimensionsDetermined(e);
        } else if (event instanceof PartialReconstructionEvent e) {
            onPartialReconstruction(e);
        } else if (event instanceof ImageGeneratedEvent e) {
            onImageGenerated(e);
        } else if (event instanceof FileGeneratedEvent e) {
            onFileGenerated(e);
        } else if (event instanceof NotificationEvent e) {
            onNotification(e);
        } else if (event instanceof SuggestionEvent e) {
            onSuggestion(e);
        } else if (event instanceof ProcessingStartEvent e) {
            onProcessingStart(e);
        } else if (event instanceof ProcessingDoneEvent e) {
            onProcessingDone(e);
        } else if (event instanceof ProgressEvent e) {
            onProgress(e);
        } else if (event instanceof GenericMessage<?> e) {
            onGenericMessage(e);
        } else if (event instanceof VideoMetadataEvent e) {
            onVideoMetadataAvailable(e);
        } else if (event instanceof AverageImageComputedEvent e) {
            onAverageImageComputed(e);
        } else if (event instanceof ReconstructionDoneEvent e) {
            onReconstructionDone(e);
        } else if (event instanceof SpectralLineDetectedEvent e) {
            onSpectralLineDetected(e);
        } else if (event instanceof GeometryDetectedEvent e) {
            onGeometryDetected(e);
        }
    }

    private FileNamingStrategy createNamingStrategy() {
        return new FileNamingStrategy(
                params.extraParams().fileNamePattern(),
                params.extraParams().datetimeFormat(),
                params.extraParams().dateFormat(),
                processingDate,
                header
        );
    }

    @Override
    public void onAverageImageComputed(AverageImageComputedEvent e) {
        var payload = e.getPayload();
        cachedAverageImagePayload = payload;
        FxUtils.runLater(this::updateSpectral3DButtonsState);
        adjustedParams = payload.adjustedParams();
        polynomial = payload.polynomial();
        averageImage = payload.image().data();
        profileViewFactory = () -> {
            // Spectral profile mode
            var image = payload.image();
            var height = image.height();
            var width = image.width();
            var start = payload.leftBorder();
            var end = payload.rightBorder();
            var data = image.data();
            var polynomial = payload.polynomial();
            var params = payload.adjustedParams();
            var lambda0 = params.spectrumParams().ray().wavelength();
            var binning = params.observationDetails().binning();
            var pixelSize = params.observationDetails().pixelSize();
            var canDrawReference = binning != null && pixelSize != null && lambda0.nanos() > 0 && pixelSize > 0 && binning > 0;
            var dispersion = canDrawReference ? SpectrumAnalyzer.computeSpectralDispersion(params.observationDetails().instrument(), lambda0, pixelSize * binning) : null;
            var range = PixelShiftRange.computePixelShiftRange(start, end, height, polynomial);
            var dataPoints = new ArrayList<SpectrumAnalyzer.DataPoint>();
            for (var pixelShift = range.minPixelShift(); pixelShift < range.maxPixelShift(); pixelShift++) {
                double cpt = 0;
                double val = 0;
                for (var x = start; x < end; x++) {
                    var v = polynomial.applyAsDouble(x);
                    var exactNy = v + pixelShift;
                    var lowerNy = (int) Math.floor(exactNy);
                    var upperNy = (int) Math.ceil(exactNy);

                    if (lowerNy >= 0 && upperNy < height) {
                        var lowerValue = data[lowerNy][x];
                        var upperValue = data[upperNy][x];
                        var interpolatedValue = lowerValue + (upperValue - lowerValue) * (exactNy - lowerNy);

                        val += interpolatedValue;
                        cpt++;
                    }
                }
                if (cpt > 0) {
                    var wl = canDrawReference ? SpectralProfileHelper.computeWavelength(pixelShift, lambda0, dispersion) : Wavelen.ofAngstroms(0);
                    dataPoints.add(new SpectrumAnalyzer.DataPoint(wl, pixelShift, val / cpt));
                }
            }
            List<SpectrumAnalyzer.DataPoint> referenceDataPoints;
            if (canDrawReference) {
                referenceDataPoints = SpectralProfileHelper.normalizeDatapoints(SpectrumAnalyzer.findReferenceDatapoints(dataPoints), null, absoluteSpectralValues).dataPoints();
            } else {
                referenceDataPoints = null;
            }
            var normalizedDataPoints = SpectralProfileHelper.normalizeDatapoints(dataPoints, null, absoluteSpectralValues);
            // Shared normalization basis so frame and clicked-line profiles, which are on the
            // same intensity scale as the average image, read below 100 at darker locations.
            var sharedMaxIntensity = normalizedDataPoints.maxIntensity();

            // Compute line statistics from the normalized data, using reference for continuum if available
            // Pass the real line center (selected wavelength) for accurate reporting
            var realLineCenter = canDrawReference ? lambda0.nanos() : null;
            currentLineStatistics = SpectralLineAnalysis.computeStatistics(normalizedDataPoints.dataPoints(), referenceDataPoints, realLineCenter);

            SpectralProfileHelper.NormalizedDataPoints normalizedFrameDataPoints;
            SpectralProfileHelper.NormalizedDataPoints normalizedLineDataPoints;
            SpectralLineAnalysis.LineStatistics frameLineStatistics = null;
            if (currentColumn != null && currentColumn >= 0 && currentColumn < width) {
                var frameDataPoints = new ArrayList<SpectrumAnalyzer.DataPoint>();
                var lineDataPoints = new ArrayList<SpectrumAnalyzer.DataPoint>();

                // Frame profile curve - averaged across all columns for the current frame
                for (var pixelShift = range.minPixelShift(); pixelShift < range.maxPixelShift(); pixelShift++) {
                    double cpt = 0;
                    double val = 0;
                    for (var x = start; x < end; x++) {
                        var v = polynomial.applyAsDouble(x);
                        var exactNy = v + pixelShift;
                        var lowerNy = (int) Math.floor(exactNy);
                        var upperNy = (int) Math.ceil(exactNy);

                        if (lowerNy >= 0 && upperNy < height) {
                            var lowerValue = currentSpectrumFrameData[lowerNy][x];
                            var upperValue = currentSpectrumFrameData[upperNy][x];
                            var interpolatedValue = lowerValue + (upperValue - lowerValue) * (exactNy - lowerNy);

                            val += interpolatedValue;
                            cpt++;
                        }
                    }
                    if (cpt > 0) {
                        var wl = canDrawReference ? SpectralProfileHelper.computeWavelength(pixelShift, lambda0, dispersion) : Wavelen.ofAngstroms(0);
                        frameDataPoints.add(new SpectrumAnalyzer.DataPoint(wl, pixelShift, val / cpt));
                    }
                }

                for (var pixelShift = range.minPixelShift(); pixelShift < range.maxPixelShift(); pixelShift++) {
                    int x = currentColumn;
                    var v = polynomial.applyAsDouble(x);
                    var exactNy = v + pixelShift;
                    var lowerNy = (int) Math.floor(exactNy);
                    var upperNy = (int) Math.ceil(exactNy);

                    if (lowerNy >= 0 && upperNy < height) {
                        var lowerValue = currentSpectrumFrameData[lowerNy][x];
                        var upperValue = currentSpectrumFrameData[upperNy][x];
                        var interpolatedValue = lowerValue + (upperValue - lowerValue) * (exactNy - lowerNy);

                        var wl = canDrawReference ? SpectralProfileHelper.computeWavelength(pixelShift, lambda0, dispersion) : Wavelen.ofAngstroms(0);
                        lineDataPoints.add(new SpectrumAnalyzer.DataPoint(wl, pixelShift, interpolatedValue));
                    }
                }

                normalizedFrameDataPoints = SpectralProfileHelper.normalizeDatapoints(frameDataPoints, sharedMaxIntensity, absoluteSpectralValues);
                normalizedLineDataPoints = SpectralProfileHelper.normalizeDatapoints(lineDataPoints, sharedMaxIntensity, absoluteSpectralValues);

                // Compute statistics for the line profile at clicked position, using reference for continuum if available
                frameLineStatistics = SpectralLineAnalysis.computeStatistics(normalizedLineDataPoints.dataPoints(), referenceDataPoints, realLineCenter);
            } else {
                normalizedFrameDataPoints = null;
                normalizedLineDataPoints = null;
            }

            // Create statistics panel
            var statsToDisplay = frameLineStatistics != null ? frameLineStatistics : currentLineStatistics;

            // Create the CSV writer with statistics
            final var finalReferenceDataPoints = referenceDataPoints;
            final var finalNormalizedFrameDataPoints = normalizedFrameDataPoints;
            final var finalNormalizedLineDataPoints = normalizedLineDataPoints;
            final var finalNormalizedDataPoints = normalizedDataPoints;
            final var finalStatsToDisplay = statsToDisplay;
            // The FWHM overlay is drawn over the average profile curve, so it must use the average
            // profile statistics, not the clicked-line statistics shown in the panel.
            final var finalOverlayStats = currentLineStatistics;
            Supplier<LineChart<?, ?>> chartSupplier = () -> createProfileChart(
                    params, payload, range, finalNormalizedDataPoints, finalReferenceDataPoints,
                    finalNormalizedFrameDataPoints, finalNormalizedLineDataPoints, finalOverlayStats,
                    canDrawReference, dispersion, lambda0
            );
            var lineChart = chartSupplier.get();
            registerSaveChartAction(new GraphData.ProfileData(lineChart, chartSupplier, writer -> {
                writer.print("pixel_shift;wavelength;reference_intensity;intensity");
                if (currentColumn != null) {
                    writer.print(";frame_intensity;line_intensity");
                }
                writer.println();
                for (var dataPoint : normalizedDataPoints.dataPoints()) {
                    var referenceDataPoint = finalReferenceDataPoints != null ? finalReferenceDataPoints.stream()
                            .filter(dp -> dp.pixelShift() == dataPoint.pixelShift())
                            .findFirst()
                            .orElse(new SpectrumAnalyzer.DataPoint(dataPoint.wavelen(), dataPoint.pixelShift(), 0d)) : new SpectrumAnalyzer.DataPoint(dataPoint.wavelen(), dataPoint.pixelShift(), 0d);
                    writer.printf(Locale.US, "%.2f;%.2f;%.2f;%.2f", dataPoint.pixelShift(), dataPoint.wavelen().angstroms(), referenceDataPoint.intensity(), dataPoint.intensity());
                    if (currentColumn != null && finalNormalizedFrameDataPoints != null) {
                        var frameIntensity = finalNormalizedFrameDataPoints.dataPoints().stream()
                                .filter(dp -> dp.pixelShift() == dataPoint.pixelShift())
                                .findFirst()
                                .map(SpectrumAnalyzer.DataPoint::intensity)
                                .orElse(0d);
                        var lineIntensity = finalNormalizedLineDataPoints.dataPoints().stream()
                                .filter(dp -> dp.pixelShift() == dataPoint.pixelShift())
                                .findFirst()
                                .map(SpectrumAnalyzer.DataPoint::intensity)
                                .orElse(0d);
                        writer.printf(Locale.US, ";%.2f;%.2f", frameIntensity, lineIntensity);
                    }
                    writer.println();
                }
            }, finalStatsToDisplay, canDrawReference, currentColumn, currentColumn != null ? currentFrameNumber : null));

            // Create button bar above the chart
            show3DButton = new Button(I18N.string(JSolEx.class, "spectral-surface-3d", "show.3d.profile"));
            show3DButton.getStyleClass().add("image-viewer-button");
            show3DButton.setMinSize(Button.USE_PREF_SIZE, Button.USE_PREF_SIZE);
            show3DButton.setOnAction(evt -> spectral3DHelper.show3DSpectralProfile());
            show3DButton.setDisable(cachedAverageImagePayload == null);
            showEvolutionButton = new Button(I18N.string(JSolEx.class, "spectral-surface-3d", "show.spectral.cube"));
            showEvolutionButton.getStyleClass().add("image-viewer-button");
            showEvolutionButton.setMinSize(Button.USE_PREF_SIZE, Button.USE_PREF_SIZE);
            showEvolutionButton.setOnAction(evt -> spectral3DHelper.showSpectralEvolution());
            showEvolutionButton.setDisable(cachedAverageImagePayload == null || cachedTrimmingParameters == null);
            showTomographyButton = new Button(I18N.string(JSolEx.class, "spherical-tomography", "show.tomography"));
            showTomographyButton.getStyleClass().add("image-viewer-button");
            showTomographyButton.setMinSize(Button.USE_PREF_SIZE, Button.USE_PREF_SIZE);
            showTomographyButton.setOnAction(evt -> spectral3DHelper.showSphericalTomography());
            var openGLAvailable = OpenGLAvailability.isAvailable();
            showTomographyButton.setVisible(openGLAvailable);
            showTomographyButton.setManaged(openGLAvailable);
            showTomographyButton.setDisable(shiftImages.isEmpty() || cachedAverageImagePayload == null);

            var absoluteValuesToggle = new CheckBox(message("spectral.absolute.values"));
            absoluteValuesToggle.setSelected(absoluteSpectralValues);
            absoluteValuesToggle.selectedProperty().addListener((obs, old, selected) -> {
                absoluteSpectralValues = selected;
                FxUtils.runLater(() -> enableTab(profileTab, profileViewFactory.get()));
            });

            absoluteValuesToggle.setMinWidth(CheckBox.USE_PREF_SIZE);
            var statisticsPanel = createStatisticsPanel(statsToDisplay, canDrawReference, List.of(absoluteValuesToggle));

            var topBar = new HBox(10, show3DButton, showEvolutionButton, showTomographyButton);
            topBar.setPadding(new Insets(5, 10, 5, 10));
            topBar.setAlignment(Pos.CENTER_LEFT);
            for (var button : topBar.getChildren()) {
                HBox.setHgrow(button, Priority.ALWAYS);
                ((Button) button).setMaxWidth(Double.MAX_VALUE);
            }

            // Create the main layout with chart, legend explanation and statistics
            var hasFwhm = currentLineStatistics != null && currentLineStatistics.hasFWHMData();
            var legendExplanation = buildProfileLegendExplanation(canDrawReference, normalizedFrameDataPoints != null, hasFwhm);
            var bottomBox = new VBox(statisticsPanel, legendExplanation);
            var bottomScroll = new ScrollPane(bottomBox);
            bottomScroll.setFitToWidth(true);
            bottomScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            bottomScroll.setMaxHeight(240);
            bottomScroll.getStyleClass().add("profile-bottom-scroll");

            var mainPane = new BorderPane();
            mainPane.setTop(topBar);
            mainPane.setCenter(lineChart);
            mainPane.setBottom(bottomScroll);

            return mainPane;
        };
        if (Platform.isFxApplicationThread()) {
            enableTab(profileTab, profileViewFactory.get());
            enableTab(analysisTab, buildAnalysisTabContent(payload));
        } else {
            FxUtils.runLater(() -> {
                enableTab(profileTab, profileViewFactory.get());
                enableTab(analysisTab, buildAnalysisTabContent(payload));
            });
        }

    }

    @Override
    public void onTrimmingParametersDetermined(TrimmingParametersDeterminedEvent e) {
        cachedTrimmingParameters = e.getPayload();
        FxUtils.runLater(this::updateSpectral3DButtonsState);
        owner.setTrimmingParameters(cachedTrimmingParameters);
    }

    private Parent buildAnalysisTabContent(AverageImageComputedEvent.AverageImage payload) {
        var mainPane = new BorderPane();
        mainPane.setPadding(new Insets(15));

        // Title with help button
        var titleLabel = new Label(message("analysis.differential.velocity.title"));
        titleLabel.setFont(Font.font(titleLabel.getFont().getFamily(), FontWeight.BOLD, 14));

        // Create help overlay and add it to the root StackPane so it displays over the entire window
        var helpOverlay = new DifferentialVelocityHelpOverlay();
        helpOverlay.setMouseTransparent(true);  // Start mouse-transparent until popup is shown
        var helpButton = helpOverlay.createStandaloneButton();

        // Add only the overlay to the root StackPane
        var rootStackPane = owner.getRootStackPane();
        if (!rootStackPane.getChildren().contains(helpOverlay)) {
            rootStackPane.getChildren().add(helpOverlay);
        }

        var titleBox = new HBox(10, titleLabel, helpButton);
        titleBox.setAlignment(Pos.CENTER_LEFT);

        // Description
        var descriptionLabel = wrappedLabel(message("analysis.differential.velocity.description"), null);

        // Note about GONG tab
        var noteLabel = wrappedLabel(message("analysis.differential.velocity.note"), ITALIC_STYLE);

        // Warning about seeing conditions
        var warningLabel = wrappedLabel(message("analysis.differential.velocity.warning"), WARNING_STYLE);

        // Helper to run the measurement
        Consumer<List<File>> runMeasurement = additionalScans -> {
            var referenceImage = shiftImages.entrySet().stream()
                    .min(Comparator.comparingDouble(e2 -> Math.abs(e2.getKey().pixelShift())))
                    .map(Map.Entry::getValue)
                    .orElse(null);
            if (referenceImage == null) {
                return;
            }
            var refCoordsOpt = referenceImage.findMetadata(ReferenceCoords.class);
            var solarParamsOpt = referenceImage.findMetadata(SolarParameters.class);
            var ellipseOpt = referenceImage.findMetadata(Ellipse.class);
            if (refCoordsOpt.isEmpty() || solarParamsOpt.isEmpty() || ellipseOpt.isEmpty()) {
                return;
            }
            generateRotationProfileChart(new DifferentialRotationMeasurement.Scan(serFile, payload, refCoordsOpt.get(), ellipseOpt.get(), solarParamsOpt.get()), additionalScans);
        };

        // Measure button - runs with default/current config
        measureVelocityButton = new Button(message("rotation.measure"));
        measureVelocityButton.getStyleClass().add("primary-button");
        measureVelocityButton.setDisable(true);
        measureVelocityButton.setOnAction(evt -> runMeasurement.accept(List.of()));

        // Customized measurement button - opens config dialog then runs
        customMeasurementButton = new Button(message("rotation.measure.custom"));
        customMeasurementButton.getStyleClass().add("default-button");
        customMeasurementButton.setDisable(true);
        customMeasurementButton.setOnAction(evt -> {
            var result = DifferentialRotationConfigDialog.show(
                    measureVelocityButton.getScene().getWindow(),
                    differentialRotationConfig,
                    additionalRotationScans,
                    serFile.getParentFile()
            );
            result.ifPresent(r -> {
                differentialRotationConfig = r.config();
                additionalRotationScans = r.additionalScans();
                runMeasurement.accept(additionalRotationScans);
            });
        });

        var buttonBox = new HBox(10, measureVelocityButton, customMeasurementButton);
        buttonBox.setAlignment(Pos.CENTER);
        buttonBox.setPadding(new Insets(20, 0, 0, 0));

        var contentBox = new VBox(15, titleBox, descriptionLabel, noteLabel, warningLabel, buttonBox);
        contentBox.setAlignment(Pos.TOP_LEFT);
        contentBox.setPadding(new Insets(10));

        mainPane.setCenter(contentBox);

        return mainPane;
    }

    private Parent buildCloudModelTabContent() {
        var titleLabel = new Label(message("cloud.model.tab.title"));
        titleLabel.setFont(Font.font(titleLabel.getFont().getFamily(), FontWeight.BOLD, 14));
        var titleBox = new HBox(10, titleLabel, createCloudModelHelpButton(message("cloud.model.tab.title"), message("cloud.model.tab.help")));
        titleBox.setAlignment(Pos.CENTER_LEFT);
        var resultBox = new VBox();
        resultBox.setMaxWidth(TAB_TEXT_WIDTH);
        var binningChoice = new ChoiceBox<Integer>();
        for (var factor = 1; factor <= CloudModelProcessor.MAX_BINNING; factor++) {
            binningChoice.getItems().add(factor);
        }
        binningChoice.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer factor) {
                return factor == null || factor == 1 ? message("cloud.model.tab.binning.none") : factor + " \u00d7 " + factor;
            }

            @Override
            public Integer fromString(String string) {
                return null;
            }
        });
        binningChoice.setValue(CloudModelProcessor.defaultBinning(adjustedParams));
        var binningBox = new HBox(10, new Label(message("cloud.model.tab.binning")), binningChoice);
        binningBox.setAlignment(Pos.CENTER_LEFT);
        var computeButton = new Button(message("cloud.model.tab.compute"));
        computeButton.getStyleClass().add("primary-button");
        computeButton.setOnAction(evt -> computeCloudModel(computeButton, resultBox, binningChoice.getValue()));
        var buttonBox = new HBox(10, computeButton);
        buttonBox.setAlignment(Pos.CENTER);
        buttonBox.setPadding(new Insets(20, 0, 0, 0));
        var contentBox = new VBox(15, titleBox,
                wrappedLabel(message("cloud.model.tab.description"), null),
                wrappedLabel(message("cloud.model.tab.origin"), ITALIC_STYLE),
                wrappedLabel(message("cloud.model.tab.warning"), WARNING_STYLE),
                binningBox,
                wrappedLabel(message("cloud.model.tab.binning.help"), ITALIC_STYLE),
                buttonBox,
                resultBox);
        contentBox.setAlignment(Pos.TOP_LEFT);
        contentBox.setPadding(new Insets(10));
        var mainPane = new BorderPane(contentBox);
        mainPane.setPadding(new Insets(15));
        return mainPane;
    }

    private static Label wrappedLabel(String text, String style) {
        var label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(TAB_TEXT_WIDTH);
        if (style != null) {
            label.setStyle(style);
        }
        return label;
    }

    private void computeCloudModel(Button computeButton, VBox resultBox, int binning) {
        computeButton.setDisable(true);
        resultBox.getChildren().clear();
        var cloudParams = adjustedParams;
        var cancelled = new AtomicBoolean();
        showCloudVelocityMap.set(true);
        var popup = ProgressPopup.show(message("cloud.model.tab.title"), message("cloud.model.tab.step.inversion"), () -> cancelled.set(true));
        Thread.startVirtualThread(() -> {
            Supplier<Node> content;
            try {
                var result = CancellationSupport.callWith(cancelled, () -> runCloudModel(cloudParams, binning, popup));
                content = () -> CloudModelFitChart.inversionSummary(result);
            } catch (CancellationException e) {
                showCloudVelocityMap.set(false);
                content = () -> wrappedLabel(message("cloud.model.tab.cancelled"), null);
            } catch (Throwable e) {
                showCloudVelocityMap.set(false);
                LOGGER.error(message("cloud.model.tab.failed"), e.getMessage(), e);
                var text = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                content = () -> wrappedLabel(text, null);
            }
            var node = content;
            FxUtils.runLater(() -> {
                popup.stage().close();
                resultBox.getChildren().setAll(node.get());
                computeButton.setDisable(false);
            });
        });
    }

    private CloudInversionResult runCloudModel(ProcessParams cloudParams, int binning, ProgressPopup popup) {
        var missing = CloudModelProcessor.computePixelShifts(cloudParams, pixelShiftRange).stream()
                .filter(shift -> !shiftImages.containsKey(new PixelShift(shift)))
                .collect(Collectors.toCollection(TreeSet::new));
        if (!missing.isEmpty()) {
            var step = String.format(message("cloud.model.tab.step.images"), missing.size());
            popup.update(step, ProgressBar.INDETERMINATE_PROGRESS);
            var reconstruction = new ReconstructionProgress();
            restartProcessForMissingShifts(missing, operation -> reconstruction.update(operation)
                    .ifPresent(state -> popup.update(step + "\n" + state.task(), state.progress())));
        }
        var images = CloudModelProcessor.collectImages(cloudParams, pixelShiftRange, shiftImages::get);
        var step = message("cloud.model.tab.step.inversion");
        popup.update(step, ProgressBar.INDETERMINATE_PROGRESS);
        Broadcaster broadcaster = event -> {
            broadcast(event);
            if (event instanceof ProgressEvent progressEvent && progressEvent.getPayload().progress() > 0) {
                popup.update(step, progressEvent.getPayload().progress());
            }
        };
        var result = CloudModelProcessor.invert(cloudParams, images, CloudInversion.Options.DEFAULT.withBinning(binning), broadcaster, rootOperation);
        CloudModelProcessor.emit(result, imageEmitter, cloudParams.requestedImages().isEnabled(GeneratedImageKind.DEBUG));
        return result;
    }

    private Node createCloudModelHelpButton(String title, String text) {
        if (cloudModelHelpOverlay == null) {
            cloudModelHelpOverlay = new ImageHelpOverlay(title, text, GeneratedImageKind.CLOUD_MODEL);
            cloudModelHelpOverlay.setId(CLOUD_MODEL_HELP_ID);
            cloudModelHelpOverlay.setMouseTransparent(true);
            var root = owner.getRootStackPane().getChildren();
            root.removeIf(node -> CLOUD_MODEL_HELP_ID.equals(node.getId()));
            root.add(cloudModelHelpOverlay);
        }
        return cloudModelHelpOverlay.createStandaloneButton();
    }

    private void updateSpectral3DButtonsState() {
        if (show3DButton != null) {
            show3DButton.setDisable(cachedAverageImagePayload == null);
        }
        if (showEvolutionButton != null) {
            showEvolutionButton.setDisable(cachedAverageImagePayload == null || cachedTrimmingParameters == null);
        }
        if (showTomographyButton != null) {
            showTomographyButton.setDisable(shiftImages.isEmpty() || cachedAverageImagePayload == null);
        }
    }

    @Override
    public void onEllipseFittingRequest(EllipseFittingRequestEvent e) {
        owner.showEllipseFittingDialog(e.image(), e.initialEllipse())
                .thenAccept(result -> e.resultFuture().complete(result))
                .exceptionally(throwable -> {
                    e.resultFuture().completeExceptionally(throwable);
                    return null;
                });
    }

    private Parent createStatisticsPanel(SpectralLineAnalysis.LineStatistics stats, boolean hasWavelength, List<? extends Node> headerControls) {
        var titleLabel = new Label(message("line.statistics"));
        titleLabel.setFont(Font.font(titleLabel.getFont().getFamily(), FontWeight.BOLD, 12));
        var headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        var header = new HBox(10, titleLabel, headerSpacer);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(headerControls);

        var statsBox = new HBox(20);
        var panel = new VBox(8, header, statsBox);
        panel.setPadding(new Insets(10));
        panel.setStyle(STATISTICS_PANEL_STYLE);

        if (stats == null) {
            statsBox.getChildren().add(new Label("N/A"));
            return panel;
        }

        var depthBox = createStatItem(message("line.depth"), String.format(Locale.US, "%.2f%%", stats.lineDepth() * 100));
        var fwhmValue = stats.hasFWHMData()
                ? (hasWavelength ? String.format(Locale.US, "%.3f Å", stats.fwhm()) : String.format(Locale.US, "%.2f px", stats.fwhm()))
                : "N/A";
        var fwhmBox = createStatItem(message("line.fwhm"), fwhmValue);
        var continuumBox = createStatItem(message("line.continuum"), String.format(Locale.US, "%.1f", stats.continuum()));
        var centerBox = createStatItem(message("line.center"), hasWavelength
                ? String.format(Locale.US, "%.3f Å", stats.lineCenterWavelength())
                : String.format(Locale.US, "%.2f px", stats.lineCenterWavelength()));

        statsBox.getChildren().addAll(depthBox, fwhmBox, continuumBox, centerBox);
        return panel;
    }

    private TitledPane buildProfileLegendExplanation(boolean hasReference, boolean hasFrameAndLine, boolean hasFwhm) {
        var grid = new GridPane();
        grid.getStyleClass().add("profile-legend");
        grid.setHgap(10);
        grid.setVgap(7);
        grid.setPadding(new Insets(10, 14, 10, 14));
        var swatchColumn = new ColumnConstraints();
        var textColumn = new ColumnConstraints();
        textColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(swatchColumn, textColumn);

        var row = 0;
        addLegendRow(grid, row++, CHART_SERIES_PALETTE[0], message("intensity"), message("profile.legend.intensity"));
        if (hasReference) {
            addLegendRow(grid, row++, CHART_SERIES_PALETTE[1], message("reference.intensity"), message("profile.legend.reference"));
        }
        addLegendRow(grid, row++, "#27ae60", message("line.continuum"), message("profile.legend.continuum"));
        addLegendRow(grid, row++, "#3498db", message("line.center"), message("profile.legend.center"));
        if (hasFwhm) {
            addLegendRow(grid, row++, "#2c3e50", "FWHM", message("profile.legend.fwhm"));
        }
        if (hasFrameAndLine) {
            addLegendRow(grid, row++, COLOR_FRAME, message("frame.intensity"), message("profile.legend.frame"));
            addLegendRow(grid, row++, COLOR_LINE, message("line.intensity"), message("profile.legend.line"));
        }
        var titledPane = new TitledPane(message("profile.legend.title"), grid);
        titledPane.getStyleClass().add("profile-legend-pane");
        titledPane.setExpanded(profileLegendExpanded);
        titledPane.expandedProperty().addListener((obs, was, expanded) -> profileLegendExpanded = expanded);
        return titledPane;
    }

    private void addLegendRow(GridPane grid, int row, String color, String name, String description) {
        var swatch = new Region();
        swatch.setMinSize(14, 14);
        swatch.setPrefSize(14, 14);
        swatch.setMaxSize(14, 14);
        swatch.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 3;");
        GridPane.setValignment(swatch, VPos.TOP);
        GridPane.setMargin(swatch, new Insets(2, 0, 0, 0));

        var nameText = new Text(name + " — ");
        nameText.getStyleClass().add("profile-legend-name");
        var descriptionText = new Text(description);
        descriptionText.getStyleClass().add("profile-legend-description");
        var textFlow = new TextFlow(nameText, descriptionText);

        grid.add(swatch, 0, row);
        grid.add(textFlow, 1, row);
    }

    private static HBox createModeBar(Node modeSelector) {
        var bar = new HBox(modeSelector);
        bar.setPadding(new Insets(5, 10, 5, 10));
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    static VBox createStatItem(String label, String value) {
        var labelNode = new Label(label);
        labelNode.setStyle("-fx-font-size: 10px; -fx-text-fill: #666666;");
        var valueNode = new Label(value);
        valueNode.setStyle("-fx-font-size: 12px; -fx-font-weight: bold;");
        var box = new VBox(2, labelNode, valueNode);
        return box;
    }

    private void addFWHMVisualization(LineChart<String, Number> chart, SpectralLineAnalysis.LineStatistics stats, List<SpectrumAnalyzer.DataPoint> dataPoints) {
        if (stats == null || dataPoints.isEmpty()) {
            return;
        }

        // Get the first and last data point labels for spanning horizontal lines
        var firstLabel = SpectralProfileHelper.formatWavelength(dataPoints.getFirst().pixelShift(), dataPoints.getFirst().wavelen());
        var lastLabel = SpectralProfileHelper.formatWavelength(dataPoints.getLast().pixelShift(), dataPoints.getLast().wavelen());

        // Add continuum (baseline) horizontal line - green dashed
        var continuumSeries = new XYChart.Series<String, Number>();
        continuumSeries.setName(message("line.continuum"));
        continuumSeries.getData().add(new XYChart.Data<>(firstLabel, stats.continuum()));
        continuumSeries.getData().add(new XYChart.Data<>(lastLabel, stats.continuum()));
        chart.getData().add(continuumSeries);

        // Add line minimum horizontal line - blue dashed
        var minSeries = new XYChart.Series<String, Number>();
        minSeries.setName(message("line.center"));
        minSeries.getData().add(new XYChart.Data<>(firstLabel, stats.lineMinIntensity()));
        minSeries.getData().add(new XYChart.Data<>(lastLabel, stats.lineMinIntensity()));
        chart.getData().add(minSeries);

        // Add half-max horizontal line (FWHM) if data is available - dark slate solid
        XYChart.Series<String, Number> halfMaxSeries = null;
        String blueLabel = null;
        String redLabel = null;
        var halfMaxIntensity = stats.halfMaxIntensity();

        if (stats.hasFWHMData()) {
            // Use direct crossing measurements
            double blueWl = stats.blueHalfMaxWavelength();
            double redWl = stats.redHalfMaxWavelength();

            var minBlueDist = Double.MAX_VALUE;
            var minRedDist = Double.MAX_VALUE;

            for (var dp : dataPoints) {
                var wl = dp.wavelen().angstroms();
                var blueDist = Math.abs(wl - blueWl);
                var redDist = Math.abs(wl - redWl);

                if (blueDist < minBlueDist) {
                    minBlueDist = blueDist;
                    blueLabel = SpectralProfileHelper.formatWavelength(dp.pixelShift(), dp.wavelen());
                }
                if (redDist < minRedDist) {
                    minRedDist = redDist;
                    redLabel = SpectralProfileHelper.formatWavelength(dp.pixelShift(), dp.wavelen());
                }
            }
        }

        if (blueLabel != null && redLabel != null) {
            halfMaxSeries = new XYChart.Series<>();
            halfMaxSeries.setName("FWHM");
            halfMaxSeries.getData().add(new XYChart.Data<>(blueLabel, halfMaxIntensity));
            halfMaxSeries.getData().add(new XYChart.Data<>(redLabel, halfMaxIntensity));
            chart.getData().add(halfMaxSeries);
        }

        // Apply styling after chart is rendered
        final var finalHalfMaxSeries = halfMaxSeries;
        FxUtils.runLater(() -> {
            // Style continuum line - green dashed
            if (continuumSeries.getNode() != null) {
                continuumSeries.getNode().setStyle("-fx-stroke: #27ae60; -fx-stroke-width: 2px; -fx-stroke-dash-array: 8 4;");
            }
            for (var data : continuumSeries.getData()) {
                if (data.getNode() != null) {
                    data.getNode().setStyle("-fx-background-color: #27ae60, white; -fx-background-insets: 0, 2; -fx-background-radius: 5px; -fx-padding: 5px;");
                }
            }

            // Style line minimum - blue dashed
            if (minSeries.getNode() != null) {
                minSeries.getNode().setStyle("-fx-stroke: #3498db; -fx-stroke-width: 2px; -fx-stroke-dash-array: 8 4;");
            }
            for (var data : minSeries.getData()) {
                if (data.getNode() != null) {
                    data.getNode().setStyle("-fx-background-color: #3498db, white; -fx-background-insets: 0, 2; -fx-background-radius: 5px; -fx-padding: 5px;");
                }
            }

            // Style FWHM line - dark slate solid with larger markers
            if (finalHalfMaxSeries != null) {
                if (finalHalfMaxSeries.getNode() != null) {
                    finalHalfMaxSeries.getNode().setStyle("-fx-stroke: #2c3e50; -fx-stroke-width: 3px;");
                }
                for (var data : finalHalfMaxSeries.getData()) {
                    if (data.getNode() != null) {
                        data.getNode().setStyle("-fx-background-color: #2c3e50, white; -fx-background-insets: 0, 2; -fx-background-radius: 7px; -fx-padding: 7px;");
                    }
                }
            }

            // Style legend symbols to match line colors
            for (var node : chart.lookupAll(".chart-legend-item-symbol")) {
                for (var styleClass : node.getStyleClass()) {
                    if (styleClass.startsWith("series")) {
                        var seriesIndex = Integer.parseInt(styleClass.substring(6));
                        var dataSeriesCount = chart.getData().size();
                        // The stats series are added after the data series
                        // Continuum is at dataSeriesCount - 3 (or -2 if no FWHM)
                        // Min is at dataSeriesCount - 2 (or -1 if no FWHM)
                        // FWHM is at dataSeriesCount - 1
                        if (finalHalfMaxSeries != null) {
                            if (seriesIndex == dataSeriesCount - 3) {
                                node.setStyle("-fx-background-color: #27ae60;");
                            } else if (seriesIndex == dataSeriesCount - 2) {
                                node.setStyle("-fx-background-color: #3498db;");
                            } else if (seriesIndex == dataSeriesCount - 1) {
                                node.setStyle("-fx-background-color: #2c3e50;");
                            }
                        } else {
                            if (seriesIndex == dataSeriesCount - 2) {
                                node.setStyle("-fx-background-color: #27ae60;");
                            } else if (seriesIndex == dataSeriesCount - 1) {
                                node.setStyle("-fx-background-color: #3498db;");
                            }
                        }
                        break;
                    }
                }
            }

            ChartExportHelper.addLegendToggleHandlers(chart);
        });
    }


    private LineChart<String, Number> createProfileChart(
            ProcessParams params,
            AverageImageComputedEvent.AverageImage payload,
            PixelShiftRange range,
            SpectralProfileHelper.NormalizedDataPoints normalizedDataPoints,
            List<SpectrumAnalyzer.DataPoint> referenceDataPoints,
            SpectralProfileHelper.NormalizedDataPoints normalizedFrameDataPoints,
            SpectralProfileHelper.NormalizedDataPoints normalizedLineDataPoints,
            SpectralLineAnalysis.LineStatistics stats,
            boolean canDrawReference,
            Dispersion dispersion,
            Wavelen lambda0) {

        var xAxis = new CategoryAxis();
        var yAxis = new NumberAxis();
        xAxis.setLabel(message("wavelength"));
        yAxis.setLabel(absoluteSpectralValues ? message("intensity.adu") : message("intensity"));
        var chart = new LineChart<>(xAxis, yAxis);

        // Main intensity series
        var series = new XYChart.Series<String, Number>();
        var binning = params.observationDetails().binning();
        var pixelSize = params.observationDetails().pixelSize();
        series.setName(SpectralProfileHelper.formatLegend(params.observationDetails().instrument(), lambda0, binning, pixelSize));
        chart.getData().add(series);

        for (var dataPoint : normalizedDataPoints.dataPoints()) {
            addDataPointToSeries(dataPoint, series);
        }

        // Reference intensity series
        if (canDrawReference && referenceDataPoints != null) {
            var referenceSeries = new XYChart.Series<String, Number>();
            referenceSeries.setName(message("reference.intensity"));
            chart.getData().add(referenceSeries);
            for (var dataPoint : referenceDataPoints) {
                addDataPointToSeries(dataPoint, referenceSeries);
            }
        }

        // Frame intensity series (if available)
        if (normalizedFrameDataPoints != null) {
            var frameSeries = new XYChart.Series<String, Number>();
            frameSeries.setName(message("frame.intensity"));
            chart.getData().add(frameSeries);
            for (var dataPoint : normalizedFrameDataPoints.dataPoints()) {
                addDataPointToSeries(dataPoint, frameSeries);
            }
        }

        // Line intensity series (if available)
        if (normalizedLineDataPoints != null && currentColumn != null) {
            var lineSeries = new XYChart.Series<String, Number>();
            String lineLabel;
            if (canDrawReference) {
                var columnPixelShift = payload.polynomial().applyAsDouble(currentColumn);
                var wavelength = SpectralProfileHelper.computeWavelength(columnPixelShift, lambda0, dispersion);
                lineLabel = message("line.intensity") + " (" + String.format(Locale.US, "%.2f Å", wavelength.angstroms()) + ")";
            } else {
                lineLabel = message("line.intensity") + " (" + currentColumn + ")";
            }
            lineSeries.setName(lineLabel);
            chart.getData().add(lineSeries);
            for (var dataPoint : normalizedLineDataPoints.dataPoints()) {
                addDataPointToSeries(dataPoint, lineSeries);
            }
        }

        // Pin frame and line colors so they don't depend on series ordering and stay distinct
        // from the green/blue/charcoal analysis lines. They occupy the default-color slots right
        // after the intensity (and optional reference) series.
        if (normalizedFrameDataPoints != null) {
            var frameColorSlot = canDrawReference ? 3 : 2;
            var lineColorSlot = canDrawReference ? 4 : 3;
            chart.setStyle("CHART_COLOR_" + frameColorSlot + ": " + COLOR_FRAME + "; CHART_COLOR_" + lineColorSlot + ": " + COLOR_LINE + ";");
        }

        addAlternateLineMarkers(chart, params, range, lambda0, canDrawReference, normalizedDataPoints,
                referenceDataPoints, normalizedFrameDataPoints, normalizedLineDataPoints);

        // Add FWHM visualization
        addFWHMVisualization(chart, stats, normalizedDataPoints.dataPoints());

        return chart;
    }

    private void addAlternateLineMarkers(LineChart<String, Number> chart,
                                         ProcessParams params,
                                         PixelShiftRange range,
                                         Wavelen lambda0,
                                         boolean canDrawReference,
                                         SpectralProfileHelper.NormalizedDataPoints normalizedDataPoints,
                                         List<SpectrumAnalyzer.DataPoint> referenceDataPoints,
                                         SpectralProfileHelper.NormalizedDataPoints normalizedFrameDataPoints,
                                         SpectralProfileHelper.NormalizedDataPoints normalizedLineDataPoints) {
        if (!canDrawReference) {
            return;
        }
        var pixelSize = params.observationDetails().pixelSize();
        var binning = params.observationDetails().binning();
        var instrument = params.observationDetails().instrument();
        if (pixelSize == null || binning == null) {
            return;
        }
        var linesInWindow = SpectralLineCatalog.findLinesInWindow(lambda0, pixelSize, binning, instrument, range);
        var dataPoints = normalizedDataPoints.dataPoints();
        if (linesInWindow.isEmpty() || dataPoints.isEmpty()) {
            return;
        }
        var yMin = Double.MAX_VALUE;
        var yMax = -Double.MAX_VALUE;
        for (var series : List.of(
                dataPoints,
                referenceDataPoints != null ? referenceDataPoints : List.<SpectrumAnalyzer.DataPoint>of(),
                normalizedFrameDataPoints != null ? normalizedFrameDataPoints.dataPoints() : List.<SpectrumAnalyzer.DataPoint>of(),
                normalizedLineDataPoints != null ? normalizedLineDataPoints.dataPoints() : List.<SpectrumAnalyzer.DataPoint>of())) {
            for (var dp : series) {
                yMin = Math.min(yMin, dp.intensity());
                yMax = Math.max(yMax, dp.intensity());
            }
        }
        var markerSeriesList = new ArrayList<XYChart.Series<String, Number>>();
        for (var line : linesInWindow) {
            var label = nearestCategoryLabel(dataPoints, line.pixelShift());
            var markerSeries = new XYChart.Series<String, Number>();
            markerSeries.setName(line.name());
            var bottom = new XYChart.Data<String, Number>(label, yMin);
            var hidden = new Region();
            hidden.setVisible(false);
            bottom.setNode(hidden);
            var top = new XYChart.Data<String, Number>(label, yMax);
            var nameLabel = new Label(line.name());
            nameLabel.getStyleClass().add("alternate-line-label");
            nameLabel.setTranslateY(-8);
            top.setNode(nameLabel);
            markerSeries.getData().add(bottom);
            markerSeries.getData().add(top);
            chart.getData().add(markerSeries);
            markerSeriesList.add(markerSeries);
        }
        FxUtils.runLater(() -> {
            for (var markerSeries : markerSeriesList) {
                if (markerSeries.getNode() != null) {
                    markerSeries.getNode().setStyle("-fx-stroke: #7f8c8d; -fx-stroke-width: 1; -fx-stroke-dash-array: 2 6;");
                }
                var index = chart.getData().indexOf(markerSeries);
                for (var symbol : chart.lookupAll(".chart-legend-item-symbol")) {
                    if (symbol.getStyleClass().contains("series" + index)) {
                        var item = symbol.getParent();
                        if (item != null) {
                            item.setVisible(false);
                            item.setManaged(false);
                        }
                    }
                }
            }
        });
    }

    private static String nearestCategoryLabel(List<SpectrumAnalyzer.DataPoint> dataPoints, double pixelShift) {
        var nearest = dataPoints.getFirst();
        var best = Double.MAX_VALUE;
        for (var dp : dataPoints) {
            var distance = Math.abs(dp.pixelShift() - pixelShift);
            if (distance < best) {
                best = distance;
                nearest = dp;
            }
        }
        return SpectralProfileHelper.formatWavelength(nearest.pixelShift(), nearest.wavelen());
    }

    private void addDataPointToSeries(SpectrumAnalyzer.DataPoint dataPoint, XYChart.Series<String, Number> series) {
        var label = SpectralProfileHelper.formatWavelength(dataPoint.pixelShift(), dataPoint.wavelen());
        var d = new XYChart.Data<String, Number>(label, dataPoint.intensity());
        var tooltipText = new StringBuilder();
        tooltipText.append(label).append(" ");
        tooltipText.append(String.format("(pixel shift: %.2f)", dataPoint.pixelShift())).append("\n");
        tooltipText.append(message("click.to.reprocess"));
        var tooltip = new Tooltip(tooltipText.toString());
        series.getData().add(d);
        var node = d.getNode();
        tooltip.setShowDelay(Duration.ZERO);
        tooltip.setHideDelay(Duration.ZERO);
        Tooltip.install(node, tooltip);
        node.setOnMouseClicked(event -> {
            var menu = new ContextMenu();
            var process = new MenuItem(message("reprocess"));
            menu.getItems().add(process);
            process.setOnAction(evt -> Thread.startVirtualThread(() -> {
                var newParams = params.withSpectrumParams(
                        params.spectrumParams().withPixelShift(dataPoint.pixelShift())
                ).withRequestedImages(
                        params.requestedImages().withPixelShifts(List.of(dataPoint.pixelShift()))
                );
                var solexVideoProcessor = new SolexVideoProcessor(serFile, outputDirectory, 0, newParams, LocalDateTime.now(), false, rootOperation);
                solexVideoProcessor.addEventListener(this);
                solexVideoProcessor.addEventListener(new ProcessingEventListener() {
                    @Override
                    public void onProcessingDone(ProcessingDoneEvent e) {
                        shiftImages.putAll(e.getPayload().shiftImages());
                    }

                    @Override
                    public void onProgress(ProgressEvent e) {
                        BatchOperations.submitOneOfAKind("progress", () -> owner.updateProgress(e.getPayload()));
                    }
                });
                params = newParams;
                solexVideoProcessor.setCachedEllipse(mainEllipse);
                solexVideoProcessor.process();
            }));
            menu.show(node, event.getScreenX(), event.getScreenY());
        });
    }

    private <T extends XYChart<?, ?>> void registerSaveChartAction(GraphData graphData) {
        var chart = graphData.chart();
        var chartFactory = graphData.graphFactory();
        var name = graphData.name();

        // For the main chart, snapshot parent to include stats panel / dual chart layout
        Supplier<Node> nodeSupplier = () -> {
            if ((graphData instanceof GraphData.ProfileData || graphData instanceof GraphData.CloudModelFitData) && chart.getParent() != null) {
                return chart.getParent();
            }
            if (graphData instanceof GraphData.DifferentialVelocityData && chart.getParent() != null && chart.getParent().getParent() != null) {
                return chart.getParent().getParent();
            }
            return chart;
        };

        Consumer<? super PrintWriter> csvWriter = switch (graphData) {
            case GraphData.ProfileData profileData -> profileData.csvWriter();
            case GraphData.DifferentialVelocityData rpData -> rpData.csvWriter();
            case GraphData.CloudModelFitData fitData -> fitData.csvWriter();
            default -> null;
        };

        var menu = ChartExportHelper.createChartContextMenu(name, nodeSupplier, csvWriter, outputDirectory, baseName, this::createNamingStrategy);

        var openInNewWindow = new MenuItem(message("open.in.new.window"));
        openInNewWindow.setOnAction(evt -> FxUtils.runLater(() -> {
            var newWindow = new Stage();
            newWindow.setTitle(message(message("profile")));

            Consumer<? super PrintWriter> popupCsvWriter = switch (graphData) {
                case GraphData.ProfileData profileData -> profileData.csvWriter();
                case GraphData.DifferentialVelocityData rpData -> rpData.csvWriter();
                case GraphData.CloudModelFitData fitData -> fitData.csvWriter();
                default -> null;
            };

            if (graphData instanceof GraphData.DifferentialVelocityData rpData) {
                var dualLayout = rpData.dualLayoutFactory().get();
                var popupMenu = ChartExportHelper.createChartContextMenu(name, () -> dualLayout, popupCsvWriter, outputDirectory, baseName, this::createNamingStrategy);
                dualLayout.setOnContextMenuRequested(menuEvt -> popupMenu.show(dualLayout, menuEvt.getScreenX(), menuEvt.getScreenY()));
                var scene = JSolEx.newScene(dualLayout, 1400, 550);
                newWindow.setScene(scene);
                newWindow.show();
            } else {
                var pane = new BorderPane();
                var newChart = chartFactory.get();
                pane.setCenter(newChart);

                if (graphData instanceof GraphData.ProfileData profileData && profileData.statistics() != null) {
                    pane.setBottom(createStatisticsPanel(profileData.statistics(), profileData.hasWavelength(), List.of()));
                }

                var popupMenu = ChartExportHelper.createChartContextMenu(name, () -> pane, popupCsvWriter, outputDirectory, baseName, this::createNamingStrategy);
                newChart.setOnContextMenuRequested(menuEvt -> popupMenu.show(newChart, menuEvt.getScreenX(), menuEvt.getScreenY()));

                var scene = JSolEx.newScene(pane, 800, 600);
                newWindow.setScene(scene);
                newWindow.show();

                FxUtils.runLater(() -> ChartExportHelper.addLegendToggleHandlers(newChart));
            }
        }));

        menu.getItems().add(openInNewWindow);
        chart.setOnContextMenuRequested(menuEvent -> menu.show(chart, menuEvent.getScreenX(), menuEvent.getScreenY()));
    }


    private record CachedHistogram(Histogram histogram, String color) {
    }

    private static Point2D applyRotation(Point2D point, Point2D center, double angle) {
        var dx = point.x() - center.x();
        var dy = point.y() - center.y();
        var cos = Math.cos(angle);
        var sin = Math.sin(angle);
        return new Point2D(
                center.x() + dx * cos - dy * sin,
                center.y() + dx * sin + dy * cos
        );
    }

    private static boolean isWithinImageBounds(Point2D topLeft, Point2D bottomRight, ImageWrapper image) {
        return topLeft.x() >= 0 && topLeft.x() < image.width() &&
                topLeft.y() >= 0 && topLeft.y() < image.height() &&
                bottomRight.x() >= 0 && bottomRight.x() < image.width() &&
                bottomRight.y() >= 0 && bottomRight.y() < image.height();
    }


    @Override
    public void onScriptExecutionResult(ScriptExecutionResultEvent e) {
        var images = e.getPayload().imagesByLabel();
        for (var entry : images.entrySet()) {
            scriptImagesByLabel.computeIfAbsent(entry.getKey(), unused -> new ArrayList<>())
                    .add(entry.getValue());
        }
        var values = e.getPayload().valuesByLabel();
        for (var entry : values.entrySet()) {
            scriptValuesByLabel.computeIfAbsent(entry.getKey(), unused -> new ArrayList<>())
                    .add(entry.getValue());
        }
    }

    private boolean hasBatchScriptExpressions() {
        var scriptFiles = adjustedParams.combinedImageMathParams().scriptFiles();
        if (scriptFiles.isEmpty()) {
            return false;
        }
        return scriptFiles.stream().anyMatch(file -> {
            try {
                return Files.readString(file.toPath()).contains("[[batch]]");
            } catch (IOException e) {
                return false;
            }
        });
    }

    /**
     * In case we're in a single file processing (serFile != null) but have batch script expressions,
     * execute them now. We would have collected images during single file processing and will create
     * a list which only contains one image per label.
     */
    private void executeSingleFileBatchScripts() {
        try {
            var scriptFiles = adjustedParams.combinedImageMathParams().scriptFiles();
            owner.prepareForScriptExecution(this, params, rootOperation, ImageMathScriptExecutor.SectionKind.BATCH);
            if (scriptFiles.isEmpty()) {
                return;
            }

            var namingStrategy = createNamingStrategy();
            var ctx = ScriptExecutionContext.empty().mergeAll(scriptExecutionContext.toMap());
            ctx.put(ImageEmitter.class, imageEmitter);

            var batchScriptExecutor = new JSolExScriptExecutor(
                    idx -> {
                        throw new IllegalStateException("Cannot call img() in batch outputs. Use variables to store images instead");
                    },
                    ctx,
                    this,
                    null
            );

            for (var entry : scriptImagesByLabel.entrySet()) {
                batchScriptExecutor.putVariable(entry.getKey(), entry.getValue());
            }
            for (var entry : scriptValuesByLabel.entrySet()) {
                batchScriptExecutor.putVariable(entry.getKey(), entry.getValue());
            }

            var parameterValues = adjustedParams.combinedImageMathParams().parameterValues();
            for (var scriptFile : scriptFiles) {
                var fileParams = parameterValues.get(scriptFile);
                if (fileParams != null) {
                    for (var entry : fileParams.entrySet()) {
                        batchScriptExecutor.putVariable(entry.getKey(), entry.getValue());
                    }
                }
                executeSingleFileBatchScript(namingStrategy, batchScriptExecutor, scriptFile);
            }
        } catch (Exception e) {
            LOGGER.error(JSolEx.message("error.batch.scripts.single.file"), e);
        }
    }

    private void executeSingleFileBatchScript(FileNamingStrategy namingStrategy, ImageMathScriptExecutor batchScriptExecutor, File scriptFile) {
        owner.updateProgress(0, String.format(message("executing.script"), scriptFile));
        ImageMathScriptResult result;
        try {
            result = batchScriptExecutor.execute(scriptFile.toPath(), ImageMathScriptExecutor.SectionKind.BATCH);
        } catch (IOException e) {
            throw new ProcessingException(e);
        }
        try {
            ScriptExecutionHelper.processScriptErrors(result);
            var outputsMetadata = ScriptExecutionHelper.extractOutputsMetadata(scriptFile);
            renderSingleFileBatchOutputs(namingStrategy, result, outputsMetadata);
        } finally {
            owner.updateProgress(1, String.format(message("executing.script"), scriptFile));
        }
    }

    private void renderSingleFileBatchOutputs(FileNamingStrategy namingStrategy, ImageMathScriptResult result, Map<String, OutputMetadata> outputsMetadata) {
        if (result.imagesByLabel().isEmpty() && result.filesByLabel().isEmpty()) {
            return;
        }
        var language = LocaleUtils.getConfiguredLocale().getLanguage();
        FxUtils.runLater(() -> {
            var tabPane = owner.getTabs();
            var imagesViewerTab = owner.getImagesViewerTab();
            if (!tabPane.getTabs().contains(imagesViewerTab)) {
                tabPane.getTabs().add(imagesViewerTab);
            }
            tabPane.getSelectionModel().select(imagesViewerTab);
        });
        result.imagesByLabel().entrySet().stream().parallel().forEach(entry -> {
            var label = entry.getKey();
            var metadata = outputsMetadata.get(label);
            var displayTitle = metadata != null ? metadata.getDisplayTitle(language) : null;
            var description = metadata != null ? metadata.getDisplayDescription(language) : null;
            var name = namingStrategy.render(0, null, Constants.TYPE_PROCESSED, label, "batch", entry.getValue());
            var outputFile = new File(outputDirectory.toFile(), name);
            var image = entry.getValue();
            image.metadata().put(SpectroSolHubImageKind.class,
                    new SpectroSolHubImageKind(OutputMetadata.computeSpectroSolHubImageKind(label, metadata)));
            onImageGenerated(new ImageGeneratedEvent(
                    new GeneratedImage(GeneratedImageKind.IMAGE_MATH, label, outputFile.toPath(), image, description, displayTitle)
            ));
        });
        result.filesByLabel().entrySet().stream().parallel().forEach(entry -> {
            var label = entry.getKey();
            var metadata = outputsMetadata.get(label);
            var displayTitle = metadata != null ? metadata.getDisplayTitle(language) : null;
            var description = metadata != null ? metadata.getDisplayDescription(language) : null;
            var fileOutput = entry.getValue();
            var baseName = namingStrategy.render(0, null, Constants.TYPE_PROCESSED, label, "batch", null);
            try {
                var displayPath = FilesUtils.saveAllFilesAndGetDisplayPath(fileOutput, outputDirectory, baseName);
                // Only fire display event for the designated display file
                if (displayPath != null) {
                    onFileGenerated(FileGeneratedEvent.of(GeneratedImageKind.IMAGE_MATH, label, displayPath, description, displayTitle));
                }
            } catch (IOException e) {
                throw new ProcessingException(e);
            }
        });
    }


    /**
     * Checks if a SER video file is associated with this processing session.
     *
     * @return true if a SER file is being processed, false otherwise
     */
    public boolean hasSerFile() {
        return serFile != null;
    }

    private static String common(String key) {
        return I18N.string(JSolEx.class, "common", key);
    }

    sealed interface GraphData {

        XYChart<?, ?> chart();

        Supplier<? extends XYChart<?, ?>> graphFactory();

        String name();

        record ProfileData(XYChart<?, ?> chart, Supplier<? extends XYChart<?, ?>> graphFactory,
                           Consumer<? super PrintWriter> csvWriter,
                           SpectralLineAnalysis.LineStatistics statistics,
                           boolean hasWavelength,
                           Integer line,
                           Integer frame) implements GraphData {
            public String name() {
                if (line != null && frame != null) {
                    return line + "-" + frame + "_profile";
                }
                return "profile";
            }
        }

        record CloudModelFitData(XYChart<?, ?> chart, Supplier<? extends XYChart<?, ?>> graphFactory,
                                 Consumer<? super PrintWriter> csvWriter,
                                 int x,
                                 int y) implements GraphData {
            public String name() {
                return "cloud-fit_" + x + "-" + y;
            }
        }

        record HistogramData(XYChart<?, ?> chart, Supplier<? extends XYChart<?, ?>> graphFactory) implements GraphData {
            public String name() {
                return "histogram";
            }
        }

        record DifferentialVelocityData(
                XYChart<?, ?> chart,
                Supplier<? extends Parent> dualLayoutFactory,
                Consumer<? super PrintWriter> csvWriter
        ) implements GraphData {
            @Override
            public Supplier<? extends XYChart<?, ?>> graphFactory() {
                return null;
            }

            public String name() {
                return "differential-velocity";
            }
        }
    }

    private record ProgressPopup(Stage stage, Label label, ProgressBar progressBar) {
        private static final double WIDTH = 350;

        static ProgressPopup show(String title, String text) {
            return show(title, text, null);
        }

        /**
         * Shows a progress window, with a cancel button when an action is given. Closing the
         * window also cancels.
         */
        static ProgressPopup show(String title, String text, Runnable onCancel) {
            var progressBar = new ProgressBar(0);
            progressBar.setPrefWidth(WIDTH - 50);
            var progressLabel = new Label(text);
            progressLabel.setWrapText(true);
            progressLabel.setMaxWidth(WIDTH - 40);
            var progressBox = new VBox(10, progressLabel, progressBar);
            progressBox.setAlignment(Pos.CENTER);
            progressBox.setPadding(new Insets(20));
            progressBox.setPrefWidth(WIDTH);
            var stage = new Stage();
            if (onCancel != null) {
                var cancelButton = new Button(message("cancel"));
                cancelButton.setOnAction(e -> {
                    cancelButton.setDisable(true);
                    onCancel.run();
                });
                progressBox.getChildren().add(cancelButton);
                stage.setOnCloseRequest(e -> onCancel.run());
            }
            stage.initModality(Modality.WINDOW_MODAL);
            stage.setTitle(title);
            stage.setScene(JSolEx.newScene(progressBox));
            stage.setResizable(false);
            stage.sizeToScene();
            stage.show();
            return new ProgressPopup(stage, progressLabel, progressBar);
        }

        void update(String text, double progress) {
            BatchOperations.submitOneOfAKind(this, () -> {
                label.setText(text);
                progressBar.setProgress(progress);
                stage.sizeToScene();
            });
        }
    }
}
