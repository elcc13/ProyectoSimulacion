package proyectosimulacion.markov;

import proyectosimulacion.modelo.EstadoPaciente;
import proyectosimulacion.modelo.TipoArea;

/**
 * Representa el grafo dirigido de transiciones de estados del sistema.
 *
 * Cada nodo del grafo es un EstadoPaciente y cada arista dirigida
 * representa una transición posible con su probabilidad asociada.
 * Internamente usa una MatrizTransicion para almacenar los pesos
 * de las aristas.
 *
 * El grafo integra todos los flujos del hospital en una sola
 * estructura, permitiendo que CadenaMarkov consulte qué
 * transiciones son válidas desde cualquier estado y con
 * qué probabilidad ocurren.
 *
 * Ejemplo de configuración:
 *   EN_CONSULTA → EN_OBSERVACION  : 0.4 (urgencias)
 *   EN_CONSULTA → HOSPITALIZADO   : 0.3 (urgencias)
 *   EN_CONSULTA → ALTA            : 0.3 (urgencias/consulta externa)
 *
 */
public class GrafoEstados {

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Nombre descriptivo del grafo */
    private final String nombre;

    /** Matriz de transición que almacena las probabilidades de las aristas */
    private final MatrizTransicion matriz;

    /** Flujos registrados en el grafo */
    private FlujoPaciente[] flujos;
    private int numFlujos;
    private static final int MAX_FLUJOS = 10;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param nombre Nombre descriptivo del grafo
     */
    public GrafoEstados(String nombre) {
        this.nombre    = nombre;
        this.matriz    = new MatrizTransicion(nombre);
        this.flujos    = new FlujoPaciente[MAX_FLUJOS];
        this.numFlujos = 0;
    }

    // ── Registro de flujos ────────────────────────────────────────────────────

    /**
     * Registra un flujo en el grafo y agrega sus aristas deterministas.
     * Las aristas con probabilidades específicas deben configurarse
     * por separado con agregarArista().
     *
     * @param flujo Flujo a registrar
     */
    public void registrarFlujo(FlujoPaciente flujo) {
        if (numFlujos >= MAX_FLUJOS) {
            throw new IllegalStateException(
                "Se alcanzó el límite de flujos registrados: " + MAX_FLUJOS
            );
        }
        flujos[numFlujos++] = flujo;
    }

    // ── Configuración de aristas ──────────────────────────────────────────────

    /**
     * Agrega una arista dirigida entre dos estados con la probabilidad dada.
     *
     * @param origen       Estado de origen
     * @param destino      Estado de destino
     * @param probabilidad Peso de la arista en [0.0, 1.0]
     */
    public void agregarArista(EstadoPaciente origen,
            EstadoPaciente destino, double probabilidad) {
        matriz.setProbabilidad(origen, destino, probabilidad);
    }

    /**
     * Agrega una arista determinista (probabilidad = 1.0).
     * El estado origen siempre transita al destino.
     *
     * @param origen  Estado de origen
     * @param destino Estado de destino único
     */
    public void agregarAristaDeterminista(EstadoPaciente origen,
            EstadoPaciente destino) {
        matriz.setTransicionDeterminista(origen, destino);
    }

    /**
     * Configura todas las aristas del grafo para los flujos
     * estándar del hospital con las probabilidades dadas.
     *
     * Transiciones probabilísticas desde EN_CONSULTA (Urgencias):
     *   EN_CONSULTA → EN_OBSERVACION  : probObservacion
     *   EN_CONSULTA → HOSPITALIZADO   : probHospitalizacion
     *   EN_CONSULTA → ALTA            : 1 - probObservacion - probHospitalizacion
     *
     * Transiciones probabilísticas desde EN_OBSERVACION (Urgencias):
     *   EN_OBSERVACION → HOSPITALIZADO : probObsHospitalizacion
     *   EN_OBSERVACION → ALTA          : 1 - probObsHospitalizacion
     *
     * Todas las demás transiciones son deterministas.
     *
     * @param probConsultaObservacion    P(EN_CONSULTA → EN_OBSERVACION)
     * @param probConsultaHospitalizacion P(EN_CONSULTA → HOSPITALIZADO)
     * @param probObsHospitalizacion     P(EN_OBSERVACION → HOSPITALIZADO)
     */
    // ── Matrices separadas por área para evitar conflictos ──────────────────
    private MatrizTransicion matrizUrgencias;
    private MatrizTransicion matrizHospitalizacion;

