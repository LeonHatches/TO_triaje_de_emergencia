package servicio;

import excepciones.OperacionInvalidaException;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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

class PuestosSQLiteTest {
    @TempDir Path temporal;
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-27T10:20:00Z"), ZoneOffset.UTC);

    private record Sistema(ServicioTriaje triaje, ServicioAtencion atencion, ServicioPacientes pacientes) {}

    private Path archivo() { return temporal.resolve("puestos.sqlite"); }

    private Sistema abrir() {
        var base = new BaseSQLite(archivo());
        var pacientes = new PacientesSQLite(base);
        var atenciones = new AtencionesSQLite(base);
        var eventos = new EventosTriaje();
        return new Sistema(new ServicioTriaje(pacientes, new TriajeSQLite(base),
                referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, RELOJ),
                new ServicioAtencion(atenciones, eventos, RELOJ), new ServicioPacientes(pacientes, atenciones, new TriajeSQLite(base)));
    }

    private static void ingresar(Sistema app, String dni, int motivo) {
        app.triaje().registrar("Caso", "Ficticio", "01/01/2000", "Domicilio", dni(dni), motivo);
    }

    @Test
    void mantieneAtencionesSeparadasBloqueaDuplicadosYLiberaElPuestoCorrecto() {
        var app = abrir();
        ingresar(app, "00000002", 301);
        ingresar(app, "00000001", 101);
        var orden = app.triaje().pendientes();
        assertThrows(OperacionInvalidaException.class, () -> app.atencion().asignar(2, orden.getLast().id()));

        var primero = app.atencion().asignar(2, orden.getFirst().id());
        assertEquals(PacienteTriaje.Estado.EN_ATENCION, primero.episodio().estado());
        assertEquals(1, app.triaje().pendientes().size());
        assertTrue(app.triaje().situacion(dni("00000001")).enAtencion());
        assertThrows(OperacionInvalidaException.class, () -> app.triaje().encolar(dni("00000001"), 103));
        assertThrows(OperacionInvalidaException.class, () -> app.triaje().reevaluar(primero.episodio().id(), 2, 1, "Prueba"));
        assertThrows(OperacionInvalidaException.class, () -> app.atencion().asignar(2, orden.getLast().id()));
        assertThrows(OperacionInvalidaException.class, () -> app.atencion().asignar(1, orden.getFirst().id()));
        assertThrows(OperacionInvalidaException.class, () -> app.atencion().configurarPuestos(1));

        var segundo = app.atencion().asignar(1, orden.getLast().id());
        var otra = abrir();
        assertEquals(primero, otra.atencion().reanudar(2, primero.episodio().id()));
        assertEquals(segundo, otra.atencion().reanudar(1, segundo.episodio().id()));
        assertEquals(0, otra.triaje().monitoreo().puestosDisponibles());
        assertEquals(2, otra.triaje().monitoreo().enAtencion());
        assertThrows(OperacionInvalidaException.class, () -> otra.atencion().finalizar(
                new PuestoAtencion(1, primero.episodio(), primero.inicio()), "Caso", "Indicaciones"));

        otra.atencion().finalizar(primero, "Caso ficticio", "Indicaciones ficticias");
        assertEquals(1, otra.triaje().monitoreo().puestosDisponibles());
        assertEquals(1, otra.triaje().monitoreo().atendidosHoy());
        assertEquals(primero.episodio().id(), otra.pacientes().consultarFicha(dni("00000001")).historial().getFirst().episodio().id());
        assertTrue(otra.pacientes().consultarFicha(dni("00000002")).historial().isEmpty());
        otra.atencion().configurarPuestos(1);
        assertEquals(List.of(segundo), abrir().atencion().puestos());
        otra.triaje().encolar(dni("00000001"), 301);
        assertEquals("00000001", otra.triaje().pendientes().getFirst().paciente().getDocumento().numero());
    }

