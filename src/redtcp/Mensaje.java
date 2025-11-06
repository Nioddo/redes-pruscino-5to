package redtcp;

import java.io.Serializable;
import java.util.Map;

public class Mensaje implements Serializable {
    String tipo, origen, destino;
    // --- ESTA LÍNEA ES LA CLAVE ---
    // 'contenido' DEBE ser un Map, no un String.
    Map<String, byte[]> contenido;
    long id;
    int ttl;

    // Constructor que acepta el Map
    public Mensaje(String tipo, String origen, String destino, Map<String, byte[]> contenido, long id, int ttl) {
        this.tipo = tipo;
        this.origen = origen;
        this.destino = destino;
        this.contenido = contenido;
        this.id = id;
        this.ttl = ttl;
    }

    // Constructor de ayuda para mensajes simples (como PING) que convierte un String a un Map
    public Mensaje(String tipo, String origen, String destino, String contenidoSimple, long id, int ttl) {
        this(tipo, origen, destino, Map.of("payload", contenidoSimple.getBytes()), id, ttl);
    }
}