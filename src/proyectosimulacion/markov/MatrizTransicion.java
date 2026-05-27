package proyectosimulacion.markov;

import proyectosimulacion.modelo.EstadoPaciente;

/**
 * Matriz de transición de probabilidades para la Cadena de Markov.
 *
 * Fundamento matemático:
 *   Una cadena de Markov de tiempo discreto se define por una matriz
 *   estocástica P donde cada elemento P[i][j] representa la probabilidad
 *   de transitar del estado i al estado j:
 *
 *       P[i][j] = P(X(n+1) = j | X(n) = i)
 *
 *   Propiedades que debe cumplir:
 *       1. P[i][j] >= 0  para todo i, j
 *       2. Sum(P[i][j]) = 1.0  para cada fila i (distribución de probabilidad)
 *
 * Indexación:
 *   Los estados se mapean a índices enteros usando el ordinal del enum
 *   EstadoPaciente. Por ejemplo:
 *       EstadoPaciente.LLEGADA.ordinal()      → 0
 *       EstadoPaciente.PROGRAMADO.ordinal()   → 1
 *       EstadoPaciente.EN_ESPERA.ordinal()    → 3
 *       etc.
 *
 * Uso en el simulador:
 *   CadenaMarkov consulta esta matriz para decidir a qué estado
 *   transiciona un paciente dado su estado actual.
 *   El vector fila P[estadoActual] se pasa a TransformadaInversa
 *   para seleccionar el siguiente estado.
 *
 */
public class MatrizTransicion {

    // ── Constantes ────────────────────────────────────────────────────────────

    /** Número total de estados posibles (tamaño del enum EstadoPaciente) */
    private static final int NUM_ESTADOS = EstadoPaciente.values().length;

    /** Tolerancia para validar que las filas sumen 1.0 */
    private static final double TOLERANCIA = 1e-6;

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Nombre descriptivo de esta matriz (ej: "urgencias", "hospitalizacion") */
    private final String nombre;

    /** Matriz de probabilidades de transición [NUM_ESTADOS][NUM_ESTADOS] */
    private double[][] matriz;

    /** Indica qué filas han sido configuradas explícitamente */
    private boolean[] filasConfiguradas;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     * Inicializa la matriz con ceros — todas las transiciones en 0.0.
     * Las filas deben configurarse con setProbabilidad() o setFila()
     * antes de usar la matriz.
     *
     * @param nombre Nombre descriptivo de la matriz
     */
    public MatrizTransicion(String nombre) {
        this.nombre            = nombre;
        this.matriz            = new double[NUM_ESTADOS][NUM_ESTADOS];
        this.filasConfiguradas = new boolean[NUM_ESTADOS];

        // Inicializar con ceros
        for (int i = 0; i < NUM_ESTADOS; i++) {
            for (int j = 0; j < NUM_ESTADOS; j++) {
                matriz[i][j] = 0.0;
            }
            filasConfiguradas[i] = false;
        }
    }

    // ── Configuración de probabilidades ──────────────────────────────────────

    /**
     * Establece la probabilidad de transición del estado origen al destino.
     *
     * @param origen  Estado de origen
     * @param destino Estado de destino
     * @param probabilidad Probabilidad en [0.0, 1.0]
     */
    public void setProbabilidad(EstadoPaciente origen,
            EstadoPaciente destino, double probabilidad) {
        if (probabilidad < 0.0 || probabilidad > 1.0) {
            throw new IllegalArgumentException(
                String.format(
                    "Probabilidad fuera de rango [0,1]: %.4f", probabilidad)
            );
        }
        matriz[origen.ordinal()][destino.ordinal()] = probabilidad;
        filasConfiguradas[origen.ordinal()] = true;
    }

    /**
     * Configura una fila completa de la matriz con un arreglo de
     * probabilidades para cada estado destino posible.
     *
     * El arreglo debe tener exactamente NUM_ESTADOS elementos y sumar 1.0.
     *
     * @param origen       Estado de origen (fila a configurar)
     * @param probabilidades Arreglo de probabilidades para cada destino
     */
    public void setFila(EstadoPaciente origen, double[] probabilidades) {
        if (probabilidades.length != NUM_ESTADOS) {
            throw new IllegalArgumentException(
                String.format(
                    "El arreglo debe tener %d elementos. Recibido: %d",
                    NUM_ESTADOS, probabilidades.length)
            );
        }
        for (int j = 0; j < NUM_ESTADOS; j++) {
            if (probabilidades[j] < 0.0) {
                throw new IllegalArgumentException(
                    "Las probabilidades no pueden ser negativas."
                );
            }
            matriz[origen.ordinal()][j] = probabilidades[j];
        }
        filasConfiguradas[origen.ordinal()] = true;
    }

    /**
     * Configura una transición determinista: el estado origen
     * siempre va al estado destino con probabilidad 1.0.
     * Todos los demás destinos quedan en 0.0.
     *
     * @param origen  Estado de origen
     * @param destino Estado de destino único
     */
    public void setTransicionDeterminista(EstadoPaciente origen,
            EstadoPaciente destino) {
        // Limpiar fila
        for (int j = 0; j < NUM_ESTADOS; j++) {
            matriz[origen.ordinal()][j] = 0.0;
        }
        matriz[origen.ordinal()][destino.ordinal()] = 1.0;
        filasConfiguradas[origen.ordinal()] = true;
    }

    // ── Consulta de probabilidades ────────────────────────────────────────────

    /**
     * Retorna la probabilidad de transitar del estado origen al destino.
     *
     * @param origen  Estado actual
     * @param destino Estado siguiente
     * @return Probabilidad P[origen][destino]
     */
    public double getProbabilidad(EstadoPaciente origen,
            EstadoPaciente destino) {
        return matriz[origen.ordinal()][destino.ordinal()];
    }

