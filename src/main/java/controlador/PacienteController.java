package controlador;

import documentos.DocumentosClinicosPdf;
import excepciones.OperacionInvalidaException;
import interfaz.BuscarPacientes;
import interfaz.Dialogos;
import interfaz.PanelIngresarPaciente;
import interfaz.PanelIngresarPaciente.Campo;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import objetos.Paciente;
import objetos.Paciente.Documento;
import objetos.Paciente.TipoDocumento;
import objetos.Registro;
import objetos.SituacionPaciente;
import objetos.Validacion;
import servicio.EventosTriaje;
import servicio.ServicioPacientes;
import servicio.ServicioTriaje;

public final class PacienteController {
    private record Ingreso(Optional<Paciente> paciente, SituacionPaciente situacion) {}
    private record Consulta(ServicioPacientes.Ficha ficha, SituacionPaciente situacion) {}

    private final ServicioPacientes pacientes;
    private final ServicioTriaje triaje;
    private final PanelIngresarPaciente ingreso;
    private final BuscarPacientes busqueda;
    private boolean altaNueva;
    private Documento documentoIngreso;
    private Documento documentoConsultado;
    private long consultaFicha;
    private long consultaPendiente;

    public PacienteController(ServicioPacientes pacientes, ServicioTriaje triaje, EventosTriaje eventos,
                              PanelIngresarPaciente ingreso, BuscarPacientes busqueda) {
        this.pacientes = pacientes;
        this.triaje = triaje;
        this.ingreso = ingreso;
        this.busqueda = busqueda;
        ingreso.alBuscar(this::buscarParaIngreso);
        ingreso.alEnviar(this::ingresar);
        ingreso.alValidar(this::erroresIngreso);
        busqueda.alBuscar(this::buscarFicha);
        busqueda.alCompletarNacimiento(this::completarNacimiento);
        busqueda.alEditar(this::editarDatosClinicos);
        busqueda.alExportar(this::exportarExpediente);
        busqueda.alConstancia(this::exportarConstancia);
        eventos.suscribir(evento -> {
            if (evento.tipo() != EventosTriaje.Tipo.PACIENTE_REGISTRADO) {
                EjecutorSwing.enEdt(() -> {
                    actualizarPendiente();
                    if (documentoConsultado != null) mostrarFicha(documentoConsultado);
                });
            }
        });
    }

    private void buscarParaIngreso(TipoDocumento tipo, String numero) {
        documentoIngreso = null;
        ingreso.prepararBusqueda();
        Documento documento;
        try {
            documento = new Documento(tipo, numero);
        } catch (OperacionInvalidaException ex) {
            ingreso.mostrarOcupado(false);
            ingreso.mostrarErrorDni(ex.getMessage());
            return;
        }
        EjecutorSwing.ejecutar(() -> {
            var paciente = pacientes.buscar(documento);
            return new Ingreso(paciente, paciente.isPresent() ? triaje.situacion(documento) : new SituacionPaciente(0, false));
        }, resultado -> {
            altaNueva = resultado.paciente().isEmpty();
            if (resultado.paciente().isPresent()) {
                documentoIngreso = documento;
                ingreso.mostrarOcupado(false);
                ingreso.mostrarPaciente(resultado.paciente().get(), resultado.situacion());
            } else {
                boolean confirmado = Dialogos.confirmarAlta(ingreso, documento);
                ingreso.mostrarOcupado(false);
                if (confirmado) ingreso.mostrarNuevo(documento);
            }
        }, this::mostrarErrorIngreso);
    }

    private Map<Campo, String> erroresIngreso(PanelIngresarPaciente.Formulario formulario) {
        var errores = new EnumMap<Campo, String>(Campo.class);
        if (altaNueva) {
            if (formulario.nombre().isBlank()) errores.put(Campo.NOMBRES, "Campo obligatorio");
            if (formulario.apellidos().isBlank()) errores.put(Campo.APELLIDOS, "Campo obligatorio");
            if (formulario.domicilio().isBlank()) errores.put(Campo.DOMICILIO, "Campo obligatorio");
            if (formulario.nacimiento().isBlank()) {
                errores.put(Campo.NACIMIENTO, "Campo obligatorio");
            } else {
                try {
                    Validacion.nacimiento(formulario.nacimiento(), triaje.ahora().toLocalDate());
                } catch (OperacionInvalidaException ex) {
                    errores.put(Campo.NACIMIENTO, ex.getMessage());
                }
            }
        }
        if (formulario.motivo() == null) errores.put(Campo.MOTIVO, "Selecciona el motivo de atención");
        return errores;
    }

