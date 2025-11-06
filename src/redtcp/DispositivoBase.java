package redtcp;

import javax.crypto.SecretKey;
import java.io.File;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Alta Cohesión: Esta clase es el "cerebro" o "núcleo del protocolo".
 * (Versión 100% automática, sin get_key)
 */
public class DispositivoBase implements GestorComandos {

    // --- Componentes ---
    protected final ConfiguracionDispositivo config;
    private final GestorRed gestorRed;
    private final InterfazUsuario ui;

    // --- Atributos de Estado ---
    private final Map<Long, Long> pingsEnviados = new ConcurrentHashMap<>();
    private static long messageIdCounter = 0;

    // --- Constante de Timeout (en milisegundos) ---
    private static final long SESSION_TIMEOUT_MS = 15000; // 15 segundos

    // --- Atributos de Criptografía ---
    private PrivateKey miClavePrivada;
    private PublicKey miClavePublica;
    private final Map<String, PublicKey> clavesPublicas = new ConcurrentHashMap<>();
    private final Map<String, SecretKey> clavesDeSesion = new ConcurrentHashMap<>();

    // --- Map para rastrear la actividad de la sesión ---
    private final Map<String, Long> sessionActivityTimestamps = new ConcurrentHashMap<>();

    private final String hashAlgorithm;
    private final Map<String, Boolean> helloPendiente = new ConcurrentHashMap<>();

    /**
     * Constructor refactorizado. Construye sus componentes (UI y Red).
     */
    public DispositivoBase(ConfiguracionDispositivo config) {
        this.config = config;
        this.hashAlgorithm = config.getHashAlgorithm();

        // Inyectamos 'this' (que es un GestorComandos) a la UI.
        this.ui = new InterfazUsuario(config.getNombre(), this);

        // Inyectamos los métodos de callback (procesar y loguear) al GestorRed.
        this.gestorRed = new GestorRed(this::procesarMensaje, this.ui::logError);

        cargarClavesPropias(config.getNombre(), config.getRsaKeySize());
    }

    /**
     * Inicia la ejecución del dispositivo (ahora orquesta los componentes).
     */
    public void run() {
        ui.mostrarBanner(config.getPuerto());
        gestorRed.iniciarServidor(config.getPuerto());
        ui.consola(); // Esto bloquea el hilo principal, el servidor corre en su propio hilo.
    }

    private void cargarClavesPropias(String nombre, int rsaKeySize) {
        try {
            File pubFile = new File(nombre + ".pub");
            File privFile = new File(nombre + ".priv");
            if (!pubFile.exists() || !privFile.exists()) {
                ui.logEvento(Color.YELLOW, "No se encontraron claves RSA. Generando nuevas...", null);
                KeyPair keyPair = CryptoManager.generateRsaKeyPair(rsaKeySize);
                CryptoManager.saveKeyPair(nombre, keyPair);
            }
            miClavePublica = CryptoManager.loadPublicKey(nombre + ".pub");
            miClavePrivada = CryptoManager.loadPrivateKey(nombre + ".priv");
            ui.logEvento(Color.GREEN, "Claves RSA propias cargadas para " + nombre + ".", null);
        } catch (Exception e) {
            ui.logAlerta("ERROR CRÍTICO al cargar/generar claves", e.getMessage());
            System.exit(1);
        }
    }

    // --- MÉTODO: Lógica de Timeout (Alta Cohesión) ---
    private void checkSessionTimeout(String peerName) {
        Long lastActivity = sessionActivityTimestamps.get(peerName);
        if (lastActivity == null) {
            return;
        }

        long elapsed = System.currentTimeMillis() - lastActivity;
        if (elapsed > SESSION_TIMEOUT_MS) {
            // --- ¡TIMEOUT! ---
            clavesDeSesion.remove(peerName);
            sessionActivityTimestamps.remove(peerName);
            ui.logEvento(Color.YELLOW, "! [Sesión Expirada] La sesión segura con " + peerName + " ha caducado.", "Se requiere 'hello'.");
        }
    }

