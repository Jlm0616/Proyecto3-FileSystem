package almacenamiento.serializacion;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import modelo.disco.DistribucionMetadatos;
import modelo.disco.EncabezadoMetadatos;

/**
 * Formato binario del encabezado de metadatos (512 bytes, BIG_ENDIAN):
 *
 *  0-3    magic "MFSH" (0x4D465348)
 *  4-7    version
 *  8-15   fecha de formateo (epoch ms)
 *  16-23  fecha del ultimo montaje (epoch ms, 0 = nunca)
 *  24-31  cantidad de montajes
 *  32-511 reservado (ceros)
 */
public final class SerializadorEncabezadoMetadatos {

    public static final int TAMANO = DistribucionMetadatos.TAMANO_ENCABEZADO;

    private SerializadorEncabezadoMetadatos() {
        // Clase utilitaria.
    }

    public static byte[] serializar(EncabezadoMetadatos encabezado) {
        if (encabezado == null) {
            throw new IllegalArgumentException("El encabezado no puede ser nulo.");
        }
        ByteBuffer buffer = ByteBuffer.allocate(TAMANO).order(ByteOrder.BIG_ENDIAN);
        buffer.putInt(EncabezadoMetadatos.MAGIC);
        buffer.putInt(EncabezadoMetadatos.VERSION);
        buffer.putLong(encabezado.getFechaFormateo());
        buffer.putLong(encabezado.getFechaUltimoMontaje());
        buffer.putLong(encabezado.getCantidadMontajes());
        return buffer.array();
    }

    /**
     * Devuelve null si el bloque no contiene un encabezado valido
     * (por ejemplo, un disco formateado con una version anterior).
     */
    public static EncabezadoMetadatos deserializar(byte[] datos) {
        if (datos == null || datos.length != TAMANO) {
            throw new IllegalArgumentException(
                    "El encabezado debe medir " + TAMANO + " bytes.");
        }
        ByteBuffer buffer = ByteBuffer.wrap(datos).order(ByteOrder.BIG_ENDIAN);
        if (buffer.getInt() != EncabezadoMetadatos.MAGIC
                || buffer.getInt() != EncabezadoMetadatos.VERSION) {
            return null;
        }
        try {
            return new EncabezadoMetadatos(
                    buffer.getLong(), buffer.getLong(), buffer.getLong());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
