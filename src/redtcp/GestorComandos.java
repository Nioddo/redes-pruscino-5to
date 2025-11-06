package redtcp;


public interface GestorComandos {
    // void manejarGetkey(String destino); // ELIMINADO
    void manejarHello(String destino);
    void manejarData(String destino, String mensaje);
    void manejarPing(String destino);
    void manejarClear();
    void manejarExit();
}