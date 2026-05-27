package proyectosimulacion.markov;

import proyectosimulacion.modelo.EstadoPaciente;
import proyectosimulacion.modelo.TipoArea;

/**
 * Define los flujos de atención predefinidos para cada área del hospital.
 *
 * Un flujo es la secuencia ordenada de estados por los que transita
 * un paciente en un área específica. Encapsula los ciclos del enunciado:
 *
 *   Consulta Externa:
 *     PROGRAMADO → EN_ESPERA → EN_CONSULTA → ALTA
 *     PROGRAMADO → CITA_PERDIDA
 *
 *   Urgencias (flujo alta):
 *     LLEGADA → EN_TRIAGE → EN_ESPERA → EN_CONSULTA → EN_OBSERVACION → ALTA
 *
 *   Urgencias (flujo hospitalización):
 *     LLEGADA → EN_TRIAGE → EN_ESPERA → EN_CONSULTA → HOSPITALIZADO
 *
 *   Hospitalización:
 *     INGRESO → ASIGNADO → EN_ATENCION → EN_OBSERVACION → ALTA
 */
public class FlujoPaciente {

    // ── Tipos de flujo predefinidos ───────────────────────────────────────────

    public enum TipoFlujo {
        URGENCIAS_ALTA           ("Urgencias → Alta"),
        URGENCIAS_HOSPITALIZACION("Urgencias → Hospitalización"),
        CONSULTA_EXTERNA         ("Consulta Externa"),
        CONSULTA_EXTERNA_PERDIDA ("Consulta Externa → Cita Perdida"),
        HOSPITALIZACION          ("Hospitalización");

        private final String etiqueta;
        TipoFlujo(String etiqueta) { this.etiqueta = etiqueta; }
        public String getEtiqueta() { return etiqueta; }

        @Override
        public String toString() { return etiqueta; }
    }

    // ── Constantes ────────────────────────────────────────────────────────────

    private static final int MAX_ESTADOS_FLUJO = 10;

    // ── Atributos ─────────────────────────────────────────────────────────────

    private final TipoFlujo tipo;
    private final TipoArea area;
    private EstadoPaciente[] estados;
    private int numEstados;

    // ── Constructor ───────────────────────────────────────────────────────────

    public FlujoPaciente(TipoFlujo tipo, TipoArea area) {
        this.tipo       = tipo;
        this.area       = area;
        this.estados    = new EstadoPaciente[MAX_ESTADOS_FLUJO];
        this.numEstados = 0;
    }

    // ── Métodos de fábrica ────────────────────────────────────────────────────

    /**
     * Flujo: LLEGADA → EN_TRIAGE → EN_ESPERA → EN_CONSULTA
     *        → EN_OBSERVACION → ALTA
     */
    public static FlujoPaciente urgenciasAlta() {
        FlujoPaciente f = new FlujoPaciente(
            TipoFlujo.URGENCIAS_ALTA, TipoArea.URGENCIAS);
        f.agregar(EstadoPaciente.LLEGADA);
        f.agregar(EstadoPaciente.EN_TRIAGE);
        f.agregar(EstadoPaciente.EN_ESPERA);
        f.agregar(EstadoPaciente.EN_CONSULTA);
        f.agregar(EstadoPaciente.EN_OBSERVACION);
        f.agregar(EstadoPaciente.ALTA);
        return f;
    }

    /**
     * Flujo: LLEGADA → EN_TRIAGE → EN_ESPERA → EN_CONSULTA → HOSPITALIZADO
     */
    public static FlujoPaciente urgenciasHospitalizacion() {
        FlujoPaciente f = new FlujoPaciente(
            TipoFlujo.URGENCIAS_HOSPITALIZACION, TipoArea.URGENCIAS);
        f.agregar(EstadoPaciente.LLEGADA);
        f.agregar(EstadoPaciente.EN_TRIAGE);
        f.agregar(EstadoPaciente.EN_ESPERA);
        f.agregar(EstadoPaciente.EN_CONSULTA);
        f.agregar(EstadoPaciente.HOSPITALIZADO);
        return f;
    }

    /**
     * Flujo: PROGRAMADO → EN_ESPERA → EN_CONSULTA → ALTA
     */
    public static FlujoPaciente consultaExterna() {
        FlujoPaciente f = new FlujoPaciente(
            TipoFlujo.CONSULTA_EXTERNA, TipoArea.CONSULTA_EXTERNA);
        f.agregar(EstadoPaciente.PROGRAMADO);
        f.agregar(EstadoPaciente.EN_ESPERA);
        f.agregar(EstadoPaciente.EN_CONSULTA);
        f.agregar(EstadoPaciente.ALTA);
        return f;
    }

