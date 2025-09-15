package redes.tcp;

import java.io.*;
import java.net.*;
import java.util.*;

public class Servidor {
    private static final int PUERTO = 12345;
    private static final List<ClienteHandler> clientes = Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) {
        System.out.println("Servidor escuchando en el puerto " + PUERTO + "...");

        try (ServerSocket serverSocket = new ServerSocket(PUERTO)) {
            while (true) {
                Socket socket = serverSocket.accept();
                ClienteHandler handler = new ClienteHandler(socket);
                clientes.add(handler);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    static class ClienteHandler implements Runnable {
        private Socket socket;
        private PrintWriter salida;
        private String nombre;

        public ClienteHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {
            try (BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
                salida = new PrintWriter(socket.getOutputStream(), true);

                salida.println("Conectado al servidor. Ingresá tu nombre:");
                nombre = entrada.readLine();
                System.out.println("Cliente conectado: " + nombre);

                String mensaje;
                while ((mensaje = entrada.readLine()) != null) {
                    if (mensaje.equalsIgnoreCase("chau")) {
                        System.out.println(nombre + " se desconectó.");
                        break;
                    }

                    System.out.println(nombre + ": " + mensaje);
                    broadcast(nombre + ": " + mensaje, this);
                }

            } catch (IOException e) {
                System.out.println("Error con cliente: " + nombre);
            } finally {
                try {
                    socket.close();
                } catch (IOException ignored) {}
                clientes.remove(this);
            }
        }

        private void broadcast(String mensaje, ClienteHandler emisor) {
            synchronized (clientes) {
                for (ClienteHandler c : clientes) {
                    if (c != emisor) {
                        c.salida.println(mensaje);
                    }
                }
            }
        }
    }
}