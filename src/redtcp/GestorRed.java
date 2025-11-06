package redtcp;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.function.Consumer;

/**
 * Alta Cohesión: Esta clase tiene UNA sola responsabilidad:
 * Gestionar la capa de transporte de red (Sockets y ServerSocket).
 * No sabe nada sobre el protocolo (PING, SECURE_HELLO, etc.).
 */
public class GestorRed {

    // Callback (función) que se llamará cuando un mensaje sea recibido.
    // El núcleo (DispositivoBase) nos pasará 'this::procesarMensaje'.
    private final Consumer<Mensaje> onMensajeRecibido;
    private final Consumer<String> onLogError; // Callback para loguear errores

    public GestorRed(Consumer<Mensaje> onMensajeRecibido, Consumer<String> onLogError) {
        this.onMensajeRecibido = onMensajeRecibido;
        this.onLogError = onLogError;
    }

    /**
     * Inicia el hilo del servidor para escuchar conexiones entrantes.
     */
    public void iniciarServidor(int puerto) {
        new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(puerto)) {
                while (true) {
                    try (Socket socket = serverSocket.accept();
                         ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {

                        Mensaje msg = (Mensaje) in.readObject();

                        // En lugar de procesar, llama al callback
                        this.onMensajeRecibido.accept(msg);

                    } catch (Exception e) {
                        // Ignorar errores de conexión individuales
                    }
                }
            } catch (IOException e) {
                this.onLogError.accept("Error fatal del servidor: " + e.getMessage());
                e.printStackTrace();
            }
        }).start();
    }

    /**
     * Envía un objeto Mensaje a una IP y puerto específicos.
     * Esta es su única función de envío.
     */
    public void enviar(Mensaje msg, String ip, int puerto) {
        try (Socket socket = new Socket(ip, puerto);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {

            out.writeObject(msg);
            out.flush();

        } catch (IOException e) {
            this.onLogError.accept("Error al enviar mensaje a " + ip + ":" + puerto + " -> " + e.getMessage());
        }
    }
}