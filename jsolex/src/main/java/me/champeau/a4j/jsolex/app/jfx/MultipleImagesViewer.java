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
package me.champeau.a4j.jsolex.app.jfx;

import me.champeau.a4j.jsolex.app.util.FxUtils;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.stage.Stage;
import javafx.util.Duration;
import me.champeau.a4j.jsolex.app.AlertFactory;
import me.champeau.a4j.jsolex.app.JSolEx;
import me.champeau.a4j.jsolex.app.listeners.JSolExInterface;
import me.champeau.a4j.jsolex.processing.event.ProcessingEventListener;
import me.champeau.a4j.jsolex.processing.event.ProgressOperation;
import me.champeau.a4j.jsolex.processing.expr.FileCounts;
import me.champeau.a4j.jsolex.processing.params.ProcessParams;
import me.champeau.a4j.jsolex.processing.session.SessionData;
import me.champeau.a4j.jsolex.processing.session.SessionImage;
import me.champeau.a4j.jsolex.processing.session.SessionMedia;
import me.champeau.a4j.jsolex.processing.sun.workflow.DisplayCategory;
import me.champeau.a4j.jsolex.processing.sun.workflow.GeneratedImageKind;
import me.champeau.a4j.jsolex.processing.sun.workflow.PixelShift;
import me.champeau.a4j.jsolex.processing.sun.workflow.SpectroSolHubImageKind;
import me.champeau.a4j.jsolex.processing.util.AnimationEditor;
import me.champeau.a4j.jsolex.processing.util.BackgroundOperations;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper;
import me.champeau.a4j.utilities.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

import static me.champeau.a4j.jsolex.app.JSolEx.message;
import static me.champeau.a4j.jsolex.processing.util.LoggingSupport.logError;

/**
 * A viewer component that displays multiple images organized by categories with navigation.
 */
public class MultipleImagesViewer extends Pane {
    // Ordered list to determine the default image to show
    private static final List<GeneratedImageKind> DEFAULT_IMAGE_TO_SHOW = List.of(
            GeneratedImageKind.IMAGE_MATH,
            GeneratedImageKind.COLLAGE,
            GeneratedImageKind.COMPOSITION,
            GeneratedImageKind.GEOMETRY_CORRECTED_PROCESSED,
            GeneratedImageKind.GEOMETRY_CORRECTED,
            GeneratedImageKind.RAW,
            GeneratedImageKind.MIXED,
            GeneratedImageKind.COLORIZED,
            GeneratedImageKind.CONTINUUM
    );

    private static final String RUN_NUMBER_KEY = "script-run-number";
    private static final String GROUP_ID_KEY = "import-group-id";
    private static final String GROUP_SEQ_KEY = "import-group-seq";
    private static final DateTimeFormatter RUN_TITLE_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter RUN_TOOLTIP_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final int GROUP_SORT_BASE = 1000;

    private final AtomicInteger importGroupSequence = new AtomicInteger();
    private final Map<String, Integer> importGroupSeqById = new HashMap<>();
    private final Set<ImageViewer> imageViews = ConcurrentHashMap.newKeySet();
    private final List<CategoryPane> safeCategories = new ArrayList<>();
    private final ObservableList<Node> categories;
    private final BorderPane borderPane;
    private ScrollPane sideScrollPane;
    private final ReentrantLock lock = new ReentrantLock();
    private final Map<Object, Runnable> onShowHooks = new HashMap<>();
    private final RectangleSelectionMemory selectionMemory = new RectangleSelectionMemory();
    private final Map<ImageViewer, String> viewerTitles = new HashMap<>();
    private final ObservableMap<ImageViewer, GeneratedImageKind> viewerKinds = FXCollections.observableHashMap();
    private final Map<Hyperlink, ImageViewer> linkToViewer = new HashMap<>();
    private Hyperlink selected = null;
    private GeneratedImageKind selectedKind = null;
    private Object selectedView;
    private final ReadOnlyStringWrapper selectedImageInfo = new ReadOnlyStringWrapper(this, "selectedImageInfo", "");

    private JSolExInterface owner;
    private ProcessParams processParams;
    private Path outputDirectory;
    private Runnable onImageSelected;
    private FileCounts fileCounts = FileCounts.SINGLE_FILE;

    private final BooleanProperty closeAllEnabled = new SimpleBooleanProperty(false);
    private final BooleanProperty deleteSerEnabled = new SimpleBooleanProperty(false);
    private final BooleanProperty trimSerEnabled = new SimpleBooleanProperty(false);

    private final List<SessionMedia> mediaEntries = new ArrayList<>();
    private final AtomicInteger editedAnimations = new AtomicInteger();

