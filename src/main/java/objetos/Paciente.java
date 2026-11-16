package objetos;

import excepciones.OperacionInvalidaException;

public final class Paciente implements Comparable<Paciente> {
    private final String nombre;
    private final String apellidos;
    private final int edad;
    private final String domicilio;
    private final String dni;

    public Paciente(String nombre, String apellidos, int edad, String domicilio, String dni) {
        this.nombre = Validacion.texto(nombre, "Nombre");
        this.apellidos = Validacion.texto(apellidos, "Apellidos");
        if (edad < 0 || edad > 130) {
            throw new OperacionInvalidaException("La edad debe estar entre 0 y 130 años.");
        }
        this.edad = edad;
        this.domicilio = Validacion.texto(domicilio, "Domicilio");
        this.dni = Validacion.dni(dni);
    }

    public String getNombre() {
        return nombre;
    }

    public String getApellidos() {
        return apellidos;
    }

    public int getEdad() {
        return edad;
    }

    public String getDomicilio() {
        return domicilio;
    }

    public String getDni() {
        return dni;
    }

    @Override
    public int compareTo(Paciente otro) {
        return dni.compareTo(otro.dni);
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof Paciente paciente && dni.equals(paciente.dni);
    }

    @Override
    public int hashCode() {
        return dni.hashCode();
    }
}
