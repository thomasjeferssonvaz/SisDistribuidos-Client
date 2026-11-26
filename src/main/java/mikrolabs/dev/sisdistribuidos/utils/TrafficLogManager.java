package mikrolabs.dev.sisdistribuidos.utils;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import mikrolabs.dev.sisdistribuidos.ClientApplication;

import java.net.URL;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class TrafficLogManager {
    private static final int MAX_ENTRIES = 400;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final List<String> entries = new ArrayList<>();
    private static final List<Consumer<String>> listeners = new CopyOnWriteArrayList<>();
    private static Stage monitorStage;
    private static TextArea monitorTextArea;
    private static Label countBadgeLabel;

    private TrafficLogManager() {}

    public static void logSent(String ip, int port, String jsonPayload) {
        appendEntry(String.format(
                "[%s] [CLIENTE → SERVIDOR] (%s:%d) %s",
                LocalTime.now().format(TIME_FMT),
                ip,
                port,
                jsonPayload
        ));
    }

    public static void logReceived(String ip, int port, String jsonPayload) {
        appendEntry(String.format(
                "[%s] [SERVIDOR → CLIENTE] (%s:%d) %s",
                LocalTime.now().format(TIME_FMT),
                ip,
                port,
                jsonPayload
        ));
    }

    public static void logError(String ip, int port, String errorDetail) {
        appendEntry(String.format(
                "[%s] [FALHA TCP] (%s:%d) %s",
                LocalTime.now().format(TIME_FMT),
                ip,
                port,
                errorDetail
        ));
    }

    private static void appendEntry(String line) {
        int currentSize;
        synchronized (entries) {
            if (entries.size() >= MAX_ENTRIES) {
                entries.removeFirst();
            }
            entries.add(line);
            currentSize = entries.size();
        }
        for (Consumer<String> listener : listeners) {
            try {
                listener.accept(line);
            } catch (Exception ignored) {
            }
        }
        try {
            if (monitorStage != null) {
                final int countSnapshot = currentSize;
                Platform.runLater(() -> {
                    if (monitorTextArea != null) {
                        monitorTextArea.appendText(line + "\n");
                        monitorTextArea.positionCaret(monitorTextArea.getLength());
                    }
                    if (countBadgeLabel != null) {
                        countBadgeLabel.setText(countSnapshot + (countSnapshot == 1 ? " registro" : " registros"));
                    }
                });
            }
        } catch (IllegalStateException ignored) {
            // Headless unit test environment
        }
    }

    public static List<String> getLogsSnapshot() {
        synchronized (entries) {
            return List.copyOf(entries);
        }
    }

    public static void clearLogs() {
        synchronized (entries) {
            entries.clear();
        }
        try {
            if (monitorStage != null) {
                Platform.runLater(() -> {
                    if (monitorTextArea != null) {
                        monitorTextArea.clear();
                    }
                    if (countBadgeLabel != null) {
                        countBadgeLabel.setText("0 registros");
                    }
                });
            }
        } catch (IllegalStateException ignored) {
        }
    }

    public static void addListener(Consumer<String> listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public static void openMonitorWindow(Stage ownerHint) {
        if (monitorStage != null && monitorStage.isShowing()) {
            monitorStage.setIconified(false);
            monitorStage.toFront();
            monitorStage.requestFocus();
            return;
        }

        Stage stage = new Stage();
        NavigationUtils.applyClientIcon(stage);
        stage.setTitle("UTFPR Estacionamento — Monitor de Mensagens JSON (Cliente)");
        stage.setMinWidth(680);
        stage.setMinHeight(420);
        stage.setWidth(860);
        stage.setHeight(520);

        VBox root = new VBox(12);
        root.getStyleClass().add("main-background");
        root.setPadding(new Insets(16, 18, 16, 18));

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox titleBox = new VBox(2);
        Label title = new Label("Tráfego de Mensagens JSON — Cliente ↔ Servidor");
        title.getStyleClass().add("section-header-label");
        Label subtitle = new Label("Exibição em tempo real de todas as requisições enviadas e respostas recebidas pelo cliente TCP.");
        subtitle.getStyleClass().add("card-subtitle");
        titleBox.getChildren().addAll(title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        List<String> initialLogs = getLogsSnapshot();
        countBadgeLabel = new Label(initialLogs.size() + (initialLogs.size() == 1 ? " registro" : " registros"));
        countBadgeLabel.getStyleClass().add("role-badge");

        Button copyBtn = new Button("Copiar Log");
        copyBtn.getStyleClass().add("secondary-button");
        copyBtn.setOnAction(_ -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(monitorTextArea != null ? monitorTextArea.getText() : "");
            Clipboard.getSystemClipboard().setContent(content);
            Toast.show(stage, "Log copiado para a área de transferência.", Toast.Type.SUCCESS);
        });

        Button clearBtn = new Button("Limpar");
        clearBtn.getStyleClass().add("danger-button");
        clearBtn.setOnAction(_ -> clearLogs());

        header.getChildren().addAll(titleBox, spacer, countBadgeLabel, copyBtn, clearBtn);

        monitorTextArea = new TextArea();
        monitorTextArea.setEditable(false);
        monitorTextArea.setWrapText(true);
        monitorTextArea.getStyleClass().add("json-monitor-area");
        VBox.setVgrow(monitorTextArea, Priority.ALWAYS);

        if (!initialLogs.isEmpty()) {
            monitorTextArea.setText(String.join("\n", initialLogs) + "\n");
            monitorTextArea.positionCaret(monitorTextArea.getLength());
        }

        VBox card = new VBox(10, header, monitorTextArea);
        card.getStyleClass().add("surface-card");
        VBox.setVgrow(card, Priority.ALWAYS);
        root.getChildren().add(card);

        Scene scene = new Scene(root);
        URL cssUrl = ClientApplication.class.getResource("styles.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                stage.close();
                event.consume();
            }
        });

        stage.setOnHidden(_ -> {
            monitorStage = null;
            monitorTextArea = null;
            countBadgeLabel = null;
        });

        monitorStage = stage;
        stage.setScene(scene);
        stage.show();
    }
}
