package modelo.archivos;

/**
 * Un bloque fisico asignado a un archivo, tal como lo muestra viewFCB.
 *
 * Permite comprobar en el .fs donde quedo guardado cada fragmento:
 *  - indice: posicion del bloque dentro de la region de datos (0..N-1),
 *  - offset: byte absoluto dentro del archivo .fs,
 *  - rol: DATOS (contigua), ENLAZADO (datos + puntero al siguiente) o
 *         INDICE (bloque con la lista de bloques, asignacion indexada),
 *  - bytesArchivo: cuantos bytes del contenido del archivo guarda,
 *  - siguiente: bloque siguiente de la cadena (solo ENLAZADO; -1 = fin).
 */
public final class BloqueAsignado {

    public enum Rol {
        DATOS,
        ENLAZADO,
        INDICE
    }

    public static final long SIN_SIGUIENTE = -1L;

    private final long indice;
    private final long offset;
    private final Rol rol;
    private final int bytesArchivo;
    private final long siguiente;

    public BloqueAsignado(long indice, long offset, Rol rol,
            int bytesArchivo, long siguiente) {
        if (indice < 0 || offset < 0) {
            throw new IllegalArgumentException("Bloque u offset invalido.");
        }
        if (rol == null) {
            throw new IllegalArgumentException("El rol del bloque es obligatorio.");
        }
        if (bytesArchivo < 0) {
            throw new IllegalArgumentException("Cantidad de bytes invalida.");
        }
        this.indice = indice;
        this.offset = offset;
        this.rol = rol;
        this.bytesArchivo = bytesArchivo;
        this.siguiente = siguiente;
    }

    public long getIndice() {
        return indice;
    }

    public long getOffset() {
        return offset;
    }

    public Rol getRol() {
        return rol;
    }

    public int getBytesArchivo() {
        return bytesArchivo;
    }

    public long getSiguiente() {
        return siguiente;
    }
}
