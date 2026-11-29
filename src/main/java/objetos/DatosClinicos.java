package objetos;

public record DatosClinicos(String antecedentes, String alergias, String medicamentos) {
    public static final DatosClinicos VACIOS = new DatosClinicos("", "", "");

    public DatosClinicos {
        antecedentes = limpiar(antecedentes);
        alergias = limpiar(alergias);
        medicamentos = limpiar(medicamentos);
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.strip();
    }
}