    /**
     * Creates a new instance.
     */
    public MultipleImagesViewer() {
        getStyleClass().add("multiple-images-viewer");
        borderPane = new BorderPane();
        borderPane.prefWidthProperty().bind(widthProperty());
        borderPane.prefHeightProperty().bind(heightProperty());

        var sideBar = new VBox();
        sideBar.getStyleClass().add("image-list-sidebar");
        var categoriesContainer = new VBox();
        categoriesContainer.getStyleClass().add("image-list-categories");
        categories = categoriesContainer.getChildren();

        var actionsSection = createActionsSection();

        sideBar.getChildren().addAll(categoriesContainer, actionsSection);

        var scrollPane = new ScrollPane(sideBar);
        scrollPane.getStyleClass().add("image-list-scroll");
        scrollPane.setFitToWidth(true);
        scrollPane.visibleProperty().bind(Bindings.size(categories).greaterThan(0));
        sideScrollPane = scrollPane;
        borderPane.setLeft(scrollPane);
        getChildren().add(borderPane);
    }

    /**
     * Returns the width of the image-list sidebar, or 0 if it is not visible.
     * @return the sidebar width in pixels
     */
    public double computeImageListWidth() {
        return sideScrollPane != null && sideScrollPane.isVisible() ? sideScrollPane.getWidth() : 0;
    }

    /**
     * Returns the sidebar which lists the images.
     * @return the image list
     */
    public Node getImageList() {
        return sideScrollPane;
    }

    private VBox createActionsSection() {
        var actionsSection = new VBox();
        actionsSection.getStyleClass().add("category-pane");

        var nonReconstructionImageCount = Bindings.createIntegerBinding(() -> (int) viewerKinds.values().stream()
                .filter(kind -> kind != GeneratedImageKind.RECONSTRUCTION)
                .count(), viewerKinds);
        var collageAvailable = nonReconstructionImageCount.greaterThanOrEqualTo(2);

        actionsSection.visibleProperty().bind(collageAvailable.or(closeAllEnabled).or(deleteSerEnabled).or(trimSerEnabled));
        actionsSection.managedProperty().bind(actionsSection.visibleProperty());

        var titleLabel = new Label(message("actions"));
        titleLabel.getStyleClass().add("category-title");
        actionsSection.getChildren().add(titleLabel);

        var collageBox = createActionRow(message("create.collage"), null, this::createCollage);
        collageBox.visibleProperty().bind(collageAvailable);
        collageBox.managedProperty().bind(collageBox.visibleProperty());
        actionsSection.getChildren().add(collageBox);

        var crossFadeBox = createActionRow(message("create.crossfade"), null, this::createCrossFade);
        crossFadeBox.visibleProperty().bind(collageAvailable);
        crossFadeBox.managedProperty().bind(crossFadeBox.visibleProperty());
        actionsSection.getChildren().add(crossFadeBox);

        actionsSection.getChildren().add(createSerActionRow(message("action.delete.ser"), message("delete.ser.file.tooltip"), deleteSerEnabled, () -> {
            if (owner != null) {
                owner.deleteSerFile();
            }
        }));
        actionsSection.getChildren().add(createSerActionRow(message("action.trim.ser"), message("trim.ser.file.tooltip"), trimSerEnabled, () -> {
            if (owner != null) {
                owner.trimSerFile();
            }
        }));
        actionsSection.getChildren().add(createSerActionRow(message("action.close.all"), message("action.close.all.tooltip"), closeAllEnabled, () -> {
            if (owner != null) {
                owner.resetUI();
            }
        }));

        return actionsSection;
    }

    private HBox createActionRow(String label, String tooltip, Runnable action) {
        var box = new HBox();
        box.getStyleClass().add("category-row");
        box.setAlignment(Pos.CENTER_LEFT);
        var link = new Hyperlink(label);
        link.getStyleClass().add("category-link");
        if (tooltip != null) {
            link.setTooltip(new Tooltip(tooltip));
        }
        link.setOnAction(e -> action.run());
        box.getChildren().add(link);
        return box;
    }

    private HBox createSerActionRow(String label, String tooltip, BooleanProperty enabled, Runnable action) {
        var box = createActionRow(label, tooltip, action);
        box.visibleProperty().bind(enabled);
        box.managedProperty().bind(box.visibleProperty());
        return box;
    }

    /**
     * Enables or disables the "close all images" action.
     * @param enabled whether the action is available
     */
    public void setCloseAllEnabled(boolean enabled) {
        closeAllEnabled.set(enabled);
    }

    /**
     * Enables or disables the "delete the SER file" action.
     * @param enabled whether the action is available
     */
    public void setDeleteSerEnabled(boolean enabled) {
        deleteSerEnabled.set(enabled);
    }

    /**
     * Enables or disables the "trim the SER file" action.
     * @param enabled whether the action is available
     */
    public void setTrimSerEnabled(boolean enabled) {
        trimSerEnabled.set(enabled);
    }

