package controlador;

import interfaz.BuscarPacientes;
import interfaz.Dialogos;
import interfaz.PanelIngresarPaciente;
import servicio.EventosTriaje;
import servicio.ServicioPacientes;
import servicio.ServicioTriaje;

public final class PacienteController {
    private final ServicioPacientes pacientes;
    private final ServicioTriaje triaje;
    private final PanelIngresarPaciente ingreso;
    private final BuscarPacientes busqueda;
    private boolean altaNueva;
    private String dniConsultado;
    private long consultaFicha;

    public PacienteController(ServicioPacientes pacientes, ServicioTriaje triaje, EventosTriaje eventos,
                              PanelIngresarPaciente ingreso, BuscarPacientes busqueda) {
        this.pacientes = pacientes;
        this.triaje = triaje;
        this.ingreso = ingreso;
        this.busqueda = busqueda;
        ingreso.alBuscar(this::buscarParaIngreso);
        ingreso.alEnviar(this::ingresar);
        busqueda.alBuscar(this::mostrarFicha);
        eventos.suscribir(evento -> {
            if (evento.tipo() != EventosTriaje.Tipo.EPISODIO_ENCOLADO) {
                EjecutorSwing.enEdt(() -> {
                    if (evento.dni().equals(dniConsultado)) {
                        mostrarFicha(dniConsultado);
                    }
                });
            }
        });
    }

    private void buscarParaIngreso(String dni) {
        ingreso.limpiarFormulario();
        ingreso.mostrarOcupado(true);
        EjecutorSwing.ejecutar(() -> pacientes.buscar(dni), resultado -> {
            altaNueva = resultado.isEmpty();
            if (resultado.isPresent()) {
                ingreso.mostrarOcupado(false);
                ingreso.mostrarPaciente(resultado.get());
            } else {
                boolean confirmado = Dialogos.confirmarAlta(ingreso);
                ingreso.mostrarOcupado(false);
                if (confirmado) {
                    ingreso.mostrarNuevo(dni.strip());
                }
            }
        }, this::mostrarErrorIngreso);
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
            ingreso.limpiarFormulario();
            ingreso.mostrarOcupado(false);
            Dialogos.informar(ingreso, mensaje);
        }, this::mostrarErrorIngreso);
    }

    private void mostrarErrorIngreso(String mensaje) {
        ingreso.mostrarOcupado(false);
        Dialogos.advertir(ingreso, mensaje);
    }

    private void mostrarFicha(String dni) {
        dniConsultado = dni.strip();
        long solicitud = ++consultaFicha;
        busqueda.mostrarMensaje("Buscando paciente…");
        EjecutorSwing.ejecutar(() -> pacientes.consultarFicha(dni),
                ficha -> {
                    if (solicitud == consultaFicha) {
                        busqueda.mostrarFicha(ficha.paciente(), ficha.historial());
                    }
                },
                mensaje -> {
                    if (solicitud == consultaFicha) {
                        busqueda.mostrarMensaje(mensaje);
                    }
                });
    }
}
