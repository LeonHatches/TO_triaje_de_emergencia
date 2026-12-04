package servicio;

import documentos.DocumentosClinicosPdf;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import objetos.DatosClinicos;
import objetos.Diagnostico;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Registro;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DiagnosticosPdfTest {
    @TempDir Path temporal;

    private Paciente paciente() {
        return new Paciente("María", "Núñez", LocalDate.of(2000, 2, 29), "Dirección ficticia 123",
                new Paciente.Documento(Paciente.TipoDocumento.PASAPORTE, "AB12345"));
    }

    private Registro registro(Paciente paciente, long id, LocalDateTime llegada,
                              List<Diagnostico> diagnosticos, String receta) {
        var motivo = new Motivo(301, "Motivo ficticio de ingreso", 3, 1);
        var episodio = new PacienteTriaje(id, paciente, motivo, 3, 1, llegada, PacienteTriaje.Estado.ATENDIDO);
        return new Registro(episodio, llegada.plusMinutes(5), llegada.plusMinutes(20), diagnosticos, receta);
    }

    @Test
    void exportaTodosLosDiagnosticosEnOrdenYLaConstanciaSoloIncluyeSuAtencion() throws Exception {
        var paciente = paciente();
        var primera = registro(paciente, 17, LocalDateTime.of(2026, 12, 1, 10, 0), List.of(
                new Diagnostico("Infección respiratoria ficticia"),
                new Diagnostico("Deshidratación leve ficticia"),
                new Diagnostico("Cefalea de prueba")), "Receta general de la visita diecisiete.");
        var segunda = registro(paciente, 18, LocalDateTime.of(2026, 12, 2, 11, 0), List.of(
                new Diagnostico("Dolor lumbar ficticio"), new Diagnostico("Contusión de prueba")),
                "Receta general de la visita dieciocho.");
        var ficha = new ServicioPacientes.Ficha(paciente,
                new DatosClinicos("Antecedente previo independiente", "Alergia ficticia", "Medicación habitual"),
                List.of(segunda, primera), List.of());
        var expediente = temporal.resolve("expediente.pdf");
        var constancia = temporal.resolve("constancia.pdf");
        DocumentosClinicosPdf.expediente(expediente, ficha, LocalDate.of(2026, 12, 4));
        DocumentosClinicosPdf.constancia(constancia, primera);

        try (var pdf = Loader.loadPDF(expediente.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("María Núñez"));
            assertTrue(texto.contains("Pasaporte AB12345"));
            assertTrue(texto.contains("Antecedente previo independiente"));
            assertEquals(1, apariciones(texto, "Visita 17"));
            assertEquals(1, apariciones(texto, "Visita 18"));
            assertTrue(texto.indexOf("Visita 18") < texto.indexOf("Visita 17"));
            for (var registro : ficha.historial()) {
                for (var diagnostico : registro.diagnosticos()) {
                    assertEquals(1, apariciones(texto, diagnostico.descripcion()));
                }
                assertEquals(1, apariciones(texto, registro.receta()));
            }
        }
        try (var pdf = Loader.loadPDF(constancia.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("Diagnóstico 1"));
            assertTrue(texto.contains("Diagnóstico 2"));
            assertTrue(texto.contains("Diagnóstico 3"));
            int posicion = -1;
            for (var diagnostico : primera.diagnosticos()) {
                int siguiente = texto.indexOf(diagnostico.descripcion());
                assertTrue(siguiente > posicion);
                posicion = siguiente;
            }
            assertTrue(texto.contains("Llegada 01/12/2026 10:00:00"));
            assertTrue(texto.contains("Inicio 01/12/2026 10:05:00"));
            assertTrue(texto.contains("Fin 01/12/2026 10:20:00"));
            assertTrue(texto.contains("T3 · P1"));
            assertTrue(texto.contains(primera.receta()));
            assertFalse(texto.contains("Visita 18"));
            assertFalse(texto.contains(segunda.receta()));
            assertFalse(texto.contains("Antecedente previo independiente"));
            segunda.diagnosticos().forEach(d -> assertFalse(texto.contains(d.descripcion())));
        }
    }

    @Test
    void conservaTextosLargosAcentosYFinalesDeContenidoAlCambiarDePagina() throws Exception {
        var paciente = paciente();
        String palabraLarga = "ABCDEFGHIJKLMNOPQRSTUVWXYZ".repeat(12);
        String descripcion = "Inicio del diagnóstico extenso: ¿náuseas? Niño, presión y temperatura de 38 °C.\n"
                + "Seguimiento ficticio de síntomas y observación académica, sin datos reales. ".repeat(45)
                + "\n" + palabraLarga + "\nCierre del diagnóstico extenso.";
        String receta = "Receta general de demostración.\n"
                + "Observación académica, sin datos reales.\n".repeat(18)
                + "Cierre de la receta general.";
        var registro = registro(paciente, 29, LocalDateTime.of(2026, 12, 3, 8, 0), List.of(
                new Diagnostico(descripcion), new Diagnostico("Segundo diagnóstico: evaluación ficticia."),
                new Diagnostico("Tercer diagnóstico: revisión de prueba.")), receta);
        var ficha = new ServicioPacientes.Ficha(paciente, DatosClinicos.VACIOS, List.of(registro), List.of());
        var expediente = temporal.resolve("expediente-largo.pdf");
        var constancia = temporal.resolve("constancia-larga.pdf");
        DocumentosClinicosPdf.expediente(expediente, ficha, LocalDate.of(2026, 12, 4));
        DocumentosClinicosPdf.constancia(constancia, registro);

        for (var archivo : List.of(expediente, constancia)) {
            assertTrue(Files.size(archivo) > 0);
            try (var pdf = Loader.loadPDF(archivo.toFile())) {
                String texto = new PDFTextStripper().getText(pdf);
                assertTrue(pdf.getNumberOfPages() > 1);
                assertTrue(texto.contains("¿náuseas? Niño, presión y temperatura de 38 °C."));
                assertTrue(texto.contains("Cierre del diagnóstico extenso."));
                assertTrue(texto.contains("Segundo diagnóstico: evaluación ficticia."));
                assertTrue(texto.contains("Tercer diagnóstico: revisión de prueba."));
                assertTrue(texto.contains("Cierre de la receta general."));
                String cuerpo = texto.replace("TRIAJE DE EMERGENCIAS", "")
                        .replace("Expediente clínico digital", "").replace("Constancia de atención", "")
                        .replace("Sistema académico de demostración", "").replaceAll("Página \\d+", "");
                assertTrue(cuerpo.replaceAll("\\s", "").contains(palabraLarga));
                var extractor = new PDFTextStripper();
                extractor.setStartPage(pdf.getNumberOfPages());
                extractor.setEndPage(pdf.getNumberOfPages());
                assertTrue(extractor.getText(pdf).contains(archivo.equals(constancia)
                        ? "Cierre de la receta general." : "Sin reevaluaciones registradas."));
                for (int pagina = 1; pagina <= pdf.getNumberOfPages(); pagina++) {
                    extractor.setStartPage(pagina);
                    extractor.setEndPage(pagina);
                    assertTrue(extractor.getText(pdf).contains("Página " + pagina));
                }
            }
        }
        try (var archivos = Files.list(temporal)) {
            assertTrue(archivos.noneMatch(p -> p.getFileName().toString().startsWith(".triaje-")));
        }
    }

    private int apariciones(String texto, String fragmento) {
        return texto.split(java.util.regex.Pattern.quote(fragmento), -1).length - 1;
    }
}
