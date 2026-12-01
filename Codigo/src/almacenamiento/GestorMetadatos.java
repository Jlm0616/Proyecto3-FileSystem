package almacenamiento;

import almacenamiento.serializacion.SerializadorEncabezadoMetadatos;
import almacenamiento.serializacion.SerializadorGrupo;
import almacenamiento.serializacion.SerializadorUsuario;
import java.io.IOException;
import java.nio.channels.FileLock;
import modelo.disco.DistribucionMetadatos;
import modelo.disco.EncabezadoMetadatos;
import modelo.seguridad.Grupo;
import modelo.seguridad.Usuario;

/**
 * Lee y escribe registros binarios de grupos y usuarios en la zona de
 * metadatos de un DiscoVirtual. No define reglas de negocio de cuentas.
 *
 * Los registros vacios contienen todos sus bytes en cero.
 * Las operaciones individuales se sincronizan sobre la instancia del disco.
 */
public final class GestorMetadatos {

    private final DiscoVirtual disco;
    private final DistribucionMetadatos distribucion;

    public GestorMetadatos(DiscoVirtual disco) {
        if (disco == null) {
            throw new IllegalArgumentException("El disco no puede ser nulo.");
        }
        this.disco = disco;
        this.distribucion = new DistribucionMetadatos(disco.getSuperbloque());

        if (distribucion.getFinMetadatos()
                > disco.getSuperbloque().getTamanoDiscoBytes()) {
            throw new IllegalArgumentException("Los metadatos exceden el disco.");
        }
    }

    /** Guarda un grupo solo si su registro aun esta vacio. */
    public void guardarGrupo(long indice, Grupo grupo) throws IOException {
        byte[] registro = SerializadorGrupo.serializar(grupo);
        long offset = distribucion.obtenerOffsetGrupo(indice);
        synchronized (disco) {
            exigirVacio(offset, SerializadorGrupo.TAMANO);
            disco.escribir(offset, registro);
        }
    }

    /** Devuelve null si el registro todavia no contiene un grupo. */
    public Grupo leerGrupo(long indice) throws IOException {
        long offset = distribucion.obtenerOffsetGrupo(indice);
        synchronized (disco) {
            byte[] registro = disco.leer(offset, SerializadorGrupo.TAMANO);
            return estaVacio(registro)
                    ? null : SerializadorGrupo.deserializar(registro);
        }
    }

    /** Guarda un usuario solo si su registro aun esta vacio. */
    public void guardarUsuario(long indice, Usuario usuario) throws IOException {
        byte[] registro = SerializadorUsuario.serializar(usuario);
        long offset = distribucion.obtenerOffsetUsuario(indice);
        synchronized (disco) {
            exigirVacio(offset, SerializadorUsuario.TAMANO);
            disco.escribir(offset, registro);
        }
    }

    /** Actualiza un usuario existente conservando su indice y formato binario. */
    public void actualizarUsuario(long indice, Usuario usuario) throws IOException {
        if (usuario == null || usuario.getId() != indice) {
            throw new IllegalArgumentException("El UID no coincide con el registro.");
        }
        byte[] registro = SerializadorUsuario.serializar(usuario);
        long offset = distribucion.obtenerOffsetUsuario(indice);
        synchronized (disco) {
            if (estaVacio(disco.leer(offset, SerializadorUsuario.TAMANO))) {
                throw new IOException("El usuario no existe: UID=" + indice);
            }
            disco.escribir(offset, registro);
        }
    }

    /** Devuelve null si el registro todavia no contiene un usuario. */
    public Usuario leerUsuario(long indice) throws IOException {
        long offset = distribucion.obtenerOffsetUsuario(indice);
        synchronized (disco) {
            byte[] registro = disco.leer(offset, SerializadorUsuario.TAMANO);
            return estaVacio(registro)
                    ? null : SerializadorUsuario.deserializar(registro);
        }
    }

    /** Escribe el encabezado de la region de metadatos. */
    public void guardarEncabezado(EncabezadoMetadatos encabezado) throws IOException {
        byte[] registro = SerializadorEncabezadoMetadatos.serializar(encabezado);
        synchronized (disco) {
            disco.escribir(distribucion.getInicioEncabezado(), registro);
        }
    }

    /**
     * Suma un montaje y guarda su fecha. Usa un candado sobre el encabezado
     * porque varias terminales pueden montar el mismo disco a la vez.
     *
     * @param fechaFormateoRespaldo fecha a usar si el disco no tenia
     *        encabezado (discos formateados antes de existir este registro).
     */
    public EncabezadoMetadatos registrarMontaje(long fechaFormateoRespaldo)
            throws IOException {
        long inicio = distribucion.getInicioEncabezado();
        synchronized (disco) {
            try (FileLock candado = disco.bloquearRegion(
                    inicio, SerializadorEncabezadoMetadatos.TAMANO)) {
                EncabezadoMetadatos actual = leerEncabezado();
                if (actual == null) {
                    actual = EncabezadoMetadatos.nuevo(fechaFormateoRespaldo > 0
                            ? fechaFormateoRespaldo : System.currentTimeMillis());
                }
                EncabezadoMetadatos actualizado =
                        actual.conMontaje(System.currentTimeMillis());
                guardarEncabezado(actualizado);
                return actualizado;
            }
        }
    }

    /** Devuelve null si el disco no tiene un encabezado valido. */
    public EncabezadoMetadatos leerEncabezado() throws IOException {
        synchronized (disco) {
            return SerializadorEncabezadoMetadatos.deserializar(disco.leer(
                    distribucion.getInicioEncabezado(),
                    SerializadorEncabezadoMetadatos.TAMANO));
        }
    }

    public DistribucionMetadatos getDistribucion() {
        return distribucion;
    }

    private void exigirVacio(long offset, int tamano) throws IOException {
        if (!estaVacio(disco.leer(offset, tamano))) {
            throw new IllegalStateException(
                    "El registro ya esta ocupado; no se sobrescribira.");
        }
    }

    private static boolean estaVacio(byte[] registro) {
        for (byte valor : registro) {
            if (valor != 0) {
                return false;
            }
        }
        return true;
    }
}