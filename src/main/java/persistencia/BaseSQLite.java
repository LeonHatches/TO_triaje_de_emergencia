package persistencia;

import excepciones.PersistenciaException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import objetos.BancoMotivos;

public final class BaseSQLite {
    private final String url;

    public BaseSQLite(Path archivo) {
        var ruta = archivo.toAbsolutePath().normalize();
        try {
            Files.createDirectories(ruta.getParent());
        } catch (IOException ex) {
            throw new PersistenciaException("No se pudo preparar la carpeta de datos.", ex);
        }
        url = "jdbc:sqlite:" + ruta.toUri().toASCIIString();
        inicializar();
    }

    private Connection conectar() throws SQLException {
        Connection conexion = DriverManager.getConnection(url);
        try (var sentencia = conexion.createStatement()) {
            sentencia.execute("PRAGMA foreign_keys = ON");
            sentencia.execute("PRAGMA busy_timeout = 1500");
            return conexion;
        } catch (SQLException ex) {
            try {
                conexion.close();
            } catch (SQLException cierre) {
                ex.addSuppressed(cierre);
            }
            throw ex;
        }
    }

    <T> T consultar(OperacionSQL<T> operacion) {
        try (var conexion = conectar()) {
            return operacion.ejecutar(conexion);
        } catch (SQLException ex) {
            throw new PersistenciaException("No se pudo acceder a los datos del sistema.", ex);
        }
    }

    <T> T transaccion(OperacionSQL<T> operacion) {
        return consultar(conexion -> {
            conexion.setAutoCommit(false);
            try {
                T resultado = operacion.ejecutar(conexion);
                conexion.commit();
                return resultado;
            } catch (SQLException | RuntimeException ex) {
                try {
                    conexion.rollback();
                } catch (SQLException reversa) {
                    ex.addSuppressed(reversa);
                }
                throw ex;
            }
        });
    }

    private void inicializar() {
        transaccion(conexion -> {
            try (var sql = conexion.createStatement()) {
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
                        CREATE UNIQUE INDEX IF NOT EXISTS episodio_pendiente_por_dni
                        ON episodios(dni) WHERE estado = 'EN_ESPERA'
                        """);
                sql.executeUpdate("CREATE INDEX IF NOT EXISTS episodios_por_dni ON episodios(dni)");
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
        });
    }

    @FunctionalInterface
    interface OperacionSQL<T> {
        T ejecutar(Connection conexion) throws SQLException;
    }
}