    /**
     * Clears all images and categories from the viewer.
     */
    public void clear() {
        try {
            lock.lock();
            FxUtils.runLater(() -> {
                lock.lock();
                try {
                    safeCategories.clear();
                    categories.clear();
                    borderPane.setCenter(null);
                    showImageInfoOf(null);
                    imageViews.clear();
                    viewerTitles.clear();
                    viewerKinds.clear();
                    onShowHooks.clear();
                    linkToViewer.clear();
                    mediaEntries.clear();
                    importGroupSeqById.clear();
                } finally {
                    lock.unlock();
                }
            });
            selected = null;
            selectedKind = null;
            selectedView = null;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Collects the current content of the viewer (generated images and media)
     * into a {@link SessionData} suitable for export.
     *
     * @return the session data
     */
    public SessionData collectSessionData() {
        try {
            lock.lock();
            var images = new ArrayList<SessionImage>();
            for (var viewer : imageViews) {
                var image = viewer.getImage();
                if (image != null) {
                    images.add(new SessionImage(viewer.getKind(), viewer.getTitle(), viewer.getBaseName(), viewer.getDescription(), image));
                }
            }
            return new SessionData(images, new ArrayList<>(mediaEntries));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Returns whether the viewer currently holds any image or media.
     *
     * @return {@code true} if there is something to export
     */
    public boolean hasContent() {
        try {
            lock.lock();
            return !imageViews.isEmpty() || !mediaEntries.isEmpty();
        } finally {
            lock.unlock();
        }
    }

    private ImageViewer newImageViewer() {
        try {
            lock.lock();
            var controller = new ImageViewer();
            controller.init();
            controller.getImageView().setSelectionMemory(selectionMemory);
            imageViews.add(controller);
            return controller;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Registers a hook to be executed when a specific view is shown.
     * @param view the view to register the hook for
     * @param action the action to execute when the view is shown
     */
    public void registerOnShowHook(Object view, Runnable action) {
        try {
            lock.lock();
            onShowHooks.put(view, action);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Adds an image to the viewer.
     * @param listener the processing event listener
     * @param operation the progress operation
     * @param title the title of the image
     * @param baseName the base name for the file
     * @param kind the kind of generated image
     * @param description the description of the image
     * @param imageWrapper the image wrapper
     * @param file the file containing the image
     * @param params the processing parameters
     * @param popupViews map of popup views
     * @param pixelShift the pixel shift
     * @param transformer function to transform the viewer
     * @param onShow callback when the image is shown
     * @param <T> the type of the transformed viewer
     * @return the transformed viewer
     */
    public <T extends WithRootNode> T addImage(ProcessingEventListener listener,
                                               ProgressOperation operation,
                                               String title,
                                               String baseName,
                                               GeneratedImageKind kind,
                                               String description,
                                               ImageWrapper imageWrapper,
                                               File file,
                                               ProcessParams params,
                                               Map<String, ImageViewer> popupViews,
                                               PixelShift pixelShift,
                                               Function<? super ImageViewer, T> transformer,
                                               Consumer<? super ImageViewer> onShow) {
        return addImage(listener, operation, title, baseName, kind, description, imageWrapper, file, params,
                popupViews, pixelShift, 0, null, transformer, onShow);
    }

    public <T extends WithRootNode> T addImage(ProcessingEventListener listener,
                                               ProgressOperation operation,
                                               String title,
                                               String baseName,
                                               GeneratedImageKind kind,
                                               String description,
                                               ImageWrapper imageWrapper,
                                               File file,
                                               ProcessParams params,
                                               Map<String, ImageViewer> popupViews,
                                               PixelShift pixelShift,
                                               int scriptRunNumber,
                                               LocalDateTime runStartTime,
                                               Function<? super ImageViewer, T> transformer,
                                               Consumer<? super ImageViewer> onShow) {
        return addImageInternal(null, null, listener, operation, title, baseName, kind, description, imageWrapper,
                file, params, popupViews, pixelShift, scriptRunNumber, runStartTime, transformer, onShow);
    }

    /**
     * Adds an image inside a named group. Images are still split into their kind categories,
     * but each category is namespaced by the group id and labelled with the group title, so an
     * imported session gets its own set of categories instead of merging into the existing ones.
     */
    public <T extends WithRootNode> T addImageToGroup(String groupId,
                                                      String groupTitle,
                                                      ProcessingEventListener listener,
                                                      ProgressOperation operation,
                                                      String title,
                                                      String baseName,
                                                      GeneratedImageKind kind,
                                                      String description,
                                                      ImageWrapper imageWrapper,
                                                      File file,
                                                      ProcessParams params,
                                                      Map<String, ImageViewer> popupViews,
                                                      PixelShift pixelShift,
                                                      Function<? super ImageViewer, T> transformer,
                                                      Consumer<? super ImageViewer> onShow) {
        return addImageInternal(groupId, groupTitle, listener, operation, title, baseName, kind, description, imageWrapper,
                file, params, popupViews, pixelShift, 0, null, transformer, onShow);
    }

    private <T extends WithRootNode> T addImageInternal(String groupId,
                                                        String groupTitle,
                                                        ProcessingEventListener listener,
                                                        ProgressOperation operation,
                                                        String title,
                                                        String baseName,
                                                        GeneratedImageKind kind,
                                                        String description,
                                                        ImageWrapper imageWrapper,
                                                        File file,
                                                        ProcessParams params,
                                                        Map<String, ImageViewer> popupViews,
                                                        PixelShift pixelShift,
                                                        int scriptRunNumber,
                                                        LocalDateTime runStartTime,
                                                        Function<? super ImageViewer, T> transformer,
                                                        Consumer<? super ImageViewer> onShow) {
        try {
            lock.lock();

            CategoryPane category;
            String badge = null;
            String badgeTooltip = null;
            if (groupId != null) {
                category = getOrCreateGroupCategory(kind.displayCategory(), groupId, groupTitle);
            } else {
                var scope = resolveRunScope(kind, scriptRunNumber, runStartTime);
                category = scope.category();
                badge = scope.badge();
                badgeTooltip = scope.badgeTooltip();
            }
            var viewer = newImageViewer();
            viewer.setFileCounts(fileCounts);
            var transformed = transformer.apply(viewer);
            viewerTitles.put(viewer, title);
            viewerKinds.put(viewer, kind);
            viewer.setup(
                    listener,
                    operation,
                    title,
                    baseName,
                    kind,
                    description,
                    imageWrapper,
                    file,
                    params,
                    popupViews,
                    imageViews
            );
            Function<ImageWrapper, ImageViewer> copyFactory = imageToDisplay -> {
                var clonedTitle = title + " " + message("clone.suffix");
                var clonedBaseName = baseName + "_copy";
                return addImageInternal(groupId, groupTitle, listener, operation, clonedTitle, clonedBaseName, kind, description,
                        imageToDisplay, file, params, popupViews, pixelShift, scriptRunNumber, runStartTime, v -> v, onShow);
            };
            viewer.setAnnotatedCopyFactory(copyFactory);
            Runnable onClone = () -> {
                var clone = copyFactory.apply(imageWrapper.copy());
                if (clone != null) {
                    clone.suppressAnnotationWarning();
                }
                viewer.suppressAnnotationWarning();
            };
            var hyperlink = category.addImage(title, pixelShift, badge, badgeTooltip, link -> {
                if (onImageSelected != null) {
                    onImageSelected.run();
                }
                categories().forEach(CategoryPane::clearSelection);
                if (selectedView instanceof ImageViewer previous && previous != viewer) {
                    previous.hideOverlayPanel();
                }
                FxUtils.runLater(() -> {
                    borderPane.setCenter(transformed.getRoot());
                    var hook = onShowHooks.get(transformed);
                    if (hook != null) {
                        hook.run();
                    }
                });
                selected = link;
                selectedKind = kind;
                selectedView = viewer;
                showImageInfoOf(viewer);
                onShow.accept(viewer);
                viewer.display();
            }, this::onClose, newTitle -> {
                try {
                    lock.lock();
                    viewerTitles.put(viewer, newTitle);
                } finally {
                    lock.unlock();
                }
            }, onClone);

            linkToViewer.put(hyperlink, viewer);
            if (selected == null) {
                category.selectFirst();
                hyperlink.fire();
            } else if (isUserInitiated(kind) || shouldSelectAutomatically(params, kind, pixelShift)) {
                hyperlink.fire();
            }
            return transformed;
        } finally {
            lock.unlock();
        }
    }

    private void onClose(Hyperlink link) {
        if (selected == link) {
            borderPane.setCenter(null);
            selected = null;
            showImageInfoOf(null);
        }

        lock.lock();
        try {
            var viewer = linkToViewer.remove(link);
            if (viewer != null) {
                imageViews.remove(viewer);
                viewerTitles.remove(viewer);
                viewerKinds.remove(viewer);
            }
        } finally {
            lock.unlock();
        }
    }

    /**
     * Adds a video to the viewer.
     * @param kind the kind of generated image
     * @param title the title of the video
     * @param filePath the path to the video file
     * @param description the description of the video
     * @return the media player for the video
     */
    public MediaPlayer addVideo(GeneratedImageKind kind,
                                String title,
                                Path filePath,
                                String description) {
        return addVideo(kind, title, filePath, description, 0, null);
    }

    /**
     * Adds a video to the viewer, placing it in the timestamped section of the
     * given script run when applicable.
     * @param kind the kind of generated image
     * @param title the title of the video
     * @param filePath the path to the video file
     * @param description the description of the video
     * @param scriptRunNumber the script run number, or 0 if not run-scoped
     * @param runStartTime the script run start time, or {@code null} if not run-scoped
     * @return the media player for the video
     */
    public MediaPlayer addVideo(GeneratedImageKind kind,
                                String title,
                                Path filePath,
                                String description,
                                int scriptRunNumber,
                                LocalDateTime runStartTime) {
        try {
            lock.lock();
            var scope = resolveRunScope(kind, scriptRunNumber, runStartTime);
            return addVideoEntry(kind, title, filePath, description, scope, selected == null || isUserInitiated(kind));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Adds an animation to the viewer, as an animated GIF or as a video depending on its file.
     * @param kind the kind of generated image
     * @param title the title of the animation
     * @param filePath the path to the animation file
     * @param description the description of the animation
     */
    public void addAnimation(GeneratedImageKind kind, String title, Path filePath, String description) {
        try {
            lock.lock();
            addAnimationEntry(kind, title, filePath, description, resolveRunScope(kind, 0, null), selected == null || isUserInitiated(kind));
        } finally {
            lock.unlock();
        }
    }

    private void addAnimationEntry(GeneratedImageKind kind, String title, Path filePath, String description, RunScope scope, boolean select) {
        if (filePath.getFileName().toString().toLowerCase(Locale.US).endsWith(".gif")) {
            addAnimatedGifEntry(kind, title, filePath, description, scope, select);
        } else {
            addVideoEntry(kind, title, filePath, description, scope, select);
        }
    }

    private MediaPlayer addVideoEntry(GeneratedImageKind kind, String title, Path filePath, String description, RunScope scope, boolean select) {
        var category = scope.category();
        mediaEntries.add(new SessionMedia(kind, title, description, filePath, SessionMedia.Type.VIDEO));
        var media = createMedia(filePath);
        var mediaPlayer = new MediaPlayer(media);
        var viewer = new MediaView(mediaPlayer);
        // Create the buttons
        var rewindButton = createButton("<<");
        var playButton = createButton(I18N.string(JSolEx.class, "common", "media.play"));
        var stopButton = createButton(I18N.string(JSolEx.class, "common", "media.stop"));
        var openButton = createButton(message("open.in.files"));
        openButton.setOnAction(e -> ExplorerSupport.openInExplorer(filePath));
        var editButton = createButton(message("edit.animation"));
        editButton.setOnAction(e -> openAnimationEditor(editButton, kind, title, filePath, scope, mediaPlayer.getCurrentTime().toSeconds()));
        mediaPlayer.setOnEndOfMedia(() -> mediaPlayer.seek(Duration.ZERO));
        playButton.setOnAction(e -> mediaPlayer.play());
        stopButton.setOnAction(e -> mediaPlayer.stop());
        rewindButton.setOnAction(e -> {
            mediaPlayer.stop();
            mediaPlayer.seek(Duration.ZERO);
        });
        var buttonBox = new HBox(playButton, stopButton, rewindButton, editButton, openButton);
        buttonBox.setSpacing(10);
        var contentBox = new VBox(new ScrollPane(viewer), buttonBox);
        if (description != null && !description.isBlank()) {
            var descriptionArea = createDescriptionArea(description);
            contentBox.getChildren().add(descriptionArea);
        }
        contentBox.setAlignment(Pos.CENTER);
        viewer.fitWidthProperty().bind(widthProperty());
        viewer.fitHeightProperty().bind(heightProperty().subtract(buttonBox.heightProperty()));
        var hyperlink = category.addVideo(title, scope.badge(), scope.badgeTooltip(), link -> {
            categories().forEach(CategoryPane::clearSelection);
            FxUtils.runLater(() -> borderPane.setCenter(contentBox));
            selected = link;
            selectedView = contentBox;
            showImageInfoOf(null);
        }, this::onClose);
        if (select) {
            hyperlink.fire();
        }
        return mediaPlayer;
    }

    /**
     * Adds an animated GIF to the viewer.
     * @param kind the kind of generated image
     * @param title the title of the animation
     * @param filePath the path to the GIF file
     * @param description the description of the animation
     */
    public void addAnimatedGif(GeneratedImageKind kind,
                               String title,
                               Path filePath,
                               String description) {
        addAnimatedGif(kind, title, filePath, description, 0, null);
    }

    /**
     * Adds an animated GIF to the viewer, placing it in the timestamped section of
     * the given script run when applicable.
     * @param kind the kind of generated image
     * @param title the title of the animation
     * @param filePath the path to the GIF file
     * @param description the description of the animation
     * @param scriptRunNumber the script run number, or 0 if not run-scoped
     * @param runStartTime the script run start time, or {@code null} if not run-scoped
     */
    public void addAnimatedGif(GeneratedImageKind kind,
                               String title,
                               Path filePath,
                               String description,
                               int scriptRunNumber,
                               LocalDateTime runStartTime) {
        try {
            lock.lock();
            var scope = resolveRunScope(kind, scriptRunNumber, runStartTime);
            addAnimatedGifEntry(kind, title, filePath, description, scope, selected == null || isUserInitiated(kind));
        } finally {
            lock.unlock();
        }
    }

    private void addAnimatedGifEntry(GeneratedImageKind kind, String title, Path filePath, String description, RunScope scope, boolean select) {
        var category = scope.category();
        mediaEntries.add(new SessionMedia(kind, title, description, filePath, SessionMedia.Type.GIF));
        var image = new Image(filePath.toUri().toString());
        var imageView = new ImageView(image);
        imageView.setPreserveRatio(true);

        var openButton = createButton(message("open.in.files"));
        openButton.setOnAction(e -> ExplorerSupport.openInExplorer(filePath));
        var editButton = createButton(message("edit.animation"));
        editButton.setOnAction(e -> openAnimationEditor(editButton, kind, title, filePath, scope, 0));

        var buttonBox = new HBox(editButton, openButton);
        buttonBox.setSpacing(10);
        buttonBox.setAlignment(Pos.CENTER);

        var contentBox = new VBox(new ScrollPane(imageView), buttonBox);
        if (description != null && !description.isBlank()) {
            var descriptionArea = createDescriptionArea(description);
            contentBox.getChildren().add(descriptionArea);
        }
        contentBox.setAlignment(Pos.CENTER);
        imageView.fitWidthProperty().bind(widthProperty());
        imageView.fitHeightProperty().bind(heightProperty().subtract(buttonBox.heightProperty()));

        var hyperlink = category.addVideo(title, scope.badge(), scope.badgeTooltip(), link -> {
            categories().forEach(CategoryPane::clearSelection);
            FxUtils.runLater(() -> borderPane.setCenter(contentBox));
            selected = link;
            selectedView = contentBox;
            showImageInfoOf(null);
        }, this::onClose);
        if (select) {
            hyperlink.fire();
        }
    }

    private void openAnimationEditor(Button editButton, GeneratedImageKind kind, String title, Path filePath, RunScope scope, double positionSeconds) {
        if (editButton.getGraphic() != null) {
            return;
        }
        var waiting = new ProgressIndicator();
        waiting.setMaxSize(16, 16);
        editButton.setGraphic(waiting);
        BackgroundOperations.async(() -> {
            try {
                var frame = AnimationEditor.readFrame(filePath, positionSeconds);
                FxUtils.runLater(() -> {
                    editButton.setGraphic(null);
                    AnimationEditorDialog.open(owner.getMainStage(), frame, operations -> {
                        if (!operations.isEmpty()) {
                            applyAnimationEdit(kind, title, filePath, scope, operations);
                        }
                    });
                });
            } catch (Exception e) {
                FxUtils.runLater(() -> editButton.setGraphic(null));
                reportAnimationError(e);
            }
        });
    }

    private void applyAnimationEdit(GeneratedImageKind kind, String title, Path filePath, RunScope source, List<AnimationEditor.Operation> operations) {
        BackgroundOperations.async(() -> {
            var id = editedAnimations.incrementAndGet();
            var fileName = filePath.getFileName().toString();
            var dot = fileName.lastIndexOf('.');
            var targetBase = filePath.resolveSibling(fileName.substring(0, dot) + "-edited-" + id);
            var operation = owner.createRootOperation(message("editing.animation")).createChild(title);
            owner.updateProgress(operation);
            try {
                var result = AnimationEditor.transform(filePath, targetBase, operations, progress -> owner.updateProgress(operation.update(progress)));
                var resultTitle = String.format(message("edited.animation"), title, id);
                FxUtils.runLater(() -> {
                    try {
                        lock.lock();
                        var scope = resolveRunScope(kind, source.runNumber(), source.runStartTime());
                        addAnimationEntry(kind, resultTitle, result, null, scope, true);
                    } finally {
                        lock.unlock();
                    }
                });
            } catch (Exception e) {
                reportAnimationError(e);
            } finally {
                owner.updateProgress(operation.complete());
            }
        });
    }

    private static void reportAnimationError(Exception e) {
        var details = logError(e);
        FxUtils.runLater(() -> AlertFactory.error(details).showAndWait());
    }

    private static TextArea createDescriptionArea(String description) {
        var descriptionArea = new TextArea(description);
        descriptionArea.setEditable(false);
        descriptionArea.setWrapText(true);
        descriptionArea.getStyleClass().add("description-area");
        descriptionArea.setPrefRowCount(2);
        descriptionArea.setMaxHeight(60);
        return descriptionArea;
    }

    private static Media createMedia(Path filePath) {
        if (System.getProperty("os.name").toLowerCase().contains("windows")) {
            // Under Windows we'll have to copy the file, otherwise if the user tries to overwrite it
            // for example because of re-running a script which writes the file in the same location,
            // file writing will fail because the media player has locked the file
            try {
                var tempFile = TemporaryFolder.newTempFile("jsolex", ".mp4");
                Files.copy(filePath, tempFile, StandardCopyOption.REPLACE_EXISTING);
                return new Media(tempFile.toUri().toString());
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        return new Media(filePath.toUri().toString());
    }

    /**
     * Indicates whether an image of the given kind is the direct result of an explicit
     * user action (cropping, generating a custom panel or animation). Such results are
     * always brought to the front when added, since the user is waiting for them.
     *
     * @param kind the generated image kind
     * @return true if the result should be opened immediately
     */
    private static boolean isUserInitiated(GeneratedImageKind kind) {
        return kind == GeneratedImageKind.CROPPED || kind == GeneratedImageKind.CROSSFADE;
    }

    private boolean shouldSelectAutomatically(ProcessParams params, GeneratedImageKind kind, PixelShift pixelShift) {
        var idx = DEFAULT_IMAGE_TO_SHOW.indexOf(kind);
        if (idx == -1) {
            return false;
        }
        if (selectedKind == null) {
            return true;
        }
        var selectedIdx = DEFAULT_IMAGE_TO_SHOW.indexOf(selectedKind);
        if (selectedIdx >= 0 && idx > selectedIdx) {
            return false;
        }
        if (pixelShift == null || pixelShift.pixelShift() == params.spectrumParams().pixelShift()) {
            return true;
        }
        return false;
    }

    /**
     * Shows an image which was added to this viewer.
     * @param viewer the viewer of the image
     */
    public void show(ImageViewer viewer) {
        try {
            lock.lock();
            linkToViewer.entrySet().stream()
                    .filter(entry -> entry.getValue() == viewer)
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .ifPresent(Hyperlink::fire);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Returns the currently selected image viewer.
     * @return the selected viewer, or null if the selected view is not an image viewer
     */
    public ImageViewer getSelectedViewer() {
        if (selectedView instanceof ImageViewer viewer) {
            return viewer;
        }
        return null;
    }

    private CategoryPane getOrCreateCategory(GeneratedImageKind kind) {
        var category = kind.displayCategory();
        return categories()
                .filter(t -> t.getProperties().get(DisplayCategory.class) == category)
                .findFirst()
                .orElseGet(() -> addCategory(category));
    }

    private record RunScope(CategoryPane category, String badge, String badgeTooltip, int runNumber, LocalDateTime runStartTime) {
    }

    private RunScope resolveRunScope(GeneratedImageKind kind, int scriptRunNumber, LocalDateTime runStartTime) {
        if (scriptRunNumber > 0 && kind == GeneratedImageKind.IMAGE_MATH) {
            var prefix = message("displayCategory." + DisplayCategory.IMAGE_MATH.name());
            var badge = "#" + scriptRunNumber;
            var badgeTooltip = String.format(message("script.run.tooltip"), prefix, scriptRunNumber, RUN_TOOLTIP_FORMAT.format(runStartTime));
            return new RunScope(getOrCreateRunCategory(scriptRunNumber, runStartTime), badge, badgeTooltip, scriptRunNumber, runStartTime);
        }
        return new RunScope(getOrCreateCategory(kind), null, null, 0, null);
    }

    private CategoryPane getOrCreateRunCategory(int runNumber, LocalDateTime startTime) {
        return categories()
                .filter(t -> Integer.valueOf(runNumber).equals(t.getProperties().get(RUN_NUMBER_KEY)))
                .findFirst()
                .orElseGet(() -> addRunCategory(runNumber, startTime));
    }

    private CategoryPane getOrCreateGroupCategory(DisplayCategory category, String groupId, String title) {
        return categories()
                .filter(t -> groupId.equals(t.getProperties().get(GROUP_ID_KEY)) && t.getProperties().get(DisplayCategory.class) == category)
                .findFirst()
                .orElseGet(() -> addGroupCategory(category, groupId, title));
    }

    private CategoryPane addGroupCategory(DisplayCategory category, String groupId, String title) {
        var label = message("displayCategory." + category.name()) + " (" + title + ")";
        var pane = new CategoryPane(label, e -> {
            categories.remove(e);
            safeCategories.remove(e);
        });
        pane.setMinWidth(190);
        pane.getProperties().put(DisplayCategory.class, category);
        pane.getProperties().put(GROUP_ID_KEY, groupId);
        pane.getProperties().put(GROUP_SEQ_KEY, importGroupSeqById.computeIfAbsent(groupId, unused -> importGroupSequence.incrementAndGet()));
        pane.getStyleClass().add("run-pane");
        return registerCategory(pane);
    }

    private Stream<CategoryPane> categories() {
        return safeCategories.stream();
    }

    private CategoryPane addCategory(DisplayCategory category) {
        var categoryPane = new CategoryPane(message("displayCategory." + category.name()), e -> {
            categories.remove(e);
            safeCategories.remove(e);
        });
        categoryPane.setMinWidth(190);
        categoryPane.getProperties().put(DisplayCategory.class, category);
        return registerCategory(categoryPane);
    }

    private CategoryPane addRunCategory(int runNumber, LocalDateTime startTime) {
        var prefix = message("displayCategory." + DisplayCategory.IMAGE_MATH.name());
        var title = String.format(message("script.run.section"), prefix, runNumber, RUN_TITLE_FORMAT.format(startTime));
        var runPane = new CategoryPane(title, e -> {
            categories.remove(e);
            safeCategories.remove(e);
        });
        runPane.setMinWidth(190);
        runPane.getProperties().put(RUN_NUMBER_KEY, runNumber);
        runPane.getStyleClass().add("run-pane");
        return registerCategory(runPane);
    }

    private CategoryPane registerCategory(CategoryPane pane) {
        safeCategories.add(pane);
        safeCategories.sort(Comparator.comparingInt(MultipleImagesViewer::sortKey));
        FxUtils.runLater(() -> categories.setAll(safeCategories));
        return pane;
    }

    private static int sortKey(CategoryPane pane) {
        var groupSeq = (Integer) pane.getProperties().get(GROUP_SEQ_KEY);
        if (groupSeq != null) {
            return GROUP_SORT_BASE + groupSeq * 100 + categoryOf(pane).ordinal();
        }
        var runNumber = (Integer) pane.getProperties().get(RUN_NUMBER_KEY);
        if (runNumber != null) {
            return -runNumber;
        }
        return categoryOf(pane).ordinal();
    }

    private static DisplayCategory categoryOf(CategoryPane pane) {
        return (DisplayCategory) pane.getProperties().get(DisplayCategory.class);
    }

    /**
     * Information about an image in the viewer.
     * @param image the image wrapper
     * @param title the image title
     * @param kind the kind of generated image
     * @param spectroSolHubImageKind the SpectroSolHub-specific image kind for IMAGE_MATH outputs, or null
     */
    public record ImageInfo(ImageWrapper image, String title, GeneratedImageKind kind, String spectroSolHubImageKind, boolean annotated) {
    }

    /**
     * Returns all available images with their information.
     * @return list of image information
     */
    public List<ImageInfo> getAllAvailableImagesWithInfo() {
        lock.lock();
        try {
            return imageViews.stream()
                    .filter(viewer -> viewer.getStretchedImage() != null)
                    .map(viewer -> {
                        var stretched = viewer.getStretchedImageWithOverlays();
                        var spectroSolHubKind = stretched.findMetadata(SpectroSolHubImageKind.class)
                                .map(SpectroSolHubImageKind::value)
                                .orElse(null);
                        return new ImageInfo(
                                stretched,
                                getImageTitle(viewer),
                                getImageKind(viewer),
                                spectroSolHubKind,
                                viewer.hasActiveOverlays()
                        );
                    })
                    .toList();
        } finally {
            lock.unlock();
        }
    }

    private String getImageTitle(ImageViewer viewer) {
        return viewerTitles.getOrDefault(viewer, "Image");
    }

    private GeneratedImageKind getImageKind(ImageViewer viewer) {
        return viewerKinds.get(viewer);
    }

    /**
     * Sets the context for collage creation.
     * @param owner the JSolEx interface owner
     * @param processParams the processing parameters
     * @param outputDirectory the output directory
     */
    public void setCollageContext(JSolExInterface owner, ProcessParams processParams, Path outputDirectory) {
        this.owner = owner;
        this.processParams = processParams;
        this.outputDirectory = outputDirectory;
    }

    /**
     * Sets the number of files processed by the current run, which image overlays can display.
     * @param fileCounts the file counts
     */
    public void setFileCounts(FileCounts fileCounts) {
        lock.lock();
        try {
            this.fileCounts = fileCounts;
            imageViews.forEach(viewer -> viewer.setFileCounts(fileCounts));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Returns the size of the selected image and the position and value of the
     * pixel under the mouse, or an empty text when no image is selected.
     *
     * @return the information about the selected image
     */
    public ReadOnlyStringProperty selectedImageInfoProperty() {
        return selectedImageInfo.getReadOnlyProperty();
    }

    private void showImageInfoOf(ImageViewer viewer) {
        selectedImageInfo.unbind();
        if (viewer == null) {
            selectedImageInfo.set("");
        } else {
            selectedImageInfo.bind(viewer.imageInfoProperty());
        }
    }

    /**
     * Registers a callback invoked whenever the user selects an image link.
     * @param onImageSelected the callback to run on image selection
     */
    public void setOnImageSelected(Runnable onImageSelected) {
        this.onImageSelected = onImageSelected;
    }

    private void createCollage() {
        openImageSelectionWindow("collage", CollageController::setup);
    }

    private void createCrossFade() {
        openImageSelectionWindow("crossfade", CrossFadeController::setup);
    }

    private <C> void openImageSelectionWindow(String name, ImageSelectionSetup<C> setup) {
        if (owner == null) {
            return;
        }
        BackgroundOperations.async(() -> {
            var availableImagesWithInfo = getAllAvailableImagesWithInfo();
            if (!availableImagesWithInfo.isEmpty()) {
                FxUtils.runLater(() -> showImageSelectionWindow(name, setup, availableImagesWithInfo));
            }
        });
    }

    private <C> void showImageSelectionWindow(String name, ImageSelectionSetup<C> setup, List<ImageInfo> availableImagesWithInfo) {
        var fxmlLoader = I18N.fxmlLoader(JSolEx.class, name);
        try {
            var stage = FXUtils.newStage();
            var node = (Parent) fxmlLoader.load();
            var controller = fxmlLoader.<C>getController();
            var params = processParams != null ? processParams : ProcessParams.loadDefaults();
            var outputDir = outputDirectory != null ? outputDirectory : Path.of(System.getProperty("user.home"));
            setup.setup(controller, stage, owner, availableImagesWithInfo, outputDir, params);
            Scene scene = JSolEx.newScene(node);
            stage.setTitle(I18N.string(JSolEx.class, name, "frame.title"));
            stage.setScene(scene);
            stage.setMaximized(true);
            stage.show();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @FunctionalInterface
    private interface ImageSelectionSetup<C> {
        void setup(C controller, Stage stage, JSolExInterface owner, List<ImageInfo> images, Path outputDirectory, ProcessParams processParams);
    }

    private static Button createButton(String text) {
        var button = new Button(text);
        button.getStyleClass().add("image-viewer-button");
        button.setMinSize(Button.USE_PREF_SIZE, Button.USE_PREF_SIZE);
        return button;
    }

}