    // --- Lógica del Protocolo (Recepción) ---

    protected void procesarMensaje(Mensaje msg) {
        if (msg.contenido == null) {
            ui.logAlerta("Mensaje corrupto recibido", "El contenido del mensaje es nulo. Origen: " + msg.origen);
            return;
        }

        if (msg.destino.equals(config.getNombre())) {
            // El mensaje es para mí
            switch (msg.tipo.toUpperCase()) {
                case "KEY_REQUEST":
                    ui.logEvento(Color.CYAN, "<< [KEY_REQUEST] " + msg.origen + " solicita mi clave pública.", null);
                    enviarClavePublica(msg.origen);
                    break;
                case "KEY_REPLY":
                    procesarRespuestaDeClave(msg);
                    break;
                case "SECURE_HELLO":
                    procesarSecureHello(msg);
                    break;
                case "SECURE_DATA":
                    procesarSecureData(msg);
                    break;
                case "PING":
                    byte[] pingPayload = msg.contenido.get("payload");
                    if (pingPayload == null) { ui.logAlerta("Mensaje PING malformado", "No se encontró 'payload'. Origen: " + msg.origen); return; }
                    InfoRuta rutaPing = resolverSiguienteSalto(msg.origen);
                    if (rutaPing == null) return;
                    long pingId = Long.parseLong(new String(pingPayload));
                    Mensaje pongMsg = new Mensaje("PONG", config.getNombre(), msg.origen, msg.contenido, pingId, config.getTtlInicial());
                    gestorRed.enviar(pongMsg, rutaPing.ip, rutaPing.puerto);
                    ui.logEvento(Color.CYAN, ">> [PONG] Respondiendo a " + msg.origen, null);
                    break;
                case "PONG":
                    byte[] pongPayload = msg.contenido.get("payload");
                    if (pongPayload == null) { ui.logAlerta("Mensaje PONG malformado", "No se encontró 'payload'. Origen: " + msg.origen); return; }
                    Long tInicio = pingsEnviados.remove(Long.parseLong(new String(pongPayload)));
                    if (tInicio != null) ui.logEvento(Color.CYAN, String.format("<< [PONG] Respuesta de %s en %dms", msg.origen, System.currentTimeMillis() - tInicio), null);
                    break;
                default:
                    ui.logAlerta("Tipo de mensaje desconocido recibido: " + msg.tipo, "Origen: " + msg.origen);
            }
        } else {
            // No es para mí, lo reenvío
            reenviarMensaje(msg);
        }
    }

    private void enviarClavePublica(String destino) {
        try {
            InfoRuta ruta = resolverSiguienteSalto(destino);
            if (ruta == null) return;
            byte[] pubKeyBytes = miClavePublica.getEncoded();
            Map<String, byte[]> contenido = Map.of("publicKey", pubKeyBytes);
            Mensaje msg = new Mensaje("KEY_REPLY", config.getNombre(), destino, contenido, ++messageIdCounter, config.getTtlInicial());
            gestorRed.enviar(msg, ruta.ip, ruta.puerto);
            ui.logEvento(Color.CYAN, ">> [KEY_REPLY] Enviando mi clave pública a " + destino, null);
        } catch (Exception e) {
            ui.logAlerta("Error al enviar clave pública", e.getMessage());
        }
    }

    private void procesarRespuestaDeClave(Mensaje msg) {
        try {
            byte[] pubKeyBytes = msg.contenido.get("publicKey");
            if (pubKeyBytes == null) {
                ui.logAlerta("Respuesta de clave inválida", "El mensaje KEY_REPLY de " + msg.origen + " no contenía 'publicKey'.");
                return;
            }
            PublicKey claveRecibida = CryptoManager.publicKeyFromBytes(pubKeyBytes);
            clavesPublicas.put(msg.origen, claveRecibida);
            ui.logEvento(Color.GREEN, "✔ [Clave Pública Recibida] La clave de " + msg.origen + " ha sido almacenada.", null);

            if (helloPendiente.remove(msg.origen) != null) {
                ui.logEvento(Color.CYAN, "Clave recibida. Iniciando 'hello' pendiente a " + msg.origen + "...", null);
                manejarHello(msg.origen);
            }

        } catch (Exception e) {
            ui.logAlerta("Error procesando clave de " + msg.origen, e.getMessage());
        }
    }

