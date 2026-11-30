package almacenamiento;

import almacenamiento.serializacion.SerializadorArchivoAbierto;
import java.io.IOException;
import java.nio.channels.FileLock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import modelo.archivos.EntradaArchivoAbierto;
import modelo.disco.DistribucionMetadatos;

/**
 * Tabla de archivos abiertos del sistema (system-wide open-file table).
 *
 * Vive en una region fija al final de los metadatos del disco, por lo
 * que todas las terminales que montan el mismo .fs ven la misma tabla.
 * Cada modificacion se hace con un candado exclusivo (FileLock) sobre
 * esa region, siguiendo la disciplina de acceso simultaneo del libro:
 *
 *  - Varios lectores pueden tener abierto el mismo archivo.
 *  - Un escritor necesita acceso exclusivo (lectores/escritores).
 *
 * El descriptor de cada apertura es el indice de su entrada.
 */
public final class TablaArchivosAbiertos {

    private final DiscoVirtual disco;
    private final DistribucionMetadatos distribucion;
    private final long pidProceso;

    public TablaArchivosAbiertos(DiscoVirtual disco) {
        if (disco == null) {
            throw new IllegalArgumentException("El disco no puede ser nulo.");
        }
        this.disco = disco;
        this.distribucion = new DistribucionMetadatos(disco.getSuperbloque());
        this.pidProceso = ProcessHandle.current().pid();

        if (distribucion.getCantidadArchivosAbiertos() < 1) {
            throw new IllegalArgumentException(
                    "El disco no tiene tabla de archivos abiertos.");
        }
    }

    /** Operacion que se ejecuta con la tabla completa bloqueada. */
    @FunctionalInterface
    private interface OperacionTabla<T> {
        T ejecutar(EntradaArchivoAbierto[] entradas) throws IOException;
    }

    /**
     * Registra una apertura y devuelve la entrada creada (su descriptor).
     *
     * @throws IOException si hay conflicto de lectura/escritura
     *                     o si la tabla esta llena.
     */
    public EntradaArchivoAbierto abrir(int idFCB, int idUsuario,
            char modo, int idSesion) throws IOException {

        return conCandado(entradas -> {
            int libre = -1;
            for (int i = 0; i < entradas.length; i++) {
                EntradaArchivoAbierto e = entradas[i];
                if (e == null) {
                    if (libre < 0) {
                        libre = i;
                    }
                    continue;
                }
                if (e.getIdFCB() != idFCB) {
                    continue;
                }
                if (e.esEscritura()) {
                    throw new IOException("El archivo esta abierto para escritura "
                            + "en otra terminal (fd=" + e.getDescriptor() + ").");
                }
                if (modo == EntradaArchivoAbierto.MODO_ESCRITURA) {
                    throw new IOException("El archivo esta abierto en otra terminal "
                            + "(fd=" + e.getDescriptor()
                            + "); no se puede abrir para escritura.");
                }
            }

            if (libre < 0) {
                throw new IOException("La tabla de archivos abiertos esta llena ("
                        + entradas.length + " entradas).");
            }

            EntradaArchivoAbierto nueva = new EntradaArchivoAbierto(
                    libre, idFCB, idUsuario, modo, idSesion,
                    pidProceso, System.currentTimeMillis());
            escribirRegistro(libre, SerializadorArchivoAbierto.serializar(nueva));
            return nueva;
        });
    }

    /**
     * Cierra un descriptor. Solo la sesion que lo abrio puede cerrarlo.
     */
    public void cerrar(int descriptor, int idSesion) throws IOException {
        conCandado(entradas -> {
            if (descriptor < 0 || descriptor >= entradas.length) {
                throw new IOException("Descriptor invalido: " + descriptor);
            }
            EntradaArchivoAbierto e = entradas[descriptor];
            if (e == null) {
                return null; // Ya estaba cerrado.
            }
            if (e.getIdSesion() != idSesion || e.getPidProceso() != pidProceso) {
                throw new IOException("El descriptor " + descriptor
                        + " pertenece a otra terminal.");
            }
            escribirRegistro(descriptor, SerializadorArchivoAbierto.registroLibre());
            return null;
        });
    }

