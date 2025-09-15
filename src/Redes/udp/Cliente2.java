package Redes.udp;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Cliente2 {
    public static void main(String[] args) {
        final int puerto=20000;
        byte[]buffer=new byte[1024];
        try {
            InetAddress direccionServidor = InetAddress.getByName("172.16.4.245");
            DatagramSocket socketCliente = new DatagramSocket();
            String mensaje = "Hola";
            buffer = mensaje.getBytes();
            DatagramPacket pregunta = new DatagramPacket(buffer, buffer.length, direccionServidor, puerto);
            System.out.println("Envio el paquete");
            socketCliente.send(pregunta);
            DatagramPacket mensajeCliente = new DatagramPacket(buffer, buffer.length);
            socketCliente.receive(mensajeCliente);
            System.out.println("Recibido el mensaje");
            mensaje = new String(mensajeCliente.getData());
            System.out.println(mensaje);
            socketCliente.close();

        } catch (SocketException ex) {
            Logger.getLogger(Cliente2.class.getName()).log(Level.SEVERE, null, ex);
        } catch (IOException ex) {
            Logger.getLogger(Cliente2.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
}
