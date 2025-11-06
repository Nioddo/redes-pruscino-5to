package redtcp;

public class Main {
    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println(Color.RED + "Error: Debes especificar el nombre del dispositivo." + Color.RESET);
            System.out.println("Uso: java redtcp.Main <NombreDispositivo> [archivo_config]");
            System.out.println("Ejemplo: java redtcp.Main PC1");
            return;
        }

        String nombreDispositivo = args[0];
        // El archivo de config es un parámetro opcional, con un valor por defecto
        String archivoConfig = (args.length > 1) ? args[1] : "network_config.txt";

        try {
            // 1. Cargar la configuración
            ConfiguracionDispositivo config = CargadorConfiguracion.cargar(archivoConfig, nombreDispositivo);

            // 2. Iniciar el dispositivo
            System.out.println("Iniciando Dispositivo " + config.getNombre() + " en el puerto " + config.getPuerto());
            DispositivoBase dispositivo = new DispositivoBase(config);
            dispositivo.run();

        } catch (Exception e) {
            System.out.println(Color.RED + "Error fatal al iniciar " + nombreDispositivo + ": " + e.getMessage() + Color.RESET);
            e.printStackTrace();
            System.exit(1);
        }
    }
}