    /**
     * Retorna el vector fila de probabilidades para el estado dado.
     * Este vector se pasa a TransformadaInversa para seleccionar
     * el siguiente estado.
     *
     * Solo incluye probabilidades de estados destino válidos (> 0).
     * Retorna una copia para proteger la integridad de la matriz.
     *
     * @param estado Estado actual
     * @return Copia del vector fila P[estado][*]
     */
    public double[] getFilaProbabilidades(EstadoPaciente estado) {
        double[] fila = new double[NUM_ESTADOS];
        for (int j = 0; j < NUM_ESTADOS; j++) {
            fila[j] = matriz[estado.ordinal()][j];
        }
        return fila;
    }

    /**
     * Retorna solo los estados destino con probabilidad > 0
     * y sus probabilidades correspondientes para el estado dado.
     *
     * Más eficiente que getFilaProbabilidades() cuando la matriz
     * es dispersa (muchos ceros).
     *
     * @param estado Estado actual
     * @return Arreglo de estados destino alcanzables
     */
    public EstadoPaciente[] getEstadosAlcanzables(EstadoPaciente estado) {
        // Contar destinos no cero
        int count = 0;
        for (int j = 0; j < NUM_ESTADOS; j++) {
            if (matriz[estado.ordinal()][j] > 0.0) count++;
        }

        EstadoPaciente[] alcanzables = new EstadoPaciente[count];
        int idx = 0;
        EstadoPaciente[] valores = EstadoPaciente.values();
        for (int j = 0; j < NUM_ESTADOS; j++) {
            if (matriz[estado.ordinal()][j] > 0.0) {
                alcanzables[idx++] = valores[j];
            }
        }
        return alcanzables;
    }

    /**
     * Retorna las probabilidades de los estados alcanzables desde
     * el estado dado (solo valores > 0), en el mismo orden que
     * getEstadosAlcanzables().
     *
     * @param estado Estado actual
     * @return Probabilidades de los estados alcanzables
     */
    public double[] getProbabilidadesAlcanzables(EstadoPaciente estado) {
        int count = 0;
        for (int j = 0; j < NUM_ESTADOS; j++) {
            if (matriz[estado.ordinal()][j] > 0.0) count++;
        }

        double[] probs = new double[count];
        int idx = 0;
        for (int j = 0; j < NUM_ESTADOS; j++) {
            if (matriz[estado.ordinal()][j] > 0.0) {
                probs[idx++] = matriz[estado.ordinal()][j];
            }
        }
        return probs;
    }

    // ── Validación ────────────────────────────────────────────────────────────

    /**
     * Valida que todas las filas configuradas sumen exactamente 1.0
     * (dentro de la tolerancia numérica).
     *
     * @return true si la matriz es estocásticamente válida
     */
    public boolean esValida() {
        for (int i = 0; i < NUM_ESTADOS; i++) {
            if (!filasConfiguradas[i]) continue;

            double suma = 0.0;
            for (int j = 0; j < NUM_ESTADOS; j++) {
                suma += matriz[i][j];
            }
            if (Math.abs(suma - 1.0) > TOLERANCIA) return false;
        }
        return true;
    }

    /**
     * Valida una fila específica y retorna el error de suma.
     *
     * @param estado Estado cuya fila se valida
     * @return Diferencia entre la suma de la fila y 1.0 (idealmente 0)
     */
    public double errorFila(EstadoPaciente estado) {
        double suma = 0.0;
        for (int j = 0; j < NUM_ESTADOS; j++) {
            suma += matriz[estado.ordinal()][j];
        }
        return Math.abs(suma - 1.0);
    }

    /**
     * Normaliza una fila para que sume exactamente 1.0.
     * Útil cuando hay pequeños errores de redondeo en la configuración.
     *
     * @param estado Estado cuya fila se normaliza
     */
    public void normalizarFila(EstadoPaciente estado) {
        double suma = 0.0;
        int idx = estado.ordinal();
        for (int j = 0; j < NUM_ESTADOS; j++) {
            suma += matriz[idx][j];
        }
        if (suma == 0.0) return;
        for (int j = 0; j < NUM_ESTADOS; j++) {
            matriz[idx][j] /= suma;
        }
    }

    // ── Reporte ───────────────────────────────────────────────────────────────

    /**
     * Genera un reporte de texto de las transiciones configuradas.
     * Solo muestra filas con al menos una probabilidad > 0.
     *
     * @return String con el resumen de la matriz
     */
    public String generarReporte() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== MatrizTransicion [").append(nombre).append("] ===\n");
        sb.append(String.format("Estados: %d | Válida: %b\n\n",
            NUM_ESTADOS, esValida()));

        EstadoPaciente[] estados = EstadoPaciente.values();
        for (int i = 0; i < NUM_ESTADOS; i++) {
            if (!filasConfiguradas[i]) continue;

            sb.append(String.format("  %-20s →\n",
                estados[i].getEtiqueta()));
            for (int j = 0; j < NUM_ESTADOS; j++) {
                if (matriz[i][j] > 0.0) {
                    sb.append(String.format("      %-20s : %.4f\n",
                        estados[j].getEtiqueta(), matriz[i][j]));
                }
            }
        }
        return sb.toString();
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public String getNombre()       { return nombre; }
    public int getNumEstados()      { return NUM_ESTADOS; }

    /**
     * @return true si la fila del estado dado fue configurada
     */
    public boolean isFilaConfigurada(EstadoPaciente estado) {
        return filasConfiguradas[estado.ordinal()];
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "MatrizTransicion[nombre=%s, estados=%d, valida=%b]",
            nombre, NUM_ESTADOS, esValida()
        );
    }
}