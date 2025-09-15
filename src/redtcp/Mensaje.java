
package redtcp;
import java.io.Serializable;
public class Mensaje implements Serializable {
    String tipo, origen, destino, contenido;
    long id;
    int ttl;
    public Mensaje(String tipo, String origen, String destino, String contenido, long id, int ttl) {
        this.tipo = tipo; this.origen = origen;
        this.destino = destino;
        this.contenido = contenido;
        this.id = id; this.ttl = ttl;
    }
    @Override public String toString() { return String.format("Msg(id=%d, tipo=%s, de=%s, para=%s, ttl=%d, cont='%s')", id, tipo, origen, destino, ttl, contenido); }
}