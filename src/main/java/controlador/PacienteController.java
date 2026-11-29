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
    private String dniIngreso;
    private String dniConsultado;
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
        busqueda.alEditar(this::editarDatosClinicos);
        busqueda.alExportar(this::exportarExpediente);
        busqueda.alConstancia(this::exportarConstancia);
        eventos.suscribir(evento -> {
            if (evento.tipo() != EventosTriaje.Tipo.PACIENTE_REGISTRADO) {
                EjecutorSwing.enEdt(() -> {
                    actualizarPendiente();
                    if (dniConsultado != null) mostrarFicha(dniConsultado);
                });
            }
        });
    }

    private void buscarParaIngreso(String dni) {
        dniIngreso = null;
        ingreso.prepararBusqueda();
        String documento;
        try {
            documento = Validacion.dni(dni);
        } catch (OperacionInvalidaException ex) {
            ingreso.mostrarOcupado(false);
            ingreso.mostrarErrorDni(errorDni(ex.getMessage(), dni));
            return;
        }
        EjecutorSwing.ejecutar(() -> {
            var paciente = pacientes.buscar(documento);
            return new Ingreso(paciente, paciente.isPresent() ? triaje.situacion(documento) : new SituacionPaciente(0, false));
        }, resultado -> {
            altaNueva = resultado.paciente().isEmpty();
            if (resultado.paciente().isPresent()) {
                dniIngreso = documento;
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
            if (formulario.edad().isBlank()) {
                errores.put(Campo.EDAD, "Campo obligatorio");
            } else {
                try {
                    Validacion.edad(formulario.edad());
                } catch (OperacionInvalidaException ex) {
                    errores.put(Campo.EDAD, ex.getMessage());
                }
            }
        }
        if (formulario.motivo() == null) errores.put(Campo.MOTIVO, "Selecciona el motivo de atención");
        return errores;
    }

    private void ingresar(PanelIngresarPaciente.Formulario formulario) {
        boolean nuevo = altaNueva;
        ingreso.mostrarOcupado(true);
        EjecutorSwing.ejecutar(() -> {
            if (nuevo) {
                triaje.registrar(formulario.nombre(), formulario.apellidos(), formulario.edad(),
                        formulario.domicilio(), formulario.dni(), formulario.motivo());
            } else {
                triaje.encolar(formulario.dni(), formulario.motivo());
            }
            return nuevo ? "Paciente registrado y agregado a la cola." : "Paciente agregado a la cola.";
        }, mensaje -> {
            dniIngreso = null;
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
        String dni = dniIngreso;
        if (dni == null) return;
        long solicitud = ++consultaPendiente;
        EjecutorSwing.ejecutar(() -> triaje.situacion(dni), situacion -> {
            if (solicitud == consultaPendiente && dni.equals(dniIngreso)) ingreso.mostrarSituacion(situacion);
        }, mensaje -> {});
    }

    private void buscarFicha(String dni) {
        ++consultaFicha;
        dniConsultado = null;
        try {
            dniConsultado = Validacion.dni(dni);
        } catch (OperacionInvalidaException ex) {
            busqueda.mostrarErrorDni(errorDni(ex.getMessage(), dni));
            return;
        }
        busqueda.mostrarBuscando();
        mostrarFicha(dniConsultado);
    }

    private void mostrarFicha(String dni) {
        long solicitud = ++consultaFicha;
        EjecutorSwing.ejecutar(() -> pacientes.buscarFicha(dni).map(ficha ->
                new Consulta(ficha, triaje.situacion(dni))), consulta -> {
            if (solicitud != consultaFicha) return;
            if (consulta.isEmpty()) {
                busqueda.mostrarNoEncontrado();
            } else {
                var resultado = consulta.get();
                busqueda.mostrarFicha(resultado.ficha(), resultado.situacion());
            }
        }, mensaje -> {
            if (solicitud == consultaFicha) busqueda.mostrarErrorConsulta(mensaje);
        });
    }

    private void editarDatosClinicos(ServicioPacientes.Ficha ficha) {
        String dni = ficha.paciente().getDni();
        busqueda.pedirDatosClinicos(ficha.datos()).ifPresent(datos -> EjecutorSwing.ejecutar(() -> {
            pacientes.guardarDatosClinicos(dni, datos);
            return null;
        }, ignorado -> {
            if (dni.equals(dniConsultado)) mostrarFicha(dni);
            Dialogos.informar(busqueda, "Datos clínicos guardados.");
        }, mensaje -> Dialogos.error(busqueda, "No se pudieron guardar los datos clínicos", mensaje)));
    }

    private void exportarExpediente(ServicioPacientes.Ficha ficha) {
        busqueda.elegirDestinoPdf("expediente.pdf").ifPresent(destino ->
                EjecutorSwing.ejecutar(() -> {
                    DocumentosClinicosPdf.expediente(destino, pacientes.consultarFicha(ficha.paciente().getDni()));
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

    private static String errorDni(String mensaje, String dni) {
        String texto = dni.strip();
        if (texto.matches("[0-9]+") && texto.length() != 8) {
            return "El DNI debe tener 8 dígitos (" + texto.length() + " ingresados).";
        }
        return mensaje;
    }
}
