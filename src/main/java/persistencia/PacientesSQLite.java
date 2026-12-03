package persistencia;

import estructuras.btree.BTree;
import java.time.LocalDate;
import java.util.Optional;
import excepciones.OperacionInvalidaException;
import objetos.DatosClinicos;
import objetos.Paciente.Documento;
import objetos.Paciente;
import repositorio.PacienteRepository;

public final class PacientesSQLite implements PacienteRepository {
    private final BaseSQLite base;
    private final BTree<Paciente> indice = new BTree<>(5);

    public PacientesSQLite(BaseSQLite base) {
        this.base = base;
    }

    @Override
    public synchronized Optional<Paciente> buscar(Documento documento) {
        Paciente paciente = indice.buscarPorClave(guardado -> guardado.getDocumento().compareTo(documento));
        if (paciente != null) {
            return Optional.of(paciente);
        }

        // El índice contiene solo pacientes confirmados y nunca guarda búsquedas fallidas.
        Optional<Paciente> resultado = base.consultar(conexion -> {
            try (var consulta = conexion.prepareStatement("""
                    SELECT tipo_documento, numero_documento, nombre, apellidos, fecha_nacimiento, domicilio
                    FROM pacientes p WHERE p.tipo_documento = ? AND p.numero_documento = ?
                    """)) {
                FilasSQLite.fijarDocumento(consulta, 1, documento);
                try (var filas = consulta.executeQuery()) {
                    return filas.next() ? Optional.of(FilasSQLite.paciente(filas)) : Optional.empty();
                }
            }
        });
        resultado.filter(p -> p.getFechaNacimiento() != null).ifPresent(indice::insert);
        return resultado;
    }

    @Override
    public DatosClinicos datosClinicos(Documento documento) {
        return base.consultar(conexion -> {
            try (var consulta = conexion.prepareStatement("""
                    SELECT d.antecedentes, d.alergias, d.medicamentos FROM datos_clinicos d
                    JOIN pacientes p ON p.id = d.paciente_id WHERE p.tipo_documento = ? AND p.numero_documento = ?
                    """)) {
                FilasSQLite.fijarDocumento(consulta, 1, documento);
                try (var fila = consulta.executeQuery()) {
                    return fila.next() ? new DatosClinicos(fila.getString(1), fila.getString(2), fila.getString(3))
                            : DatosClinicos.VACIOS;
                }
            }
        });
    }

    @Override
    public void guardarDatosClinicos(Documento documento, DatosClinicos datos) {
        base.transaccion(conexion -> {
            try (var guardar = conexion.prepareStatement("""
                    INSERT INTO datos_clinicos(paciente_id, antecedentes, alergias, medicamentos)
                    VALUES ((SELECT id FROM pacientes p WHERE p.tipo_documento = ? AND p.numero_documento = ?), ?, ?, ?)
                    ON CONFLICT(paciente_id) DO UPDATE SET antecedentes = excluded.antecedentes,
                        alergias = excluded.alergias, medicamentos = excluded.medicamentos
                    """)) {
                FilasSQLite.fijarDocumento(guardar, 1, documento);
                guardar.setString(3, datos.antecedentes());
                guardar.setString(4, datos.alergias());
                guardar.setString(5, datos.medicamentos());
                guardar.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void completarNacimiento(Documento documento, LocalDate nacimiento) {
        base.transaccion(conexion -> {
            try (var guardar = conexion.prepareStatement("""
                    UPDATE pacientes SET fecha_nacimiento = ?
                    WHERE tipo_documento = ? AND numero_documento = ? AND fecha_nacimiento IS NULL
                    """)) {
                guardar.setString(1, nacimiento.toString());
                FilasSQLite.fijarDocumento(guardar, 2, documento);
                if (guardar.executeUpdate() != 1) {
                    throw new OperacionInvalidaException("La fecha ya está registrada o el paciente no existe.");
                }
            }
            return null;
        });
    }
}
