package redtcp;
public class PC1 extends DispositivoBase {
    public PC1(String nombre, int puerto) {
        super(nombre, puerto);
    }
    public static void main(String[] args) {
        new PC1("PC1", 5001).run();
    }
}