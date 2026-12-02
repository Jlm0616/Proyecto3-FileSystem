package servicios.seguridad;

import almacenamiento.DiscoVirtual;
import almacenamiento.GestorFCB;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import modelo.archivos.FCB;
import modelo.seguridad.Grupo;
import modelo.seguridad.Usuario;

/** Cambia propietario, grupo y modo rwx de un FCB ya existente. */
public final class ServicioAtributosFCB {

    private final DiscoVirtual disco;
    private final GestorFCB gestorFCB;
    private final ServicioUsuariosGrupos usuariosGrupos;

    public ServicioAtributosFCB(DiscoVirtual disco, GestorFCB gestorFCB,
            ServicioUsuariosGrupos usuariosGrupos) {
        if (disco == null || gestorFCB == null || usuariosGrupos == null) {
            throw new IllegalArgumentException("Faltan dependencias de atributos FCB.");
        }
        this.disco = disco;
        this.gestorFCB = gestorFCB;
        this.usuariosGrupos = usuariosGrupos;
    }

    /**
     * Modo octal de dos o tres digitos (4 = leer, 2 = escribir, 1 = ejecutar):
     *  - Dos digitos, como pide el enunciado: dueno y grupo (ej. 75).
     *    Los permisos de "otros" quedan en 0.
     *  - Tres digitos: dueno, grupo y otros (ej. 640, 755).
     */
    public FCB chmod(int idFCB, String modo, Usuario actor) throws IOException {
        if (modo == null || !modo.matches("[0-7]{2,3}")) {
            throw new IllegalArgumentException("Modo invalido. Use dos digitos entre 0 y 7 "
                    + "para dueno y grupo (ejemplo: 75) o tres para incluir otros (ejemplo: 640).");
        }
        int permisos = modo.length() == 2
                ? Integer.parseInt(modo + "0", 8)
                : Integer.parseInt(modo, 8);
        synchronized (disco) {
            FCB actual = obtenerExistente(idFCB);
            exigirPropietarioORoot(actual, actor);
            FCB actualizado = copiar(actual, actual.getIdPropietario(),
                    actual.getIdGrupo(), permisos);
            gestorFCB.actualizarFCB(idFCB, actualizado);
            return actualizado;
        }
    }

    /** Solamente root puede transferir la propiedad. */
    public FCB chown(int idFCB, String nombreNuevoPropietario,
            Usuario actor) throws IOException {
        if (actor == null || !actor.esAdministrador()) {
            throw new IOException("Solo root puede cambiar el propietario.");
        }
        synchronized (disco) {
            FCB actual = obtenerExistente(idFCB);
            Usuario nuevo = usuariosGrupos.buscarUsuario(nombreNuevoPropietario);
            if (nuevo == null) {
                throw new IOException("No existe el usuario: " + nombreNuevoPropietario);
            }
            FCB actualizado = copiar(actual, nuevo.getId(),
                    actual.getIdGrupo(), actual.getPermisos());
            gestorFCB.actualizarFCB(idFCB, actualizado);
            return actualizado;
        }
    }

    /** Root puede asignar cualquier grupo; propietario solo su grupo principal. */
    public FCB chgrp(int idFCB, String nombreNuevoGrupo,
            Usuario actor) throws IOException {
        synchronized (disco) {
            FCB actual = obtenerExistente(idFCB);
            exigirPropietarioORoot(actual, actor);
            Grupo grupo = usuariosGrupos.buscarGrupo(nombreNuevoGrupo);
            if (grupo == null) {
                throw new IOException("No existe el grupo: " + nombreNuevoGrupo);
            }
            if (!actor.esAdministrador()
                    && grupo.getId() != actor.getIdGrupoPrincipal()) {
                throw new IOException("Solo puede asignar su grupo principal.");
            }
            FCB actualizado = copiar(actual, actual.getIdPropietario(),
                    grupo.getId(), actual.getPermisos());
            gestorFCB.actualizarFCB(idFCB, actualizado);
            return actualizado;
        }
    }

