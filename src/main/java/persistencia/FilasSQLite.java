package persistencia;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import objetos.Motivo;
import objetos.Paciente.Documento;
import objetos.Paciente;
import objetos.Paciente.TipoDocumento;
import objetos.PacienteTriaje;

final class FilasSQLite {
    // Precisión fija para que el orden textual en SQLite coincida con el cronológico.
    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSSSSS");

    static final String EVALUADO = """
            COALESCE((SELECT MAX(r.fecha) FROM reevaluaciones r WHERE r.episodio_id = e.id), e.llegada)
            """.strip();

    static final String COLUMNAS_EPISODIO = """
            e.id, e.llegada, e.estado, e.nivel AS nivel_episodio, e.prioridad AS prioridad_episodio,
            p.tipo_documento, p.numero_documento, p.nombre, p.apellidos, p.fecha_nacimiento, p.domicilio,
            m.codigo, m.descripcion, m.nivel, m.prioridad
            """ + ", " + EVALUADO + " AS evaluado ";
    static final String TABLAS_EPISODIO = """
            FROM episodios e JOIN pacientes p ON p.id = e.paciente_id
            JOIN motivos m ON m.codigo = e.motivo_codigo
            """;

    private FilasSQLite() {
    }

    static Paciente paciente(ResultSet fila) throws SQLException {
        String nacimiento = fila.getString("fecha_nacimiento");
        return new Paciente(fila.getString("nombre"), fila.getString("apellidos"),
                nacimiento == null ? null : LocalDate.parse(nacimiento), fila.getString("domicilio"), documento(fila));
    }

    static Documento documento(ResultSet fila) throws SQLException {
        return new Documento(TipoDocumento.valueOf(fila.getString("tipo_documento")), fila.getString("numero_documento"));
    }

    static void fijarDocumento(PreparedStatement sql, int posicion, Documento documento) throws SQLException {
        sql.setString(posicion, documento.tipo().name());
        sql.setString(posicion + 1, documento.numero());
    }

    static Motivo motivo(ResultSet fila) throws SQLException {
        return new Motivo(fila.getInt("codigo"), fila.getString("descripcion"),
                fila.getInt("nivel"), fila.getInt("prioridad"));
    }

    static PacienteTriaje episodio(ResultSet fila) throws SQLException {
        return new PacienteTriaje(fila.getLong("id"), paciente(fila), motivo(fila),
                fila.getInt("nivel_episodio"), fila.getInt("prioridad_episodio"),
                LocalDateTime.parse(fila.getString("llegada"), FECHA),
                PacienteTriaje.Estado.valueOf(fila.getString("estado")),
                LocalDateTime.parse(fila.getString("evaluado"), FECHA));
    }
}
