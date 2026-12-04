package persistencia;

import java.sql.SQLException;
import java.sql.Statement;

/** Se ejecuta dentro de la transacción de inicialización y conserva el texto legado íntegro. */
final class MigracionDiagnosticos {
    private MigracionDiagnosticos() {}

    static void aplicar(Statement sql, int version) throws SQLException {
        if (version >= 5) return;
        sql.executeUpdate("""
                CREATE TABLE diagnosticos_atencion (
                    episodio_id INTEGER NOT NULL REFERENCES atenciones(episodio_id),
                    orden INTEGER NOT NULL CHECK (orden >= 1),
                    descripcion TEXT NOT NULL CHECK (length(trim(descripcion)) > 0),
                    PRIMARY KEY (episodio_id, orden)
                )
                """);
        sql.executeUpdate("""
                INSERT INTO diagnosticos_atencion(episodio_id, orden, descripcion)
                SELECT episodio_id, 1, enfermedad FROM atenciones
                """);
        try (var fila = sql.executeQuery("""
                SELECT 1 FROM atenciones a LEFT JOIN diagnosticos_atencion d ON d.episodio_id = a.episodio_id
                WHERE d.orden IS NULL OR d.orden <> 1 OR d.descripcion <> a.enfermedad LIMIT 1
                """)) {
            if (fila.next()) throw new SQLException("No se pudieron conservar los diagnósticos anteriores.");
        }
        sql.executeUpdate("ALTER TABLE atenciones DROP COLUMN enfermedad");
        try (var fila = sql.executeQuery("PRAGMA foreign_key_check")) {
            if (fila.next()) throw new SQLException("La migración encontró referencias inválidas en " + fila.getString(1));
        }
        sql.execute("PRAGMA user_version = 5");
    }
}