    /**
     * Flujo: PROGRAMADO → CITA_PERDIDA
     */
    public static FlujoPaciente consultaExternaPerdida() {
        FlujoPaciente f = new FlujoPaciente(
            TipoFlujo.CONSULTA_EXTERNA_PERDIDA, TipoArea.CONSULTA_EXTERNA);
        f.agregar(EstadoPaciente.PROGRAMADO);
        f.agregar(EstadoPaciente.CITA_PERDIDA);
        return f;
    }

    /**
     * Flujo: INGRESO → ASIGNADO → EN_ATENCION → EN_OBSERVACION → ALTA
     */
    public static FlujoPaciente hospitalizacion() {
        FlujoPaciente f = new FlujoPaciente(
            TipoFlujo.HOSPITALIZACION, TipoArea.HOSPITALIZACION);
        f.agregar(EstadoPaciente.INGRESO);
        f.agregar(EstadoPaciente.ASIGNADO);
        f.agregar(EstadoPaciente.EN_ATENCION);
        f.agregar(EstadoPaciente.EN_OBSERVACION);
        f.agregar(EstadoPaciente.ALTA);
        return f;
    }

    // ── Gestión de estados ────────────────────────────────────────────────────

    /**
     * Agrega un estado al final del flujo.
     *
     * @param estado Estado a agregar
     */
    public void agregar(EstadoPaciente estado) {
        if (numEstados >= MAX_ESTADOS_FLUJO) {
            throw new IllegalStateException(
                "Límite de estados por flujo alcanzado: " + MAX_ESTADOS_FLUJO
            );
        }
        if (estado == null) {
            throw new IllegalArgumentException("El estado no puede ser nulo.");
        }
        estados[numEstados++] = estado;
    }

    /**
     * Verifica si una transición entre dos estados es válida en este flujo.
     *
     * @param origen  Estado actual
     * @param destino Estado destino
     * @return true si destino aparece inmediatamente después de origen
     */
    public boolean esTransicionValida(EstadoPaciente origen,
            EstadoPaciente destino) {
        for (int i = 0; i < numEstados - 1; i++) {
            if (estados[i] == origen && estados[i + 1] == destino) {
                return true;
            }
        }
        return false;
    }

    /**
     * Retorna el estado siguiente al dado en la secuencia.
     *
     * @param estadoActual Estado actual
     * @return Siguiente estado, o null si es el último
     */
    public EstadoPaciente getSiguienteEstado(EstadoPaciente estadoActual) {
        for (int i = 0; i < numEstados - 1; i++) {
            if (estados[i] == estadoActual) return estados[i + 1];
        }
        return null;
    }

    /**
     * @return Primer estado del flujo
     */
    public EstadoPaciente getEstadoInicial() {
        return numEstados > 0 ? estados[0] : null;
    }

    /**
     * @return Último estado del flujo
     */
    public EstadoPaciente getEstadoFinal() {
        return numEstados > 0 ? estados[numEstados - 1] : null;
    }

    /**
     * Verifica si un estado pertenece a este flujo.
     *
     * @param estado Estado a verificar
     * @return true si el estado está en la secuencia
     */
    public boolean contiene(EstadoPaciente estado) {
        for (int i = 0; i < numEstados; i++) {
            if (estados[i] == estado) return true;
        }
        return false;
    }

    /**
     * Retorna la posición de un estado dentro del flujo (base 0).
     *
     * @param estado Estado a buscar
     * @return Índice del estado, o -1 si no pertenece al flujo
     */
    public int getPosicion(EstadoPaciente estado) {
        for (int i = 0; i < numEstados; i++) {
            if (estados[i] == estado) return i;
        }
        return -1;
    }

    /**
     * Retorna una copia del arreglo de estados del flujo.
     *
     * @return Arreglo con los estados en orden cronológico
     */
    public EstadoPaciente[] getEstados() {
        EstadoPaciente[] copia = new EstadoPaciente[numEstados];
        for (int i = 0; i < numEstados; i++) copia[i] = estados[i];
        return copia;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public TipoFlujo getTipo()   { return tipo; }
    public TipoArea getArea()    { return area; }
    public int getNumEstados()   { return numEstados; }

    public boolean tieneEstadoTerminal() {
        return numEstados > 0 && estados[numEstados - 1].esTerminal();
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("FlujoPaciente[").append(tipo.getEtiqueta()).append(": ");
        for (int i = 0; i < numEstados; i++) {
            sb.append(estados[i].getEtiqueta());
            if (i < numEstados - 1) sb.append(" → ");
        }
        sb.append("]");
        return sb.toString();
    }
}