    private void procesarSecureHello(Mensaje msg) {
        try {
            ui.logEvento(Color.YELLOW, "<< [SECURE_HELLO] Petición de sesión segura de " + msg.origen, null);

            byte[] claveSesionCifrada = msg.contenido.get("sessionKey");
            byte[] hashFirmado = msg.contenido.get("signature");
            byte[] senderPubKeyBytes = msg.contenido.get("senderPublicKey");

            if (claveSesionCifrada == null || hashFirmado == null || senderPubKeyBytes == null) {
                ui.logAlerta("Mensaje SECURE_HELLO malformado", "Falta 'sessionKey', 'signature' o 'senderPublicKey'. Origen: " + msg.origen);
                return;
            }

            PublicKey clavePublicaEmisor;
            try {
                clavePublicaEmisor = CryptoManager.publicKeyFromBytes(senderPubKeyBytes);
                clavesPublicas.put(msg.origen, clavePublicaEmisor);
            } catch (Exception e_key) {
                ui.logAlerta("Fallo de criptografía", "Clave pública recibida de " + msg.origen + " en SECURE_HELLO está corrupta.");
                return;
            }

            byte[] claveSesionBytes = CryptoManager.decrypt(miClavePrivada, claveSesionCifrada, "RSA");
            byte[] hashRecibido = CryptoManager.decrypt(clavePublicaEmisor, hashFirmado, "RSA");
            byte[] hashCalculado = CryptoManager.hash(claveSesionBytes, this.hashAlgorithm);

            if (Arrays.equals(hashRecibido, hashCalculado)) {
                SecretKey claveDeSesion = CryptoManager.keyFromBytes(claveSesionBytes);
                clavesDeSesion.put(msg.origen, claveDeSesion);
                sessionActivityTimestamps.put(msg.origen, System.currentTimeMillis()); // Inicia timer
                ui.logEvento(Color.GREEN, "✔ [Sesión Segura Establecida] con " + msg.origen, "La clave de sesión ha sido verificada y almacenada.");
            } else {
                ui.logAlerta("FALLO DE AUTENTICIDAD en SECURE_HELLO", "El hash de la clave de sesión no coincide. Origen: " + msg.origen);
            }
        } catch (Exception e) {
            ui.logAlerta("Error de criptografía en SECURE_HELLO", e.getMessage());
        }
    }

    private void procesarSecureData(Mensaje msg) {
        try {
            checkSessionTimeout(msg.origen); // Comprueba timeout
            SecretKey claveDeSesion = clavesDeSesion.get(msg.origen);
            if (claveDeSesion == null) {
                ui.logAlerta("Fallo de sesión", "Mensaje SECURE_DATA recibido de " + msg.origen + " sin una sesión segura establecida (o la sesión expiró).");
                return;
            }
            sessionActivityTimestamps.put(msg.origen, System.currentTimeMillis()); // Reinicia timer

            PublicKey clavePublicaEmisor = clavesPublicas.get(msg.origen);
            if (clavePublicaEmisor == null) {
                ui.logAlerta("Fallo de autenticidad", "No se encontró la clave pública para " + msg.origen);
                return;
            }
            byte[] datosCifrados = msg.contenido.get("data");
            byte[] hashFirmado = msg.contenido.get("signature");
            if (datosCifrados == null || hashFirmado == null) {
                ui.logAlerta("Mensaje SECURE_DATA malformado", "Falta 'data' o 'signature'. Origen: " + msg.origen);
                return;
            }
            byte[] hashRecibido = CryptoManager.decrypt(clavePublicaEmisor, hashFirmado, "RSA");
            byte[] hashCalculado = CryptoManager.hash(datosCifrados, this.hashAlgorithm);

            if (!Arrays.equals(hashRecibido, hashCalculado)) {
                ui.logAlerta("FALLO DE INTEGRIDAD en SECURE_DATA", "El hash del mensaje no coincide. El mensaje pudo haber sido alterado. Origen: " + msg.origen);
                return;
            }
            byte[] datosPlano = CryptoManager.decrypt(claveDeSesion, datosCifrados, "AES");
            ui.logEvento(Color.MAGENTA, String.format("<< [SECURE_DATA] Recibido de %s (ID: %d)", msg.origen, msg.id), new String(datosPlano));
        } catch (Exception e) {
            ui.logAlerta("Error de criptografía en SECURE_DATA", e.getMessage());
        }
    }