    /**
     * chown -R: cambia el propietario del FCB y de todo su subarbol.
     * Recorre en preorden (el directorio y luego sus hijos) y devuelve
     * cuantas entradas se actualizaron.
     */
    public int chownRecursivo(int idFCB, String nombreNuevoPropietario,
            Usuario actor) throws IOException {
        synchronized (disco) {
            int total = 0;
            for (FCB entrada : reunirSubarbol(idFCB)) {
                chown(entrada.getId(), nombreNuevoPropietario, actor);
                total++;
            }
            return total;
        }
    }

    /**
     * chgrp -R: cambia el grupo del FCB y de todo su subarbol.
     * Primero valida TODAS las entradas (propietario o root, grupo
     * existente y permitido) y solo entonces escribe, para no dejar
     * el arbol cambiado a medias si alguna entrada no es del usuario.
     */
    public int chgrpRecursivo(int idFCB, String nombreNuevoGrupo,
            Usuario actor) throws IOException {
        synchronized (disco) {
            List<FCB> subarbol = reunirSubarbol(idFCB);
            for (FCB entrada : subarbol) {
                try {
                    exigirPropietarioORoot(entrada, actor);
                } catch (IOException e) {
                    throw new IOException(e.getMessage() + " (" + entrada.getNombre()
                            + "); no se modifico ninguna entrada.");
                }
            }
            for (FCB entrada : subarbol) {
                chgrp(entrada.getId(), nombreNuevoGrupo, actor);
            }
            return subarbol.size();
        }
    }

    /** Entradas del subarbol en preorden, sin repetir (protege de ciclos). */
    private List<FCB> reunirSubarbol(int idFCB) throws IOException {
        List<FCB> resultado = new ArrayList<>();
        Set<Integer> visitados = new HashSet<>();
        Deque<FCB> pendientes = new ArrayDeque<>();
        pendientes.push(obtenerExistente(idFCB));
        while (!pendientes.isEmpty()) {
            FCB actual = pendientes.pop();
            if (!visitados.add(actual.getId())) {
                throw new IOException("Ciclo de directorios detectado.");
            }
            resultado.add(actual);
            if (actual.esDirectorio()) {
                List<FCB> hijos = hijosDe(actual.getId());
                for (int i = hijos.size() - 1; i >= 0; i--) {
                    pendientes.push(hijos.get(i));
                }
            }
        }
        return resultado;
    }

    /** Hijos directos de un directorio recorriendo la tabla de FCB. */
    private List<FCB> hijosDe(int idDirectorio) throws IOException {
        List<FCB> hijos = new ArrayList<>();
        long total = gestorFCB.getDistribucion().getCantidadFCB();
        for (long i = 0; i < total; i++) {
            FCB fcb = gestorFCB.leerFCB(i);
            if (fcb != null && fcb.getId() != idDirectorio
                    && fcb.getIdPadre() == idDirectorio) {
                hijos.add(fcb);
            }
        }
        return hijos;
    }

    private FCB obtenerExistente(int idFCB) throws IOException {
        FCB actual = gestorFCB.leerFCB(idFCB);
        if (actual == null) {
            throw new IOException("No existe el FCB: " + idFCB);
        }
        return actual;
    }

    private static void exigirPropietarioORoot(FCB actual,
            Usuario actor) throws IOException {
        if (actor == null || (!actor.esAdministrador()
                && actor.getId() != actual.getIdPropietario())) {
            throw new IOException("Solo el propietario o root puede modificar este atributo.");
        }
    }

    /** Conserva todos los campos salvo los tres atributos de seguridad. */
    private static FCB copiar(FCB original, int propietario, int grupo, int permisos) {
        return new FCB(
                original.getId(), original.getIdPadre(), original.getNombre(),
                original.getTipo(), propietario, grupo, permisos,
                original.getTamanoBytes(), original.getBloqueInicial(),
                original.getCantidadBloques(), original.getFechaCreacion(),
                original.getFechaModificacion(), original.getFechaAcceso(),
                original.getCantidadEnlaces());
    }
}