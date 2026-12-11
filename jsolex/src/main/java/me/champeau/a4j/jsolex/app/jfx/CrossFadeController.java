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
package me.champeau.a4j.jsolex.app.jfx;

import javafx.animation.AnimationTimer;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import me.champeau.a4j.jsolex.app.Configuration;
import me.champeau.a4j.jsolex.app.JSolEx;
import me.champeau.a4j.jsolex.app.listeners.JSolExInterface;
import me.champeau.a4j.jsolex.app.util.FxUtils;
import me.champeau.a4j.jsolex.processing.event.ProgressEvent;
import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.jsolex.processing.expr.FileOutputResult;
import me.champeau.a4j.jsolex.processing.expr.impl.Animate;
import me.champeau.a4j.jsolex.processing.expr.impl.CrossFadeAnimation;
import me.champeau.a4j.jsolex.processing.params.ProcessParams;
import me.champeau.a4j.jsolex.processing.sun.Broadcaster;
import me.champeau.a4j.jsolex.processing.sun.workflow.GeneratedImageKind;
import me.champeau.a4j.jsolex.processing.util.AnimationFormat;
import me.champeau.a4j.jsolex.processing.util.BackgroundOperations;
import me.champeau.a4j.jsolex.processing.util.Constants;
import me.champeau.a4j.jsolex.processing.util.FilesUtils;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicInteger;

import static me.champeau.a4j.jsolex.app.JSolEx.message;

/**
 * Controller for the window which creates an animation cross-fading between
 * images of the viewer.
 */
public class CrossFadeController {
    private static final Logger LOGGER = LoggerFactory.getLogger(CrossFadeController.class);
    private static final DataFormat ENTRY_DATA_FORMAT = new DataFormat("application/x-crossfade-entry-index");
    private static final AtomicInteger ANIMATION_COUNTER = new AtomicInteger(0);
    private static final String BUNDLE = "crossfade";
    private static final String SLOT_BACKGROUND = "#f4f4f4";
    private static final int SLOT_SIZE = 130;
    private static final int PREVIEW_SIZE = 512;
    private static final int MAX_ANIMATION_SIZE = 8192;
    private static final int FRAMES_PER_SECOND = 25;
    private static final double DEFAULT_DISPLAY_SECONDS = 1;
    private static final double DEFAULT_FADE_SECONDS = 1;

