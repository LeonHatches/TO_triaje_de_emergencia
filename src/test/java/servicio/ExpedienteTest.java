package servicio;

import documentos.DocumentosClinicosPdf;
import excepciones.OperacionInvalidaException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import objetos.DatosClinicos;
import objetos.Paciente.Documento;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import static objetos.Paciente.Documento.dni;
import static org.junit.jupiter.api.Assertions.*;

class ExpedienteTest {
    private static final Documento DNI = dni("00000001");
    @TempDir Path temporal;

    private record Sistema(ServicioPacientes pacientes, ServicioTriaje triaje, ServicioAtencion atencion) {}

    private Path archivo() { return temporal.resolve("expediente.sqlite"); }

    private Sistema abrir() {
        var base = new BaseSQLite(archivo());
        var pacientes = new PacientesSQLite(base);
        var atencion = new AtencionesSQLite(base);
        var triaje = new TriajeSQLite(base);
        var eventos = new EventosTriaje();
        var reloj = Clock.fixed(Instant.parse("2026-11-27T14:30:00Z"), ZoneOffset.UTC);
        return new Sistema(new ServicioPacientes(pacientes, atencion, triaje),
                new ServicioTriaje(pacientes, triaje, referencia -> new ColaAtencionTreap(PrioridadTriaje.porUrgencia(referencia)), eventos, reloj),
                new ServicioAtencion(atencion, eventos, reloj));
    }

    private long ingresar(Sistema app) {
        app.triaje().registrar("Paciente", "Ficticio", "28/11/2004", "Dirección ficticia", DNI, 301);
        return app.triaje().pendientes().getFirst().id();
    }

    @Test
    void conservaYEditaDatosClinicosSinDuplicarElHistorial() {
        var app = abrir();
        long id = ingresar(app);
        assertEquals(DatosClinicos.VACIOS, app.pacientes().consultarFicha(DNI).datos());
        assertThrows(OperacionInvalidaException.class,
                () -> app.pacientes().guardarDatosClinicos(dni("00000002"), DatosClinicos.VACIOS));
        app.pacientes().guardarDatosClinicos(DNI, new DatosClinicos("  Antecedente de prueba ", " Alergia ficticia ", "Medicación A"));
        app.triaje().reevaluar(id, 2, 1, "Cambio académico");
        app.atencion().finalizar(app.atencion().asignar(1, id), "Afección ficticia", "Indicaciones ficticias");

        var reabierto = abrir();
        var ficha = reabierto.pacientes().consultarFicha(DNI);
        assertEquals(new DatosClinicos("Antecedente de prueba", "Alergia ficticia", "Medicación A"), ficha.datos());
        assertEquals(id, ficha.historial().getFirst().episodio().id());
        assertEquals(id, ficha.reevaluaciones().getFirst().episodioId());
        assertEquals("Cambio académico", ficha.reevaluaciones().getFirst().motivo());

        reabierto.pacientes().guardarDatosClinicos(DNI, new DatosClinicos("Otro antecedente", "", "Medicación B"));
        var editado = abrir().pacientes().consultarFicha(DNI);
        assertEquals(new DatosClinicos("Otro antecedente", "", "Medicación B"), editado.datos());
        assertEquals(ficha.historial(), editado.historial());
        assertEquals(ficha.reevaluaciones(), editado.reevaluaciones());
    }