    public void configurarFlujosEstandar(
            double probConsultaObservacion,
            double probConsultaHospitalizacion,
            double probObsHospitalizacion) {

        double probConsultaAlta = 1.0
            - probConsultaObservacion
            - probConsultaHospitalizacion;

        // ── Matriz de Urgencias (flujo probabilístico) ────────────────────────
        matrizUrgencias = new MatrizTransicion("urgencias");
        matrizUrgencias.setTransicionDeterminista(
            EstadoPaciente.LLEGADA, EstadoPaciente.EN_TRIAGE);
        matrizUrgencias.setTransicionDeterminista(
            EstadoPaciente.EN_TRIAGE, EstadoPaciente.EN_ESPERA);
        matrizUrgencias.setTransicionDeterminista(
            EstadoPaciente.EN_ESPERA, EstadoPaciente.EN_CONSULTA);

        // Desde EN_CONSULTA en urgencias: probabilístico
        matrizUrgencias.setProbabilidad(EstadoPaciente.EN_CONSULTA,
            EstadoPaciente.EN_OBSERVACION, probConsultaObservacion);
        matrizUrgencias.setProbabilidad(EstadoPaciente.EN_CONSULTA,
            EstadoPaciente.HOSPITALIZADO, probConsultaHospitalizacion);
        matrizUrgencias.setProbabilidad(EstadoPaciente.EN_CONSULTA,
            EstadoPaciente.ALTA, probConsultaAlta);

        // Desde EN_OBSERVACION en urgencias
        matrizUrgencias.setProbabilidad(EstadoPaciente.EN_OBSERVACION,
            EstadoPaciente.HOSPITALIZADO, probObsHospitalizacion);
        matrizUrgencias.setProbabilidad(EstadoPaciente.EN_OBSERVACION,
            EstadoPaciente.ALTA, 1.0 - probObsHospitalizacion);

        // ── Matriz de Hospitalización ─────────────────────────────────────────
        matrizHospitalizacion = new MatrizTransicion("hospitalizacion");
        matrizHospitalizacion.setTransicionDeterminista(
            EstadoPaciente.INGRESO, EstadoPaciente.ASIGNADO);
        matrizHospitalizacion.setTransicionDeterminista(
            EstadoPaciente.ASIGNADO, EstadoPaciente.EN_ATENCION);
        matrizHospitalizacion.setTransicionDeterminista(
            EstadoPaciente.EN_ATENCION, EstadoPaciente.EN_OBSERVACION);
        matrizHospitalizacion.setTransicionDeterminista(
            EstadoPaciente.EN_OBSERVACION, EstadoPaciente.ALTA);

        // ── Grafo general (consulta externa y terminales) ─────────────────────
        agregarAristaDeterminista(
            EstadoPaciente.PROGRAMADO, EstadoPaciente.EN_ESPERA);
        // Consulta externa: EN_CONSULTA → ALTA siempre
        agregarAristaDeterminista(
            EstadoPaciente.EN_CONSULTA, EstadoPaciente.ALTA);
        agregarAristaDeterminista(
            EstadoPaciente.ALTA, EstadoPaciente.ALTA);
        agregarAristaDeterminista(
            EstadoPaciente.CITA_PERDIDA, EstadoPaciente.CITA_PERDIDA);
        agregarAristaDeterminista(
            EstadoPaciente.ABANDONO, EstadoPaciente.ABANDONO);
    }

    /**
     * Retorna vecinos y probabilidades según el área del paciente.
     * Urgencias y hospitalización usan matrices propias.
     * Consulta externa usa el grafo general.
     *
     * @param estado Estado actual
     * @param area   Área actual del paciente
     * @return Arreglo de estados alcanzables
     */
    public EstadoPaciente[] getVecinosConArea(EstadoPaciente estado,
            proyectosimulacion.modelo.TipoArea area) {
        MatrizTransicion m = seleccionarMatriz(estado, area);
        return m.getEstadosAlcanzables(estado);
    }

    public double[] getProbabilidadesVecinosConArea(EstadoPaciente estado,
            proyectosimulacion.modelo.TipoArea area) {
        MatrizTransicion m = seleccionarMatriz(estado, area);
        return m.getProbabilidadesAlcanzables(estado);
    }