    private final List<SequenceEntry> sequence = new ArrayList<>();
    private final StackPane dropSlot = new StackPane();
    private final DoubleProperty fadeSeconds = new SimpleDoubleProperty(DEFAULT_FADE_SECONDS);
    private final AnimationTimer previewTimer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            renderPreview(now);
        }
    };

    private Stage stage;
    private MultipleImagesViewer multipleImagesViewer;
    private List<MultipleImagesViewer.ImageInfo> availableImages;
    private List<MultipleImagesViewer.ImageInfo> listedImages = List.of();
    private Path outputDirectory;
    private ProcessParams processParams;
    private Preview preview = new Preview(List.of(), List.of());
    private int previewGeneration;

    @FXML
    private StackPane previewPane;

    @FXML
    private ImageView fromView;

    @FXML
    private ImageView toView;

    @FXML
    private Label previewPlaceholder;

    @FXML
    private HBox sequencePane;

    @FXML
    private HBox imageStripPane;

    @FXML
    private CheckBox showAllImages;

    @FXML
    private TextField fadeDurationField;

    @FXML
    private TextField fileNameField;

    @FXML
    private ProgressBar progressBar;

    @FXML
    private Label progressLabel;

    @FXML
    private Button createButton;

    /**
     * Creates a new instance. Required by FXML.
     */
    public CrossFadeController() {
    }

    /**
     * Sets up the controller.
     *
     * @param stage the window
     * @param owner the owner interface
     * @param images the list of available images
     * @param outputDirectory the output directory
     * @param processParams the processing parameters
     */
    public void setup(Stage stage, JSolExInterface owner, List<MultipleImagesViewer.ImageInfo> images, Path outputDirectory, ProcessParams processParams) {
        this.stage = stage;
        this.multipleImagesViewer = owner.getImagesViewer();
        this.availableImages = ImageSelectionSupport.sorted(images);
        this.outputDirectory = outputDirectory;
        this.processParams = processParams;

        fileNameField.setText(defaultName());
        bindSeconds(fadeDurationField, fadeSeconds);
        setupPreviewViews();
        setupDropSlot();
        showAllImages.setSelected(ImageSelectionSupport.withSolarDisk(availableImages).isEmpty());
        showAllImages.selectedProperty().addListener((obs, wasSelected, selected) -> refreshStrip());
        refreshStrip();
        refreshSequence();

        previewTimer.start();
        stage.setOnHidden(e -> previewTimer.stop());
    }

    private void refreshStrip() {
        listedImages = showAllImages.isSelected() ? availableImages : ImageSelectionSupport.withSolarDisk(availableImages);
        ImageSelectionSupport.populateStrip(imageStripPane, listedImages);
    }

    private static String defaultName() {
        return "crossfade_" + (ANIMATION_COUNTER.get() + 1);
    }

    private static String string(String key) {
        return I18N.string(JSolEx.class, BUNDLE, key);
    }

    private void setupPreviewViews() {
        for (var view : List.of(fromView, toView)) {
            view.fitWidthProperty().bind(previewPane.widthProperty());
            view.fitHeightProperty().bind(previewPane.heightProperty());
        }
    }

    private static OptionalDouble parseSeconds(String text) {
        try {
            var value = Double.parseDouble(text.trim().replace(',', '.'));
            if (Double.isFinite(value) && value >= 0) {
                return OptionalDouble.of(value);
            }
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.empty();
    }

    private static String formatSeconds(double seconds) {
        return BigDecimal.valueOf(seconds).stripTrailingZeros().toPlainString();
    }

    private static void bindSeconds(TextField field, DoubleProperty seconds) {
        field.setText(formatSeconds(seconds.get()));
        field.textProperty().addListener((obs, oldValue, newValue) -> parseSeconds(newValue).ifPresent(seconds::set));
        field.focusedProperty().addListener((obs, wasFocused, focused) -> {
            if (!focused && parseSeconds(field.getText()).isEmpty()) {
                field.setText(formatSeconds(seconds.get()));
            }
        });
    }

    private void setupDropSlot() {
        setSlotSize(dropSlot);
        ImageSelectionSupport.showPlaceholder(dropSlot, SLOT_BACKGROUND);
        dropSlot.setOnDragOver(event -> acceptDrag(event, dropSlot));
        dropSlot.setOnDragExited(event -> {
            dropSlot.setStyle(ImageSelectionSupport.emptySlotStyle(SLOT_BACKGROUND));
            event.consume();
        });
        dropSlot.setOnDragDropped(event -> {
            event.setDropCompleted(dropAt(event.getDragboard(), sequence.size()));
            event.consume();
        });
    }

    private static void acceptDrag(DragEvent event, StackPane slot) {
        var dragboard = event.getDragboard();
        if (event.getGestureSource() != slot) {
            if (dragboard.hasContent(ENTRY_DATA_FORMAT)) {
                event.acceptTransferModes(TransferMode.MOVE);
                slot.setStyle(ImageSelectionSupport.HIGHLIGHTED_SLOT_STYLE);
            } else if (dragboard.hasString()) {
                event.acceptTransferModes(TransferMode.COPY);
                slot.setStyle(ImageSelectionSupport.HIGHLIGHTED_SLOT_STYLE);
            }
        }
        event.consume();
    }

    private static void setSlotSize(StackPane slot) {
        slot.setPrefSize(SLOT_SIZE, SLOT_SIZE);
        slot.setMinSize(SLOT_SIZE, SLOT_SIZE);
        slot.setMaxSize(SLOT_SIZE, SLOT_SIZE);
    }

    private boolean dropAt(Dragboard dragboard, int position) {
        var movedIndex = ImageSelectionSupport.parseIndex(dragboard.getContent(ENTRY_DATA_FORMAT), sequence.size()).orElse(null);
        if (movedIndex != null) {
            var target = Math.min(position, sequence.size() - 1);
            if (target == movedIndex) {
                return false;
            }
            sequence.add(target, sequence.remove((int) movedIndex));
            refreshSequence();
            return true;
        }
        var imageInfo = ImageSelectionSupport.findDraggedImage(dragboard, listedImages).orElse(null);
        if (imageInfo != null) {
            sequence.add(position, createEntry(imageInfo));
            refreshSequence();
            return true;
        }
        return false;
    }

    private SequenceEntry createEntry(MultipleImagesViewer.ImageInfo imageInfo) {
        var slot = new StackPane();
        setSlotSize(slot);
        ImageSelectionSupport.showImage(slot, imageInfo);

        var durationField = new TextField();
        durationField.setStyle("-fx-min-width: 0; -fx-pref-width: 60;");
        durationField.setTooltip(new Tooltip(string("display.duration.tooltip")));
        var durationBox = new HBox(4, durationField, new Label("s"));
        durationBox.setAlignment(Pos.CENTER);

        var node = new VBox(6, slot, durationBox);
        node.setAlignment(Pos.CENTER);
        var entry = new SequenceEntry(imageInfo, node, new SimpleDoubleProperty(DEFAULT_DISPLAY_SECONDS));
        bindSeconds(durationField, entry.displaySeconds());

        slot.setOnDragDetected(event -> {
            var dragboard = slot.startDragAndDrop(TransferMode.MOVE);
            var content = new ClipboardContent();
            content.put(ENTRY_DATA_FORMAT, String.valueOf(sequence.indexOf(entry)));
            dragboard.setContent(content);
            slot.setStyle(ImageSelectionSupport.HIGHLIGHTED_SLOT_STYLE);
            event.consume();
        });
        slot.setOnDragDone(event -> {
            slot.setStyle(ImageSelectionSupport.FILLED_SLOT_STYLE);
            event.consume();
        });
        slot.setOnDragOver(event -> acceptDrag(event, slot));
        slot.setOnDragExited(event -> {
            if (event.getGestureSource() != slot) {
                slot.setStyle(ImageSelectionSupport.FILLED_SLOT_STYLE);
            }
            event.consume();
        });
        slot.setOnDragDropped(event -> {
            event.setDropCompleted(dropAt(event.getDragboard(), sequence.indexOf(entry)));
            event.consume();
        });
        slot.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                sequence.remove(entry);
                refreshSequence();
            }
        });
        return entry;
    }

    private void refreshSequence() {
        var nodes = new ArrayList<Node>(sequence.stream().map(SequenceEntry::node).toList());
        nodes.add(dropSlot);
        sequencePane.getChildren().setAll(nodes);
        createButton.setDisable(sequence.size() < 2);
        refreshPreview();
    }

    private void refreshPreview() {
        var generation = ++previewGeneration;
        var entries = List.copyOf(sequence);
        if (entries.size() < 2) {
            preview = new Preview(List.of(), List.of());
            return;
        }
        var images = imagesOf(entries);
        BackgroundOperations.async(() -> {
            var frames = CrossFadeAnimation.align(images, PREVIEW_SIZE).stream()
                    .<Image>map(WritableImageSupport::asWritable)
                    .toList();
            FxUtils.runLater(() -> {
                if (generation == previewGeneration) {
                    preview = new Preview(entries, frames);
                }
            });
        });
    }

    private static List<ImageWrapper> imagesOf(List<SequenceEntry> entries) {
        return entries.stream().map(entry -> entry.imageInfo().image()).toList();
    }

    private CrossFadeAnimation.Timeline timelineOf(List<SequenceEntry> entries) {
        return new CrossFadeAnimation.Timeline(
                entries.stream().map(entry -> entry.displaySeconds().get()).toList(),
                fadeSeconds.get()
        );
    }

    private void renderPreview(long now) {
        var playable = preview.entries().size() >= 2;
        previewPlaceholder.setVisible(!playable);
        if (!playable) {
            fromView.setImage(null);
            toView.setImage(null);
            return;
        }
        var frame = timelineOf(preview.entries()).frameAt(now / 1e9);
        fromView.setImage(preview.frames().get(frame.from()));
        toView.setImage(preview.frames().get(frame.to()));
        toView.setOpacity(frame.weight());
    }

    @FXML
    private void selectAll() {
        var selected = sequence.stream().map(SequenceEntry::imageInfo).toList();
        listedImages.stream()
                .filter(imageInfo -> !selected.contains(imageInfo))
                .map(this::createEntry)
                .forEach(sequence::add);
        refreshSequence();
    }

    @FXML
    private void deselectAll() {
        sequence.clear();
        refreshSequence();
    }

    @FXML
    private void cancel() {
        stage.close();
    }

    @FXML
    private void createAnimation() {
        var entries = List.copyOf(sequence);
        if (entries.size() < 2) {
            return;
        }
        var images = imagesOf(entries);
        var timeline = timelineOf(entries);
        var typedName = fileNameField.getText().trim();
        var name = typedName.isEmpty() ? defaultName() : typedName;
        setCreating(true);
        BackgroundOperations.async(() -> {
            try {
                var file = encode(images, timeline, name);
                ANIMATION_COUNTER.incrementAndGet();
                FxUtils.runLater(() -> {
                    multipleImagesViewer.addAnimation(GeneratedImageKind.CROSSFADE, name, file, string("generated.animation"));
                    stage.close();
                });
            } catch (Exception e) {
                LOGGER.error(message("error.creating.crossfade"), e);
                FxUtils.runLater(() -> setCreating(false));
            }
        });
    }

    private void setCreating(boolean creating) {
        createButton.setDisable(creating);
        progressBar.setVisible(creating);
        progressLabel.setVisible(creating);
        progressBar.setProgress(creating ? ProgressIndicator.INDETERMINATE_PROGRESS : 0);
        progressLabel.setText(creating ? string("progress.preparing") : "");
    }

    private Path encode(List<ImageWrapper> images, CrossFadeAnimation.Timeline timeline, String name) throws IOException {
        Broadcaster broadcaster = event -> {
            if (event instanceof ProgressEvent progressEvent) {
                var operation = progressEvent.getPayload();
                var progress = operation.progress();
                var task = operation.task();
                FxUtils.runLater(() -> {
                    progressBar.setProgress(progress);
                    progressLabel.setText(task);
                });
            }
        };
        var frames = CrossFadeAnimation.frames(CrossFadeAnimation.align(images, MAX_ANIMATION_SIZE), timeline, FRAMES_PER_SECOND);
        var context = Map.<Class<?>, Object>of(
                AnimationFormat.class, Configuration.getInstance().getAnimationFormats(),
                ProgressOperation.class, ProgressOperation.root(string("frame.title"), _ -> { })
        );
        var result = new Animate(context, broadcaster).createAnimation(Map.of("images", frames, "delay", 1000 / FRAMES_PER_SECOND));
        if (!(result instanceof FileOutputResult output)) {
            throw new IllegalStateException("Unexpected animation result: " + result);
        }
        var baseName = ImageSelectionSupport.createNamingStrategy(processParams).render(0, null, Constants.TYPE_PROCESSED, name, "crossfade", null);
        return FilesUtils.saveAllFilesAndGetDisplayPath(output, outputDirectory, baseName);
    }

    private record Preview(List<SequenceEntry> entries, List<Image> frames) {
    }

    private record SequenceEntry(MultipleImagesViewer.ImageInfo imageInfo, Node node, DoubleProperty displaySeconds) {
    }
}
