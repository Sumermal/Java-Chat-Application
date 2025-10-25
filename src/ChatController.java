import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Optional;

public class ChatController {

    @FXML private TextArea chatArea;
    @FXML private TextField messageField;
    @FXML private Button sendButton;
    @FXML private ListView<String> userList;

    private PrintWriter writer;
    private static final int SHIFT_KEY = 3;

    public void initialize() {
        TextInputDialog dialog = new TextInputDialog("user");
        dialog.setTitle("Username");
        dialog.setHeaderText("Please enter your username");
        dialog.setContentText("Username:");

        Optional<String> result = dialog.showAndWait();
        result.ifPresentOrElse(
                this::connectToServer,
                () -> Platform.exit()
        );
    }

    private void connectToServer(String username) {
        try {
            Socket socket = new Socket("localhost", 12345);
            this.writer = new PrintWriter(socket.getOutputStream(), true);

            writer.println(encrypt(username));

            new Thread(() -> {
                try {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                    String serverMessage;
                    while ((serverMessage = reader.readLine()) != null) {
                        String decryptedMessage = decrypt(serverMessage);
                        Platform.runLater(() -> {
                            chatArea.appendText(decryptedMessage + "\n");
                        });
                    }
                } catch (IOException e) {
                    Platform.runLater(() -> chatArea.appendText("Connection to server lost.\n"));
                }
            }).start();

        } catch (IOException e) {
            chatArea.appendText("Failed to connect to the server.\n");
        }
    }

    @FXML
    private void sendMessage() {
        String message = messageField.getText();
        if (writer != null && !message.isEmpty()) {
            writer.println(encrypt(message));

            if (!message.startsWith("@")) {
                chatArea.appendText("You: " + message + "\n");
            }

            messageField.clear();
        }
    }

    private static String encrypt(String message) {
        StringBuilder encrypted = new StringBuilder();
        for (char c : message.toCharArray()) {
            encrypted.append((char) (c + SHIFT_KEY));
        }
        return encrypted.toString();
    }

    private static String decrypt(String encryptedMessage) {
        if (encryptedMessage == null) return null;
        StringBuilder decrypted = new StringBuilder();
        for (char c : encryptedMessage.toCharArray()) {
            decrypted.append((char) (c - SHIFT_KEY));
        }
        return decrypted.toString();
    }
}