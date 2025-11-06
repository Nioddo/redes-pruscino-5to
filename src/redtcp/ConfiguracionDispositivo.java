package redtcp;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Almacena toda la configuración de un dispositivo, cargada desde el archivo.
 * Es un objeto de datos (alta cohesión).
 */
public class ConfiguracionDispositivo {
    // Info propia
    private final String nombre;
    private final int puerto;
    private final Map<String, String> tablaRutas;

    // Info de la red
    private final Map<String, Integer> puertosDispositivos;
    private final Map<String, String> ipsDispositivos;

    // Info de cripto
    private final int rsaKeySize;
    private final int aesKeySize;
    private final String hashAlgorithm;

    // NUEVA LÍNEA: Info de red
    private final int ttlInicial;

    public ConfiguracionDispositivo(String nombre, int puerto, int rsaKeySize, int aesKeySize, String hashAlgorithm, int ttlInicial) {
        this.nombre = nombre;
        this.puerto = puerto;
        this.rsaKeySize = rsaKeySize;
        this.aesKeySize = aesKeySize;
        this.hashAlgorithm = hashAlgorithm;
        this.ttlInicial = ttlInicial;

        // Se inicializan vacíos, se llenarán durante la carga
        this.tablaRutas = new ConcurrentHashMap<>();
        this.puertosDispositivos = new ConcurrentHashMap<>();
        this.ipsDispositivos = new ConcurrentHashMap<>();
    }

    // --- Métodos de acceso (Getters) ---
    public String getNombre() { return nombre; }
    public int getPuerto() { return puerto; }
    public Map<String, String> getTablaRutas() { return tablaRutas; }
    public Map<String, Integer> getPuertosDispositivos() { return puertosDispositivos; }
    public Map<String, String> getIpsDispositivos() { return ipsDispositivos; }
    public int getRsaKeySize() { return rsaKeySize; }
    public int getAesKeySize() { return aesKeySize; }
    public String getHashAlgorithm() { return hashAlgorithm; }
    public int getTtlInicial() { return ttlInicial; }

    // --- Métodos para el cargador (Setters de conveniencia) ---
    public void agregarRuta(String destino, String siguienteSalto) {
        this.tablaRutas.put(destino, siguienteSalto);
    }

    public void agregarDispositivo(String nombre, String ip, int puerto) {
        this.ipsDispositivos.put(nombre, ip);
        this.puertosDispositivos.put(nombre, puerto);
    }
}