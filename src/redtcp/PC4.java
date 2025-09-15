package redtcp;
public class PC4 extends DispositivoBase {
    public PC4(String nombre, int puerto) {
        super(nombre, puerto);
    }
    public static void main(String[] args) {
        new PC4("PC4", 5000).run();
    }
}