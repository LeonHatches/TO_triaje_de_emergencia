package interfaz;

import java.util.Locale;
import objetos.Paciente;

final class Iniciales {
    private Iniciales() {}

    static String de(Paciente paciente) {
        return new StringBuilder()
                .appendCodePoint(paciente.getNombre().codePointAt(0))
                .appendCodePoint(paciente.getApellidos().codePointAt(0))
                .toString().toUpperCase(Locale.ROOT);
    }
}
