package servicios.seguridad;

import modelo.archivos.FCB;
import modelo.seguridad.Usuario;

/**
 * Estado independiente de una terminal sobre un volumen montado.
 *
 * Paso inicial de seguridad: la identidad root proviene del montaje.
 * Todavia NO autentica contrasenas ni autoriza operaciones.
 */
public final class SesionSistemaArchivos {

    private Usuario usuarioActual;
    private int directorioActual;

    public SesionSistemaArchivos(Usuario usuarioInicial) {
        if (usuarioInicial == null) {
            throw new IllegalArgumentException("El usuario inicial es obligatorio.");
        }
        this.usuarioActual = usuarioInicial;
        this.directorioActual = FCB.ID_RAIZ;
    }

    public Usuario getUsuarioActual() {
        return usuarioActual;
    }

    /** Cambia la identidad despues de la autenticacion en el servicio. */
    public void cambiarUsuario(Usuario usuario, int directorioHome) {
        if (usuario == null || directorioHome < 0) {
            throw new IllegalArgumentException("Sesion o HOME invalido.");
        }
        this.usuarioActual = usuario;
        this.directorioActual = directorioHome;
    }

    public int getDirectorioActual() {
        return directorioActual;
    }

    public void cambiarDirectorio(int idFCB) {
        if (idFCB < 0) {
            throw new IllegalArgumentException("ID de directorio invalido.");
        }
        this.directorioActual = idFCB;
    }
}
