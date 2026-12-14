import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class GameClient {
    private final Socket socket;
    private final DataInputStream input;
    private final DataOutputStream output;
    private final Object writeLock = new Object();

    GameClient(Socket socket, DataInputStream input, DataOutputStream output) {
        this.socket = socket;
        this.input = input;
        this.output = output;
    }

    void startReceiving(BooleanSupplier connected, Consumer<String> onMessage,
                        Runnable onError, Runnable onClosed) {
        new Thread(() -> {
            try {
                while (connected.getAsBoolean()) {
                    onMessage.accept(input.readUTF());
                }
            } catch (IOException e) {
                onError.run();
            } finally {
                onClosed.run();
            }
        }).start();
    }

    void send(String message, Runnable onError) {
        if (output == null) return;
        synchronized (writeLock) {
            try {
                output.writeUTF(message);
                output.flush();
            } catch (IOException e) {
                onError.run();
            }
        }
    }

    void close() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
