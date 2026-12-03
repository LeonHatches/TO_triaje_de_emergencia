package persistencia;

import excepciones.OperacionInvalidaException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import objetos.Motivo;
import objetos.Paciente.Documento;
import objetos.Paciente;
import objetos.PacienteTriaje;
import objetos.Reevaluacion;
import repositorio.TriajeRepository;

public final class TriajeSQLite implements TriajeRepository {
    private final BaseSQLite base;

    public TriajeSQLite(BaseSQLite base) {
        this.base = base;
    }

    @Override
    public List<Motivo> motivos() {
        return base.consultar(conexion -> {
            var motivos = new ArrayList<Motivo>();
            try (var consulta = conexion.prepareStatement("""
                    SELECT codigo, descripcion, nivel, prioridad FROM motivos ORDER BY nivel, prioridad
                    """); var filas = consulta.executeQuery()) {
                while (filas.next()) {
                    motivos.add(FilasSQLite.motivo(filas));
                }
            }
            return List.copyOf(motivos);
        });
    }

    @Override
    public List<PacienteTriaje> pendientes() {
        return base.consultar(TriajeSQLite::pendientes);
    }

    static List<PacienteTriaje> pendientes(Connection conexion) throws SQLException {
        var episodios = new ArrayList<PacienteTriaje>();
        try (var consulta = conexion.prepareStatement("SELECT " + FilasSQLite.COLUMNAS_EPISODIO
                + FilasSQLite.TABLAS_EPISODIO + "WHERE e.estado = 'EN_ESPERA'");
             var filas = consulta.executeQuery()) {
            while (filas.next()) {
                episodios.add(FilasSQLite.episodio(filas));
            }
        }
        return List.copyOf(episodios);
    }

    @Override
    public Documento reevaluar(long id, int nivel, int prioridad, String razon, LocalDateTime fecha) {
        return base.transaccion(conexion -> {
            try (var registrar = conexion.prepareStatement("""
                    INSERT INTO reevaluaciones(episodio_id, nivel_anterior, prioridad_anterior,
                                               nivel_nuevo, prioridad_nueva, fecha, motivo)
                    SELECT e.id, e.nivel, e.prioridad, ?, ?, ?, ? FROM episodios e
                    WHERE e.id = ? AND e.estado = 'EN_ESPERA'
                      AND (e.nivel <> ? OR e.prioridad <> ?) AND
                    """ + FilasSQLite.EVALUADO + " <= ?");
                 var actualizar = conexion.prepareStatement("""
                    UPDATE episodios SET nivel = ?, prioridad = ? WHERE id = ?
                    RETURNING (SELECT tipo_documento FROM pacientes WHERE id = episodios.paciente_id) AS tipo_documento,
                              (SELECT numero_documento FROM pacientes WHERE id = episodios.paciente_id) AS numero_documento
                    """)) {
                String instante = fecha.format(FilasSQLite.FECHA);
                registrar.setInt(1, nivel);
                registrar.setInt(2, prioridad);
                registrar.setString(3, instante);
                registrar.setString(4, razon);
                registrar.setLong(5, id);
                registrar.setInt(6, nivel);
                registrar.setInt(7, prioridad);
                registrar.setString(8, instante);
                if (registrar.executeUpdate() != 1) {
                    throw new OperacionInvalidaException(
                            "Solo se puede reevaluar una visita en espera con un cambio de clasificación y una fecha válida.");
                }
                actualizar.setInt(1, nivel);
                actualizar.setInt(2, prioridad);
                actualizar.setLong(3, id);
                try (var fila = actualizar.executeQuery()) {
                    if (!fila.next()) throw new SQLException("No se pudo actualizar el episodio reevaluado.");
                    return FilasSQLite.documento(fila);
                }
            }
        });
    }

    @Override
    public List<Reevaluacion> reevaluaciones(Documento documento) {
        return base.consultar(conexion -> {
            var historial = new ArrayList<Reevaluacion>();
            try (var consulta = conexion.prepareStatement("""
                    SELECT r.* FROM reevaluaciones r JOIN episodios e ON e.id = r.episodio_id
                    JOIN pacientes p ON p.id = e.paciente_id
                    WHERE p.tipo_documento = ? AND p.numero_documento = ? ORDER BY r.fecha DESC, r.id DESC
                    """)) {
                FilasSQLite.fijarDocumento(consulta, 1, documento);
                try (var filas = consulta.executeQuery()) {
                    while (filas.next()) {
                        historial.add(new Reevaluacion(filas.getLong("episodio_id"), filas.getInt("nivel_anterior"),
                                filas.getInt("prioridad_anterior"), filas.getInt("nivel_nuevo"),
                                filas.getInt("prioridad_nueva"), LocalDateTime.parse(filas.getString("fecha"), FilasSQLite.FECHA),
                                filas.getString("motivo")));
                    }
                }
            }
            return List.copyOf(historial);
        });
    }

