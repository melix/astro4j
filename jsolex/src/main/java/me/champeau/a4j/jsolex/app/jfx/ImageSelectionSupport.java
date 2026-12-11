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

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import me.champeau.a4j.jsolex.app.JSolEx;
import me.champeau.a4j.jsolex.app.util.FxUtils;
import me.champeau.a4j.jsolex.processing.file.FileNamingStrategy;
import me.champeau.a4j.jsolex.processing.params.ProcessParams;
import me.champeau.a4j.jsolex.processing.util.BackgroundOperations;
import me.champeau.a4j.jsolex.processing.util.ImageWrapper;
import me.champeau.a4j.jsolex.processing.util.ThumbnailGenerator;
import me.champeau.a4j.math.regression.Ellipse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Shared building blocks of the windows where the user picks images of the
 * viewer by dragging them from a strip of thumbnails onto slots.
 */
final class ImageSelectionSupport {
    private static final Logger LOGGER = LoggerFactory.getLogger(ImageSelectionSupport.class);

    static final String FILLED_SLOT_STYLE = "-fx-border-color: lightgray; -fx-border-style: solid; -fx-border-width: 1; -fx-background-color: white;";
    static final String HIGHLIGHTED_SLOT_STYLE = "-fx-border-color: #0078d4; -fx-border-style: solid; -fx-border-width: 2; -fx-background-color: #e6f3ff;";

    private static final String THUMBNAIL_STYLE = "-fx-border-color: lightgray; -fx-border-radius: 4; -fx-background-color: white; -fx-background-radius: 4;";
    private static final String HOVERED_THUMBNAIL_STYLE = "-fx-border-color: #0078d4; -fx-border-radius: 4; -fx-background-color: #f3f9ff; -fx-background-radius: 4;";
    private static final String DRAGGED_THUMBNAIL_STYLE = "-fx-border-color: #0078d4; -fx-border-width: 2; -fx-border-radius: 4; -fx-background-color: #e6f3ff; -fx-background-radius: 4;";
    private static final int THUMBNAIL_SIZE = 70;
    private static final int DEFAULT_SLOT_THUMBNAIL_SIZE = 150;

    private ImageSelectionSupport() {
    }

    static List<MultipleImagesViewer.ImageInfo> sorted(List<MultipleImagesViewer.ImageInfo> images) {
        return images.stream()
                .sorted(Comparator.comparing((MultipleImagesViewer.ImageInfo img) -> img.kind().displayCategory().ordinal())
                        .thenComparing(img -> img.kind().ordinal())
                        .thenComparing(MultipleImagesViewer.ImageInfo::title))
                .toList();
    }

    static List<MultipleImagesViewer.ImageInfo> withSolarDisk(List<MultipleImagesViewer.ImageInfo> images) {
        return images.stream()
                .filter(imageInfo -> imageInfo.image().findMetadata(Ellipse.class).isPresent())
                .toList();
    }

    static FileNamingStrategy createNamingStrategy(ProcessParams processParams) {
        var processingDate = LocalDateTime.now();
        return new FileNamingStrategy(
                processParams.extraParams().fileNamePattern(),
                processParams.extraParams().datetimeFormat(),
                processParams.extraParams().dateFormat(),
                processingDate,
                JSolEx.createFakeHeader(processingDate));
    }

    static String emptySlotStyle(String backgroundColor) {
        return "-fx-border-color: #ddd; -fx-border-style: dashed; -fx-border-width: 2; -fx-background-color: " + backgroundColor + ";";
    }

    private static void loadThumbnailAsync(ImageWrapper source, int width, int height, ImageView target, String label) {
        BackgroundOperations.asyncIo(() -> {
            try {
                var thumbnail = ThumbnailGenerator.generateThumbnail(source, width, height);
                var writable = WritableImageSupport.asWritable(thumbnail);
                FxUtils.runLater(() -> target.setImage(writable));
            } catch (Exception e) {
                LOGGER.error("Failed to generate thumbnail for {}", label, e);
            }
        });
    }

