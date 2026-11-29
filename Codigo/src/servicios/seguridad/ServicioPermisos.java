package servicios.seguridad;

import almacenamiento.GestorFCB;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import modelo.archivos.FCB;
import modelo.seguridad.Usuario;
import servicios.archivos.ServicioDirectorios;

/** Autoriza acciones segun propietario, grupo y otros (rwx del FCB). */
public final class ServicioPermisos {
    public static final int LEER = 4;
    public static final int ESCRIBIR = 2;
    public static final int EJECUTAR = 1;

    private final GestorFCB gestor;
    private final ServicioDirectorios directorios;

    public ServicioPermisos(GestorFCB gestor, ServicioDirectorios directorios) {
        if (gestor == null || directorios == null) {
            throw new IllegalArgumentException("Faltan dependencias de permisos.");
        }
        this.gestor = gestor;
        this.directorios = directorios;
    }

    public void exigir(FCB entrada, Usuario usuario, int acciones) throws IOException {
        if (entrada == null || usuario == null) {
            throw new IOException("No hay entrada o usuario valido.");
        }
        if (usuario.esAdministrador()) return;
        int permisos = entrada.getPermisos();
        int bits = usuario.getId() == entrada.getIdPropietario()
                ? (permisos >> 6) & 7
                : usuario.getIdGrupoPrincipal() == entrada.getIdGrupo()
                    ? (permisos >> 3) & 7 : permisos & 7;
        if ((bits & acciones) != acciones) {
            throw new IOException("Permiso denegado: " + entrada.getNombre());
        }
    }

    /** Verifica x en todos los padres hasta raiz, sin exigir x al archivo final. */
    public void exigirRecorrido(FCB entrada, Usuario usuario) throws IOException {
        if (entrada == null) throw new IOException("Ruta inexistente.");
        Set<Integer> visitados = new HashSet<>();
        FCB actual = entrada;
        while (!actual.esRaiz()) {
            if (!visitados.add(actual.getId())) {
                throw new IOException("Ciclo en jerarquia de directorios.");
            }
            actual = gestor.leerFCB(actual.getIdPadre());
            if (actual == null || !actual.esDirectorio()) {
                throw new IOException("Jerarquia de directorios invalida.");
            }
            exigir(actual, usuario, EJECUTAR);
        }
    }

    /** Permite enumerar los nombres de entradas de un directorio. */
    public void exigirListado(FCB directorio, Usuario usuario) throws IOException {
        exigirRecorrido(directorio, usuario);
        exigir(directorio, usuario, LEER | EJECUTAR);
    }

    /** Creacion, borrado y renombrado requieren wx en su directorio padre. */
    public void exigirModificarDirectorio(FCB padre, Usuario usuario) throws IOException {
        exigirRecorrido(padre, usuario);
        exigir(padre, usuario, ESCRIBIR | EJECUTAR);
    }

    /** Valida TODO el subarbol antes de ejecutar un rm recursivo. */
    public void exigirBorradoRecursivo(FCB objetivo, Usuario usuario) throws IOException {
        exigirBorradoRecursivo(objetivo, usuario, new HashSet<>());
    }

    private void exigirBorradoRecursivo(FCB entrada, Usuario usuario,
            Set<Integer> visitados) throws IOException {
        if (!visitados.add(entrada.getId())) {
            throw new IOException("Ciclo detectado en eliminacion.");
        }
        FCB padre = gestor.leerFCB(entrada.getIdPadre());
        if (padre == null) throw new IOException("Falta directorio padre.");
        exigirModificarDirectorio(padre, usuario);
        if (entrada.esDirectorio()) {
            exigirListado(entrada, usuario);
            for (FCB hijo : directorios.listarHijos(entrada.getId())) {
                exigirBorradoRecursivo(hijo, usuario, visitados);
            }
        }
    }

    public void exigirListadoRecursivo(FCB entrada, Usuario usuario) throws IOException {
        exigirListadoRecursivo(entrada, usuario, new HashSet<>());
    }

    private void exigirListadoRecursivo(FCB entrada, Usuario usuario,
            Set<Integer> visitados) throws IOException {
        if (!visitados.add(entrada.getId())) {
            throw new IOException("Ciclo en listado recursivo.");
        }
        exigirListado(entrada, usuario);
        for (FCB hijo : directorios.listarHijos(entrada.getId())) {
            if (hijo.esDirectorio()) {
                exigirListadoRecursivo(hijo, usuario, visitados);
            }
        }
    }
}
