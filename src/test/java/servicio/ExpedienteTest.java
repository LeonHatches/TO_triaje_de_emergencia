package servicio;

import documentos.DocumentosClinicosPdf;
import excepciones.OperacionInvalidaException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import objetos.DatosClinicos;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import persistencia.AtencionesSQLite;
import persistencia.BaseSQLite;
import persistencia.PacientesSQLite;
import persistencia.TriajeSQLite;
import static org.junit.jupiter.api.Assertions.*;

class ExpedienteTest {
    private static final String DNI = "00000001";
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
        app.triaje().registrar("Paciente", "Ficticio", "22", "Dirección ficticia", DNI, 301);
        return app.triaje().pendientes().getFirst().id();
    }

    @Test
    void conservaYEditaDatosClinicosSinDuplicarElHistorial() {
        var app = abrir();
        long id = ingresar(app);
        assertEquals(DatosClinicos.VACIOS, app.pacientes().consultarFicha(DNI).datos());
        assertThrows(OperacionInvalidaException.class,
                () -> app.pacientes().guardarDatosClinicos("00000002", DatosClinicos.VACIOS));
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
    void migraDatosClinicosSobreUnaBaseConAtencionesAbiertas() throws Exception {
        var original = abrir();
        long id = ingresar(original);
        var asignacion = original.atencion().asignar(2, id);
        try (var conexion = DriverManager.getConnection("jdbc:sqlite:" + archivo().toUri().toASCIIString());
             var sql = conexion.createStatement()) {
            sql.executeUpdate("DROP TABLE datos_clinicos");
            sql.execute("PRAGMA user_version = 2");
        }

        var migrada = abrir();
        assertEquals(asignacion, migrada.atencion().reanudar(2, id));
        assertEquals(DatosClinicos.VACIOS, migrada.pacientes().consultarFicha(DNI).datos());
        migrada.pacientes().guardarDatosClinicos(DNI, new DatosClinicos("", "Prueba", ""));
        assertEquals("Prueba", abrir().pacientes().consultarFicha(DNI).datos().alergias());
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
        DocumentosClinicosPdf.expediente(expediente, ficha);
        DocumentosClinicosPdf.constancia(constancia, ficha.historial().getFirst());
        assertTrue(Files.size(expediente) > 0);
        assertTrue(Files.size(constancia) > 0);
        try (var pdf = Loader.loadPDF(expediente.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(pdf.getNumberOfPages() > 1);
            assertTrue(texto.contains("Expediente clínico digital"));
            assertTrue(texto.contains("Medicación simulada"));
            assertTrue(texto.contains("Alergia de prueba"));
            assertTrue(texto.contains("Antecedente ficticio"));
            assertTrue(texto.contains("Reevaluación universitaria"));
            assertTrue(texto.contains("Cierre de las indicaciones."));
        }
        try (var pdf = Loader.loadPDF(constancia.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("Constancia de atención"));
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
