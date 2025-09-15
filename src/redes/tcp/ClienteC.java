package redes.tcp;

import java.io.*;
import java.net.*;

public class ClienteC {
    public static void main(String[] args) {
        String host = "127.0.0.1";
        int puerto = 12345;

        try (Socket socket = new Socket(host, puerto)) {
            BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter salida = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader consola = new BufferedReader(new InputStreamReader(System.in));

            System.out.print(entrada.readLine() + " ");
            String nombre = consola.readLine();
            salida.println(nombre);

            Thread receptor = new Thread(() -> {
                String mensajeServidor;
                try {
                    while ((mensajeServidor = entrada.readLine()) != null) {
                        System.out.println(mensajeServidor);
                    }
                } catch (IOException e) {
                    System.out.println("Desconectado del servidor.");
                }
            });
            receptor.start();

            String mensaje;
            while ((mensaje = consola.readLine()) != null) {
                salida.println(mensaje);
                if (mensaje.equalsIgnoreCase("chau")) break;
            }

            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
