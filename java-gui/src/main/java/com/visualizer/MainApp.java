package com.visualizer;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.*;
import java.util.Optional;

public class MainApp extends Application {
    private File selectedFile;
    private final Gson gson = new Gson();

    public static void main(String[] args) { launch(args); }

    @Override
    public void start(Stage stage) {
        stage.setTitle("Dynamic Algorithm Visualizer & Optimizer (MVP)");

        ComboBox<String> langCombo = new ComboBox<>(FXCollections.observableArrayList(
                "python", "cpp", "java", "javascript", "rust", "go", "php"
        ));
        langCombo.getSelectionModel().selectFirst();

        Button chooseBtn = new Button("Choose file");
        Label fileLabel = new Label("No file selected");
        chooseBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            File f = fc.showOpenDialog(stage);
            if (f != null) { selectedFile = f; fileLabel.setText(f.getAbsolutePath()); }
        });

        Button runBtn = new Button("Run");
        ListView<String> events = new ListView<>();
        events.setPrefHeight(400);
        Label profileLabel = new Label("Profile: -");
        TextArea suggestions = new TextArea();
        suggestions.setEditable(false);
        suggestions.setPrefRowCount(4);

        runBtn.setOnAction(e -> {
            if (selectedFile == null) {
                Alert a = new Alert(Alert.AlertType.WARNING, "Pick a file first"); a.showAndWait(); return;
            }
            runBtn.setDisable(true);
            events.getItems().clear();
            suggestions.clear();
            profileLabel.setText("Profile: running...");
            String lang = langCombo.getValue();
            new Thread(() -> runAndStream(lang, selectedFile.getAbsolutePath(), events, profileLabel, suggestions, runBtn)).start();
        });

        HBox top = new HBox(8, langCombo, chooseBtn, fileLabel, runBtn);
        top.setPadding(new Insets(8));
        VBox root = new VBox(8, top, events, profileLabel, new Label("Suggestions:"), suggestions);
        root.setPadding(new Insets(8));

        Scene scene = new Scene(root, 900, 600);
        stage.setScene(scene);
        stage.show();
    }

    private void runAndStream(String lang, String filePath, ListView<String> events, Label profileLabel, TextArea suggestions, Button runBtn) {
        try {
            File backendBin = new File("../backend/build/algo_runner");
            ProcessBuilder pb;
            if (backendBin.exists()) {
                pb = new ProcessBuilder(backendBin.getAbsolutePath(), "--lang", lang, "--file", filePath);
            } else if (lang.equals("python")) {
                pb = new ProcessBuilder("python3", "../backend/runners/python_runner.py", filePath);
            } else {
                Platform.runLater(() -> {
                    Alert a = new Alert(Alert.AlertType.ERROR, "Backend not built and runner for " + lang + " not available."); a.showAndWait();
                    runBtn.setDisable(false);
                });
                return;
            }

            pb.redirectErrorStream(true);
            Process p = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                String l = line;
                Platform.runLater(() -> {
                    try {
                        JsonElement je = gson.fromJson(l, JsonElement.class);
                        if (je != null && je.isJsonObject()) {
                            JsonObject jo = je.getAsJsonObject();
                            String type = jo.has("type") ? jo.get("type").getAsString() : "event";
                            if (type.equals("profile")) {
                                profileLabel.setText("Profile: " + jo.toString());
                                suggestions.setText(generateSuggestions(jo));
                            } else {
                                events.getItems().add(jo.toString());
                            }
                        } else {
                            events.getItems().add(l);
                        }
                    } catch (Exception ex) {
                        events.getItems().add(l);
                    }
                });
            }
            p.waitFor();
            Platform.runLater(() -> runBtn.setDisable(false));
        } catch (Exception ex) {
            ex.printStackTrace();
            Platform.runLater(() -> {
                runBtn.setDisable(false);
                Alert a = new Alert(Alert.AlertType.ERROR, "Failed to run: " + ex.getMessage()); a.showAndWait();
            });
        }
    }

    private String generateSuggestions(JsonObject profile) {
        StringBuilder sb = new StringBuilder();
        if (profile.has("total_time_s")) {
            double t = profile.get("total_time_s").getAsDouble();
            if (t > 2.0) sb.append("Runtime > 2s: consider optimizing algorithmic complexity (e.g., avoid O(n^2) loops).\n");
            else sb.append("Runtime looks small.\n");
        } else if (profile.has("total_time_ms")) {
            long ms = profile.get("total_time_ms").getAsLong();
            if (ms > 2000) sb.append("Runtime > 2000ms: consider algorithmic improvements or smaller inputs for visualization.\n");
            else sb.append("Runtime looks small.\n");
        }
        if (profile.has("max_rss_kb")) {
            try {
                long rss = profile.get("max_rss_kb").getAsLong();
                if (rss > 100000) sb.append("High memory usage detected — consider streaming, generators, or more memory-efficient data structures.\n");
            } catch (Exception e) { }
        }
        sb.append("Suggestions: For sorting, use built-in optimized sorts (e.g., Timsort/std::sort). For heavy loops, consider indexing, hashmap, parallelism.\n");
        return sb.toString();
    }
}