    private MatrizTransicion seleccionarMatriz(EstadoPaciente estado,
            proyectosimulacion.modelo.TipoArea area) {
        if (area == proyectosimulacion.modelo.TipoArea.URGENCIAS
                && matrizUrgencias != null
                && matrizUrgencias.isFilaConfigurada(estado)) {
            return matrizUrgencias;
        }
        if (area == proyectosimulacion.modelo.TipoArea.HOSPITALIZACION
                && matrizHospitalizacion != null
                && matrizHospitalizacion.isFilaConfigurada(estado)) {
            return matrizHospitalizacion;
        }
        return matriz; // Grafo general (consulta externa)
    }

    // ── Consultas del grafo ───────────────────────────────────────────────────

    /**
     * Verifica si existe una arista entre dos estados.
     *
     * @param origen  Estado de origen
     * @param destino Estado de destino
     * @return true si la probabilidad de la arista es mayor que cero
     */
    public boolean existeArista(EstadoPaciente origen,
            EstadoPaciente destino) {
        return matriz.getProbabilidad(origen, destino) > 0.0;
    }

    /**
     * Retorna el peso (probabilidad) de la arista entre dos estados.
     *
     * @param origen  Estado de origen
     * @param destino Estado de destino
     * @return Probabilidad de la transición
     */
    public double getPesoArista(EstadoPaciente origen,
            EstadoPaciente destino) {
        return matriz.getProbabilidad(origen, destino);
    }

    /**
     * Retorna los estados alcanzables desde el estado dado.
     *
     * @param estado Estado de origen
     * @return Arreglo de estados destino con probabilidad > 0
     */
    public EstadoPaciente[] getVecinos(EstadoPaciente estado) {
        return matriz.getEstadosAlcanzables(estado);
    }

    /**
     * Retorna las probabilidades de los estados alcanzables.
     * Mismo orden que getVecinos().
     *
     * @param estado Estado de origen
     * @return Probabilidades de los estados alcanzables
     */
    public double[] getProbabilidadesVecinos(EstadoPaciente estado) {
        return matriz.getProbabilidadesAlcanzables(estado);
    }

    /**
     * Verifica si un estado es terminal en el grafo
     * (no tiene aristas salientes hacia otros estados distintos de sí mismo).
     *
     * @param estado Estado a verificar
     * @return true si es un nodo terminal
     */
    public boolean esTerminal(EstadoPaciente estado) {
        return estado.esTerminal();
    }

    /**
     * Cuenta el número de aristas salientes desde un estado.
     *
     * @param estado Estado de origen
     * @return Número de transiciones posibles desde ese estado
     */
    public int getGradoSalida(EstadoPaciente estado) {
        return matriz.getEstadosAlcanzables(estado).length;
    }

    /**
     * Verifica si el grafo es válido:
     * - Todas las filas configuradas suman 1.0
     *
     * @return true si el grafo es estocásticamente válido
     */
    public boolean esValido() {
        return matriz.esValida();
    }

    /**
     * Verifica si una transición específica es válida en alguno
     * de los flujos registrados.
     *
     * @param origen  Estado de origen
     * @param destino Estado de destino
     * @return true si la transición aparece en al menos un flujo registrado
     */
    public boolean esTransicionEnFlujo(EstadoPaciente origen,
            EstadoPaciente destino) {
        for (int i = 0; i < numFlujos; i++) {
            if (flujos[i].esTransicionValida(origen, destino)) return true;
        }
        return false;
    }

    // ── Reporte ───────────────────────────────────────────────────────────────

    /**
     * Genera un reporte del grafo mostrando todos los nodos
     * y sus aristas con probabilidades.
     *
     * @return String con la descripción completa del grafo
     */
    public String generarReporte() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== GrafoEstados [").append(nombre).append("] ===\n");
        sb.append(String.format("Flujos registrados: %d | Válido: %b\n\n",
            numFlujos, esValido()));

        sb.append("-- Flujos --\n");
        for (int i = 0; i < numFlujos; i++) {
            sb.append("  ").append(flujos[i].toString()).append("\n");
        }

        sb.append("\n-- Aristas --\n");
        sb.append(matriz.generarReporte());
        return sb.toString();
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public String getNombre()             { return nombre; }
    public MatrizTransicion getMatriz()   { return matriz; }
    public int getNumFlujos()             { return numFlujos; }

    public FlujoPaciente getFlujo(int indice) {
        if (indice < 0 || indice >= numFlujos) return null;
        return flujos[indice];
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "GrafoEstados[nombre=%s, flujos=%d, valido=%b]",
            nombre, numFlujos, esValido()
        );
    }
}