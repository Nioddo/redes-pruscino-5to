package redtcp;
public class PC3 extends DispositivoBase {
    public PC3(String nombre, int puerto) {
        super(nombre, puerto);
    }
    public static void main(String[] args) {
        new PC3("PC3", 5003).run();
    }
}