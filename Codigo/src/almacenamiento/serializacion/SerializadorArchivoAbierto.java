package almacenamiento.serializacion;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import modelo.archivos.EntradaArchivoAbierto;
import modelo.disco.DistribucionMetadatos;

/**
 * Convierte una entrada de la tabla de archivos abiertos
 * a un registro binario de tamano fijo y viceversa.
 *
 * Formato (64 bytes, BIG_ENDIAN):
 *
 *  0      estado (1 = en uso, 0 = libre)
 *  1      modo ('R' lectura, 'W' escritura)
 *  2-3    reservado
 *  4-7    id del FCB
 *  8-11   id del usuario que abrio
 *  12-15  id de la sesion (terminal)
 *  16-23  PID del proceso de la terminal
 *  24-31  fecha de apertura (epoch ms)
 *  32-63  reservado
 */
public final class SerializadorArchivoAbierto {

    public static final int TAMANO =
            DistribucionMetadatos.TAMANO_REGISTRO_ARCHIVO_ABIERTO;

    private static final byte ESTADO_LIBRE = 0;
    private static final byte ESTADO_EN_USO = 1;

    private SerializadorArchivoAbierto() {
        // Clase utilitaria.
    }

    public static byte[] serializar(EntradaArchivoAbierto entrada) {
        if (entrada == null) {
            throw new IllegalArgumentException("La entrada no puede ser nula.");
        }

        ByteBuffer buffer = ByteBuffer.allocate(TAMANO)
                .order(ByteOrder.BIG_ENDIAN);

        buffer.put(ESTADO_EN_USO);
        buffer.put((byte) entrada.getModo());
        buffer.putShort((short) 0);
        buffer.putInt(entrada.getIdFCB());
        buffer.putInt(entrada.getIdUsuario());
        buffer.putInt(entrada.getIdSesion());
        buffer.putLong(entrada.getPidProceso());
        buffer.putLong(entrada.getFechaApertura());

        return buffer.array();
    }

    /** Registro de ceros: entrada libre. */
    public static byte[] registroLibre() {
        return new byte[TAMANO];
    }

    /**
     * Interpreta un registro. Devuelve null si la entrada esta libre
     * o si el contenido no es valido.
     */
    public static EntradaArchivoAbierto deserializar(
            int descriptor, byte[] datos) {

        if (datos == null || datos.length != TAMANO) {
            throw new IllegalArgumentException(
                    "El registro de archivo abierto debe medir "
                    + TAMANO + " bytes.");
        }

        ByteBuffer buffer = ByteBuffer.wrap(datos)
                .order(ByteOrder.BIG_ENDIAN);

        byte estado = buffer.get();
        if (estado != ESTADO_EN_USO) {
            return null;
        }

        char modo = (char) buffer.get();
        buffer.getShort();
        int idFCB = buffer.getInt();
        int idUsuario = buffer.getInt();
        int idSesion = buffer.getInt();
        long pid = buffer.getLong();
        long fecha = buffer.getLong();

        try {
            return new EntradaArchivoAbierto(
                    descriptor, idFCB, idUsuario, modo, idSesion, pid, fecha);
        } catch (IllegalArgumentException e) {
            // Registro corrupto: se trata como libre.
            return null;
        }
    }
}
