package persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;

final class FilasSQLite {
    // Precisión fija para que el orden textual en SQLite coincida con el cronológico.
    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSSSSS");

    static final String EVALUADO = """
            COALESCE((SELECT MAX(r.fecha) FROM reevaluaciones r WHERE r.episodio_id = e.id), e.llegada)
            """.strip();

    static final String COLUMNAS_EPISODIO = """
            e.id, e.llegada, e.estado, e.nivel AS nivel_episodio, e.prioridad AS prioridad_episodio,
            p.dni, p.nombre, p.apellidos, p.edad, p.domicilio,
            m.codigo, m.descripcion, m.nivel, m.prioridad
            """ + ", " + EVALUADO + " AS evaluado ";
    static final String TABLAS_EPISODIO = """
            FROM episodios e JOIN pacientes p ON p.dni = e.dni
            JOIN motivos m ON m.codigo = e.motivo_codigo
            """;

    private FilasSQLite() {
    }

    static Paciente paciente(ResultSet fila) throws SQLException {
        return new Paciente(fila.getString("nombre"), fila.getString("apellidos"), fila.getInt("edad"),
                fila.getString("domicilio"), fila.getString("dni"));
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
