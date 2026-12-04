package documentos;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import objetos.Paciente;
import objetos.Registro;
import objetos.Validacion;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import servicio.ServicioPacientes;

public final class DocumentosClinicosPdf {
    private static final String NOTA = "Sistema académico de demostración";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private DocumentosClinicosPdf() {}

    public static void expediente(Path destino, ServicioPacientes.Ficha ficha, LocalDate fechaEmision) throws IOException {
        exportar(destino, "Expediente clínico digital", pdf -> {
            paciente(pdf, ficha.paciente(), fechaEmision);
            pdf.seccion("Datos clínicos");
            pdf.campo("Antecedentes", ficha.datos().antecedentes());
            pdf.campo("Alergias", ficha.datos().alergias());
            pdf.campo("Medicamentos habituales", ficha.datos().medicamentos());
            pdf.seccion("Historial de atenciones");
            if (ficha.historial().isEmpty()) pdf.texto("Sin atenciones registradas.");
            for (Registro registro : ficha.historial()) atencion(pdf, registro);
            pdf.seccion("Reevaluaciones");
            if (ficha.reevaluaciones().isEmpty()) pdf.texto("Sin reevaluaciones registradas.");
            for (var cambio : ficha.reevaluaciones()) {
                pdf.campo("Visita " + cambio.episodioId() + " · " + FECHA.format(cambio.fecha()),
                        clasificacion(cambio.nivelAnterior(), cambio.prioridadAnterior()) + " a "
                                + clasificacion(cambio.nivelNuevo(), cambio.prioridadNueva()) + "\n" + cambio.motivo());
            }
        });
    }

    public static void constancia(Path destino, Registro registro) throws IOException {
        exportar(destino, "Constancia de atención", pdf -> {
            paciente(pdf, registro.episodio().paciente(), registro.inicio().toLocalDate());
            pdf.seccion("Atención registrada");
            atencion(pdf, registro);
        });
    }

    private static void paciente(Pagina pdf, Paciente paciente, LocalDate fechaReferencia) throws IOException {
        pdf.seccion("Identificación del paciente");
        pdf.texto(paciente.getNombre() + " " + paciente.getApellidos());
        pdf.texto(paciente.getDocumento().toString());
        String nacimiento = Validacion.mostrarNacimiento(paciente.getFechaNacimiento());
        pdf.campo("Fecha de nacimiento", nacimiento.isEmpty() ? "Fecha pendiente" : nacimiento);
        var edad = paciente.edadEn(fechaReferencia);
        if (edad.isPresent()) pdf.campo("Edad", edad.getAsInt() + " años");
        pdf.campo("Domicilio", paciente.getDomicilio());
    }

    private static void atencion(Pagina pdf, Registro registro) throws IOException {
        var visita = registro.episodio();
        pdf.campo("Visita " + visita.id(), "Llegada " + FECHA.format(visita.llegada())
                + "\nInicio " + FECHA.format(registro.inicio()) + " · Fin " + FECHA.format(registro.fin()));
        pdf.campo("Motivo de ingreso", visita.motivo().descripcion());
        String triaje = clasificacion(visita.triaje(), visita.prioridad());
        if (visita.triaje() != visita.motivo().triaje() || visita.prioridad() != visita.motivo().prioridad()) {
            triaje += " · Clasificación inicial " + clasificacion(visita.motivo().triaje(), visita.motivo().prioridad());
        }
        pdf.campo("Clasificación al atender", triaje);
        for (int i = 0; i < registro.diagnosticos().size(); i++) {
            pdf.campo("Diagnóstico " + (i + 1), registro.diagnosticos().get(i).descripcion());
        }
        pdf.campo("Receta", registro.receta());
    }

    private static String clasificacion(int nivel, int prioridad) {
        return "T" + nivel + " · P" + prioridad;
    }

