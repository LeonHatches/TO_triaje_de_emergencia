package servicio;

import excepciones.OperacionInvalidaException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import objetos.Motivo;
import objetos.PacienteTriaje;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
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
            triaje.registrar("Paciente " + dni, "Ficticio", "30", "Laboratorio", "%08d".formatted(dni), motivo);
        }

        List<String> orden() {
            return triaje.pendientes().stream().map(e -> e.paciente().getDni()).toList();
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
}