    static void populateStrip(HBox strip, List<MultipleImagesViewer.ImageInfo> images) {
        strip.getChildren().clear();
        for (int i = 0; i < images.size(); i++) {
            strip.getChildren().add(createStripThumbnail(images.get(i), i));
        }
    }

    private static VBox createStripThumbnail(MultipleImagesViewer.ImageInfo imageInfo, int index) {
        var imageView = new ImageView();
        imageView.setFitWidth(THUMBNAIL_SIZE);
        imageView.setFitHeight(THUMBNAIL_SIZE);
        imageView.setPreserveRatio(true);
        loadThumbnailAsync(imageInfo.image(), THUMBNAIL_SIZE, THUMBNAIL_SIZE, imageView, imageInfo.title());

        var label = new Label(imageInfo.title());
        label.setStyle("-fx-font-size: 0.75em; -fx-text-alignment: center;");
        label.setMaxWidth(80);
        label.setWrapText(true);
        label.setMaxHeight(30);

        var container = new VBox(2);
        container.setAlignment(Pos.CENTER);
        container.setPadding(new Insets(4));
        container.setPrefHeight(110);
        container.setMaxHeight(110);
        container.getChildren().addAll(imageView, label);
        container.setStyle(THUMBNAIL_STYLE);
        Tooltip.install(container, new Tooltip(imageInfo.title()));

        container.setOnMouseEntered(e -> container.setStyle(HOVERED_THUMBNAIL_STYLE));
        container.setOnMouseExited(e -> container.setStyle(THUMBNAIL_STYLE));
        container.setOnDragDetected(event -> {
            var dragboard = container.startDragAndDrop(TransferMode.COPY);
            var content = new ClipboardContent();
            content.putString(String.valueOf(index));
            dragboard.setContent(content);
            container.setStyle(DRAGGED_THUMBNAIL_STYLE);
            event.consume();
        });
        container.setOnDragDone(event -> {
            container.setStyle(THUMBNAIL_STYLE);
            event.consume();
        });
        return container;
    }

    static Optional<MultipleImagesViewer.ImageInfo> findDraggedImage(Dragboard dragboard, List<MultipleImagesViewer.ImageInfo> images) {
        return parseIndex(dragboard.hasString() ? dragboard.getString() : null, images.size()).map(images::get);
    }

    static Optional<Integer> parseIndex(Object value, int size) {
        if (value instanceof String text) {
            try {
                var index = Integer.parseInt(text);
                if (index >= 0 && index < size) {
                    return Optional.of(index);
                }
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    static void showPlaceholder(StackPane container, String backgroundColor) {
        var placeholder = new Label(I18N.string(JSolEx.class, "common", "collage.drop.image"));
        placeholder.setStyle("-fx-text-fill: gray; -fx-font-style: italic;");
        placeholder.setAlignment(Pos.CENTER);
        container.getChildren().setAll(placeholder);
        container.setStyle(emptySlotStyle(backgroundColor));
    }

    static void showImage(StackPane container, MultipleImagesViewer.ImageInfo imageInfo) {
        var imageView = new ImageView();
        imageView.fitWidthProperty().bind(container.widthProperty().subtract(10));
        imageView.fitHeightProperty().bind(container.heightProperty().subtract(10));
        imageView.setPreserveRatio(true);
        var width = (int) container.getWidth();
        var height = (int) container.getHeight();
        loadThumbnailAsync(
                imageInfo.image(),
                width > 0 ? width : DEFAULT_SLOT_THUMBNAIL_SIZE,
                height > 0 ? height : DEFAULT_SLOT_THUMBNAIL_SIZE,
                imageView,
                imageInfo.title()
        );

        var label = new Label(imageInfo.title());
        label.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: white; -fx-padding: 2 4 2 4; -fx-font-size: 10px; -fx-background-radius: 3;");
        label.setMaxWidth(Double.MAX_VALUE);
        label.setWrapText(true);
        StackPane.setAlignment(label, Pos.BOTTOM_CENTER);

        container.getChildren().setAll(imageView, label);
        container.setStyle(FILLED_SLOT_STYLE);
    }
}
