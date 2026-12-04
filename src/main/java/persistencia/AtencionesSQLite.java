package persistencia;

import estructuras.linkedlist.LinkedList;
import excepciones.OperacionInvalidaException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import objetos.PacienteTriaje;
import objetos.Diagnostico;
import objetos.Paciente.Documento;
import objetos.PuestoAtencion;
import objetos.Registro;
import repositorio.AtencionRepository;

public final class AtencionesSQLite implements AtencionRepository {
    private final BaseSQLite base;

    public AtencionesSQLite(BaseSQLite base) {
        this.base = base;
    }

    @Override
    public List<Registro> historial(Documento documento) {
        return base.consultar(conexion -> {
            var historial = new LinkedList<Registro>();
            try (var consulta = conexion.prepareStatement("SELECT " + FilasSQLite.COLUMNAS_EPISODIO
                    + ", a.inicio, a.fin, a.receta, d.orden, d.descripcion AS diagnostico " + FilasSQLite.TABLAS_EPISODIO + """
                    JOIN atenciones a ON a.episodio_id = e.id
                    LEFT JOIN diagnosticos_atencion d ON d.episodio_id = a.episodio_id
                    WHERE p.tipo_documento = ? AND p.numero_documento = ? ORDER BY a.fin DESC, e.id DESC, d.orden
                    """)) {
                FilasSQLite.fijarDocumento(consulta, 1, documento);
                try (var filas = consulta.executeQuery()) {
                    PacienteTriaje episodio = null;
                    LocalDateTime inicio = null;
                    LocalDateTime fin = null;
                    String receta = null;
                    var diagnosticos = new ArrayList<Diagnostico>();
                    while (filas.next()) {
                        if (episodio == null || episodio.id() != filas.getLong("id")) {
                            if (episodio != null) {
                                historial.agregarAlFinal(new Registro(episodio, inicio, fin, diagnosticos, receta));
                            }
                            episodio = FilasSQLite.episodio(filas);
                            inicio = LocalDateTime.parse(filas.getString("inicio"), FilasSQLite.FECHA);
                            fin = LocalDateTime.parse(filas.getString("fin"), FilasSQLite.FECHA);
                            receta = filas.getString("receta");
                            diagnosticos = new ArrayList<>();
                        }
                        String descripcion = filas.getString("diagnostico");
                        if (descripcion == null) throw new SQLException("Una atención no tiene diagnósticos registrados.");
                        diagnosticos.add(new Diagnostico(descripcion));
                    }
                    if (episodio != null) {
                        historial.agregarAlFinal(new Registro(episodio, inicio, fin, diagnosticos, receta));
                    }
                }
            }
            var resultado = new ArrayList<Registro>(historial.getSize());
            historial.forEach(resultado::add);
            return List.copyOf(resultado);
        });
    }

    @Override
    public List<PuestoAtencion> puestos() {
        return base.consultar(this::puestos);
    }

    private List<PuestoAtencion> puestos(Connection conexion) throws SQLException {
        var puestos = new ArrayList<PuestoAtencion>();
        try (var consulta = conexion.prepareStatement("SELECT " + FilasSQLite.COLUMNAS_EPISODIO + """
                , u.numero, e.inicio_atencion
                FROM puestos u
                LEFT JOIN episodios e ON e.puesto = u.numero
                LEFT JOIN pacientes p ON p.id = e.paciente_id
                LEFT JOIN motivos m ON m.codigo = e.motivo_codigo
                ORDER BY u.numero
                """); var filas = consulta.executeQuery()) {
            while (filas.next()) {
                int numero = filas.getInt("numero");
                String inicio = filas.getString("inicio_atencion");
                puestos.add(inicio == null ? new PuestoAtencion(numero, null, null)
                        : new PuestoAtencion(numero, FilasSQLite.episodio(filas), LocalDateTime.parse(inicio, FilasSQLite.FECHA)));
            }
        }
        return List.copyOf(puestos);
    }

