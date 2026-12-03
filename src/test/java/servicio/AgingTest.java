package servicio;

import excepciones.OperacionInvalidaException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import objetos.PacienteTriaje;
import objetos.Motivo;
import objetos.PacienteTriaje;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class AgingTest {
    private static final Instant INICIO = Instant.parse("2026-12-02T10:00:00.123456789Z");
    @TempDir Path temporal;

    private static final class RelojManual extends Clock {
        private Instant instante;

        RelojManual(Instant instante) { this.instante = instante; }

        void fijar(int minuto, long nanos) {
            instante = INICIO.plusSeconds(minuto * 60L).plusNanos(nanos);
        }

        @Override public Instant instant() { return instante; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return Clock.fixed(instante, zona); }
    }

    private record Sistema(ServicioTriaje triaje, ServicioAtencion atencion, RelojManual reloj) {
        void registrar(int dni, int motivo, int minuto) {
            reloj.fijar(minuto, 0);
            triaje.registrar("Paciente " + dni, "Ficticio", "01/01/1990", "Laboratorio", dni("%08d".formatted(dni)), motivo);
        }

        List<String> orden() {
            return triaje.pendientes().stream().map(e -> e.paciente().getDocumento().numero()).toList();
        }
    }

    private Sistema sistema() {
        var base = new BaseSQLite(temporal.resolve("aging.sqlite"));
        var pacientes = new PacientesSQLite(base);
        var eventos = new EventosTriaje();
        var reloj = new RelojManual(INICIO);
        return new Sistema(new ServicioTriaje(pacientes, new TriajeSQLite(base),
                referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, reloj),
                new ServicioAtencion(new AtencionesSQLite(base), eventos, reloj), reloj);
    }

    @Test
    void elTreapAceptaOtroComparadorSinCambiarElNivelClinicoDeProduccion() {
        var app = sistema();
        app.registrar(1, 401, 0);
        app.registrar(2, 201, 1);
        var pendientes = app.triaje().pendientes();
        var porLlegada = new ColaAtencionTreap(Comparator.comparing(PacienteTriaje::llegada));

        assertEquals(List.of("00000001", "00000002"), porLlegada.ordenar(pendientes).stream()
                .map(e -> e.paciente().getDocumento().numero()).toList());
        assertEquals(List.of("00000002", "00000001"), app.orden());
    }

    @Test
    void calculaPrioridadEnLosLimitesConPrecisionDeNanosegundos() {
        var app = sistema();
        app.registrar(1, 303, 0);
        var episodio = app.triaje().pendientes().getFirst();
        LocalDateTime llegada = episodio.llegada();

        assertEquals(3, PrioridadTriaje.prioridadEfectiva(episodio, llegada.minusMinutes(30)));
        assertEquals(3, PrioridadTriaje.prioridadEfectiva(episodio, llegada.plusMinutes(20).minusNanos(1)));
        assertEquals(2, PrioridadTriaje.prioridadEfectiva(episodio, llegada.plusMinutes(20)));
        assertEquals(2, PrioridadTriaje.prioridadEfectiva(episodio, llegada.plusMinutes(20).plusNanos(1)));
        assertEquals(2, PrioridadTriaje.prioridadEfectiva(episodio, llegada.plusMinutes(40).minusNanos(1)));
        assertEquals(1, PrioridadTriaje.prioridadEfectiva(episodio, llegada.plusMinutes(40)));
        assertEquals(1, PrioridadTriaje.prioridadEfectiva(episodio, llegada.plusMinutes(40).plusNanos(1)));
        assertEquals(1, PrioridadTriaje.prioridadEfectiva(episodio, llegada.plusDays(365)));
    }

    @Test
    void conservaPrecedenciaDelNivelYDesempatesPorLlegadaEId() {
        var app = sistema();
        app.registrar(1, 303, 0);
        app.registrar(2, 301, 5);
        app.registrar(3, 301, 5);
        app.registrar(4, 302, 25);
        app.registrar(5, 205, 39);
        app.registrar(6, 301, 40);

        assertEquals(List.of("00000005", "00000001", "00000002", "00000003", "00000006", "00000004"), app.orden());
        assertEquals(List.of(5, 3, 1, 1, 1, 2),
                app.triaje().pendientes().stream().map(PacienteTriaje::prioridad).toList());
    }

    @Test
    void sqliteRevalidaElCambioAlLimiteYAsignaDosVisitasSinModificarPrioridades() {
        var app = sistema();
        app.registrar(1, 302, 0);
        app.registrar(2, 301, 1);
        app.reloj().fijar(20, -1);
        var antes = app.triaje().pendientes();
        long idReciente = antes.getFirst().id();
        long idAntiguo = antes.getLast().id();
        assertEquals("00000002", antes.getFirst().paciente().getDocumento().numero());
        assertThrows(OperacionInvalidaException.class, () -> app.atencion().asignar(1, idAntiguo));

        app.reloj().fijar(20, 0);
        assertEquals(idAntiguo, app.triaje().pendientes().getFirst().id());
        assertThrows(OperacionInvalidaException.class, () -> app.atencion().asignar(1, idReciente));
        assertTrue(app.atencion().puestos().stream().noneMatch(puesto -> puesto.ocupado()));

        var primera = app.atencion().asignar(1, idAntiguo);
        app.reloj().fijar(20, 1);
        var segunda = app.atencion().asignar(2, idReciente);
        assertEquals(2, primera.episodio().prioridad());
        assertEquals(3, primera.episodio().triaje());
        assertEquals(1, segunda.episodio().prioridad());
        assertTrue(app.triaje().pendientes().isEmpty());
        assertTrue(app.triaje().reevaluaciones(dni("00000001")).isEmpty());

        app.atencion().finalizar(primera, "Caso ficticio", "Indicaciones de prueba");
        assertFalse(app.atencion().puestos().getFirst().ocupado());
        assertTrue(app.atencion().puestos().getLast().ocupado());
        var baseReabierta = new BaseSQLite(temporal.resolve("aging.sqlite"));
        var historial = new AtencionesSQLite(baseReabierta).historial(dni("00000001"));
        assertEquals(2, historial.getFirst().episodio().prioridad());
        assertEquals(idReciente, new AtencionesSQLite(baseReabierta).puestos().getLast().episodio().id());
    }

    @Test
    void avanzaTrasTresLlegadasSucesivasDeMayorPrioridadInterna() {
        var app = sistema();
        app.atencion().configurarPuestos(1);
        app.registrar(1, 303, 0);
        var atendidos = new ArrayList<String>();
        for (int i = 1; i <= 4; i++) {
            app.registrar(i + 1, 301, i * 10);
            var siguiente = app.triaje().pendientes().getFirst();
            var asignacion = app.atencion().asignar(1, siguiente.id());
            atendidos.add(asignacion.episodio().paciente().getDocumento().numero());
            app.atencion().finalizar(asignacion, "Caso ficticio", "Indicaciones de prueba");
        }
        assertEquals(List.of("00000002", "00000003", "00000004", "00000001"), atendidos);
        assertEquals(List.of("00000005"), app.orden());
    }

    @Test
    void elSimuladorAplicaElLimiteDeCuarentaMinutosConElRelojVirtual() {
        var motor = new ServicioSimulacion(List.of(
                new Motivo(301, "Prioridad uno", 3, 1), new Motivo(303, "Prioridad tres", 3, 3)));
        var configuracion = new ServicioSimulacion.Configuracion(
                9, 1, 2, 10, 10, 10, 40, 5, ServicioSimulacion.Escenario.MASIVA);
        var resultados = motor.comparar(configuracion);
        assertEquals(resultados, motor.comparar(configuracion));
        assertEquals(4, resultados.a().atendidos());
        assertEquals(1, resultados.a().enAtencion());
        assertEquals(4, resultados.a().pendientes());
        assertEquals(40, resultados.a().esperaMaxima());
        assertEquals(20, resultados.a().esperaMedia(), 0.0001);
    }
}
