package proyectosimulacion.markov;

import proyectosimulacion.modelo.EstadoPaciente;
import proyectosimulacion.modelo.Paciente;
import proyectosimulacion.modelo.TipoArea;
import proyectosimulacion.estocastico.GeneradorAleatorio;
import proyectosimulacion.estocastico.TransformadaInversa;

/**
 * Implementa la lógica de decisión de transiciones entre estados
 * mediante una Cadena de Markov de tiempo discreto.
 *
 * Es la única clase del paquete markov que conoce MotorSimulacion.
 * Encapsula el GrafoEstados y usa TransformadaInversa para
 * seleccionar el siguiente estado según las probabilidades definidas.
 *
 * Responsabilidades:
 *   1. Determinar el siguiente estado de un paciente dado su estado actual
 *   2. Asignar prioridad clínica tras el triage
 *   3. Validar que las transiciones sean coherentes con el flujo del paciente
 *   4. Permitir modificar probabilidades dinámicamente entre simulaciones
 *
 * Uso típico en MotorSimulacion:
 *   EstadoPaciente siguiente = cadenaMarkov.siguienteEstado(
 *       paciente, EstadoPaciente.EN_CONSULTA
 *   );
 */
public class CadenaMarkov {

    // ── Probabilidades de prioridad clínica en triage ─────────────────────────

    /** Probabilidad de ser clasificado como CRITICO en triage */
    private static final double PROB_CRITICO      = 0.05;

    /** Probabilidad de ser clasificado como URGENTE en triage */
    private static final double PROB_URGENTE      = 0.20;

    /** Probabilidad de ser clasificado como MENOS_URGENTE en triage */
    private static final double PROB_MENOS_URGENTE = 0.45;

    /** Probabilidad de ser clasificado como NO_URGENTE en triage */
    private static final double PROB_NO_URGENTE   = 0.30;

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Grafo de estados con todas las transiciones del sistema */
    private final GrafoEstados grafo;

    /** Transformada inversa para selección probabilística */
    private final TransformadaInversa transformada;

    /** Flujos predefinidos del sistema */
    private FlujoPaciente flujoUrgenciasAlta;
    private FlujoPaciente flujoUrgenciasHosp;
    private FlujoPaciente flujoConsultaExterna;
    private FlujoPaciente flujoHospitalizacion;

    /** Probabilidades de prioridad clínica para el triage */
    private double[] probsPrioridad;

    /** Contadores de transiciones para estadísticas */
    private long totalTransiciones;
    private long transicionesHospitalizacion;
    private long transicionesAlta;
    private long transicionesObservacion;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param generador Generador pseudoaleatorio compartido del sistema
     */
    public CadenaMarkov(GeneradorAleatorio generador) {
        if (generador == null) {
            throw new IllegalArgumentException(
                "El generador no puede ser nulo."
            );
        }
        this.grafo        = new GrafoEstados("hospital");
        this.transformada = new TransformadaInversa(generador);

        // Probabilidades de prioridad: CRITICO, URGENTE, MENOS_URGENTE, NO_URGENTE
        this.probsPrioridad = new double[]{
            PROB_CRITICO, PROB_URGENTE,
            PROB_MENOS_URGENTE, PROB_NO_URGENTE
        };

        this.totalTransiciones          = 0;
        this.transicionesHospitalizacion = 0;
        this.transicionesAlta           = 0;
        this.transicionesObservacion    = 0;
    }

    // ── Inicialización ────────────────────────────────────────────────────────

    /**
     * Inicializa el grafo con los flujos estándar del hospital.
     * Debe llamarse antes de usar siguienteEstado().
     *
     * @param probHospitalizacion P(EN_CONSULTA → HOSPITALIZADO) en urgencias
     * @param probObservacion     P(EN_CONSULTA → EN_OBSERVACION) en urgencias
     */
    public void inicializarFlujosEstandar(double probHospitalizacion,
            double probObservacion) {

        validarProbabilidadesTransicion(probHospitalizacion, probObservacion);

        // Crear y registrar flujos
        flujoUrgenciasAlta   = FlujoPaciente.urgenciasAlta();
        flujoUrgenciasHosp   = FlujoPaciente.urgenciasHospitalizacion();
        flujoConsultaExterna = FlujoPaciente.consultaExterna();
        flujoHospitalizacion = FlujoPaciente.hospitalizacion();

        grafo.registrarFlujo(flujoUrgenciasAlta);
        grafo.registrarFlujo(flujoUrgenciasHosp);
        grafo.registrarFlujo(flujoConsultaExterna);
        grafo.registrarFlujo(flujoHospitalizacion);

        // Probabilidad de observacion desde urgencias hacia hospitalizacion
        double probObsHospitalizacion = probHospitalizacion * 0.3;

        // Configurar aristas del grafo
        grafo.configurarFlujosEstandar(
            probObservacion,
            probHospitalizacion,
            probObsHospitalizacion
        );
    }

