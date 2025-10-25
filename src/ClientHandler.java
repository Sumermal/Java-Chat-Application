import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ClientHandler implements Runnable {

    private Socket clientSocket;
    private BufferedReader reader;
    private PrintWriter writer;
    private String clientUsername;

    private static final List<ClientHandler> allClients = new CopyOnWriteArrayList<>();
    private static final int SHIFT_KEY = 3;

    public ClientHandler(Socket socket) {
        try {
            this.clientSocket = socket;
            this.reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            this.writer = new PrintWriter(clientSocket.getOutputStream(), true);
            this.clientUsername = decrypt(reader.readLine());
            if (this.clientUsername == null) {
                throw new IOException("Client provided a null username.");
            }
            allClients.add(this);
            System.out.println(clientUsername + " has connected.");
            broadcastMessage("SERVER: " + clientUsername + " has joined the chat!");
        } catch (IOException e) {
            closeEverything(socket, reader, writer);
        }
    }

    @Override
    public void run() {
        String encryptedClientMessage;
        try {
            while ((encryptedClientMessage = reader.readLine()) != null) {
                String decryptedMessage = decrypt(encryptedClientMessage);
                if (decryptedMessage.startsWith("@")) {
                    handlePrivateMessage(decryptedMessage);
                } else {
                    broadcastMessage(this.clientUsername + ": " + decryptedMessage);
                }
            }
        } catch (IOException e) {
            // Client disconnects
        } finally {
            removeClient();
        }
    }

    private void handlePrivateMessage(String message) {
        String[] parts = message.substring(1).split(" ", 2);
        if (parts.length == 2) {
            String recipientUsername = parts[0];
            String privateMessage = parts[1];
            boolean recipientFound = false;

            for (ClientHandler client : allClients) {
                if (client.clientUsername.equals(recipientUsername)) {
                    String pmToSend = "[PM from " + this.clientUsername + "]: " + privateMessage;
                    client.writer.println(encrypt(pmToSend));
                    recipientFound = true;
                    break;
                }
            }

            String feedback = recipientFound ? "[PM to " + recipientUsername + "]: " + privateMessage
                    : "SERVER: User '" + recipientUsername + "' not found or is offline.";
            this.writer.println(encrypt(feedback));
        } else {
            this.writer.println(encrypt("SERVER: Invalid private message format. Use @username <message>"));
        }
    }

    private void broadcastMessage(String message) {
        String encryptedMessage = encrypt(message);
        for (ClientHandler client : allClients) {
            if (client != this) {
                client.writer.println(encryptedMessage);
            }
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

    private void removeClient() {
        if (allClients.remove(this)) {
            System.out.println(clientUsername + " has disconnected.");
            broadcastMessage("SERVER: " + clientUsername + " has left the chat.");
        }
        closeEverything(clientSocket, reader, writer);
    }

    private void closeEverything(Socket socket, BufferedReader reader, PrintWriter writer) {
        try {
            if (reader != null) reader.close();
            if (writer != null) writer.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}