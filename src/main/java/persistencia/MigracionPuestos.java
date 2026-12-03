package persistencia;

import java.sql.SQLException;
import java.sql.Statement;

final class MigracionPuestos {
    private static final int VERSION = 2;

    private MigracionPuestos() {}

    static void aplicar(Statement sql, int version) throws SQLException {
        if (version >= VERSION) return;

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

    static void migrarIdentidad(Statement sql) throws SQLException {
        sql.executeUpdate("""
                CREATE TABLE pacientes_nuevos (
                    id INTEGER PRIMARY KEY,
                    tipo_documento TEXT NOT NULL,
                    numero_documento TEXT NOT NULL,
                    nombre TEXT NOT NULL CHECK (length(trim(nombre)) > 0),
                    apellidos TEXT NOT NULL CHECK (length(trim(apellidos)) > 0),
                    domicilio TEXT NOT NULL CHECK (length(trim(domicilio)) > 0),
                    fecha_nacimiento TEXT,
                    UNIQUE (tipo_documento, numero_documento),
                    CHECK (CASE tipo_documento
                        WHEN 'DNI' THEN length(numero_documento) = 8 AND numero_documento NOT GLOB '*[^0-9]*'
                        WHEN 'CARNET_EXTRANJERIA' THEN length(numero_documento) = 9 AND numero_documento NOT GLOB '*[^0-9]*'
                        WHEN 'PASAPORTE' THEN length(numero_documento) BETWEEN 3 AND 20
                            AND numero_documento NOT GLOB '*[^A-Z0-9]*'
                        ELSE 0 END)
                )
                """);
        sql.executeUpdate("""
                INSERT INTO pacientes_nuevos(tipo_documento, numero_documento, nombre, apellidos, domicilio)
                SELECT 'DNI', dni, nombre, apellidos, domicilio FROM pacientes
                """);
        sql.executeUpdate("""
                CREATE TABLE episodios_nuevos (
                    id INTEGER PRIMARY KEY,
                    paciente_id INTEGER NOT NULL REFERENCES pacientes(id),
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
                INSERT INTO episodios_nuevos
                SELECT e.id, p.id, e.motivo_codigo, e.nivel, e.prioridad, e.llegada, e.estado, e.puesto, e.inicio_atencion
                FROM episodios e LEFT JOIN pacientes_nuevos p ON p.numero_documento = e.dni
                """);
        sql.executeUpdate("""
                CREATE TABLE datos_clinicos_nuevos (
                    paciente_id INTEGER NOT NULL UNIQUE REFERENCES pacientes(id),
                    antecedentes TEXT NOT NULL,
                    alergias TEXT NOT NULL,
                    medicamentos TEXT NOT NULL
                )
                """);
        sql.executeUpdate("""
                INSERT INTO datos_clinicos_nuevos
                SELECT p.id, d.antecedentes, d.alergias, d.medicamentos
                FROM datos_clinicos d LEFT JOIN pacientes_nuevos p ON p.numero_documento = d.dni
                """);
        sql.executeUpdate("DROP TABLE datos_clinicos");
        sql.executeUpdate("DROP TABLE episodios");
        sql.executeUpdate("DROP TABLE pacientes");
        sql.executeUpdate("ALTER TABLE pacientes_nuevos RENAME TO pacientes");
        sql.executeUpdate("ALTER TABLE episodios_nuevos RENAME TO episodios");
        sql.executeUpdate("ALTER TABLE datos_clinicos_nuevos RENAME TO datos_clinicos");
        sql.executeUpdate("CREATE INDEX episodios_por_paciente ON episodios(paciente_id)");
        sql.executeUpdate("""
                CREATE UNIQUE INDEX episodio_activo_por_paciente
                ON episodios(paciente_id) WHERE estado IN ('EN_ESPERA', 'EN_ATENCION')
                """);
        sql.executeUpdate("""
                CREATE UNIQUE INDEX episodio_activo_por_puesto
                ON episodios(puesto) WHERE puesto IS NOT NULL
                """);
        try (var fila = sql.executeQuery("PRAGMA foreign_key_check")) {
            if (fila.next()) throw new SQLException("La migración encontró referencias inválidas en " + fila.getString(1));
        }
        sql.execute("PRAGMA user_version = 4");
    }
}