    @Override
    public void configurarPuestos(int cantidad) {
        base.transaccion(conexion -> {
            if (puestos(conexion).stream().anyMatch(puesto -> puesto.ocupado() && puesto.numero() > cantidad)) {
                throw new OperacionInvalidaException("Finaliza las atenciones de los puestos que quieres retirar.");
            }
            try (var reducir = conexion.prepareStatement("DELETE FROM puestos WHERE numero > ?");
                 var ampliar = conexion.prepareStatement("INSERT INTO puestos(numero) VALUES (?) ON CONFLICT DO NOTHING")) {
                reducir.setInt(1, cantidad);
                reducir.executeUpdate();
                for (int numero = 1; numero <= cantidad; numero++) {
                    ampliar.setInt(1, numero);
                    ampliar.addBatch();
                }
                ampliar.executeBatch();
            }
            return null;
        });
    }

    @Override
    public PuestoAtencion asignar(int puesto, long idEsperado, Clock reloj,
                                 Function<LocalDateTime, Comparator<PacienteTriaje>> ordenPorInstante) {
        return base.transaccion(conexion -> {
            LocalDateTime inicio = LocalDateTime.now(reloj);
            var primero = TriajeSQLite.pendientes(conexion).stream().min(ordenPorInstante.apply(inicio));
            if (primero.isEmpty() || primero.get().id() != idEsperado) {
                throw new OperacionInvalidaException("La cola cambió. Revisa quién figura primero.");
            }
            try (var asignar = conexion.prepareStatement("""
                    UPDATE episodios SET estado = 'EN_ATENCION', puesto = ?, inicio_atencion = ?
                    WHERE estado = 'EN_ESPERA' AND id = ? AND llegada <= ?
                    AND EXISTS (SELECT 1 FROM puestos WHERE numero = ?)
                    AND NOT EXISTS (SELECT 1 FROM episodios WHERE puesto = ?)
                    """)) {
                String instante = inicio.format(FilasSQLite.FECHA);
                asignar.setInt(1, puesto);
                asignar.setString(2, instante);
                asignar.setLong(3, idEsperado);
                asignar.setString(4, instante);
                asignar.setInt(5, puesto);
                asignar.setInt(6, puesto);
                if (asignar.executeUpdate() != 1) {
                    throw new OperacionInvalidaException("La cola o la disponibilidad del puesto cambió. Revisa los datos e inténtalo otra vez.");
                }
            }
            return puestos(conexion).stream().filter(p -> p.numero() == puesto).findFirst().orElseThrow();
        });
    }

    @Override
    public void finalizar(int puesto, Registro registro) {
        base.transaccion(conexion -> {
            try (var episodio = conexion.prepareStatement("""
                    UPDATE episodios SET estado = 'ATENDIDO', puesto = NULL, inicio_atencion = NULL
                    WHERE id = ? AND paciente_id = (SELECT id FROM pacientes WHERE tipo_documento = ? AND numero_documento = ?)
                        AND estado = 'EN_ATENCION' AND puesto = ? AND inicio_atencion = ?
                    """);
                 var atencion = conexion.prepareStatement("""
                    INSERT INTO atenciones(episodio_id, inicio, fin, receta) VALUES (?, ?, ?, ?)
                    """);
                 var diagnostico = conexion.prepareStatement("""
                    INSERT INTO diagnosticos_atencion(episodio_id, orden, descripcion) VALUES (?, ?, ?)
                    """)) {
                String inicio = registro.inicio().format(FilasSQLite.FECHA);
                episodio.setLong(1, registro.episodio().id());
                FilasSQLite.fijarDocumento(episodio, 2, registro.episodio().paciente().getDocumento());
                episodio.setInt(4, puesto);
                episodio.setString(5, inicio);
                if (episodio.executeUpdate() != 1) {
                    throw new OperacionInvalidaException("La atención ya no está asignada a este puesto.");
                }

                atencion.setLong(1, registro.episodio().id());
                atencion.setString(2, inicio);
                atencion.setString(3, registro.fin().format(FilasSQLite.FECHA));
                atencion.setString(4, registro.receta());
                atencion.executeUpdate();
                for (int i = 0; i < registro.diagnosticos().size(); i++) {
                    diagnostico.setLong(1, registro.episodio().id());
                    diagnostico.setInt(2, i + 1);
                    diagnostico.setString(3, registro.diagnosticos().get(i).descripcion());
                    diagnostico.addBatch();
                }
                diagnostico.executeBatch();
            }
            return null;
        });
    }
}