    // --- Lógica de Enrutamiento y Envío (Iniciada por la UI) ---

    private static class InfoRuta {
        final String ip;
        final int puerto;
        final String siguienteSalto;
        InfoRuta(String ip, int puerto, String siguienteSalto) {
            this.ip = ip;
            this.puerto = puerto;
            this.siguienteSalto = siguienteSalto;
        }
    }

    private InfoRuta resolverSiguienteSalto(String destinoFinal) {
        String siguienteSalto = config.getTablaRutas().get(destinoFinal);
        if (siguienteSalto == null) {
            if (config.getPuertosDispositivos().containsKey(destinoFinal)) {
                siguienteSalto = destinoFinal; // Es un vecino directo
            } else {
                ui.logError("Error: No hay ruta definida para " + destinoFinal);
                return null;
            }
        }
        Integer puertoDestino = config.getPuertosDispositivos().get(siguienteSalto);
        String ipDestino = config.getIpsDispositivos().get(siguienteSalto);
        if (puertoDestino == null || ipDestino == null) {
            ui.logError("Error: No tengo info de IP/Puerto para el salto '" + siguienteSalto + "'. Revise config.");
            return null;
        }
        return new InfoRuta(ipDestino, puertoDestino, siguienteSalto);
    }

    protected void reenviarMensaje(Mensaje msg) {
        if (msg.ttl <= 1) {
            ui.logEvento(Color.RED, "! [TTL Expirado] Descartando mensaje para " + msg.destino, null);
            return;
        }
        InfoRuta ruta = resolverSiguienteSalto(msg.destino);
        if (ruta == null) {
            ui.logEvento(Color.RED, "! [Error de Ruta] No sé cómo reenviar hacia " + msg.destino, null);
            return;
        }
        msg.ttl--;
        gestorRed.enviar(msg, ruta.ip, ruta.puerto);
        ui.logEvento(Color.YELLOW, String.format(".. [%s] Reenviado hacia %s (via %s, TTL: %d)", msg.tipo.toUpperCase(), msg.destino, ruta.siguienteSalto, msg.ttl), null);
    }



