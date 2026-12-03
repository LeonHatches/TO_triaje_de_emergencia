package objetos;

import excepciones.OperacionInvalidaException;
import java.time.LocalDate;
import java.time.Period;
import java.util.Locale;
import java.util.OptionalInt;

public final class Paciente implements Comparable<Paciente> {
    public enum TipoDocumento {
        DNI("DNI", "[0-9]{8}", "8 dígitos", 8),
        CARNET_EXTRANJERIA("Carné de extranjería", "[0-9]{9}", "9 dígitos", 9),
        PASAPORTE("Pasaporte", "[A-Za-z0-9]{3,20}", "3 a 20 caracteres alfanuméricos", 20);

        private final String etiqueta;
        private final String patron;
        private final String formato;
        private final int maximo;

        TipoDocumento(String etiqueta, String patron, String formato, int maximo) {
            this.etiqueta = etiqueta;
            this.patron = patron;
            this.formato = formato;
            this.maximo = maximo;
        }

        public String formato() { return formato; }

        public int maximo() { return maximo; }

        @Override
        public String toString() { return etiqueta; }
    }

    public record Documento(TipoDocumento tipo, String numero) implements Comparable<Documento> {
        public Documento {
            tipo = Validacion.requerido(tipo, "Selecciona el tipo de documento.");
            numero = Validacion.texto(numero, "Número de documento");
            if (!numero.matches(tipo.patron)) {
                throw new OperacionInvalidaException(tipo + ": ingresa " + tipo.formato() + ".");
            }
            numero = numero.toUpperCase(Locale.ROOT);
        }

        public static Documento dni(String numero) {
            return new Documento(TipoDocumento.DNI, numero);
        }

        @Override
        public int compareTo(Documento otro) {
            int ordenTipo = tipo.compareTo(otro.tipo);
            return ordenTipo != 0 ? ordenTipo : numero.compareTo(otro.numero);
        }

        @Override
        public String toString() {
            return tipo + " " + numero;
        }
    }

    private final String nombre;
    private final String apellidos;
    private final LocalDate fechaNacimiento;
    private final String domicilio;
    private final Documento documento;

    public Paciente(String nombre, String apellidos, LocalDate fechaNacimiento, String domicilio, Documento documento) {
        this.nombre = Validacion.texto(nombre, "Nombre");
        this.apellidos = Validacion.texto(apellidos, "Apellidos");
        this.fechaNacimiento = fechaNacimiento;
        this.domicilio = Validacion.texto(domicilio, "Domicilio");
        this.documento = Validacion.requerido(documento, "Indica el documento del paciente.");
    }

    public String getNombre() { return nombre; }

    public String getApellidos() { return apellidos; }

    public LocalDate getFechaNacimiento() { return fechaNacimiento; }

    public OptionalInt edadEn(LocalDate fecha) {
        return fechaNacimiento == null || fechaNacimiento.isAfter(fecha)
                ? OptionalInt.empty() : OptionalInt.of(Period.between(fechaNacimiento, fecha).getYears());
    }

    public String getDomicilio() { return domicilio; }

    public Documento getDocumento() { return documento; }

    @Override
    public int compareTo(Paciente otro) { return documento.compareTo(otro.documento); }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof Paciente paciente && documento.equals(paciente.documento);
    }

    @Override
    public int hashCode() { return documento.hashCode(); }
}
