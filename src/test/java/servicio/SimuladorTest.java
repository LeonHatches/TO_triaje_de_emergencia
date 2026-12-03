package servicio;

import excepciones.OperacionInvalidaException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import objetos.BancoMotivos;
import objetos.Motivo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import servicio.ServicioSimulacion.Configuracion;
import servicio.ServicioSimulacion.Escenario;
import servicio.ServicioSimulacion.MediaNivel;
import servicio.ServicioSimulacion.Punto;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class SimuladorTest {
    @Test
    void distinguePendientesAtendidosYAtencionesEnCursoConMetricasExactas() {
        var motor = new ServicioSimulacion(List.of(new Motivo(301, "Caso de prueba", 3, 1)));
        var resultados = motor.comparar(new Configuracion(5, 1, 3, 2, 4, 4, 5, 17, Escenario.MASIVA));
        var a = resultados.a();
        assertEquals(5, a.generados());
        assertEquals(1, a.atendidos());
        assertEquals(1, a.enAtencion());
        assertEquals(3, a.pendientes());
        assertEquals(2.0, a.esperaMedia());
        assertEquals(4, a.esperaMaxima());
        assertEquals(new MediaNivel(2, 2.0), a.esperaPorNivel().get(2));
        assertEquals(new MediaNivel(0, 0), a.esperaPorNivel().getFirst());
        assertEquals(List.of(new Punto(0, 4), new Punto(4, 3), new Punto(5, 3)), a.cola());

        var b = resultados.b();
        assertEquals(5, b.generados());
        assertEquals(3, b.atendidos());
        assertEquals(2, b.enAtencion());
        assertEquals(0, b.pendientes());
        assertEquals(1.6, b.esperaMedia());
        assertEquals(5, b.esperaPorNivel().get(2).iniciadas());
    }

    @Test
    void comparteLasMismasLlegadasYEsReproducible() {
        var motor = new ServicioSimulacion(BancoMotivos.iniciales());
        var datos = new Configuracion(70, 2, 5, 2, 3, 20, 40, 123, Escenario.MASIVA);
        var resultado = motor.comparar(datos);
        assertEquals(resultado, motor.comparar(datos));
        var invertido = motor.comparar(new Configuracion(70, 5, 2, 2, 3, 20, 40, 123, Escenario.MASIVA));
        assertEquals(resultado.a(), invertido.b());
        assertEquals(resultado.b(), invertido.a());
        assertNotEquals(resultado, motor.comparar(new Configuracion(70, 2, 5, 2, 3, 20, 40, 124, Escenario.MASIVA)));
        assertThrows(OperacionInvalidaException.class,
                () -> new Configuracion(70, 2, 5, 2, 3, 20, 40, 123, Escenario.HABITUAL));
    }

    @Test
    void simulaSinAgregarPacientesNiCambiarLaColaReal(@TempDir Path temporal) {
        var base = new BaseSQLite(temporal.resolve("laboratorio.sqlite"));
        var triaje = new ServicioTriaje(new PacientesSQLite(base), new TriajeSQLite(base),
                referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), new EventosTriaje(),
                Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC));
        triaje.registrar("Prueba", "Ficticia", "01/01/2000", "Domicilio", dni("88888888"), 302);
        var antes = triaje.pendientes();
        new ServicioSimulacion(triaje.motivos()).comparar(
                new Configuracion(5, 1, 2, 1, 2, 4, 8, 7, Escenario.HABITUAL));
        assertEquals(antes, triaje.pendientes());
        assertTrue(new PacientesSQLite(base).buscar(dni("00000001")).isEmpty());
        assertTrue(new AtencionesSQLite(base).historial(dni("88888888")).isEmpty());
    }
}
