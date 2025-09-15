package redtcp;
public class PC2 extends DispositivoBase {
    public PC2(String nombre, int puerto) {
        super(nombre, puerto);
    }
    public static void main(String[] args) {
        new PC2("PC2", 5002).run();
    }
}