    private static void exportar(Path destino, String titulo, Contenido contenido) throws IOException {
        Path archivo = destino.toAbsolutePath().normalize();
        Path temporal = Files.createTempFile(archivo.getParent(), ".triaje-", ".tmp");
        try {
            try (var documento = new PDDocument()) {
                documento.getDocumentInformation().setTitle(titulo);
                documento.getDocumentInformation().setSubject(NOTA);
                try (var pagina = new Pagina(documento, titulo)) {
                    contenido.escribir(pagina);
                }
                documento.save(temporal.toFile());
            }
            try {
                Files.move(temporal, archivo, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporal, archivo, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    @FunctionalInterface
    private interface Contenido {
        void escribir(Pagina pagina) throws IOException;
    }

    private static final class Pagina implements AutoCloseable {
        private static final PDRectangle FORMATO = PDRectangle.A4;
        private static final float MARGEN = 46;
        private static final float ANCHO = FORMATO.getWidth() - MARGEN * 2;
        private static final float LIMITE = 68;
        private static final Color PETROLEO = Color.decode("#142C3B");
        private static final Color TEXTO = Color.decode("#334155");
        private static final Color SECUNDARIO = Color.decode("#526576");
        private static final Color BORDE = Color.decode("#E2E8F0");

        private final PDDocument documento;
        private final String titulo;
        private final PDFont normal;
        private final PDFont negrita;
        private PDPageContentStream flujo;
        private float y;

        Pagina(PDDocument documento, String titulo) throws IOException {
            this.documento = documento;
            this.titulo = titulo;
            normal = fuente("Regular");
            negrita = fuente("Bold");
        }

        private PDFont fuente(String peso) throws IOException {
            try (var fuente = DocumentosClinicosPdf.class.getResourceAsStream("/interfaz/fuentes/Inter-" + peso + ".ttf")) {
                if (fuente == null) throw new IOException("No se encontró la fuente Inter " + peso);
                return PDType0Font.load(documento, fuente);
            }
        }

        void seccion(String nombre) throws IOException {
            reservar(48);
            y -= 11;
            flujo.setStrokingColor(BORDE);
            flujo.moveTo(MARGEN, y);
            flujo.lineTo(MARGEN + ANCHO, y);
            flujo.stroke();
            y -= 18;
            linea(nombre, negrita, 13, PETROLEO);
        }

        void campo(String etiqueta, String valor) throws IOException {
            reservar(34);
            linea(etiqueta, negrita, 10, PETROLEO);
            texto(valor.isBlank() ? "Sin registro" : valor);
            y -= 5;
        }

        void texto(String valor) throws IOException {
            for (String parrafo : valor.split("\\R", -1)) {
                escribirParrafo(limpiar(parrafo.replace('\t', ' ')));
            }
        }

        private String limpiar(String valor) throws IOException {
            String limpio = valor.codePoints().filter(cp -> !Character.isISOControl(cp))
                    .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
            try {
                normal.encode(limpio);
                return limpio;
            } catch (IllegalArgumentException ex) {
                var disponible = new StringBuilder();
                for (int cp : limpio.codePoints().toArray()) {
                    String caracter = new String(Character.toChars(cp));
                    try {
                        normal.encode(caracter);
                        disponible.append(caracter);
                    } catch (IllegalArgumentException sinGlifo) {
                        disponible.append('?');
                    }
                }
                return disponible.toString();
            }
        }

        private void escribirParrafo(String valor) throws IOException {
            final float tamaño = 10.5f;
            var texto = new StringBuilder();
            float ancho = 0;
            float espacio = normal.getStringWidth(" ") * tamaño / 1000;
            for (String palabra : valor.strip().split(" +")) {
                float medida = normal.getStringWidth(palabra) * tamaño / 1000;
                if (!texto.isEmpty() && ancho + espacio + medida > ANCHO) {
                    linea(texto.toString(), normal, tamaño, TEXTO);
                    texto.setLength(0);
                    ancho = 0;
                }
                if (medida > ANCHO) {
                    for (int cp : palabra.codePoints().toArray()) {
                        String caracter = new String(Character.toChars(cp));
                        float anchoCaracter = normal.getStringWidth(caracter) * tamaño / 1000;
                        if (ancho + anchoCaracter > ANCHO) {
                            linea(texto.toString(), normal, tamaño, TEXTO);
                            texto.setLength(0);
                            ancho = 0;
                        }
                        texto.append(caracter);
                        ancho += anchoCaracter;
                    }
                } else {
                    if (!texto.isEmpty()) {
                        texto.append(' ');
                        ancho += espacio;
                    }
                    texto.append(palabra);
                    ancho += medida;
                }
            }
            linea(texto.toString(), normal, tamaño, TEXTO);
        }

        private void linea(String texto, PDFont fuente, float tamaño, Color color) throws IOException {
            reservar(tamaño + 5);
            dibujar(texto, fuente, tamaño, color, MARGEN, y);
            y -= tamaño + 5;
        }

        private void reservar(float alto) throws IOException {
            if (flujo != null && y - alto >= LIMITE) return;
            close();
            var hoja = new PDPage(FORMATO);
            documento.addPage(hoja);
            flujo = new PDPageContentStream(documento, hoja);
            float arriba = FORMATO.getHeight();
            flujo.setNonStrokingColor(PETROLEO);
            flujo.addRect(0, arriba - 120, FORMATO.getWidth(), 120);
            flujo.fill();
            dibujar("TRIAJE DE EMERGENCIAS", negrita, 10, Color.WHITE, MARGEN, arriba - 40);
            dibujar(titulo, negrita, 22, Color.WHITE, MARGEN, arriba - 74);
            dibujar(NOTA, normal, 10, Color.WHITE, MARGEN, arriba - 96);
            dibujar(NOTA, normal, 9, SECUNDARIO, MARGEN, 44);
            dibujar("Página " + documento.getNumberOfPages(), normal, 9, SECUNDARIO, FORMATO.getWidth() - 90, 44);
            y = arriba - 146;
        }

        private void dibujar(String texto, PDFont fuente, float tamaño, Color color, float x, float base) throws IOException {
            if (texto.isEmpty()) return;
            flujo.beginText();
            flujo.setFont(fuente, tamaño);
            flujo.setNonStrokingColor(color);
            flujo.newLineAtOffset(x, base);
            flujo.showText(texto);
            flujo.endText();
        }

        @Override
        public void close() throws IOException {
            if (flujo != null) {
                flujo.close();
                flujo = null;
            }
        }
    }
}
