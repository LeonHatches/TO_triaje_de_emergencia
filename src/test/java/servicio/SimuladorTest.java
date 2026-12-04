package servicio;

import excepciones.OperacionInvalidaException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import objetos.BancoMotivos;
import objetos.Motivo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import servicio.ServicioSimulacion.Configuracion;
import servicio.ServicioSimulacion.Escenario;
import servicio.ServicioSimulacion.MediaNivel;
import servicio.ServicioSimulacion.Punto;
import servicio.ServicioSimulacion.InicioAtencion;
import servicio.ServicioSimulacion.ModoComparacion;
import servicio.ServicioSimulacion.Resultado;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class SimuladorTest {
    private Configuracion.Builder cargaCompleta() {
        return Configuracion.builder().pacientes(70).intervalo(2).duracionMinima(3).duracionMaxima(20)
                .horizonte(2000).semilla(123).escenario(Escenario.MASIVA);
    }

    private Map<Long, InicioAtencion> porEpisodio(Resultado resultado) {
        return resultado.inicios().stream().collect(Collectors.toMap(i -> i.episodio().id(), Function.identity()));
    }

    @ParameterizedTest
    @EnumSource(ModoComparacion.class)
    void ambosModosCompartenLosMismosObjetosLlegadasMotivosYDuraciones(ModoComparacion modo) {
        var builder = cargaCompleta().modo(modo);
        if (modo == ModoComparacion.CAPACIDAD) {
            builder.puestosA(2).puestosB(5).estrategia(new FifoExperimental());
        } else {
            builder.puestosComunes(2);
        }
        var configuracion = builder.build();
        var motor = new ServicioSimulacion(BancoMotivos.iniciales());
        var comparacion = motor.comparar(configuracion);
        var a = porEpisodio(comparacion.a());
        var b = porEpisodio(comparacion.b());
        assertEquals(modo, comparacion.modo());
        assertEquals(70, a.size());
        assertEquals(a.keySet(), b.keySet());
        a.forEach((id, inicio) -> {
            var otro = b.get(id);
            assertSame(inicio.episodio(), otro.episodio(), "A y B deben compartir la carga generada una sola vez");
            assertEquals(inicio.duracion(), otro.duracion());
            assertEquals(inicio.episodio().llegada(), otro.episodio().llegada());
            assertEquals(inicio.episodio().motivo(), otro.episodio().motivo());
            assertEquals(objetos.PacienteTriaje.Estado.EN_ESPERA, inicio.episodio().estado());
            assertEquals(inicio.episodio().motivo().prioridad(), inicio.episodio().prioridad());
            assertEquals(inicio.episodio().motivo().triaje(), inicio.episodio().triaje());
        });
        assertEquals(70, comparacion.a().atendidos());
        assertEquals(70, comparacion.b().atendidos());
        assertEquals(comparacion, motor.comparar(configuracion));
        assertThrows(UnsupportedOperationException.class, () -> comparacion.a().inicios().clear());
    }

    @Test
    void elMotorDespachaEnOrdenesDiferentesConLaMismaCapacidad() {
        var motor = new ServicioSimulacion(List.of(new Motivo(201, "Urgente", 2, 1), new Motivo(401, "Menor urgencia", 4, 1)));
        var configuracion = Configuracion.builder().pacientes(5).puestosComunes(1).intervalo(1)
                .duracionMinima(4).duracionMaxima(4).horizonte(30).semilla(0).escenario(Escenario.MASIVA)
                .modo(ModoComparacion.ESTRATEGIAS).build();
        var comparacion = motor.comparar(configuracion);
        var a = comparacion.a();
        var b = comparacion.b();
        assertEquals(1, a.puestos());
        assertEquals(a.puestos(), b.puestos());
        assertEquals(new PrioridadClinica().nombre(), a.estrategia());
        assertEquals(new FifoExperimental().nombre(), b.estrategia());
        assertEquals(2, a.inicios().getFirst().episodio().triaje());
        assertEquals(1L, b.inicios().getFirst().episodio().id());
        assertNotEquals(a.inicios().getFirst().episodio().id(), b.inicios().getFirst().episodio().id());
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L), b.inicios().stream().map(i -> i.episodio().id()).toList());
    }

    @Test
    void sustituirLaEstrategiaConservaLaCargaYNoContaminaEjecucionesPosteriores() {
        var motor = new ServicioSimulacion(BancoMotivos.iniciales());
        var builder = cargaCompleta().modo(ModoComparacion.CAPACIDAD).puestosA(2).puestosB(5);
        var clinica = builder.estrategia(new PrioridadClinica()).build();
        var fifo = builder.estrategia(new FifoExperimental()).build();
        var antes = motor.comparar(clinica);
        var alternativa = motor.comparar(fifo);
        var originales = porEpisodio(antes.a());
        porEpisodio(alternativa.a()).forEach((id, inicio) -> {
            assertEquals(originales.get(id).episodio(), inicio.episodio());
            assertEquals(originales.get(id).duracion(), inicio.duracion());
        });
        assertEquals(new FifoExperimental().nombre(), alternativa.a().estrategia());
        assertEquals(alternativa.a().estrategia(), alternativa.b().estrategia());
        assertEquals(antes, motor.comparar(clinica));
        var invertido = motor.comparar(cargaCompleta().modo(ModoComparacion.CAPACIDAD)
                .puestosA(5).puestosB(2).estrategia(new FifoExperimental()).build());
        assertEquals(alternativa.a(), invertido.b());
        assertEquals(alternativa.b(), invertido.a());
    }

    @Test
    void fifoExperimentalNoCambiaLaColaNiLaAsignacionClinicaReal(@TempDir Path temporal) {
        var base = new BaseSQLite(temporal.resolve("aislamiento.sqlite"));
        var eventos = new EventosTriaje();
        var reloj = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC);
        var triaje = new ServicioTriaje(new PacientesSQLite(base), new TriajeSQLite(base),
                referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, reloj);
        var atencion = new ServicioAtencion(new AtencionesSQLite(base), eventos, reloj);
        triaje.registrar("Primero", "Ficticio", "01/01/2000", "Laboratorio", dni("88888888"), 401);
        triaje.registrar("Urgente", "Ficticio", "01/01/2000", "Laboratorio", dni("99999999"), 201);
        var antes = triaje.pendientes();
        assertEquals("99999999", antes.getFirst().paciente().getDocumento().numero());
        var motor = new ServicioSimulacion(triaje.motivos());
        motor.comparar(cargaCompleta().modo(ModoComparacion.ESTRATEGIAS).puestosComunes(2).build());
        motor.comparar(cargaCompleta().modo(ModoComparacion.CAPACIDAD).puestosA(2).puestosB(4)
                .estrategia(new FifoExperimental()).build());
        assertEquals(antes, triaje.pendientes());
        assertTrue(new PacientesSQLite(base).buscar(dni("00000001")).isEmpty());
        assertThrows(OperacionInvalidaException.class, () -> atencion.asignar(1, antes.getLast().id()));
        assertEquals(antes.getFirst().id(), atencion.asignar(1, antes.getFirst().id()).episodio().id());
    }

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