    @Test
    void dosConexionesNoPuedenAsignarLaMismaVisita() throws Exception {
        var primera = abrir();
        var segunda = abrir();
        ingresar(primera, "00000001", 101);
        long id = primera.triaje().pendientes().getFirst().id();
        var salida = new CountDownLatch(1);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var a = hilos.submit(intentarAsignar(primera, 1, id, salida));
            var b = hilos.submit(intentarAsignar(segunda, 2, id, salida));
            salida.countDown();
            assertNotEquals(a.get(8, TimeUnit.SECONDS), b.get(8, TimeUnit.SECONDS));
        }
        assertEquals(1, primera.atencion().puestos().stream().filter(PuestoAtencion::ocupado).count());
        assertTrue(primera.triaje().pendientes().isEmpty());
    }

    private static Callable<Boolean> intentarAsignar(Sistema app, int puesto, long id, CountDownLatch salida) {
        return () -> {
            salida.await();
            try {
                app.atencion().asignar(puesto, id);
                return true;
            } catch (OperacionInvalidaException ex) {
                return false;
            }
        };
    }

    @Test
    void migraLosPacientesEpisodiosAtencionesYReevaluacionesAnteriores() throws Exception {
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + archivo().toUri().toASCIIString());
             var sql = conexion.createStatement()) {
            sql.executeUpdate("CREATE TABLE triajes (nivel INTEGER PRIMARY KEY)");
            sql.executeUpdate("""
                    CREATE TABLE motivos (codigo INTEGER PRIMARY KEY, descripcion TEXT, nivel INTEGER, prioridad INTEGER)
                    """);
            sql.executeUpdate("""
                    CREATE TABLE pacientes (dni TEXT PRIMARY KEY, nombre TEXT, apellidos TEXT, edad INTEGER, domicilio TEXT)
                    """);
            sql.executeUpdate("""
                    CREATE TABLE episodios (id INTEGER PRIMARY KEY, dni TEXT REFERENCES pacientes(dni),
                     motivo_codigo INTEGER REFERENCES motivos(codigo), nivel INTEGER REFERENCES triajes(nivel),
                     prioridad INTEGER, llegada TEXT, estado TEXT CHECK (estado IN ('EN_ESPERA', 'ATENDIDO')))
                    """);
            sql.executeUpdate("""
                    CREATE TABLE atenciones (episodio_id INTEGER PRIMARY KEY REFERENCES episodios(id),
                     inicio TEXT, fin TEXT, enfermedad TEXT, receta TEXT)
                    """);
            sql.executeUpdate("""
                    CREATE TABLE reevaluaciones (id INTEGER PRIMARY KEY, episodio_id INTEGER REFERENCES episodios(id),
                     nivel_anterior INTEGER, prioridad_anterior INTEGER, nivel_nuevo INTEGER, prioridad_nueva INTEGER,
                     fecha TEXT, motivo TEXT)
                    """);
            sql.executeUpdate("INSERT INTO triajes VALUES (1), (2)");
            sql.executeUpdate("INSERT INTO motivos VALUES (101, 'Motivo de prueba', 1, 1)");
            sql.executeUpdate("INSERT INTO pacientes VALUES ('00000001', 'Caso', 'Ficticio', 25, 'Domicilio')");
            sql.executeUpdate("""
                    INSERT INTO episodios VALUES
                    (43, '00000001', 101, 1, 1, '2026-11-26T10:00:00.000000000', 'ATENDIDO'),
                    (99, '00000001', 101, 2, 1, '2026-11-27T10:00:00.000000000', 'EN_ESPERA')
                    """);
            sql.executeUpdate("""
                    INSERT INTO atenciones VALUES (43, '2026-11-26T10:05:00.000000000',
                    '2026-11-26T10:15:00.000000000', 'Ficha anterior', 'Receta anterior')
                    """);
            sql.executeUpdate("""
                    INSERT INTO reevaluaciones VALUES (1, 99, 1, 1, 2, 1,
                    '2026-11-27T10:04:00.000000000', 'Reevaluación anterior')
                    """);
        }
        var migrado = abrir();
        assertEquals(43, migrado.pacientes().consultarFicha(dni("00000001")).historial().getFirst().episodio().id());
        assertEquals("Receta anterior", migrado.pacientes().consultarFicha(dni("00000001")).historial().getFirst().receta());
        assertEquals(99, migrado.triaje().pendientes().getFirst().id());
        assertEquals("Reevaluación anterior", migrado.triaje().reevaluaciones(dni("00000001")).getFirst().motivo());
        migrado.atencion().asignar(1, 99);
        assertEquals(1, abrir().triaje().monitoreo().enAtencion());
    }
}
