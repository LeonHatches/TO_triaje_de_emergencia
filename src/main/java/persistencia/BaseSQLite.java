package persistencia;

import excepciones.PersistenciaException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import objetos.BancoMotivos;
import org.sqlite.SQLiteConfig;

public final class BaseSQLite {
    private static final int VERSION = 5;
    private final String url;

    public BaseSQLite(Path archivo) {
        var ruta = archivo.toAbsolutePath().normalize();
        try {
            Files.createDirectories(ruta.getParent());
        } catch (IOException ex) {
            throw new PersistenciaException("No se pudo preparar la carpeta de datos.", ex);
        }
        url = "jdbc:sqlite:" + ruta.toUri().toASCIIString();
        inicializar(ruta);
    }

    private Connection conectar() throws SQLException {
        var configuracion = new SQLiteConfig();
        configuracion.enforceForeignKeys(true);
        configuracion.setBusyTimeout(1500);
        configuracion.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        return DriverManager.getConnection(url, configuracion.toProperties());
    }

    <T> T consultar(OperacionSQL<T> operacion) {
        try (var conexion = conectar()) {
            return operacion.ejecutar(conexion);
        } catch (SQLException ex) {
            throw new PersistenciaException("No se pudo acceder a los datos del sistema.", ex);
        }
    }

    <T> T transaccion(OperacionSQL<T> operacion) {
        return consultar(conexion -> transaccion(conexion, operacion));
    }

    private <T> T transaccion(Connection conexion, OperacionSQL<T> operacion) throws SQLException {
        conexion.setAutoCommit(false);
        // La conexión se cierra al salir. El COMMIT de JDBC abriría otra transacción IMMEDIATE.
        try (var cierre = conexion.createStatement()) {
            try {
                T resultado = operacion.ejecutar(conexion);
                cierre.execute("COMMIT");
                return resultado;
            } catch (SQLException | RuntimeException ex) {
                try {
                    cierre.execute("ROLLBACK");
                } catch (SQLException reversa) {
                    ex.addSuppressed(reversa);
                }
                throw ex;
            }
        }
    }

    private void inicializar(Path ruta) {
        boolean existente = Files.exists(ruta);
        consultar(conexion -> {
            // Las migraciones anteriores a v4 reconstruyen la tabla referenciada por atenciones.
            try (var sql = conexion.createStatement()) {
                int version = version(sql);
                if (version > VERSION) throw new SQLException("La base requiere una versión posterior del sistema.");
                if (version < VERSION) {
                    if (existente) respaldar(conexion, ruta);
                    if (version < 4) sql.execute("PRAGMA foreign_keys = OFF");
                }
            }
            return transaccion(conexion, this::prepararEsquema);
        });
    }

    private static int version(Statement sql) throws SQLException {
        try (var fila = sql.executeQuery("PRAGMA user_version")) {
            return fila.getInt(1);
        }
    }

    private static void respaldar(Connection conexion, Path ruta) throws SQLException {
        Path copia = null;
        try {
            // SQLite incluye los datos confirmados aunque todavía estén en el WAL.
            copia = Files.createTempFile(ruta.getParent(), ruta.getFileName() + ".antes-v" + VERSION + "-", ".bak");
            try (var guardar = conexion.prepareStatement("VACUUM INTO ?")) {
                guardar.setString(1, copia.toString());
                guardar.execute();
            }
        } catch (IOException | SQLException ex) {
            if (copia != null) {
                try {
                    Files.deleteIfExists(copia);
                } catch (IOException limpieza) {
                    ex.addSuppressed(limpieza);
                }
            }
            throw new SQLException("No se pudo respaldar la base antes de migrar.", ex);
        }
    }