    @Override
    public void manejarHello(String destino) {
        PublicKey clavePublicaDestino = clavesPublicas.get(destino);

        // Lógica de automatización
        if (clavePublicaDestino == null) {
            ui.logEvento(Color.YELLOW, "Clave pública de " + destino + " no encontrada.", "Solicitando clave automáticamente antes del HELLO...");
            helloPendiente.put(destino, true);
            InfoRuta ruta = resolverSiguienteSalto(destino);
            if (ruta == null) return;
            // La lógica de `manejarGetkey` (solicitar la clave) vive aquí ahora
            Mensaje msg = new Mensaje("KEY_REQUEST", config.getNombre(), destino, "", ++messageIdCounter, config.getTtlInicial());
            gestorRed.enviar(msg, ruta.ip, ruta.puerto);
            return; // Espera a que KEY_REPLY llame a manejarHello de nuevo
        }

        // Si la clave existe, continúa
        InfoRuta ruta = resolverSiguienteSalto(destino);
        if (ruta == null) return;

        try {
            SecretKey claveDeSesion = CryptoManager.generateAesKey(config.getAesKeySize());
            clavesDeSesion.put(destino, claveDeSesion);
            sessionActivityTimestamps.put(destino, System.currentTimeMillis()); // Inicia timer
            byte[] claveSesionBytes = claveDeSesion.getEncoded();
            byte[] claveSesionCifrada = CryptoManager.encrypt(clavePublicaDestino, claveSesionBytes, "RSA");
            byte[] hashClave = CryptoManager.hash(claveSesionBytes, this.hashAlgorithm);
            byte[] hashFirmado = CryptoManager.encrypt(miClavePrivada, hashClave, "RSA");

            Map<String, byte[]> contenido = new HashMap<>();
            contenido.put("sessionKey", claveSesionCifrada);
            contenido.put("signature", hashFirmado);
            contenido.put("senderPublicKey", miClavePublica.getEncoded()); // Envía clave pública

            Mensaje msg = new Mensaje("SECURE_HELLO", config.getNombre(), destino, contenido, ++messageIdCounter, config.getTtlInicial());
            gestorRed.enviar(msg, ruta.ip, ruta.puerto);
            ui.logEvento(Color.MAGENTA, ">> [SECURE_HELLO] Enviado a " + destino + " (via " + ruta.siguienteSalto + ")", null);

        } catch (Exception e) {
            ui.logAlerta("Error al iniciar sesión segura", e.getMessage());
        }
    }

    @Override
    public void manejarData(String destino, String mensaje) {
        checkSessionTimeout(destino); // Comprueba timeout
        SecretKey claveDeSesion = clavesDeSesion.get(destino);
        if (claveDeSesion == null) {
            ui.logError("\nError: No hay una sesión segura con " + destino + ". Usa 'hello " + destino + "' primero.");
            return;
        }
        sessionActivityTimestamps.put(destino, System.currentTimeMillis()); // Reinicia timer

        InfoRuta ruta = resolverSiguienteSalto(destino);
        if (ruta == null) return;

        try {
            byte[] datosCifrados = CryptoManager.encrypt(claveDeSesion, mensaje.getBytes(), "AES");
            byte[] hashCifrado = CryptoManager.hash(datosCifrados, this.hashAlgorithm);
            byte[] hashFirmado = CryptoManager.encrypt(miClavePrivada, hashCifrado, "RSA");

            Map<String, byte[]> contenido = new HashMap<>();
            contenido.put("data", datosCifrados);
            contenido.put("signature", hashFirmado);

            Mensaje msg = new Mensaje("SECURE_DATA", config.getNombre(), destino, contenido, ++messageIdCounter, config.getTtlInicial());
            gestorRed.enviar(msg, ruta.ip, ruta.puerto);
            ui.logEvento(Color.MAGENTA, ">> [SECURE_DATA] Enviado a " + destino + " (via " + ruta.siguienteSalto + ")", "Cifrado: " + mensaje);

        } catch (Exception e) {
            ui.logAlerta("Error al enviar datos seguros", e.getMessage());
        }
    }

    @Override
    public void manejarPing(String destino) {
        InfoRuta ruta = resolverSiguienteSalto(destino);
        if (ruta == null) return;
        long nuevoId = ++messageIdCounter;
        pingsEnviados.put(nuevoId, System.currentTimeMillis());
        Mensaje msg = new Mensaje("PING", config.getNombre(), destino, String.valueOf(nuevoId), nuevoId, config.getTtlInicial());
        gestorRed.enviar(msg, ruta.ip, ruta.puerto);
        ui.logEvento(Color.CYAN, ">> [PING] Enviado a " + destino + " (via " + ruta.siguienteSalto + ")", null);
    }

    @Override
    public void manejarClear() {
        for (int i = 0; i < 50; i++) System.out.println();
    }

    @Override
    public void manejarExit() {
        System.exit(0);
    }
}