    // ── Decisión de siguiente estado ──────────────────────────────────────────

    /**
     * Determina el siguiente estado de un paciente dado su estado actual
     * consultando el grafo de transiciones y aplicando la transformada
     * inversa para selección probabilística.
     *
     * Algoritmo:
     *   1. Obtener estados alcanzables desde estadoActual
     *   2. Obtener sus probabilidades
     *   3. Si solo hay un estado alcanzable → transición determinista
     *   4. Si hay múltiples → usar TransformadaInversa.seleccionarIndice()
     *   5. Actualizar contadores de estadísticas
     *
     * @param paciente     Paciente que transiciona
     * @param estadoActual Estado actual desde el que se transita
     * @return Siguiente estado según la cadena de Markov
     */
    public EstadoPaciente siguienteEstado(Paciente paciente,
            EstadoPaciente estadoActual) {
        // Usar área actual del paciente para seleccionar la matriz correcta
        return siguienteEstadoConArea(paciente, estadoActual,
            paciente != null ? paciente.getAreaActual() : null);
    }

    public EstadoPaciente siguienteEstadoDesdeArea(
            EstadoPaciente estadoActual,
            proyectosimulacion.modelo.TipoArea area) {

        // Obtener vecinos según área — matrices separadas por área
        EstadoPaciente[] vecinos = grafo.getVecinosConArea(estadoActual, area);
        double[] probabilidades  = grafo.getProbabilidadesVecinosConArea(
            estadoActual, area);

        if (vecinos.length == 0) return estadoActual;

        EstadoPaciente siguiente;
        if (vecinos.length == 1) {
            siguiente = vecinos[0];
        } else {
            int idx = transformada.seleccionarIndice(probabilidades);
            siguiente = vecinos[idx];
        }

        actualizarContadores(siguiente);
        totalTransiciones++;
        return siguiente;
    }

    /**
     * Determina el siguiente estado considerando el área actual del paciente.
     * Útil para estados compartidos entre áreas (como EN_OBSERVACION)
     * que tienen distintas transiciones según el área.
     *
     * @param paciente     Paciente que transiciona
     * @param estadoActual Estado actual
     * @param area         Área actual del paciente
     * @return Siguiente estado contextualizado por área
     */
    public EstadoPaciente siguienteEstadoConArea(Paciente paciente,
            EstadoPaciente estadoActual, TipoArea area) {
        // Delegar al método con área — usa la matriz correcta según contexto
        return siguienteEstadoDesdeArea(estadoActual, area);
    }

    // ── Asignación de prioridad clínica ───────────────────────────────────────

    /**
     * Determina la prioridad clínica de un paciente tras el triage.
     * Usa la transformada inversa con las probabilidades configuradas.
     *
     * Distribución por defecto:
     *   CRITICO       : 5%
     *   URGENTE       : 20%
     *   MENOS_URGENTE : 45%
     *   NO_URGENTE    : 30%
     *
     * @return Prioridad clínica asignada
     */
    public Paciente.Prioridad determinarPrioridad() {
        Paciente.Prioridad[] prioridades = Paciente.Prioridad.values();
        int idx = transformada.seleccionarIndice(probsPrioridad);
        return prioridades[idx];
    }

    /**
     * Actualiza las probabilidades de prioridad clínica.
     * Permite ajustar el perfil epidemiológico del hospital simulado.
     *
     * @param probCritico       Probabilidad de clasificación crítica
     * @param probUrgente       Probabilidad de clasificación urgente
     * @param probMenosUrgente  Probabilidad de clasificación menos urgente
     * @param probNoUrgente     Probabilidad de clasificación no urgente
     */
    public void setProbabilidadesPrioridad(double probCritico,
            double probUrgente, double probMenosUrgente,
            double probNoUrgente) {

        double suma = probCritico + probUrgente
            + probMenosUrgente + probNoUrgente;
        if (Math.abs(suma - 1.0) > 1e-6) {
            throw new IllegalArgumentException(
                String.format(
                    "Las probabilidades de prioridad deben sumar 1.0. " +
                    "Suma actual: %.6f", suma)
            );
        }
        this.probsPrioridad = new double[]{
            probCritico, probUrgente, probMenosUrgente, probNoUrgente
        };
    }

