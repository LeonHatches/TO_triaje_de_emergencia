package persistencia;

import java.sql.SQLException;
import java.sql.Statement;

final class MigracionPuestos {
    private static final int VERSION = 2;

    private MigracionPuestos() {}

    static void aplicar(Statement sql) throws SQLException {
        int version;
        try (var fila = sql.executeQuery("PRAGMA user_version")) {
            version = fila.getInt(1);
        }
        if (version == VERSION) return;
        if (version > VERSION) throw new SQLException("La base requiere una versión posterior del sistema.");

        sql.executeUpdate("""
                CREATE TABLE puestos (
                    numero INTEGER PRIMARY KEY CHECK (numero BETWEEN 1 AND 20)
                )
                """);
        sql.executeUpdate("INSERT INTO puestos(numero) VALUES (1), (2)");
        sql.executeUpdate("""
                CREATE TABLE episodios_nuevos (
                    id INTEGER PRIMARY KEY,
                    dni TEXT NOT NULL REFERENCES pacientes(dni),
                    motivo_codigo INTEGER NOT NULL REFERENCES motivos(codigo),
                    nivel INTEGER NOT NULL REFERENCES triajes(nivel),
                    prioridad INTEGER NOT NULL CHECK (prioridad > 0),
                    llegada TEXT NOT NULL,
                    estado TEXT NOT NULL CHECK (estado IN ('EN_ESPERA', 'EN_ATENCION', 'ATENDIDO')),
                    puesto INTEGER REFERENCES puestos(numero),
                    inicio_atencion TEXT,
                    CHECK ((estado = 'EN_ATENCION' AND puesto IS NOT NULL
                            AND inicio_atencion IS NOT NULL AND inicio_atencion >= llegada)
                        OR (estado <> 'EN_ATENCION' AND puesto IS NULL AND inicio_atencion IS NULL))
                )
                """);
        sql.executeUpdate("""
                INSERT INTO episodios_nuevos(id, dni, motivo_codigo, nivel, prioridad, llegada, estado)
                SELECT id, dni, motivo_codigo, nivel, prioridad, llegada, estado FROM episodios
                """);
        sql.executeUpdate("DROP TABLE episodios");
        sql.executeUpdate("ALTER TABLE episodios_nuevos RENAME TO episodios");
        sql.executeUpdate("CREATE INDEX episodios_por_dni ON episodios(dni)");
        sql.executeUpdate("""
                CREATE UNIQUE INDEX episodio_activo_por_dni
                ON episodios(dni) WHERE estado IN ('EN_ESPERA', 'EN_ATENCION')
                """);
        sql.executeUpdate("""
                CREATE UNIQUE INDEX episodio_activo_por_puesto
                ON episodios(puesto) WHERE puesto IS NOT NULL
                """);
        try (var fila = sql.executeQuery("PRAGMA foreign_key_check")) {
            if (fila.next()) throw new SQLException("La migración encontró referencias inválidas en " + fila.getString(1));
        }
        sql.execute("PRAGMA user_version = " + VERSION);
    }
}
