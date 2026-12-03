package servicio;

import excepciones.OperacionInvalidaException;
import excepciones.PersistenciaException;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
import objetos.Paciente.Documento;
import objetos.Paciente.TipoDocumento;
import objetos.PacienteTriaje;
import objetos.PuestoAtencion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import static objetos.Paciente.Documento.dni;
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
        sistema.triaje().registrar("  Persona ficticia ", "Simulación", "01/01/2000", "Calle inventada", dni(dni), codigo);
    }

    @Test
    void altaBusquedaIdentidadYValidacionesDelModelo() {
        var app = abrir(NOCHE);
        var eventos = new ArrayList<EventosTriaje.Evento>();
        app.eventos().suscribir(eventos::add);
        assertEquals(62, app.triaje().motivos().size());
        assertTrue(app.pacientes().buscar(dni("00000001")).isEmpty());
        registrar(app, "00000001", 203);

        Paciente paciente = app.pacientes().buscar(dni(" 00000001 ")).orElseThrow();
        assertEquals("00000001", paciente.getDocumento().numero());
        assertEquals("Persona ficticia", paciente.getNombre());
        assertSame(paciente, app.pacientes().buscar(dni("00000001")).orElseThrow());
        var mismaIdentidad = new Paciente("Otra", "Persona", LocalDate.of(1986, 1, 1), "Ficticio", dni("00000001"));
        assertEquals(paciente, mismaIdentidad);
        assertEquals(paciente.hashCode(), mismaIdentidad.hashCode());
        assertEquals(0, paciente.compareTo(mismaIdentidad));
        assertEquals(List.of(EventosTriaje.Tipo.PACIENTE_REGISTRADO, EventosTriaje.Tipo.EPISODIO_ENCOLADO),
                eventos.stream().map(EventosTriaje.Evento::tipo).toList());

        assertThrows(OperacionInvalidaException.class, () -> registrar(app, "00000001", 101));
        assertThrows(OperacionInvalidaException.class, () -> app.triaje().encolar(dni("00000001"), 101));
        assertThrows(OperacionInvalidaException.class, () -> app.triaje().encolar(dni("00000009"), 101));
        assertThrows(OperacionInvalidaException.class, () -> app.pacientes().buscar(dni("0000-001")));
        assertThrows(OperacionInvalidaException.class, () -> app.pacientes().buscar(null));
        assertThrows(OperacionInvalidaException.class, () -> app.pacientes().consultarFicha(dni("00000009")));
        assertThrows(OperacionInvalidaException.class, () -> registrar(app, "00000008", 999));
        assertThrows(OperacionInvalidaException.class,
                () -> app.triaje().registrar("   ", "Prueba", "01/01/2000", "Ficticio", dni("00000008"), 101));
        for (String nacimiento : List.of("01/12/2026", "29/02/2025", "31/02/2000", "?", " ")) {
            assertThrows(OperacionInvalidaException.class,
                    () -> app.triaje().registrar("Prueba", "Ficticia", nacimiento, "Ficticio", dni("00000008"), 101));
        }
        assertThrows(OperacionInvalidaException.class,
                () -> app.triaje().registrar("Prueba", "Ficticia", "01/01/2000", "Ficticio", dni("00000008"), null));
        assertTrue(app.pacientes().buscar(dni("00000008")).isEmpty());
        assertEquals(1, app.triaje().pendientes().size());
        assertEquals(2, eventos.size());
    }

    @Test
    void calculaEdadConFechaDeReferenciaYPersisteNacimiento() {
        var app = abrir(NOCHE);
        var documento = dni("00000027");
        app.triaje().registrar("Caso", "Bisiesto", "29/02/2000", "Domicilio", documento, 301);
        var paciente = abrir(NOCHE).pacientes().buscar(documento).orElseThrow();
        assertEquals(LocalDate.of(2000, 2, 29), paciente.getFechaNacimiento());
        assertEquals(25, paciente.edadEn(LocalDate.of(2026, 2, 28)).orElseThrow());
        assertEquals(26, paciente.edadEn(LocalDate.of(2026, 3, 1)).orElseThrow());
        assertEquals(28, paciente.edadEn(LocalDate.of(2028, 2, 29)).orElseThrow());

        var bebe = dni("00000028");
        app.triaje().registrar("Caso", "Infante", "26/11/2026", "Domicilio", bebe, 302);
        var nacimiento = app.pacientes().buscar(bebe).orElseThrow();
        assertEquals(0, nacimiento.edadEn(app.triaje().ahora().toLocalDate()).orElseThrow());
        assertEquals(1, nacimiento.edadEn(LocalDate.of(2027, 11, 26)).orElseThrow());
        assertTrue(nacimiento.edadEn(LocalDate.of(2026, 11, 25)).isEmpty());
    }

    @Test
    void separaTiposDeDocumentoEnColaEventosAtencionEHistorial() {
        var app = abrir(NOCHE);
        var eventos = new ArrayList<EventosTriaje.Evento>();
        app.eventos().suscribir(eventos::add);
        var nacional = dni("00000001");
        var extranjero = new Documento(TipoDocumento.CARNET_EXTRANJERIA, "000000001");
        var pasaporte = new Documento(TipoDocumento.PASAPORTE, "00000001");
        assertEquals("AB001", new Documento(TipoDocumento.PASAPORTE, " ab001 ").numero());
        assertThrows(OperacionInvalidaException.class, () -> new Documento(TipoDocumento.CARNET_EXTRANJERIA, "000AB"));
        assertNotEquals(nacional, pasaporte);

        for (Documento documento : List.of(nacional, extranjero, pasaporte)) {
            app.triaje().registrar("Caso", "Ficticio", "01/01/2000", "Domicilio", documento, 301);
        }
        assertEquals(List.of(nacional, extranjero, pasaporte), app.triaje().pendientes().stream()
                .map(e -> e.paciente().getDocumento()).toList());
        assertEquals(pasaporte, eventos.getLast().documento());
        assertThrows(OperacionInvalidaException.class, () -> app.triaje().encolar(pasaporte, 301));
        assertThrows(OperacionInvalidaException.class,
                () -> app.triaje().registrar("Duplicado", "Ficticio", "01/01/2000", "Domicilio", pasaporte, 301));

        for (Documento documento : List.of(nacional, extranjero, pasaporte)) {
            var visita = app.triaje().pendientes().getFirst();
            var asignacion = app.atencion().asignar(1, visita.id());
            assertEquals(documento, asignacion.episodio().paciente().getDocumento());
            assertEquals(documento, eventos.getLast().documento());
            app.atencion().finalizar(asignacion, "Prueba", "Receta de " + documento.tipo());
            assertEquals("Receta de " + documento.tipo(),
                    abrir(NOCHE).pacientes().consultarFicha(documento).historial().getFirst().receta());
        }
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
                pendientes.stream().map(episodio -> episodio.paciente().getDocumento().numero()).toList());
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
        assertTrue(madrugada.pacientes().consultarFicha(dni("00000001")).historial().isEmpty());

        madrugada.atencion().finalizar(consulta, "Caso ficticio", "Indicación ficticia");
        assertThrows(OperacionInvalidaException.class,
                () -> madrugada.atencion().finalizar(consulta, "Otro caso", "Otra receta"));

        var reinicio = abrir(NOCHE.plusSeconds(180));
        assertEquals(62, reinicio.triaje().motivos().size());
        assertEquals(List.of("00000002"),
                reinicio.triaje().pendientes().stream().map(e -> e.paciente().getDocumento().numero()).toList());
        assertTrue(reinicio.pacientes().consultarFicha(dni("00000002")).historial().isEmpty());
        var ficha = reinicio.pacientes().consultarFicha(dni("00000001"));
        assertEquals(1, ficha.historial().size());
        assertThrows(UnsupportedOperationException.class, ficha.historial()::clear);
        var registro = ficha.historial().getFirst();
        assertEquals(id, registro.episodio().id());
        assertEquals(PacienteTriaje.Estado.ATENDIDO, registro.episodio().estado());
        assertEquals(LocalDateTime.of(2026, 11, 26, 23, 59), registro.inicio());
        assertEquals(LocalDateTime.of(2026, 11, 27, 0, 1), registro.fin());
        assertEquals("Caso ficticio", registro.enfermedad());
        assertEquals("Indicación ficticia", registro.receta());

        reinicio.triaje().encolar(dni("00000001"), 302);
        var nuevaVisita = reinicio.triaje().pendientes().getLast();
        assertNotEquals(id, nuevaVisita.id());
        assertEquals("00000001", nuevaVisita.paciente().getDocumento().numero());
        assertEquals(1, reinicio.pacientes().consultarFicha(dni("00000001")).historial().size());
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
        assertTrue(app.pacientes().buscar(dni("00000003")).isEmpty());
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
        assertTrue(app.pacientes().consultarFicha(dni("00000003")).historial().isEmpty());
        assertEquals(3, eventos.size());
        assertEquals(EventosTriaje.Tipo.ATENCION_ASIGNADA, eventos.getLast().tipo());

        ejecutarSQL("DROP TRIGGER fallar_atencion");
        app.atencion().finalizar(consulta, "Caso ficticio", "Receta ficticia");
        assertTrue(app.triaje().pendientes().isEmpty());
        assertEquals(1, app.pacientes().consultarFicha(dni("00000003")).historial().size());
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
        assertEquals(1, segunda.pacientes().consultarFicha(dni("00000007")).historial().size());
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
