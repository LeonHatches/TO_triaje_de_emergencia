package objetos;

import excepciones.OperacionInvalidaException;

/** Hallazgo de una atención concreta; no modifica los antecedentes del paciente. */
public record Diagnostico(String descripcion) {
    public Diagnostico {
        descripcion = Validacion.texto(descripcion, "Diagnóstico");
        if (descripcion.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))) {
            throw new OperacionInvalidaException("Completa la descripción del diagnóstico.");
        }
    }

    @Override
    public String toString() { return descripcion; }
}
