package Redes.udp;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;

public class Servidor2 {

    public static void main(String[] args) {
        int port = 12345;

        try (DatagramSocket socket = new DatagramSocket(port)) {
            System.out.println("Servidor UDP escuchando en el puerto " + port);

            while (true) {
                byte[] buffer = new byte[1024];
                DatagramPacket request = new DatagramPacket(buffer, buffer.length);
                socket.receive(request);

                new Thread(() -> {
                    try {
                        String message = new String(request.getData(), 0, request.getLength());
                        System.out.println("Recibido: " + message + " de " + request.getAddress() + ":" + request.getPort());

                        String responseMessage = "Respuesta: " + message.toUpperCase();
                        byte[] responseData = responseMessage.getBytes();
                        DatagramPacket response = new DatagramPacket(responseData, responseData.length,
                                request.getAddress(), request.getPort());
                        socket.send(response);

                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }).start();
            }
        } catch (SocketException e) {
            System.err.println("Error al crear el socket: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("Error de E/S: " + e.getMessage());
        }
    }
}
