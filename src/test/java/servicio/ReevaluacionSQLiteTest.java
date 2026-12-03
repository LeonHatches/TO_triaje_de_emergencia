package servicio;

import excepciones.OperacionInvalidaException;
import excepciones.PersistenciaException;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class ReevaluacionSQLiteTest {
    private static final Instant LLEGADA = Instant.parse("2026-11-27T10:00:00Z");

    @TempDir Path temporal;

    private Path archivo() {
        return temporal.resolve("reevaluacion.sqlite");
    }

    private ServicioTriaje abrir(Instant instante, EventosTriaje eventos) {
        var base = new BaseSQLite(archivo());
        return new ServicioTriaje(new PacientesSQLite(base), new TriajeSQLite(base),
                referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, Clock.fixed(instante, ZoneOffset.UTC));
    }

    @Test
    void reevaluarPorCatalogoConservaElMotivoDeIngresoYLaJustificacion() {
        var triaje = abrir(LLEGADA, new EventosTriaje());
        var documento = dni("00000003");
        triaje.registrar("Caso", "Ficticio", "01/02/2000", "Domicilio", documento, 301);
        var original = triaje.pendientes().getFirst();
        var criterio = triaje.motivos().stream().filter(m -> m.codigo() == 203).findFirst().orElseThrow();
        assertThrows(OperacionInvalidaException.class, () -> triaje.reevaluar(original.id(), 999, "Prueba"));
        assertThrows(OperacionInvalidaException.class, () -> triaje.reevaluar(original.id(), 203, " "));
        assertTrue(triaje.reevaluaciones(documento).isEmpty());

        var cambio = abrir(LLEGADA.plusSeconds(300), new EventosTriaje());
        cambio.reevaluar(original.id(), criterio.codigo(), "Cambio ficticio observado");
        var reabierto = abrir(LLEGADA.plusSeconds(600), new EventosTriaje());
        var visita = reabierto.pendientes().getFirst();
        assertEquals(original.motivo(), visita.motivo());
        assertEquals(original.llegada(), visita.llegada());
        assertEquals(criterio.triaje(), visita.triaje());
        assertEquals(criterio.prioridad(), visita.prioridad());
        assertEquals(criterio.descripcion() + " · Cambio ficticio observado",
                reabierto.reevaluaciones(documento).getFirst().motivo());
    }

    @Test
    void reordenaYConservaLlegadaMotivoEHistorialTrasReabrir() {
        var eventos = new EventosTriaje();
        var ingreso = abrir(LLEGADA, eventos);
        ingreso.registrar("Caso", "Ficticio", "01/01/2000", "Domicilio", dni("00000001"), 301);
        ingreso.registrar("Otro", "Caso", "01/01/2000", "Domicilio", dni("00000002"), 203);
        var anterior = ingreso.pendientes().getLast();

        var cambio = abrir(LLEGADA.plusSeconds(600), eventos);
        var aviso = new AtomicReference<EventosTriaje.Evento>();
        eventos.suscribir(aviso::set);
        assertThrows(OperacionInvalidaException.class, () -> cambio.reevaluar(anterior.id(), 1, 2, " "));
        assertThrows(OperacionInvalidaException.class,
                () -> cambio.reevaluar(anterior.id(), anterior.triaje(), anterior.prioridad(), "Sin cambios"));
        cambio.reevaluar(anterior.id(), 1, 2, "Cambio manual de demostración");
        assertEquals(new EventosTriaje.Evento(EventosTriaje.Tipo.EPISODIO_REEVALUADO, dni("00000001")), aviso.get());

        var reabierto = abrir(LLEGADA.plusSeconds(900), new EventosTriaje());
        var primero = reabierto.pendientes().getFirst();
        assertEquals(anterior.id(), primero.id());
        assertEquals(anterior.llegada(), primero.llegada());
        assertEquals(anterior.motivo(), primero.motivo());
        assertEquals(cambio.ahora(), primero.evaluado());
        var registro = reabierto.reevaluaciones(dni("00000001")).getFirst();
        assertEquals(3, registro.nivelAnterior());
        assertEquals(anterior.prioridad(), registro.prioridadAnterior());
        assertEquals(1, registro.nivelNuevo());
        assertEquals(2, registro.prioridadNueva());
        assertEquals("Cambio manual de demostración", registro.motivo());
        assertEquals(List.of(1, 1, 0, 0, 0), reabierto.monitoreo().distribucion());
        assertEquals(15.0, reabierto.monitoreo().promedioEsperaMinutos());
    }

    @Test
    void revierteElHistorialSiFallaElCambioYGuardaIntervalosConfigurados() throws Exception {
        var servicio = abrir(LLEGADA, new EventosTriaje());
        servicio.registrar("Caso", "Ficticio", "01/01/2000", "Domicilio", dni("00000001"), 301);
        var episodio = servicio.pendientes().getFirst();
        try (var conn = DriverManager.getConnection("jdbc:sqlite:" + archivo().toUri().toASCIIString());
             var sql = conn.createStatement()) {
            sql.executeUpdate("""
                    CREATE TRIGGER bloquear_cambio BEFORE UPDATE OF nivel ON episodios
                    BEGIN SELECT RAISE(ABORT, 'fallo de prueba'); END
                    """);
        }
        assertThrows(PersistenciaException.class, () -> servicio.reevaluar(episodio.id(), 2, 1, "Prueba"));
        assertEquals(episodio, servicio.pendientes().getFirst());
        assertTrue(servicio.reevaluaciones(dni("00000001")).isEmpty());

        assertEquals(List.of(0, 0, 0, 0, 0), servicio.intervalos());
        assertThrows(OperacionInvalidaException.class, () -> servicio.guardarIntervalos(List.of(1, 2, 3, 4, -5)));
        servicio.guardarIntervalos(List.of(3, 5, 0, 0, 19));
        assertEquals(List.of(3, 5, 0, 0, 19), abrir(LLEGADA, new EventosTriaje()).intervalos());
    }
}
