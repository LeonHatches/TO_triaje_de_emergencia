package controlador;

import excepciones.OperacionInvalidaException;
import interfaz.AtencionPaciente;
import interfaz.Dialogos;
import interfaz.VentanaPrincipal;
import objetos.PacienteTriaje;
import servicio.ServicioAtencion;

public final class AtencionController {
    private final ServicioAtencion atenciones;
    private final VentanaPrincipal ventana;

    public AtencionController(ServicioAtencion atenciones, VentanaPrincipal ventana) {
        this.atenciones = atenciones;
        this.ventana = ventana;
    }

    public void mostrar(PacienteTriaje episodio) {
        try {
            var consulta = atenciones.abrir(episodio);
            var panel = new AtencionPaciente(episodio);
            panel.alGuardar((enfermedad, receta) -> guardar(panel, consulta, enfermedad, receta));
            ventana.mostrarAtencion(panel);
        } catch (OperacionInvalidaException ex) {
            Dialogos.advertir(ventana, ex.getMessage());
        }
    }

    private void guardar(AtencionPaciente panel, ServicioAtencion.Consulta consulta, String enfermedad, String receta) {
        boolean faltaAfeccion = enfermedad.isBlank();
        boolean faltaReceta = receta.isBlank();
        panel.mostrarValidacion(faltaAfeccion, faltaReceta);
        if (faltaAfeccion || faltaReceta) return;

        panel.mostrarGuardando(true);
        EjecutorSwing.ejecutar(() -> {
            atenciones.finalizar(consulta, enfermedad, receta);
            return "Atención guardada en el historial del paciente.";
        }, mensaje -> {
            Dialogos.informar(ventana, mensaje);
            if (panel.isShowing()) {
                ventana.mostrarTablaPacientes();
            }
        }, mensaje -> {
            panel.mostrarGuardando(false);
            Dialogos.error(ventana, "No se pudo guardar la atención", mensaje + " Lo escrito se conservó.");
        });
    }
}
