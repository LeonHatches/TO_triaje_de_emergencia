package servicio;

import excepciones.OperacionInvalidaException;
import excepciones.PersistenciaException;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.PuestoAtencion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import static org.junit.jupiter.api.Assertions.*;

class FlujoSQLiteTest {
    private static final Instant NOCHE = Instant.parse("2026-11-26T23:59:00Z");

    @TempDir
    Path directorio;

    private Path archivo() {
        return directorio.resolve("datos de simulación.sqlite");
    }

    private record Sistema(ServicioPacientes pacientes, ServicioTriaje triaje,
                           ServicioAtencion atencion, EventosTriaje eventos) {}

    private Sistema abrir(Instant momento) {
        var base = new BaseSQLite(archivo());
        var pacientes = new PacientesSQLite(base);
        var atenciones = new AtencionesSQLite(base);
        var eventos = new EventosTriaje();
        var reloj = Clock.fixed(momento, ZoneOffset.UTC);
        return new Sistema(new ServicioPacientes(pacientes, atenciones, new TriajeSQLite(base)),
                new ServicioTriaje(pacientes, new TriajeSQLite(base),
                        referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, reloj),
                new ServicioAtencion(atenciones, eventos, reloj), eventos);
    }

    private static void registrar(Sistema sistema, String dni, int codigo) {
        sistema.triaje().registrar("  Persona ficticia ", "Simulación", "25", "Calle inventada", dni, codigo);
    }

    @Test
    void altaBusquedaIdentidadYValidacionesDelModelo() {
        var app = abrir(NOCHE);
        var eventos = new ArrayList<EventosTriaje.Evento>();
        app.eventos().suscribir(eventos::add);
        assertEquals(62, app.triaje().motivos().size());
        assertTrue(app.pacientes().buscar("00000001").isEmpty());
        registrar(app, "00000001", 203);

        Paciente paciente = app.pacientes().buscar(" 00000001 ").orElseThrow();
        assertEquals("00000001", paciente.getDni());
        assertEquals("Persona ficticia", paciente.getNombre());
        assertSame(paciente, app.pacientes().buscar("00000001").orElseThrow());
        var mismaIdentidad = new Paciente("Otra", "Persona", 40, "Ficticio", "00000001");
        assertEquals(paciente, mismaIdentidad);
        assertEquals(paciente.hashCode(), mismaIdentidad.hashCode());
        assertEquals(0, paciente.compareTo(mismaIdentidad));
        assertEquals(List.of(EventosTriaje.Tipo.PACIENTE_REGISTRADO, EventosTriaje.Tipo.EPISODIO_ENCOLADO),
                eventos.stream().map(EventosTriaje.Evento::tipo).toList());

        assertThrows(OperacionInvalidaException.class, () -> registrar(app, "00000001", 101));
        assertThrows(OperacionInvalidaException.class, () -> app.triaje().encolar("00000001", 101));
        assertThrows(OperacionInvalidaException.class, () -> app.triaje().encolar("00000009", 101));
        assertThrows(OperacionInvalidaException.class, () -> app.pacientes().buscar("0000-001"));
        assertThrows(OperacionInvalidaException.class, () -> app.pacientes().buscar(null));
        assertThrows(OperacionInvalidaException.class, () -> app.pacientes().consultarFicha("00000009"));
        assertThrows(OperacionInvalidaException.class, () -> registrar(app, "00000008", 999));
        assertThrows(OperacionInvalidaException.class,
                () -> app.triaje().registrar("   ", "Prueba", "10", "Ficticio", "00000008", 101));
        for (String edad : List.of("-1", "131", "?", " ")) {
            assertThrows(OperacionInvalidaException.class,
                    () -> app.triaje().registrar("Prueba", "Ficticia", edad, "Ficticio", "00000008", 101));
        }
        assertThrows(OperacionInvalidaException.class,
                () -> app.triaje().registrar("Prueba", "Ficticia", "10", "Ficticio", "00000008", null));
        assertTrue(app.pacientes().buscar("00000008").isEmpty());
        assertEquals(1, app.triaje().pendientes().size());
        assertEquals(2, eventos.size());
    }