    private Void prepararEsquema(Connection conexion) throws SQLException {
        try (var sql = conexion.createStatement()) {
            int version = version(sql);
            if (version > VERSION) throw new SQLException("La base requiere una versión posterior del sistema.");
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS triajes (
                        nivel INTEGER PRIMARY KEY CHECK (nivel BETWEEN 1 AND 5)
                    )
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS motivos (
                        codigo INTEGER PRIMARY KEY CHECK (codigo > 0),
                        descripcion TEXT NOT NULL CHECK (length(trim(descripcion)) > 0),
                        nivel INTEGER NOT NULL REFERENCES triajes(nivel),
                        prioridad INTEGER NOT NULL CHECK (prioridad > 0),
                        UNIQUE (nivel, prioridad)
                    )
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pacientes (
                        dni TEXT PRIMARY KEY NOT NULL CHECK (
                            length(dni) = 8 AND dni NOT GLOB '*[^0-9]*'
                        ),
                        nombre TEXT NOT NULL CHECK (length(trim(nombre)) > 0),
                        apellidos TEXT NOT NULL CHECK (length(trim(apellidos)) > 0),
                        edad INTEGER NOT NULL CHECK (edad BETWEEN 0 AND 130),
                        domicilio TEXT NOT NULL CHECK (length(trim(domicilio)) > 0)
                    )
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS episodios (
                        id INTEGER PRIMARY KEY,
                        dni TEXT NOT NULL REFERENCES pacientes(dni),
                        motivo_codigo INTEGER NOT NULL REFERENCES motivos(codigo),
                        nivel INTEGER NOT NULL REFERENCES triajes(nivel),
                        prioridad INTEGER NOT NULL CHECK (prioridad > 0),
                        llegada TEXT NOT NULL,
                        estado TEXT NOT NULL CHECK (estado IN ('EN_ESPERA', 'ATENDIDO'))
                    )
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS atenciones (
                        episodio_id INTEGER PRIMARY KEY REFERENCES episodios(id),
                        inicio TEXT NOT NULL,
                        fin TEXT NOT NULL CHECK (fin >= inicio),
                        enfermedad TEXT NOT NULL CHECK (length(trim(enfermedad)) > 0),
                        receta TEXT NOT NULL CHECK (length(trim(receta)) > 0)
                    )
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS reevaluaciones (
                        id INTEGER PRIMARY KEY,
                        episodio_id INTEGER NOT NULL REFERENCES episodios(id),
                        nivel_anterior INTEGER NOT NULL REFERENCES triajes(nivel),
                        prioridad_anterior INTEGER NOT NULL CHECK (prioridad_anterior > 0),
                        nivel_nuevo INTEGER NOT NULL REFERENCES triajes(nivel),
                        prioridad_nueva INTEGER NOT NULL CHECK (prioridad_nueva > 0),
                        fecha TEXT NOT NULL,
                        motivo TEXT NOT NULL CHECK (length(trim(motivo)) > 0)
                    )
                    """);
            sql.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS reevaluaciones_por_episodio
                    ON reevaluaciones(episodio_id, fecha, id)
                    """);
            sql.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS intervalos_reevaluacion (
                        nivel INTEGER PRIMARY KEY REFERENCES triajes(nivel),
                        minutos INTEGER NOT NULL CHECK (minutos BETWEEN 0 AND 1440)
                    )
                    """);
            MigracionPuestos.aplicar(sql, version);
            if (version < 3) {
                sql.executeUpdate("""
                        CREATE TABLE datos_clinicos (
                            dni TEXT PRIMARY KEY NOT NULL REFERENCES pacientes(dni),
                            antecedentes TEXT NOT NULL,
                            alergias TEXT NOT NULL,
                            medicamentos TEXT NOT NULL
                        )
                        """);
            }
            if (version < 4) MigracionPuestos.migrarIdentidad(sql);
            MigracionDiagnosticos.aplicar(sql, version);
        }
        try (var nivel = conexion.prepareStatement("INSERT INTO triajes VALUES (?) ON CONFLICT(nivel) DO NOTHING");
             var motivo = conexion.prepareStatement("""
                     INSERT INTO motivos(codigo, descripcion, nivel, prioridad) VALUES (?, ?, ?, ?)
                     ON CONFLICT(codigo) DO NOTHING
                     """)) {
            for (int numero = 1; numero <= 5; numero++) {
                nivel.setInt(1, numero);
                nivel.addBatch();
            }
            nivel.executeBatch();
            for (var dato : BancoMotivos.iniciales()) {
                motivo.setInt(1, dato.codigo());
                motivo.setString(2, dato.descripcion());
                motivo.setInt(3, dato.triaje());
                motivo.setInt(4, dato.prioridad());
                motivo.addBatch();
            }
            motivo.executeBatch();
        }
        return null;
    }

    @FunctionalInterface
    interface OperacionSQL<T> {
        T ejecutar(Connection conexion) throws SQLException;
    }
}