    @Override
    public List<Integer> intervalos() {
        return base.consultar(conexion -> {
            var minutos = new ArrayList<Integer>();
            try (var consulta = conexion.prepareStatement("""
                    SELECT COALESCE(i.minutos, 0) FROM triajes t LEFT JOIN intervalos_reevaluacion i ON t.nivel = i.nivel
                    ORDER BY t.nivel
                    """); var filas = consulta.executeQuery()) {
                while (filas.next()) minutos.add(filas.getInt(1));
            }
            return List.copyOf(minutos);
        });
    }

    @Override
    public void guardarIntervalos(List<Integer> minutos) {
        base.transaccion(conexion -> {
            try (var guardar = conexion.prepareStatement("""
                    INSERT INTO intervalos_reevaluacion(nivel, minutos) VALUES (?, ?)
                    ON CONFLICT(nivel) DO UPDATE SET minutos = excluded.minutos
                    """)) {
                for (int i = 0; i < minutos.size(); i++) {
                    guardar.setInt(1, i + 1);
                    guardar.setInt(2, minutos.get(i));
                    guardar.addBatch();
                }
                guardar.executeBatch();
            }
            return null;
        });
    }

    @Override
    public Conteo conteo(LocalDateTime desde, LocalDateTime hasta) {
        return base.consultar(conexion -> {
            try (var consulta = conexion.prepareStatement("""
                    SELECT (SELECT COUNT(*) FROM episodios WHERE estado = 'EN_ATENCION'),
                           (SELECT COUNT(*) FROM atenciones WHERE fin >= ? AND fin < ?),
                           (SELECT COUNT(*) FROM puestos)
                    """)) {
                consulta.setString(1, desde.format(FilasSQLite.FECHA));
                consulta.setString(2, hasta.format(FilasSQLite.FECHA));
                try (var fila = consulta.executeQuery()) {
                    return new Conteo(fila.getInt(1), fila.getInt(2), fila.getInt(3));
                }
            }
        });
    }

    @Override
    public boolean enAtencion(Documento documento) {
        return base.consultar(conexion -> {
            try (var consulta = conexion.prepareStatement("""
                    SELECT 1 FROM episodios e JOIN pacientes p ON p.id = e.paciente_id
                    WHERE p.tipo_documento = ? AND p.numero_documento = ? AND e.estado = 'EN_ATENCION'
                    """)) {
                FilasSQLite.fijarDocumento(consulta, 1, documento);
                try (var fila = consulta.executeQuery()) {
                    return fila.next();
                }
            }
        });
    }

    @Override
    public void ingresar(Paciente paciente, boolean nuevo, Motivo motivo, LocalDateTime llegada) {
        base.transaccion(conexion -> {
            if (nuevo) {
                registrarPaciente(conexion, paciente);
            }

            try (var alta = conexion.prepareStatement("""
                    INSERT INTO episodios(paciente_id, motivo_codigo, nivel, prioridad, llegada, estado)
                    VALUES ((SELECT id FROM pacientes WHERE tipo_documento = ? AND numero_documento = ?),
                            ?, ?, ?, ?, 'EN_ESPERA')
                    ON CONFLICT(paciente_id) WHERE estado IN ('EN_ESPERA', 'EN_ATENCION') DO NOTHING
                    """)) {
                FilasSQLite.fijarDocumento(alta, 1, paciente.getDocumento());
                alta.setInt(3, motivo.codigo());
                alta.setInt(4, motivo.triaje());
                alta.setInt(5, motivo.prioridad());
                alta.setString(6, llegada.format(FilasSQLite.FECHA));
                if (alta.executeUpdate() == 0) {
                    throw new OperacionInvalidaException("El paciente ya tiene una visita en espera o en atención.");
                }
            }
            return null;
        });
    }

    private void registrarPaciente(Connection conexion, Paciente paciente) throws SQLException {
        try (var alta = conexion.prepareStatement("""
                INSERT INTO pacientes(tipo_documento, numero_documento, nombre, apellidos, fecha_nacimiento, domicilio)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT(tipo_documento, numero_documento) DO NOTHING
                """)) {
            FilasSQLite.fijarDocumento(alta, 1, paciente.getDocumento());
            alta.setString(3, paciente.getNombre());
            alta.setString(4, paciente.getApellidos());
            alta.setString(5, paciente.getFechaNacimiento().toString());
            alta.setString(6, paciente.getDomicilio());
            if (alta.executeUpdate() == 0) {
                throw new OperacionInvalidaException("El paciente ya está registrado. Vuelve a buscar su documento.");
            }
        }
    }
}
