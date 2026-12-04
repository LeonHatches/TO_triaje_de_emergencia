package objetos;

import excepciones.OperacionInvalidaException;
import java.time.LocalDateTime;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public record Registro(PacienteTriaje episodio, LocalDateTime inicio, LocalDateTime fin,
                       List<Diagnostico> diagnosticos, String receta) {
    /** Compatibilidad con las llamadas de una sola afección de las versiones anteriores. */
    public Registro(PacienteTriaje episodio, LocalDateTime inicio, LocalDateTime fin, String enfermedad, String receta) {
        this(episodio, inicio, fin, List.of(new Diagnostico(enfermedad)), receta);
    }

    public Registro {
        Validacion.requerido(episodio, "Selecciona un episodio para registrar la atención.");
        Validacion.requerido(inicio, "La atención requiere una fecha de inicio.");
        Validacion.requerido(fin, "La atención requiere una fecha de finalización.");
        if (inicio.isBefore(episodio.llegada()) || fin.isBefore(inicio)) {
            throw new OperacionInvalidaException("Las fechas de la atención deben respetar el orden de llegada, inicio y fin.");
        }
        diagnosticos = validarDiagnosticos(diagnosticos);
        receta = Validacion.texto(receta, "Receta");
    }

    public static List<Diagnostico> validarDiagnosticos(List<Diagnostico> diagnosticos) {
        Validacion.requerido(diagnosticos, "Indica los diagnósticos de la atención.");
        if (diagnosticos.isEmpty()) {
            throw new OperacionInvalidaException("Agrega al menos un diagnóstico.");
        }
        var claves = new HashSet<String>();
        for (Diagnostico diagnostico : diagnosticos) {
            Validacion.requerido(diagnostico, "La atención no puede contener diagnósticos nulos.");
            String clave = Normalizer.normalize(diagnostico.descripcion(), Normalizer.Form.NFKC)
                    .replaceAll("(?U)\\s+", " ").strip().toLowerCase(Locale.ROOT);
            if (!claves.add(clave)) {
                throw new OperacionInvalidaException("Este diagnóstico ya está en la lista.");
            }
        }
        return List.copyOf(diagnosticos);
    }

    /** Texto derivado para compatibilidad; la colección es la única fuente de diagnósticos. */
    public String enfermedad() {
        return diagnosticos.stream().map(Diagnostico::descripcion).collect(Collectors.joining("; "));
    }
}
