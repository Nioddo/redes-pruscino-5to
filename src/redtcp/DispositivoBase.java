package redtcp;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DispositivoBase {
    // --- Atributos de la clase ---
    protected String nombre;
    protected int puerto;
    protected Map<String, String> tablaRutas = new ConcurrentHashMap<>();
    protected Map<String, Integer> puertosDispositivos = new ConcurrentHashMap<>();
    protected Map<String, String> ipsDispositivos = new ConcurrentHashMap<>();
    protected Map<String, Boolean> saludoPendientePorDestino = new ConcurrentHashMap<>();
    protected Map<String, Long> ultimaDataPorDestino = new ConcurrentHashMap<>();
    private final Map<Long, Long> pingsEnviados = new ConcurrentHashMap<>();
    // SE ELIMINÓ: private final Map<String, Boolean> advertenciaSesionEnviada ...
    private static long messageIdCounter = 0;
    private static final int TTL_INICIAL = 15;
    // SE ELIMINARON: constantes de TIMEOUT y ADVERTENCIA

    public DispositivoBase(String nombre, int puerto) {
        this.nombre = nombre;
        this.puerto = puerto;
        cargarConfiguracion("network_config.txt");
    }

    public void run() {
        mostrarBanner();
        iniciarServidor();
        // SE ELIMINÓ: la llamada a iniciarMonitorDeSesiones();
        consola();
    }

    private void mostrarBanner() {
        System.out.println(Color.CYAN + "========================================" + Color.RESET);
        System.out.println(Color.CYAN + "  Dispositivo: " + Color.YELLOW + String.format("%-20s", nombre) + Color.CYAN + "  " + Color.RESET);
        System.out.println(Color.CYAN + "  Puerto: " + Color.YELLOW + String.format("%-26d", puerto) + Color.CYAN + "" + Color.RESET);
        System.out.println(Color.CYAN + "========================================" + Color.RESET);
    }

    // SE ELIMINÓ: El método completo iniciarMonitorDeSesiones()

    private void logEvento(String color, String header, String content) {
        System.out.print("\r" + " ".repeat(80) + "\r");
        System.out.println(color + header + Color.RESET);
        if (content != null && !content.isEmpty()) {
            System.out.println(color + "      └─ \"" + content + "\"" + Color.RESET);
        }
        System.out.print(Color.GREEN + "[" + nombre + "]> " + Color.RESET);
    }

    // SE ELIMINÓ: El método logAlerta(), ya no es necesario.

    private void cargarConfiguracion(String nombreArchivo) {
        try (BufferedReader reader = new BufferedReader(new FileReader(nombreArchivo))) {
            String linea; String seccionActual = "";
            System.out.println(Color.CYAN + "[" + nombre + "] Cargando configuración desde " + nombreArchivo + Color.RESET);
            while ((linea = reader.readLine()) != null) {
                linea = linea.trim(); if (linea.startsWith("#") || linea.isEmpty()) continue;
                if (linea.startsWith("[") && linea.endsWith("]")) { seccionActual = linea; continue; }
                if (seccionActual.equalsIgnoreCase("[Devices]")) { String[] p = linea.split("="); String[] a = p[1].split(":"); ipsDispositivos.put(p[0], a[0]); puertosDispositivos.put(p[0], Integer.parseInt(a[1]));
                } else if (seccionActual.equalsIgnoreCase("[" + this.nombre + " Routes]")) { String[] p = linea.split("="); tablaRutas.put(p[0], p[1]); }
            }
            System.out.println(Color.GREEN + "[" + nombre + "] Configuración cargada. Rutas conocidas: " + tablaRutas.keySet() + Color.RESET);
        } catch (Exception e) { System.out.println(Color.RED + "[" + nombre + "] ERROR CRÍTICO al leer config: " + e.getMessage() + Color.RESET); System.exit(1); }
    }

    private void iniciarServidor() {
        new Thread(() -> { try (ServerSocket serverSocket = new ServerSocket(puerto)) { while (true) { try (Socket socket = serverSocket.accept(); ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) { Mensaje msg = (Mensaje) in.readObject(); procesarMensaje(msg); } catch (Exception e) { e.printStackTrace(); } } } catch (IOException e) { e.printStackTrace(); } }).start();
    }

    protected void procesarMensaje(Mensaje msg) {
        if (msg.destino.equals(nombre)) {
            switch (msg.tipo.toUpperCase()) {
                case "ACK":
                    logEvento(Color.CYAN, String.format("✔ [ACK] Entrega confirmada de %s para mensaje ID %s", msg.origen, msg.contenido), null);
                    break;
                case "DATA":
                    logEvento(Color.GREEN, String.format("<< [DATA] Recibido de %s (ID: %d)", msg.origen, msg.id), msg.contenido);
                    enviarAck(msg.origen, msg.id);
                    break;
                case "PING":
                    enviarMensaje(msg.origen, "PONG", String.valueOf(msg.id), true);
                    break;
                case "PONG":
                    Long tInicio = pingsEnviados.remove(Long.parseLong(msg.contenido));
                    if (tInicio != null) logEvento(Color.CYAN, String.format("<< [PONG] Respuesta de %s en %dms", msg.origen, System.currentTimeMillis() - tInicio), null);
                    break;
                case "TRACE":
                    enviarMensaje(msg.origen, "TRACE_REPLY", msg.contenido + " -> " + this.nombre, true);
                    break;
                case "TRACE_REPLY":
                    logEvento(Color.CYAN, "<< [TRACE] Ruta completa recibida", "Ruta: " + msg.contenido);
                    break;
                default:
                    logEvento(Color.GREEN, String.format("<< [%s] Recibido de %s (ID: %d)", msg.tipo.toUpperCase(), msg.origen, msg.id), msg.contenido);
            }
        } else {
            if (msg.tipo.equalsIgnoreCase("TRACE")) msg.contenido += " -> " + this.nombre;
            reenviarMensaje(msg);
        }
    }

    private void enviarAck(String destino, long id) { enviarMensaje(destino, "ACK", String.valueOf(id), true); }

    protected void reenviarMensaje(Mensaje msg) {
        if (msg.ttl <= 1) { logEvento(Color.RED, "! [TTL Expirado] Descartando mensaje para " + msg.destino, msg.contenido); return; }
        String siguienteSalto = tablaRutas.get(msg.destino);
        if (siguienteSalto == null) { logEvento(Color.RED, "! [Error de Ruta] No sé cómo reenviar hacia " + msg.destino, null); return; }
        Integer puertoDestino = puertosDispositivos.get(siguienteSalto);
        String ipDestino = ipsDispositivos.get(siguienteSalto);
        if (puertoDestino == null || ipDestino == null) { logEvento(Color.RED, "Error: No tengo info de IP/Puerto para '" + siguienteSalto + "'", null); return; }
        try (Socket socket = new Socket(ipDestino, puertoDestino); ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            msg.ttl--;
            out.writeObject(msg);
            out.flush();
            logEvento(Color.YELLOW, String.format(".. [%s] Reenviado hacia %s (via %s, TTL: %d)", msg.tipo.toUpperCase(), msg.destino, siguienteSalto, msg.ttl), msg.contenido);
        } catch (IOException e) { e.printStackTrace(); }
    }

    protected void enviarMensaje(String destino, String tipo, String contenido, boolean esInterno) {
        String siguienteSalto = tablaRutas.get(destino);
        if (siguienteSalto == null) { System.out.println(Color.RED + "Error: No hay ruta definida para " + destino + Color.RESET); return; }
        Integer puertoDestino = puertosDispositivos.get(siguienteSalto);
        String ipDestino = ipsDispositivos.get(siguienteSalto);
        if (puertoDestino == null || ipDestino == null) { System.out.println(Color.RED + "Error: No tengo info de IP/Puerto para '" + siguienteSalto + "'. Revise config." + Color.RESET); return; }
        try (Socket socket = new Socket(ipDestino, puertoDestino); ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            long nuevoId = ++messageIdCounter;
            if (tipo.equalsIgnoreCase("PONG")) nuevoId = Long.parseLong(contenido);
            Mensaje msg = new Mensaje(tipo, nombre, destino, contenido, nuevoId, TTL_INICIAL);
            out.writeObject(msg);
            out.flush();
            String header, color = esInterno ? Color.CYAN : Color.BLUE;
            if (esInterno) {
                header = String.format(">> [%s] Mensaje interno a %s", tipo.toUpperCase(), destino);
            } else {
                header = String.format(">> [%s] Enviado a %s (via %s)", tipo.toUpperCase(), destino, siguienteSalto);
            }
            logEvento(color, header, esInterno ? null : contenido);
        } catch (IOException e) { e.printStackTrace(); }
    }

    protected void enviarMensaje(String destino, String tipo, String contenido) {
        tipo = tipo.toUpperCase();
        if (tipo.equals("DATA") || tipo.equals("HELLO")) {
            if (tipo.equals("DATA")) {
                // La lógica de expiración se mantiene, pero ya no hay alerta proactiva
                long tiempoDesdeContacto = System.currentTimeMillis() - ultimaDataPorDestino.getOrDefault(destino, 0L);
                if (saludoPendientePorDestino.getOrDefault(destino, true) || tiempoDesdeContacto > 15000) {
                    System.out.println(Color.RED + "\nError: Debes (re)iniciar una sesión con 'HELLO' hacia " + destino + Color.RESET);
                    System.out.print(Color.GREEN + "[" + nombre + "]> " + Color.RESET);
                    return;
                }
            }
            ultimaDataPorDestino.put(destino, System.currentTimeMillis());
            saludoPendientePorDestino.put(destino, false);
        }
        if (tipo.equals("PING")) pingsEnviados.put(messageIdCounter + 1, System.currentTimeMillis());
        if (tipo.equals("TRACE")) contenido = this.nombre;
        enviarMensaje(destino, tipo, contenido, false);
    }

    private void limpiarConsola() {
        for (int i = 0; i < 50; i++) System.out.println();
    }

    protected void consola() {
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.print(Color.GREEN + "[" + nombre + "]> " + Color.RESET);
            String linea = sc.nextLine();
            if (linea.trim().isEmpty()) continue;
            String[] partes = linea.split(" ", 3);
            String comando = partes[0].toLowerCase();

            switch (comando) {
                case "show":
                    if (partes.length < 2) { System.out.println(Color.RED + "Uso: show <route|devices|sessions>" + Color.RESET); break; }
                    switch(partes[1].toLowerCase()) {
                        case "route":
                            System.out.println(Color.CYAN + "\n--- Tabla de Enrutamiento para " + nombre + " ---" + Color.RESET);
                            System.out.println(String.format("%-15s %-15s", "Destino", "Siguiente Salto"));
                            System.out.println("-".repeat(31));
                            tablaRutas.forEach((k, v) -> System.out.println(String.format("%-15s %-15s", k, v)));
                            System.out.println("-".repeat(31) + "\n");
                            break;
                        case "devices":
                            System.out.println(Color.CYAN + "\n--- Dispositivos Conocidos en la Red ---" + Color.RESET);
                            System.out.println(String.format("%-10s %-20s", "Nombre", "Dirección"));
                            System.out.println("-".repeat(31));
                            ipsDispositivos.forEach((k, v) -> System.out.println(String.format("%-10s %-20s", k, v + ":" + puertosDispositivos.get(k))));
                            System.out.println("-".repeat(31) + "\n");
                            break;
                        case "sessions":
                            System.out.println(Color.CYAN + "\n--- Sesiones Activas (HELLO establecido) ---" + Color.RESET);
                            if (saludoPendientePorDestino.isEmpty()) { System.out.println("No hay sesiones activas."); }
                            else { saludoPendientePorDestino.keySet().forEach(System.out::println); }
                            System.out.println();
                            break;
                        default: System.out.println(Color.RED + "Uso: show <route|devices|sessions>" + Color.RESET);
                    }
                    break;
                case "ping":
                    if (partes.length < 2) { System.out.println(Color.RED + "Uso: ping <destino>" + Color.RESET); break; }
                    enviarMensaje(partes[1], "PING", "");
                    break;
                case "trace":
                    if (partes.length < 2) { System.out.println(Color.RED + "Uso: trace <destino>" + Color.RESET); break; }
                    enviarMensaje(partes[1], "TRACE", "");
                    break;
                case "broadcast":
                    if (partes.length < 3) { System.out.println(Color.RED + "Uso: broadcast <TIPO> <mensaje>" + Color.RESET); break; }
                    String tipoBroadcast = partes[1].toUpperCase();
                    if (!tipoBroadcast.equals("HELLO") && !tipoBroadcast.equals("DATA")) { System.out.println(Color.RED + "Error: El tipo de broadcast solo puede ser HELLO o DATA." + Color.RESET); break; }
                    System.out.println("Enviando broadcast de tipo " + tipoBroadcast + "...");
                    for (String destino : ipsDispositivos.keySet()){ if(!destino.equals(this.nombre)) { enviarMensaje(destino, tipoBroadcast, partes[2]); } }
                    break;
                case "cls":
                case "clear":
                    limpiarConsola();
                    break;
                case "help":
                    System.out.println(Color.YELLOW + "\n======================== GUÍA DEL PROTOCOLO =======================" + Color.RESET);
                    System.out.println("Este programa simula una red. La topología se carga desde 'network_config.txt'.\n");
                    System.out.println(Color.CYAN + "COMANDOS DE COMUNICACIÓN:" + Color.RESET);
                    System.out.println(Color.GREEN + "  HELLO <dest> <msg>" + Color.RESET + "      - Inicia o refresca una sesión de 15s con un dispositivo.");
                    System.out.println(Color.GREEN + "  DATA <dest> <msg>" + Color.RESET + "       - Envía datos a un destino con una sesión activa.");
                    System.out.println(Color.GREEN + "  broadcast <TIPO> <msg>" + Color.RESET + " - Envía un HELLO o DATA a todos los demás dispositivos.\n");
                    System.out.println(Color.CYAN + "COMANDOS DE RED (UTILIDADES):" + Color.RESET);
                    System.out.println(Color.GREEN + "  ping <dest>" + Color.RESET + "            - Comprueba la conectividad y mide la latencia.");
                    System.out.println(Color.GREEN + "  trace <dest>" + Color.RESET + "           - Muestra la ruta que toma un paquete.\n");
                    System.out.println(Color.CYAN + "COMANDOS DE INSPECCIÓN:" + Color.RESET);
                    System.out.println(Color.GREEN + "  show route" + Color.RESET + "           - Muestra la tabla de enrutamiento.");
                    System.out.println(Color.GREEN + "  show devices" + Color.RESET + "         - Lista todos los dispositivos de la red.");
                    System.out.println(Color.GREEN + "  show sessions" + Color.RESET + "        - Muestra tus conversaciones activas.\n");
                    System.out.println(Color.CYAN + "OTROS COMANDOS:" + Color.RESET);
                    System.out.println(Color.GREEN + "  clear / cls" + Color.RESET + "          - Limpia la pantalla de la consola.");
                    System.out.println(Color.GREEN + "  exit" + Color.RESET + "                 - Cierra este dispositivo.");
                    System.out.println(Color.YELLOW + "=====================================================================\n" + Color.RESET);
                    break;
                case "exit":
                    System.exit(0);
                    break;
                default:
                    if (partes.length < 3) { System.out.println(Color.RED + "Comando o formato de mensaje inválido. Usa 'help'." + Color.RESET); continue; }
                    enviarMensaje(partes[1], partes[0], partes[2]);
            }
        }
    }
}