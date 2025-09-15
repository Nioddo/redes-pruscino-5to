package Redes.udp;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;

public class Hilos implements Runnable {

    private DatagramSocket socket;
    private DatagramPacket request;

    public Hilos(DatagramSocket socket, DatagramPacket request) {
        this.socket = socket;
        this.request = request;
    }

    @Override
    public void run() {
        try {
            String message = new String(request.getData(), 0, request.getLength());
            System.out.println("Recibido: " + message + " de " + request.getAddress() + ":" + request.getPort());

            String responseMessage = "Respuesta: " + message.toUpperCase();
            byte[] responseData = responseMessage.getBytes();

            DatagramPacket response = new DatagramPacket(
                    responseData,
                    responseData.length,
                    request.getAddress(),
                    request.getPort()
            );

            socket.send(response);
        } catch (IOException e) {
            System.err.println("Error en hilo: " + e.getMessage());
        }
    }
}