    @Test
    void ordenaPorNivelPrioridadFechaCompletaYDesempataPorId() {
        var noche = abrir(NOCHE);
        var mañana = abrir(NOCHE.minusSeconds(23 * 3600));
        var madrugada = abrir(NOCHE.plusSeconds(120));

        registrar(mañana, "00000020", 201);
        registrar(mañana, "00000011", 109);
        registrar(noche, "00000012", 101);
        registrar(noche, "00000013", 101);
        registrar(madrugada, "00000014", 101);

        var pendientes = madrugada.triaje().pendientes();
        assertEquals(List.of("00000011", "00000012", "00000013", "00000014", "00000020"),
                pendientes.stream().map(episodio -> episodio.paciente().getDni()).toList());
        assertTrue(pendientes.get(1).id() < pendientes.get(2).id());
        assertEquals(pendientes.get(1).llegada(), pendientes.get(2).llegada());
        var colaSoloPorNivel = new ColaAtencionTreap(Comparator.comparingInt(PacienteTriaje::triaje));
        assertEquals(pendientes.size(), colaSoloPorNivel.ordenar(pendientes).size());
        assertEquals(pendientes.getFirst(), madrugada.triaje().seleccionarSiguiente(pendientes.getFirst().id()));
        assertThrows(OperacionInvalidaException.class,
                () -> madrugada.triaje().seleccionarSiguiente(pendientes.getLast().id()));
    }

    @Test
    void finalizaElEpisodioAbiertoAunqueCambieElPrimeroYPersisteTrasReabrir() {
        var noche = abrir(NOCHE);
        registrar(noche, "00000001", 301);
        long id = noche.triaje().pendientes().getFirst().id();
        var consulta = noche.atencion().asignar(1, id);

        var madrugada = abrir(NOCHE.plusSeconds(120));
        registrar(madrugada, "00000002", 101);
        assertNotEquals(id, madrugada.triaje().pendientes().getFirst().id());
        assertThrows(OperacionInvalidaException.class,
                () -> madrugada.atencion().finalizar(consulta, " ", "Indicación ficticia"));
        assertThrows(OperacionInvalidaException.class,
                () -> madrugada.atencion().finalizar(consulta, "Caso ficticio", null));
        assertEquals(1, madrugada.triaje().pendientes().size());
        assertEquals(consulta, madrugada.atencion().reanudar(1, id));
        assertTrue(madrugada.pacientes().consultarFicha("00000001").historial().isEmpty());

        madrugada.atencion().finalizar(consulta, "Caso ficticio", "Indicación ficticia");
        assertThrows(OperacionInvalidaException.class,
                () -> madrugada.atencion().finalizar(consulta, "Otro caso", "Otra receta"));

        var reinicio = abrir(NOCHE.plusSeconds(180));
        assertEquals(62, reinicio.triaje().motivos().size());
        assertEquals(List.of("00000002"),
                reinicio.triaje().pendientes().stream().map(e -> e.paciente().getDni()).toList());
        assertTrue(reinicio.pacientes().consultarFicha("00000002").historial().isEmpty());
        var ficha = reinicio.pacientes().consultarFicha("00000001");
        assertEquals(1, ficha.historial().size());
        assertThrows(UnsupportedOperationException.class, ficha.historial()::clear);
        var registro = ficha.historial().getFirst();
        assertEquals(id, registro.episodio().id());
        assertEquals(PacienteTriaje.Estado.ATENDIDO, registro.episodio().estado());
        assertEquals(LocalDateTime.of(2026, 11, 26, 23, 59), registro.inicio());
        assertEquals(LocalDateTime.of(2026, 11, 27, 0, 1), registro.fin());
        assertEquals("Caso ficticio", registro.enfermedad());
        assertEquals("Indicación ficticia", registro.receta());

        reinicio.triaje().encolar("00000001", 302);
        var nuevaVisita = reinicio.triaje().pendientes().getLast();
        assertNotEquals(id, nuevaVisita.id());
        assertEquals("00000001", nuevaVisita.paciente().getDni());
        assertEquals(1, reinicio.pacientes().consultarFicha("00000001").historial().size());
    }

