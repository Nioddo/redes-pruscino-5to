package redtcp;

import java.io.BufferedReader;
import java.io.FileReader;

/**
 * Alta cohesión: Su única responsabilidad es leer un archivo .ini
 * y poblar un objeto ConfiguracionDispositivo.
 */
public class CargadorConfiguracion {

    public static ConfiguracionDispositivo cargar(String nombreArchivo, String nombreDispositivo) throws Exception {
        // Valores por defecto
        int rsaSize = 2048;
        int aesSize = 256;
        String hashAlgo = "SHA-256";
        int puerto = 0;
        int ttl = 15; // Valor por defecto para el TTL

        try (BufferedReader reader = new BufferedReader(new FileReader(nombreArchivo))) {
            String linea;
            String seccionActual = "";

            // --- Primera pasada: Leer configuración de Cripto, Red y Puerto ---
            while ((linea = reader.readLine()) != null) {
                linea = linea.trim();
                if (linea.startsWith("#") || linea.isEmpty()) continue;
                if (linea.startsWith("[") && linea.endsWith("]")) {
                    seccionActual = linea;
                    continue;
                }

                String[] p = linea.split("=");
                if (p.length != 2) continue;
                String clave = p[0].trim();
                String valor = p[1].trim();

                if (seccionActual.equalsIgnoreCase("[Crypto]")) {
                    if (clave.equalsIgnoreCase("rsa_key_size")) rsaSize = Integer.parseInt(valor);
                    if (clave.equalsIgnoreCase("aes_key_size")) aesSize = Integer.parseInt(valor);
                    if (clave.equalsIgnoreCase("hash_algorithm")) hashAlgo = valor;
                }

                // Lógica añadida para leer la sección [Network]
                if (seccionActual.equalsIgnoreCase("[Network]")) {
                    if (clave.equalsIgnoreCase("ttl_inicial")) ttl = Integer.parseInt(valor);
                }

                if (seccionActual.equalsIgnoreCase("[" + nombreDispositivo + " Config]")) {
                    if (clave.equalsIgnoreCase("puerto")) puerto = Integer.parseInt(valor);
                }
            }

            if (puerto == 0) {
                throw new Exception("No se encontró la sección [" + nombreDispositivo + " Config] o el 'puerto' en " + nombreArchivo);
            }

            // Crear el objeto de configuración con todos los valores leídos
            ConfiguracionDispositivo config = new ConfiguracionDispositivo(nombreDispositivo, puerto, rsaSize, aesSize, hashAlgo, ttl);

            // --- Segunda pasada: Leer Dispositivos y Rutas ---
            reader.close(); // Cerramos y volvemos a abrir para reiniciar el lector
            BufferedReader reader2 = new BufferedReader(new FileReader(nombreArchivo));
            seccionActual = "";

            while ((linea = reader2.readLine()) != null) {
                linea = linea.trim();
                if (linea.startsWith("#") || linea.isEmpty()) continue;
                if (linea.startsWith("[") && linea.endsWith("]")) {
                    seccionActual = linea;
                    continue;
                }

                String[] p = linea.split("=");
                if (p.length != 2) continue;
                String clave = p[0].trim();
                String valor = p[1].trim();

                if (seccionActual.equalsIgnoreCase("[Devices]")) {
                    String[] a = valor.split(":");
                    config.agregarDispositivo(clave, a[0], Integer.parseInt(a[1]));
                } else if (seccionActual.equalsIgnoreCase("[" + nombreDispositivo + " Routes]")) {
                    config.agregarRuta(clave, valor);
                }
            }
            reader2.close();

            System.out.println(Color.CYAN + "[" + nombreDispositivo + "] Configuración cargada desde " + nombreArchivo + Color.RESET);
            System.out.println(Color.CYAN + "      └─ Rutas conocidas: " + config.getTablaRutas().keySet() + Color.RESET);
            return config;

        } catch (Exception e) {
            System.out.println(Color.RED + "ERROR CRÍTICO al leer config: " + e.getMessage() + Color.RESET);
            throw e; // Relanzamos para detener la ejecución
        }
    }
}