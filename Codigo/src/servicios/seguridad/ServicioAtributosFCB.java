package servicios.seguridad;

import almacenamiento.DiscoVirtual;
import almacenamiento.GestorFCB;
import java.io.IOException;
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