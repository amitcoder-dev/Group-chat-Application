
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Vector;

public class Server {

    public static final int PORT = 8000;
    private static final Vector<ClientHandler> clients = new Vector<>();

    public static void main(String[] args) throws IOException {
        System.out.println("Group Chat Server started on port " + PORT);
        System.out.println("Waiting for clients to connect...");

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket);
                new Thread(handler).start();
            }
        }
    }

    static synchronized void addClient(ClientHandler client) {
        clients.add(client);
    }

    static synchronized boolean removeClient(ClientHandler client) {
        return clients.remove(client);
    }

    static synchronized boolean isUsernameTaken(String username) {
        for (ClientHandler client : clients) {
            if (client.getUsername().equalsIgnoreCase(username)) {
                return true;
            }
        }
        return false;
    }

    static synchronized void broadcast(String message) {
        for (ClientHandler client : clients) {
            client.sendMessage(message);
        }
    }

    static synchronized int getClientCount() {
        return clients.size();
    }

    static synchronized String getOnlineUsernames() {
        if (clients.isEmpty()) {
            return "none";
        }
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < clients.size(); i++) {
            if (i > 0) {
                names.append(", ");
            }
            names.append(clients.get(i).getUsername());
        }
        return names.toString();
    }
}

class ClientHandler implements Runnable {

    private final Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;
    private String username;

    ClientHandler(Socket socket) {
        this.socket = socket;
    }

    String getUsername() {
        return username;
    }

    @Override
    public void run() {
        try {
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

            username = reader.readLine();
            if (username == null || username.trim().isEmpty()) {
                sendMessage("[System] Invalid username. Connection closed.");
                return;
            }
            username = username.trim();

            if (Server.isUsernameTaken(username)) {
                sendMessage("[System] Username '" + username + "' is already in use.");
                return;
            }

            Server.addClient(this);
            System.out.println(username + " connected (" + Server.getClientCount() + " online)");
            Server.broadcast("[System] " + username + " joined the chat");

            String message;
            while ((message = reader.readLine()) != null) {
                message = message.trim();
                if (message.isEmpty()) {
                    continue;
                }
                if (message.equalsIgnoreCase("/quit")) {
                    break;
                }
                if (message.equalsIgnoreCase("/users")) {
                    sendMessage("[System] Online: " + Server.getOnlineUsernames());
                    continue;
                }

                String formatted = username + ": " + message;
                System.out.println("Received: " + formatted);
                Server.broadcast(formatted);
            }
        } catch (IOException e) {
            if (username != null) {
                System.out.println(username + " disconnected unexpectedly");
            }
        } finally {
            cleanup();
        }
    }

    void sendMessage(String message) {
        try {
            writer.write(message);
            writer.write("\r\n");
            writer.flush();
        } catch (IOException e) {
            Server.removeClient(this);
        }
    }

    private void cleanup() {
        if (username != null && Server.removeClient(this)) {
            System.out.println(username + " left (" + Server.getClientCount() + " online)");
            Server.broadcast("[System] " + username + " left the chat");
        }
        try {
            if (reader != null) {
                reader.close();
            }
            if (writer != null) {
                writer.close();
            }
            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}