    @Test
    void migraV2YV3ConAtencionAbiertaYRespaldaSinInventarFecha() throws Exception {
        for (int version : new int[]{2, 3}) {
            if (Files.exists(archivo())) Files.delete(archivo());
            crearBaseAnterior(version);
            var migrada = abrir();
            var asignacion = migrada.atencion().reanudar(2, 7);
            assertEquals(DNI, asignacion.episodio().paciente().getDocumento());
            var ficha = migrada.pacientes().consultarFicha(DNI);
            assertNull(ficha.paciente().getFechaNacimiento());
            assertTrue(ficha.paciente().edadEn(LocalDate.of(2026, 11, 27)).isEmpty());
            assertEquals(version == 3 ? "Alergia anterior" : "", ficha.datos().alergias());
            try (var archivos = Files.list(temporal)) {
                var copias = archivos.filter(p -> p.getFileName().toString().endsWith(".bak")).toList();
                assertEquals(version - 1, copias.size());
                boolean tieneEsquemaAnterior = false;
                for (var copia : copias) {
                    try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + copia.toUri().toASCIIString());
                         var sql = conexion.createStatement();
                         var fila = sql.executeQuery("PRAGMA user_version")) {
                        tieneEsquemaAnterior |= fila.getInt(1) == version;
                    }
                }
                assertTrue(tieneEsquemaAnterior);
            }
            migrada.triaje().completarNacimiento(DNI, "29/02/2000");
            assertThrows(OperacionInvalidaException.class,
                    () -> migrada.triaje().completarNacimiento(DNI, "28/02/2000"));
            assertEquals(LocalDate.of(2000, 2, 29), abrir().pacientes().consultarFicha(DNI).paciente().getFechaNacimiento());
            migrada.atencion().finalizar(asignacion, "Afección migrada", "Receta migrada");
            assertEquals("Receta migrada", abrir().pacientes().consultarFicha(DNI).historial().getFirst().receta());
        }
    }

    private void crearBaseAnterior(int version) throws Exception {
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + archivo().toUri().toASCIIString());
             var sql = conexion.createStatement()) {
            sql.execute("CREATE TABLE pacientes(dni TEXT PRIMARY KEY, nombre TEXT, apellidos TEXT, edad INTEGER, domicilio TEXT)");
            sql.execute("CREATE TABLE puestos(numero INTEGER PRIMARY KEY)");
            sql.execute("CREATE TABLE triajes(nivel INTEGER PRIMARY KEY)");
            sql.execute("""
                    CREATE TABLE motivos(codigo INTEGER PRIMARY KEY, descripcion TEXT, nivel INTEGER, prioridad INTEGER)
                    """);
            sql.execute("INSERT INTO triajes VALUES (3)");
            sql.execute("INSERT INTO motivos VALUES (301, 'Motivo anterior', 3, 1)");
            sql.execute("""
                    CREATE TABLE episodios(id INTEGER PRIMARY KEY, dni TEXT REFERENCES pacientes(dni),
                        motivo_codigo INTEGER, nivel INTEGER, prioridad INTEGER, llegada TEXT,
                        estado TEXT, puesto INTEGER, inicio_atencion TEXT)
                    """);
            sql.execute("INSERT INTO pacientes VALUES ('00000001', 'Paciente', 'Ficticio', 22, 'Domicilio')");
            sql.execute("INSERT INTO puestos VALUES (1), (2)");
            sql.execute("""
                    INSERT INTO episodios VALUES (7, '00000001', 301, 3, 1,
                        '2026-11-27T14:00:00.000000000', 'EN_ATENCION', 2, '2026-11-27T14:20:00.000000000')
                    """);
            if (version == 3) {
                sql.execute("CREATE TABLE datos_clinicos(dni TEXT PRIMARY KEY, antecedentes TEXT, alergias TEXT, medicamentos TEXT)");
                sql.execute("INSERT INTO datos_clinicos VALUES ('00000001', '', 'Alergia anterior', '')");
            }
            sql.execute("PRAGMA user_version = " + version);
        }
    }

    @Test
    void exportaAmbosPdfConAcentosYContenidoDeLaVisitaCorrecta() throws Exception {
        var app = abrir();
        long id = ingresar(app);
        app.pacientes().guardarDatosClinicos(DNI, new DatosClinicos("Antecedente ficticio", "Alergia de prueba", "Medicación simulada"));
        app.triaje().reevaluar(id, 2, 1, "Reevaluación universitaria");
        String receta = "Indicaciones ficticias. " + "Texto de observación sin datos reales.\n".repeat(85)
                + "Cierre de las indicaciones.";
        app.atencion().finalizar(app.atencion().asignar(1, id), "Afección registrada", receta);
        var ficha = app.pacientes().consultarFicha(DNI);
        var expediente = temporal.resolve("expediente.pdf");
        var constancia = temporal.resolve("constancia.pdf");
        DocumentosClinicosPdf.expediente(expediente, ficha, LocalDate.of(2026, 11, 28));
        DocumentosClinicosPdf.constancia(constancia, ficha.historial().getFirst());
        assertTrue(Files.size(expediente) > 0);
        assertTrue(Files.size(constancia) > 0);
        try (var pdf = Loader.loadPDF(expediente.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(pdf.getNumberOfPages() > 1);
            assertTrue(texto.contains("Expediente clínico digital"));
            assertTrue(texto.contains("22 años"));
            assertTrue(texto.contains("Medicación simulada"));
            assertTrue(texto.contains("Alergia de prueba"));
            assertTrue(texto.contains("Antecedente ficticio"));
            assertTrue(texto.contains("Reevaluación universitaria"));
            assertTrue(texto.contains("Cierre de las indicaciones."));
        }
        try (var pdf = Loader.loadPDF(constancia.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("Constancia de atención"));
            assertTrue(texto.contains("21 años"));
            assertFalse(texto.contains("22 años"));
            assertTrue(texto.contains("Sistema académico de demostración"));
            assertTrue(texto.contains("Visita " + id));
            assertTrue(texto.contains("Llegada 27/11/2026 14:30:00"));
            assertTrue(texto.contains("Clasificación al atender"));
            assertTrue(texto.contains("T2 · P1"));
            assertTrue(texto.contains("Afección registrada"));
            assertTrue(texto.contains("Indicaciones ficticias."));
            assertFalse(texto.contains("Alergia de prueba"));
        }
        try (var archivos = Files.list(temporal)) {
            assertTrue(archivos.noneMatch(p -> p.getFileName().toString().startsWith(".triaje-")));
        }
    }
}
