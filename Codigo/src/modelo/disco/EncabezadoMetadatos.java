package modelo.disco;

/**
 * Encabezado de la region de metadatos (primeros 512 bytes).
 *
 * Guarda datos de uso del volumen que no forman parte de la
 * geometria del superbloque:
 *  - fecha en que se formateo el disco,
 *  - fecha del ultimo montaje,
 *  - cantidad de veces que se ha montado.
 *
 * Se muestran con el comando infoFS.
 */
public final class EncabezadoMetadatos {

    /** "MFSH" en ASCII: identifica un encabezado valido. */
    public static final int MAGIC = 0x4D465348;
    public static final int VERSION = 1;

    private final long fechaFormateo;
    private final long fechaUltimoMontaje;
    private final long cantidadMontajes;

    public EncabezadoMetadatos(
            long fechaFormateo,
            long fechaUltimoMontaje,
            long cantidadMontajes) {

        if (fechaFormateo <= 0) {
            throw new IllegalArgumentException("Fecha de formateo invalida.");
        }
        if (fechaUltimoMontaje < 0) {
            throw new IllegalArgumentException("Fecha de montaje invalida.");
        }
        if (cantidadMontajes < 0) {
            throw new IllegalArgumentException("Cantidad de montajes invalida.");
        }

        this.fechaFormateo = fechaFormateo;
        this.fechaUltimoMontaje = fechaUltimoMontaje;
        this.cantidadMontajes = cantidadMontajes;
    }

    /** Encabezado de un disco recien formateado (aun no montado). */
    public static EncabezadoMetadatos nuevo(long fechaFormateo) {
        return new EncabezadoMetadatos(fechaFormateo, 0, 0);
    }

    /** Copia con un montaje mas registrado en la fecha indicada. */
    public EncabezadoMetadatos conMontaje(long fecha) {
        return new EncabezadoMetadatos(fechaFormateo, fecha, cantidadMontajes + 1);
    }

    public long getFechaFormateo() {
        return fechaFormateo;
    }

    public long getFechaUltimoMontaje() {
        return fechaUltimoMontaje;
    }

    public long getCantidadMontajes() {
        return cantidadMontajes;
    }
}
