import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;

public class Client implements Runnable {

    private static final String HOST = "localhost";
    private static final int PORT = 8000;

    private final String username;
    private Socket socket;
    private BufferedWriter writer;
    private volatile boolean running = true;

    public Client(String username) {
        this.username = username;
    }

    public static void main(String[] args) {
        try {
            BufferedReader console = new BufferedReader(new InputStreamReader(System.in));
            System.out.print("Enter your username: ");
            String username = console.readLine();

            if (username == null || username.trim().isEmpty()) {
                System.out.println("Username cannot be empty.");
                return;
            }

            Client client = new Client(username.trim());
            client.start();
        } catch (Exception e) {
            System.out.println("Could not connect. Start Server first on port " + PORT);
            e.printStackTrace();
        }
    }

    public void start() throws IOException {
        socket = new Socket(HOST, PORT);
        writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

        writer.write(username);
        writer.write("\r\n");
        writer.flush();

        Thread readerThread = new Thread(this);
        readerThread.setDaemon(true);
        readerThread.start();

        System.out.println("Connected to group chat as " + username);
        System.out.println("Commands: /users (online list), /quit (exit)");
        System.out.println("-------------------------------------------");

        BufferedReader console = new BufferedReader(new InputStreamReader(System.in));
        String input;
        while (running && (input = console.readLine()) != null) {
            if (input.equalsIgnoreCase("/quit")) {
                writer.write("/quit");
                writer.write("\r\n");
                writer.flush();
                break;
            }
            writer.write(input);
            writer.write("\r\n");
            writer.flush();
        }

        disconnect();
    }

    @Override
    public void run() {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            String message;
            while (running && (message = reader.readLine()) != null) {
                if (message.startsWith("[System] Username")) {
                    System.out.println(message);
                    running = false;
                    break;
                }
                System.out.println(message);
            }
        } catch (IOException e) {
            if (running) {
                System.out.println("Connection lost.");
            }
        } finally {
            running = false;
        }
    }

    private void disconnect() {
        running = false;
        try {
            if (writer != null) {
                writer.close();
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        System.out.println("Disconnected from chat.");
    }
}