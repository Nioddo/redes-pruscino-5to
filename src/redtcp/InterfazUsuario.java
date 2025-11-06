package redtcp;

import java.util.Scanner;

/**
 * Alta Cohesión: Esta clase tiene UNA sola responsabilidad:
 * Gestionar la entrada (Scanner) y salida (System.out) del usuario.
 * (Versión 100% automática, sin get_key)
 */
public class InterfazUsuario {

    private final String nombreDispositivo;
    private final GestorComandos gestorComandos; // El "cerebro" al que enviar comandos

    public InterfazUsuario(String nombreDispositivo, GestorComandos gestorComandos) {
        this.nombreDispositivo = nombreDispositivo;
        this.gestorComandos = gestorComandos;
    }

    /**
     * Inicia el bucle de la consola. Esto bloqueará el hilo principal.
     */
    public void consola() {
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.print(Color.GREEN + "[" + nombreDispositivo + "]> " + Color.RESET);
            String linea = sc.nextLine();
            if (linea.trim().isEmpty()) continue;

            String[] partes = linea.split(" ", 3);
            String comando = partes[0].toLowerCase();

            // Delega la acción al gestor de comandos
            switch (comando) {
                case "help":
                    mostrarAyuda();
                    break;
                // get_key ha sido eliminado
                case "hello":
                    if (partes.length < 2) { logError("Uso: hello <destino>"); break; }
                    gestorComandos.manejarHello(partes[1]);
                    break;
                case "data":
                    if (partes.length < 3) { logError("Uso: data <destino> <mensaje>"); break; }
                    gestorComandos.manejarData(partes[1], partes[2]);
                    break;
                case "ping":
                    if (partes.length < 2) { logError("Uso: ping <destino>"); break; }
                    gestorComandos.manejarPing(partes[1]);
                    break;
                case "cls": case "clear":
                    gestorComandos.manejarClear();
                    break;
                case "exit":
                    gestorComandos.manejarExit();
                    break;
                default:
                    logError("Comando inválido. Usa 'help'.");
            }
        }
    }

    /**
     * MÉTODO CORREGIDO: Texto de ayuda 100% simplificado.
     */
    private void mostrarAyuda() {
        System.out.println(Color.YELLOW + "\n======================== GUÍA DEL PROTOCOLO ========================" + Color.RESET);
        System.out.println("Este programa simula una red segura con intercambio automático de claves.\n");
        System.out.println(Color.CYAN + "COMUNICACIÓN SEGURA (AUTOMÁTICA):" + Color.RESET);
        System.out.println(Color.GREEN + "  hello <dest>" + Color.RESET + "            - Inicia una sesión segura (intercambia claves si es necesario).");
        System.out.println(Color.GREEN + "  data <dest> <msg>" + Color.RESET + "       - Envía datos por la sesión segura (expira en 15s).\n");
        System.out.println(Color.CYAN + "COMANDOS DE RED (NO SEGUROS):" + Color.RESET);
        System.out.println(Color.GREEN + "  ping <dest>" + Color.RESET + "            - Comprueba la conectividad.\n");
        System.out.println(Color.CYAN + "OTROS COMANDOS:" + Color.RESET);
        System.out.println(Color.GREEN + "  clear / cls" + Color.RESET + "          - Limpia la pantalla de la consola.");
        System.out.println(Color.GREEN + "  exit" + Color.RESET + "                 - Cierra este dispositivo.");
        System.out.println(Color.YELLOW + "====================================================================\n" + Color.RESET);
    }

    public void mostrarBanner(int puerto) {
        System.out.println(Color.CYAN + "========================================" + Color.RESET);
        System.out.println(Color.CYAN + "  Dispositivo: " + Color.YELLOW + String.format("%-20s", nombreDispositivo) + Color.CYAN + "  " + Color.RESET);
        System.out.println(Color.CYAN + "  Puerto: " + Color.YELLOW + String.format("%-26d", puerto) + Color.CYAN + "" + Color.RESET);
        System.out.println(Color.CYAN + "========================================" + Color.RESET);
    }

    // --- Métodos de Logging (sin cambios) ---
    public void logEvento(String color, String header, String content) {
        System.out.print("\r" + " ".repeat(80) + "\r"); // Limpia la línea actual
        System.out.println(color + header + Color.RESET);
        if (content != null && !content.isEmpty()) {
            System.out.println(color + "      └─ \"" + content + "\"" + Color.RESET);
        }
        System.out.print(Color.GREEN + "[" + nombreDispositivo + "]> " + Color.RESET); // Redibuja el prompt
    }

    public void logAlerta(String header, String details) {
        System.out.print("\r" + " ".repeat(80) + "\r");
        System.out.println(Color.RED_BACKGROUND + Color.WHITE + "!!! ALERTA DE SEGURIDAD !!! " + header + Color.RESET);
        if (details != null && !details.isEmpty()) {
            System.out.println(Color.RED_BACKGROUND + Color.WHITE + "      └─ " + details + Color.RESET);
        }
        System.out.print(Color.GREEN + "[" + nombreDispositivo + "]> " + Color.RESET);
    }

    public void logError(String error) {
        System.out.println(Color.RED + error + Color.RESET);
    }
}