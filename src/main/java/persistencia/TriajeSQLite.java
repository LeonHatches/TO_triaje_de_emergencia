package persistencia;

import excepciones.OperacionInvalidaException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import objetos.Motivo;
import objetos.Paciente;
import objetos.PacienteTriaje;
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
        return base.consultar(conexion -> {
            var episodios = new ArrayList<PacienteTriaje>();
            try (var consulta = conexion.prepareStatement("SELECT " + FilasSQLite.COLUMNAS_EPISODIO
                    + FilasSQLite.TABLAS_EPISODIO + "WHERE e.estado = 'EN_ESPERA'");
                 var filas = consulta.executeQuery()) {
                while (filas.next()) {
                    episodios.add(FilasSQLite.episodio(filas));
                }
            }
            return List.copyOf(episodios);
        });
    }

    @Override
    public void ingresar(Paciente paciente, boolean nuevo, Motivo motivo, LocalDateTime llegada) {
        base.transaccion(conexion -> {
            if (nuevo) {
                registrarPaciente(conexion, paciente);
            }

            try (var alta = conexion.prepareStatement("""
                    INSERT INTO episodios(dni, motivo_codigo, nivel, prioridad, llegada, estado)
                    VALUES (?, ?, ?, ?, ?, 'EN_ESPERA')
                    ON CONFLICT(dni) WHERE estado = 'EN_ESPERA' DO NOTHING
                    """)) {
                alta.setString(1, paciente.getDni());
                alta.setInt(2, motivo.codigo());
                alta.setInt(3, motivo.triaje());
                alta.setInt(4, motivo.prioridad());
                alta.setString(5, llegada.format(FilasSQLite.FECHA));
                if (alta.executeUpdate() == 0) {
                    throw new OperacionInvalidaException("El paciente ya está en la cola de espera.");
                }
            }
            return null;
        });
    }

    private void registrarPaciente(Connection conexion, Paciente paciente) throws SQLException {
        try (var alta = conexion.prepareStatement("""
                INSERT INTO pacientes(dni, nombre, apellidos, edad, domicilio) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(dni) DO NOTHING
                """)) {
            alta.setString(1, paciente.getDni());
            alta.setString(2, paciente.getNombre());
            alta.setString(3, paciente.getApellidos());
            alta.setInt(4, paciente.getEdad());
            alta.setString(5, paciente.getDomicilio());
            if (alta.executeUpdate() == 0) {
                throw new OperacionInvalidaException("El paciente ya está registrado. Vuelve a buscar su DNI.");
            }
        }
    }
}
