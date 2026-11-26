package mikrolabs.dev.sisdistribuidos.controllers;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import mikrolabs.dev.sisdistribuidos.managers.ConfigManager;
import mikrolabs.dev.sisdistribuidos.utils.NavigationUtils;
import mikrolabs.dev.sisdistribuidos.utils.TrafficLogManager;

import java.net.URL;
import java.util.ResourceBundle;

public class BaseController implements Initializable {
    public Button configBtn;
    public Button profileBtn;
    public Button logsBtn;
    @FXML
    public ImageView headerLogoImage;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        if (headerLogoImage != null) {
            headerLogoImage.setImage(NavigationUtils.getClientHeaderIcon(68));
        }
        if (profileBtn != null) {
            boolean isLoggedIn = ConfigManager.hasSession();

            profileBtn.setVisible(isLoggedIn);
            profileBtn.setManaged(isLoggedIn);
        }
    }

    @FXML
    private void abrirConfiguracoes(ActionEvent event) {
        Stage currentStage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        NavigationUtils.openConfigModal(currentStage);
    }

    @FXML
    private void abrirProfile(ActionEvent event) {
        Stage currentStage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        NavigationUtils.openProfileModal(currentStage);
    }

    @FXML
    private void abrirMonitorLogs(ActionEvent event) {
        Stage currentStage = null;
        if (event != null && event.getSource() instanceof Node node && node.getScene() != null
                && node.getScene().getWindow() instanceof Stage stage) {
            currentStage = stage;
        }
        TrafficLogManager.openMonitorWindow(currentStage);
    }
}