    /** Cierra todos los archivos de una terminal (al salir o desmontar). */
    public int cerrarSesion(int idSesion) throws IOException {
        return conCandado(entradas -> {
            int cerrados = 0;
            for (EntradaArchivoAbierto e : entradas) {
                if (e != null && e.getIdSesion() == idSesion
                        && e.getPidProceso() == pidProceso) {
                    escribirRegistro(e.getDescriptor(),
                            SerializadorArchivoAbierto.registroLibre());
                    cerrados++;
                }
            }
            return cerrados;
        });
    }

    /**
     * Libera entradas de terminales cuyo proceso ya no existe
     * (por ejemplo, una terminal que se cerro sin usar exit).
     */
    public int limpiarHuerfanas() throws IOException {
        return conCandado(entradas -> {
            int limpiadas = 0;
            for (EntradaArchivoAbierto e : entradas) {
                if (e == null) {
                    continue;
                }
                boolean vivo = e.getPidProceso() == pidProceso
                        || ProcessHandle.of(e.getPidProceso())
                                .map(ProcessHandle::isAlive)
                                .orElse(false);
                if (!vivo) {
                    escribirRegistro(e.getDescriptor(),
                            SerializadorArchivoAbierto.registroLibre());
                    limpiadas++;
                }
            }
            return limpiadas;
        });
    }

    /** Entradas en uso, ordenadas por descriptor. */
    public List<EntradaArchivoAbierto> listar() throws IOException {
        return conCandado(entradas -> {
            List<EntradaArchivoAbierto> resultado = new ArrayList<>();
            for (EntradaArchivoAbierto e : entradas) {
                if (e != null) {
                    resultado.add(e);
                }
            }
            return Collections.unmodifiableList(resultado);
        });
    }

    /** Total de archivos abiertos en todo el sistema. */
    public int contar() throws IOException {
        return listar().size();
    }

    /** Aperturas activas de un FCB concreto. */
    public List<EntradaArchivoAbierto> buscarPorFCB(int idFCB) throws IOException {
        List<EntradaArchivoAbierto> resultado = new ArrayList<>();
        for (EntradaArchivoAbierto e : listar()) {
            if (e.getIdFCB() == idFCB) {
                resultado.add(e);
            }
        }
        return resultado;
    }

    /** Indica si el FCB esta abierto por alguna terminal. */
    public boolean estaAbierto(int idFCB) throws IOException {
        return !buscarPorFCB(idFCB).isEmpty();
    }

    public long getCapacidad() {
        return distribucion.getCantidadArchivosAbiertos();
    }

    public long getInicioTabla() {
        return distribucion.getInicioArchivosAbiertos();
    }

    public long getPidProceso() {
        return pidProceso;
    }

    // =====================================================
    // Acceso fisico
    // =====================================================

    private <T> T conCandado(OperacionTabla<T> operacion) throws IOException {
        long inicio = distribucion.getInicioArchivosAbiertos();
        long tamano = distribucion.getTamanoTablaArchivosAbiertos();

        synchronized (disco) {
            try (FileLock candado = disco.bloquearRegion(inicio, tamano)) {
                return operacion.ejecutar(leerTodas(inicio, (int) tamano));
            }
        }
    }

    private EntradaArchivoAbierto[] leerTodas(long inicio, int tamano)
            throws IOException {

        byte[] region = disco.leer(inicio, tamano);
        int cantidad = (int) distribucion.getCantidadArchivosAbiertos();
        int tamanoRegistro = SerializadorArchivoAbierto.TAMANO;
        EntradaArchivoAbierto[] entradas = new EntradaArchivoAbierto[cantidad];

        for (int i = 0; i < cantidad; i++) {
            byte[] registro = new byte[tamanoRegistro];
            System.arraycopy(region, i * tamanoRegistro, registro, 0, tamanoRegistro);
            entradas[i] = SerializadorArchivoAbierto.deserializar(i, registro);
        }
        return entradas;
    }

    private void escribirRegistro(int descriptor, byte[] registro)
            throws IOException {
        disco.escribir(distribucion.obtenerOffsetArchivoAbierto(descriptor), registro);
    }
}
