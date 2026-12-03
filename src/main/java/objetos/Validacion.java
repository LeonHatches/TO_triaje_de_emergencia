package objetos;

import excepciones.OperacionInvalidaException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public final class Validacion {
    private static final DateTimeFormatter NACIMIENTO =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private Validacion() {
    }

    public static String texto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new OperacionInvalidaException("Completa el campo «" + campo + "».");
        }
        return valor.strip();
    }

    public static LocalDate nacimiento(String valor, LocalDate hoy) {
        LocalDate fecha;
        try {
            fecha = LocalDate.parse(texto(valor, "Fecha de nacimiento"), NACIMIENTO);
        } catch (DateTimeParseException ex) {
            throw new OperacionInvalidaException("Usa una fecha válida con formato dd/mm/aaaa.");
        }
        if (fecha.getYear() < 1 || fecha.isAfter(hoy)) {
            throw new OperacionInvalidaException("La fecha de nacimiento debe ser válida y no puede ser futura.");
        }
        return fecha;
    }

    public static String mostrarNacimiento(LocalDate fecha) {
        return fecha == null ? "" : NACIMIENTO.format(fecha);
    }

    public static <T> T requerido(T dato, String mensaje) {
        if (dato == null) {
            throw new OperacionInvalidaException(mensaje);
        }
        return dato;
    }
}
