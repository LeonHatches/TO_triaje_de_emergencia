package objetos;

import excepciones.OperacionInvalidaException;

public final class Validacion {
    private Validacion() {
    }

    public static String texto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new OperacionInvalidaException("Completa el campo «" + campo + "».");
        }
        return valor.strip();
    }

    public static String dni(String valor) {
        String dni = valor == null ? "" : valor.strip();
        if (!dni.matches("[0-9]{8}")) {
            throw new OperacionInvalidaException("El DNI debe tener ocho dígitos.");
        }
        return dni;
    }

    public static int edad(String valor) {
        try {
            return edad(Integer.parseInt(texto(valor, "Edad")));
        } catch (NumberFormatException ex) {
            throw new OperacionInvalidaException("La edad debe ser un número entero.");
        }
    }

    static int edad(int años) {
        if (años < 0 || años > 130) {
            throw new OperacionInvalidaException("La edad debe estar entre 0 y 130 años.");
        }
        return años;
    }

    public static <T> T requerido(T dato, String mensaje) {
        if (dato == null) {
            throw new OperacionInvalidaException(mensaje);
        }
        return dato;
    }
}