    @Test
    void sqliteRevierteAltaYAtencionCuandoFallaLaSegundaEscritura() throws SQLException {
        var app = abrir(NOCHE);
        var eventos = new ArrayList<EventosTriaje.Evento>();
        app.eventos().suscribir(eventos::add);
        ejecutarSQL("""
                CREATE TRIGGER fallar_encolado BEFORE INSERT ON episodios
                BEGIN SELECT RAISE(ABORT, 'Fallo simulado'); END
                """);
        assertThrows(PersistenciaException.class, () -> registrar(app, "00000003", 101));
        assertTrue(app.pacientes().buscar("00000003").isEmpty());
        assertTrue(app.triaje().pendientes().isEmpty());
        assertTrue(eventos.isEmpty());

        ejecutarSQL("DROP TRIGGER fallar_encolado");
        registrar(app, "00000003", 101);
        var episodio = app.triaje().pendientes().getFirst();
        var consulta = app.atencion().asignar(1, episodio.id());
        ejecutarSQL("""
                CREATE TRIGGER fallar_atencion BEFORE INSERT ON atenciones
                BEGIN SELECT RAISE(ABORT, 'Fallo simulado'); END
                """);
        assertThrows(PersistenciaException.class,
                () -> app.atencion().finalizar(consulta, "Caso ficticio", "Receta ficticia"));
        assertTrue(app.triaje().pendientes().isEmpty());
        assertEquals(consulta, app.atencion().reanudar(1, episodio.id()));
        assertTrue(app.pacientes().consultarFicha("00000003").historial().isEmpty());
        assertEquals(3, eventos.size());
        assertEquals(EventosTriaje.Tipo.ATENCION_ASIGNADA, eventos.getLast().tipo());

        ejecutarSQL("DROP TRIGGER fallar_atencion");
        app.atencion().finalizar(consulta, "Caso ficticio", "Receta ficticia");
        assertTrue(app.triaje().pendientes().isEmpty());
        assertEquals(1, app.pacientes().consultarFicha("00000003").historial().size());
        assertEquals(EventosTriaje.Tipo.ATENCION_FINALIZADA, eventos.getLast().tipo());
    }

    private void ejecutarSQL(String consulta) throws SQLException {
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + archivo().toUri().toASCIIString());
             var sentencia = conexion.createStatement()) {
            sentencia.executeUpdate(consulta);
        }
    }

    @Test
    void dosInstanciasSoloPuedenCerrarUnaVezElMismoEpisodio() throws Exception {
        var primera = abrir(NOCHE);
        var segunda = abrir(NOCHE);
        registrar(primera, "00000007", 101);
        var consulta = primera.atencion().asignar(1, primera.triaje().pendientes().getFirst().id());

        var salida = new CountDownLatch(1);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var a = hilos.submit(finalizar(primera, consulta, salida));
            var b = hilos.submit(finalizar(segunda, consulta, salida));
            salida.countDown();
            assertNotEquals(a.get(8, TimeUnit.SECONDS), b.get(8, TimeUnit.SECONDS));
        }
        assertTrue(primera.triaje().pendientes().isEmpty());
        assertEquals(1, segunda.pacientes().consultarFicha("00000007").historial().size());
    }

    private Callable<Boolean> finalizar(Sistema app, PuestoAtencion consulta, CountDownLatch salida) {
        return () -> {
            salida.await();
            try {
                app.atencion().finalizar(consulta, "Caso ficticio", "Receta ficticia");
                return true;
            } catch (OperacionInvalidaException ex) {
                return false;
            }
        };
    }
}