    // ── Modificación dinámica de probabilidades ───────────────────────────────

    /**
     * Actualiza la probabilidad de que un paciente de urgencias
     * sea hospitalizado tras la consulta.
     *
     * Permite realizar análisis de sensibilidad de parámetros.
     *
     * @param nuevaProb Nueva probabilidad de hospitalización
     * @param probObservacion Probabilidad de observación actual
     */
    public void actualizarProbHospitalizacion(double nuevaProb,
            double probObservacion) {
        validarProbabilidadesTransicion(nuevaProb, probObservacion);
        double probAlta = 1.0 - nuevaProb - probObservacion;

        grafo.agregarArista(EstadoPaciente.EN_CONSULTA,
            EstadoPaciente.HOSPITALIZADO, nuevaProb);
        grafo.agregarArista(EstadoPaciente.EN_CONSULTA,
            EstadoPaciente.EN_OBSERVACION, probObservacion);
        grafo.agregarArista(EstadoPaciente.EN_CONSULTA,
            EstadoPaciente.ALTA, probAlta);
    }

    // ── Validación ────────────────────────────────────────────────────────────

    /**
     * Valida que las probabilidades de transición principales sean coherentes.
     *
     * @param probHospitalizacion Probabilidad de hospitalización
     * @param probObservacion     Probabilidad de observación
     */
    private void validarProbabilidadesTransicion(
            double probHospitalizacion, double probObservacion) {
        if (probHospitalizacion < 0 || probObservacion < 0) {
            throw new IllegalArgumentException(
                "Las probabilidades no pueden ser negativas."
            );
        }
        if (probHospitalizacion + probObservacion > 1.0) {
            throw new IllegalArgumentException(
                String.format(
                    "La suma de probabilidades supera 1.0: hosp=%.3f + obs=%.3f = %.3f",
                    probHospitalizacion, probObservacion,
                    probHospitalizacion + probObservacion)
            );
        }
    }

    // ── Estadísticas ──────────────────────────────────────────────────────────

    /**
     * Actualiza los contadores de tipos de transición.
     *
     * @param siguienteEstado Estado al que se transitó
     */
    private void actualizarContadores(EstadoPaciente siguienteEstado) {
        switch (siguienteEstado) {
            case HOSPITALIZADO:
                transicionesHospitalizacion++;
                break;
            case ALTA:
                transicionesAlta++;
                break;
            case EN_OBSERVACION:
                transicionesObservacion++;
                break;
            default:
                break;
        }
    }

    /**
     * Proporción observada de transiciones hacia hospitalización.
     *
     * @return Fracción de transiciones que resultaron en hospitalización
     */
    public double getPropHospitalizacionObservada() {
        if (totalTransiciones == 0) return 0.0;
        return (double) transicionesHospitalizacion / totalTransiciones;
    }

    /**
     * Proporción observada de transiciones hacia alta.
     *
     * @return Fracción de transiciones que resultaron en alta
     */
    public double getPropAltaObservada() {
        if (totalTransiciones == 0) return 0.0;
        return (double) transicionesAlta / totalTransiciones;
    }

    /**
     * Reinicia los contadores de estadísticas.
     * Llamar entre corridas independientes.
     */
    public void reiniciarEstadisticas() {
        this.totalTransiciones           = 0;
        this.transicionesHospitalizacion = 0;
        this.transicionesAlta            = 0;
        this.transicionesObservacion     = 0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public GrafoEstados getGrafo()              { return grafo; }
    public long getTotalTransiciones()          { return totalTransiciones; }
    public long getTransicionesHospitalizacion(){ return transicionesHospitalizacion; }
    public long getTransicionesAlta()           { return transicionesAlta; }
    public long getTransicionesObservacion()    { return transicionesObservacion; }

    public FlujoPaciente getFlujoUrgenciasAlta()    { return flujoUrgenciasAlta; }
    public FlujoPaciente getFlujoUrgenciasHosp()    { return flujoUrgenciasHosp; }
    public FlujoPaciente getFlujoConsultaExterna()  { return flujoConsultaExterna; }
    public FlujoPaciente getFlujoHospitalizacion()  { return flujoHospitalizacion; }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "CadenaMarkov[transiciones=%d, hosp=%.3f, alta=%.3f, obs=%.3f]",
            totalTransiciones,
            getPropHospitalizacionObservada(),
            getPropAltaObservada(),
            totalTransiciones > 0
                ? (double) transicionesObservacion / totalTransiciones : 0.0
        );
    }
}