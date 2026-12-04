package objetos;

import excepciones.OperacionInvalidaException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class DiagnosticoTest {
    private static final LocalDateTime LLEGADA = LocalDateTime.of(2026, 12, 4, 10, 0);

    private PacienteTriaje episodio() {
        var paciente = new Paciente("Paciente", "Ficticio", LocalDate.of(1990, 1, 1), "Laboratorio", dni("00000001"));
        return new PacienteTriaje(1, paciente, new Motivo(301, "Motivo de llegada", 3, 1), 3, 1,
                LLEGADA, PacienteTriaje.Estado.EN_ATENCION);
    }

    private Registro registro(List<Diagnostico> diagnosticos) {
        return new Registro(episodio(), LLEGADA.plusMinutes(1), LLEGADA.plusMinutes(5), diagnosticos, "Indicaciones");
    }

    @Test
    void aceptaUnDiagnosticoYConservaLaCompatibilidadSinUnaSegundaFuenteDeDatos() {
        var diagnostico = new Diagnostico("  Contusión de rodilla  ");
        assertEquals("Contusión de rodilla", diagnostico.descripcion());
        assertEquals(diagnostico.descripcion(), diagnostico.toString());
        var registro = new Registro(episodio(), LLEGADA.plusMinutes(1), LLEGADA.plusMinutes(5),
                "Contusión de rodilla", "Indicaciones");
        assertEquals(List.of(diagnostico), registro.diagnosticos());
        assertEquals("Contusión de rodilla", registro.enfermedad());
    }

    @Test
    void copiaLaColeccionConservaOrdenYRechazaSuModificacion() {
        var originales = new ArrayList<>(List.of(new Diagnostico("Contusión de rodilla"),
                new Diagnostico("Herida superficial"), new Diagnostico("Dolor lumbar")));
        var registro = registro(originales);
        originales.clear();
        assertEquals(List.of("Contusión de rodilla", "Herida superficial", "Dolor lumbar"),
                registro.diagnosticos().stream().map(Diagnostico::descripcion).toList());
        assertThrows(UnsupportedOperationException.class, () -> registro.diagnosticos().clear());
        assertThrows(UnsupportedOperationException.class, () -> registro.diagnosticos().add(new Diagnostico("Otro")));
        assertEquals("Motivo de llegada", registro.episodio().motivo().descripcion());
        assertEquals("Indicaciones", registro.receta());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\n\t", "\u00a0"})
    void rechazaDescripcionesAusentesOVacias(String descripcion) {
        assertThrows(OperacionInvalidaException.class, () -> new Diagnostico(descripcion));
    }

    @Test
    void rechazaColeccionesNulasVaciasOConElementosNulos() {
        assertThrows(OperacionInvalidaException.class, () -> registro(null));
        assertThrows(OperacionInvalidaException.class, () -> registro(List.of()));
        assertThrows(OperacionInvalidaException.class,
                () -> registro(Arrays.asList(new Diagnostico("Herida superficial"), null)));
    }

    static Stream<Arguments> equivalentes() {
        return Stream.of(Arguments.of("Diabetes tipo 2", "  DIABETES   TIPO 2  "),
                Arguments.of("Contusión de rodilla", "Contusio\u0301n de rodilla"),
                Arguments.of("Dolor lumbar", "dolor\u00a0lumbar"));
    }

    @ParameterizedTest
    @MethodSource("equivalentes")
    void rechazaDuplicadosEquivalentesSinCambiarElTextoMostrado(String primero, String segundo) {
        var a = new Diagnostico(primero);
        var b = new Diagnostico(segundo);
        assertThrows(OperacionInvalidaException.class, () -> registro(List.of(a, b)));
        assertEquals(primero, a.descripcion());
    }

    @Test
    void mantieneLasValidacionesDeFechasYReceta() {
        var diagnosticos = List.of(new Diagnostico("Contusión de rodilla"));
        assertThrows(OperacionInvalidaException.class,
                () -> new Registro(episodio(), LLEGADA.minusMinutes(1), LLEGADA.plusMinutes(1), diagnosticos, "Receta"));
        assertThrows(OperacionInvalidaException.class,
                () -> new Registro(episodio(), LLEGADA.plusMinutes(2), LLEGADA.plusMinutes(1), diagnosticos, "Receta"));
        assertThrows(OperacionInvalidaException.class,
                () -> new Registro(episodio(), LLEGADA, LLEGADA.plusMinutes(1), diagnosticos, " "));
    }
}