    private void ingresar(PanelIngresarPaciente.Formulario formulario) {
        boolean nuevo = altaNueva;
        var documento = new Documento(formulario.tipo(), formulario.numero());
        ingreso.mostrarOcupado(true);
        EjecutorSwing.ejecutar(() -> {
            if (nuevo) {
                triaje.registrar(formulario.nombre(), formulario.apellidos(), formulario.nacimiento(),
                        formulario.domicilio(), documento, formulario.motivo());
            } else {
                triaje.encolar(documento, formulario.motivo());
            }
            return nuevo ? "Paciente registrado y agregado a la cola." : "Paciente agregado a la cola.";
        }, mensaje -> {
            documentoIngreso = null;
            ingreso.limpiarFormulario();
            ingreso.mostrarOcupado(false);
            Dialogos.informar(ingreso, mensaje);
        }, this::mostrarErrorIngreso);
    }

    private void mostrarErrorIngreso(String mensaje) {
        ingreso.mostrarOcupado(false);
        actualizarPendiente();
        Dialogos.advertir(ingreso, mensaje);
    }

    private void actualizarPendiente() {
        Documento documento = documentoIngreso;
        if (documento == null) return;
        long solicitud = ++consultaPendiente;
        EjecutorSwing.ejecutar(() -> triaje.situacion(documento), situacion -> {
            if (solicitud == consultaPendiente && documento.equals(documentoIngreso)) ingreso.mostrarSituacion(situacion);
        }, mensaje -> {});
    }

    private void buscarFicha(TipoDocumento tipo, String numero) {
        ++consultaFicha;
        documentoConsultado = null;
        try {
            documentoConsultado = new Documento(tipo, numero);
        } catch (OperacionInvalidaException ex) {
            busqueda.mostrarErrorDni(ex.getMessage());
            return;
        }
        busqueda.mostrarBuscando();
        mostrarFicha(documentoConsultado);
    }

    private void mostrarFicha(Documento documento) {
        long solicitud = ++consultaFicha;
        EjecutorSwing.ejecutar(() -> pacientes.buscarFicha(documento).map(ficha ->
                new Consulta(ficha, triaje.situacion(documento))), consulta -> {
            if (solicitud != consultaFicha) return;
            if (consulta.isEmpty()) {
                busqueda.mostrarNoEncontrado();
            } else {
                var resultado = consulta.get();
                busqueda.mostrarFicha(resultado.ficha(), resultado.situacion(), triaje.ahora().toLocalDate());
            }
        }, mensaje -> {
            if (solicitud == consultaFicha) busqueda.mostrarErrorConsulta(mensaje);
        });
    }

    private void completarNacimiento(Paciente paciente) {
        busqueda.pedirNacimiento().ifPresent(fecha -> EjecutorSwing.ejecutar(() -> {
            triaje.completarNacimiento(paciente.getDocumento(), fecha);
            return null;
        }, ignorado -> Dialogos.informar(busqueda, "Fecha de nacimiento guardada."),
                mensaje -> Dialogos.advertir(busqueda, mensaje)));
    }

    private void editarDatosClinicos(ServicioPacientes.Ficha ficha) {
        Documento documento = ficha.paciente().getDocumento();
        busqueda.pedirDatosClinicos(ficha.datos()).ifPresent(datos -> EjecutorSwing.ejecutar(() -> {
            pacientes.guardarDatosClinicos(documento, datos);
            return null;
        }, ignorado -> {
            if (documento.equals(documentoConsultado)) mostrarFicha(documento);
            Dialogos.informar(busqueda, "Datos clínicos guardados.");
        }, mensaje -> Dialogos.error(busqueda, "No se pudieron guardar los datos clínicos", mensaje)));
    }

    private void exportarExpediente(ServicioPacientes.Ficha ficha) {
        busqueda.elegirDestinoPdf("expediente.pdf").ifPresent(destino ->
                EjecutorSwing.ejecutar(() -> {
                    DocumentosClinicosPdf.expediente(destino, pacientes.consultarFicha(ficha.paciente().getDocumento()),
                            triaje.ahora().toLocalDate());
                    return null;
                }, ignorado -> Dialogos.informar(busqueda, "Expediente PDF guardado."),
                        mensaje -> Dialogos.error(busqueda, "No se pudo exportar el expediente", mensaje)));
    }

    private void exportarConstancia(Registro registro) {
        busqueda.elegirDestinoPdf("constancia-visita-" + registro.episodio().id() + ".pdf").ifPresent(destino ->
                EjecutorSwing.ejecutar(() -> {
                    DocumentosClinicosPdf.constancia(destino, registro);
                    return null;
                }, ignorado -> Dialogos.informar(busqueda, "Constancia PDF guardada."),
                        mensaje -> Dialogos.error(busqueda, "No se pudo exportar la constancia", mensaje)));
    }

}
