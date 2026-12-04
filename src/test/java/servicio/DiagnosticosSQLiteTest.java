package servicio;

import excepciones.OperacionInvalidaException;
import excepciones.PersistenciaException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import objetos.BancoMotivos;
import objetos.DatosClinicos;
import objetos.Diagnostico;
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

class DiagnosticosSQLiteTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-04T10:20:00Z"), ZoneOffset.UTC);
    private static final String TEXTO_ANTERIOR = "Diagnóstico anterior A; diagnóstico B,\ntexto libre que no debe dividirse";
    @TempDir Path temporal;

    private record Sistema(ServicioPacientes pacientes, ServicioTriaje triaje,
                           ServicioAtencion atencion, EventosTriaje eventos) {}

    private Path archivo() { return temporal.resolve("diagnósticos de prueba.sqlite"); }

    private Sistema abrir() {
        var base = new BaseSQLite(archivo());
        var pacientes = new PacientesSQLite(base);
        var atenciones = new AtencionesSQLite(base);
        var triaje = new TriajeSQLite(base);
        var eventos = new EventosTriaje();
        return new Sistema(new ServicioPacientes(pacientes, atenciones, triaje),
                new ServicioTriaje(pacientes, triaje,
                        referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, RELOJ),
                new ServicioAtencion(atenciones, eventos, RELOJ), eventos);
    }

    private PuestoAtencion ingresar(Sistema app) {
        app.triaje().registrar("Paciente", "Ficticio", "01/01/2000", "Laboratorio", dni("00000001"), 301);
        return app.atencion().asignar(1, app.triaje().pendientes().getFirst().id());
    }

    @Test
    void conservaUnaYVariasAfeccionesEnAtencionesDistintasSinDuplicarHistorial() throws Exception {
        var app = abrir();
        var primera = ingresar(app);
        var datos = new DatosClinicos("Antecedente previo", "Alergia previa", "Medicación habitual");
        app.pacientes().guardarDatosClinicos(dni("00000001"), datos);
        var diagnosticoUnico = List.of(new Diagnostico("Afección de la primera visita"));
        app.atencion().finalizar(primera, diagnosticoUnico, "Receta de la primera visita");

        app.triaje().encolar(dni("00000001"), 302);
        var segunda = app.atencion().asignar(1, app.triaje().pendientes().getFirst().id());
        var diagnosticos = List.of(new Diagnostico("Diagnóstico principal"),
                new Diagnostico("Segunda afección"), new Diagnostico("Tercer hallazgo"));
        app.atencion().finalizar(segunda, diagnosticos, "Receta general de la segunda visita");

        var ficha = abrir().pacientes().consultarFicha(dni("00000001"));
        assertEquals(2, ficha.historial().size());
        assertEquals(List.of(segunda.episodio().id(), primera.episodio().id()),
                ficha.historial().stream().map(r -> r.episodio().id()).toList());
        assertEquals(diagnosticos, ficha.historial().getFirst().diagnosticos());
        assertEquals(diagnosticoUnico, ficha.historial().getLast().diagnosticos());
        assertEquals("Receta general de la segunda visita", ficha.historial().getFirst().receta());
        assertEquals("Receta de la primera visita", ficha.historial().getLast().receta());
        assertEquals(datos, ficha.datos(), "Los diagnósticos no deben convertirse en antecedentes");
        assertEquals(2, numero(archivo(), "SELECT COUNT(*) FROM atenciones"));
        assertEquals(4, numero(archivo(), "SELECT COUNT(*) FROM diagnosticos_atencion"));
        assertTrue(abrir().atencion().puestos().stream().noneMatch(PuestoAtencion::ocupado));
    }

    @Test
    void migraV4ConservaDatosYTextoCompletoRespaldaYNoRepiteLaMigracion() throws Exception {
        crearV4();
        var datosAntes = datosConservados(archivo());
        var atencionesAntes = filas(archivo(), "SELECT * FROM atenciones ORDER BY episodio_id");
        var migrado = abrir();

        assertEquals(5, numero(archivo(), "PRAGMA user_version"));
        assertEquals(datosAntes, datosConservados(archivo()));
        assertEquals(0, numero(archivo(), "SELECT COUNT(*) FROM pragma_table_info('atenciones') WHERE name = 'enfermedad'"));
        assertEquals(List.of(List.of("11", "1", TEXTO_ANTERIOR), List.of("12", "1", "Otra afección histórica")),
                filas(archivo(), "SELECT episodio_id, orden, descripcion FROM diagnosticos_atencion ORDER BY episodio_id, orden"));
        assertTrue(filas(archivo(), "PRAGMA foreign_key_check").isEmpty());
        assertEquals("ok", filas(archivo(), "PRAGMA integrity_check").getFirst().getFirst());

        var historial = migrado.pacientes().consultarFicha(dni("00000001")).historial();
        assertEquals(2, historial.size());
        assertEquals(List.of(new Diagnostico("Otra afección histórica")), historial.getFirst().diagnosticos());
        assertEquals(List.of(new Diagnostico(TEXTO_ANTERIOR)), historial.getLast().diagnosticos());
        assertEquals(LocalDateTime.of(2026, 12, 3, 10, 5), historial.getLast().inicio());
        assertEquals(LocalDateTime.of(2026, 12, 3, 10, 30), historial.getLast().fin());
        assertEquals("Receta histórica A", historial.getLast().receta());
        assertEquals(13, migrado.atencion().reanudar(1, 13).episodio().id());
        assertEquals(21, migrado.triaje().pendientes().getFirst().id());

        var copias = respaldos();
        assertEquals(1, copias.size());
        var copia = copias.getFirst();
        assertTrue(copia.getFileName().toString().contains(".antes-v5-"));
        assertEquals(4, numero(copia, "PRAGMA user_version"));
        assertEquals(datosAntes, datosConservados(copia));
        assertEquals(atencionesAntes, filas(copia, "SELECT * FROM atenciones ORDER BY episodio_id"));
        assertEquals(0, numero(copia, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'diagnosticos_atencion'"));

        for (int i = 0; i < 3; i++) {
            assertEquals(historial, abrir().pacientes().consultarFicha(dni("00000001")).historial());
            assertEquals(2, numero(archivo(), "SELECT COUNT(*) FROM diagnosticos_atencion"));
        }
        assertEquals(copias, respaldos());
        assertThrows(SQLException.class, () -> ejecutar("""
                INSERT INTO diagnosticos_atencion(episodio_id, orden, descripcion)
                VALUES (999999, 1, 'Sin atención relacionada')
                """));
    }

    @Test
    void revierteTodosLosDiagnosticosYConservaElPuestoSiFallaLaSegundaInsercion() throws Exception {
        var app = abrir();
        var eventos = new ArrayList<EventosTriaje.Evento>();
        app.eventos().suscribir(eventos::add);
        var asignacion = ingresar(app);
        var eventosAntes = List.copyOf(eventos);
        var diagnosticos = List.of(new Diagnostico("Primero"), new Diagnostico("Segundo"), new Diagnostico("Tercero"));
        ejecutar("""
                CREATE TRIGGER fallar_segundo_diagnostico BEFORE INSERT ON diagnosticos_atencion
                WHEN NEW.orden = 2 BEGIN SELECT RAISE(ABORT, 'Fallo de diagnóstico simulado'); END
                """);

        assertThrows(PersistenciaException.class,
                () -> app.atencion().finalizar(asignacion, diagnosticos, "Indicaciones generales"));
        assertEquals(0, numero(archivo(), "SELECT COUNT(*) FROM atenciones"));
        assertEquals(0, numero(archivo(), "SELECT COUNT(*) FROM diagnosticos_atencion"));
        assertEquals(asignacion, app.atencion().reanudar(1, asignacion.episodio().id()));
        assertEquals(PacienteTriaje.Estado.EN_ATENCION, abrir().atencion().puestos().getFirst().episodio().estado());
        assertTrue(app.pacientes().consultarFicha(dni("00000001")).historial().isEmpty());
        assertEquals(eventosAntes, eventos, "No se publica finalización cuando la transacción falla");

        ejecutar("DROP TRIGGER fallar_segundo_diagnostico");
        app.atencion().finalizar(asignacion, diagnosticos, "Indicaciones generales");
        assertEquals(diagnosticos, abrir().pacientes().consultarFicha(dni("00000001")).historial().getFirst().diagnosticos());
        assertFalse(app.atencion().puestos().getFirst().ocupado());
        assertEquals(EventosTriaje.Tipo.ATENCION_FINALIZADA, eventos.getLast().tipo());
    }

    @Test
    void dosFinalizacionesConcurrentesGuardanSoloUnConjuntoCompletoDeDiagnosticos() throws Exception {
        var primera = abrir();
        var segunda = abrir();
        var asignacion = ingresar(primera);
        var a = List.of(new Diagnostico("A principal"), new Diagnostico("A secundario"));
        var b = List.of(new Diagnostico("B principal"), new Diagnostico("B secundario"), new Diagnostico("B tercero"));
        var salida = new CountDownLatch(1);
        boolean ganoA;
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var intentoA = hilos.submit(finalizar(primera, asignacion, a, "Receta A", salida));
            var intentoB = hilos.submit(finalizar(segunda, asignacion, b, "Receta B", salida));
            salida.countDown();
            ganoA = intentoA.get(8, TimeUnit.SECONDS);
            assertNotEquals(ganoA, intentoB.get(8, TimeUnit.SECONDS));
        }
        var historial = abrir().pacientes().consultarFicha(dni("00000001")).historial();
        assertEquals(1, historial.size());
        assertEquals(ganoA ? a : b, historial.getFirst().diagnosticos());
        assertEquals(ganoA ? "Receta A" : "Receta B", historial.getFirst().receta());
        assertEquals(1, numero(archivo(), "SELECT COUNT(*) FROM atenciones"));
        assertEquals(ganoA ? a.size() : b.size(), numero(archivo(), "SELECT COUNT(*) FROM diagnosticos_atencion"));
        assertTrue(abrir().atencion().puestos().stream().noneMatch(PuestoAtencion::ocupado));
    }

    @Test
    void unFalloAlRetirarLaColumnaAntiguaRevierteLaMigracionCompleta() throws Exception {
        crearV4();
        ejecutar("CREATE VIEW diagnostico_legacy AS SELECT episodio_id, enfermedad FROM atenciones");
        var datosAntes = datosConservados(archivo());
        var atencionesAntes = filas(archivo(), "SELECT * FROM atenciones ORDER BY episodio_id");

        assertThrows(PersistenciaException.class, this::abrir);
        assertEquals(4, numero(archivo(), "PRAGMA user_version"));
        assertEquals(datosAntes, datosConservados(archivo()));
        assertEquals(atencionesAntes, filas(archivo(), "SELECT * FROM atenciones ORDER BY episodio_id"));
        assertEquals(0, numero(archivo(), "SELECT COUNT(*) FROM sqlite_master WHERE name = 'diagnosticos_atencion'"));
        assertEquals(TEXTO_ANTERIOR, filas(archivo(), "SELECT enfermedad FROM diagnostico_legacy WHERE episodio_id = 11")
                .getFirst().getFirst());
        assertEquals(1, respaldos().size());
        assertEquals(4, numero(respaldos().getFirst(), "PRAGMA user_version"));
    }

    @Test
    void rechazaUnaVersionPosteriorSinMigrarlaNiCrearRespaldo() throws Exception {
        crearV4();
        ejecutar("PRAGMA user_version = 6");
        assertThrows(PersistenciaException.class, this::abrir);
        assertEquals(6, numero(archivo(), "PRAGMA user_version"));
        assertEquals(1, numero(archivo(), "SELECT COUNT(*) FROM pragma_table_info('atenciones') WHERE name = 'enfermedad'"));
        assertTrue(respaldos().isEmpty());
    }

    private Callable<Boolean> finalizar(Sistema app, PuestoAtencion asignacion, List<Diagnostico> diagnosticos,
                                        String receta, CountDownLatch salida) {
        return () -> {
            salida.await();
            try {
                app.atencion().finalizar(asignacion, diagnosticos, receta);
                return true;
            } catch (OperacionInvalidaException ex) {
                return false;
            }
        };
    }

    private List<Path> respaldos() throws Exception {
        try (var archivos = Files.list(temporal)) {
            return archivos.filter(p -> p.getFileName().toString().endsWith(".bak")).sorted().toList();
        }
    }

    private void ejecutar(String consulta) throws SQLException {
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + archivo().toUri().toASCIIString());
             var sql = conexion.createStatement()) {
            sql.execute("PRAGMA foreign_keys = ON");
            sql.execute(consulta);
        }
    }

    private static int numero(Path archivo, String consulta) throws SQLException {
        return Integer.parseInt(filas(archivo, consulta).getFirst().getFirst());
    }

    private static List<List<String>> filas(Path archivo, String consulta) throws SQLException {
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + archivo.toUri().toASCIIString());
             var sql = conexion.createStatement(); var resultado = sql.executeQuery(consulta)) {
            var filas = new ArrayList<List<String>>();
            int columnas = resultado.getMetaData().getColumnCount();
            while (resultado.next()) {
                var valores = new ArrayList<String>();
                for (int i = 1; i <= columnas; i++) valores.add(resultado.getString(i));
                filas.add(valores);
            }
            return filas;
        }
    }

    private static Map<String, List<List<String>>> datosConservados(Path archivo) throws SQLException {
        var resultado = new LinkedHashMap<String, List<List<String>>>();
        for (String tabla : List.of("pacientes", "episodios", "datos_clinicos", "reevaluaciones", "puestos", "triajes", "motivos", "intervalos_reevaluacion")) {
            resultado.put(tabla, filas(archivo, "SELECT * FROM " + tabla + " ORDER BY 1"));
        }
        resultado.put("atenciones", filas(archivo, "SELECT episodio_id, inicio, fin, receta FROM atenciones ORDER BY episodio_id"));
        return resultado;
    }

    private void crearV4() throws SQLException {
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + archivo().toUri().toASCIIString());
             var sql = conexion.createStatement()) {
            sql.execute("PRAGMA foreign_keys = ON");
            sql.execute("CREATE TABLE triajes(nivel INTEGER PRIMARY KEY CHECK (nivel BETWEEN 1 AND 5))");
            sql.execute("""
                    CREATE TABLE motivos(codigo INTEGER PRIMARY KEY, descripcion TEXT NOT NULL,
                        nivel INTEGER NOT NULL REFERENCES triajes(nivel), prioridad INTEGER NOT NULL,
                        UNIQUE(nivel, prioridad))
                    """);
            sql.execute("""
                    CREATE TABLE pacientes(id INTEGER PRIMARY KEY, tipo_documento TEXT NOT NULL,
                        numero_documento TEXT NOT NULL, nombre TEXT NOT NULL, apellidos TEXT NOT NULL,
                        domicilio TEXT NOT NULL, fecha_nacimiento TEXT, UNIQUE(tipo_documento, numero_documento))
                    """);
            sql.execute("CREATE TABLE puestos(numero INTEGER PRIMARY KEY CHECK (numero BETWEEN 1 AND 20))");
            sql.execute("""
                    CREATE TABLE episodios(id INTEGER PRIMARY KEY, paciente_id INTEGER NOT NULL REFERENCES pacientes(id),
                        motivo_codigo INTEGER NOT NULL REFERENCES motivos(codigo), nivel INTEGER NOT NULL REFERENCES triajes(nivel),
                        prioridad INTEGER NOT NULL, llegada TEXT NOT NULL,
                        estado TEXT NOT NULL CHECK (estado IN ('EN_ESPERA', 'EN_ATENCION', 'ATENDIDO')),
                        puesto INTEGER REFERENCES puestos(numero), inicio_atencion TEXT,
                        CHECK ((estado = 'EN_ATENCION' AND puesto IS NOT NULL AND inicio_atencion >= llegada)
                            OR (estado <> 'EN_ATENCION' AND puesto IS NULL AND inicio_atencion IS NULL)))
                    """);
            sql.execute("CREATE UNIQUE INDEX episodio_activo_por_paciente ON episodios(paciente_id) WHERE estado IN ('EN_ESPERA','EN_ATENCION')");
            sql.execute("CREATE UNIQUE INDEX episodio_activo_por_puesto ON episodios(puesto) WHERE puesto IS NOT NULL");
            sql.execute("""
                    CREATE TABLE atenciones(episodio_id INTEGER PRIMARY KEY REFERENCES episodios(id), inicio TEXT NOT NULL,
                        fin TEXT NOT NULL CHECK (fin >= inicio), enfermedad TEXT NOT NULL CHECK (length(trim(enfermedad)) > 0),
                        receta TEXT NOT NULL CHECK (length(trim(receta)) > 0))
                    """);
            sql.execute("""
                    CREATE TABLE datos_clinicos(paciente_id INTEGER NOT NULL UNIQUE REFERENCES pacientes(id),
                        antecedentes TEXT NOT NULL, alergias TEXT NOT NULL, medicamentos TEXT NOT NULL)
                    """);
            sql.execute("""
                    CREATE TABLE reevaluaciones(id INTEGER PRIMARY KEY, episodio_id INTEGER NOT NULL REFERENCES episodios(id),
                        nivel_anterior INTEGER NOT NULL REFERENCES triajes(nivel), prioridad_anterior INTEGER NOT NULL,
                        nivel_nuevo INTEGER NOT NULL REFERENCES triajes(nivel), prioridad_nueva INTEGER NOT NULL,
                        fecha TEXT NOT NULL, motivo TEXT NOT NULL)
                    """);
            sql.execute("CREATE TABLE intervalos_reevaluacion(nivel INTEGER PRIMARY KEY REFERENCES triajes(nivel), minutos INTEGER NOT NULL)");
            sql.execute("INSERT INTO triajes VALUES (1),(2),(3),(4),(5)");
            try (var insertar = conexion.prepareStatement("INSERT INTO motivos VALUES (?,?,?,?)")) {
                for (var motivo : BancoMotivos.iniciales()) {
                    insertar.setInt(1, motivo.codigo()); insertar.setString(2, motivo.descripcion());
                    insertar.setInt(3, motivo.triaje()); insertar.setInt(4, motivo.prioridad()); insertar.addBatch();
                }
                insertar.executeBatch();
            }
            sql.execute("INSERT INTO pacientes VALUES (1,'DNI','00000001','Paciente','Anterior','Dirección previa','2000-01-01'),(2,'PASAPORTE','AB123','Otra','Persona','Otra dirección','1990-02-03')");
            sql.execute("INSERT INTO puestos VALUES (1),(2)");
            sql.execute("""
                    INSERT INTO episodios VALUES
                        (11,1,301,3,1,'2026-12-03T10:00:00.000000000','ATENDIDO',NULL,NULL),
                        (12,1,201,2,1,'2026-12-04T08:00:00.000000000','ATENDIDO',NULL,NULL),
                        (13,1,401,4,1,'2026-12-04T09:00:00.000000000','EN_ATENCION',1,'2026-12-04T09:05:00.000000000'),
                        (21,2,301,3,1,'2026-12-04T10:00:00.000000000','EN_ESPERA',NULL,NULL)
                    """);
            try (var atencion = conexion.prepareStatement("INSERT INTO atenciones VALUES(11,?,?,?,?)")) {
                atencion.setString(1, "2026-12-03T10:05:00.000000000");
                atencion.setString(2, "2026-12-03T10:30:00.000000000");
                atencion.setString(3, TEXTO_ANTERIOR);
                atencion.setString(4, "Receta histórica A");
                atencion.executeUpdate();
            }
            sql.execute("INSERT INTO atenciones VALUES (12,'2026-12-04T08:10:00.000000000','2026-12-04T08:30:00.000000000','Otra afección histórica','Receta histórica B')");
            sql.execute("INSERT INTO datos_clinicos VALUES(1,'Antecedente histórico','Alergia histórica','Medicación histórica')");
            sql.execute("INSERT INTO reevaluaciones VALUES(7,12,3,2,2,1,'2026-12-04T08:05:00.000000000','Justificación histórica')");
            sql.execute("INSERT INTO intervalos_reevaluacion VALUES(3,20)");
            sql.execute("PRAGMA user_version = 4");
        }
    }
}
