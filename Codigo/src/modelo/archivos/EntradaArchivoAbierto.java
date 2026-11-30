package modelo.archivos;

/**
 * Entrada de la tabla de archivos abiertos del sistema.
 *
 * Cada vez que una terminal abre un archivo (cat, less, note, write)
 * se registra una entrada; al cerrarlo se libera. El descriptor es
 * la posicion de la entrada dentro de la tabla.
 *
 * Corresponde al "uso actual" de la Tabla 12.1 de Stallings:
 * que procesos tienen el archivo abierto y en que modo.
 */
public final class EntradaArchivoAbierto {

    public static final char MODO_LECTURA = 'R';
    public static final char MODO_ESCRITURA = 'W';

    private final int descriptor;
    private final int idFCB;
    private final int idUsuario;
    private final char modo;
    private final int idSesion;
    private final long pidProceso;
    private final long fechaApertura;

    public EntradaArchivoAbierto(
            int descriptor,
            int idFCB,
            int idUsuario,
            char modo,
            int idSesion,
            long pidProceso,
            long fechaApertura) {

        if (descriptor < 0) {
            throw new IllegalArgumentException("Descriptor invalido.");
        }
        if (idFCB < 0) {
            throw new IllegalArgumentException("FCB invalido.");
        }
        if (idUsuario < 0) {
            throw new IllegalArgumentException("Usuario invalido.");
        }
        if (modo != MODO_LECTURA && modo != MODO_ESCRITURA) {
            throw new IllegalArgumentException("Modo de apertura invalido: " + modo);
        }

        this.descriptor = descriptor;
        this.idFCB = idFCB;
        this.idUsuario = idUsuario;
        this.modo = modo;
        this.idSesion = idSesion;
        this.pidProceso = pidProceso;
        this.fechaApertura = fechaApertura;
    }

    public int getDescriptor() {
        return descriptor;
    }

    public int getIdFCB() {
        return idFCB;
    }

    public int getIdUsuario() {
        return idUsuario;
    }

    public char getModo() {
        return modo;
    }

    public boolean esEscritura() {
        return modo == MODO_ESCRITURA;
    }

    public int getIdSesion() {
        return idSesion;
    }

    public long getPidProceso() {
        return pidProceso;
    }

    public long getFechaApertura() {
        return fechaApertura;
    }

    @Override
    public String toString() {
        return "EntradaArchivoAbierto{fd=" + descriptor
                + ", fcb=" + idFCB
                + ", uid=" + idUsuario
                + ", modo=" + modo
                + ", sesion=" + idSesion
                + ", pid=" + pidProceso + "}";
    }
}
